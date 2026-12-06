package com.zora.chat

import android.app.Application
import android.util.Log

class ZoraChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                getSharedPreferences("zora_crash_report", MODE_PRIVATE)
                    .edit()
                    .putString("last_crash", Log.getStackTraceString(error))
                    .putLong("crash_time", System.currentTimeMillis())
                    .commit()
            } catch (_: Exception) {
                // Preserve the system crash handler if saving the report fails.
            }
            previousHandler?.uncaughtException(thread, error)
        }
    }
}
