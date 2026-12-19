package com.example.data

enum class SidebarSide {
  LEFT,
  RIGHT,
}

enum class PanelLayout {
  LIST,
  GRID,
}

enum class LaunchMode {
  FULLSCREEN,
  BUBBLE;

  fun alternate(): LaunchMode = when (this) {
    FULLSCREEN -> BUBBLE
    BUBBLE -> FULLSCREEN
  }
}

enum class ShizukuWindowMode {
  FREEFORM,
  BUBBLE_EXPERIMENTAL,
}

enum class HandleSensitivity(
  val level: Int,
  val touchWidthDp: Float,
  val swipeOpenDp: Float,
) {
  LOW(level = 0, touchWidthDp = 24f, swipeOpenDp = 32f),
  MEDIUM(level = 1, touchWidthDp = 34f, swipeOpenDp = 24f),
  HIGH(level = 2, touchWidthDp = 48f, swipeOpenDp = 16f);

  companion object {
    fun fromLevel(level: Int): HandleSensitivity {
      return entries.firstOrNull { it.level == level } ?: MEDIUM
    }
  }
}

data class LaunchResult(
  val launched: Boolean,
  val usedFallbackToFullscreen: Boolean = false,
)

data class SidebarSettings(
  val isServiceEnabled: Boolean = false,
  val isPaused: Boolean = false,
  val side: SidebarSide = SidebarSide.RIGHT,
  val verticalPosition: Float = 0.55f,
  val handleHeightDp: Float = 75f,
  val handleThicknessDp: Float = 10f,
  val handleOpacity: Float = 0.70f,
  val handleSensitivity: HandleSensitivity = HandleSensitivity.MEDIUM,
  val showAppLabels: Boolean = true,
  val hideInLandscape: Boolean = true,
  val freeformWithShizukuEnabled: Boolean = false,
  val shizukuWindowMode: ShizukuWindowMode = ShizukuWindowMode.FREEFORM,
  val panelLayout: PanelLayout = PanelLayout.LIST,
  val defaultLaunchMode: LaunchMode = LaunchMode.FULLSCREEN,
  val perAppLaunchModes: Map<String, LaunchMode> = emptyMap(),
  val pinnedPackages: List<String> = emptyList(),
) {
  fun effectiveLaunchModeFor(packageName: String): LaunchMode {
    return perAppLaunchModes[packageName] ?: defaultLaunchMode
  }
}
