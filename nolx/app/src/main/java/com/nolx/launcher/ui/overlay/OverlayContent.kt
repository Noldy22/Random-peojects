package com.nolx.launcher.ui.overlay

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.areStatusBarsVisible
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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.NolxApp
import com.nolx.launcher.SettingsActivity
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.OverlayConfig
import com.nolx.launcher.system.AppLauncher
import com.nolx.launcher.system.OverlayWindow
import com.nolx.launcher.ui.components.LocalIconGeneration
import com.nolx.launcher.ui.components.LocalIcons
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.home.Battery
import com.nolx.launcher.ui.home.IslandController
import com.nolx.launcher.ui.home.IslandPill
import com.nolx.launcher.ui.home.defaultApps
import com.nolx.launcher.ui.home.rememberBattery
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.NolxTheme
import com.nolx.launcher.ui.theme.NolxThemeProvider
import com.nolx.launcher.ui.theme.PanelStyle
import com.nolx.launcher.ui.theme.Themes
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The current theme, icons and app names, for content that lives outside the launcher's activity. */
@Composable
fun OverlayTheme(content: @Composable () -> Unit) {
    val app = NolxApp.instance
    val settings by app.settings.settings.collectAsState()
    val gen by app.icons.generation.collectAsState()
    val ctx = LocalContext.current
    val theme = remember(settings.themeId, settings.accent, settings.fontId) { Themes.resolve(settings, ctx) }
    val labels: (AppEntry) -> String = remember(settings.renamedApps) { { a -> settings.renamedApps[a.key] ?: a.label } }
    CompositionLocalProvider(LocalIcons provides app.icons, LocalIconGeneration provides gen, LocalLabels provides labels) {
        NolxThemeProvider(theme, content)
    }
}

/** Hidden in landscape and (if chosen) while an app is full screen, like the real thing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun shouldShow(): Boolean {
    val cfg = LocalConfiguration.current
    val hideFull = NolxApp.instance.settings.settings.collectAsState().value.overlays.hideInFullscreen
    val bars = WindowInsets.areStatusBarsVisible
    return cfg.orientation != Configuration.ORIENTATION_LANDSCAPE && (bars || !hideFull)
}

// ---------------------------------------------------------------- Dynamic Island over other apps

/**
 * The island's window follows the island: it's only as big as the pill (so the rest of the screen
 * stays tappable), grows at once and shrinks after the island's own animation has finished.
 */
@Composable
fun IslandWindowContent(win: OverlayWindow, cam: Rect?, screenWidthPx: Int) = OverlayTheme {
    val density = LocalDensity.current
    val ctrl = remember { IslandController() }
    val show = shouldShow()
    val camX = cam?.exactCenterX() ?: (screenWidthPx / 2f)
    val margin = with(density) { 10.dp.toPx() }.roundToInt()
    var winX by remember { mutableIntStateOf(win.params.x) }

    val wantW = if (show) (ctrl.widthPx + margin * 2).coerceIn(1, screenWidthPx) else 1
    val wantH = if (show) (ctrl.bottomPx + margin).coerceAtLeast(1) else 1
    LaunchedEffect(wantW, wantH) {
        fun apply(w: Int, h: Int) {
            val x = (camX - w / 2f).roundToInt().coerceIn(0, (screenWidthPx - w).coerceAtLeast(0))
            winX = x
            win.update { it.width = w; it.height = h; it.x = x }
        }
        val curW = win.params.width
        val curH = win.params.height
        if (wantW < curW || wantH < curH) {
            apply(maxOf(wantW, curW), maxOf(wantH, curH))
            delay(450)
        }
        apply(wantW, wantH)
    }
    val touchable = show && (ctrl.active || ctrl.expanded)
    LaunchedEffect(touchable, ctrl.expanded) {
        win.setTouchable(touchable, watchOutside = ctrl.expanded)
    }
    win.onOutside = { ctrl.expanded = false }

    if (show) {
        val screenW = with(density) { screenWidthPx.toDp() }
        Box(Modifier.fillMaxSize()) {
            IslandPill(screenW, camX - winX, cam?.exactCenterY(), ctrl)
        }
    }
}

// ---------------------------------------------------------------- camera ring

/**
 * A battery ring drawn around the front camera, in the theme's colours:
 * a glowing arc for neon themes, dots for Dot, tick marks for Tactical, a clean line otherwise.
 */
@Composable
fun CameraRingContent(cameraSizePx: Int) = OverlayTheme {
    if (!shouldShow()) return@OverlayTheme
    val t = LocalNolxTheme.current
    val battery = rememberBattery()
    CameraRing(t, battery, cameraSizePx, Modifier.fillMaxSize())
}

@Composable
fun CameraRing(t: NolxTheme, battery: Battery, cameraSizePx: Int, modifier: Modifier = Modifier) {
    val spin = rememberInfiniteTransition(label = "ring")
    val turn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "turn")
    val pulse by spin.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val low = !battery.plugged && battery.pct <= 15
    val color = when {
        low -> Color(0xFFFF453A)
        battery.plugged -> t.accent2
        else -> t.accent
    }
    val frac = (battery.pct.coerceIn(1, 100) / 100f)
    Canvas(modifier) {
        val stroke = 2.4.dp.toPx()
        val r = cameraSizePx / 2f + 4.dp.toPx()
        val c = center
        val box = Size(r * 2, r * 2)
        val tl = Offset(c.x - r, c.y - r)
        val sweep = 360f * frac
        val start = -90f + if (battery.plugged) turn else 0f
        val alpha = if (battery.plugged || low) pulse else 1f
        when {
            t.panel == PanelStyle.DOTTED -> {
                val n = 24
                for (i in 0 until n) {
                    val on = i < (n * frac).roundToInt()
                    val a = (start + i * 360f / n) * PI.toFloat() / 180f
                    drawCircle(
                        if (on) color.copy(alpha = alpha) else t.textDim.copy(alpha = 0.25f),
                        radius = stroke * 0.65f,
                        center = Offset(c.x + r * cos(a), c.y + r * sin(a)),
                    )
                }
            }
            t.panel == PanelStyle.BRACKETS -> {
                val n = 36
                for (i in 0 until n) {
                    val on = i < (n * frac).roundToInt()
                    val a = (start + i * 360f / n) * PI.toFloat() / 180f
                    val len = if (i % 9 == 0) 5.dp.toPx() else 3.dp.toPx()
                    drawLine(
                        if (on) color.copy(alpha = alpha) else t.textDim.copy(alpha = 0.2f),
                        Offset(c.x + (r - len / 2) * cos(a), c.y + (r - len / 2) * sin(a)),
                        Offset(c.x + (r + len / 2) * cos(a), c.y + (r + len / 2) * sin(a)),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }
            }
            else -> {
                drawArc(t.textDim.copy(alpha = 0.18f), 0f, 360f, false, tl, box, style = Stroke(stroke))
                if (t.glow) {
                    // A soft glow: wider, fainter strokes under the arc.
                    for (k in 3 downTo 1) {
                        drawArc(color.copy(alpha = 0.12f * alpha), start, sweep, false, tl, box, style = Stroke(stroke + k * 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                drawArc(
                    Brush.sweepGradient(listOf(color, t.accent2, color), c).takeIf { t.glow } ?: Brush.linearGradient(listOf(color, color)),
                    start, sweep, false, tl, box, alpha = alpha, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- edge panel

/** The slim handle on the screen edge: tap it or swipe in from it to open the panel. */
@Composable
fun EdgeHandleContent(right: Boolean, onOpen: () -> Unit) = OverlayTheme {
    EdgeHandle(right, onOpen)
}

@Composable
fun EdgeHandle(right: Boolean, onOpen: () -> Unit) {
    val t = LocalNolxTheme.current
    Box(
        Modifier
            .fillMaxSize()
            .systemGestureExclusion()
            .clickable(remember { MutableInteractionSource() }, null) { onOpen() }
            .pointerInput(right) {
                var dx = 0f
                detectHorizontalDragGestures(onDragStart = { dx = 0f }) { _, d ->
                    dx += d
                    if ((right && dx < -24.dp.toPx()) || (!right && dx > 24.dp.toPx())) {
                        dx = 0f
                        onOpen()
                    }
                }
            },
        contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .width(5.dp)
                .height(84.dp)
                .background(
                    Brush.verticalGradient(listOf(t.accent.copy(alpha = 0.85f), t.accent2.copy(alpha = 0.85f))),
                    RoundedCornerShape(50),
                ),
        )
    }
}

/** Which apps the panel shows: the chosen ones, else the most used, else sensible defaults. */
fun panelApps(cfg: OverlayConfig, all: List<AppEntry>, usage: Map<String, Int>, hidden: Set<String>, max: Int = 10): List<AppEntry> {
    val byKey = all.associateBy { it.key }
    val chosen = cfg.panelApps.mapNotNull { byKey[it] }
    if (chosen.isNotEmpty()) return chosen.take(max)
    val used = usage.entries.sortedByDescending { it.value }.mapNotNull { byKey[it.key] }.filter { it.key !in hidden }
    return (used + defaultApps(all.filter { it.key !in hidden }, max)).distinctBy { it.key }.take(max)
}

@Composable
fun EdgePanelContent(win: OverlayWindow, onClose: () -> Unit) = OverlayTheme {
    val app = NolxApp.instance
    val settings by app.settings.settings.collectAsState()
    val all by app.apps.apps.collectAsState()
    val usage by app.settings.usage.collectAsState()
    val ctx = LocalContext.current
    val apps = remember(settings.overlays.panelApps, all, usage, settings.hiddenApps) {
        panelApps(settings.overlays, all, usage, settings.hiddenApps)
    }
    EdgePanel(
        right = settings.overlays.panelRight,
        apps = apps,
        onApp = { a ->
            AppLauncher.launch(ctx, a)
            onClose()
        },
        onEdit = {
            try {
                ctx.startActivity(
                    Intent(ctx, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_ROUTE, "overlays")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
            } catch (_: Exception) {
            }
            onClose()
        },
        onClose = onClose,
    )
}

@Composable
fun EdgePanel(right: Boolean, apps: List<AppEntry>, onApp: (AppEntry) -> Unit, onEdit: () -> Unit, onClose: () -> Unit) {
    val t = LocalNolxTheme.current
    val slide = remember { Animatable(0f) }
    LaunchedEffect(Unit) { slide.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f * slide.value))
            .clickable(remember { MutableInteractionSource() }, null) { onClose() },
    ) {
        val cols = if (apps.size > 5) 2 else 1
        val cellW = 68.dp
        val panelW = cellW * cols + 20.dp
        val shift = with(LocalDensity.current) { ((1f - slide.value) * (panelW + 16.dp).toPx()).roundToInt() }
        Box(
            Modifier
                .align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 10.dp)
                .offset { androidx.compose.ui.unit.IntOffset(if (right) shift else -shift, 0) }
                .width(panelW)
                // Taps on the panel itself shouldn't close it.
                .clickable(remember { MutableInteractionSource() }, null) { },
        ) {
            NPanel(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp, horizontal = 10.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in apps.chunked(cols)) {
                        Row {
                            for (a in row) PanelApp(a, cellW) { onApp(a) }
                        }
                    }
                    if (apps.isEmpty()) {
                        Text("No apps", color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                    Box(
                        Modifier
                            .padding(top = 4.dp)
                            .size(34.dp)
                            .background(t.accent.copy(alpha = 0.16f), CircleShape)
                            .clickable { onEdit() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Edit, "Edit panel", tint = t.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelApp(app: AppEntry, width: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    val bmp = rememberAppIcon(app)
    val label = LocalLabels.current(app)
    Column(
        Modifier.width(width).clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bmp != null) Image(bmp, label, Modifier.size(46.dp))
        else Box(Modifier.size(46.dp).background(t.accent.copy(alpha = 0.2f), CircleShape))
        Text(
            if (t.uppercaseLabels) label.uppercase() else label,
            color = t.text, fontFamily = t.bodyFont, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp),
        )
    }
}

// ---------------------------------------------------------------- edge lighting

/** A glow runs once around the edges of the screen, following its rounded corners, then fades. */
@Composable
fun EdgeLightContent(onDone: () -> Unit) = OverlayTheme {
    val t = LocalNolxTheme.current
    val view = LocalView.current
    val density = LocalDensity.current
    val radius = remember(view) {
        val r = if (Build.VERSION.SDK_INT >= 31) {
            try { view.display?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius } catch (_: Exception) { null }
        } else null
        r?.toFloat() ?: with(density) { 40.dp.toPx() }
    }
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(2200, easing = LinearEasing))
        onDone()
    }
    EdgeLight(t, p.value, radius, Modifier.fillMaxSize())
}

@Composable
fun EdgeLight(t: NolxTheme, progress: Float, cornerPx: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawEdgeLight(t, progress, cornerPx) }
}

private fun DrawScope.drawEdgeLight(t: NolxTheme, progress: Float, cornerPx: Float) {
    // Fade in quickly, hold, fade out.
    val alpha = when {
        progress < 0.15f -> progress / 0.15f
        progress > 0.7f -> (1f - progress) / 0.3f
        else -> 1f
    }.coerceIn(0f, 1f)
    if (alpha <= 0f) return
    // Two bright heads with fading tails travel round the edge.
    val phase = progress * 1.5f
    val n = 48
    val colors = List(n + 1) { i ->
        val x = i / n.toFloat()
        var level = 0f
        for (head in floatArrayOf(0f, 0.5f)) {
            val d = ((phase + head - x) % 1f + 1f) % 1f
            level = maxOf(level, (1f - d / 0.38f).coerceAtLeast(0f))
        }
        androidx.compose.ui.graphics.lerp(t.accent2, t.accent, level).copy(alpha = 0.15f + 0.85f * level)
    }
    val brush = Brush.sweepGradient(colors, center)
    // Strokes are centred on the screen edge, so only their inner half shows.
    for ((k, a) in listOf(3 to 0.12f, 2 to 0.18f, 1 to 0.3f, 0 to 1f)) {
        drawRoundRect(
            brush = brush,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            alpha = alpha * a,
            style = Stroke(7.dp.toPx() + k * 9.dp.toPx()),
        )
    }
}
