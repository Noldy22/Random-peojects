package com.nolx.launcher.ui.components

import android.graphics.Paint as FPaint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.IconRepository
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.NolxTheme
import com.nolx.launcher.ui.theme.PanelStyle
import com.nolx.launcher.ui.theme.opaqueSurface

val LocalIcons = compositionLocalOf<IconRepository?> { null }
val LocalIconGeneration = compositionLocalOf { 0 }
val LocalBadges = compositionLocalOf<Map<String, Int>> { emptyMap() }
val LocalLabels = compositionLocalOf<(AppEntry) -> String> { { it.label } }

fun NolxTheme.panelShape(): Shape = when (panel) {
    PanelStyle.NEON -> if (id == "neon") CutCornerShape(topStart = corner * 2.5f, bottomEnd = corner * 2.5f) else RoundedCornerShape(corner)
    PanelStyle.BRACKETS -> RoundedCornerShape(0.dp)
    else -> RoundedCornerShape(corner)
}

/** Soft coloured glow behind a shape (used by the neon themes). */
fun Modifier.glow(color: Color, shape: Shape, radius: Dp = 14.dp, alpha: Float = 0.55f): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    drawIntoCanvas { c ->
        val p = FPaint(FPaint.ANTI_ALIAS_FLAG).apply {
            style = FPaint.Style.STROKE
            strokeWidth = 2.dp.toPx()
            this.color = color.copy(alpha = alpha).toArgb()
            setShadowLayer(radius.toPx(), 0f, 0f, color.copy(alpha = alpha).toArgb())
        }
        c.nativeCanvas.drawPath(path.asAndroidPath(), p)
    }
}

private fun Modifier.brackets(color: Color, len: Dp = 14.dp): Modifier = drawWithContent {
    drawContent()
    val l = len.toPx()
    val w = 2.dp.toPx()
    val s = Stroke(width = w, cap = StrokeCap.Square)
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        val p = Path().apply { moveTo(x + dx * l, y); lineTo(x, y); lineTo(x, y + dy * l) }
        drawPath(p, color, style = s)
    }
    val h = w / 2
    corner(h, h, 1f, 1f)
    corner(size.width - h, h, -1f, 1f)
    corner(h, size.height - h, 1f, -1f)
    corner(size.width - h, size.height - h, -1f, -1f)
}

/** Translucent "frosted" fill for iPhone-style docks and pills. */
fun frostColor(t: NolxTheme): Color = if (t.isLight) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.17f)

/** Outline made of round dots, for the dot-matrix theme. */
fun Modifier.dottedBorder(color: Color, shape: Shape, dot: Dp = 2.dp, gap: Dp = 5.dp): Modifier = drawWithContent {
    drawContent()
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    drawPath(
        path, color,
        style = Stroke(
            width = dot.toPx(), cap = StrokeCap.Round,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(0.01f, gap.toPx())),
        ),
    )
}

/** A themed container. Looks different in each theme. */
@Composable
fun NPanel(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val t = LocalNolxTheme.current
    if (!enabled || t.panel == PanelStyle.NONE) {
        Box(modifier.padding(if (enabled) padding else PaddingValues(0.dp)), content = content)
        return
    }
    val shape = t.panelShape()
    val m = when (t.panel) {
        PanelStyle.SOLID -> modifier.background(t.surface.copy(alpha = 0.92f), shape)
        PanelStyle.GLASS -> modifier
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.08f))), shape)
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f))), shape)
        PanelStyle.NEON -> modifier
            .glow(t.accent, shape, alpha = 0.35f)
            .background(t.surface.copy(alpha = 0.78f), shape)
            .border(1.dp, Brush.linearGradient(listOf(t.accent.copy(alpha = 0.9f), t.accent2.copy(alpha = 0.6f))), shape)
        PanelStyle.BRACKETS -> modifier
            .background(Color.Black.copy(alpha = 0.45f), shape)
            .border(1.dp, t.accent.copy(alpha = 0.18f), shape)
            .brackets(t.accent)
        PanelStyle.FROST -> modifier
            .background(if (t.isLight) Color.White.copy(alpha = 0.55f) else Color(0xFF2C2C2E).copy(alpha = 0.55f), shape)
            .border(0.5.dp, Color.White.copy(alpha = if (t.isLight) 0.6f else 0.14f), shape)
        PanelStyle.DOTTED -> modifier
            .background(t.surface.copy(alpha = 0.82f), shape)
            .dottedBorder(t.textDim.copy(alpha = 0.7f), shape)
        PanelStyle.NONE -> modifier
    }
    Box(m.padding(padding), content = content)
}

fun NolxTheme.glowShadow(color: Color = accent, blur: Float = 28f): Shadow? =
    if (glow) Shadow(color.copy(alpha = 0.85f), Offset.Zero, blur) else null

@Composable
fun NLabel(text: String, modifier: Modifier = Modifier, color: Color? = null, size: TextUnit = 12.sp) {
    val t = LocalNolxTheme.current
    Text(
        text = if (t.uppercaseLabels) text.uppercase() else text,
        modifier = modifier,
        color = color ?: t.textDim,
        fontFamily = t.bodyFont,
        fontSize = size,
        letterSpacing = if (t.uppercaseLabels) 1.5.sp else 0.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun rememberAppIcon(app: AppEntry): androidx.compose.ui.graphics.ImageBitmap? {
    val icons = LocalIcons.current ?: return null
    val gen = LocalIconGeneration.current
    val bmp by produceState(initialValue = icons.peek(app), app.key, gen) {
        value = icons.get(app)
    }
    return bmp
}

/** One app: icon, optional label, badge, tap to open, long-press for the app menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIcon(
    app: AppEntry,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    showLabel: Boolean = true,
    labelColor: Color? = null,
    labelSize: TextUnit = 12.sp,
) {
    val state = LocalLauncher.current
    val t = LocalNolxTheme.current
    val badge = LocalBadges.current[app.packageName] ?: 0
    val label = LocalLabels.current(app)
    val bmp = rememberAppIcon(app)
    val bounds = remember { arrayOfNulls<Rect>(1) }
    val token = remember { Any() }
    androidx.compose.runtime.DisposableEffect(token) {
        onDispose { state.iconBounds.remove(token) }
    }
    Column(
        modifier
            .onGloballyPositioned {
                val r = it.boundsInWindow()
                bounds[0] = r
                state.iconBounds[token] = r
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    val b = bounds[0]
                    state.launch(app, b?.let { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) })
                },
                onLongClick = {
                    state.markChildLongPress()
                    state.haptic(android.view.HapticFeedbackConstants.LONG_PRESS)
                    state.menuApp = app
                },
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size)) {
            if (bmp != null) {
                Image(bmp, contentDescription = label, modifier = Modifier.size(size))
            } else {
                Box(Modifier.size(size).padding(size * 0.08f).background(t.opaqueSurface().copy(alpha = 0.5f), CircleShape))
            }
            if (badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(if (badge > 9) 20.dp else 17.dp)
                        .background(t.accent2, CircleShape)
                        .border(1.5.dp, t.background, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (badge > 99) "99" else badge.toString(),
                        color = if (t.accent2.luminanceApprox() > 0.6f) Color.Black else Color.White,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold, style = TextStyle(textAlign = TextAlign.Center),
                    )
                }
            }
        }
        if (showLabel) {
            val grid = LocalPhoneGrid.current
            Spacer(Modifier.height(grid?.labelGap ?: 5.dp))
            Text(
                text = if (t.uppercaseLabels) label.uppercase() else label,
                color = labelColor ?: t.text,
                fontFamily = t.bodyFont,
                fontSize = grid?.label ?: labelSize,
                letterSpacing = if (t.uppercaseLabels) 0.6.sp else 0.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = size + 26.dp),
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = if (t.isLight) 0f else 0.6f), Offset(0f, 1f), 4f)),
            )
        }
    }
}

fun Color.luminanceApprox(): Float = red * 0.3f + green * 0.59f + blue * 0.11f

fun actionIcon(id: String): ImageVector = when {
    id.startsWith("app:") -> Icons.Rounded.Apps
    else -> when (id) {
        "drawer" -> Icons.Rounded.Apps
        "search" -> Icons.Rounded.Search
        "notifications" -> Icons.Rounded.Notifications
        "quick_settings" -> Icons.Rounded.Tune
        "lock" -> Icons.Rounded.Lock
        "recents" -> Icons.Rounded.ViewCarousel
        "screenshot" -> Icons.Rounded.Screenshot
        "power" -> Icons.Rounded.PowerSettingsNew
        "flashlight" -> Icons.Rounded.FlashlightOn
        "camera" -> Icons.Rounded.PhotoCamera
        "assistant" -> Icons.Rounded.Mic
        "dialer" -> Icons.Rounded.Call
        "alarm" -> Icons.Rounded.Alarm
        "wifi" -> Icons.Rounded.Wifi
        "bluetooth" -> Icons.Rounded.Bluetooth
        "volume" -> Icons.Rounded.VolumeUp
        "settings_system" -> Icons.Rounded.Settings
        "settings_launcher" -> Icons.Rounded.DashboardCustomize
        "edit_home" -> Icons.Rounded.Edit
        "wallpaper" -> Icons.Rounded.Wallpaper
        else -> Icons.Rounded.Block
    }
}
