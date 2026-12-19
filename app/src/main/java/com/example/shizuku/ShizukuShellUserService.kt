package com.example.shizuku

import android.content.Context
import androidx.annotation.Keep
import kotlin.system.exitProcess

@Keep
class ShizukuShellUserService : IShizukuShellService.Stub {

  constructor() : super()

  @Suppress("UNUSED_PARAMETER")
  constructor(context: Context) : super()

  override fun destroy() {
    exitProcess(0)
  }

  override fun launchFreeform(componentName: String): Boolean {
    if (componentName.isBlank()) return false
    return try {
      val process = ProcessBuilder(
        "am",
        "start",
        "--windowingMode",
        "5",
        "-n",
        componentName,
      )
        .redirectErrorStream(true)
        .start()
      process.waitFor() == 0
    } catch (_: Throwable) {
      false
    }
  }

  /**
   * Probes whether the device's ActivityManager shell exposes a bubble launch flag
   * (on standard Android 17, App Bubbles are restricted to SystemUI / default launcher
   * and neither `cmd activity` nor `am start` supports `--bubble` without SYSTEM_UI).
   */
  override fun launchBubbleExperimental(componentName: String): Boolean {
    if (componentName.isBlank()) return false
    return try {
      if (!supportsCmdActivityBubbleFlag()) {
        return false
      }
      val process = ProcessBuilder(
        "cmd",
        "activity",
        "start-activity",
        "--bubble",
        "-n",
        componentName,
      )
        .redirectErrorStream(true)
        .start()
      val output = process.inputStream.bufferedReader().use { it.readText() }
      val exitCode = process.waitFor()
      exitCode == 0 &&
        !output.contains("Unknown option", ignoreCase = true) &&
        !output.contains("Error", ignoreCase = true) &&
        !output.contains("SecurityException", ignoreCase = true)
    } catch (_: Throwable) {
      false
    }
  }

  override fun dumpActivityRecents(): String {
    return try {
      val process = ProcessBuilder("dumpsys", "activity", "recents")
        .redirectErrorStream(true)
        .start()
      val output = process.inputStream.bufferedReader().use { it.readText() }
      process.waitFor()
      output
    } catch (_: Throwable) {
      ""
    }
  }

  override fun switchToApp(componentName: String): Boolean {
    if (componentName.isBlank()) return false
    return try {
      val process = ProcessBuilder(
        "am",
        "start",
        "--activity-reorder-to-front",
        "-n",
        componentName,
      )
        .redirectErrorStream(true)
        .start()
      process.waitFor() == 0
    } catch (_: Throwable) {
      false
    }
  }

  override fun forceStopApp(packageName: String): Boolean {
    if (packageName.isBlank()) return false
    return try {
      val process = ProcessBuilder("am", "force-stop", packageName)
        .redirectErrorStream(true)
        .start()
      process.waitFor() == 0
    } catch (_: Throwable) {
      false
    }
  }

  private fun supportsCmdActivityBubbleFlag(): Boolean {
    return try {
      val helpProcess = ProcessBuilder("cmd", "activity", "start-activity", "--help")
        .redirectErrorStream(true)
        .start()
      val helpText = helpProcess.inputStream.bufferedReader().use { it.readText() }
      helpProcess.waitFor()
      helpText.contains("--bubble", ignoreCase = true)
    } catch (_: Throwable) {
      false
    }
  }
}
