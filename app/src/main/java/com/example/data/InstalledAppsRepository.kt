package com.example.data

import android.app.ActivityOptions
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.DisplayMetrics
import android.util.LruCache
import android.view.WindowManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

  private val iconCache = LruCache<String, ImageBitmap>(120)

  suspend fun loadLaunchableApps(): List<AppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }

    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(launcherIntent, 0)
    }

    val seenPackages = mutableSetOf<String>()
    val apps = mutableListOf<AppInfo>()

    for (resolveInfo in resolveInfos) {
      val pkg = resolveInfo.activityInfo?.packageName ?: continue
      if (pkg == context.packageName || !seenPackages.add(pkg)) continue

      val label = runCatching {
        resolveInfo.loadLabel(pm)?.toString().orEmpty()
      }.getOrDefault(pkg).ifBlank { pkg }

      val icon = iconCache.get(pkg) ?: runCatching {
        resolveInfo.loadIcon(pm).toImageBitmap(maxPx = 128)
      }.getOrNull()?.also { cached ->
        iconCache.put(pkg, cached)
      }

      apps.add(AppInfo(packageName = pkg, label = label, icon = icon))
    }

    apps.sortedBy { it.label.lowercase() }
  }

  fun loadAppsByPackages(packageNames: List<String>): List<AppInfo> {
    val pm = context.packageManager
    return packageNames.mapNotNull { pkg ->
      runCatching {
        val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getApplicationInfo(pkg, 0)
        }
        val label = pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
        val icon = iconCache.get(pkg) ?: pm.getApplicationIcon(appInfo)
          .toImageBitmap(maxPx = 128)
          .also { iconCache.put(pkg, it) }
        AppInfo(packageName = pkg, label = label, icon = icon)
      }.getOrNull()
    }
  }

  /**
   * Queries UsageStatsManager for the most recently used launchable apps,
   * excluding this overlay app, home launchers, pinned packages, and system packages without an icon/launch intent.
   */
  suspend fun loadRecentApps(
    limit: Int = 3,
    excludedPackages: Set<String> = emptySet(),
  ): List<AppInfo> = withContext(Dispatchers.IO) {
    if (!PermissionHelper.hasUsageStatsPermission(context)) return@withContext emptyList()

    val usageStatsManager =
      context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        ?: return@withContext emptyList()

    val now = System.currentTimeMillis()
    val windowStart = now - 24L * 60L * 60L * 1000L
    val stats = runCatching {
      usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, windowStart, now)
    }.getOrNull().orEmpty()

    if (stats.isEmpty()) return@withContext emptyList()

    val pm = context.packageManager
    val launcherPackages = getHomeLauncherPackages(pm)

    val orderedPackages = stats
      .filter { it.lastTimeUsed > 0L }
      .groupBy { it.packageName }
      .mapValues { (_, entries) -> entries.maxOf { it.lastTimeUsed } }
      .entries
      .sortedByDescending { it.value }
      .map { it.key }
      .filter { pkg ->
        pkg != context.packageName &&
          pkg !in launcherPackages &&
          pkg !in excludedPackages
      }

    val candidates = mutableListOf<AppInfo>()
    for (pkg in orderedPackages) {
      if (candidates.size >= limit) break
      // Skip system utilities without a launchable entry
      if (runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() == null) continue

      val app = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getApplicationInfo(pkg, 0)
        }
        val iconDrawable = pm.getApplicationIcon(info)
        val icon = iconCache.get(pkg) ?: iconDrawable
          .toImageBitmap(maxPx = 128)
          .also { iconCache.put(pkg, it) }
        val label = pm.getApplicationLabel(info).toString().ifBlank { pkg }
        AppInfo(packageName = pkg, label = label, icon = icon)
      }.getOrNull() ?: continue

      if (app.icon != null) {
        candidates.add(app)
      }
    }

    candidates
      .filter { it.packageName !in excludedPackages }
      .distinctBy { it.packageName }
      .take(limit)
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

  fun launchApp(
    packageName: String,
    mode: LaunchMode = LaunchMode.FULLSCREEN,
  ): LaunchResult {
    return when (mode) {
      LaunchMode.FULLSCREEN -> LaunchResult(launched = launchFullscreen(packageName))
      LaunchMode.BUBBLE -> launchAsBubbleOrFreeformWithFallback(packageName)
    }
  }

  private fun launchFullscreen(packageName: String): Boolean {
    return try {
      val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        ?: return false
      launchIntent.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
      )
      context.startActivity(launchIntent)
      true
    } catch (_: Throwable) {
      false
    }
  }

  private fun launchAsBubbleOrFreeformWithFallback(packageName: String): LaunchResult {
    val launchIntent = try {
      context.packageManager.getLaunchIntentForPackage(packageName)
    } catch (_: Throwable) {
      null
    } ?: return LaunchResult(launched = false)

    // Attempt freeform floating window launch via safe reflection guarded against OS restrictions.
    val freeformLaunched = try {
      launchIntent.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
      )

      val options = ActivityOptions.makeBasic()

      // Android WINDOWING_MODE_FREEFORM = 5 (not exposed in public compile stubs).
      val setWindowingMethod = ActivityOptions::class.java.getMethod(
        "setLaunchWindowingMode",
        Int::class.javaPrimitiveType,
      )
      setWindowingMethod.invoke(options, WINDOWING_MODE_FREEFORM)

      // Mandatory centered floating window bounds (~75% width x 60% height).
      val bounds = computeFreeformBounds()
      options.setLaunchBounds(bounds)

      context.startActivity(launchIntent, options.toBundle())
      true
    } catch (_: Throwable) {
      false
    }

    if (freeformLaunched) {
      return LaunchResult(launched = true, usedFallbackToFullscreen = false)
    }

    // Automatic safe fallback to standard fullscreen launch without crashing or stopping the service.
    return LaunchResult(
      launched = launchFullscreen(packageName),
      usedFallbackToFullscreen = true,
    )
  }

  private fun computeFreeformBounds(): Rect {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    val (screenW, screenH) = runCatching {
      if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = wm.currentWindowMetrics.bounds
        bounds.width() to bounds.height()
      } else if (wm != null) {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        metrics.widthPixels to metrics.heightPixels
      } else {
        val dm = context.resources.displayMetrics
        dm.widthPixels to dm.heightPixels
      }
    }.getOrElse {
      val dm = context.resources.displayMetrics
      dm.widthPixels to dm.heightPixels
    }

    val safeScreenW = screenW.coerceAtLeast(1)
    val safeScreenH = screenH.coerceAtLeast(1)
    val winW = (safeScreenW * 0.75f).toInt().coerceIn(1, safeScreenW)
    val winH = (safeScreenH * 0.60f).toInt().coerceIn(1, safeScreenH)
    val left = (safeScreenW - winW) / 2
    val top = (safeScreenH - winH) / 2
    return Rect(left, top, left + winW, top + winH)
  }

  private fun Drawable.toImageBitmap(maxPx: Int): ImageBitmap {
    if (this is BitmapDrawable && bitmap != null && bitmap.width <= maxPx && bitmap.height <= maxPx) {
      return bitmap.asImageBitmap()
    }
    val w = intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxPx) ?: maxPx
    val h = intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxPx) ?: maxPx
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
  }

  companion object {
    private const val WINDOWING_MODE_FREEFORM = 5
  }
}
