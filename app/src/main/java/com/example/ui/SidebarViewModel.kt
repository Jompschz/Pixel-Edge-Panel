package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppInfo
import com.example.data.HandleSensitivity
import com.example.data.InstalledAppsRepository
import com.example.data.LaunchMode
import com.example.data.LaunchResult
import com.example.data.PanelLayout
import com.example.data.PermissionHelper
import com.example.data.SettingsRepository
import com.example.data.ShizukuWindowMode
import com.example.data.SidebarSettings
import com.example.data.SidebarSide
import com.example.service.SidebarService
import com.example.shizuku.ShizukuHelper
import com.example.shizuku.ShizukuStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

data class MainUiState(
  val settings: SidebarSettings = SidebarSettings(),
  val installedApps: List<AppInfo> = emptyList(),
  val pinnedApps: List<AppInfo> = emptyList(),
  val filteredApps: List<AppInfo> = emptyList(),
  val searchQuery: String = "",
  val hasOverlayPermission: Boolean = false,
  val hasNotificationPermission: Boolean = false,
  val hasUsageStatsPermission: Boolean = false,
  val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
  val isServiceRunning: Boolean = false,
  val isLoadingApps: Boolean = true,
)

class SidebarViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext
  private val settingsRepository = SettingsRepository(appContext)
  private val appsRepository = InstalledAppsRepository(appContext)

  private val installedAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
  private val isLoadingAppsFlow = MutableStateFlow(true)
  private val searchQueryFlow = MutableStateFlow("")
  private val overlayPermFlow = MutableStateFlow(PermissionHelper.hasOverlayPermission(appContext))
  private val notifPermFlow = MutableStateFlow(PermissionHelper.hasNotificationPermission(appContext))
  private val usageStatsPermFlow = MutableStateFlow(PermissionHelper.hasUsageStatsPermission(appContext))
  private val shizukuStatusFlow = MutableStateFlow(ShizukuHelper.getStatus())

  private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
    refreshShizukuStatus()
  }
  private val binderDeadListener = Shizuku.OnBinderDeadListener {
    refreshShizukuStatus()
  }
  private val shizukuPermissionResultListener =
    Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
      if (requestCode == ShizukuHelper.REQUEST_CODE_SHIZUKU) {
        refreshShizukuStatus()
      }
    }

  private val permissionAndServiceFlow = combine(
    overlayPermFlow,
    notifPermFlow,
    usageStatsPermFlow,
    SidebarService.isRunning,
    shizukuStatusFlow,
  ) { overlay, notif, usage, running, shizukuStatus ->
    StatusSnapshot(
      hasOverlayPermission = overlay,
      hasNotificationPermission = notif,
      hasUsageStatsPermission = usage,
      isServiceRunning = running,
      shizukuStatus = shizukuStatus,
    )
  }

  val uiState: StateFlow<MainUiState> = combine(
    settingsRepository.settingsFlow,
    installedAppsFlow,
    isLoadingAppsFlow,
    searchQueryFlow,
    permissionAndServiceFlow,
  ) { settings, installed, loading, query, status ->
    val appMap = installed.associateBy { it.packageName }
    val pinned = settings.pinnedPackages.mapNotNull { pkg -> appMap[pkg] }
    val trimmed = query.trim().lowercase()
    val filtered = if (trimmed.isEmpty()) {
      installed
    } else {
      installed.filter {
        it.label.lowercase().contains(trimmed) ||
          it.packageName.lowercase().contains(trimmed)
      }
    }

    MainUiState(
      settings = settings,
      installedApps = installed,
      pinnedApps = pinned,
      filteredApps = filtered,
      searchQuery = query,
      hasOverlayPermission = status.hasOverlayPermission,
      hasNotificationPermission = status.hasNotificationPermission,
      hasUsageStatsPermission = status.hasUsageStatsPermission,
      shizukuStatus = status.shizukuStatus,
      isServiceRunning = status.isServiceRunning,
      isLoadingApps = loading,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = MainUiState(
      hasOverlayPermission = overlayPermFlow.value,
      hasNotificationPermission = notifPermFlow.value,
      hasUsageStatsPermission = usageStatsPermFlow.value,
      shizukuStatus = shizukuStatusFlow.value,
      isServiceRunning = SidebarService.isRunning.value,
    ),
  )

  init {
    registerShizukuListeners()
    refreshInstalledApps()
  }

  override fun onCleared() {
    unregisterShizukuListeners()
    super.onCleared()
  }

  private fun registerShizukuListeners() {
    runCatching {
      Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
      Shizuku.addBinderDeadListener(binderDeadListener)
      Shizuku.addRequestPermissionResultListener(shizukuPermissionResultListener)
    }
  }

  private fun unregisterShizukuListeners() {
    runCatching {
      Shizuku.removeBinderReceivedListener(binderReceivedListener)
      Shizuku.removeBinderDeadListener(binderDeadListener)
      Shizuku.removeRequestPermissionResultListener(shizukuPermissionResultListener)
    }
  }

  fun refreshShizukuStatus() {
    val status = ShizukuHelper.getStatus()
    shizukuStatusFlow.value = status
    if (status == ShizukuStatus.READY && uiState.value.settings.freeformWithShizukuEnabled) {
      ShizukuHelper.prebindUserService(appContext)
    }
  }

  fun requestShizukuPermission() {
    val requested = ShizukuHelper.requestPermission()
    if (!requested) {
      refreshShizukuStatus()
    }
  }

  fun refreshPermissions() {
    overlayPermFlow.value = PermissionHelper.hasOverlayPermission(appContext)
    notifPermFlow.value = PermissionHelper.hasNotificationPermission(appContext)
    usageStatsPermFlow.value = PermissionHelper.hasUsageStatsPermission(appContext)
    refreshShizukuStatus()
  }

  fun refreshInstalledApps() {
    viewModelScope.launch {
      isLoadingAppsFlow.value = true
      installedAppsFlow.value = appsRepository.loadLaunchableApps()
      isLoadingAppsFlow.value = false
    }
  }

  /**
   * Attempts to enable or disable the overlay foreground service.
   * Returns false if overlay permission is missing so the UI can guide the user.
   */
  fun setServiceEnabled(enabled: Boolean): Boolean {
    if (enabled && !PermissionHelper.hasOverlayPermission(appContext)) {
      overlayPermFlow.value = false
      return false
    }
    viewModelScope.launch {
      settingsRepository.setServiceEnabled(enabled)
      if (enabled) {
        SidebarService.start(appContext)
      } else {
        SidebarService.stop(appContext)
      }
    }
    return true
  }

  fun togglePause() {
    val currentlyPaused = uiState.value.settings.isPaused
    if (!currentlyPaused) {
      SidebarService.pause(appContext)
    } else {
      SidebarService.resume(appContext)
    }
  }

  fun stopService() {
    viewModelScope.launch {
      settingsRepository.setServiceEnabled(false)
      SidebarService.stop(appContext)
    }
  }

  fun updateSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun togglePinnedApp(packageName: String) {
    viewModelScope.launch {
      settingsRepository.togglePinnedPackage(packageName)
    }
  }

  fun removePinnedApp(packageName: String) {
    viewModelScope.launch {
      settingsRepository.removePinnedPackage(packageName)
    }
  }

  fun movePinnedAppUp(packageName: String) {
    viewModelScope.launch {
      settingsRepository.movePinnedPackage(packageName, -1)
    }
  }

  fun movePinnedAppDown(packageName: String) {
    viewModelScope.launch {
      settingsRepository.movePinnedPackage(packageName, 1)
    }
  }

  fun reorderPinnedApps(packages: List<String>) {
    viewModelScope.launch {
      settingsRepository.setPinnedPackages(packages)
    }
  }

  fun setSide(side: SidebarSide) {
    viewModelScope.launch { settingsRepository.setSide(side) }
  }

  fun setVerticalPosition(position: Float) {
    viewModelScope.launch { settingsRepository.setVerticalPosition(position) }
  }

  fun setHandleHeight(heightDp: Float) {
    viewModelScope.launch { settingsRepository.setHandleHeightDp(heightDp) }
  }

  fun setHandleThickness(thicknessDp: Float) {
    viewModelScope.launch { settingsRepository.setHandleThicknessDp(thicknessDp) }
  }

  fun setHandleOpacity(opacity: Float) {
    viewModelScope.launch { settingsRepository.setHandleOpacity(opacity) }
  }

  fun setHandleSensitivity(sensitivity: HandleSensitivity) {
    viewModelScope.launch { settingsRepository.setHandleSensitivity(sensitivity) }
  }

  fun setShowAppLabels(show: Boolean) {
    viewModelScope.launch { settingsRepository.setShowAppLabels(show) }
  }

  fun setHideInLandscape(hide: Boolean) {
    viewModelScope.launch { settingsRepository.setHideInLandscape(hide) }
  }

  fun setFreeformWithShizukuEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setFreeformWithShizukuEnabled(enabled)
      if (enabled && ShizukuHelper.isReady()) {
        ShizukuHelper.prebindUserService(appContext)
      }
    }
  }

  fun setShizukuWindowMode(mode: ShizukuWindowMode) {
    viewModelScope.launch {
      settingsRepository.setShizukuWindowMode(mode)
    }
  }

  fun setPanelLayout(layout: PanelLayout) {
    viewModelScope.launch { settingsRepository.setPanelLayout(layout) }
  }

  fun setDefaultLaunchMode(mode: LaunchMode) {
    viewModelScope.launch { settingsRepository.setDefaultLaunchMode(mode) }
  }

  fun togglePerAppLaunchMode(packageName: String) {
    val currentSettings = uiState.value.settings
    val effective = currentSettings.effectiveLaunchModeFor(packageName)
    val next = effective.alternate()
    viewModelScope.launch {
      settingsRepository.setPerAppLaunchMode(
        packageName = packageName,
        mode = if (next == currentSettings.defaultLaunchMode) null else next,
      )
    }
  }

  fun resetVisualStyle() {
    viewModelScope.launch { settingsRepository.resetVisualStyle() }
  }

  fun launchApp(packageName: String): LaunchResult {
    val mode = uiState.value.settings.effectiveLaunchModeFor(packageName)
    return appsRepository.launchApp(packageName, mode)
  }

  private data class StatusSnapshot(
    val hasOverlayPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasUsageStatsPermission: Boolean,
    val isServiceRunning: Boolean,
    val shizukuStatus: ShizukuStatus,
  )
}
