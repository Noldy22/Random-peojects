package com.nolx.launcher

import com.nolx.launcher.ui.settings.WallpapersScreen
import com.nolx.launcher.ui.settings.StylesScreen
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.data.IconSpec
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.components.LocalIconGeneration
import com.nolx.launcher.ui.components.LocalIcons
import com.nolx.launcher.ui.settings.AboutScreen
import com.nolx.launcher.ui.settings.AddBlockScreen
import com.nolx.launcher.ui.settings.AppsScreen
import com.nolx.launcher.ui.settings.BackupScreen
import com.nolx.launcher.ui.settings.BlockEditorScreen
import com.nolx.launcher.ui.settings.DrawerScreen
import com.nolx.launcher.ui.settings.GesturesScreen
import com.nolx.launcher.ui.settings.HomeEditorScreen
import com.nolx.launcher.ui.settings.PagesScreen
import com.nolx.launcher.ui.settings.OverlaysScreen
import com.nolx.launcher.ui.settings.IconsScreen
import com.nolx.launcher.ui.settings.LookScreen
import com.nolx.launcher.ui.settings.MainScreen
import com.nolx.launcher.ui.settings.Nav
import com.nolx.launcher.ui.settings.PermissionsScreen
import com.nolx.launcher.ui.settings.PickActionsScreen
import com.nolx.launcher.ui.settings.PickAppsScreen
import com.nolx.launcher.ui.settings.PickGestureAppScreen
import com.nolx.launcher.ui.settings.WidgetPickerScreen
import com.nolx.launcher.ui.theme.NolxThemeProvider
import com.nolx.launcher.ui.theme.Themes
import com.nolx.launcher.ui.theme.opaqueSurface

class SettingsActivity : ComponentActivity() {
    // Widget binding flow state
    private var pendingWidgetId = -1
    private var pendingTarget = ""

    private val bindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) afterBind() else cancelPending()
    }

    private val configureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) finishWidget() else cancelPending()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            pendingWidgetId = it.getInt("pw", -1)
            pendingTarget = it.getString("pt", "")
        }
        val start = intent.getStringExtra(EXTRA_ROUTE) ?: "main"
        val app = nolx

        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val apps by app.apps.apps.collectAsStateWithLifecycle()
            val gen by app.icons.generation.collectAsStateWithLifecycle()
            val ctx = LocalContext.current
            val theme = remember(settings.themeId, settings.accent, settings.fontId) { Themes.resolve(settings, ctx) }
            val stack = remember { mutableStateListOf(start) }
            val scope = rememberCoroutineScope()
            val launcherState = remember { LauncherState(ctx, scope) }
            val density = LocalDensity.current

            // Keep icon style in sync even if the home screen isn't running.
            val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / settings.uiScale.coerceAtLeast(0.5f)
            val iconDp = com.nolx.launcher.data.PhoneGrids.effectiveIconSize(settings, widthDp)
            LaunchedEffect(settings.iconStyle, settings.iconShape, settings.iconPack, iconDp, theme) {
                app.icons.setSpec(
                    IconSpec(
                        style = settings.iconStyle, shape = settings.iconShape,
                        sizePx = (iconDp * density.density * settings.uiScale).toInt().coerceIn(64, 256),
                        accent = theme.accent.toArgb(), surface = theme.opaqueSurface().toArgb(), pack = settings.iconPack,
                    ),
                )
            }

            val nav = remember {
                Nav(
                    push = { stack.add(it) },
                    pop = { if (stack.size > 1) stack.removeAt(stack.lastIndex) else finish() },
                    replace = { r -> if (stack.isNotEmpty()) stack[stack.lastIndex] = r else stack.add(r) },
                )
            }
            BackHandler(enabled = true) { nav.pop() }

            CompositionLocalProvider(
                LocalIcons provides app.icons,
                LocalIconGeneration provides gen,
                LocalLauncher provides launcherState,
            ) {
                NolxThemeProvider(theme) {
                    val route = stack.lastOrNull() ?: "main"
                    AnimatedContent(
                        targetState = route to stack.size,
                        transitionSpec = {
                            val forward = targetState.second >= initialState.second
                            (slideInHorizontally { if (forward) it / 4 else -it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { if (forward) -it / 4 else it / 4 } + fadeOut())
                        },
                        label = "nav",
                    ) { (r, _) ->
                        val arg = r.substringAfter(':', "")
                        when (r.substringBefore(':')) {
                            "look" -> LookScreen(settings, nav)
                            "styles" -> StylesScreen(settings, nav)
                            "wallpapers" -> WallpapersScreen(settings, nav)
                            "home" -> HomeEditorScreen(settings, nav)
                            "today" -> HomeEditorScreen(settings, nav, today = true)
                            "pages" -> PagesScreen(settings, nav)
                            "overlays" -> OverlaysScreen(settings, nav)
                            "add_block" -> AddBlockScreen(nav, today = arg == "today")
                            "block" -> BlockEditorScreen(settings, arg, nav)
                            "pick_apps" -> PickAppsScreen(settings, apps, arg, nav)
                            "pick_actions" -> PickActionsScreen(settings, arg, nav)
                            "widget" -> WidgetPickerScreen(arg, nav) { p, target -> startWidgetFlow(p, target, nav) }
                            "drawer" -> DrawerScreen(settings, nav)
                            "gestures" -> GesturesScreen(settings, apps, nav)
                            "pick_gesture_app" -> PickGestureAppScreen(settings, apps, arg, nav)
                            "icons" -> IconsScreen(settings, apps, nav)
                            "apps" -> AppsScreen(settings, apps, nav)
                            "permissions" -> PermissionsScreen(nav)
                            "backup" -> BackupScreen(nav)
                            "about" -> AboutScreen(nav)
                            else -> MainScreen(settings, nav) { finish() }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from granting "Display over other apps": start the overlays.
        com.nolx.launcher.system.SystemOverlays.sync(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pw", pendingWidgetId)
        outState.putString("pt", pendingTarget)
    }

    private var afterWidget: (() -> Unit)? = null

    private fun startWidgetFlow(p: Widgets.Provider, target: String, nav: Nav) {
        try {
            val id = Widgets.allocate(this)
            pendingWidgetId = id
            pendingTarget = target
            afterWidget = { nav.pop() }
            if (Widgets.bindIfAllowed(this, id, p)) {
                afterBind()
            } else {
                val i = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, p.user)
                bindLauncher.launch(i)
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't add that widget", Toast.LENGTH_SHORT).show()
            cancelPending()
        }
    }

    private fun afterBind() {
        val id = pendingWidgetId
        if (id < 0) return
        val info = Widgets.info(this, id)
        if (info?.configure != null) {
            try {
                // Prefer the host's own method (handles work profiles); fall back to a plain intent.
                if (!Widgets.startConfigure(this, id, REQ_CONFIGURE)) {
                    val i = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    configureLauncher.launch(i)
                }
            } catch (_: Exception) {
                finishWidget()
            }
        } else {
            finishWidget()
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CONFIGURE) {
            if (resultCode == RESULT_OK) finishWidget() else cancelPending()
        }
    }

    private fun finishWidget() {
        val id = pendingWidgetId
        if (id < 0) return
        val target = pendingTarget
        val repo = nolx.settings
        val height = Widgets.defaultHeightDp(this, id)
        val provider = Widgets.info(this, id)?.provider?.let { Widgets.providerKey(it) } ?: ""
        repo.update { s ->
            val existing = BlockOps.find(s, target)?.takeIf { it.type == BlockType.WIDGET }
            if (existing != null) {
                Widgets.delete(this, existing.widgetId)
                BlockOps.replace(s, existing.copy(widgetId = id, widgetProvider = provider, heightDp = height))
            } else {
                BlockOps.add(s, HomeBlock(type = BlockType.WIDGET, style = "plain", widgetId = id, widgetProvider = provider, heightDp = height), today = target == "today")
            }
        }
        pendingWidgetId = -1
        Toast.makeText(this, "Widget added to your home screen", Toast.LENGTH_SHORT).show()
        afterWidget?.invoke()
        afterWidget = null
    }

    private fun cancelPending() {
        if (pendingWidgetId >= 0) Widgets.delete(this, pendingWidgetId)
        pendingWidgetId = -1
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        private const val REQ_CONFIGURE = 5021
    }
}
