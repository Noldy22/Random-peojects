package com.nolx.launcher.system

import com.nolx.launcher.data.Edition
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow

data class Stats(
    val batteryPct: Int = 0,
    val charging: Boolean = false,
    val batteryTempC: Float = 0f,
    val ramUsedPct: Int = 0,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageUsedPct: Int = 0,
    val storageFreeGb: Float = 0f,
    val storageTotalGb: Float = 0f,
)

object SystemStats {
    fun read(context: Context): Stats = try {
        val bat = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bat?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val gb = 1024f * 1024f * 1024f
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.toFloat()
        val free = stat.availableBytes.toFloat()
        Stats(
            batteryPct = if (level >= 0 && scale > 0) level * 100 / scale else 0,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            batteryTempC = temp,
            ramUsedPct = if (mi.totalMem > 0) ((mi.totalMem - mi.availMem) * 100 / mi.totalMem).toInt() else 0,
            ramUsedGb = (mi.totalMem - mi.availMem) / gb,
            ramTotalGb = mi.totalMem / gb,
            storageUsedPct = if (total > 0) ((total - free) * 100 / total).toInt() else 0,
            storageFreeGb = free / gb,
            storageTotalGb = total / gb,
        )
    } catch (_: Exception) {
        Stats()
    }
}

object Flashlight {
    val on = MutableStateFlow(false)
    private var registered = false

    private fun cameraId(cm: CameraManager): String? = try {
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    } catch (_: Exception) {
        null
    }

    fun register(context: Context) {
        if (registered) return
        try {
            val cm = context.getSystemService(CameraManager::class.java) ?: return
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    on.value = enabled
                }
            }, Handler(Looper.getMainLooper()))
            registered = true
        } catch (_: Exception) {
        }
    }

    fun toggle(context: Context) {
        try {
            val cm = context.getSystemService(CameraManager::class.java) ?: return
            val id = cameraId(cm) ?: return
            cm.setTorchMode(id, !on.value)
        } catch (_: Exception) {
            Toast.makeText(context, "Flashlight is busy", Toast.LENGTH_SHORT).show()
        }
    }
}

/** Every action a gesture or quick-action button can run. */
object Actions {
    data class Def(val id: String, val label: String, val needsAccessibility: Boolean = false)

    val all = listOf(
        Def("none", "Do nothing"),
        Def("drawer", "Open app drawer"),
        Def("search", "Search apps"),
        Def("notifications", "Notifications"),
        Def("quick_settings", "Quick settings"),
        Def("lock", "Lock screen", needsAccessibility = true),
        Def("recents", "Recent apps", needsAccessibility = true),
        Def("screenshot", "Screenshot", needsAccessibility = true),
        Def("power", "Power menu", needsAccessibility = true),
        Def("flashlight", "Flashlight"),
        Def("camera", "Camera"),
        Def("assistant", "Assistant"),
        Def("dialer", "Phone"),
        Def("alarm", "Alarms"),
        Def("wifi", "Internet panel"),
        Def("bluetooth", "Bluetooth"),
        Def("volume", "Volume panel"),
        Def("settings_system", "System settings"),
        Def("settings_launcher", "Launcher settings"),
        Def("edit_home", "Edit home screen"),
        Def("wallpaper", "Change wallpaper"),
        Def("app", "Open an app…"),
    )

    val quickActionIds = listOf(
        "flashlight", "camera", "wifi", "bluetooth", "lock", "screenshot", "recents", "notifications",
        "quick_settings", "alarm", "dialer", "assistant", "volume", "settings_system", "settings_launcher", "search", "power",
    )

    fun label(id: String, appLabel: (String) -> String?): String {
        if (id.startsWith("app:")) return "Open " + (appLabel(id.removePrefix("app:")) ?: "app")
        return all.firstOrNull { it.id == id }?.label ?: "Do nothing"
    }

    fun needsAccessibility(id: String) = all.firstOrNull { it.id == id }?.needsAccessibility == true

    /** Lock, recents, screenshot and power menu need the accessibility service: full edition only. */
    fun available(id: String) = Edition.full || !needsAccessibility(id)

    /** Actions this edition can offer in pickers. */
    val choices: List<Def> get() = all.filter { available(it.id) }

    /**
     * Runs a system-level action. UI actions (drawer, search, edit home, launcher settings, apps)
     * are handled by the caller; this returns false for those.
     */
    fun runSystem(context: Context, id: String): Boolean {
        when (id) {
            "notifications" -> {
                if (NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)) return true
                if (expandStatusBar(context, "expandNotificationsPanel")) return true
                askForAccessibility(context)
            }
            "quick_settings" -> {
                if (NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)) return true
                if (expandStatusBar(context, "expandSettingsPanel")) return true
                askForAccessibility(context)
            }
            "lock" -> if (!NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)) askForAccessibility(context)
            "recents" -> if (!NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_RECENTS)) askForAccessibility(context)
            "screenshot" -> if (!NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)) askForAccessibility(context)
            "power" -> if (!NolxAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) askForAccessibility(context)
            "flashlight" -> Flashlight.toggle(context)
            "camera" -> start(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            "assistant" -> start(context, Intent(Intent.ACTION_VOICE_COMMAND)) || start(context, Intent(Intent.ACTION_ASSIST))
            "dialer" -> start(context, Intent(Intent.ACTION_DIAL))
            "alarm" -> start(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            "wifi" -> start(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) || start(context, Intent(Settings.ACTION_WIFI_SETTINGS))
            "bluetooth" -> start(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            "volume" -> start(context, Intent(Settings.Panel.ACTION_VOLUME))
            "settings_system" -> start(context, Intent(Settings.ACTION_SETTINGS))
            "wallpaper" -> start(context, Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose wallpaper"))
            else -> return false
        }
        return true
    }

    fun start(context: Context, intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }

    @SuppressLint("WrongConstant")
    private fun expandStatusBar(context: Context, method: String): Boolean = try {
        val sbm = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod(method).invoke(sbm)
        true
    } catch (_: Throwable) {
        false
    }

    private var lastHint = 0L

    fun askForAccessibility(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastHint < 1500) return
        lastHint = now
        if (!Edition.full) {
            Toast.makeText(
                context,
                "Lock, recents, screenshot and power menu need NOLX Full. See NOLX settings, Permissions & setup.",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        Toast.makeText(
            context,
            "Turn on NOLX in Accessibility settings to use this gesture",
            Toast.LENGTH_LONG,
        ).show()
        start(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openNotificationAccess(context: Context) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, NotificationService::class.java).flattenToString(),
            )
        start(context, detail) || start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openAppInfoForSelf(context: Context) {
        start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
    }
}
