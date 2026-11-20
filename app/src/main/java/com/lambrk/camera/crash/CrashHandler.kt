package com.lambrk.camera.crash

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Process
import kotlin.system.exitProcess

/** Catches uncaught exceptions and shows [CrashActivity] (which runs in its own process). */
object CrashHandler {
    const val EXTRA_TRACE = "trace"

    /** Application.getProcessName() needs API 28, so read /proc on older versions. */
    private fun currentProcessName(app: Application): String =
        if (Build.VERSION.SDK_INT >= 28) Application.getProcessName().orEmpty()
        else try {
            java.io.File("/proc/self/cmdline").readText().trim { it == '\u0000' }
        } catch (e: Exception) {
            app.packageName
        }

    fun install(app: Application) {
        // The crash screen runs in the ":crash" process; don't hook it, to avoid crash loops.
        if (currentProcessName(app).endsWith(":crash")) return

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val trace = "Thread: ${thread.name}\n" + error.stackTraceToString()
                app.startActivity(
                    Intent(app, CrashActivity::class.java)
                        .putExtra(EXTRA_TRACE, trace.take(10_000)) // keep well under the Binder limit
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            } catch (e: Throwable) {
                previous?.uncaughtException(thread, error)
                return@setDefaultUncaughtExceptionHandler
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }
}
