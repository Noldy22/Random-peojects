package com.nolx.launcher.ui

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect as CRect
import com.nolx.launcher.SettingsActivity
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.nolx
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.AppLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** UI state for the home screen: drawer position, open menus, search. */
class LauncherState(private val context: Context, val scope: CoroutineScope) {
    val drawer = Animatable(0f)
    var menuApp by mutableStateOf<AppEntry?>(null)
    var renameApp by mutableStateOf<AppEntry?>(null)
    var categoryApp by mutableStateOf<AppEntry?>(null)
    var homeMenu by mutableStateOf(false)
    var blockMenu by mutableStateOf<HomeBlock?>(null)
    var openFolder by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    var focusSearch by mutableIntStateOf(0)
    var hideKeyboard by mutableIntStateOf(0)

    var view: View? = null
    var hapticsEnabled = true

    /** Positions of home blocks, so a long-press knows which block it hit. */
    val blockBounds = HashMap<String, CRect>()

    /** Where app icons are on the home screen, so long-pressing one never opens the home menu. */
    val iconBounds = HashMap<Any, CRect>()

    /** Set when an icon handled a long-press, so the home screen doesn't also open its menu. */
    var childLongPressAt = 0L

    /** Bumped when Home is pressed while already home, so paged home screens go back to the main page. */
    var homeTick by mutableIntStateOf(0)

    /** True while a home page that scrolls vertically (App Library) is showing: swipe up then scrolls instead of opening the drawer. */
    var verticalLocked = false

    /** Blocks on the home page currently showing (null = all), so a long-press never hits a block on another page. */
    var activeBlockIds: Set<String>? = null

    val isDrawerOpen: Boolean get() = drawer.targetValue > 0.5f

    fun haptic(type: Int = HapticFeedbackConstants.CONTEXT_CLICK) {
        if (hapticsEnabled) view?.performHapticFeedback(type)
    }

    fun markChildLongPress() {
        childLongPressAt = SystemClock.uptimeMillis()
    }

    fun openDrawer(search: Boolean = false) {
        shadowValid = false
        scope.launch { drawer.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) }
        if (search) focusSearch++
    }

    fun closeDrawer(animated: Boolean = true) {
        query = ""
        openFolder = null
        hideKeyboard++
        shadowValid = false
        scope.launch {
            if (animated) drawer.animateTo(0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) else drawer.snapTo(0f)
        }
    }

    private var shadow = 0f
    private var shadowValid = false

    /** Drawer position including drags that haven't been applied yet. */
    val drawerNow: Float get() = if (shadowValid && !drawer.isRunning) shadow else drawer.value

    fun setDrawer(p: Float) {
        shadow = p.coerceIn(0f, 1f)
        shadowValid = true
        val v = shadow
        scope.launch { drawer.snapTo(v) }
    }

    fun settleDrawer(velocityY: Float) {
        val open = when {
            velocityY < -900f -> true
            velocityY > 900f -> false
            else -> drawerNow > 0.4f
        }
        if (open) openDrawer() else closeDrawer()
    }

    fun closeAll() {
        menuApp = null
        renameApp = null
        categoryApp = null
        homeMenu = false
        blockMenu = null
        val drawerWasOpen = drawer.value > 0f || drawer.targetValue > 0f
        if (drawerWasOpen) closeDrawer()
        if (openFolder != null) openFolder = null else if (!drawerWasOpen) homeTick++
    }

    fun launch(app: AppEntry, bounds: Rect? = null) {
        haptic()
        AppLauncher.launch(context, app, bounds)
        // Close the drawer once the app is on screen.
        scope.launch {
            kotlinx.coroutines.delay(350)
            if (drawer.value > 0f) closeDrawer(animated = false)
        }
    }

    fun openSettings(route: String = "main") {
        closeAllMenusOnly()
        val i = Intent(context, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_ROUTE, route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    private fun closeAllMenusOnly() {
        menuApp = null
        homeMenu = false
        blockMenu = null
    }

    /** The style's own control panel ("ios" / "oneui"), or "" for Android's. */
    private val panelStyle: String
        get() = try { context.nolx.settings.current.overlays.controlPanel } catch (_: Exception) { "" }

    /**
     * A swipe down on the home screen. With an iPhone or Galaxy panel, starting near the right edge
     * opens the controls and anywhere else the notifications, like on those phones.
     */
    fun swipeDown(action: String, xFraction: Float) {
        val style = panelStyle
        if (style.isNotEmpty() && (action == "notifications" || action == "quick_settings")) {
            haptic()
            val controls = xFraction >= 1f - com.nolx.launcher.data.ControlPanelStyles.controlsZone(style)
            com.nolx.launcher.ui.panel.PhonePanels.openOnHome(
                style,
                if (controls) com.nolx.launcher.ui.panel.PanelPage.CONTROLS else com.nolx.launcher.ui.panel.PanelPage.NOTIFICATIONS,
            )
        } else {
            runAction(action)
        }
    }

    fun runAction(id: String) {
        if (id == "none" || id.isBlank()) return
        haptic()
        val style = panelStyle
        if (style.isNotEmpty() && (id == "notifications" || id == "quick_settings")) {
            com.nolx.launcher.ui.panel.PhonePanels.openOnHome(
                style,
                if (id == "quick_settings") com.nolx.launcher.ui.panel.PanelPage.CONTROLS else com.nolx.launcher.ui.panel.PanelPage.NOTIFICATIONS,
            )
            return
        }
        when {
            id == "drawer" -> openDrawer()
            id == "search" -> openDrawer(search = true)
            id == "edit_home" -> openSettings("home")
            id == "settings_launcher" -> openSettings("main")
            id.startsWith("app:") -> context.nolx.apps.find(id.removePrefix("app:"))?.let { launch(it) }
            else -> Actions.runSystem(context, id)
        }
    }
}

val LocalLauncher = staticCompositionLocalOf<LauncherState> { error("No LauncherState") }
