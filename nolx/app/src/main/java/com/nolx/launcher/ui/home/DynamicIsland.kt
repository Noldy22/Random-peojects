package com.nolx.launcher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.system.Flashlight
import com.nolx.launcher.system.MediaInfo
import com.nolx.launcher.system.NotificationState
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.theme.LocalNolxTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class IslandMode { IDLE, MUSIC, TORCH, CHARGING }

private data class Battery(val pct: Int, val plugged: Boolean)

@Composable
private fun rememberBattery(): Battery {
    val ctx = LocalContext.current
    var b by remember { mutableStateOf(Battery(0, false)) }
    DisposableEffect(ctx) {
        fun read(i: Intent?) {
            if (i == null) return
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            b = Battery(if (level >= 0 && scale > 0) level * 100 / scale else 0, plugged)
        }
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) = read(i)
        }
        val sticky = try {
            if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
            else ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        read(sticky)
        onDispose { try { ctx.unregisterReceiver(r) } catch (_: Exception) { } }
    }
    return b
}

/** Where the front camera is, in window pixels (centre x, centre y), or null if the screen has no cutout. */
@Composable
private fun cutoutCenter(widthPx: Int): Pair<Float, Float>? {
    val view = LocalView.current
    // Reading the inset makes this run again once the window's insets are known.
    val cutTop = androidx.compose.foundation.layout.WindowInsets.displayCutout.getTop(LocalDensity.current)
    return remember(widthPx, cutTop) {
        try {
            val rects = view.rootWindowInsets?.displayCutout?.boundingRects.orEmpty()
            val top = rects.filter { it.top <= 4 && it.width() < widthPx / 2 }.minByOrNull { kotlin.math.abs(it.centerX() - widthPx / 2) }
            top?.let { it.exactCenterX() to it.exactCenterY() }
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * The Dynamic Island: a black pill around the front camera that grows to show what's going on
 * (music, charging, the torch). Tap it to expand; tap outside to close.
 */
@Composable
fun DynamicIsland(settings: LauncherSettings, apps: List<AppEntry>) {
    BoxWithConstraints(Modifier.fillMaxSize()) { IslandContent(maxWidth, constraints.maxWidth) }
}

@Composable
private fun IslandContent(screenW: Dp, widthPx: Int) {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val state = LocalLauncher.current
    val density = LocalDensity.current
    val media by NotificationState.media.collectAsState()
    val torch by Flashlight.on.collectAsState()
    val battery = rememberBattery()

    // Plugging in shows "Charging" big for a moment, like on iPhone.
    var chargeFlash by remember { mutableIntStateOf(0) }
    var wasPlugged by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(battery.plugged) {
        if (wasPlugged == false && battery.plugged) chargeFlash++
        wasPlugged = battery.plugged
    }
    var showCharge by remember { mutableStateOf(false) }
    LaunchedEffect(chargeFlash) {
        if (chargeFlash > 0) {
            showCharge = true
            delay(3200)
            showCharge = false
        }
    }

    val m = media
    val mode = when {
        showCharge -> IslandMode.CHARGING
        m != null && m.isPlaying -> IslandMode.MUSIC
        torch -> IslandMode.TORCH
        else -> IslandMode.IDLE
    }
    var expanded by remember { mutableStateOf(false) }
    if (mode == IslandMode.IDLE && expanded) expanded = false

    // Sizes follow Apple's proportions (126×37 on a 393-wide screen), scaled to this screen.
    val k = (screenW / 393.dp).coerceIn(0.85f, 1.25f)
    val (w, h, corner) = when {
        mode == IslandMode.CHARGING -> Triple(screenW - 24.dp, 74.dp * k, 37.dp * k)
        expanded && mode == IslandMode.MUSIC -> Triple(screenW - 20.dp, 168.dp * k, 44.dp * k)
        expanded -> Triple(screenW - 24.dp, 74.dp * k, 37.dp * k)
        mode == IslandMode.IDLE -> Triple(120.dp * k, 35.dp * k, 17.5.dp * k)
        else -> Triple(200.dp * k, 35.dp * k, 17.5.dp * k)
    }
    val spec = spring<Dp>(dampingRatio = 0.72f, stiffness = 420f)
    val aw by animateDpAsState(w, spec, label = "iw")
    val ah by animateDpAsState(h, spec, label = "ih")
    val ac by animateDpAsState(corner, spec, label = "ic")

    val center = cutoutCenter(widthPx)
    val cx = center?.first ?: (widthPx / 2f)
    val idleH = with(density) { (35.dp * k).toPx() }
    val cy = maxOf(center?.second ?: 0f, idleH / 2 + with(density) { 6.dp.toPx() })
    // Grows down and sideways from the camera, keeping its top edge where it was.
    val topPx = cy - idleH / 2

    if (expanded) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { expanded = false })
    }
    Box(
        Modifier
            .offset { IntOffset((cx - aw.toPx() / 2).roundToInt(), topPx.roundToInt()) }
            .size(aw, ah)
            .clip(RoundedCornerShape(ac))
            .background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, null) {
                when {
                    mode == IslandMode.TORCH && !expanded -> Flashlight.toggle(ctx)
                    mode != IslandMode.IDLE -> { state.haptic(); expanded = !expanded }
                }
            },
    ) {
        AnimatedContent(
            targetState = Triple(mode, expanded, m?.title),
            transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) },
            label = "island",
        ) { (md, ex, _) ->
            val cam = 30.dp * k // keep the middle clear: that's where the camera is
            when {
                md == IslandMode.CHARGING -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Charging", color = Color.White, fontFamily = t.bodyFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${battery.pct}%", color = Color(0xFF34C759), fontFamily = t.bodyFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    BatteryGlyph(battery.pct, Color(0xFF34C759))
                }
                md == IslandMode.MUSIC && ex && m != null -> MusicExpanded(m, t.bodyFont)
                md == IslandMode.MUSIC && m != null -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Art(m, 23.dp * k, 7.dp)
                    Spacer(Modifier.weight(1f).padding(horizontal = cam / 2))
                    Bars(Color(0xFFFF9F0A).takeIf { m.art == null } ?: artTint(m), Modifier.padding(end = 6.dp))
                }
                md == IslandMode.TORCH && ex -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.FlashlightOn, null, tint = Color(0xFFFFD60A))
                    Spacer(Modifier.width(10.dp))
                    Text("Torch is on", color = Color.White, fontFamily = t.bodyFont, fontSize = 16.sp)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Turn off", color = Color(0xFFFFD60A), fontFamily = t.bodyFont, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { Flashlight.toggle(ctx); expanded = false }
                            .background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                md == IslandMode.TORCH -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.FlashlightOn, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.weight(1f))
                    Text("On", color = Color(0xFFFFD60A), fontFamily = t.bodyFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun MusicExpanded(m: MediaInfo, font: androidx.compose.ui.text.font.FontFamily) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable { NotificationState.openPlayer(ctx) }) { Art(m, 52.dp, 12.dp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title, color = Color.White, fontFamily = font, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(m.artist, color = Color.White.copy(alpha = 0.6f), fontFamily = font, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Bars(artTint(m))
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IslandButton(Icons.Rounded.SkipPrevious, 34.dp) { NotificationState.previous() }
            IslandButton(if (m.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 42.dp) { NotificationState.playPause() }
            IslandButton(Icons.Rounded.SkipNext, 34.dp) { NotificationState.next() }
        }
    }
}

@Composable
private fun IslandButton(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, onClick: () -> Unit) {
    Box(Modifier.size(size + 14.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size))
    }
}

@Composable
private fun Art(m: MediaInfo, size: Dp, corner: Dp) {
    val art = remember(m.art) { m.art?.asImageBitmap() }
    Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(Color(0xFF2C2C2E))) {
        if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** A bright colour from the album art for the sound bars. */
@Composable
private fun artTint(m: MediaInfo): Color = remember(m.art) {
    val b = m.art ?: return@remember Color(0xFFFF9F0A)
    try {
        val s = android.graphics.Bitmap.createScaledBitmap(b, 6, 6, true)
        var best = Color(0xFFFF9F0A)
        var bestScore = -1f
        val hsv = FloatArray(3)
        for (x in 0 until 6) for (y in 0 until 6) {
            val c = s.getPixel(x, y)
            android.graphics.Color.colorToHSV(c, hsv)
            val score = hsv[1] * hsv[2]
            if (score > bestScore) {
                bestScore = score
                hsv[1] = hsv[1].coerceAtLeast(0.45f); hsv[2] = hsv[2].coerceAtLeast(0.85f)
                best = Color(android.graphics.Color.HSVToColor(hsv))
            }
        }
        if (s != b) s.recycle()
        best
    } catch (_: Exception) {
        Color(0xFFFF9F0A)
    }
}

@Composable
private fun Bars(color: Color, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "bars")
    Row(modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 5) {
            val v by tr.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(360 + i * 90, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "b$i",
            )
            Box(Modifier.width(3.dp).fillMaxHeight(v).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

@Composable
private fun BatteryGlyph(pct: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp, 15.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.25f)).padding(2.dp)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((pct / 100f).coerceIn(0.05f, 1f)).clip(RoundedCornerShape(2.dp)).background(color))
        }
        Box(Modifier.padding(start = 1.dp).size(2.dp, 5.dp).background(Color.White.copy(alpha = 0.35f)))
    }
}
