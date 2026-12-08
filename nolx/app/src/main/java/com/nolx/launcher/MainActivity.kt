package com.nolx.launcher

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.IconSpec
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.system.AppLauncher
import com.nolx.launcher.system.Flashlight
import com.nolx.launcher.system.NotificationState
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.components.LocalBadges
import com.nolx.launcher.ui.components.LocalIconGeneration
import com.nolx.launcher.ui.components.LocalIcons
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.drawer.DrawerData
import com.nolx.launcher.ui.home.HomeScreen
import com.nolx.launcher.ui.theme.NolxThemeProvider
import com.nolx.launcher.ui.theme.Themes
import com.nolx.launcher.ui.theme.opaqueSurface
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var launcherState: LauncherState? = null
    private var isDefault by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        Flashlight.register(this)
        val app = nolx

        setContent {
            val stored by app.settings.settings.collectAsStateWithLifecycle()
            // iPhone / Galaxy styles: icon size and grid measured from the real phone, for this screen's width.
            val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / stored.uiScale.coerceAtLeast(0.5f)
            val phoneGrid = com.nolx.launcher.data.PhoneGrids.of(stored.phoneGrid)
            val settings = remember(stored, widthDp) {
                if (phoneGrid == null) stored else stored.copy(iconSize = com.nolx.launcher.data.PhoneGrids.iconSizeDp(phoneGrid, widthDp))
            }
            val gridMetrics = remember(phoneGrid, widthDp, settings.iconSize) {
                phoneGrid?.let { com.nolx.launcher.ui.components.PhoneGridMetrics(it, widthDp, settings.iconSize) }
            }
            val allApps by app.apps.apps.collectAsStateWithLifecycle()
            val usage by app.settings.usage.collectAsStateWithLifecycle()
            val badges by NotificationState.badges.collectAsStateWithLifecycle()
            val gen by app.icons.generation.collectAsStateWithLifecycle()
            val ctx = LocalContext.current
            val theme = remember(settings.themeId, settings.accent, settings.fontId) { Themes.resolve(settings, ctx) }
            val scope = rememberCoroutineScope()
            val view = LocalView.current
            val state = remember { LauncherState(ctx, scope).also { launcherState = it } }
            state.view = view
            state.hapticsEnabled = settings.haptics

            val density = LocalDensity.current
            LaunchedEffect(settings.iconStyle, settings.iconShape, settings.iconPack, settings.iconSize, theme, density) {
                app.icons.setSpec(
                    IconSpec(
                        style = settings.iconStyle,
                        shape = settings.iconShape,
                        sizePx = (settings.iconSize * density.density * settings.uiScale).toInt().coerceIn(64, 256),
                        accent = theme.accent.toArgb(),
                        surface = theme.opaqueSurface().toArgb(),
                        pack = settings.iconPack,
                    ),
                )
            }
            LaunchedEffect(allApps, gen) { app.icons.prewarm(allApps) }
            // Older versions never touched the lock screen: match it to the home wallpaper once.
            LaunchedEffect(Unit) { com.nolx.launcher.data.Wallpapers.syncLock(ctx) }

            LaunchedEffect(settings.showStatusBar, theme.isLight) { applySystemBars(settings, theme.isLight) }
            LaunchedEffect(settings.allowRotation) {
                requestedOrientation = if (settings.allowRotation) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val drawerOpen = state.drawer.value > 0.5f
            val panel = com.nolx.launcher.ui.panel.PhonePanels.home
            LaunchedEffect(drawerOpen, settings.blurDrawer, panel) { setBlur((drawerOpen && settings.blurDrawer) || panel != null) }
            // The panel draws its own status icons, like the real phones.
            LaunchedEffect(panel != null) {
                if (panel != null) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
                else applySystemBars(settings, theme.isLight)
            }

            val labels: (AppEntry) -> String = remember(settings.renamedApps) { { a -> settings.renamedApps[a.key] ?: a.label } }
            val drawerData = remember(allApps, settings.hiddenApps, settings.renamedApps, settings.categoryOverrides, settings.drawer.sort, usage) {
                buildDrawerData(allApps, settings, usage, labels)
            }

            val scaled = Density(density.density * settings.uiScale, density.fontScale)
            CompositionLocalProvider(
                LocalDensity provides scaled,
                LocalLauncher provides state,
                LocalIcons provides app.icons,
                LocalIconGeneration provides gen,
                LocalBadges provides if (settings.showBadges) badges else emptyMap(),
                LocalLabels provides labels,
                com.nolx.launcher.ui.components.LocalPhoneGrid provides gridMetrics,
            ) {
                NolxThemeProvider(theme) {
                    val blur = if (panel != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        androidx.compose.ui.Modifier.blur(24.dp)
                    } else androidx.compose.ui.Modifier
                    androidx.compose.foundation.layout.Box(blur) {
                        HomeScreen(settings, allApps, drawerData, isDefault, app.recoveredFromCrash)
                    }
                }
                if (panel != null) {
                    // Drawn at normal size (not the launcher's UI scale), like the real panel.
                    CompositionLocalProvider(LocalDensity provides density) {
                        androidx.activity.compose.BackHandler { panel.close() }
                        com.nolx.launcher.ui.panel.PhonePanel(panel, overApps = false) {
                            if (com.nolx.launcher.ui.panel.PhonePanels.home === panel) com.nolx.launcher.ui.panel.PhonePanels.home = null
                        }
                    }
                }
            }
        }
    }

    private fun buildDrawerData(
        all: List<AppEntry>,
        s: LauncherSettings,
        usage: Map<String, Int>,
        labels: (AppEntry) -> String,
    ): DrawerData {
        val visible = all.filter { it.key !in s.hiddenApps }
        val sorted = when (s.drawer.sort) {
            "usage" -> visible.sortedWith(compareByDescending<AppEntry> { usage[it.key] ?: 0 }.thenBy { labels(it).lowercase() })
            "recent" -> visible.sortedByDescending { it.installTime }
            else -> visible.sortedBy { labels(it).lowercase() }
        }
        val suggestions = visible.filter { (usage[it.key] ?: 0) > 0 }.sortedByDescending { usage[it.key] ?: 0 }.take(5)
        return DrawerData(
            apps = sorted,
            hidden = all.filter { it.key in s.hiddenApps },
            suggestions = suggestions,
            categoryOf = { a -> s.categoryOverrides[a.key] ?: a.category },
            usage = usage,
        )
    }

    private fun applySystemBars(s: LauncherSettings, light: Boolean) {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.isAppearanceLightStatusBars = light
        c.isAppearanceLightNavigationBars = light
        if (s.showStatusBar) {
            c.show(WindowInsetsCompat.Type.statusBars())
        } else {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    private var blurOn = false
    private fun setBlur(on: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || on == blurOn) return
        blurOn = on
        try {
            val wm = getSystemService(WindowManager::class.java)
            if (on && wm?.isCrossWindowBlurEnabled != true) return
            window.setBackgroundBlurRadius(if (on) 60 else 0)
        } catch (_: Exception) {
        }
    }

    override fun onStart() {
        super.onStart()
        Widgets.startListening(this)
    }

    override fun onResume() {
        super.onResume()
        isDefault = AppLauncher.isDefaultLauncher(this)
        com.nolx.launcher.system.SystemOverlays.sync(this)
    }

    override fun onStop() {
        super.onStop()
        com.nolx.launcher.ui.panel.PhonePanels.home = null
        Widgets.stopListening(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while already home: close whatever is open.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            launcherState?.closeAll()
            com.nolx.launcher.ui.panel.PhonePanels.closeHome()
            com.nolx.launcher.system.SystemOverlays.closeControlPanel()
        }
    }
}
