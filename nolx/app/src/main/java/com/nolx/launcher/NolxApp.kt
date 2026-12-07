package com.nolx.launcher

import android.app.Application
import android.content.Context
import com.nolx.launcher.data.AppRepository
import com.nolx.launcher.data.IconRepository
import com.nolx.launcher.data.SettingsRepository
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class NolxApp : Application() {
    lateinit var settings: SettingsRepository
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var icons: IconRepository
        private set

    /** Set when the app recovered from a crash loop by resetting the layout. */
    var recoveredFromCrash = false
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        installCrashGuard()
        settings = SettingsRepository(this)
        if (shouldEnterSafeMode()) {
            // Two crashes right after start: the saved layout is probably the cause.
            settings.resetToDefaults()
            recoveredFromCrash = true
            crashPrefs().edit().putInt(KEY_RECENT_CRASHES, 0).apply()
        }
        apps = AppRepository(this)
        icons = IconRepository(this)
        apps.onPackageChanged = { pkg -> icons.invalidate(pkg) }
        try { com.nolx.launcher.system.SystemOverlays.start(this) } catch (_: Exception) { }
    }

    private fun crashPrefs() = getSharedPreferences("nolx_crash", Context.MODE_PRIVATE)

    private fun installCrashGuard() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(filesDir, CRASH_FILE).writeText(
                    "Time: ${java.util.Date()}\nVersion: ${BuildConfig.VERSION_NAME} (${if (BuildConfig.FULL_EDITION) "full" else "standard"})\nAndroid: ${android.os.Build.VERSION.RELEASE} (${android.os.Build.VERSION.SDK_INT})\n\n$sw",
                )
                val p = crashPrefs()
                val now = System.currentTimeMillis()
                val last = p.getLong(KEY_LAST_CRASH, 0)
                val count = if (now - last < 60_000) p.getInt(KEY_RECENT_CRASHES, 0) + 1 else 1
                p.edit().putLong(KEY_LAST_CRASH, now).putInt(KEY_RECENT_CRASHES, count).commit()
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun shouldEnterSafeMode(): Boolean {
        val p = crashPrefs()
        val recent = p.getInt(KEY_RECENT_CRASHES, 0)
        val last = p.getLong(KEY_LAST_CRASH, 0)
        return recent >= 2 && System.currentTimeMillis() - last < 120_000
    }

    fun lastCrashReport(): String? = try {
        File(filesDir, CRASH_FILE).takeIf { it.exists() }?.readText()
    } catch (_: Exception) {
        null
    }

    fun clearCrashReport() {
        try { File(filesDir, CRASH_FILE).delete() } catch (_: Exception) { }
    }

    companion object {
        lateinit var instance: NolxApp
            private set
        private const val CRASH_FILE = "last_crash.txt"
        private const val KEY_LAST_CRASH = "last_crash"
        private const val KEY_RECENT_CRASHES = "recent_crashes"
    }
}

val Context.nolx: NolxApp get() = applicationContext as NolxApp
