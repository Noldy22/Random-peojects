package com.nolx.launcher.system

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nolx.launcher.NolxApp
import com.nolx.launcher.data.OverlayConfig
import com.nolx.launcher.ui.overlay.CameraRingContent
import com.nolx.launcher.ui.overlay.EdgeHandleContent
import com.nolx.launcher.ui.overlay.EdgeLightContent
import com.nolx.launcher.ui.overlay.EdgePanelContent
import com.nolx.launcher.ui.overlay.IslandWindowContent
import com.nolx.launcher.ui.overlay.OverlayTheme
import com.nolx.launcher.ui.panel.PanelController
import com.nolx.launcher.ui.panel.PanelPage
import com.nolx.launcher.ui.panel.PanelStripContent
import com.nolx.launcher.ui.panel.PhonePanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Lifecycle for Compose content that lives in a window of its own, outside any activity. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    fun start() {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/** One floating window with Compose content. */
class OverlayWindow(
    private val host: Context,
    val params: WindowManager.LayoutParams,
    content: @Composable (OverlayWindow) -> Unit,
) {
    private val wm = host.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner()
    var onOutside: (() -> Unit)? = null
    var onBack: (() -> Unit)? = null
    private var added = false

    val root: FrameLayout = object : FrameLayout(host) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutside?.invoke()
                return false
            }
            return super.dispatchTouchEvent(ev)
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val back = onBack
            if (event.keyCode == KeyEvent.KEYCODE_BACK && back != null) {
                if (event.action == KeyEvent.ACTION_UP) back()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    init {
        owner.start()
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        val cv = ComposeView(host).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent { content(this@OverlayWindow) }
        }
        root.addView(cv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    fun add(): Boolean = try {
        wm.addView(root, params)
        added = true
        if (Build.VERSION.SDK_INT >= 33 && params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0) {
            // Predictive back: windows outside activities get back through the dispatcher.
            root.findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                onBack?.invoke()
            }
        }
        true
    } catch (e: Exception) {
        Log.w("NolxOverlay", "Couldn't add overlay", e)
        false
    }

    fun update(change: (WindowManager.LayoutParams) -> Unit) {
        change(params)
        if (!added) return
        try { wm.updateViewLayout(root, params) } catch (_: Exception) { }
    }

    fun setTouchable(touchable: Boolean, watchOutside: Boolean = false) {
        val f = params.flags
        var n = if (touchable) f and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() else f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        n = if (watchOutside) n or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else n and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH.inv()
        if (n != f) update { it.flags = n }
    }

    fun remove() {
        if (added) try { wm.removeViewImmediate(root) } catch (_: Exception) { }
        added = false
        owner.stop()
    }
}

/**
 * Theme features that stay on screen over every app: the Dynamic Island, the camera ring,
 * the edge panel and edge lighting.
 *
 * Standard edition: drawn with "Display over other apps". These windows sit under the status bar,
 * so the small island can't be tapped there (it opens by itself for events instead).
 * Full edition with NOLX Gestures on: drawn by the accessibility service, above the status bar, fully tappable.
 */
object SystemOverlays {
    private val main = Handler(Looper.getMainLooper())
    private var scope: CoroutineScope? = null
    private var host: Context? = null
    private var hostType = 0
    private val windows = HashMap<String, OverlayWindow>()
    private var lastPlugged: Boolean? = null

    /** True while the island is shown over all apps (the home screen then hides its own). */
    var islandActive by mutableStateOf(false)
        private set

    /** True when windows come from the accessibility service (above the status bar). */
    val aboveStatusBar: Boolean get() = hostType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY

    fun canDrawOverlays(ctx: Context): Boolean = try { Settings.canDrawOverlays(ctx) } catch (_: Exception) { false }

    /** Whether anything can be drawn over other apps right now. */
    fun available(ctx: Context): Boolean = NolxAccessibilityService.instance != null || canDrawOverlays(ctx)

    fun permissionIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private var startedFor: NolxApp? = null

    fun start(app: NolxApp) {
        if (startedFor === app) return
        // A new process-wide app object (only happens in tests): start over.
        scope?.cancel()
        removeAll()
        host = null
        hostType = 0
        startedFor = app
        val sc = MainScope()
        scope = sc
        sc.launch {
            app.settings.settings.map { it.overlays }.distinctUntilChanged().collect { sync(app) }
        }
        sc.launch {
            NotificationState.posted.collect {
                val c = app.settings.current.overlays
                if (c.edgeLighting && c.lightOnNotification) flash(app)
            }
        }
        // Plugging in: edge lighting.
        com.nolx.launcher.ui.home.registerSystemReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                val plugged = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
                val was = lastPlugged
                lastPlugged = plugged
                val cfg = app.settings.current.overlays
                if (was == false && plugged && cfg.edgeLighting && cfg.lightOnCharge) flash(app)
            }
        }, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        // Screen locked / unlocked: no edge panel on the lock screen.
        com.nolx.launcher.ui.home.registerSystemReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                if (i?.action == Intent.ACTION_SCREEN_OFF) closeControlPanelNow()
                sync(app)
            }
        }, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        })
        // Home or recents pressed: close the control panel, as the system's own does.
        com.nolx.launcher.ui.home.registerSystemReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                val reason = i?.getStringExtra("reason")
                if (reason == "homekey" || reason == "recentapps" || reason == "gestureNav") closeControlPanel()
            }
        }, IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
        // Rotation moves the camera: rebuild windows that are placed around it.
        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                remove("island"); remove("ring"); remove("handle"); remove("panel")
                remove("strip_l"); remove("strip_r"); closeControlPanelNow()
                sync(app)
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {}
        })
    }

    /** Adds or removes windows to match the settings and permissions. Safe to call any time. */
    fun sync(context: Context) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { sync(context) }
            return
        }
        val app = context.applicationContext as? NolxApp ?: return
        val cfg = try { app.settings.current.overlays } catch (_: Exception) { return }
        val a11y = NolxAccessibilityService.instance
        val (ctx, type) = when {
            a11y != null -> a11y to WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            canDrawOverlays(app) -> app to WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else -> null to 0
        }
        if (ctx !== host || type != hostType) {
            removeAll()
            host = ctx
            hostType = type
        }
        if (ctx == null || !cfg.any) {
            removeAll()
            islandActive = false
            return
        }
        val locked = try { app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true } catch (_: Exception) { false }

        want("island", cfg.island) { islandWindow(ctx, type) }
        want("ring", cfg.ring) { ringWindow(ctx, type) }
        want("handle", cfg.edgePanel && !locked) { handleWindow(ctx, type, cfg) }
        if (!cfg.edgePanel || locked) remove("panel")
        // Moving the handle (side or height) means rebuilding it.
        windows["handle"]?.let { w ->
            val (x, y) = handlePosition(ctx, cfg)
            if (w.params.x != x || w.params.y != y) w.update { it.x = x; it.y = y }
        }
        // NOLX's control panel from the top of the screen: only above the status bar (accessibility windows).
        val panelStyle = cfg.controlPanel
        val strips = panelStyle.isNotEmpty() && cfg.panelFromApps &&
            type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY && !locked
        val stripKey = panelStyle + ":" + cfg.island
        if (stripKey != stripsFor) {
            remove("strip_l"); remove("strip_r")
            stripsFor = stripKey
        }
        want("strip_l", strips) { stripWindow(ctx, type, cfg, left = true) }
        want("strip_r", strips) { stripWindow(ctx, type, cfg, left = false) }
        if (locked || panelStyle.isEmpty()) closeControlPanelNow()
        islandActive = windows.containsKey("island")
    }

    private var stripsFor = ""

    private fun want(key: String, on: Boolean, make: () -> OverlayWindow?) {
        if (!on) {
            remove(key)
            return
        }
        if (windows.containsKey(key)) return
        val w = make() ?: return
        if (w.add()) windows[key] = w else w.remove()
    }

    private fun remove(key: String) {
        windows.remove(key)?.remove()
        if (key == "island") islandActive = false
    }

    private fun removeAll() {
        for (k in windows.keys.toList()) remove(k)
    }

    // ------------------------------------------------------------------ geometry

    private fun screen(ctx: Context): Rect {
        val wm = ctx.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) {
            wm.maximumWindowMetrics.bounds
        } else {
            val p = android.graphics.Point()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(p)
            Rect(0, 0, p.x, p.y)
        }
    }

    /** The front camera cutout at the top of the screen, in screen pixels. */
    fun cameraRect(ctx: Context): Rect? = try {
        val wm = ctx.getSystemService(WindowManager::class.java)
        val cutout = if (Build.VERSION.SDK_INT >= 30) {
            wm.maximumWindowMetrics.windowInsets.displayCutout
        } else {
            @Suppress("DEPRECATION") wm.defaultDisplay.cutout
        }
        val w = screen(ctx).width()
        cutout?.boundingRects?.filter { it.top <= 4 && it.width() < w / 2 }?.minByOrNull { kotlin.math.abs(it.centerX() - w / 2) }
    } catch (_: Exception) {
        null
    }

    private fun base(type: Int, w: Int, h: Int, touchable: Boolean, focusable: Boolean = false) = WindowManager.LayoutParams(
        w, h, type,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            (if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        // Touches pass through see-through windows only below this opacity (Android 12+).
        if (!touchable) alpha = 0.8f
        title = "NOLX"
    }

    private fun islandWindow(ctx: Context, type: Int): OverlayWindow {
        val s = screen(ctx)
        val cam = cameraRect(ctx)
        val p = base(type, s.width(), (64 * ctx.resources.displayMetrics.density).toInt(), touchable = false)
        return OverlayWindow(ctx, p) { w -> IslandWindowContent(w, cam, s.width()) }
    }

    private fun ringWindow(ctx: Context, type: Int): OverlayWindow? {
        val cam = cameraRect(ctx) ?: return null
        val pad = (16 * ctx.resources.displayMetrics.density).toInt()
        val size = maxOf(cam.width(), cam.height()) + pad * 2
        val p = base(type, size, size, touchable = false).apply {
            x = cam.centerX() - size / 2
            y = cam.centerY() - size / 2
        }
        val camSize = maxOf(cam.width(), cam.height())
        return OverlayWindow(ctx, p) { CameraRingContent(camSize) }
    }

    private fun handlePosition(ctx: Context, cfg: OverlayConfig): Pair<Int, Int> {
        val s = screen(ctx)
        val d = ctx.resources.displayMetrics.density
        val w = (22 * d).toInt()
        return (if (cfg.panelRight) s.width() - w else 0) to (s.height() * cfg.panelY).toInt()
    }

    private fun handleWindow(ctx: Context, type: Int, cfg: OverlayConfig): OverlayWindow {
        val d = ctx.resources.displayMetrics.density
        val (x, y) = handlePosition(ctx, cfg)
        val p = base(type, (22 * d).toInt(), (120 * d).toInt(), touchable = true).apply { this.x = x; this.y = y }
        return OverlayWindow(ctx, p) { EdgeHandleContent(cfg.panelRight) { openPanel(ctx) } }
    }

    fun openPanel(context: Context) {
        val ctx = host ?: return
        if (windows.containsKey("panel")) return
        val s = screen(ctx)
        val p = base(hostType, s.width(), s.height(), touchable = true, focusable = true)
        val w = OverlayWindow(ctx, p) { win -> EdgePanelContent(win) { closePanel() } }
        w.onBack = { closePanel() }
        if (w.add()) windows["panel"] = w else w.remove()
    }

    fun closePanel() {
        main.post { remove("panel") }
    }

    // ------------------------------------------------------------------ control panel

    private fun statusBarHeight(ctx: Context): Int {
        val d = ctx.resources.displayMetrics.density
        val h = try {
            if (Build.VERSION.SDK_INT >= 30) {
                ctx.getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets
                    .getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars()).top
            } else 0
        } catch (_: Exception) { 0 }
        return h.coerceAtLeast((24 * d).toInt())
    }

    /**
     * The status bar is split around the camera (and the island, if it's on), so the island stays
     * tappable and a swipe right at the camera still opens Android's own panel.
     */
    private fun stripWindow(ctx: Context, type: Int, cfg: OverlayConfig, left: Boolean): OverlayWindow? {
        val s = screen(ctx)
        val w = s.width()
        val d = ctx.resources.displayMetrics.density
        val cam = cameraRect(ctx)
        val camX = cam?.centerX() ?: (w / 2)
        val halfGap = if (cfg.island) (w * 0.17f).toInt() else ((cam?.width() ?: 0) / 2 + (14 * d).toInt())
        val x0 = if (left) 0 else (camX + halfGap).coerceAtMost(w)
        val x1 = if (left) (camX - halfGap).coerceAtLeast(0) else w
        if (x1 - x0 < (24 * d).toInt()) return null
        // Invisible anyway; below 0.8 opacity Android always lets touches through while it steps aside.
        val p = base(type, x1 - x0, statusBarHeight(ctx), touchable = true).apply { x = x0; alpha = 0.8f }
        return OverlayWindow(ctx, p) { win -> PanelStripContent(win, x0, w, cfg.controlPanel) }
    }

    private var panelCtrl: PanelController? = null

    /** Opens NOLX's control panel (or notifications) over whatever is on screen. */
    fun openControlPanel(page: PanelPage) {
        main.post {
            val ctx = host ?: return@post
            val app = ctx.applicationContext as? NolxApp ?: return@post
            val style = app.settings.current.overlays.controlPanel
            if (style.isEmpty() || windows.containsKey("cpanel")) return@post
            val s = screen(ctx)
            val p = base(hostType, s.width(), s.height(), touchable = true, focusable = true)
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    if (ctx.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled) {
                        p.flags = p.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                        p.blurBehindRadius = (40 * ctx.resources.displayMetrics.density).toInt()
                    }
                } catch (_: Exception) { }
            }
            val ctrl = PanelController(style, page)
            val w = OverlayWindow(ctx, p) { OverlayTheme { PhonePanel(ctrl, overApps = true) { closeControlPanelNow() } } }
            w.onBack = { ctrl.close() }
            panelCtrl = ctrl
            if (w.add()) windows["cpanel"] = w else { w.remove(); panelCtrl = null }
        }
    }

    /** Closes it with its animation. */
    fun closeControlPanel() {
        main.post { panelCtrl?.close() }
    }

    private fun closeControlPanelNow() {
        main.post {
            remove("cpanel")
            panelCtrl = null
        }
    }

    /** Edge lighting: a glow runs around the screen edges once. */
    fun flash(context: Context) {
        main.post {
            val ctx = host ?: return@post
            if (windows.containsKey("light")) return@post
            val s = screen(ctx)
            val p = base(hostType, s.width(), s.height(), touchable = false)
            val w = OverlayWindow(ctx, p) { EdgeLightContent { main.post { remove("light") } } }
            if (w.add()) windows["light"] = w else w.remove()
        }
    }
}
