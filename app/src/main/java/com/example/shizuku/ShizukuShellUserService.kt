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
}
