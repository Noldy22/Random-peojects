package com.nolx.launcher.ui.settings

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.asImageBitmap
import com.nolx.launcher.data.Edition
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nolx.launcher.BuildConfig
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.DrawerLayouts
import com.nolx.launcher.data.GestureConfig
import com.nolx.launcher.data.IconShapes
import com.nolx.launcher.data.IconStyles
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.SortModes
import com.nolx.launcher.nolx
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.AppLauncher
import com.nolx.launcher.system.NolxAccessibilityService
import com.nolx.launcher.system.NotificationService
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.home.Effects
import com.nolx.launcher.ui.theme.Fonts
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.NolxTheme
import com.nolx.launcher.ui.theme.Themes

private val warn = Color(0xFFFFB000)
private val good = Color(0xFF4CE38A)

/** Live status of the things NOLX needs from Android. Re-checked whenever the screen resumes. */
@Composable
private fun rememberSetupStatus(): Triple<Boolean, Boolean, Boolean> {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    return remember(tick) {
        Triple(AppLauncher.isDefaultLauncher(ctx), NotificationService.isEnabled(ctx), NolxAccessibilityService.isRunning || a11yEnabled(ctx))
    }
}

private fun a11yEnabled(ctx: android.content.Context): Boolean = try {
    val s = android.provider.Settings.Secure.getString(ctx.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    s.contains(ctx.packageName + "/")
} catch (_: Exception) {
    false
}

@Composable
fun MainScreen(settings: LauncherSettings, nav: Nav, onExit: () -> Unit) {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val (isDefault, notif, a11y) = rememberSetupStatus()
    SettingsScaffold("NOLX", onExit) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOLX", color = t.accent, fontFamily = Fonts.orbitron, fontWeight = FontWeight.Bold, fontSize = 46.sp,
                    letterSpacing = 8.sp, style = TextStyle(shadow = t.glowShadow(blur = 40f)))
                Text("LAUNCHER  ·  v${BuildConfig.VERSION_NAME}" + if (Edition.full) "  ·  FULL" else "", color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp, letterSpacing = 3.sp)
            }
        }
        val needExtras = Edition.full && (!notif || !a11y)
        if (!isDefault || needExtras) {
            section("Finish setting up")
            if (!isDefault) item {
                NavRow(Icons.Rounded.Home, "Make NOLX your home screen", "Tap, then choose NOLX", tint = warn) {
                    try { (ctx as? android.app.Activity)?.startActivityForResult(AppLauncher.defaultLauncherIntent(ctx), 40) } catch (_: Exception) {
                        Actions.start(ctx, Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
                    }
                }
            }
            if (needExtras) item {
                NavRow(Icons.Rounded.Security, "Turn on extra features", listOfNotNull(
                    if (!notif) "music controls & badges" else null, if (!a11y) "lock/recents gestures" else null,
                ).joinToString(" and "), tint = warn) { nav.push("permissions") }
            }
        }
        section("Customise")
        item { NavRow(Icons.Rounded.AutoAwesome, "Design style", (com.nolx.launcher.data.DesignStyles.byId(settings.styleId)?.name ?: "Custom") + " · complete looks, incl. iPhone style") { nav.push("styles") } }
        item { NavRow(Icons.Rounded.Palette, "Look & themes", Themes.byId(settings.themeId, ctx).name) { nav.push("look") } }
        item { NavRow(Icons.Rounded.Wallpaper, "Wallpapers", com.nolx.launcher.data.Wallpapers.byId(settings.wallpaperId)?.name ?: "Bundled wallpapers for every theme") { nav.push("wallpapers") } }
        item { NavRow(Icons.Rounded.DashboardCustomize, "Home screen", "${settings.homeBlocks.count { it.enabled }} blocks · presets") { nav.push("home") } }
        item { NavRow(Icons.Rounded.ViewCarousel, "Home pages", if (settings.pages.enabled) "On · Today, app pages, App Library" else "Off · swipe sideways between pages") { nav.push("pages") } }
        item {
            val names = buildList {
                if (settings.overlays.island) add("Island")
                if (settings.overlays.ring) add("Camera ring")
                if (settings.overlays.edgePanel) add("Edge panel")
                if (settings.overlays.edgeLighting) add("Edge lighting")
            }
            NavRow(Icons.Rounded.Layers, "Show in other apps", if (names.isEmpty()) "Control panel, island, edge panel, camera ring, edge lighting" else names.joinToString(" · ")) { nav.push("overlays") }
        }
        item { NavRow(Icons.Rounded.Apps, "App drawer", DrawerLayouts.all.firstOrNull { it.first == settings.drawer.layout }?.second) { nav.push("drawer") } }
        item { NavRow(Icons.Rounded.Gesture, "Gestures", "Swipes and double-tap") { nav.push("gestures") } }
        item { NavRow(Icons.Rounded.Category, "Icons", IconStyles.all.firstOrNull { it.first == settings.iconStyle }?.second) { nav.push("icons") } }
        item { NavRow(Icons.Rounded.VisibilityOff, "Hidden & renamed apps", "${settings.hiddenApps.size} hidden · ${settings.renamedApps.size} renamed") { nav.push("apps") } }
        section("System")
        item { NavRow(Icons.Rounded.Security, "Permissions & setup", if (isDefault && notif && a11y) "All set" else "Some features are off") { nav.push("permissions") } }
        item { NavRow(Icons.Rounded.Backup, "Backup & restore", null) { nav.push("backup") } }
        item { NavRow(Icons.Rounded.Info, "About & crash reports", null) { nav.push("about") } }
    }
}

// ------------------------------------------------------------------ look

@Composable
private fun ThemeCard(theme: NolxTheme, selected: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val thumb = remember(theme.id) { com.nolx.launcher.data.Wallpapers.defaultFor(theme.id)?.let { com.nolx.launcher.data.Wallpapers.thumb(ctx, it.id) }?.asImageBitmap() }
    CompositionLocalProvider(LocalNolxTheme provides theme) {
        Box(
            Modifier.width(132.dp).height(210.dp).clip(RoundedCornerShape(18.dp)).background(theme.background)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) theme.accent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
        ) {
            if (thumb != null) {
                Image(thumb, null, Modifier.matchParentSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Box(Modifier.matchParentSize().background(theme.background.copy(alpha = 0.35f)))
            }
          Box(Modifier.matchParentSize().padding(12.dp)) {
            Column {
                Text("21:47", color = theme.text, fontFamily = theme.displayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp,
                    style = TextStyle(shadow = theme.glowShadow(blur = 18f)))
                Text(if (theme.uppercaseLabels) "SUN 06 DEC" else "Sunday, 6 Dec", color = theme.textDim, fontFamily = theme.bodyFont, fontSize = 10.sp)
                Spacer(Modifier.height(10.dp))
                NPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.fillMaxWidth(0.8f).height(4.dp).background(theme.accent))
                        Box(Modifier.fillMaxWidth(0.55f).height(4.dp).background(theme.accent2))
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { Box(Modifier.size(18.dp).clip(CircleShape).background(theme.accent.copy(alpha = 0.25f)).border(1.dp, theme.accent, CircleShape)) }
                }
                Spacer(Modifier.height(10.dp))
                Text(theme.name, color = theme.text, fontFamily = theme.bodyFont, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = theme.accent, modifier = Modifier.align(Alignment.TopEnd).size(20.dp))
          }
        }
    }
}

@Composable
fun LookScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    var customColor by remember { mutableStateOf(false) }
    SettingsScaffold("Look & themes", nav.pop) {
        item { NavRow(Icons.Rounded.AutoAwesome, "Design styles", "Complete looks: Island (iPhone style), Pixel, Dot Matrix, Metro and more") { nav.push("styles") } }
        section("Theme")
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Themes.ids) { id ->
                    val th = remember(id) { Themes.byId(id, ctx) }
                    ThemeCard(th, settings.themeId == id) {
                        repo.update { it.copy(themeId = id) }
                        com.nolx.launcher.data.Wallpapers.matchTheme(ctx, id)
                    }
                }
            }
        }
        item { InfoText(Themes.byId(settings.themeId, ctx).tagline) }
        section("Accent colour")
        item {
            Card {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val base = Themes.byId(settings.themeId, ctx).accent
                        Swatch(base, settings.accent == null, "Theme") { repo.update { it.copy(accent = null) } }
                        for (c in Themes.accentPalette) {
                            Swatch(Color(c.toInt()), settings.accent == c) { repo.update { it.copy(accent = c) } }
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).border(1.5.dp, t.textDim, CircleShape).clickable { customColor = true },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Colorize, "Custom", tint = t.text, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
        section("Text")
        item {
            ChoiceRow("Font", Fonts.all, settings.fontId, fontFor = { Fonts.byId(it) }) { f -> repo.update { it.copy(fontId = f) } }
        }
        section("Background")
        item {
            SliderRow("Wallpaper dimming", settings.wallpaperDim, 0f..1f, label = { if (it >= 0.99f) "Pure black" else "${(it * 100).toInt()}%" }) { v ->
                repo.update { it.copy(wallpaperDim = v) }
            }
        }
        item { InfoText("Pure black looks amazing on your Pixel's OLED screen and saves battery.") }
        item {
            ChoiceRow("Background effect", listOf("theme" to "Theme default") + Effects.all, settings.bgEffect) { e -> repo.update { it.copy(bgEffect = e) } }
        }
        item { NavRow(Icons.Rounded.Wallpaper, "Wallpapers", if (settings.wallpaperAuto) "Changes with the theme" else "Pick a bundled wallpaper or your own") { nav.push("wallpapers") } }
        item { SwitchRow("Blur wallpaper behind app drawer", "Uses Android's window blur (may not work in battery saver)", settings.blurDrawer) { on -> repo.update { it.copy(blurDrawer = on) } } }
        section("Layout & feel")
        item { SliderRow("Interface scale", settings.uiScale, 0.8f..1.25f, label = { "${(it * 100).toInt()}%" }) { v -> repo.update { it.copy(uiScale = (v * 20).toInt() / 20f) } } }
        item { SliderRow("Home side margin", settings.homePaddingDp.toFloat(), 0f..40f, label = { "${it.toInt()} dp" }) { v -> repo.update { it.copy(homePaddingDp = v.toInt()) } } }
        item { SwitchRow("Show status bar", "Hide it for a cleaner home screen (swipe down still works)", settings.showStatusBar) { on -> repo.update { it.copy(showStatusBar = on) } } }
        item {
            SwitchRow(
                "Dynamic Island", "Black pill around the front camera that shows music, charging and the torch. Tap it to expand. Shows on the home screen and app drawer",
                settings.dynamicIsland,
            ) { on -> repo.update { it.copy(dynamicIsland = on) } }
        }
        item { NavRow(Icons.Rounded.Layers, "Show in other apps", "Control panel, island, edge panel, camera ring or edge lighting") { nav.push("overlays") } }
        item { SwitchRow("Allow rotation", null, settings.allowRotation) { on -> repo.update { it.copy(allowRotation = on) } } }
        item { SwitchRow("Vibration feedback", null, settings.haptics) { on -> repo.update { it.copy(haptics = on) } } }
    }
    if (customColor) {
        var hue by remember { mutableFloatStateOf(190f) }
        var sat by remember { mutableFloatStateOf(1f) }
        var v by remember { mutableFloatStateOf(1f) }
        val c = Color.hsv(hue, sat, v)
        AlertDialog(
            onDismissRequest = { customColor = false },
            title = { Text("Custom accent") },
            text = {
                Column {
                    Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(c))
                    Spacer(Modifier.height(10.dp))
                    Text("Hue"); Slider(hue, { hue = it }, valueRange = 0f..360f)
                    Text("Saturation"); Slider(sat, { sat = it }, valueRange = 0f..1f)
                    Text("Brightness"); Slider(v, { v = it }, valueRange = 0.2f..1f)
                }
            },
            confirmButton = {
                TextButton({
                    val argb = c.toArgb().toLong() and 0xFFFFFFFFL
                    repo.update { it.copy(accent = argb) }
                    customColor = false
                }) { Text("Use colour") }
            },
            dismissButton = { TextButton({ customColor = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Swatch(c: Color, selected: Boolean, label: String? = null, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(c)
                .border(if (selected) 3.dp else 1.dp, if (selected) t.text else Color.White.copy(alpha = 0.2f), CircleShape)
                .clickable(onClick = onClick),
        )
        if (label != null) Text(label, fontSize = 10.sp, color = t.textDim)
    }
}

// ------------------------------------------------------------------ drawer

@Composable
fun DrawerScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    val d = settings.drawer
    fun upd(f: (com.nolx.launcher.data.DrawerConfig) -> com.nolx.launcher.data.DrawerConfig) = repo.update { it.copy(drawer = f(it.drawer)) }
    SettingsScaffold("App drawer", nav.pop) {
        section("Arrangement")
        for ((id, label) in DrawerLayouts.all) {
            item(key = "layout_$id") {
                val sel = d.layout == id
                Card(Modifier.border(if (sel) 2.dp else 0.dp, if (sel) t.accent else Color.Transparent, RoundedCornerShape(minOf(t.corner.value, 22f).dp + 4.dp))) {
                    Row(Modifier.fillMaxWidth().clickable { upd { it.copy(layout = id) } }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        LayoutGlyph(id, if (sel) t.accent else t.textDim)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            Text(DrawerLayouts.descriptions[id] ?: "", color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        section("Grid")
        item { SliderRow("Columns", d.columns.toFloat(), 3f..7f, steps = 3, label = { it.toInt().toString() }) { v -> upd { it.copy(columns = v.toInt()) } } }
        if (d.layout == "pages") item { SliderRow("Rows per page", d.rows.toFloat(), 3f..9f, steps = 5, label = { it.toInt().toString() }) { v -> upd { it.copy(rows = v.toInt()) } } }
        item { ChipsRow("Sort apps", SortModes.all, d.sort) { s -> upd { it.copy(sort = s) } } }
        item { SwitchRow("Show app names", null, d.showLabels) { on -> upd { it.copy(showLabels = on) } } }
        item { SwitchRow("Suggested apps row", "Your most used apps at the top", d.showSuggestions) { on -> upd { it.copy(showSuggestions = on) } } }
        item { SliderRow("Background opacity", d.backgroundAlpha, 0.3f..1f, label = { "${(it * 100).toInt()}%" }) { v -> upd { it.copy(backgroundAlpha = v) } } }
        section("Search")
        item { SwitchRow("Search bar at the bottom", "Easier to reach with one hand", d.searchAtBottom) { on -> upd { it.copy(searchAtBottom = on) } } }
        item { SwitchRow("Open keyboard automatically", "Start typing as soon as the drawer opens", d.autoKeyboard) { on -> upd { it.copy(autoKeyboard = on) } } }
        item { SwitchRow("Enter opens the first result", null, d.launchOnEnter) { on -> upd { it.copy(launchOnEnter = on) } } }
        item { SwitchRow("Find hidden apps by searching", null, d.searchHidden) { on -> upd { it.copy(searchHidden = on) } } }
        item { SwitchRow("Web & Play Store results", null, d.webSearch) { on -> upd { it.copy(webSearch = on) } } }
    }
}

@Composable
private fun LayoutGlyph(id: String, c: Color) {
    Canvas(Modifier.size(34.dp)) {
        val s = size.width
        val dot = s / 9
        when (id) {
            "pages" -> {
                for (r in 0..2) for (col in 0..2) drawCircle(c, dot, androidx.compose.ui.geometry.Offset(s * (0.2f + col * 0.3f), s * (0.18f + r * 0.27f)))
                drawLine(c, androidx.compose.ui.geometry.Offset(s * 0.35f, s * 0.95f), androidx.compose.ui.geometry.Offset(s * 0.65f, s * 0.95f), strokeWidth = 4f)
            }
            "folders" -> for (r in 0..1) for (col in 0..1) drawRoundRect(c, androidx.compose.ui.geometry.Offset(s * (0.05f + col * 0.5f), s * (0.05f + r * 0.5f)),
                androidx.compose.ui.geometry.Size(s * 0.4f, s * 0.4f), androidx.compose.ui.geometry.CornerRadius(6f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            "tabs" -> {
                drawRoundRect(c, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Size(s * 0.45f, s * 0.2f), androidx.compose.ui.geometry.CornerRadius(10f))
                drawRoundRect(c.copy(alpha = 0.4f), androidx.compose.ui.geometry.Offset(s * 0.55f, 0f), androidx.compose.ui.geometry.Size(s * 0.45f, s * 0.2f), androidx.compose.ui.geometry.CornerRadius(10f))
                for (r in 0..1) for (col in 0..2) drawCircle(c, dot, androidx.compose.ui.geometry.Offset(s * (0.2f + col * 0.3f), s * (0.5f + r * 0.3f)))
            }
            "alphabet" -> for (col in 0..2) {
                drawLine(c, androidx.compose.ui.geometry.Offset(s * (0.15f + col * 0.35f), s * 0.1f), androidx.compose.ui.geometry.Offset(s * (0.15f + col * 0.35f), s * 0.25f), strokeWidth = 5f)
                for (r in 0..2) drawLine(c.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(s * (0.08f + col * 0.35f), s * (0.42f + r * 0.2f)), androidx.compose.ui.geometry.Offset(s * (0.3f + col * 0.35f), s * (0.42f + r * 0.2f)), strokeWidth = 4f)
            }
            "grid" -> for (r in 0..3) for (col in 0..2) drawCircle(c, dot * 0.9f, androidx.compose.ui.geometry.Offset(s * (0.2f + col * 0.3f), s * (0.12f + r * 0.25f)))
            else -> for (r in 0..3) drawLine(c, androidx.compose.ui.geometry.Offset(s * 0.1f, s * (0.15f + r * 0.23f)), androidx.compose.ui.geometry.Offset(s * 0.9f, s * (0.15f + r * 0.23f)), strokeWidth = 4f)
        }
    }
}

// ------------------------------------------------------------------ gestures

private val gestureNames = listOf(
    "swipeUp" to "Swipe up",
    "swipeDown" to "Swipe down",
    "swipeLeft" to "Swipe left",
    "swipeRight" to "Swipe right",
    "doubleTap" to "Double-tap",
)

private fun GestureConfig.get(name: String) = when (name) {
    "swipeUp" -> swipeUp; "swipeDown" -> swipeDown; "swipeLeft" -> swipeLeft; "swipeRight" -> swipeRight; else -> doubleTap
}

fun GestureConfig.with(name: String, v: String) = when (name) {
    "swipeUp" -> copy(swipeUp = v); "swipeDown" -> copy(swipeDown = v); "swipeLeft" -> copy(swipeLeft = v); "swipeRight" -> copy(swipeRight = v); else -> copy(doubleTap = v)
}

@Composable
fun GesturesScreen(settings: LauncherSettings, apps: List<AppEntry>, nav: Nav) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    val (_, _, a11y) = rememberSetupStatus()
    val appLabel: (String) -> String? = { k -> apps.firstOrNull { it.key == k }?.let { settings.renamedApps[it.key] ?: it.label } }
    val options = Actions.choices.filter { it.id != "app" }.map { it.id to (it.label + if (it.needsAccessibility) " *" else "") } + ("app" to "Open an app…")
    SettingsScaffold("Gestures", nav.pop) {
        item { InfoText("Gestures work on empty parts of the home screen. Long-press opens the home menu, or a block's menu.") }
        for ((name, label) in gestureNames) {
            item(key = name) {
                val cur = settings.gestures.get(name)
                ChoiceRow(label, options, if (cur.startsWith("app:")) "app" else cur, subtitle = Actions.label(cur, appLabel)) { v ->
                    if (v == "app") nav.push("pick_gesture_app:$name")
                    else repo.update { it.copy(gestures = it.gestures.with(name, v)) }
                }
            }
        }
        if (!Edition.full) {
            item { InfoText("Lock screen, recent apps, screenshot and power menu gestures need NOLX Full. See Permissions & setup.") }
        } else if (!a11y) {
            item {
                NavRow(Icons.Rounded.Accessibility, "* Needs NOLX gestures in Accessibility", "Tap to see how to turn it on", tint = warn) { nav.push("permissions") }
            }
        }
    }
}

@Composable
fun PickGestureAppScreen(settings: LauncherSettings, apps: List<AppEntry>, gesture: String, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val labels: (AppEntry) -> String = { settings.renamedApps[it.key] ?: it.label }
    SettingsScaffold("Choose app", nav.pop) {
        items(apps.sortedBy { labels(it).lowercase() }, key = { it.key }) { a ->
            Card {
                Row(Modifier.fillMaxWidth().clickable {
                    ctx.nolx.settings.update { it.copy(gestures = it.gestures.with(gesture, "app:${a.key}")) }
                    nav.pop()
                }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val bmp = rememberAppIcon(a)
                    Box(Modifier.size(38.dp)) { if (bmp != null) Image(bmp, null, Modifier.size(38.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(labels(a), color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ icons

@Composable
fun IconsScreen(settings: LauncherSettings, apps: List<AppEntry>, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    val packs = remember { ctx.nolx.icons.packs.installedPacks() }
    val sample = remember(apps) { com.nolx.launcher.ui.home.defaultApps(apps, 5) }
    SettingsScaffold("Icons", nav.pop) {
        item {
            Card {
                Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (a in sample) {
                        val bmp = rememberAppIcon(a)
                        Box(Modifier.size(settings.iconSize.dp)) { if (bmp != null) Image(bmp, null, Modifier.size(settings.iconSize.dp)) }
                    }
                }
            }
        }
        section("Style")
        item { ChipsRow(null, IconStyles.all, settings.iconStyle) { s -> repo.update { it.copy(iconStyle = s) } } }
        item { InfoText("Themed and neon icons use each app's monochrome icon (Android 13+) tinted with your accent colour.") }
        section("Shape")
        item {
            Card {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((id, label) in IconShapes.all) {
                        val sel = settings.iconShape == id
                        Column(
                            Modifier.clip(RoundedCornerShape(12.dp)).clickable { repo.update { it.copy(iconShape = id) } }.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Canvas(Modifier.size(44.dp)) {
                                val p = IconShapes.path(if (id == "system") "squircle" else id, size.width).asComposePath()
                                drawPath(p, if (sel) t.accent else t.textDim.copy(alpha = 0.4f))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(label, fontSize = 11.sp, color = if (sel) t.accent else t.textDim)
                        }
                    }
                }
            }
        }
        section(if (Edition.full) "Size & badges" else "Size")
        item {
            ChipsRow("Real phone proportions", com.nolx.launcher.data.PhoneGrids.all, settings.phoneGrid) { v -> repo.update { it.copy(phoneGrid = v) } }
        }
        if (settings.phoneGrid.isNotEmpty()) {
            item {
                InfoText(
                    "Icon size, spacing, app names and the dock are measured from a real " +
                        (if (settings.phoneGrid == "iphone") "iPhone (iOS 26): icons are 16% of the screen width, 4 columns, a glass dock near the edges."
                        else "Galaxy (One UI): icons are 16% of the screen width, 4 columns, small names, and a dock with no background.") +
                        " Choose Off to set the icon size yourself.",
                )
            }
        } else {
            item { SliderRow("Icon size", settings.iconSize.toFloat(), 36f..76f, label = { "${it.toInt()} dp" }) { v -> repo.update { it.copy(iconSize = v.toInt()) } } }
        }
        if (Edition.full) item { SwitchRow("Notification badges", "Count bubbles on apps with notifications (needs notification access)", settings.showBadges) { on -> repo.update { it.copy(showBadges = on) } } }
        section("Icon pack")
        item {
            ChoiceRow(
                "Icon pack", listOf("" to "None") + packs.map { it.packageName to it.label }, settings.iconPack ?: "",
                subtitle = if (packs.isEmpty()) "Install any icon pack from the Play Store" else "${packs.size} installed",
            ) { p -> repo.update { it.copy(iconPack = p.ifEmpty { null }) } }
        }
    }
}

// ------------------------------------------------------------------ hidden & renamed

@Composable
fun AppsScreen(settings: LauncherSettings, apps: List<AppEntry>, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    val hidden = apps.filter { it.key in settings.hiddenApps }
    val renamed = apps.filter { it.key in settings.renamedApps }
    SettingsScaffold("Hidden & renamed", nav.pop) {
        section("Hidden apps")
        if (hidden.isEmpty()) item { InfoText("No hidden apps. Long-press any app → Hide from drawer.") }
        items(hidden, key = { "h" + it.key }) { a ->
            AppRowWithAction(a, settings.renamedApps[a.key] ?: a.label, "Open", "Unhide",
                onPrimary = { AppLauncher.launch(ctx, a) }) { repo.update { it.copy(hiddenApps = it.hiddenApps - a.key) } }
        }
        section("Renamed apps")
        if (renamed.isEmpty()) item { InfoText("No renamed apps. Long-press any app → Rename.") }
        items(renamed, key = { "r" + it.key }) { a ->
            AppRowWithAction(a, "${settings.renamedApps[a.key]}  (${a.label})", null, "Reset", onPrimary = {}) {
                repo.update { it.copy(renamedApps = it.renamedApps - a.key) }
            }
        }
        if (settings.categoryOverrides.isNotEmpty()) {
            section("Categories")
            item { NavRow(Icons.Rounded.RestartAlt, "Reset ${settings.categoryOverrides.size} category changes", null) { repo.update { it.copy(categoryOverrides = emptyMap()) } } }
        }
        @Suppress("UNUSED_EXPRESSION") t
    }
}

@Composable
private fun AppRowWithAction(a: AppEntry, label: String, primary: String?, secondary: String, onPrimary: () -> Unit, onSecondary: () -> Unit) {
    val t = LocalNolxTheme.current
    Card {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val bmp = rememberAppIcon(a)
            Box(Modifier.size(36.dp)) { if (bmp != null) Image(bmp, null, Modifier.size(36.dp)) }
            Spacer(Modifier.width(12.dp))
            Text(label, color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (primary != null) TextButton(onPrimary) { Text(primary) }
            TextButton(onSecondary) { Text(secondary) }
        }
    }
}

// ------------------------------------------------------------------ permissions

@Composable
fun PermissionsScreen(nav: Nav) {
    val ctx = LocalContext.current
    val (isDefault, notif, a11y) = rememberSetupStatus()
    SettingsScaffold("Permissions & setup", nav.pop) {
        item {
            StatusCard(
                Icons.Rounded.Home, "Default home app", isDefault,
                "NOLX needs to be your home app to replace the Pixel launcher.", "Set as default",
            ) {
                try { (ctx as? android.app.Activity)?.startActivityForResult(AppLauncher.defaultLauncherIntent(ctx), 40) } catch (_: Exception) {
                    Actions.start(ctx, Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
                }
            }
        }
        if (Edition.full) {
            item {
                StatusCard(
                    Icons.Rounded.MusicNote, "Notification access", notif,
                    "For the Now Playing music controls and notification badges. NOLX never stores or sends your notifications anywhere.",
                    "Open settings",
                ) { Actions.openNotificationAccess(ctx) }
            }
            item {
                StatusCard(
                    Icons.Rounded.Accessibility, "NOLX gestures (Accessibility)", a11y,
                    "For double-tap to lock, recent apps, quick settings, screenshot and power menu. NOLX does not read your screen.",
                    "Open settings",
                ) { Actions.start(ctx, Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
            section("If Android blocks a setting")
            item {
                InfoText(
                    "Because NOLX was installed from an APK (not the Play Store), Android may grey out Accessibility or Notification access with a \"Restricted setting\" message. To fix it:\n\n" +
                        "1. Tap \"Open NOLX app info\" below\n2. Tap the ⋮ menu (top right)\n3. Tap \"Allow restricted settings\" and confirm\n4. Come back and turn the setting on",
                )
            }
            item { NavRow(Icons.Rounded.Info, "Open NOLX app info", null) { Actions.openAppInfoForSelf(ctx) } }
        } else {
            section("NOLX Full")
            item {
                InfoText(
                    "This is the standard edition. It leaves out two features that Google Play Protect blocks in apps installed from a downloaded APK:\n\n" +
                        "• Music card (play, pause, skip, album art) and notification badges, which need notification access\n" +
                        "• Double-tap to lock, recent apps, screenshot and power menu gestures, which need an accessibility service\n\n" +
                        "To get them, install the APK ending in -full from the same GitHub release over this one. Your settings stay. " +
                        "Play Protect will block it unless you first turn off \"Scan apps with Play Protect\" " +
                        "(Play Store, tap your profile picture, Play Protect, the gear icon). Install, then turn scanning back on. " +
                        "Installing from a computer with adb also works.",
                )
            }
        }
    }
}

@Composable
internal fun StatusCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, ok: Boolean, body: String, button: String, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = t.accent)
                Spacer(Modifier.width(12.dp))
                Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (ok) "ON" else "OFF", color = if (ok) good else warn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(body, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp)
            if (!ok) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick) { Text(button) }
            }
        }
    }
}

// ------------------------------------------------------------------ backup

@Composable
fun BackupScreen(nav: Nav) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    var confirmReset by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(repo.exportJson().toByteArray()) }
            Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(ctx, "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) try {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
            repo.backupCurrent()
            Toast.makeText(ctx, if (repo.importJson(text)) "Backup restored" else "That file isn't a NOLX backup", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(ctx, "Couldn't read that file", Toast.LENGTH_SHORT).show()
        }
    }
    SettingsScaffold("Backup & restore", nav.pop) {
        item { NavRow(Icons.Rounded.Upload, "Save a backup file", "All your themes, layout and settings") { export.launch("nolx-backup.json") } }
        item { NavRow(Icons.Rounded.Download, "Restore from a backup file", null) { import.launch(arrayOf("application/json", "text/plain", "*/*")) } }
        if (repo.hasBackup()) item {
            NavRow(Icons.Rounded.History, "Undo last big change", "Brings back the layout from before your last preset, reset or restore") {
                if (repo.restoreBackup()) Toast.makeText(ctx, "Previous layout restored", Toast.LENGTH_SHORT).show()
            }
        }
        item { NavRow(Icons.Rounded.RestartAlt, "Reset everything to defaults", null, tint = Color(0xFFFF6B6B)) { confirmReset = true } }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset NOLX?") },
            text = { Text("Themes, home layout, gestures and app names go back to defaults. You can undo this from this screen.") },
            confirmButton = { TextButton({ repo.resetToDefaults(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel") } },
        )
    }
}

// ------------------------------------------------------------------ about

@Composable
fun AboutScreen(nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    var report by remember { mutableStateOf(ctx.nolx.lastCrashReport()) }
    SettingsScaffold("About", nav.pop) {
        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("NOLX Launcher", color = t.text, fontFamily = t.displayFont, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${Edition.name} edition", color = t.textDim, fontSize = 13.sp)
                    Text("Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MODEL}", color = t.textDim, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Fonts: Orbitron, Rajdhani, Share Tech Mono, Space Grotesk and Audiowide, under the SIL Open Font License.", color = t.textDim, fontSize = 12.sp)
                }
            }
        }
        section("Crash report")
        val r = report
        if (r == null) {
            item { InfoText("No crashes recorded. 🎉") }
        } else {
            item {
                Card {
                    SelectionContainer {
                        Text(r, color = t.text, fontFamily = FontFamily.Monospace, fontSize = 10.sp,
                            modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(12.dp))
                    }
                }
            }
            item {
                NavRow(Icons.Rounded.Share, "Share crash report", null) {
                    Actions.start(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, r), "Share report"))
                }
            }
            item { NavRow(Icons.Rounded.DeleteOutline, "Clear crash report", null) { ctx.nolx.clearCrashReport(); report = null } }
        }
    }
    LaunchedEffect(Unit) { report = ctx.nolx.lastCrashReport() }
}
