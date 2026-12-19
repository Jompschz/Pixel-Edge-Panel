package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppInfo
import com.example.data.InstalledAppsRepository
import com.example.data.LaunchMode
import com.example.data.PanelLayout
import com.example.data.PermissionHelper
import com.example.data.SettingsRepository
import com.example.data.ShizukuWindowMode
import com.example.data.SidebarSettings
import com.example.data.SidebarSide
import com.example.shizuku.ShizukuHelper
import com.example.ui.theme.BordeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class SidebarService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var windowManager: WindowManager
  private lateinit var settingsRepository: SettingsRepository
  private lateinit var appsRepository: InstalledAppsRepository

  private val settingsState = MutableStateFlow(SidebarSettings())
  private val pinnedAppsState = MutableStateFlow<List<AppInfo>>(emptyList())
  private val recentAppsState = MutableStateFlow<List<AppInfo>>(emptyList())
  private val isPanelClosingState = MutableStateFlow(false)
  private val isHandlePressedState = MutableStateFlow(false)
  private val isHandleDraggingState = MutableStateFlow(false)
  private val handlePullOffsetPxState = MutableStateFlow(0f)

  private val mainHandler = Handler(Looper.getMainLooper())
  private var longPressRunnable: Runnable? = null
  private val handleDimRunnable = Runnable {
    val view = handleView ?: return@Runnable
    if (panelRootView == null && !isHandleDraggingState.value && !isHandlePressedState.value) {
      view.animate()
        .alpha(HANDLE_AUTO_DIM_ALPHA)
        .setDuration(HANDLE_AUTO_DIM_DURATION_MS)
        .start()
    }
  }

  private var handleView: View? = null
  private var handleLayoutParams: WindowManager.LayoutParams? = null
  private var handleLifecycleOwner: OverlayLifecycleOwner? = null

  // Separate transparent scrim window to intercept outside taps.
  private var scrimView: View? = null

  // Tightly sized panel window hosting ComposeView with solid Material 3 Pixel UI styling.
  private var panelRootView: FrameLayout? = null
  private var panelLayoutParams: WindowManager.LayoutParams? = null
  private var panelLifecycleOwner: OverlayLifecycleOwner? = null

  private var lastLoadedPackages: List<String> = emptyList()
  private var isLandscape: Boolean = false

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    settingsRepository = SettingsRepository(applicationContext)
    appsRepository = InstalledAppsRepository(applicationContext)
    isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    createNotificationChannel()
    _isRunning.value = true

    serviceScope.launch {
      settingsRepository.settingsFlow.collectLatest { settings ->
        settingsState.value = settings
        syncPinnedAppsIfNeeded(settings.pinnedPackages)
        updateNotification(settings.isPaused)
        applyHandleVisibilityAndParams(settings)
        updatePanelAppearance(settings)
        if (settings.freeformWithShizukuEnabled && ShizukuHelper.isReady()) {
          ShizukuHelper.prebindUserService(applicationContext)
        }
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        serviceScope.launch {
          settingsRepository.setServiceEnabled(false)
          stopSelf()
        }
        return START_NOT_STICKY
      }
      ACTION_PAUSE -> {
        startForegroundSafe(isPaused = true)
        serviceScope.launch {
          settingsRepository.setPaused(true)
          closePanelImmediately()
          removeHandleView()
        }
        return START_STICKY
      }
      ACTION_RESUME -> {
        startForegroundSafe(isPaused = false)
        serviceScope.launch {
          settingsRepository.setPaused(false)
        }
        return START_STICKY
      }
      else -> {
        startForegroundSafe(isPaused = settingsState.value.isPaused)
        if (!PermissionHelper.hasOverlayPermission(this)) {
          stopSelf()
          return START_NOT_STICKY
        }
        applyHandleVisibilityAndParams(settingsState.value)
        return START_STICKY
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
    val settings = settingsState.value
    if (isLandscape && settings.hideInLandscape) {
      closePanelImmediately()
      cancelPendingLongPress()
      cancelHandleAutoDim()
      resetHandleGestureState()
      handleView?.let { view ->
        view.animate().cancel()
        view.visibility = View.GONE
      }
    } else {
      applyHandleVisibilityAndParams(settings)
      handleView?.let { view ->
        view.visibility = View.VISIBLE
        restoreHandleOpacity(view)
        scheduleHandleAutoDim()
        view.post { updateHandleGestureExclusion(view) }
      }
      updatePanelAppearance(settings)
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    cancelHandleAutoDim()
    closePanelImmediately()
    removeHandleView()
    ShizukuHelper.unbindUserService()
    serviceScope.cancel()
    _isRunning.value = false
    super.onDestroy()
  }

  private fun startForegroundSafe(isPaused: Boolean) {
    val notification = buildNotification(isPaused)
    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    } else {
      0
    }
    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
  }

  private suspend fun syncPinnedAppsIfNeeded(packageNames: List<String>) {
    if (packageNames == lastLoadedPackages && pinnedAppsState.value.isNotEmpty()) return
    if (packageNames.isEmpty()) {
      lastLoadedPackages = emptyList()
      pinnedAppsState.value = emptyList()
      return
    }
    lastLoadedPackages = packageNames
    val apps = withContext(Dispatchers.IO) {
      appsRepository.loadAppsByPackages(packageNames)
    }
    pinnedAppsState.value = apps
    val pinnedSet = apps.map { it.packageName }.toSet()
    recentAppsState.value = recentAppsState.value
      .filter { it.packageName !in pinnedSet }
      .distinctBy { it.packageName }
      .take(MAX_RECENT_APPS)
  }

  private fun applyHandleVisibilityAndParams(settings: SidebarSettings) {
    if (!PermissionHelper.hasOverlayPermission(this)) {
      removeHandleView()
      closePanelImmediately()
      return
    }
    if (settings.isPaused) {
      removeHandleView()
      return
    }
    if (isLandscape && settings.hideInLandscape) {
      closePanelImmediately()
      cancelPendingLongPress()
      cancelHandleAutoDim()
      resetHandleGestureState()
      handleView?.let { view ->
        view.animate().cancel()
        view.visibility = View.GONE
      }
      return
    }
    if (panelRootView != null) {
      removeHandleView()
    } else {
      if (handleView == null) {
        addHandleView(settings)
      } else {
        handleView?.visibility = View.VISIBLE
        updateHandleLayoutParams(settings)
      }
    }
  }

  private fun addHandleView(settings: SidebarSettings) {
    if (handleView != null || !PermissionHelper.hasOverlayPermission(this)) return

    val lifecycleOwner = OverlayLifecycleOwner().also { it.onCreate() }
    val params = createHandleLayoutParams(settings)

    val handleRoot = object : FrameLayout(this) {
      init {
        lifecycleOwner.attachTo(this)
        // Exclude the handle rect from Android's edge Back gesture (API 29+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            updateHandleGestureExclusion(view)
          }
        }
      }

      override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true

      override fun performClick(): Boolean {
        super.performClick()
        return true
      }
    }

    val composeView = ComposeView(this).apply {
      lifecycleOwner.attachTo(this)
      setContent {
        val currentSettings by settingsState.collectAsState()
        val isPressed by isHandlePressedState.collectAsState()
        val isDragging by isHandleDraggingState.collectAsState()
        val pullOffsetPx by handlePullOffsetPxState.collectAsState()
        BordeTheme {
          EdgeHandlePill(
            settings = currentSettings,
            isPressed = isPressed,
            isDragging = isDragging,
            pullOffsetPx = pullOffsetPx,
          )
        }
      }
    }

    handleRoot.addView(
      composeView,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.WRAP_CONTENT,
      ),
    )

    attachHandleTouchListener(handleRoot)

    handleRoot.alpha = 1.0f

    val added = runCatching {
      windowManager.addView(handleRoot, params)
    }.isSuccess

    if (added) {
      handleLifecycleOwner = lifecycleOwner
      handleView = handleRoot
      handleLayoutParams = params
      handleRoot.post { updateHandleGestureExclusion(handleRoot) }
      scheduleHandleAutoDim()
    } else {
      lifecycleOwner.onDestroy()
    }
  }

  private fun attachHandleTouchListener(view: View) {
    val cancelLongPressSlopPx = dpToPx(HANDLE_CANCEL_SLOP_DP)

    var downRawX = 0f
    var downRawY = 0f
    var dragStartCenterY = 0f
    var isDragging = false
    var openFired = false

    view.setOnTouchListener { target, event ->
      val settings = settingsState.value
      val isRight = settings.side == SidebarSide.RIGHT

      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          cancelPendingLongPress()
          cancelHandleAutoDimAndRestoreOpacity(target)
          downRawX = event.rawX
          downRawY = event.rawY
          isDragging = false
          openFired = false
          isHandlePressedState.value = true
          isHandleDraggingState.value = false
          handlePullOffsetPxState.value = 0f

          val screenHeight = currentScreenHeightPx().toFloat()
          val currentY = handleLayoutParams?.y ?: 0
          dragStartCenterY = (screenHeight / 2f) + currentY

          val runnable = Runnable {
            if (!openFired && handleView === target) {
              isDragging = true
              isHandleDraggingState.value = true
              handlePullOffsetPxState.value = 0f
              triggerHeavyClickHaptic(target)
            }
          }
          longPressRunnable = runnable
          mainHandler.postDelayed(runnable, HANDLE_LONG_PRESS_MS)
          true
        }

        MotionEvent.ACTION_MOVE -> {
          val deltaX = event.rawX - downRawX
          val deltaY = event.rawY - downRawY

          if (isDragging) {
            val params = handleLayoutParams ?: return@setOnTouchListener true
            val bounds = computeHandleVerticalBounds(settings)
            val newCenterY = (dragStartCenterY + deltaY).coerceIn(
              bounds.minCenterY,
              bounds.maxCenterY,
            )
            val newY = (newCenterY - bounds.screenHeight / 2f).roundToInt()
            if (params.y != newY) {
              params.y = newY
              runCatching {
                windowManager.updateViewLayout(target, params)
              }
              updateHandleGestureExclusion(target)
            }
          } else if (!openFired) {
            if (abs(deltaX) > cancelLongPressSlopPx || abs(deltaY) > cancelLongPressSlopPx) {
              cancelPendingLongPress()
            }
            handlePullOffsetPxState.value = deltaX

            val swipeOpenThresholdPx = dpToPx(settings.handleSensitivity.swipeOpenDp)
            val pulledInward = if (isRight) {
              deltaX < -swipeOpenThresholdPx
            } else {
              deltaX > swipeOpenThresholdPx
            }
            if (pulledInward) {
              openFired = true
              cancelPendingLongPress()
              cancelHandleAutoDim()
              triggerTickHaptic(target, HapticFeedbackConstants.CLOCK_TICK)
              resetHandleGestureState()
              mainHandler.post {
                if (panelRootView == null && !settingsState.value.isPaused) {
                  openPanel()
                }
              }
            }
          }
          true
        }

        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          cancelPendingLongPress()
          if (isDragging) {
            isDragging = false
            val params = handleLayoutParams
            if (params != null) {
              val bounds = computeHandleVerticalBounds(settings)
              val finalCenterY = (bounds.screenHeight / 2f) + params.y
              val normalized = (finalCenterY / bounds.screenHeight)
                .coerceIn(MIN_VERTICAL_POSITION, MAX_VERTICAL_POSITION)
              settingsState.value = settings.copy(verticalPosition = normalized)
              serviceScope.launch {
                settingsRepository.setVerticalPosition(normalized)
              }
              triggerTickHaptic(target, HapticFeedbackConstants.CLOCK_TICK)
              updateHandleGestureExclusion(target)
            }
          }
          resetHandleGestureState()
          if (!openFired && panelRootView == null) {
            scheduleHandleAutoDim()
          }
          // Do not open the panel on simple tap or after dragging.
          true
        }

        else -> false
      }
    }
  }

  private fun cancelPendingLongPress() {
    longPressRunnable?.let { mainHandler.removeCallbacks(it) }
    longPressRunnable = null
  }

  private fun scheduleHandleAutoDim() {
    cancelHandleAutoDim()
    if (handleView != null && panelRootView == null) {
      mainHandler.postDelayed(handleDimRunnable, HANDLE_AUTO_DIM_DELAY_MS)
    }
  }

  private fun cancelHandleAutoDim() {
    mainHandler.removeCallbacks(handleDimRunnable)
  }

  private fun restoreHandleOpacity(view: View?) {
    view?.animate()?.cancel()
    view?.alpha = 1.0f
  }

  private fun cancelHandleAutoDimAndRestoreOpacity(view: View? = handleView) {
    cancelHandleAutoDim()
    restoreHandleOpacity(view)
  }

  private fun resolveVibrator(): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      manager?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  private fun triggerTickHaptic(
    fallbackView: View? = null,
    fallbackHaptic: Int = HapticFeedbackConstants.CONTEXT_CLICK,
  ) {
    triggerPredefinedVibration(
      predefinedEffect = VibrationEffect.EFFECT_TICK,
      fallbackMs = 12L,
      fallbackView = fallbackView,
      fallbackHaptic = fallbackHaptic,
    )
  }

  private fun triggerHeavyClickHaptic(fallbackView: View? = null) {
    triggerPredefinedVibration(
      predefinedEffect = VibrationEffect.EFFECT_HEAVY_CLICK,
      fallbackMs = 24L,
      fallbackView = fallbackView,
      fallbackHaptic = HapticFeedbackConstants.LONG_PRESS,
    )
  }

  private fun triggerPredefinedVibration(
    predefinedEffect: Int,
    fallbackMs: Long,
    fallbackView: View? = null,
    fallbackHaptic: Int = HapticFeedbackConstants.CLOCK_TICK,
  ) {
    val vibrator = resolveVibrator()
    val vibrated = if (vibrator?.hasVibrator() == true) {
      runCatching {
        when {
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
            vibrator.vibrate(VibrationEffect.createPredefined(predefinedEffect))
          }
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
            vibrator.vibrate(
              VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE),
            )
          }
          else -> {
            @Suppress("DEPRECATION")
            vibrator.vibrate(fallbackMs)
          }
        }
        true
      }.getOrDefault(false)
    } else {
      false
    }

    if (!vibrated) {
      @Suppress("DEPRECATION")
      fallbackView?.performHapticFeedback(
        fallbackHaptic,
        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
      )
    }
  }

  private fun resetHandleGestureState() {
    isHandlePressedState.value = false
    isHandleDraggingState.value = false
    handlePullOffsetPxState.value = 0f
  }

  private fun updateHandleGestureExclusion(view: View) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val maxExclusionPx = dpToPx(200f).toInt()
    val w = view.width
    val h = view.height
    if (w > 0 && h > 0) {
      val clampedH = h.coerceAtMost(maxExclusionPx)
      val top = ((h - clampedH) / 2).coerceAtLeast(0)
      view.systemGestureExclusionRects = listOf(Rect(0, top, w, top + clampedH))
    }
  }

  private data class HandleVerticalBounds(
    val screenHeight: Float,
    val minCenterY: Float,
    val maxCenterY: Float,
  )

  private fun computeHandleVerticalBounds(settings: SidebarSettings): HandleVerticalBounds {
    val screenHeight = currentScreenHeightPx().coerceAtLeast(1).toFloat()
    val touchHeightPx = dpToPx(settings.handleHeightDp + 24f)
    val (safeTop, safeBottom) = currentVerticalSafeInsetsPx()

    val insetMinCenter = safeTop + touchHeightPx / 2f
    val insetMaxCenter = screenHeight - safeBottom - touchHeightPx / 2f

    val sliderMinCenter = screenHeight * MIN_VERTICAL_POSITION
    val sliderMaxCenter = screenHeight * MAX_VERTICAL_POSITION

    val minCenter = maxOf(insetMinCenter, sliderMinCenter)
    val maxCenter = minOf(insetMaxCenter, sliderMaxCenter)

    return if (minCenter <= maxCenter) {
      HandleVerticalBounds(screenHeight, minCenter, maxCenter)
    } else {
      val mid = screenHeight / 2f
      HandleVerticalBounds(screenHeight, mid, mid)
    }
  }

  private fun currentVerticalSafeInsetsPx(): Pair<Float, Float> {
    val extraMargin = dpToPx(8f)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
      )
      (insets.top + extraMargin) to (insets.bottom + extraMargin)
    } else {
      val statusId = resources.getIdentifier("status_bar_height", "dimen", "android")
      val navId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
      val top = if (statusId > 0) resources.getDimensionPixelSize(statusId).toFloat() else dpToPx(24f)
      val bottom = if (navId > 0) resources.getDimensionPixelSize(navId).toFloat() else dpToPx(24f)
      (top + extraMargin) to (bottom + extraMargin)
    }
  }

  private fun updateHandleLayoutParams(settings: SidebarSettings) {
    if (isHandleDraggingState.value) return
    val view = handleView ?: return
    val params = createHandleLayoutParams(settings)
    handleLayoutParams = params
    runCatching {
      windowManager.updateViewLayout(view, params)
    }
    updateHandleGestureExclusion(view)
  }

  private fun removeHandleView() {
    cancelPendingLongPress()
    cancelHandleAutoDim()
    resetHandleGestureState()
    val view = handleView ?: return
    view.animate().cancel()
    view.setOnTouchListener(null)
    runCatching {
      if (view.isAttachedToWindow) windowManager.removeView(view)
    }
    handleLifecycleOwner?.onDestroy()
    handleLifecycleOwner = null
    handleView = null
    handleLayoutParams = null
  }

  private fun createHandleLayoutParams(settings: SidebarSettings): WindowManager.LayoutParams {
    val bounds = computeHandleVerticalBounds(settings)
    val desiredCenterY = bounds.screenHeight * settings.verticalPosition
    val clampedCenterY = desiredCenterY.coerceIn(bounds.minCenterY, bounds.maxCenterY)
    val yOffset = (clampedCenterY - bounds.screenHeight / 2f).roundToInt()
    val gravityHorizontal = if (settings.side == SidebarSide.RIGHT) Gravity.END else Gravity.START

    return WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = gravityHorizontal or Gravity.CENTER_VERTICAL
      x = 0
      y = yOffset
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
  }

  private fun openPanel() {
    if (panelRootView != null || !PermissionHelper.hasOverlayPermission(this)) return

    removeHandleView()
    isPanelClosingState.value = false

    // Refresh up to 5 real recent apps from Shizuku (dumpsys activity recents)
    // with automatic UsageStatsManager fallback when Shizuku is unavailable.
    val pinnedPackages = pinnedAppsState.value
      .map { it.packageName }
      .toSet()
      .ifEmpty { settingsState.value.pinnedPackages.toSet() }
    serviceScope.launch {
      val loadedRecents = withContext(Dispatchers.IO) {
        if (ShizukuHelper.isReady()) {
          val shizukuRecentPackages = ShizukuHelper.getRunningRecentApps(
            context = applicationContext,
            limit = MAX_RECENT_APPS,
            excludedPackages = pinnedPackages,
          )
          if (shizukuRecentPackages.isNotEmpty()) {
            appsRepository.loadAppsByPackages(shizukuRecentPackages)
          } else {
            appsRepository.loadRecentApps(
              limit = MAX_RECENT_APPS,
              excludedPackages = pinnedPackages,
            )
          }
        } else {
          appsRepository.loadRecentApps(
            limit = MAX_RECENT_APPS,
            excludedPackages = pinnedPackages,
          )
        }
      }
      recentAppsState.value = loadedRecents
        .filter { it.packageName !in pinnedPackages }
        .distinctBy { it.packageName }
        .take(MAX_RECENT_APPS)
    }

    val currentSettings = settingsState.value
    val cornerRadiusPx = dpToPx(PANEL_CORNER_RADIUS_DP)

    // 1. Add unblurred transparent scrim window to catch taps outside the panel.
    val scrim = View(this).apply {
      setBackgroundColor(Color.TRANSPARENT)
      setOnClickListener { requestClosePanel() }
    }
    val scrimAdded = runCatching {
      windowManager.addView(scrim, createScrimLayoutParams())
    }.isSuccess
    if (scrimAdded) {
      scrimView = scrim
    }

    // 2. Add tightly sized panel window with rounded clipping. Solid Pixel UI styling is rendered in Compose.
    val lifecycleOwner = OverlayLifecycleOwner().also { it.onCreate() }
    val panelParams = createPanelLayoutParams(currentSettings)

    val rootContainer = FrameLayout(this).apply {
      lifecycleOwner.attachTo(this)
      background = createRoundedTransparentDrawable(cornerRadiusPx)
      outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
          outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
        }
      }
      clipToOutline = true
      elevation = dpToPx(PANEL_ELEVATION_DP)
      // Start off-screen/faded until the Compose spring frame drives its transform.
      alpha = 0f
    }

    val composeView = ComposeView(this).apply {
      lifecycleOwner.attachTo(this)
      setContent {
        val latestSettings by settingsState.collectAsState()
        val pinnedApps by pinnedAppsState.collectAsState()
        val recentApps by recentAppsState.collectAsState()
        val isClosing by isPanelClosingState.collectAsState()
        BordeTheme {
          EdgePanelOverlay(
            settings = latestSettings,
            pinnedApps = pinnedApps,
            recentApps = recentApps,
            isClosing = isClosing,
            onDismissRequest = { requestClosePanel() },
            onDismissFinished = { finishClosingPanel() },
            onAppLaunch = { app, mode -> launchAndCollapse(app, mode) },
            onRecentSwitch = { app -> switchToRecentAndCollapse(app) },
            onRecentForceStop = { app -> forceStopRecentApp(app) },
            onOpenSettings = {
              openStyleSettings()
            },
            onOpenAppPicker = {
              openAppPicker()
            },
            onTapHaptic = { view ->
              triggerTickHaptic(view, HapticFeedbackConstants.CONTEXT_CLICK)
            },
            onForceStopHaptic = { view ->
              triggerHeavyClickHaptic(view)
            },
            onPanelTransform = { translationX, scale, alpha ->
              rootContainer.translationX = translationX
              rootContainer.scaleX = scale
              rootContainer.scaleY = scale
              rootContainer.alpha = alpha
            },
          )
        }
      }
    }

    rootContainer.addView(
      composeView,
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.MATCH_PARENT,
      ),
    )

    val panelAdded = runCatching {
      windowManager.addView(rootContainer, panelParams)
    }.isSuccess

    if (panelAdded) {
      panelLifecycleOwner = lifecycleOwner
      panelRootView = rootContainer
      panelLayoutParams = panelParams
    } else {
      lifecycleOwner.onDestroy()
      removeScrimView()
      applyHandleVisibilityAndParams(currentSettings)
    }
  }

  private fun createScrimLayoutParams(): WindowManager.LayoutParams {
    return WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.FILL
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
  }

  private fun createPanelLayoutParams(settings: SidebarSettings): WindowManager.LayoutParams {
    val gravityHorizontal = if (settings.side == SidebarSide.RIGHT) Gravity.END else Gravity.START
    val sideMarginPx = dpToPx(PANEL_SIDE_MARGIN_DP).toInt()
    val panelHeightPx = (currentScreenHeightPx() * PANEL_HEIGHT_FRACTION).toInt().coerceAtLeast(1)

    return WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      panelHeightPx,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = gravityHorizontal or Gravity.CENTER_VERTICAL
      x = sideMarginPx
      y = 0
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
  }

  private fun updatePanelAppearance(settings: SidebarSettings) {
    val root = panelRootView ?: return
    val updatedParams = createPanelLayoutParams(settings)
    val existing = panelLayoutParams
    val layoutChanged = existing == null ||
      existing.gravity != updatedParams.gravity ||
      existing.x != updatedParams.x ||
      existing.y != updatedParams.y ||
      existing.height != updatedParams.height
    if (layoutChanged) {
      panelLayoutParams = updatedParams
      runCatching {
        windowManager.updateViewLayout(root, updatedParams)
      }
    }
  }

  private fun createRoundedTransparentDrawable(cornerRadiusPx: Float): GradientDrawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.RECTANGLE
      cornerRadius = cornerRadiusPx
      setColor(Color.TRANSPARENT)
    }
  }

  private fun requestClosePanel() {
    if (panelRootView == null || isPanelClosingState.value) return
    isPanelClosingState.value = true
  }

  private fun finishClosingPanel() {
    closePanelImmediately()
    applyHandleVisibilityAndParams(settingsState.value)
  }

  private fun closePanelImmediately() {
    panelRootView?.let { root ->
      runCatching {
        if (root.isAttachedToWindow) windowManager.removeView(root)
      }
    }
    panelLifecycleOwner?.onDestroy()
    panelLifecycleOwner = null
    panelRootView = null
    panelLayoutParams = null
    removeScrimView()
    isPanelClosingState.value = false
  }

  private fun removeScrimView() {
    val scrim = scrimView ?: return
    runCatching {
      if (scrim.isAttachedToWindow) windowManager.removeView(scrim)
    }
    scrimView = null
  }

  private fun launchAndCollapse(app: AppInfo, mode: LaunchMode) {
    val currentSettings = settingsState.value
    val useShizuku = currentSettings.freeformWithShizukuEnabled
    val shizukuMode = currentSettings.shizukuWindowMode
    requestClosePanel()

    if (useShizuku) {
      if (ShizukuHelper.isReady()) {
        serviceScope.launch(Dispatchers.IO) {
          val launched = ShizukuHelper.launchAppWithShizuku(
            context = applicationContext,
            packageName = app.packageName,
            windowMode = shizukuMode,
          )
          if (!launched) {
            withContext(Dispatchers.Main) {
              if (shizukuMode == ShizukuWindowMode.BUBBLE_EXPERIMENTAL) {
                Toast.makeText(
                  this@SidebarService,
                  getString(R.string.shizuku_bubble_blocked_fallback),
                  Toast.LENGTH_SHORT,
                ).show()
              }
              launchFullscreenFallback(app)
            }
          }
        }
      } else {
        launchFullscreenFallback(app)
      }
      return
    }

    val result = appsRepository.launchApp(app.packageName, mode)
    when {
      !result.launched -> {
        Toast.makeText(
          this,
          getString(R.string.overlay_launch_error, app.label),
          Toast.LENGTH_SHORT,
        ).show()
      }
      result.usedFallbackToFullscreen -> {
        Toast.makeText(
          this,
          getString(R.string.overlay_launch_fallback),
          Toast.LENGTH_SHORT,
        ).show()
      }
    }
  }

  private fun switchToRecentAndCollapse(app: AppInfo) {
    requestClosePanel()
    serviceScope.launch(Dispatchers.IO) {
      val switched = ShizukuHelper.switchToApp(applicationContext, app.packageName)
      if (!switched) {
        withContext(Dispatchers.Main) {
          launchFullscreenFallback(app)
        }
      }
    }
  }

  private fun forceStopRecentApp(app: AppInfo) {
    if (!ShizukuHelper.isReady()) {
      Toast.makeText(
        this,
        getString(R.string.overlay_force_stop_requires_shizuku),
        Toast.LENGTH_SHORT,
      ).show()
      return
    }
    serviceScope.launch(Dispatchers.IO) {
      val stopped = ShizukuHelper.forceStopApp(applicationContext, app.packageName)
      withContext(Dispatchers.Main) {
        if (stopped) {
          recentAppsState.value = recentAppsState.value
            .filterNot { it.packageName == app.packageName }
          triggerTickHaptic()
          Toast.makeText(
            this@SidebarService,
            getString(R.string.overlay_force_stop_success, app.label),
            Toast.LENGTH_SHORT,
          ).show()
        } else {
          Toast.makeText(
            this@SidebarService,
            getString(R.string.overlay_force_stop_error, app.label),
            Toast.LENGTH_SHORT,
          ).show()
        }
      }
    }
  }

  private fun launchFullscreenFallback(app: AppInfo) {
    val fallbackResult = appsRepository.launchApp(app.packageName, LaunchMode.FULLSCREEN)
    if (!fallbackResult.launched) {
      Toast.makeText(
        this,
        getString(R.string.overlay_launch_error, app.label),
        Toast.LENGTH_SHORT,
      ).show()
    }
  }

  private fun openStyleSettings() {
    val intent = Intent(this, MainActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      putExtra(EXTRA_OPEN_STYLE_TAB, true)
    }
    closePanelImmediately()
    applyHandleVisibilityAndParams(settingsState.value)
    startActivity(intent)
  }

  private fun openAppPicker() {
    val intent = Intent(this, MainActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      putExtra(EXTRA_OPEN_APP_PICKER, true)
    }
    closePanelImmediately()
    applyHandleVisibilityAndParams(settingsState.value)
    startActivity(intent)
  }

  private fun dpToPx(dp: Float): Float = dp * resources.displayMetrics.density

  private fun currentScreenHeightPx(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      windowManager.currentWindowMetrics.bounds.height()
    } else {
      val metrics = DisplayMetrics()
      @Suppress("DEPRECATION")
      windowManager.defaultDisplay.getRealMetrics(metrics)
      metrics.heightPixels
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.notif_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.notif_channel_desc)
        setShowBadge(false)
        lockscreenVisibility = Notification.VISIBILITY_PRIVATE
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun updateNotification(isPaused: Boolean) {
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(NOTIFICATION_ID, buildNotification(isPaused))
  }

  private fun buildNotification(isPaused: Boolean): Notification {
    val openAppIntent = PendingIntent.getActivity(
      this,
      10,
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pauseResumeAction = if (isPaused) {
      NotificationCompat.Action.Builder(
        0,
        getString(R.string.notif_action_resume),
        serviceActionPendingIntent(ACTION_RESUME, 11),
      ).build()
    } else {
      NotificationCompat.Action.Builder(
        0,
        getString(R.string.notif_action_pause),
        serviceActionPendingIntent(ACTION_PAUSE, 12),
      ).build()
    }

    val stopAction = NotificationCompat.Action.Builder(
      0,
      getString(R.string.notif_action_stop),
      serviceActionPendingIntent(ACTION_STOP, 13),
    ).build()

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_borde)
      .setContentTitle(
        getString(if (isPaused) R.string.notif_title_paused else R.string.notif_title_active),
      )
      .setContentText(
        getString(if (isPaused) R.string.notif_text_paused else R.string.notif_text_active),
      )
      .setOngoing(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setContentIntent(openAppIntent)
      .addAction(pauseResumeAction)
      .addAction(stopAction)
      .build()
  }

  private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
    val intent = Intent(this, SidebarService::class.java).apply {
      this.action = action
    }
    return PendingIntent.getService(
      this,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  companion object {
    private const val CHANNEL_ID = "borde_sidebar_channel"
    private const val NOTIFICATION_ID = 4201

    private const val PANEL_CORNER_RADIUS_DP = 28f
    private const val PANEL_SIDE_MARGIN_DP = 12f
    private const val PANEL_ELEVATION_DP = 4f
    private const val PANEL_HEIGHT_FRACTION = 0.80f
    private const val MAX_RECENT_APPS = 5

    private const val HANDLE_LONG_PRESS_MS = 350L
    private const val HANDLE_AUTO_DIM_DELAY_MS = 3000L
    private const val HANDLE_AUTO_DIM_DURATION_MS = 400L
    private const val HANDLE_AUTO_DIM_ALPHA = 0.28f
    private const val HANDLE_CANCEL_SLOP_DP = 14f
    private const val MIN_VERTICAL_POSITION = 0.12f
    private const val MAX_VERTICAL_POSITION = 0.88f

    const val EXTRA_OPEN_APP_PICKER = "OPEN_APP_PICKER"
    const val EXTRA_OPEN_STYLE_TAB = "OPEN_STYLE_TAB"

    const val ACTION_START = "com.example.action.START_SIDEBAR"
    const val ACTION_PAUSE = "com.example.action.PAUSE_SIDEBAR"
    const val ACTION_RESUME = "com.example.action.RESUME_SIDEBAR"
    const val ACTION_STOP = "com.example.action.STOP_SIDEBAR"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      val intent = Intent(context, SidebarService::class.java).apply {
        action = ACTION_START
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun pause(context: Context) {
      if (!_isRunning.value) return
      val intent = Intent(context, SidebarService::class.java).apply {
        action = ACTION_PAUSE
      }
      context.startService(intent)
    }

    fun resume(context: Context) {
      if (!PermissionHelper.hasOverlayPermission(context)) return
      val intent = Intent(context, SidebarService::class.java).apply {
        action = ACTION_RESUME
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      if (!_isRunning.value) return
      val intent = Intent(context, SidebarService::class.java).apply {
        action = ACTION_STOP
      }
      context.startService(intent)
    }
  }
}
