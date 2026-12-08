package com.nolx.launcher.system

import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** What the control panel shows. Everything is read fresh; nothing here can throw. */
data class PanelState(
    val wifi: Boolean = false,
    val wifiConnected: Boolean = false,
    val bluetooth: Boolean = false,
    val airplane: Boolean = false,
    val mobileData: Boolean = false,
    val location: Boolean = false,
    val dnd: Boolean = false,
    val batterySaver: Boolean = false,
    val autoRotate: Boolean = true,
    val darkMode: Boolean = false,
    val flashlight: Boolean = false,
    /** Slider position 0..1, on Android's own brightness curve. */
    val brightness: Float = 0.5f,
    val volume: Float = 0.5f,
    /** AudioManager.RINGER_MODE_* */
    val ringer: Int = AudioManager.RINGER_MODE_NORMAL,
    val batteryPct: Int = 0,
    val charging: Boolean = false,
    val canWriteSettings: Boolean = false,
)

/**
 * Reads and changes system settings for NOLX's control panels.
 *
 * Android lets apps change some things directly (flashlight, volume, ringer, and, once allowed,
 * brightness, rotation and Do Not Disturb). Wi-Fi, Bluetooth, mobile data, airplane mode and
 * location can only be changed by the system, so those open Android's own small panel or page.
 */
object PanelControls {
    fun read(ctx: Context): PanelState {
        fun <T> safe(default: T, block: () -> T): T = try { block() } catch (_: Throwable) { default }
        val cm = safe(null) { ctx.getSystemService(ConnectivityManager::class.java) }
        val caps = safe(null) { cm?.getNetworkCapabilities(cm.activeNetwork) }
        val audio = safe(null) { ctx.getSystemService(AudioManager::class.java) }
        val stats = safe(Stats()) { SystemStats.read(ctx) }
        return PanelState(
            wifi = safe(false) { ctx.getSystemService(WifiManager::class.java)?.isWifiEnabled == true },
            wifiConnected = safe(false) { caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true },
            bluetooth = safe(false) { ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true },
            airplane = safe(false) { Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1 },
            mobileData = safe(false) {
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true ||
                    Settings.Global.getInt(ctx.contentResolver, "mobile_data", 0) == 1
            },
            location = safe(false) { ctx.getSystemService(LocationManager::class.java)?.isLocationEnabled == true },
            dnd = safe(false) {
                val f = ctx.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
                f != null && f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            },
            batterySaver = safe(false) { ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true },
            autoRotate = safe(true) { Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1 },
            darkMode = safe(false) {
                ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            },
            flashlight = Flashlight.on.value,
            brightness = safe(0.5f) { linearToSlider(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f) },
            volume = safe(0.5f) {
                val max = audio!!.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
            },
            ringer = safe(AudioManager.RINGER_MODE_NORMAL) { audio!!.ringerMode },
            batteryPct = stats.batteryPct,
            charging = stats.charging,
            canWriteSettings = safe(false) { Settings.System.canWrite(ctx) },
        )
    }

    // ---------------------------------------------------------------- brightness curve
    // Android's brightness slider isn't linear: it uses the HLG curve from the Settings app.
    private const val R = 0.5f
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    /** Screen brightness (0..1, linear) to slider position (0..1). */
    fun linearToSlider(linear: Float): Float {
        val n = linear.coerceIn(0f, 1f) * 12f
        val g = if (n <= 1f) sqrt(n) * R else A * ln(n - B) + C
        return g.coerceIn(0f, 1f)
    }

    /** Slider position (0..1) to screen brightness (0..1, linear). */
    fun sliderToLinear(pos: Float): Float {
        val p = pos.coerceIn(0f, 1f)
        val n = if (p <= R) (p / R) * (p / R) else exp((p - C) / A) + B
        return (n / 12f).coerceIn(0f, 1f)
    }

    // ---------------------------------------------------------------- changes

    /** Brightness, rotation: need "Modify system settings". Asks for it once and returns false until allowed. */
    private fun canWrite(ctx: Context): Boolean {
        val ok = try { Settings.System.canWrite(ctx) } catch (_: Exception) { false }
        if (!ok) askWriteSettings(ctx)
        return ok
    }

    private var lastAsk = 0L
    private fun askWriteSettings(ctx: Context) {
        val now = SystemClock.uptimeMillis()
        if (now - lastAsk < 3000) return
        lastAsk = now
        toast(ctx, "Allow NOLX to modify system settings to change brightness and rotation")
        open(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName)))
    }

    fun setBrightness(ctx: Context, pos: Float): Boolean {
        if (!canWrite(ctx)) return false
        return try {
            // With adaptive brightness on, Android takes this as the user's correction and keeps adapting.
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (sliderToLinear(pos) * 255f).toInt().coerceIn(1, 255))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setVolume(ctx: Context, frac: Float) {
        try {
            val audio = ctx.getSystemService(AudioManager::class.java) ?: return
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (frac.coerceIn(0f, 1f) * max).toInt(), 0)
        } catch (_: Exception) {
        }
    }

    fun toggleRotation(ctx: Context, state: PanelState) {
        if (!canWrite(ctx)) return
        try {
            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (state.autoRotate) 0 else 1)
        } catch (_: Exception) {
        }
    }

    /** iPhone's silent switch and Galaxy's mute button: sound and vibrate. */
    fun toggleSilent(ctx: Context, state: PanelState) {
        try {
            val audio = ctx.getSystemService(AudioManager::class.java) ?: return
            audio.ringerMode = if (state.ringer == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
        } catch (_: SecurityException) {
            // Leaving silent mode while Do Not Disturb is on needs DND access.
            askDndAccess(ctx)
        } catch (_: Exception) {
        }
    }

    fun toggleDnd(ctx: Context, state: PanelState) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val allowed = try { nm.isNotificationPolicyAccessGranted } catch (_: Exception) { false }
        if (!allowed) {
            askDndAccess(ctx)
            return
        }
        try {
            nm.setInterruptionFilter(if (state.dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } catch (_: Exception) {
            askDndAccess(ctx)
        }
    }

    private fun askDndAccess(ctx: Context) {
        toast(ctx, "Allow NOLX to use Do Not Disturb")
        open(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    /** Play / pause / skip for whatever is playing. Standard edition can't see the song, but these still work. */
    fun media(ctx: Context, key: Int) {
        val c = NotificationState.controller
        if (c != null) {
            when (key) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> NotificationState.next()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> NotificationState.previous()
                else -> NotificationState.playPause()
            }
            return
        }
        try {
            val audio = ctx.getSystemService(AudioManager::class.java) ?: return
            val t = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, key, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, key, 0))
        } catch (_: Exception) {
        }
    }

    // ---------------------------------------------------------------- things only the system can change

    /** Opens what Android offers for [id]. Returns false if nothing could be opened. */
    fun openFor(ctx: Context, id: String): Boolean = when (id) {
        "wifi" -> open(ctx, Intent(Settings.Panel.ACTION_WIFI)) || open(ctx, Intent(Settings.ACTION_WIFI_SETTINGS))
        "internet", "data" -> open(ctx, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) || open(ctx, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
        "bluetooth", "nearby" -> open(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        "airplane" -> open(ctx, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        "location" -> open(ctx, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        "hotspot" -> open(ctx, Intent("android.settings.TETHER_SETTINGS")) || open(ctx, Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "vpn" -> open(ctx, Intent(Settings.ACTION_VPN_SETTINGS))
        "saver" -> open(ctx, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        "dark" -> open(ctx, Intent("android.settings.DARK_THEME_SETTINGS")) || open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))
        "cast" -> open(ctx, Intent(Settings.ACTION_CAST_SETTINGS))
        "modes" -> open(ctx, Intent("android.settings.AUTOMATIC_ZEN_RULE_SETTINGS")) || open(ctx, Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS))
        "output", "volume" -> open(ctx, Intent(Settings.Panel.ACTION_VOLUME))
        "timer" -> open(ctx, Intent(AlarmClock.ACTION_SHOW_TIMERS)) || open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS))
        "alarm" -> open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS))
        "calculator" -> open(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
        "camera" -> open(ctx, Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        "settings" -> open(ctx, Intent(Settings.ACTION_SETTINGS))
        "notif_settings" -> open(ctx, Intent("android.settings.NOTIFICATION_SETTINGS")) || open(ctx, Intent(Settings.ACTION_SETTINGS))
        "home_app" -> ctx.packageManager.getLaunchIntentForPackage(GOOGLE_HOME)?.let { open(ctx, it) } ?: false
        "android_notifications" -> { Actions.runSystem(ctx, "notifications"); true }
        else -> false
    }

    const val GOOGLE_HOME = "com.google.android.apps.chromecast.app"

    fun hasApp(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getLaunchIntentForPackage(pkg) != null
    } catch (_: Exception) {
        false
    }

    fun open(ctx: Context, intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Opens a notification's or player's PendingIntent from a panel drawn over other apps.
     * NOLX is allowed to start activities from there (it draws over apps), but Android 14+
     * also needs the sender to say so.
     */
    fun send(pi: PendingIntent?): Boolean {
        if (pi == null) return false
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val mode = if (Build.VERSION.SDK_INT >= 36) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                else @Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                val opts: Bundle = ActivityOptions.makeBasic().apply { setPendingIntentBackgroundActivityStartMode(mode) }.toBundle()
                pi.send(null, 0, null, null, null, null, opts)
            } else {
                pi.send()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun toast(ctx: Context, text: String) {
        try { Toast.makeText(ctx, text, Toast.LENGTH_LONG).show() } catch (_: Exception) { }
    }
}
