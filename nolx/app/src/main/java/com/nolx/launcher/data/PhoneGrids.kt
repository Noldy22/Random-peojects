package com.nolx.launcher.data

import android.graphics.Path
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Exact outlines of real phones' app icons, measured from the phones' own images.
 *
 * iPhone: Apple's "continuous corner" rounded square (curvature changes smoothly, unlike a plain
 * rounded rectangle). Fitted to Apple's iOS 18 / iOS 26 outlines with under 0.05% error:
 * the corner radius is 22.5% of the width on iOS 18 and 26.2% on iOS 26 (rounder).
 *
 * Galaxy: Samsung One UI's squircle is a superellipse |x|^n + |y|^n = 1 with n = 2.71,
 * fitted to the icons in Samsung's own One UI design guide (0.5% error, same on every icon).
 */
object PhoneShapes {
    const val IOS26_RADIUS = 0.262f
    const val IOS18_RADIUS = 0.2246f
    const val ONEUI_EXPONENT = 2.71

    // Apple's continuous corner, as distances from the corner in units of the radius
    // (the curve starts 1.528 radii away from the corner along each edge).
    private const val A = 1.52866483f
    private const val B = 1.08849323f
    private const val C = 0.86840689f
    private const val D = 0.63149399f
    private const val E = 0.07491100f
    private const val F = 0.37282392f
    private const val G = 0.16905899f

    /** Adds Apple's continuous-corner rounded rectangle to [p]. */
    fun continuous(p: Path, left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f) return
        val r = min(radius, min(w, h) / 2f / A).coerceAtLeast(0f)
        // corner point, then the axis along the edge we arrive on, then the axis along the edge we leave on
        val corners = arrayOf(
            floatArrayOf(right, top, -1f, 0f, 0f, 1f),
            floatArrayOf(right, bottom, 0f, -1f, -1f, 0f),
            floatArrayOf(left, bottom, 1f, 0f, 0f, -1f),
            floatArrayOf(left, top, 0f, 1f, 1f, 0f),
        )
        fun x(k: FloatArray, u: Float, v: Float) = k[0] + (u * k[2] + v * k[4]) * r
        fun y(k: FloatArray, u: Float, v: Float) = k[1] + (u * k[3] + v * k[5]) * r
        p.moveTo(left + A * r, top)
        for (k in corners) {
            p.lineTo(x(k, A, 0f), y(k, A, 0f))
            p.cubicTo(x(k, B, 0f), y(k, B, 0f), x(k, C, 0f), y(k, C, 0f), x(k, D, E), y(k, D, E))
            p.cubicTo(x(k, F, G), y(k, F, G), x(k, G, F), y(k, G, F), x(k, E, D), y(k, E, D))
            p.cubicTo(x(k, 0f, C), y(k, 0f, C), x(k, 0f, B), y(k, 0f, B), x(k, 0f, A), y(k, 0f, A))
        }
        p.close()
    }

    /** Adds a superellipse filling the square [0, size] to [p]. */
    fun superellipse(p: Path, size: Float, n: Double, steps: Int = 180) {
        val c = size / 2f
        for (i in 0..steps) {
            val t = 2 * Math.PI * i / steps
            val ct = cos(t)
            val st = sin(t)
            val x = c + c * (abs(ct).pow(2.0 / n) * sign(ct)).toFloat()
            val y = c + c * (abs(st).pow(2.0 / n) * sign(st)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }
}

/**
 * A real phone's home screen, measured from screenshots and kept as fractions of the screen width,
 * so it looks the same on any screen.
 */
data class PhoneGrid(
    val id: String,
    /** Visible icon width. */
    val icon: Float,
    /** Where the 4 columns of cells start (cells are equal and icons centred in them). */
    val edge: Float,
    /** Distance from one row of icons to the next. */
    val rowPitch: Float,
    val labelSp: Float,
    /** Space between the bottom of the icon and its name, in dp. */
    val labelGapDp: Float,
    /** Dock platter: inset from the screen sides, height, corner radius; height 0 = no platter. */
    val dockSide: Float,
    val dockHeight: Float = 0f,
    val dockRadius: Float = 0f,
    /** Dock icons: distance from one to the next (0 = spread out evenly). */
    val dockPitch: Float = 0f,
    /** Gap below the dock to the screen bottom (0 = default spacing). */
    val dockBottom: Float = 0f,
    /** Small widgets: side inset of the widget row, gap between widgets, corner radius. */
    val widgetSide: Float = 0f,
    val widgetGap: Float = 0f,
    val widgetRadius: Float = 0f,
)

object PhoneGrids {
    /**
     * iPhone on iOS 26, measured on a 402 pt-wide iPhone 16 Pro: 64 pt icons, 93 pt column pitch,
     * 101 pt row pitch, 166 pt small widgets, and a 112 pt glass dock platter 11 pt from the sides.
     */
    val iphone = PhoneGrid(
        id = "iphone", icon = 0.159f, edge = 0.038f, rowPitch = 0.252f, labelSp = 12f, labelGapDp = 5f,
        dockSide = 0.028f, dockHeight = 0.278f, dockRadius = 0.096f, dockPitch = 0.22f, dockBottom = 0.033f,
        widgetSide = 0.062f, widgetGap = 0.053f, widgetRadius = 0.075f,
    )

    /**
     * Samsung One UI (8.5 / 9): icons 16% of the width, 4 columns, rows 26% apart, small names
     * right under the icons, and a dock with no background whose icons spread across the width.
     */
    val galaxy = PhoneGrid(
        id = "galaxy", icon = 0.160f, edge = 0.0367f, rowPitch = 0.260f, labelSp = 11.5f, labelGapDp = 2.5f,
        dockSide = 0.035f,
    )

    val all = listOf("" to "Off", "iphone" to "iPhone", "galaxy" to "Galaxy")

    fun of(id: String): PhoneGrid? = when (id) {
        "iphone" -> iphone
        "galaxy" -> galaxy
        else -> null
    }

    /** Icons are drawn with a 4% clear margin on each side; this is the size that shows the measured icon. */
    fun iconSizeDp(grid: PhoneGrid, screenWidthDp: Float): Int = (grid.icon * screenWidthDp / 0.92f).roundToInt().coerceIn(40, 120)

    /** The icon size actually used: measured from the phone when a phone grid is on, else the user's choice. */
    fun effectiveIconSize(s: LauncherSettings, screenWidthDp: Float): Int =
        of(s.phoneGrid)?.let { iconSizeDp(it, screenWidthDp) } ?: s.iconSize
}
