package com.nolx.launcher.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Only used to perform system actions the user asks for with gestures:
 * lock screen, recent apps, notifications, quick settings, screenshot and power menu.
 * It reads nothing on screen. It can also draw the theme's island and panels above the status bar.
 */
class NolxAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        SystemOverlays.sync(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        SystemOverlays.sync(applicationContext)
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: NolxAccessibilityService? = null
            private set

        val isRunning: Boolean get() = instance != null

        fun perform(action: Int): Boolean = try {
            instance?.performGlobalAction(action) ?: false
        } catch (_: Exception) {
            false
        }
    }
}
