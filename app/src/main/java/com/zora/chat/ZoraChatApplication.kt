package com.zora.chat

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.util.Log

class ZoraChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("zora_crash_report", MODE_PRIVATE)
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                prefs.edit()
                    .putString("last_crash", "Thread: \${thread.name}\n\${Log.getStackTraceString(error)}".take(12000))
                    .putLong("crash_time", System.currentTimeMillis())
                    .commit()
            } catch (_: Exception) {
                // Preserve the system crash handler if saving the report fails.
            }
            previousHandler?.uncaughtException(thread, error)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                val latest = manager.getHistoricalProcessExitReasons(packageName, 0, 5).firstOrNull()
                if (latest != null && latest.reason != android.app.ApplicationExitInfo.REASON_EXIT_SELF) {
                    val savedAt = prefs.getLong("crash_time", 0L)
                    if (latest.timestamp > savedAt) {
                        val trace = try {
                            latest.traceInputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        val report = buildString {
                            append("Android process exit report\n")
                            append("Reason code: ").append(latest.reason).append('\n')
                            append("Description: ").append(latest.description ?: "Tidak tersedia").append('\n')
                            append("Process: ").append(latest.processName ?: packageName).append('\n')
                            if (trace.isNotBlank()) {
                                append("\nNative/system trace:\n")
                                append(trace)
                            }
                        }.take(12000)
                        prefs.edit().putString("last_crash", report)
                            .putLong("crash_time", latest.timestamp).commit()
                    }
                }
            } catch (error: Exception) {
                Log.w("ZoraCrashReport", "Unable to read process exit history", error)
            }
        }
    }
}
