package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.bordeDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "borde_sidebar_prefs"
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val IS_SERVICE_ENABLED = booleanPreferencesKey("is_service_enabled")
    val IS_PAUSED = booleanPreferencesKey("is_paused")
    val SIDE = stringPreferencesKey("sidebar_side")
    val VERTICAL_POSITION = floatPreferencesKey("vertical_position")
    val HANDLE_HEIGHT_DP = floatPreferencesKey("handle_height_dp")
    val HANDLE_THICKNESS_DP = floatPreferencesKey("handle_thickness_dp")
    val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
    val HANDLE_SENSITIVITY = stringPreferencesKey("handle_sensitivity")
    val SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
    val HIDE_IN_LANDSCAPE = booleanPreferencesKey("hide_in_landscape")
    val FREEFORM_WITH_SHIZUKU = booleanPreferencesKey("freeform_with_shizuku")
    val SHIZUKU_WINDOW_MODE = stringPreferencesKey("shizuku_window_mode")
    val PANEL_LAYOUT = stringPreferencesKey("panel_layout")
    val DEFAULT_LAUNCH_MODE = stringPreferencesKey("default_launch_mode")
    val PER_APP_LAUNCH_MODES = stringPreferencesKey("per_app_launch_modes_json")
    val PINNED_PACKAGES = stringPreferencesKey("pinned_packages_json")
  }

  val settingsFlow: Flow<SidebarSettings> = context.bordeDataStore.data
    .catch { exception ->
      if (exception is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
      else throw exception
    }
    .map { prefs ->
      SidebarSettings(
        isServiceEnabled = prefs[Keys.IS_SERVICE_ENABLED] ?: false,
        isPaused = prefs[Keys.IS_PAUSED] ?: false,
        side = runCatching {
          SidebarSide.valueOf(prefs[Keys.SIDE] ?: SidebarSide.RIGHT.name)
        }.getOrDefault(SidebarSide.RIGHT),
        verticalPosition = (prefs[Keys.VERTICAL_POSITION] ?: 0.55f).coerceIn(0.12f, 0.88f),
        handleHeightDp = (prefs[Keys.HANDLE_HEIGHT_DP] ?: 75f).coerceIn(56f, 180f),
        handleThicknessDp = (prefs[Keys.HANDLE_THICKNESS_DP] ?: 10f).coerceIn(4f, 18f),
        handleOpacity = (prefs[Keys.HANDLE_OPACITY] ?: 0.70f).coerceIn(0.20f, 1.0f),
        handleSensitivity = runCatching {
          HandleSensitivity.valueOf(prefs[Keys.HANDLE_SENSITIVITY] ?: HandleSensitivity.MEDIUM.name)
        }.getOrDefault(HandleSensitivity.MEDIUM),
        showAppLabels = prefs[Keys.SHOW_APP_LABELS] ?: true,
        hideInLandscape = prefs[Keys.HIDE_IN_LANDSCAPE] ?: true,
        freeformWithShizukuEnabled = prefs[Keys.FREEFORM_WITH_SHIZUKU] ?: false,
        shizukuWindowMode = runCatching {
          ShizukuWindowMode.valueOf(
            prefs[Keys.SHIZUKU_WINDOW_MODE] ?: ShizukuWindowMode.FREEFORM.name,
          )
        }.getOrDefault(ShizukuWindowMode.FREEFORM),
        panelLayout = runCatching {
          PanelLayout.valueOf(prefs[Keys.PANEL_LAYOUT] ?: PanelLayout.LIST.name)
        }.getOrDefault(PanelLayout.LIST),
        defaultLaunchMode = runCatching {
          LaunchMode.valueOf(prefs[Keys.DEFAULT_LAUNCH_MODE] ?: LaunchMode.FULLSCREEN.name)
        }.getOrDefault(LaunchMode.FULLSCREEN),
        perAppLaunchModes = decodeLaunchModes(prefs[Keys.PER_APP_LAUNCH_MODES]),
        pinnedPackages = decodePackageList(prefs[Keys.PINNED_PACKAGES]),
      )
    }

  suspend fun setServiceEnabled(enabled: Boolean) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.IS_SERVICE_ENABLED] = enabled
      if (enabled) prefs[Keys.IS_PAUSED] = false
    }
  }

  suspend fun setPaused(paused: Boolean) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.IS_PAUSED] = paused
    }
  }

  suspend fun setSide(side: SidebarSide) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.SIDE] = side.name
    }
  }

  suspend fun setVerticalPosition(position: Float) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.VERTICAL_POSITION] = position.coerceIn(0.12f, 0.88f)
    }
  }

  suspend fun setHandleHeightDp(heightDp: Float) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.HANDLE_HEIGHT_DP] = heightDp.coerceIn(56f, 180f)
    }
  }

  suspend fun setHandleThicknessDp(thicknessDp: Float) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.HANDLE_THICKNESS_DP] = thicknessDp.coerceIn(4f, 18f)
    }
  }

  suspend fun setHandleOpacity(opacity: Float) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.HANDLE_OPACITY] = opacity.coerceIn(0.20f, 1.0f)
    }
  }

  suspend fun setHandleSensitivity(sensitivity: HandleSensitivity) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.HANDLE_SENSITIVITY] = sensitivity.name
    }
  }

  suspend fun setShowAppLabels(show: Boolean) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.SHOW_APP_LABELS] = show
    }
  }

  suspend fun setHideInLandscape(hide: Boolean) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.HIDE_IN_LANDSCAPE] = hide
    }
  }

  suspend fun setFreeformWithShizukuEnabled(enabled: Boolean) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.FREEFORM_WITH_SHIZUKU] = enabled
    }
  }

  suspend fun setShizukuWindowMode(mode: ShizukuWindowMode) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.SHIZUKU_WINDOW_MODE] = mode.name
    }
  }

  suspend fun setPanelLayout(layout: PanelLayout) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.PANEL_LAYOUT] = layout.name
    }
  }

  suspend fun setDefaultLaunchMode(mode: LaunchMode) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.DEFAULT_LAUNCH_MODE] = mode.name
    }
  }

  suspend fun setPerAppLaunchMode(packageName: String, mode: LaunchMode?) {
    context.bordeDataStore.edit { prefs ->
      val current = decodeLaunchModes(prefs[Keys.PER_APP_LAUNCH_MODES]).toMutableMap()
      if (mode == null) {
        current.remove(packageName)
      } else {
        current[packageName] = mode
      }
      prefs[Keys.PER_APP_LAUNCH_MODES] = encodeLaunchModes(current)
    }
  }

  suspend fun togglePinnedPackage(packageName: String) {
    context.bordeDataStore.edit { prefs ->
      val current = decodePackageList(prefs[Keys.PINNED_PACKAGES]).toMutableList()
      if (current.contains(packageName)) {
        current.remove(packageName)
      } else {
        current.add(packageName)
      }
      prefs[Keys.PINNED_PACKAGES] = encodePackageList(current)
    }
  }

  suspend fun removePinnedPackage(packageName: String) {
    context.bordeDataStore.edit { prefs ->
      val current = decodePackageList(prefs[Keys.PINNED_PACKAGES]).toMutableList()
      current.remove(packageName)
      prefs[Keys.PINNED_PACKAGES] = encodePackageList(current)
    }
  }

  suspend fun movePinnedPackage(packageName: String, delta: Int) {
    context.bordeDataStore.edit { prefs ->
      val current = decodePackageList(prefs[Keys.PINNED_PACKAGES]).toMutableList()
      val fromIndex = current.indexOf(packageName)
      if (fromIndex == -1) return@edit
      val toIndex = (fromIndex + delta).coerceIn(0, current.lastIndex)
      if (fromIndex == toIndex) return@edit
      val item = current.removeAt(fromIndex)
      current.add(toIndex, item)
      prefs[Keys.PINNED_PACKAGES] = encodePackageList(current)
    }
  }

  suspend fun setPinnedPackages(packages: List<String>) {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.PINNED_PACKAGES] = encodePackageList(packages.distinct())
    }
  }

  suspend fun resetVisualStyle() {
    context.bordeDataStore.edit { prefs ->
      prefs[Keys.SIDE] = SidebarSide.RIGHT.name
      prefs[Keys.VERTICAL_POSITION] = 0.55f
      prefs[Keys.HANDLE_HEIGHT_DP] = 75f
      prefs[Keys.HANDLE_THICKNESS_DP] = 10f
      prefs[Keys.HANDLE_OPACITY] = 0.70f
      prefs[Keys.HANDLE_SENSITIVITY] = HandleSensitivity.MEDIUM.name
      prefs[Keys.SHOW_APP_LABELS] = true
      prefs[Keys.HIDE_IN_LANDSCAPE] = true
      prefs[Keys.FREEFORM_WITH_SHIZUKU] = false
      prefs[Keys.SHIZUKU_WINDOW_MODE] = ShizukuWindowMode.FREEFORM.name
      prefs[Keys.PANEL_LAYOUT] = PanelLayout.LIST.name
      prefs[Keys.DEFAULT_LAUNCH_MODE] = LaunchMode.FULLSCREEN.name
    }
  }

  private fun encodePackageList(packages: List<String>): String {
    val array = JSONArray()
    packages.forEach { array.put(it) }
    return array.toString()
  }

  private fun decodePackageList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val pkg = array.optString(i)
          if (pkg.isNotBlank() && !contains(pkg)) add(pkg)
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun encodeLaunchModes(modes: Map<String, LaunchMode>): String {
    val obj = JSONObject()
    modes.forEach { (pkg, mode) -> obj.put(pkg, mode.name) }
    return obj.toString()
  }

  private fun decodeLaunchModes(raw: String?): Map<String, LaunchMode> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      val result = mutableMapOf<String, LaunchMode>()
      val keys = obj.keys()
      while (keys.hasNext()) {
        val pkg = keys.next()
        val value = obj.optString(pkg)
        val parsed = runCatching { LaunchMode.valueOf(value) }.getOrNull()
        if (pkg.isNotBlank() && parsed != null) {
          result[pkg] = parsed
        }
      }
      result
    }.getOrDefault(emptyMap())
  }
}
