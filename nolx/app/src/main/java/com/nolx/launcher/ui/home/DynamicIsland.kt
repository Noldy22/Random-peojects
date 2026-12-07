package com.nolx.launcher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.nolx.launcher.ui.theme.LocalNolxTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private enum class IslandMode { IDLE, MUSIC, PLAYING, TORCH, BANNER }

private enum class BannerKind { CHARGING, LOW_BATTERY, HEADPHONES, SILENT, VIBRATE, RING }

private data class Banner(val kind: BannerKind, val text: String, val value: String = "", val id: Long = System.nanoTime()) {
    /** Wide banners grow down like the iPhone's charging animation; ringer changes stay a slim pill. */
    val wide get() = kind == BannerKind.CHARGING || kind == BannerKind.LOW_BATTERY || kind == BannerKind.HEADPHONES
}

data class Battery(val pct: Int, val plugged: Boolean)

/** Shared between the island and whoever hosts it (home screen or the over-other-apps window). */
@Stable
class IslandController {
    var expanded by mutableStateOf(false)

    /** Bottom edge of the island as it will be once its animation ends, in pixels from the top. */
    var bottomPx by mutableIntStateOf(0)

    /** Width of the island once its animation ends, in pixels. */
    var widthPx by mutableIntStateOf(0)

    /** True while there's something to tap (music, torch, a banner). */
    var active by mutableStateOf(false)
}

@Composable
fun rememberBattery(): Battery {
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
        val sticky = registerSystemReceiver(ctx, r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        read(sticky)
        onDispose { try { ctx.unregisterReceiver(r) } catch (_: Exception) { } }
    }
    return b
}

fun registerSystemReceiver(ctx: Context, r: BroadcastReceiver, f: IntentFilter): Intent? = try {
    if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else ctx.registerReceiver(r, f)
} catch (_: Exception) {
    null
}

/** Ringer changes (silent / vibrate / ring), skipping the value at start. */
@Composable
private fun RingerEvents(onChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(ctx) {
        var first = true
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                val mode = i?.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1) ?: -1
                if (first || isInitialStickyBroadcast) { first = false; return }
                if (mode >= 0) onChange(mode)
            }
        }
        registerSystemReceiver(ctx, r, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION))
        first = false
        onDispose { try { ctx.unregisterReceiver(r) } catch (_: Exception) { } }
    }
}

/** Headphones or earbuds connecting (no permission needed). */
@Composable
private fun HeadphoneEvents(onConnect: (String) -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(ctx) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val kinds = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP); add(AudioDeviceInfo.TYPE_WIRED_HEADSET); add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            add(AudioDeviceInfo.TYPE_USB_HEADSET)
            if (Build.VERSION.SDK_INT >= 31) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        var ready = false
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) {
                // The first call lists what was already connected; only react to new ones.
                if (!ready) { ready = true; return }
                val d = added?.firstOrNull { it.isSink && it.type in kinds } ?: return
                onConnect(d.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Headphones")
            }
        }
        try { am?.registerAudioDeviceCallback(cb, android.os.Handler(android.os.Looper.getMainLooper())) } catch (_: Exception) { }
        onDispose { try { am?.unregisterAudioDeviceCallback(cb) } catch (_: Exception) { } }
    }
}

/** Where the front camera is, in window pixels (centre x, centre y), or null if the screen has no cutout. */
@Composable
fun cutoutCenter(widthPx: Int): Pair<Float, Float>? {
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
 * The Dynamic Island on the home screen: a black pill around the front camera that grows to show what's going on.
 * When the island is shown over every app (see SystemOverlays) this one steps aside.
 */
@Composable
fun DynamicIsland(settings: LauncherSettings, apps: List<AppEntry>) {
    val ctrl = remember { IslandController() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val center = cutoutCenter(constraints.maxWidth)
        if (ctrl.expanded) {
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { ctrl.expanded = false })
        }
        IslandPill(maxWidth, center?.first ?: (constraints.maxWidth / 2f), center?.second, ctrl)
    }
}

/**
 * The pill itself, drawn with its top-left wherever the host puts this composable.
 * [cx]/[cy]: camera centre in this composable's pixels ([cy] null = no camera found).
 */
@Composable
fun IslandPill(screenW: Dp, cx: Float, cy: Float?, ctrl: IslandController) {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val media by NotificationState.media.collectAsState()
    val torch by Flashlight.on.collectAsState()
    val battery = rememberBattery()

    // ---- short banners: charging, low battery, headphones, ringer ----
    var banner by remember { mutableStateOf<Banner?>(null) }
    var wasPlugged by remember { mutableStateOf<Boolean?>(null) }
    var lowShown by remember { mutableStateOf(false) }
    LaunchedEffect(battery) {
        if (wasPlugged == false && battery.plugged) banner = Banner(BannerKind.CHARGING, "Charging", "${battery.pct}%")
        wasPlugged = battery.plugged
        if (!battery.plugged && battery.pct in 1..20 && !lowShown) {
            lowShown = true
            banner = Banner(BannerKind.LOW_BATTERY, "Low Battery", "${battery.pct}%")
        }
        if (battery.pct > 25 || battery.plugged) lowShown = false
    }
    RingerEvents { mode ->
        banner = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Banner(BannerKind.SILENT, "Silent")
            AudioManager.RINGER_MODE_VIBRATE -> Banner(BannerKind.VIBRATE, "Vibrate")
            else -> Banner(BannerKind.RING, "Ring")
        }
    }
    HeadphoneEvents { name -> banner = Banner(BannerKind.HEADPHONES, name, "Connected") }
    LaunchedEffect(banner?.id) {
        val b = banner ?: return@LaunchedEffect
        delay(if (b.wide) 3200 else 2000)
        if (banner?.id == b.id) banner = null
    }

    // ---- music: full details in Full (notification access); in Standard just "something is playing" ----
    val m = media
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(m == null) {
        if (m != null) return@LaunchedEffect
        val am = ctx.getSystemService(AudioManager::class.java)
        while (isActive) {
            playing = try { am?.isMusicActive == true } catch (_: Exception) { false }
            delay(2000)
        }
    }
    // A new song pops the island open for a few seconds, like on iPhone.
    var autoOpen by remember { mutableIntStateOf(0) }
    var lastTitle by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(m?.title, m?.isPlaying) {
        val title = m?.title
        if (m != null && m.isPlaying && title != null && lastTitle != null && title != lastTitle) autoOpen++
        if (title != null) lastTitle = title
    }
    LaunchedEffect(autoOpen) {
        if (autoOpen == 0) return@LaunchedEffect
        ctrl.expanded = true
        delay(4500)
        ctrl.expanded = false
    }

    val mode = when {
        banner != null -> IslandMode.BANNER
        m != null && m.isPlaying -> IslandMode.MUSIC
        torch -> IslandMode.TORCH
        m == null && playing -> IslandMode.PLAYING
        else -> IslandMode.IDLE
    }
    if ((mode == IslandMode.IDLE || mode == IslandMode.PLAYING || mode == IslandMode.BANNER) && ctrl.expanded) ctrl.expanded = false
    val expanded = ctrl.expanded

    // Sizes follow Apple's proportions (126×37 on a 393-wide screen), scaled to this screen.
    val k = (screenW / 393.dp).coerceIn(0.85f, 1.25f)
    val b = banner
    val (w, h, corner) = when {
        mode == IslandMode.BANNER && b != null && b.wide -> Triple(screenW - 24.dp, 74.dp * k, 37.dp * k)
        mode == IslandMode.BANNER -> Triple(176.dp * k, 35.dp * k, 17.5.dp * k)
        expanded && mode == IslandMode.MUSIC -> Triple(screenW - 20.dp, 168.dp * k, 44.dp * k)
        expanded -> Triple(screenW - 24.dp, 74.dp * k, 37.dp * k)
        mode == IslandMode.IDLE -> Triple(120.dp * k, 35.dp * k, 17.5.dp * k)
        else -> Triple(200.dp * k, 35.dp * k, 17.5.dp * k)
    }
    val spec = spring<Dp>(dampingRatio = 0.72f, stiffness = 420f)
    val aw by animateDpAsState(w, spec, label = "iw")
    val ah by animateDpAsState(h, spec, label = "ih")
    val ac by animateDpAsState(corner, spec, label = "ic")

    val idleH = with(density) { (35.dp * k).toPx() }
    val centerY = maxOf(cy ?: 0f, idleH / 2 + with(density) { 6.dp.toPx() })
    // Grows down and sideways from the camera, keeping its top edge where it was.
    val topPx = centerY - idleH / 2
    val bottom = (topPx + with(density) { h.toPx() }).roundToInt()
    val widthTarget = with(density) { w.toPx() }.roundToInt()
    SideEffect {
        ctrl.bottomPx = bottom
        ctrl.widthPx = widthTarget
        ctrl.active = mode != IslandMode.IDLE
    }

    Box(
        Modifier
            .offset { IntOffset((cx - aw.toPx() / 2).roundToInt(), topPx.roundToInt()) }
            .size(aw, ah)
            .clip(RoundedCornerShape(ac))
            .background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, null) {
                when (mode) {
                    IslandMode.TORCH -> if (!expanded) Flashlight.toggle(ctx)
                    IslandMode.MUSIC -> { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); ctrl.expanded = !expanded }
                    IslandMode.BANNER -> banner = null
                    else -> Unit
                }
            },
    ) {
        AnimatedContent(
            targetState = Triple(mode, expanded, (b?.id ?: 0L) to m?.title),
            transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) },
            label = "island",
        ) { (md, ex, _) ->
            val cam = 30.dp * k // keep the middle clear: that's where the camera is
            when {
                md == IslandMode.BANNER && b != null && b.wide -> WideBanner(b, battery, t.bodyFont)
                md == IslandMode.BANNER && b != null -> SlimRow(
                    when (b.kind) {
                        BannerKind.SILENT -> Icons.Rounded.NotificationsOff
                        BannerKind.VIBRATE -> Icons.Rounded.Vibration
                        else -> Icons.Rounded.NotificationsActive
                    },
                    if (b.kind == BannerKind.SILENT) Color(0xFFFF453A) else Color.White, b.text, Color.White, t.bodyFont,
                )
                md == IslandMode.MUSIC && ex && m != null -> MusicExpanded(m, t.bodyFont)
                md == IslandMode.MUSIC && m != null -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Art(m, 23.dp * k, 7.dp)
                    Spacer(Modifier.weight(1f).padding(horizontal = cam / 2))
                    Bars(if (m.art == null) Color(0xFFFF9F0A) else artTint(m), Modifier.padding(end = 6.dp))
                }
                md == IslandMode.PLAYING -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MusicNote, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.weight(1f))
                    Bars(t.accent, Modifier.padding(end = 2.dp))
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
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { Flashlight.toggle(ctx); ctrl.expanded = false }
                            .background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                md == IslandMode.TORCH -> SlimRow(Icons.Rounded.FlashlightOn, Color(0xFFFFD60A), "On", Color(0xFFFFD60A), t.bodyFont)
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun SlimRow(icon: ImageVector, iconTint: Color, text: String, textColor: Color, font: androidx.compose.ui.text.font.FontFamily) {
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.weight(1f))
        Text(text, color = textColor, fontFamily = font, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WideBanner(b: Banner, battery: Battery, font: androidx.compose.ui.text.font.FontFamily) {
    val green = Color(0xFF34C759)
    val red = Color(0xFFFF453A)
    Row(Modifier.fillMaxSize().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        when (b.kind) {
            BannerKind.HEADPHONES -> {
                Icon(Icons.Rounded.Headphones, null, tint = Color.White, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Text(b.text, color = Color.White, fontFamily = font, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(b.value, color = Color(0xFF0A84FF), fontFamily = font, fontSize = 15.sp)
            }
            BannerKind.LOW_BATTERY -> {
                Icon(Icons.Rounded.BatteryAlert, null, tint = red, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(b.text, color = Color.White, fontFamily = font, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("${battery.pct}%", color = red, fontFamily = font, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                BatteryGlyph(battery.pct, red)
            }
            else -> {
                Text(b.text, color = Color.White, fontFamily = font, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("${battery.pct}%", color = green, fontFamily = font, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                BatteryGlyph(battery.pct, green)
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
