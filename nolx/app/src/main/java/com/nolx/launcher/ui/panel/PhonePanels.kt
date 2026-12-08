package com.nolx.launcher.ui.panel

import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Airplay
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nolx.launcher.NolxApp
import com.nolx.launcher.SettingsActivity
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.Edition
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.MediaInfo
import com.nolx.launcher.system.NolxAccessibilityService
import com.nolx.launcher.system.NotifItem
import com.nolx.launcher.system.NotificationState
import com.nolx.launcher.system.PanelControls
import com.nolx.launcher.system.PanelState
import com.nolx.launcher.ui.components.ContinuousShape
import com.nolx.launcher.ui.components.rememberAppIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PanelPage { CONTROLS, NOTIFICATIONS }

/** One open panel. [close] plays the closing animation; the host removes it afterwards. */
@Stable
class PanelController(val style: String, startPage: PanelPage) {
    var page by mutableStateOf(startPage)
    var closing by mutableStateOf(false)
        private set

    fun close() {
        closing = true
    }
}

/** The panel open on the home screen (drawn by the launcher itself, so it needs no permission). */
object PhonePanels {
    var home by mutableStateOf<PanelController?>(null)

    fun openOnHome(style: String, page: PanelPage) {
        if (style.isEmpty()) return
        val cur = home
        if (cur == null || cur.closing) home = PanelController(style, page)
    }

    fun closeHome() {
        home?.close()
    }
}

// ================================================================ host

/**
 * iPhone Control Center / Notification Center or Galaxy Quick panel / notifications, full screen.
 * Tap an empty spot or swipe up to close. [overApps]: drawn in a window over another app.
 */
@Composable
fun PhonePanel(ctrl: PanelController, overApps: Boolean, onClosed: () -> Unit) {
    val vis = remember { Animatable(0f) }
    LaunchedEffect(ctrl.closing) {
        if (ctrl.closing) {
            vis.animateTo(0f, tween(180))
            onClosed()
        } else {
            vis.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
    }
    val ios = ctrl.style == "ios"
    val (state, refresh) = rememberPanelState()
    val act = rememberActions(ctrl, refresh)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Room for everything in portrait; landscape and tablets keep the phone's proportions, centred.
        val w = minOf(maxWidth, maxHeight / 1.9f)
        val side = (maxWidth - w) / 2
        // Dimmed, blurred background (the blur comes from the window).
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = vis.value }.background(if (ios) Color(0x80000000) else Color(0x66080A10)))
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = vis.value
                    val s = 0.94f + 0.06f * vis.value
                    if (ios) {
                        // Control Center grows from the top-right corner, Notification Center slides down.
                        if (ctrl.page == PanelPage.CONTROLS) {
                            scaleX = s; scaleY = s
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.9f, 0f)
                        } else {
                            translationY = -(1f - vis.value) * size.height * 0.25f
                        }
                    } else {
                        translationY = -(1f - vis.value) * 60.dp.toPx()
                    }
                },
        ) {
            if (ios) {
                Box(Modifier.fillMaxSize().closeGestures(ctrl)) {
                    Box(Modifier.offset(x = side).width(w).fillMaxHeight()) {
                        if (ctrl.page == PanelPage.CONTROLS) IosControlCenter(w, state, act) else IosNotificationCenter(w, state, act)
                    }
                }
            } else {
                val pager = rememberPagerState(initialPage = if (ctrl.page == PanelPage.CONTROLS) 1 else 0) { 2 }
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    Box(Modifier.fillMaxSize().closeGestures(ctrl)) {
                        Box(Modifier.offset(x = side).width(w).fillMaxHeight()) {
                            if (page == 1) GalaxyQuickPanel(w, state, act) else GalaxyNotifications(w, state, act)
                        }
                    }
                }
            }
        }
    }
}

/** Tap on nothing, or swipe up, closes the panel. */
private fun Modifier.closeGestures(ctrl: PanelController): Modifier = this
    .pointerInput(ctrl) { detectTapGestures { ctrl.close() } }
    .pointerInput(ctrl) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (total < -48.dp.toPx()) ctrl.close() },
        ) { change, dy ->
            total += dy
            change.consume()
        }
    }

// ================================================================ state and actions

@Composable
private fun rememberPanelState(): Pair<PanelState, () -> Unit> {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(PanelControls.read(ctx)) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        if (tick > 0) delay(250)
        while (true) {
            state = PanelControls.read(ctx)
            delay(1000)
        }
    }
    val flash by com.nolx.launcher.system.Flashlight.on.collectAsState()
    return state.copy(flashlight = flash) to { tick++ }
}

/** What the buttons do. Anything that opens another screen closes the panel first. */
@Stable
private class PanelActions(val ctx: Context, val ctrl: PanelController, val refresh: () -> Unit, val haptic: () -> Unit) {
    fun leave(block: () -> Unit) {
        haptic()
        ctrl.close()
        block()
    }

    fun open(id: String) = leave { PanelControls.openFor(ctx, id) }

    fun change(block: () -> Unit) {
        haptic()
        block()
        refresh()
    }

    fun editPanel() = leave {
        val i = Intent(ctx, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_ROUTE, "overlays")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        PanelControls.open(ctx, i)
    }

    val canPower: Boolean get() = Edition.full && NolxAccessibilityService.isRunning
    fun power() = leave { Actions.runSystem(ctx, "power") }
    fun screenshot() = leave { Actions.runSystem(ctx, "screenshot") }
}

@Composable
private fun rememberActions(ctrl: PanelController, refresh: () -> Unit): PanelActions {
    val ctx = LocalContext.current
    val view = LocalView.current
    return remember(ctrl) {
        PanelActions(ctx, ctrl, refresh) {
            try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) { }
        }
    }
}

// ================================================================ shared pieces

private val Sans = FontFamily.SansSerif

@Composable
private fun Dp.sp(): TextUnit = with(LocalDensity.current) { this@sp.toSp() }

private fun Modifier.at(x: Dp, y: Dp) = this.offset(x, y)

/** iOS 26 Liquid Glass: clear, lit from the top edge. */
private fun Modifier.liquidGlass(shape: Shape, tint: Color = Color.White.copy(alpha = 0.13f)) = this
    .clip(shape)
    .background(tint)
    .border(BorderStroke(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.22f)))), shape)

private fun Modifier.tap(onClick: () -> Unit) = this.clickable(
    interactionSource = MutableInteractionSource(),
    indication = null,
    onClick = onClick,
)

@Composable
private fun StatusRow(w: Dp, s: PanelState, y: Dp, left: @Composable () -> Unit, xLeft: Dp, xRight: Dp) {
    Box(Modifier.fillMaxWidth().at(0.dp, y - w * 0.03f).height(w * 0.06f)) {
        Box(Modifier.at(xLeft, 0.dp).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { left() }
        Row(
            Modifier.fillMaxWidth().padding(end = w - xRight).fillMaxHeight(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${s.batteryPct}%", color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans)
            Spacer(Modifier.width(w * 0.012f))
            Icon(if (s.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull, null, tint = Color.White,
                modifier = Modifier.size(w * 0.05f).graphicsLayer { rotationZ = 90f })
        }
    }
}

private fun timeAgo(ms: Long, ios: Boolean): String {
    val d = (System.currentTimeMillis() - ms).coerceAtLeast(0L) / 60_000L
    return when {
        d < 1 -> "now"
        d < 60 -> if (ios) "${d}m ago" else "$d min ago"
        d < 24 * 60 -> if (ios) "${d / 60}h ago" else "${d / 60} hr ago"
        else -> DateFormat.format("d MMM", Date(ms)).toString()
    }
}

private fun appFor(pkg: String): AppEntry? = try {
    NolxApp.instance.apps.apps.value.firstOrNull { it.packageName == pkg && !it.isWork }
        ?: NolxApp.instance.apps.apps.value.firstOrNull { it.packageName == pkg }
} catch (_: Exception) {
    null
}

@Composable
private fun AppIconFor(pkg: String, size: Dp, shape: Shape) {
    val entry = remember(pkg) { appFor(pkg) }
    val img = entry?.let { rememberAppIcon(it) }
    Box(Modifier.size(size).clip(shape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.Notifications, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

/** Swipe sideways to clear a notification (if it can be cleared). Tap opens it. */
@Composable
private fun Dismissable(item: NotifItem, act: PanelActions, content: @Composable () -> Unit) {
    var dx by remember(item.key) { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(1) }
    val scope = rememberCoroutineScope()
    val anim = remember(item.key) { Animatable(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .offset { IntOffset((dx + anim.value).roundToInt(), 0) }
            .graphicsLayer { alpha = 1f - (abs(dx + anim.value) / width).coerceIn(0f, 1f) * 0.8f }
            .pointerInput(item.key) {
                if (!item.clearable) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dx) > width * 0.35f) {
                            val target = if (dx > 0) width.toFloat() else -width.toFloat()
                            scope.launch {
                                anim.snapTo(dx); dx = 0f
                                anim.animateTo(target, tween(160))
                                NotificationState.dismiss(item)
                            }
                        } else {
                            scope.launch { anim.snapTo(dx); dx = 0f; anim.animateTo(0f, tween(160)) }
                        }
                    },
                ) { change, d ->
                    dx += d
                    change.consume()
                }
            }
            .tap {
                act.leave {
                    // No tap action of its own: open the app instead.
                    if (!NotificationState.open(item)) {
                        act.ctx.packageManager.getLaunchIntentForPackage(item.packageName)?.let { PanelControls.open(act.ctx, it) }
                    }
                }
            },
    ) { content() }
}

/** What to show when NOLX can't read notifications. */
@Composable
private fun NoAccessNote(w: Dp, act: PanelActions, card: Modifier) {
    val full = Edition.full
    Column(card.padding(w * 0.05f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (full) "Turn on notification access to see your notifications here" else "Your notifications show here in NOLX Full",
            color = Color.White, fontSize = (w * 0.037f).sp(), fontFamily = Sans, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(w * 0.03f))
        Text(
            if (full) "Turn on" else "Open Android notifications",
            color = Color.White, fontSize = (w * 0.035f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans,
            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.22f))
                .tap { act.leave { if (full) Actions.openNotificationAccess(act.ctx) else PanelControls.openFor(act.ctx, "android_notifications") } }
                .padding(horizontal = w * 0.045f, vertical = w * 0.022f),
        )
    }
}

@Composable
private fun rememberNotifications(): Pair<Boolean, List<NotifItem>> {
    val connected by NotificationState.connected.collectAsState()
    val items by NotificationState.items.collectAsState()
    return connected to items
}

// ================================================================ iPhone: Control Center

private val IosBlue = Color(0xFF0A84FF)
private val IosGreen = Color(0xFF30D158)
private val IosOrange = Color(0xFFFF9F0A)
private val IosRed = Color(0xFFFF453A)
private val IosIndigo = Color(0xFF5E5CE6)

/**
 * iOS 26 Control Center, measured from Apple's iPhone User Guide screenshot (as shares of screen width):
 * controls 17.3%, gaps 3.9%, sides 9.4%, grid starting 32.7% down; 2x2 groups, tall sliders, round buttons.
 */
@Composable
private fun IosControlCenter(w: Dp, s: PanelState, act: PanelActions) {
    val u = w * 0.173f
    val g = w * 0.039f
    val side = w * 0.0944f
    val top = w * 0.327f
    fun x(c: Int) = side + (u + g) * c
    fun y(r: Int) = top + (u + g) * r
    val big = u * 2 + g
    val media by NotificationState.media.collectAsState()

    Box(Modifier.fillMaxSize()) {
        // Edit and power, level with the Dynamic Island.
        val tb = w * 0.067f
        Box(Modifier.at(w * 0.13f - tb / 2, w * 0.089f - tb / 2).size(tb).liquidGlass(CircleShape).tap { act.editPanel() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, "Edit controls", tint = Color.White, modifier = Modifier.size(tb * 0.6f))
        }
        if (act.canPower) {
            Box(Modifier.at(w * 0.872f - tb / 2, w * 0.089f - tb / 2).size(tb).liquidGlass(CircleShape).tap { act.power() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PowerSettingsNew, "Power", tint = Color.White, modifier = Modifier.size(tb * 0.6f))
            }
        }
        StatusRow(w, s, w * 0.255f, left = {
            Icon(if (s.wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(w * 0.042f))
        }, xLeft = w * 0.11f, xRight = w * 0.9f)

        // Connectivity: airplane, mobile data, Wi-Fi, and Bluetooth / location / hotspot / VPN.
        Box(Modifier.at(x(0), y(0)).size(big).liquidGlass(ContinuousShape(w * 0.068f))) {
            val pad = big * 0.1f
            val bc = big * 0.363f
            IosRound(Modifier.at(pad, pad), bc, Icons.Rounded.AirplanemodeActive, s.airplane, IosOrange) { act.open("airplane") }
            IosRound(Modifier.at(big - pad - bc, pad), bc, Icons.Rounded.SwapVert, s.mobileData, IosGreen) { act.open("data") }
            IosRound(Modifier.at(pad, big - pad - bc), bc, Icons.Rounded.Wifi, s.wifi, IosBlue) { act.open("wifi") }
            val sc = big * 0.158f
            listOf(
                Triple(Icons.Rounded.Bluetooth, s.bluetooth, "bluetooth"),
                Triple(Icons.Rounded.LocationOn, s.location, "location"),
                Triple(Icons.Rounded.WifiTethering, false, "hotspot"),
                Triple(Icons.Rounded.VpnKey, false, "vpn"),
            ).forEachIndexed { i, (icon, on, id) ->
                val cx = big * (if (i % 2 == 0) 0.637f else 0.842f)
                val cy = big * (if (i < 2) 0.632f else 0.83f)
                IosRound(Modifier.at(cx - sc / 2, cy - sc / 2), sc, icon, on, IosBlue, small = true) { act.open(id) }
            }
        }

        // Now Playing.
        IosNowPlaying(Modifier.at(x(2), y(0)), big, w, media, act)

        // Rotation lock and silent mode.
        IosRound(Modifier.at(x(0), y(2)), u, Icons.Rounded.ScreenLockRotation, !s.autoRotate, Color.White, glyphOn = IosRed) {
            act.change { PanelControls.toggleRotation(act.ctx, s) }
        }
        val silent = s.ringer != android.media.AudioManager.RINGER_MODE_NORMAL
        IosRound(Modifier.at(x(1), y(2)), u, if (silent) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, silent, IosRed) {
            act.change { PanelControls.toggleSilent(act.ctx, s) }
        }
        // Brightness and volume.
        IosSlider(Modifier.at(x(2), y(2)), u, big, s.brightness, Icons.Rounded.WbSunny, Color(0xFFFFB300)) { v, done ->
            if (PanelControls.setBrightness(act.ctx, v) && done) act.refresh()
        }
        IosSlider(Modifier.at(x(3), y(2)), u, big, s.volume, Icons.AutoMirrored.Rounded.VolumeUp, IosBlue) { v, done ->
            PanelControls.setVolume(act.ctx, v)
            if (done) act.refresh()
        }
        // Focus.
        Row(
            Modifier.at(x(0), y(3)).width(big).height(u).liquidGlass(ContinuousShape(u)).tap { act.change { PanelControls.toggleDnd(act.ctx, s) } }
                .padding(start = u * 0.16f, end = u * 0.2f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(u * 0.56f).clip(CircleShape).background(if (s.dnd) IosIndigo else Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Bedtime, null, tint = Color.White, modifier = Modifier.size(u * 0.32f))
            }
            Spacer(Modifier.width(u * 0.16f))
            Column(Modifier.weight(1f)) {
                Text(if (s.dnd) "Do Not Disturb" else "Focus", color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.SemiBold,
                    fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (s.dnd) Text("On", color = Color.White.copy(alpha = 0.7f), fontSize = (w * 0.03f).sp(), fontFamily = Sans)
            }
            if (!s.dnd) Icon(Icons.Rounded.UnfoldMore, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(w * 0.04f))
        }
        // Flashlight, timer, calculator, camera.
        IosRound(Modifier.at(x(0), y(4)), u, Icons.Rounded.FlashlightOn, s.flashlight, Color.White, glyphOn = IosBlue) {
            act.change { com.nolx.launcher.system.Flashlight.toggle(act.ctx) }
        }
        IosRound(Modifier.at(x(1), y(4)), u, Icons.Rounded.Timer, false, IosOrange) { act.open("timer") }
        IosRound(Modifier.at(x(2), y(4)), u, Icons.Rounded.Calculate, false, IosOrange) { act.open("calculator") }
        IosRound(Modifier.at(x(3), y(4)), u, Icons.Rounded.PhotoCamera, false, IosBlue) { act.open("camera") }
        // Screen mirroring, and screenshot (Full) or alarms.
        IosRound(Modifier.at(x(0), y(5)), u, Icons.Rounded.ScreenShare, false, IosBlue) { act.open("cast") }
        if (act.canPower) IosRound(Modifier.at(x(1), y(5)), u, Icons.Rounded.Screenshot, false, IosBlue) { act.screenshot() }
        else IosRound(Modifier.at(x(1), y(5)), u, Icons.Rounded.Alarm, false, IosOrange) { act.open("alarm") }

        // Groups down the right edge, as on iOS 18 and later.
        val gi = w * 0.036f
        listOf(Icons.Rounded.Favorite to 0.947f, Icons.Rounded.MusicNote to 1.084f, Icons.Rounded.SettingsInputAntenna to 1.221f).forEachIndexed { i, (icon, yy) ->
            Icon(icon, null, tint = Color.White.copy(alpha = if (i == 0) 1f else 0.55f), modifier = Modifier.at(w * 0.955f - gi / 2, w * yy - gi / 2).size(gi))
        }
    }
}

/** A round control: clear glass when off, filled with [onColor] when on. */
@Composable
private fun IosRound(
    modifier: Modifier,
    size: Dp,
    icon: ImageVector,
    on: Boolean,
    onColor: Color,
    glyphOn: Color = Color.White,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    val base = Modifier.size(size)
    val shaped = if (on) base.clip(CircleShape).background(onColor) else base.liquidGlass(CircleShape, Color.White.copy(alpha = if (small) 0.1f else 0.16f))
    Box(modifier.then(shaped).tap(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) glyphOn else Color.White, modifier = Modifier.size(size * if (small) 0.58f else 0.42f))
    }
}

@Composable
private fun IosNowPlaying(modifier: Modifier, p: Dp, w: Dp, media: MediaInfo?, act: PanelActions) {
    Box(modifier.size(p).liquidGlass(ContinuousShape(w * 0.068f)).tap { if (media != null) act.leave { NotificationState.openPlayer(act.ctx) } }) {
        val art = p * 0.33f
        Box(Modifier.at(p * 0.1f, p * 0.1f).size(art).clip(ContinuousShape(p * 0.06f)).background(Color.White.copy(alpha = 0.16f))) {
            media?.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        val ap = p * 0.234f
        Box(Modifier.at(p * 0.772f - ap / 2, p * 0.228f - ap / 2).size(ap).liquidGlass(CircleShape, Color.White.copy(alpha = 0.16f)).tap { act.open("output") },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Airplay, "Output", tint = Color.White, modifier = Modifier.size(ap * 0.56f))
        }
        Column(Modifier.at(p * 0.1f, p * 0.5f).width(p * 0.8f)) {
            Text(media?.title?.takeIf { it.isNotBlank() } ?: "Not Playing", color = Color.White, fontSize = (p * 0.088f).sp(),
                fontWeight = FontWeight.SemiBold, fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!media?.artist.isNullOrBlank()) Text(media!!.artist, color = Color.White.copy(alpha = 0.65f), fontSize = (p * 0.076f).sp(),
                fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val ctrlY = p * 0.842f
        val bs = p * 0.2f
        listOf(
            Triple(Icons.Rounded.FastRewind, 0.216f, KeyEvent.KEYCODE_MEDIA_PREVIOUS),
            Triple(if (media?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 0.51f, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
            Triple(Icons.Rounded.FastForward, 0.784f, KeyEvent.KEYCODE_MEDIA_NEXT),
        ).forEach { (icon, fx, key) ->
            Box(Modifier.at(p * fx - bs / 2, ctrlY - bs / 2).size(bs).tap { act.change { PanelControls.media(act.ctx, key) } }, contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White.copy(alpha = if (media == null && key != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) 0.55f else 1f),
                    modifier = Modifier.size(bs * if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) 0.8f else 0.7f))
            }
        }
    }
}

/** A tall slider that fills with white from the bottom. Drag to change. */
@Composable
private fun IosSlider(modifier: Modifier, width: Dp, height: Dp, value: Float, icon: ImageVector, iconColor: Color, onChange: (Float, Boolean) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val v = (drag ?: value).coerceIn(0f, 1f)
    val shape = ContinuousShape(width)
    Box(
        modifier.size(width, height).liquidGlass(shape)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { drag = value },
                    onDragEnd = { drag?.let { onChange(it, true) }; drag = null },
                    onDragCancel = { drag = null },
                ) { change, dy ->
                    val nv = ((drag ?: value) - dy / size.height).coerceIn(0f, 1f)
                    drag = nv
                    onChange(nv, false)
                    change.consume()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { pos -> onChange((1f - pos.y / size.height).coerceIn(0f, 1f), true) }
            },
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(v).background(Color.White))
        val iconOnFill = v > 0.18f
        Icon(icon, null, tint = if (iconOnFill) iconColor else Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = height * 0.21f - width * 0.17f).size(width * 0.34f))
    }
}

// ================================================================ iPhone: Notification Center

/** Like the Lock Screen: the date, a big clock, your notifications, and flashlight / camera at the bottom. */
@Composable
private fun IosNotificationCenter(w: Dp, s: PanelState, act: PanelActions) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val (access, items) = rememberNotifications()
    val is24 = remember { DateFormat.is24HourFormat(ctx) }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val carrier = remember { carrierName(ctx) }
    Box(Modifier.fillMaxSize()) {
        // Carrier and battery level with the island, as on the Lock Screen.
        StatusRow(w, s, w * 0.089f, left = {
            Text(carrier, color = Color.White, fontSize = (w * 0.04f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans, maxLines = 1)
        }, xLeft = w * 0.09f, xRight = w * 0.91f)
        Column(Modifier.fillMaxWidth().padding(top = w * 0.19f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(DateFormat.format("EEEE d MMMM", Date(now)).toString(), color = Color.White.copy(alpha = 0.9f), fontSize = (w * 0.047f).sp(),
                fontWeight = FontWeight.SemiBold, fontFamily = Sans)
            Text(DateFormat.format(if (is24) "HH:mm" else "h:mm", Date(now)).toString(), color = Color.White.copy(alpha = 0.92f),
                style = TextStyle(fontSize = (w * 0.235f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans, lineHeight = (w * 0.25f).sp()))
        }
        val listTop = w * 0.62f
        val card = Modifier.fillMaxWidth().liquidGlass(ContinuousShape(w * 0.06f), Color.Black.copy(alpha = 0.28f))
        Box(Modifier.fillMaxSize().padding(top = listTop, start = w * 0.035f, end = w * 0.035f, bottom = nav + w * 0.3f)) {
            when {
                !access -> NoAccessNote(w, act, card)
                items.isEmpty() -> Text("No Older Notifications", color = Color.White.copy(alpha = 0.7f), fontSize = (w * 0.038f).sp(),
                    fontFamily = Sans, fontWeight = FontWeight.Medium, modifier = Modifier.align(Alignment.TopCenter).padding(top = w * 0.08f))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(w * 0.02f)) {
                    items(items, key = { it.key }) { item ->
                        Dismissable(item, act) { IosNotificationCard(w, item, card) }
                    }
                }
            }
        }
        // Flashlight and camera, as on the Lock Screen.
        val b = w * 0.124f
        val by = nav + w * 0.09f
        Box(Modifier.align(Alignment.BottomStart).padding(start = w * 0.11f, bottom = by).size(b)
            .liquidGlass(CircleShape, Color.Black.copy(alpha = 0.3f)).tap { act.change { com.nolx.launcher.system.Flashlight.toggle(act.ctx) } },
            contentAlignment = Alignment.Center) {
            val on by com.nolx.launcher.system.Flashlight.on.collectAsState()
            Icon(Icons.Rounded.FlashlightOn, "Flashlight", tint = if (on) Color(0xFFFFE08A) else Color.White, modifier = Modifier.size(b * 0.45f))
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.11f, bottom = by).size(b)
            .liquidGlass(CircleShape, Color.Black.copy(alpha = 0.3f)).tap { act.open("camera") }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PhotoCamera, "Camera", tint = Color.White, modifier = Modifier.size(b * 0.45f))
        }
    }
}

@Composable
private fun IosNotificationCard(w: Dp, item: NotifItem, card: Modifier) {
    Row(card.padding(w * 0.035f), verticalAlignment = Alignment.Top) {
        AppIconFor(item.packageName, w * 0.095f, ContinuousShape(w * 0.022f))
        Spacer(Modifier.width(w * 0.03f))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, color = Color.White, fontSize = (w * 0.037f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(timeAgo(item.postTime, ios = true), color = Color.White.copy(alpha = 0.6f), fontSize = (w * 0.032f).sp(), fontFamily = Sans)
            }
            if (item.text.isNotBlank()) Text(item.text, color = Color.White.copy(alpha = 0.92f), fontSize = (w * 0.037f).sp(), fontFamily = Sans,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        item.picture?.let {
            Spacer(Modifier.width(w * 0.02f))
            Image(it.asImageBitmap(), null, Modifier.size(w * 0.095f).clip(ContinuousShape(w * 0.02f)), contentScale = ContentScale.Crop)
        }
    }
}

// ================================================================ Galaxy: Quick panel

private val OneUiOn = Color(0xFF8FB4D4)
private val OneUiBox = Color(0xFF2C3240).copy(alpha = 0.55f)
private val OneUiOff = Color.White.copy(alpha = 0.14f)

/**
 * One UI 7 / 8 Quick panel, measured from a One UI 7 screenshot (as shares of screen width):
 * sides 5.1%, rows of 17.3% with 2.4% gaps, Wi-Fi and Bluetooth buttons on top, a box of
 * 8 round toggles, a box with the brightness and volume sliders, media, then 4 shortcuts.
 */
@Composable
private fun GalaxyQuickPanel(w: Dp, s: PanelState, act: PanelActions) {
    val ctx = LocalContext.current
    val side = w * 0.0507f
    val cw = w - side * 2
    val gap = w * 0.0243f
    val tile = w * 0.1734f
    val half = (cw - gap) / 2
    val tilesTop = w * 0.2918f
    val boxR = w * 0.068f
    val media by NotificationState.media.collectAsState()
    val carrier = remember { carrierName(ctx) }

    Box(Modifier.fillMaxSize()) {
        StatusRow(w, s, w * 0.106f, left = {
            Text(carrier, color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.Medium, fontFamily = Sans, maxLines = 1)
        }, xLeft = w * 0.068f, xRight = w * 0.93f)
        // Edit, power, settings.
        val ic = w * 0.047f
        listOfNotNull(
            Triple(Icons.Rounded.Edit, 0.645f, { act.editPanel() }),
            if (act.canPower) Triple(Icons.Rounded.PowerSettingsNew, 0.757f, { act.power() }) else null,
            Triple(Icons.Rounded.Settings, 0.873f, { act.open("settings") }),
        ).forEach { (icon, fx, click) ->
            Box(Modifier.at(w * fx - ic, w * 0.2156f - ic).size(ic * 2).clip(CircleShape).tap(click), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(ic))
            }
        }

        Column(Modifier.at(side, tilesTop).width(cw), verticalArrangement = Arrangement.spacedBy(gap)) {
            // Wi-Fi and Bluetooth.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                GalaxyBigTile(w, half, tile, Icons.Rounded.Wifi, "Wi-Fi", if (s.wifiConnected) "Connected" else if (s.wifi) "On" else "Off", s.wifi) { act.open("wifi") }
                GalaxyBigTile(w, half, tile, Icons.Rounded.Bluetooth, "Bluetooth", if (s.bluetooth) "On" else "Off", s.bluetooth) { act.open("bluetooth") }
            }
            // Eight toggles.
            Box(Modifier.fillMaxWidth().height(w * 0.374f).clip(RoundedCornerShape(boxR)).background(OneUiBox)) {
                val d = w * 0.1247f
                val toggles = listOf(
                    GalaxyToggle(Icons.Rounded.ScreenRotation, s.autoRotate) { act.change { PanelControls.toggleRotation(ctx, s) } },
                    GalaxyToggle(Icons.Rounded.AirplanemodeActive, s.airplane) { act.open("airplane") },
                    GalaxyToggle(Icons.Rounded.FlashlightOn, s.flashlight) { act.change { com.nolx.launcher.system.Flashlight.toggle(ctx) } },
                    GalaxyToggle(Icons.Rounded.SwapVert, s.mobileData) { act.open("data") },
                    GalaxyToggle(Icons.Rounded.Bedtime, s.dnd) { act.change { PanelControls.toggleDnd(ctx, s) } },
                    GalaxyToggle(Icons.Rounded.EnergySavingsLeaf, s.batterySaver) { act.open("saver") },
                    GalaxyToggle(Icons.Rounded.LocationOn, s.location) { act.open("location") },
                    GalaxyToggle(Icons.Rounded.Cast, false) { act.open("cast") },
                )
                toggles.forEachIndexed { i, t ->
                    val cx = w * (0.1173f + 0.22f * (i % 4))
                    val cy = w * (if (i < 4) 0.112f else 0.262f)
                    Box(Modifier.at(cx - d / 2, cy - d / 2).size(d).clip(CircleShape).background(if (t.on) OneUiOn else OneUiOff).tap(t.onClick),
                        contentAlignment = Alignment.Center) {
                        Icon(t.icon, null, tint = Color.White, modifier = Modifier.size(d * 0.46f))
                    }
                }
                Box(Modifier.align(Alignment.TopCenter).offset(y = w * 0.353f - 1.5.dp).width(w * 0.076f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.5f)))
            }
            // Brightness and volume.
            Box(Modifier.fillMaxWidth().height(w * 0.376f).clip(RoundedCornerShape(boxR)).background(OneUiBox)) {
                val th = w * 0.1057f
                val sw = w * 0.634f
                val bd = w * 0.11f
                GalaxySlider(Modifier.at(w * 0.0634f, w * 0.057f), sw, th, s.brightness, Icons.Rounded.WbSunny) { v, done ->
                    if (PanelControls.setBrightness(ctx, v) && done) act.refresh()
                }
                GalaxyRoundButton(Modifier.at(w * 0.723f, w * 0.057f + (th - bd) / 2), bd, Icons.Rounded.DarkMode, s.darkMode) { act.open("dark") }
                GalaxySlider(Modifier.at(w * 0.0634f, w * 0.211f), sw, th, s.volume, Icons.Rounded.MusicNote) { v, done ->
                    PanelControls.setVolume(ctx, v)
                    if (done) act.refresh()
                }
                val muted = s.ringer != android.media.AudioManager.RINGER_MODE_NORMAL
                GalaxyRoundButton(Modifier.at(w * 0.723f, w * 0.211f + (th - bd) / 2), bd,
                    if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, muted) {
                    act.change { PanelControls.toggleSilent(ctx, s) }
                }
            }
            // Media.
            Row(
                Modifier.fillMaxWidth().height(tile).clip(CircleShape).background(OneUiBox)
                    .tap { if (media != null) act.leave { NotificationState.openPlayer(ctx) } else act.change { PanelControls.media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) } }
                    .padding(start = w * 0.075f, end = w * 0.06f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(w * 0.06f).clip(CircleShape).tap { act.change { PanelControls.media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) } }, contentAlignment = Alignment.Center) {
                    Icon(if (media?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(w * 0.045f))
                }
                Spacer(Modifier.width(w * 0.01f))
                Text(media?.let { m -> listOf(m.title, m.artist).filter { it.isNotBlank() }.joinToString(" · ") }?.takeIf { it.isNotBlank() } ?: "Play music",
                    color = Color.White, fontSize = (w * 0.037f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("Media output", color = Color.White, fontSize = (w * 0.034f).sp(), fontFamily = Sans, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)).tap { act.open("output") }
                        .padding(horizontal = w * 0.04f, vertical = w * 0.022f))
            }
            // Shortcuts.
            val hasHome = remember { PanelControls.hasApp(ctx, PanelControls.GOOGLE_HOME) }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                GalaxyShortcut(w, half, tile, Icons.Rounded.Devices, "Nearby devices", null) { act.open("nearby") }
                if (hasHome) GalaxyShortcut(w, half, tile, Icons.Rounded.GridView, "Home", "Device control") { act.open("home_app") }
                else GalaxyShortcut(w, half, tile, Icons.Rounded.Settings, "Settings", null) { act.open("settings") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                GalaxyShortcut(w, half, tile, Icons.Rounded.ScreenShare, "Smart View", "Mirror screen") { act.open("cast") }
                GalaxyShortcut(w, half, tile, Icons.Rounded.PieChart, "Modes", null) { act.open("modes") }
            }
        }
    }
}

private class GalaxyToggle(val icon: ImageVector, val on: Boolean, val onClick: () -> Unit)

private fun carrierName(ctx: Context): String = try {
    val tm = ctx.getSystemService(TelephonyManager::class.java)
    tm?.networkOperatorName?.takeIf { it.isNotBlank() } ?: tm?.simOperatorName?.takeIf { it.isNotBlank() } ?: "NOLX"
} catch (_: Exception) {
    "NOLX"
}

@Composable
private fun GalaxyBigTile(w: Dp, width: Dp, height: Dp, icon: ImageVector, title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.width(width).height(height).clip(CircleShape).background(OneUiBox).tap(onClick).padding(start = w * 0.034f, end = w * 0.03f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val d = w * 0.1247f
        Box(Modifier.size(d).clip(CircleShape).background(if (on) OneUiOn else OneUiOff), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(d * 0.5f))
        }
        Spacer(Modifier.width(w * 0.022f))
        Column {
            Text(title, color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans, maxLines = 1)
            Text(sub, color = Color.White.copy(alpha = 0.7f), fontSize = (w * 0.028f).sp(), fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GalaxyShortcut(w: Dp, width: Dp, height: Dp, icon: ImageVector, title: String, sub: String?, onClick: () -> Unit) {
    Row(
        Modifier.width(width).height(height).clip(CircleShape).background(OneUiBox).tap(onClick).padding(start = w * 0.034f, end = w * 0.03f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(w * 0.1f), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(w * 0.062f))
        }
        Spacer(Modifier.width(w * 0.018f))
        Column {
            Text(title, color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.7f), fontSize = (w * 0.028f).sp(), fontFamily = Sans, maxLines = 1)
        }
    }
}

@Composable
private fun GalaxyRoundButton(modifier: Modifier, size: Dp, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Box(modifier.size(size).clip(CircleShape).background(if (on) OneUiOn else Color.Black.copy(alpha = 0.25f)).tap(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.46f))
    }
}

/** A thick sideways slider; the light part grows from the left and always keeps its round end. */
@Composable
private fun GalaxySlider(modifier: Modifier, width: Dp, height: Dp, value: Float, icon: ImageVector, onChange: (Float, Boolean) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val v = (drag ?: value).coerceIn(0f, 1f)
    Box(
        modifier.size(width, height).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = value },
                    onDragEnd = { drag?.let { onChange(it, true) }; drag = null },
                    onDragCancel = { drag = null },
                ) { change, dx ->
                    val nv = ((drag ?: value) + dx / size.width).coerceIn(0f, 1f)
                    drag = nv
                    onChange(nv, false)
                    change.consume()
                }
            }
            .pointerInput(Unit) { detectTapGestures { pos -> onChange((pos.x / size.width).coerceIn(0f, 1f), true) } },
    ) {
        val fill = height + (width - height) * v
        Box(Modifier.width(fill).fillMaxHeight().clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
        Icon(icon, null, tint = Color.White, modifier = Modifier.align(Alignment.CenterStart).padding(start = height * 0.3f).size(height * 0.4f))
    }
}

// ================================================================ Galaxy: notifications

/** One UI's notification panel: time and date, your notifications in a rounded box, Clear. */
@Composable
private fun GalaxyNotifications(w: Dp, state: PanelState, act: PanelActions) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val (access, items) = rememberNotifications()
    val is24 = remember { DateFormat.is24HourFormat(ctx) }
    val media by NotificationState.media.collectAsState()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val side = w * 0.0507f
    val carrier = remember { carrierName(ctx) }

    Box(Modifier.fillMaxSize()) {
        StatusRow(w, state, w * 0.106f, left = {
            Text(carrier, color = Color.White, fontSize = (w * 0.036f).sp(), fontWeight = FontWeight.Medium, fontFamily = Sans, maxLines = 1)
        }, xLeft = w * 0.068f, xRight = w * 0.93f)
        Row(Modifier.at(side + w * 0.02f, w * 0.16f).width(w - side * 2 - w * 0.02f), verticalAlignment = Alignment.Bottom) {
            Text(DateFormat.format(if (is24) "HH:mm" else "h:mm", Date(now)).toString(), color = Color.White, fontSize = (w * 0.085f).sp(),
                fontWeight = FontWeight.Medium, fontFamily = Sans)
            Spacer(Modifier.width(w * 0.025f))
            Text(DateFormat.format("EEE d MMMM", Date(now)).toString(), color = Color.White.copy(alpha = 0.8f), fontSize = (w * 0.036f).sp(),
                fontFamily = Sans, modifier = Modifier.padding(bottom = w * 0.018f).weight(1f))
            Box(Modifier.size(w * 0.094f).clip(CircleShape).tap { act.open("settings") }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Settings, "Settings", tint = Color.White, modifier = Modifier.size(w * 0.047f))
            }
        }
        Column(
            Modifier.fillMaxSize().padding(top = w * 0.3f, start = side, end = side, bottom = nav + w * 0.06f),
            verticalArrangement = Arrangement.spacedBy(w * 0.0243f),
        ) {
            if (media != null) {
                val m = media!!
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(w * 0.068f)).background(OneUiBox).tap { act.leave { NotificationState.openPlayer(ctx) } }
                        .padding(w * 0.04f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(w * 0.14f).clip(RoundedCornerShape(w * 0.03f)).background(OneUiOff)) {
                        m.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Spacer(Modifier.width(w * 0.035f))
                    Column(Modifier.weight(1f)) {
                        Text(m.title, color = Color.White, fontSize = (w * 0.038f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(m.artist, color = Color.White.copy(alpha = 0.7f), fontSize = (w * 0.032f).sp(), fontFamily = Sans, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    listOf(Icons.Rounded.FastRewind to KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        (if (m.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        Icons.Rounded.FastForward to KeyEvent.KEYCODE_MEDIA_NEXT).forEach { (icon, key) ->
                        Box(Modifier.size(w * 0.1f).clip(CircleShape).tap { act.change { PanelControls.media(ctx, key) } }, contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(w * 0.06f))
                        }
                    }
                }
            }
            val box = Modifier.fillMaxWidth().clip(RoundedCornerShape(w * 0.068f)).background(OneUiBox)
            when {
                !access -> NoAccessNote(w, act, box)
                items.isEmpty() -> Box(box.padding(vertical = w * 0.07f), contentAlignment = Alignment.Center) {
                    Text("No notifications", color = Color.White.copy(alpha = 0.75f), fontSize = (w * 0.038f).sp(), fontFamily = Sans)
                }
                else -> Column(box.weight(1f, fill = false)) {
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(items, key = { it.key }) { item ->
                            Dismissable(item, act) { GalaxyNotificationRow(w, item) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = w * 0.03f, vertical = w * 0.015f), verticalAlignment = Alignment.CenterVertically) {
                        Text("Notification settings", color = Color.White, fontSize = (w * 0.034f).sp(), fontFamily = Sans, fontWeight = FontWeight.Medium,
                            modifier = Modifier.clip(CircleShape).tap { act.open("notif_settings") }
                                .padding(w * 0.025f))
                        Spacer(Modifier.weight(1f))
                        Text("Clear", color = Color.White, fontSize = (w * 0.034f).sp(), fontFamily = Sans, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).tap { act.change { NotificationState.clearAll() } }
                                .padding(horizontal = w * 0.05f, vertical = w * 0.022f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GalaxyNotificationRow(w: Dp, item: NotifItem) {
    val entry = remember(item.packageName) { appFor(item.packageName) }
    Row(Modifier.fillMaxWidth().padding(horizontal = w * 0.04f, vertical = w * 0.032f), verticalAlignment = Alignment.Top) {
        AppIconFor(item.packageName, w * 0.085f, CircleShape)
        Spacer(Modifier.width(w * 0.03f))
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(entry?.label, timeAgo(item.postTime, ios = false)).joinToString(" • "), color = Color.White.copy(alpha = 0.65f),
                fontSize = (w * 0.029f).sp(), fontFamily = Sans, maxLines = 1)
            Text(item.title, color = Color.White, fontSize = (w * 0.037f).sp(), fontWeight = FontWeight.SemiBold, fontFamily = Sans,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.text.isNotBlank()) Text(item.text, color = Color.White.copy(alpha = 0.85f), fontSize = (w * 0.035f).sp(), fontFamily = Sans,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        item.picture?.let {
            Spacer(Modifier.width(w * 0.02f))
            Image(it.asImageBitmap(), null, Modifier.size(w * 0.1f).clip(CircleShape), contentScale = ContentScale.Crop)
        }
    }
}
