package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Looper
import com.example.BuildConfig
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
      if (Shizuku.shouldShowRequestPermissionRationale()) {
        Shizuku.requestPermission(requestCode)
      } else {
        Shizuku.requestPermission(requestCode)
      }
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun prebindUserService(context: Context) {
    if (!isReady()) return
    val current = shellService
    if (current != null && runCatching { current.asBinder().isBinderAlive }.getOrDefault(false)) {
      return
    }
    bindInternal(context.applicationContext)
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

  fun launchAppInFreeform(context: Context, packageName: String): Boolean {
    return launchAppWithShizuku(context, packageName, com.example.data.ShizukuWindowMode.FREEFORM)
  }

  fun launchAppWithShizuku(
    context: Context,
    packageName: String,
    windowMode: com.example.data.ShizukuWindowMode,
  ): Boolean {
    return try {
      if (!isReady()) return false
      val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        ?: return false
      val component = launchIntent.component ?: return false
      val componentName = "${component.packageName}/${component.className}"

      val service = getOrBindService(context.applicationContext) ?: return false
      when (windowMode) {
        com.example.data.ShizukuWindowMode.FREEFORM -> service.launchFreeform(componentName)
        com.example.data.ShizukuWindowMode.BUBBLE_EXPERIMENTAL ->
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
