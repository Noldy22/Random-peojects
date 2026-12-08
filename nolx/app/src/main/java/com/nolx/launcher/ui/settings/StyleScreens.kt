package com.nolx.launcher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.DesignStyle
import com.nolx.launcher.data.DesignStyles
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.Wallpapers
import com.nolx.launcher.nolx
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.frostColor
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.NolxTheme
import com.nolx.launcher.ui.theme.Themes

@Composable
private fun rememberThumb(id: String?): androidx.compose.ui.graphics.ImageBitmap? {
    val ctx = LocalContext.current
    return remember(id) { id?.let { Wallpapers.thumb(ctx, it)?.asImageBitmap() } }
}

private fun iconShapeFor(style: DesignStyle): Shape = when (style.iconShape) {
    "circle" -> CircleShape
    "square" -> RoundedCornerShape(0.dp)
    "rounded" -> RoundedCornerShape(5.dp)
    "teardrop" -> RoundedCornerShape(topStart = 50.dp, topEnd = 50.dp, bottomStart = 50.dp, bottomEnd = 3.dp)
    "ios", "oneui", "squircle" -> com.nolx.launcher.ui.components.IconOutline(style.iconShape)
    else -> RoundedCornerShape(7.dp)
}

/** Colours that read as "full colour app icons" in the little previews. */
private val brandish = listOf(Color(0xFF34C759), Color(0xFF0A84FF), Color(0xFFFF9F0A), Color(0xFFFF375F),
    Color(0xFF5E5CE6), Color(0xFF30B0C7), Color(0xFFFFD60A), Color(0xFFBF5AF2))

/** A tiny phone mock-up of a design style: its wallpaper with a sketch of its home layout on top. */
@Composable
fun StylePreview(style: DesignStyle, theme: NolxTheme, modifier: Modifier = Modifier) {
    val thumb = rememberThumb(style.wallpaper)
    val shape = iconShapeFor(style)
    CompositionLocalProvider(LocalNolxTheme provides theme) {
        Box(modifier.background(theme.background)) {
            if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = style.wallpaperDim)))
            Column(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 12.dp)) {
                fun icon(i: Int): Modifier = when (style.iconStyle) {
                    "original" -> Modifier.clip(shape).background(brandish[i % brandish.size])
                    "glass" -> Modifier.clip(shape).background(brandish[i % brandish.size]).border(0.8.dp, Color.White.copy(alpha = 0.7f), shape)
                    "clear" -> Modifier.clip(shape).background(Color.White.copy(alpha = 0.25f)).border(0.8.dp, Color.White.copy(alpha = 0.7f), shape)
                    "mono" -> Modifier.clip(shape).background(Color.White.copy(alpha = if (theme.isLight) 0.0f else 0.16f))
                        .border(1.dp, theme.text.copy(alpha = 0.7f), shape)
                    "neon" -> Modifier.clip(shape).border(1.2.dp, theme.accent, shape)
                    else -> Modifier.clip(shape).background(theme.accent.copy(alpha = 0.28f)).border(1.dp, theme.accent.copy(alpha = 0.8f), shape)
                }
                val time = "9:41"
                when (style.preset) {
                    "island" -> {
                        // Dynamic Island, two small widgets, then the app grid.
                        Box(Modifier.align(Alignment.CenterHorizontally).size(30.dp, 9.dp).clip(RoundedCornerShape(50)).background(Color.Black))
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(frostColor(theme)).padding(5.dp)) {
                                Text("MON", color = theme.accent2, fontSize = 5.sp, fontWeight = FontWeight.Bold, fontFamily = theme.bodyFont)
                                Text("7", color = theme.text, fontSize = 14.sp, lineHeight = 14.sp, fontFamily = theme.displayFont)
                            }
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(frostColor(theme)).padding(5.dp)) {
                                Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF1C1C1E)))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        repeat(3) { r ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                repeat(4) { c -> Box(Modifier.size(16.dp).then(icon(r * 4 + c))) }
                            }
                        }
                    }
                    "oneui" -> {
                        Spacer(Modifier.height(14.dp))
                        Text(time, color = theme.text, fontSize = 22.sp, fontWeight = FontWeight.Light, fontFamily = theme.displayFont,
                            modifier = Modifier.align(Alignment.CenterHorizontally))
                        Text("Mon, 7 December", color = theme.text, fontSize = 7.sp, fontFamily = theme.bodyFont,
                            modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    "metro" -> {
                        Text(time, color = theme.text, fontSize = 16.sp, fontFamily = theme.displayFont)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.weight(1f).aspectRatio(1f).background(brandish[1]))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                repeat(2) { r ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        repeat(2) { c -> Box(Modifier.weight(1f).aspectRatio(1f).background(brandish[2 + r * 2 + c])) }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth().height(28.dp).background(brandish[6]))
                    }
                    "minimal", "dot" -> {
                        Spacer(Modifier.height(10.dp))
                        Text(if (style.preset == "dot") "09\n41" else time, color = theme.text, fontSize = if (style.preset == "dot") 22.sp else 20.sp,
                            lineHeight = 22.sp, fontFamily = theme.displayFont)
                        Spacer(Modifier.height(14.dp))
                        for (n in listOf("Phone", "Chrome", "Music")) {
                            Text(if (theme.uppercaseLabels) n.uppercase() else n, color = theme.text, fontSize = 9.sp, fontFamily = theme.displayFont)
                        }
                    }
                    "pixel" -> {
                        Spacer(Modifier.height(8.dp))
                        Text("Mon, 7 Dec", color = theme.text, fontSize = 11.sp, fontFamily = theme.bodyFont)
                    }
                    "focus" -> {
                        Spacer(Modifier.weight(0.4f))
                        Text("It's quarter\npast nine", color = theme.text, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, fontFamily = theme.displayFont)
                    }
                    else -> {
                        Text(time, color = theme.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = theme.displayFont,
                            style = TextStyle(shadow = theme.glowShadow(blur = 12f)))
                        Spacer(Modifier.height(6.dp))
                        NPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.fillMaxWidth(0.8f).height(3.dp).background(theme.accent))
                                Box(Modifier.fillMaxWidth(0.6f).height(3.dp).background(theme.accent2))
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (style.preset == "pixel") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(5) { c -> Box(Modifier.size(15.dp).then(icon(c + 3))) }
                    }
                }
                if (style.preset == "oneui") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(4) { c -> Box(Modifier.size(16.dp).then(icon(c + 4))) }
                    }
                    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(13.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.85f)))
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.Center) {
                        repeat(3) { i -> Box(Modifier.padding(horizontal = 2.dp).size(3.dp).clip(CircleShape).background(theme.text.copy(alpha = if (i == 0) 1f else 0.4f))) }
                    }
                }
                if (style.preset == "island") {
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp).size(28.dp, 8.dp).clip(RoundedCornerShape(50)).background(frostColor(theme)))
                }
                if (style.preset != "metro") {
                    val dockMod = when (style.preset) {
                        "island" -> Modifier.clip(RoundedCornerShape(12.dp)).background(frostColor(theme)).padding(vertical = 6.dp)
                        else -> Modifier.padding(vertical = 4.dp)
                    }
                    Row(Modifier.fillMaxWidth().then(dockMod), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(if (style.preset == "pixel") 5 else 4) { c -> Box(Modifier.size(16.dp).then(icon(c))) }
                    }
                }
                if (style.preset == "pixel") {
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50)).background(theme.surface))
                }
            }
        }
    }
}

@Composable
fun StylesScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    var pending by remember { mutableStateOf<DesignStyle?>(null) }
    SettingsScaffold("Design styles", nav.pop) {
        item {
            InfoText(
                "Each style is a complete look: theme, home layout, icons, app drawer and wallpaper. " +
                    "Pick one, then change any part of it in the other settings. Your current setup is saved first, so you can undo it in Backup.",
            )
        }
        for (pair in DesignStyles.all.chunked(2)) {
            item(key = pair.first().id) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (style in pair) {
                        val theme = remember(style.themeId) { Themes.byId(style.themeId, ctx) }
                        val selected = settings.styleId == style.id
                        Column(Modifier.weight(1f).clickable { pending = style }) {
                            Box {
                                StylePreview(
                                    style, theme,
                                    Modifier.fillMaxWidth().aspectRatio(9f / 18.5f).clip(RoundedCornerShape(22.dp))
                                        .border(if (selected) 3.dp else 1.dp, if (selected) t.accent else Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
                                )
                                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = t.accent, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(style.name, color = t.text, fontFamily = t.bodyFont, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(style.tagline, color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp, lineHeight = 15.sp, minLines = 2, maxLines = 2)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    pending?.let { style ->
        var withWallpaper by remember(style.id) { mutableStateOf(settings.wallpaperAuto) }
        val extras = remember(style.id) { DesignStyles.overlayNames(style) }
        var everywhere by remember(style.id) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Use ${style.name}?") },
            text = {
                Column {
                    Text("This changes your theme, home layout, icons and app drawer. Your current setup is saved, and Backup can bring it back.", fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().clickable { withWallpaper = !withWallpaper }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(withWallpaper, onCheckedChange = { withWallpaper = it })
                        Text("Change wallpaper too", fontSize = 15.sp)
                    }
                    if (extras.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().clickable { everywhere = !everywhere }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(everywhere, onCheckedChange = { everywhere = it })
                            Text("Show the ${extras.joinToString(" and ")} in other apps too", fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    applyStyle(ctx, settings, style, withWallpaper, everywhere && extras.isNotEmpty())
                    pending = null
                    // Over-other-apps features need one permission first.
                    if (everywhere && extras.isNotEmpty() && !com.nolx.launcher.system.SystemOverlays.available(ctx)) nav.push("overlays")
                }) { Text("Apply") }
            },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } },
        )
    }
}

/** Applies a design style: backs up the current setup, swaps the settings and (optionally) the wallpaper. */
fun applyStyle(ctx: android.content.Context, settings: LauncherSettings, style: DesignStyle, withWallpaper: Boolean, everywhere: Boolean = true) {
    val repo = ctx.nolx.settings
    repo.backupCurrent()
    (settings.homeBlocks + settings.todayBlocks).filter { it.type == BlockType.WIDGET }.forEach { Widgets.delete(ctx, it.widgetId) }
    repo.update { DesignStyles.apply(it, style, everywhere) }
    if (withWallpaper) Wallpapers.apply(ctx, style.wallpaper, Wallpapers.lockWanted(settings))
}

@Composable
fun WallpapersScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    SettingsScaffold("Wallpapers", nav.pop) {
        item {
            SwitchRow("Match wallpaper to theme", "Switch to the theme's wallpaper when you change theme or style", settings.wallpaperAuto) { on ->
                repo.update { it.copy(wallpaperAuto = on) }
            }
        }
        item {
            SwitchRow(
                "Lock screen matches", "Put the same wallpaper on the lock screen. The Pixel lock screen clock takes its colours from it",
                Wallpapers.lockWanted(settings),
            ) { on -> repo.update { it.copy(lockMatch = on, wallpaperLock = false) } }
        }
        val current = Wallpapers.byId(settings.wallpaperId)
        if (current != null && settings.lockWallpaperId != current.id) item {
            NavRow(Icons.Rounded.Lock, "Put ${current.name} on the lock screen now", "Your lock screen doesn't match the home screen yet") {
                Wallpapers.apply(ctx, current.id, lockToo = true, home = false)
            }
        }
        item { NavRow(Icons.Rounded.Image, "Use my own picture", "Opens Android's wallpaper picker") { Actions.runSystem(ctx, "wallpaper") } }
        val order = listOf(settings.themeId) + Themes.ids.filter { it != settings.themeId }
        for (themeId in order) {
            val list = Wallpapers.forTheme(themeId)
            if (list.isEmpty()) continue
            section(Themes.byId(themeId, ctx).name + if (themeId == settings.themeId) "  ·  current theme" else "")
            item(key = "wp_$themeId") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (wp in list) {
                        val thumb = rememberThumb(wp.id)
                        val selected = settings.wallpaperId == wp.id
                        Column(Modifier.weight(1f).clickable { Wallpapers.apply(ctx, wp.id, Wallpapers.lockWanted(settings)) }) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(9f / 20f).clip(RoundedCornerShape(16.dp))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) t.accent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
                            ) {
                                if (thumb != null) Image(thumb, wp.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = t.accent, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(wp.name, color = t.text, fontFamily = t.bodyFont, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - list.size.coerceAtMost(3)) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
