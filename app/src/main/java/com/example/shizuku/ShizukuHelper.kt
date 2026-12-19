package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import com.example.BuildConfig
import com.example.data.ShizukuWindowMode
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

enum class ShizukuStatus {
  NOT_RUNNING,
  PERMISSION_REQUIRED,
  READY,
}

object ShizukuHelper {

  const val REQUEST_CODE_SHIZUKU = 9401
  private const val BIND_TIMEOUT_MS = 1200L
  private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

  private val RECENT_TASK_HEADER_REGEX = Regex("""^\s*\*?\s*Recent\s+#\d+:""")
  private val REAL_ACTIVITY_REGEX = Regex("""\brealActivity=([a-zA-Z0-9_$.]+)/""")
  private val ORIG_ACTIVITY_REGEX = Regex("""\borigActivity=([a-zA-Z0-9_$.]+)/""")
  private val CMP_REGEX = Regex("""\bcmp=([a-zA-Z0-9_$.]+)/""")
  private val AFFINITY_REGEX = Regex("""\bA=(?:\d+:)?([a-zA-Z0-9_$.]+)""")

  @Volatile
  private var cachedAppContext: Context? = null

  @Volatile
  private var shellService: IShizukuShellService? = null

  @Volatile
  private var boundArgs: Shizuku.UserServiceArgs? = null

  @Volatile
  private var isBinding: Boolean = false

  @Volatile
  private var pendingBindLatch: CountDownLatch? = null

  private val serviceConnection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
      shellService = if (binder != null && binder.pingBinder()) {
        IShizukuShellService.Stub.asInterface(binder)
      } else {
        null
      }
      isBinding = false
      pendingBindLatch?.countDown()
    }

    override fun onServiceDisconnected(name: ComponentName?) {
      shellService = null
      isBinding = false
      pendingBindLatch?.countDown()
    }
  }

  fun isBinderAlive(): Boolean {
    return try {
      Shizuku.pingBinder()
    } catch (_: Throwable) {
      false
    }
  }

  fun hasPermission(): Boolean {
    return try {
      if (!isBinderAlive()) return false
      if (Shizuku.isPreV11()) return false
      Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
      false
    }
  }

  fun getStatus(): ShizukuStatus {
    return when {
      !isBinderAlive() -> ShizukuStatus.NOT_RUNNING
      !hasPermission() -> ShizukuStatus.PERMISSION_REQUIRED
      else -> ShizukuStatus.READY
    }
  }

  fun isReady(): Boolean = getStatus() == ShizukuStatus.READY

  fun requestPermission(requestCode: Int = REQUEST_CODE_SHIZUKU): Boolean {
    return try {
      if (!isBinderAlive()) return false
      if (Shizuku.isPreV11()) return false
      if (hasPermission()) return true
      Shizuku.requestPermission(requestCode)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun prebindUserService(context: Context) {
    val appCtx = context.applicationContext
    cachedAppContext = appCtx
    if (!isReady()) return
    val current = shellService
    if (current != null && runCatching { current.asBinder().isBinderAlive }.getOrDefault(false)) {
      return
    }
    bindInternal(appCtx)
  }

  fun unbindUserService() {
    val args = boundArgs ?: return
    try {
      if (isBinderAlive()) {
        Shizuku.unbindUserService(args, serviceConnection, true)
      }
    } catch (_: Throwable) {
      // Ignore unbind errors when Shizuku is already dead.
    } finally {
      shellService = null
      boundArgs = null
      isBinding = false
      pendingBindLatch?.countDown()
      pendingBindLatch = null
    }
  }

  fun getRunningRecentApps(limit: Int = 5): List<String> {
    val ctx = cachedAppContext
    return if (ctx != null) {
      getRunningRecentApps(context = ctx, limit = limit, excludedPackages = emptySet())
    } else {
      getRunningRecentAppsInternal(context = null, limit = limit, excludedPackages = emptySet())
    }
  }

  fun getRunningRecentApps(
    context: Context,
    limit: Int = 5,
    excludedPackages: Set<String> = emptySet(),
  ): List<String> {
    val appCtx = context.applicationContext
    cachedAppContext = appCtx
    return getRunningRecentAppsInternal(
      context = appCtx,
      limit = limit,
      excludedPackages = excludedPackages,
    )
  }

  private fun getRunningRecentAppsInternal(
    context: Context?,
    limit: Int,
    excludedPackages: Set<String>,
  ): List<String> {
    return try {
      if (limit <= 0 || !isReady()) return emptyList()
      val ctx = context ?: cachedAppContext ?: return emptyList()
      val service = getOrBindService(ctx) ?: return emptyList()
      val dump = service.dumpActivityRecents().orEmpty()
      if (dump.isBlank()) return emptyList()

      val pm = ctx.packageManager
      val launcherPackages = getHomeLauncherPackages(pm)
      val ignored = buildSet {
        add(ctx.packageName)
        add(SYSTEM_UI_PACKAGE)
        add("android")
        addAll(launcherPackages)
        addAll(excludedPackages)
      }

      parseRecentPackagesFromDump(dump)
        .filter { pkg ->
          pkg !in ignored &&
            runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
        }
        .distinct()
        .take(limit)
    } catch (_: Throwable) {
      emptyList()
    }
  }

  private fun parseRecentPackagesFromDump(dump: String): List<String> {
    val result = mutableListOf<String>()
    var inRecentTask = false
    var currentBestPackage: String? = null

    fun flushCurrentTask() {
      currentBestPackage?.let { result.add(it) }
      currentBestPackage = null
    }

    for (line in dump.lineSequence()) {
      if (RECENT_TASK_HEADER_REGEX.containsMatchIn(line)) {
        flushCurrentTask()
        inRecentTask = true
        val affinityMatch = AFFINITY_REGEX.find(line)?.groupValues?.getOrNull(1)
        if (!affinityMatch.isNullOrBlank()) {
          currentBestPackage = affinityMatch
        }
        continue
      }

      if (!inRecentTask) continue

      val realPkg = REAL_ACTIVITY_REGEX.find(line)?.groupValues?.getOrNull(1)
      if (!realPkg.isNullOrBlank()) {
        currentBestPackage = realPkg
        continue
      }

      val origPkg = ORIG_ACTIVITY_REGEX.find(line)?.groupValues?.getOrNull(1)
      if (!origPkg.isNullOrBlank() && currentBestPackage == null) {
        currentBestPackage = origPkg
        continue
      }

      val cmpPkg = CMP_REGEX.find(line)?.groupValues?.getOrNull(1)
      if (!cmpPkg.isNullOrBlank()) {
        currentBestPackage = cmpPkg
      }
    }
    flushCurrentTask()
    return result
  }

  private fun getHomeLauncherPackages(pm: PackageManager): Set<String> {
    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_HOME)
    }
    val resolves = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(homeIntent, 0)
      }
    }.getOrNull().orEmpty()
    return resolves.mapNotNull { it.activityInfo?.packageName }.toSet()
  }

  fun switchToApp(context: Context, packageName: String): Boolean {
    val appCtx = context.applicationContext
    cachedAppContext = appCtx
    return try {
      val launchIntent = appCtx.packageManager.getLaunchIntentForPackage(packageName)
        ?: return false

      if (isReady()) {
        val component = launchIntent.component
        if (component != null) {
          val componentName = "${component.packageName}/${component.className}"
          val service = getOrBindService(appCtx)
          if (service != null && runCatching { service.switchToApp(componentName) }.getOrDefault(false)) {
            return true
          }
        }
      }

      launchIntent.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
      )
      appCtx.startActivity(launchIntent)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun forceStopApp(packageName: String): Boolean {
    val ctx = cachedAppContext ?: return false
    return forceStopApp(ctx, packageName)
  }

  fun forceStopApp(context: Context, packageName: String): Boolean {
    val appCtx = context.applicationContext
    cachedAppContext = appCtx
    return try {
      if (packageName.isBlank() || !isReady()) return false
      val service = getOrBindService(appCtx) ?: return false
      service.forceStopApp(packageName)
    } catch (_: Throwable) {
      shellService = null
      false
    }
  }

  fun launchAppInFreeform(context: Context, packageName: String): Boolean {
    return launchAppWithShizuku(context, packageName, ShizukuWindowMode.FREEFORM)
  }

  fun launchAppWithShizuku(
    context: Context,
    packageName: String,
    windowMode: ShizukuWindowMode,
  ): Boolean {
    val appCtx = context.applicationContext
    cachedAppContext = appCtx
    return try {
      if (!isReady()) return false
      val launchIntent = appCtx.packageManager.getLaunchIntentForPackage(packageName)
        ?: return false
      val component = launchIntent.component ?: return false
      val componentName = "${component.packageName}/${component.className}"

      val service = getOrBindService(appCtx) ?: return false
      when (windowMode) {
        ShizukuWindowMode.FREEFORM -> service.launchFreeform(componentName)
        ShizukuWindowMode.BUBBLE_EXPERIMENTAL ->
          service.launchBubbleExperimental(componentName)
      }
    } catch (_: Throwable) {
      shellService = null
      false
    }
  }

  private fun getOrBindService(appContext: Context): IShizukuShellService? {
    val existing = shellService
    if (existing != null && runCatching { existing.asBinder().isBinderAlive }.getOrDefault(false)) {
      return existing
    }

    val latch = CountDownLatch(1)
    pendingBindLatch = latch
    bindInternal(appContext)

    // Avoid blocking the main UI thread if called synchronously from it.
    if (Looper.myLooper() != Looper.getMainLooper()) {
      runCatching {
        latch.await(BIND_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      }
    }

    return shellService?.takeIf {
      runCatching { it.asBinder().isBinderAlive }.getOrDefault(false)
    }
  }

  @Synchronized
  private fun bindInternal(appContext: Context) {
    val existing = shellService
    if (existing != null && runCatching { existing.asBinder().isBinderAlive }.getOrDefault(false)) {
      pendingBindLatch?.countDown()
      return
    }
    if (isBinding) return

    try {
      val args = boundArgs ?: Shizuku.UserServiceArgs(
        ComponentName(appContext.packageName, ShizukuShellUserService::class.java.name),
      )
        .daemon(false)
        .processNameSuffix("shizuku_shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)
        .also { boundArgs = it }

      isBinding = true
      Shizuku.bindUserService(args, serviceConnection)
    } catch (_: Throwable) {
      isBinding = false
      shellService = null
      pendingBindLatch?.countDown()
    }
  }
}
