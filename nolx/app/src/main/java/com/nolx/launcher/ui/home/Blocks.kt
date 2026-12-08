package com.nolx.launcher.ui.home

import com.nolx.launcher.ui.components.bleed
import com.nolx.launcher.ui.components.frostColor
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nolx.launcher.data.Edition
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nolx.launcher.data.Align
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.Flashlight
import com.nolx.launcher.system.NotificationService
import com.nolx.launcher.system.NotificationState
import com.nolx.launcher.system.SystemStats
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.components.AppIcon
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.components.NLabel
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.actionIcon
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.components.panelShape
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.theme.Fonts
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.opaqueSurface
import com.nolx.launcher.ui.theme.PanelStyle

private val noRipple @Composable get() = remember { MutableInteractionSource() }

/** Picks sensible apps for an empty dock or favourites block (until the user chooses their own). */
fun defaultApps(apps: List<AppEntry>, count: Int, skip: Set<String> = emptySet()): List<AppEntry> {
    val wanted = listOf(
        "com.google.android.dialer", "com.google.android.apps.messaging", "com.whatsapp", "com.android.chrome",
        "com.google.android.GoogleCamera", "com.spotify.music", "com.google.android.youtube", "com.instagram.android",
        "com.google.android.gm", "com.google.android.apps.photos", "com.google.android.apps.maps", "com.android.vending",
        "org.telegram.messenger", "com.snapchat.android", "com.zhiliaoapp.musically", "com.google.android.calendar",
    )
    val out = ArrayList<AppEntry>()
    for (p in wanted) {
        apps.firstOrNull { it.packageName == p && !it.isWork && it.key !in skip }?.let { out += it }
        if (out.size >= count) return out
    }
    for (a in apps) {
        if (out.size >= count) break
        if (a !in out && a.key !in skip && a.category != "system") out += a
    }
    return out
}

/** How many apps a favourites block shows. */
fun favoritesCount(block: HomeBlock): Int {
    val cols = block.columns.coerceIn(1, 7)
    val rows = block.rows.coerceIn(1, 8)
    return when (block.style) {
        "list" -> 6
        "metro" -> metroCount(rows)
        "tiles" -> rows * 2
        else -> cols * rows
    }
}

/** Keys of the apps on the main home page (docks and favourites), resolved the same way the blocks do. */
fun homeAppKeys(blocks: List<HomeBlock>, apps: List<AppEntry>): Set<String> {
    val on = blocks.filter { it.enabled }
    val dock = on.filter { it.type == BlockType.DOCK }.flatMap { d ->
        if (d.apps.isEmpty()) defaultApps(apps, d.columns.coerceIn(2, 7)).map { it.key } else d.apps
    }.toSet()
    val fav = on.filter { it.type == BlockType.FAVORITES }.flatMap { f ->
        if (f.apps.isEmpty()) defaultApps(apps, favoritesCount(f), dock).map { it.key } else f.apps
    }
    return dock + fav
}

@Composable
fun resolveApps(block: HomeBlock, apps: List<AppEntry>, count: Int, skip: Set<String> = emptySet()): List<AppEntry> =
    remember(block.apps, apps, count, skip) {
        if (block.apps.isEmpty()) defaultApps(apps, count, skip)
        else block.apps.mapNotNull { k -> apps.firstOrNull { it.key == k } }
    }

// ------------------------------------------------------------------ search

@Composable
fun SearchBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val shape = if (block.style == "pill") RoundedCornerShape(50) else t.panelShape()
    val click = Modifier.clickable(noRipple, null) { state.openDrawer(search = true) }
    when (block.style) {
        "line" -> Column(Modifier.fillMaxWidth().then(click).padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = t.textDim, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Search apps", color = t.textDim, fontFamily = t.bodyFont, fontSize = (16 * block.scale).sp)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(t.textDim.copy(alpha = 0.4f)))
        }
        "terminal" -> NPanel(Modifier.fillMaxWidth().then(click), padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
            val now = rememberNow(1000L)
            Text(
                "> search_apps " + if ((now / 1000) % 2 == 0L) "█" else " ",
                color = t.accent, fontFamily = Fonts.shareTech, fontSize = (16 * block.scale).sp,
                style = TextStyle(shadow = t.glowShadow()),
            )
        }
        "island" -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Like iOS: the Search pill turns into page dots while you swipe between pages.
            val pages = LocalHomePages.current
            val dots = pages != null && pages.dotCount > 1 && pages.showDots
            // iOS 26 measures 20% × 6.7% of the screen width; without a phone grid it's a little bigger.
            val ios = com.nolx.launcher.ui.components.LocalPhoneGrid.current?.grid?.id == "iphone"
            val textSp = if (ios) 13f else 15f
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(frostColor(t)).then(click)
                    .animateContentSize()
                    .padding(horizontal = if (ios) 12.dp else 16.dp, vertical = if (ios) 5.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dots) {
                    Box(Modifier.height((textSp * block.scale).sp.value.dp + 4.dp), contentAlignment = Alignment.Center) { PageDotsRow(pages!!, small = true) }
                } else {
                    Icon(Icons.Rounded.Search, null, tint = t.text, modifier = Modifier.size(if (ios) 14.dp else 16.dp))
                    Spacer(Modifier.width(if (ios) 5.dp else 6.dp))
                    Text("Search", color = t.text, fontFamily = t.bodyFont, fontSize = (textSp * block.scale).sp)
                }
            }
        }
        "material" -> Row(
            Modifier.then(materialSearchFrame()).fillMaxWidth().clip(RoundedCornerShape(50)).background(t.opaqueSurface()).then(click)
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = t.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text("Search apps", color = t.textDim, fontFamily = t.bodyFont, fontSize = (16 * block.scale).sp, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { state.runAction("assistant") }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, "Voice", tint = t.text, modifier = Modifier.size(22.dp))
            }
        }
        else -> Row(
            Modifier.fillMaxWidth().clip(shape)
                .background(if (t.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f))
                .border(1.dp, t.text.copy(alpha = 0.12f), shape)
                .then(click).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = t.text, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text("Search apps", color = t.textDim, fontFamily = t.bodyFont, fontSize = (16 * block.scale).sp)
        }
    }
}

// ------------------------------------------------------------------ stats

@Composable
fun StatsBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val now = rememberNow(10_000L)
    val s = remember(now) { SystemStats.read(ctx) }
    val batColor = when {
        s.charging -> t.accent2
        s.batteryPct <= 15 -> Color(0xFFFF4D4D)
        else -> t.accent
    }
    when (block.style) {
        "compact" -> Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = when (block.align) { Align.START -> Arrangement.Start; Align.CENTER -> Arrangement.Center; Align.END -> Arrangement.End },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.charging) Icon(Icons.Rounded.Bolt, null, tint = batColor, modifier = Modifier.size(16.dp))
            NLabel("${s.batteryPct}%   ·   RAM ${"%.1f".format(s.ramUsedGb)}/${"%.0f".format(s.ramTotalGb)}G   ·   ${"%.0f".format(s.storageFreeGb)}G free", color = t.textDim, size = (13 * block.scale).sp)
        }
        "rings" -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Ring("BATTERY", s.batteryPct, "${s.batteryPct}%" + if (s.charging) "⚡" else "", batColor, block.scale)
                Ring("MEMORY", s.ramUsedPct, "${s.ramUsedPct}%", t.accent, block.scale)
                Ring("STORAGE", s.storageUsedPct, "${s.storageUsedPct}%", t.accent2, block.scale)
            }
        }
        else -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Bar("PWR", s.batteryPct, "${s.batteryPct}%" + (if (s.charging) " ⚡ CHARGING" else "") + "  ${"%.0f".format(s.batteryTempC)}°C", batColor)
                Bar("MEM", s.ramUsedPct, "${"%.1f".format(s.ramUsedGb)} / ${"%.1f".format(s.ramTotalGb)} GB", t.accent)
                Bar("STO", s.storageUsedPct, "${"%.0f".format(s.storageFreeGb)} GB free of ${"%.0f".format(s.storageTotalGb)}", t.accent2)
            }
        }
    }
}

@Composable
private fun Bar(label: String, pct: Int, detail: String, color: Color) {
    val t = LocalNolxTheme.current
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = color, fontFamily = t.displayFont, fontSize = 12.sp, letterSpacing = 2.sp)
            Text(detail, color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp)
        }
        Spacer(Modifier.height(5.dp))
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val segs = 32
            val gap = 2.dp.toPx()
            val w = (size.width - gap * (segs - 1)) / segs
            val filled = (pct.coerceIn(0, 100) * segs / 100f)
            for (i in 0 until segs) {
                val on = i < filled
                drawRect(
                    if (on) color else color.copy(alpha = 0.14f),
                    topLeft = Offset(i * (w + gap), 0f),
                    size = Size(w, size.height),
                )
            }
        }
    }
}

@Composable
private fun Ring(label: String, pct: Int, value: String, color: Color, scale: Float) {
    val t = LocalNolxTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size((72 * scale).dp)) {
                val st = 6.dp.toPx()
                drawArc(color.copy(alpha = 0.15f), 135f, 270f, false, style = Stroke(st, cap = StrokeCap.Round),
                    topLeft = Offset(st / 2, st / 2), size = Size(size.width - st, size.height - st))
                drawArc(color, 135f, 270f * pct.coerceIn(0, 100) / 100f, false, style = Stroke(st, cap = StrokeCap.Round),
                    topLeft = Offset(st / 2, st / 2), size = Size(size.width - st, size.height - st))
            }
            Text(value, color = t.text, fontFamily = t.displayFont, fontSize = (14 * scale).sp)
        }
        Spacer(Modifier.height(4.dp))
        NLabel(label, size = 10.sp)
    }
}

// ------------------------------------------------------------------ music

@Composable
fun MusicBlock(block: HomeBlock) {
    if (!Edition.full) return
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val media by NotificationState.media.collectAsState()
    val connected by NotificationState.connected.collectAsState()
    val m = media
    if (m == null) {
        if (block.hideWhenIdle) return
        NPanel(Modifier.fillMaxWidth().clickable(noRipple, null) {
            if (!connected && !NotificationService.isEnabled(ctx)) Actions.openNotificationAccess(ctx)
        }, enabled = block.panel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(t.accent.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, tint = t.accent)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Nothing playing", color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp)
                    val enabled = connected || NotificationService.isEnabled(ctx)
                    NLabel(if (enabled) "Play something to see it here" else "Tap to allow music controls", size = 11.sp)
                }
            }
        }
        return
    }
    val art = remember(m.art) { m.art?.asImageBitmap() }
    val openPlayer = Modifier.clickable(noRipple, null) { NotificationState.openPlayer(ctx) }
    val now = rememberNow(1000L)
    val position = if (m.isPlaying && m.positionUpdateTime > 0)
        m.positionMs + ((SystemClock.elapsedRealtime() - m.positionUpdateTime) * m.speed).toLong()
    else m.positionMs
    val progress = if (m.durationMs > 0) (position.toFloat() / m.durationMs).coerceIn(0f, 1f) else 0f
    @Suppress("UNUSED_EXPRESSION") now

    when (block.style) {
        "minimal" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = when (block.align) { Align.START -> Arrangement.Start; Align.CENTER -> Arrangement.Center; Align.END -> Arrangement.End }) {
            Column(Modifier.weight(1f, fill = false).then(openPlayer)) {
                Text(m.title, color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (m.artist.isNotEmpty()) NLabel(m.artist, size = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            MediaButtons(m.isPlaying, small = true)
        }
        "compact" -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel, padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtThumb(art, 44.dp, Modifier.then(openPlayer))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).then(openPlayer)) {
                    Text(m.title, color = t.text, fontFamily = t.bodyFont, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (m.artist.isNotEmpty()) NLabel(m.artist, size = 11.sp)
                }
                MediaButtons(m.isPlaying, small = true)
            }
        }
        else -> Box(Modifier.fillMaxWidth().clip(t.panelShape())) {
            if (art != null && t.panel != PanelStyle.NONE) {
                Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(30.dp).alpha(0.45f))
            }
            NPanel(Modifier.fillMaxWidth(), enabled = block.panel) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArtThumb(art, 64.dp, openPlayer)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).then(openPlayer)) {
                            NLabel("NOW PLAYING", color = t.accent, size = 10.sp)
                            Text(m.title, color = t.text, fontFamily = t.bodyFont, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (m.artist.isNotEmpty()) Text(m.artist, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).background(t.text.copy(alpha = 0.15f), RoundedCornerShape(2.dp))) {
                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(t.accent, RoundedCornerShape(2.dp)))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { MediaButtons(m.isPlaying, small = false) }
                }
            }
        }
    }
}

@Composable
private fun ArtThumb(art: androidx.compose.ui.graphics.ImageBitmap?, size: Dp, modifier: Modifier) {
    val t = LocalNolxTheme.current
    Box(modifier.size(size).clip(RoundedCornerShape(size / 6)).background(t.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.MusicNote, null, tint = t.accent)
    }
}

@Composable
private fun MediaButtons(playing: Boolean, small: Boolean) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val sz = if (small) 34.dp else 46.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (small) 2.dp else 18.dp)) {
        RoundBtn(Icons.Rounded.SkipPrevious, sz * 0.85f, t.text, Color.Transparent) { state.haptic(); NotificationState.previous() }
        RoundBtn(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, sz, if (t.isLight) Color.White else Color.Black, t.accent) {
            state.haptic(); NotificationState.playPause()
        }
        RoundBtn(Icons.Rounded.SkipNext, sz * 0.85f, t.text, Color.Transparent) { state.haptic(); NotificationState.next() }
    }
}

@Composable
private fun RoundBtn(icon: ImageVector, size: Dp, tint: Color, bg: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.6f)) }
}

// ------------------------------------------------------------------ favourites & dock

@Composable
fun FavoritesBlock(block: HomeBlock, apps: List<AppEntry>, iconSize: Dp, skip: Set<String> = emptySet()) {
    val t = LocalNolxTheme.current
    val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
    val state = LocalLauncher.current
    val labels = LocalLabels.current
    val cols = block.columns.coerceIn(1, 7)
    val rows = block.rows.coerceIn(1, 8)
    val list = resolveApps(block, apps, favoritesCount(block), skip)
    when (block.style) {
        "list" -> Column(Modifier.fillMaxWidth(), horizontalAlignment = block.align.horizontal(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (a in list) {
                Text(
                    labels(a).let { if (t.uppercaseLabels) it.uppercase() else it },
                    color = t.text, fontFamily = t.displayFont, fontSize = (26 * block.scale).sp,
                    textAlign = block.align.textAlign(),
                    modifier = Modifier.clickable(noRipple, null) { state.launch(a) }.padding(vertical = 6.dp),
                )
            }
        }
        "row" -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel, padding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (a in list.take(cols)) AppIcon(a, size = iconSize * block.scale, showLabel = block.showLabels)
            }
        }
        "metro" -> MetroTiles(list, rows)
        "tiles" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (rowApps in list.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (a in rowApps) {
                        NPanel(Modifier.weight(1f).clickable(noRipple, null) { state.launch(a) }, padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val bmp = rememberAppIcon(a)
                                if (bmp != null) Image(bmp, null, Modifier.size(34.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(labels(a), color = t.text, fontFamily = t.bodyFont, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (rowApps.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        else -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel, padding = androidx.compose.foundation.layout.PaddingValues(if (grid != null && !block.panel) 0.dp else 6.dp)) {
            Column {
                for (rowApps in list.chunked(cols)) {
                    // Real phone grid: rows exactly the phone's distance apart.
                    Row(if (grid != null && !block.panel) Modifier.fillMaxWidth().height(grid.rowPitch) else Modifier.fillMaxWidth()) {
                        for (a in rowApps) Box(Modifier.weight(1f), contentAlignment = if (grid != null) Alignment.TopCenter else Alignment.Center) {
                            AppIcon(a, size = iconSize * block.scale, showLabel = block.showLabels)
                        }
                        repeat(cols - rowApps.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
fun DockBlock(block: HomeBlock, apps: List<AppEntry>, iconSize: Dp) {
    val t = LocalNolxTheme.current
    val cols = block.columns.coerceIn(2, 7)
    val list = resolveApps(block, apps, cols)
    val row: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            for (a in list.take(cols)) AppIcon(a, size = iconSize * block.scale, showLabel = block.showLabels, labelSize = 11.sp)
        }
    }
    val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
    if (grid != null && grid.hasDockPlatter && block.style == "glass") {
        // iPhone (iOS 26): a glass platter close to the screen edges, icons a fixed distance apart in the middle.
        val shape = com.nolx.launcher.ui.components.ContinuousShape(grid.dockRadius)
        Box(
            Modifier.bleed((grid.edge - grid.dockSide).coerceAtLeast(0.dp)).fillMaxWidth().height(grid.dockHeight)
                .clip(shape).background(frostColor(t))
                .border(0.5.dp, Color.White.copy(alpha = if (t.isLight) 0.6f else 0.18f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (a in list.take(cols)) Box(Modifier.width(grid.dockPitch), contentAlignment = Alignment.Center) {
                    AppIcon(a, size = iconSize * block.scale, showLabel = block.showLabels, labelSize = 11.sp)
                }
            }
        }
        return
    }
    if (grid != null && block.style == "flat") {
        // Galaxy: no background, icons spread over equal slots across the screen.
        Row(Modifier.bleed((grid.edge - grid.dockSide).coerceAtLeast(0.dp)).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            for (a in list.take(cols)) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                AppIcon(a, size = iconSize * block.scale, showLabel = block.showLabels, labelSize = 11.sp)
            }
        }
        return
    }
    when (block.style) {
        "flat" -> row()
        "glass" -> {
            val shape = RoundedCornerShape(34.dp)
            Box(
                Modifier.fillMaxWidth().clip(shape).background(frostColor(t))
                    .border(0.5.dp, Color.White.copy(alpha = if (t.isLight) 0.6f else 0.18f), shape)
                    .padding(horizontal = 6.dp, vertical = 12.dp),
            ) { row() }
        }
        "floating" -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.widthIn(max = (iconSize * block.scale + 28.dp) * cols)
                    .clip(shape)
                    .background(if (t.isLight) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f))
                    .border(1.dp, t.accent.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) { row() }
        }
        else -> NPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 4.dp)) { row() }
    }
}

// ------------------------------------------------------------------ quick actions

@Composable
fun QuickActionsBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val torch by Flashlight.on.collectAsState()
    val actions = block.actions.ifEmpty { listOf("flashlight", "camera", "wifi", "lock", "settings_launcher") }
        .filter { Actions.available(it) }
    val arrangement = when (block.align) {
        Align.START -> Arrangement.spacedBy(12.dp, Alignment.Start)
        Align.CENTER -> Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
        Align.END -> Arrangement.spacedBy(12.dp, Alignment.End)
    }
    val sz = (50 * block.scale).dp
    when (block.style) {
        "chips" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (rowA in actions.chunked(3)) Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
                for (a in rowA) {
                    val active = a == "flashlight" && torch
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (active) t.accent else t.opaqueSurface().copy(alpha = 0.7f))
                            .border(1.dp, t.accent.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .clickable { state.runAction(a) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(actionIcon(a), null, tint = if (active) t.background else t.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(Actions.label(a) { null }, color = if (active) t.background else t.text, fontFamily = t.bodyFont, fontSize = 13.sp)
                    }
                }
            }
        }
        "bar" -> NPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (a in actions) {
                    val active = a == "flashlight" && torch
                    Box(Modifier.size(sz).clip(CircleShape).clickable { state.runAction(a) }, contentAlignment = Alignment.Center) {
                        Icon(actionIcon(a), Actions.label(a) { null }, tint = if (active) t.accent2 else t.accent, modifier = Modifier.size(sz * 0.5f))
                    }
                }
            }
        }
        else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
            for (a in actions) {
                val active = a == "flashlight" && torch
                Box(
                    Modifier.size(sz).clip(CircleShape)
                        .background(if (active) t.accent else t.opaqueSurface().copy(alpha = if (t.panel == PanelStyle.GLASS) 0.35f else 0.75f))
                        .border(1.dp, t.accent.copy(alpha = if (active) 1f else 0.45f), CircleShape)
                        .clickable { state.runAction(a) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(actionIcon(a), Actions.label(a) { null }, tint = if (active) t.background else t.accent, modifier = Modifier.size(sz * 0.46f))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ note

@Composable
fun NoteBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val text = block.text.ifBlank { "Long-press to write your own note" }
    when (block.style) {
        "quote" -> Column(Modifier.fillMaxWidth(), horizontalAlignment = block.align.horizontal()) {
            Icon(Icons.Rounded.FormatQuote, null, tint = t.accent, modifier = Modifier.size(34.dp))
            Text(text, color = t.text, fontFamily = t.bodyFont, fontSize = (19 * block.scale).sp, lineHeight = (26 * block.scale).sp,
                textAlign = block.align.textAlign(), fontWeight = FontWeight.Normal)
        }
        "terminal" -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel) {
            Column {
                Text("// note.txt", color = t.accent, fontFamily = Fonts.shareTech, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(text, color = t.text, fontFamily = Fonts.shareTech, fontSize = (15 * block.scale).sp)
            }
        }
        else -> NPanel(Modifier.fillMaxWidth(), enabled = block.panel) {
            Text(text, color = t.text, fontFamily = t.bodyFont, fontSize = (16 * block.scale).sp,
                textAlign = block.align.textAlign(), modifier = Modifier.fillMaxWidth())
        }
    }
    @Suppress("UNUSED_EXPRESSION") state
}

// ------------------------------------------------------------------ widget

@Composable
fun WidgetBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    if (block.widgetId < 0) {
        NPanel(Modifier.fillMaxWidth().clickable { state.openSettings("widget:${block.id}") }) {
            Text("Tap to choose a widget", color = t.textDim, fontFamily = t.bodyFont, fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        return
    }
    val h = (if (block.heightDp > 0) block.heightDp else 160).dp
    AndroidView(
        factory = { c -> Widgets.createView(c, block.widgetId) },
        update = { },
        modifier = Modifier.fillMaxWidth().height(h),
        onReset = { },
    )
    @Suppress("UNUSED_EXPRESSION") density
    @Suppress("UNUSED_EXPRESSION") ctx
}

// ------------------------------------------------------------------ spacer

@Composable
fun SpacerLine(block: HomeBlock) {
    val t = LocalNolxTheme.current
    if (block.style == "line") {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(t.accent.copy(alpha = 0.35f)))
    }
}

// ------------------------------------------------------------------ metro tiles

/** Apps used by [MetroTiles]: bands cycle big+4 small, 4 small+big, then one wide tile. */
fun metroCount(bands: Int): Int = (0 until bands).sumOf { if (it % 3 == 2) 1 else 5 }

@Composable
private fun MetroTiles(list: List<AppEntry>, bands: Int) {
    val gap = 6.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val u = (maxWidth - gap * 3) / 4
        val big = u * 2 + gap
        var i = 0
        fun next(): AppEntry? = list.getOrNull(i++)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (band in 0 until bands) {
                if (i >= list.size) break
                when (band % 3) {
                    2 -> next()?.let { MetroTile(it, Modifier.fillMaxWidth().height(big), wide = true) }
                    else -> {
                        val first = next()
                        val small = listOf(next(), next(), next(), next())
                        val smallGrid: @Composable () -> Unit = {
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    for (c in 0..1) {
                                        val a = small[r * 2 + c]
                                        if (a != null) MetroTile(a, Modifier.size(u)) else Spacer(Modifier.size(u))
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            if (band % 3 == 1) smallGrid()
                            if (first != null) MetroTile(first, Modifier.size(big), label = true)
                            if (band % 3 == 0) smallGrid()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MetroTile(app: AppEntry, modifier: Modifier, label: Boolean = false, wide: Boolean = false) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val labels = LocalLabels.current
    val bmp = rememberAppIcon(app)
    val color = remember(bmp, t.accent) { tileColor(bmp, t.accent) }
    Box(
        modifier
            .background(color)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = { state.launch(app) },
                onLongClick = {
                    state.markChildLongPress()
                    state.haptic(android.view.HapticFeedbackConstants.LONG_PRESS)
                    state.menuApp = app
                },
            ),
    ) {
        if (bmp != null) {
            Image(bmp, labels(app), Modifier.align(Alignment.Center).fillMaxSize(if (wide) 0.3f else if (label) 0.42f else 0.55f).aspectRatio(1f))
        }
        if (label || wide) {
            Text(
                labels(app), color = Color.White, fontFamily = t.bodyFont, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** A flat tile colour taken from the icon (its average colour), or the accent when the icon is too pale or grey. */
private fun tileColor(bmp: androidx.compose.ui.graphics.ImageBitmap?, accent: Color): Color {
    val fallback = accent.copy(alpha = 1f)
    if (bmp == null) return fallback
    return try {
        val b = bmp.asAndroidBitmap()
        val small = android.graphics.Bitmap.createScaledBitmap(b.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 6, 6, true)
        var r = 0f; var g = 0f; var bl = 0f; var w = 0f
        for (x in 0 until 6) for (y in 0 until 6) {
            val p = small.getPixel(x, y)
            val a = android.graphics.Color.alpha(p) / 255f
            if (a < 0.3f) continue
            r += android.graphics.Color.red(p) * a; g += android.graphics.Color.green(p) * a; bl += android.graphics.Color.blue(p) * a; w += a
        }
        if (w < 1f) return fallback
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((r / w).toInt(), (g / w).toInt(), (bl / w).toInt(), hsv)
        if (hsv[1] < 0.22f) return fallback
        hsv[1] = hsv[1].coerceIn(0.45f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.42f, 0.72f)
        Color(android.graphics.Color.HSVToColor(hsv))
    } catch (_: Exception) {
        fallback
    }
}

/** Galaxy (One UI): the search bar lines up with the outer edges of the icons, as on a Samsung phone. */
@Composable
private fun materialSearchFrame(): Modifier {
    val g = com.nolx.launcher.ui.components.LocalPhoneGrid.current ?: return Modifier
    if (g.grid.id != "galaxy") return Modifier
    // The page already has the grid's edge padding; add the space between a cell's edge and its icon.
    val cell = (1f - 2f * g.grid.edge) / 4f
    val inset = ((cell - g.grid.icon) / 2f * g.widthDp).dp
    return Modifier.padding(horizontal = inset.coerceAtLeast(0.dp))
}
