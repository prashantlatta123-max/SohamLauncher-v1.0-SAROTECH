package com.sarotech.sohamlauncher

import android.app.Application
import android.content.Context
import com.sarotech.sohamlauncher.data.AppRepository
import com.sarotech.sohamlauncher.data.SettingsRepository
import com.sarotech.sohamlauncher.engine.IconCacheManager

class SohamApp : Application() {

    lateinit var settingsRepo: SettingsRepository
        private set
    lateinit var appRepo: AppRepository
        private set
    lateinit var iconCache: IconCacheManager
        private set

    var isSafeMode: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        checkAndInstallCrashGuard()
        settingsRepo = SettingsRepository(this)
        appRepo = AppRepository(this, settingsRepo)
        iconCache = IconCacheManager(this)
    }

    private fun checkAndInstallCrashGuard() {
        val prefs = getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastCrash = prefs.getLong(KEY_LAST_CRASH, 0L)
        val count = prefs.getInt(KEY_CRASH_COUNT, 0)

        if (now - lastCrash < 15_000L && count >= 3) {
            isSafeMode = true
        } else if (now - lastCrash >= 30_000L && count > 0) {
            prefs.edit().putInt(KEY_CRASH_COUNT, 0).apply()
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val cur = System.currentTimeMillis()
                val prev = prefs.getLong(KEY_LAST_CRASH, 0L)
                val nextCount = if (cur - prev < 15_000L) prefs.getInt(KEY_CRASH_COUNT, 0) + 1 else 1
                prefs.edit()
                    .putLong(KEY_LAST_CRASH, cur)
                    .putInt(KEY_CRASH_COUNT, nextCount)
                    .putString(KEY_LAST_ERROR, "${throwable.javaClass.simpleName}: ${throwable.message}")
                    .apply()
            } catch (_: Throwable) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    fun clearSafeMode() {
        isSafeMode = false
        getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_CRASH_COUNT, 0)
            .apply()
    }

    fun getLastCrashSummary(): String {
        return getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ERROR, "None (Clean run)") ?: "None (Clean run)"
    }

    companion object {
        private const val CRASH_PREFS = "soham_crash_guard"
        private const val KEY_LAST_CRASH = "last_crash_ms"
        private const val KEY_CRASH_COUNT = "crash_count"
        private const val KEY_LAST_ERROR = "last_error"

        @Volatile
        lateinit var instance: SohamApp
            private set
    }
}
