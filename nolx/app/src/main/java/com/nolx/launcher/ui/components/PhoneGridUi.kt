package com.nolx.launcher.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.IconShapes
import com.nolx.launcher.data.PhoneGrid
import com.nolx.launcher.data.PhoneShapes

/** A real phone's measured home-screen geometry, worked out for this screen. */
@Stable
class PhoneGridMetrics(val grid: PhoneGrid, val widthDp: Float, val iconSizeDp: Int) {
    private fun w(f: Float): Dp = (f * widthDp).dp
    val edge: Dp get() = w(grid.edge)
    val rowPitch: Dp get() = w(grid.rowPitch)
    val label: TextUnit get() = grid.labelSp.sp
    val labelGap: Dp get() = grid.labelGapDp.dp
    val hasDockPlatter: Boolean get() = grid.dockHeight > 0f
    val dockSide: Dp get() = w(grid.dockSide)
    val dockHeight: Dp get() = w(grid.dockHeight)
    val dockRadius: Dp get() = w(grid.dockRadius)
    val dockPitch: Dp get() = w(grid.dockPitch)
    val dockBottom: Dp get() = w(grid.dockBottom)
    val widgetSide: Dp get() = w(grid.widgetSide)
    val widgetGap: Dp get() = w(grid.widgetGap)
    val widgetRadius: Dp get() = w(grid.widgetRadius)
}

/** Set when the home screen copies a real phone's proportions (iPhone or Galaxy style). */
val LocalPhoneGrid = staticCompositionLocalOf<PhoneGridMetrics?> { null }

/** Apple's continuous-corner rounded rectangle (smoother than a plain rounded corner). */
class ContinuousShape(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = android.graphics.Path()
        PhoneShapes.continuous(p, 0f, 0f, size.width, size.height, with(density) { radius.toPx() })
        return Outline.Generic(p.asComposePath())
    }

    override fun equals(other: Any?) = other is ContinuousShape && other.radius == radius
    override fun hashCode() = radius.hashCode()
}

/** One of the app icon outlines (see [IconShapes]), stretched to the size it's drawn at. */
class IconOutline(private val id: String) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = minOf(size.width, size.height)
        val p = IconShapes.path(if (id == "system") "squircle" else id, s)
        return Outline.Generic(p.asComposePath())
    }

    override fun equals(other: Any?) = other is IconOutline && other.id == id
    override fun hashCode() = id.hashCode()
}

/** Lets content reach [extra] past its parent's padding on both sides (e.g. a dock wider than the grid). */
fun Modifier.bleed(extra: Dp): Modifier = layout { measurable, constraints ->
    val add = extra.roundToPx()
    if (!constraints.hasBoundedWidth || add <= 0) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.place(0, 0) }
    }
    val wide = constraints.maxWidth + add * 2
    val p = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth + add * 2, wide), maxWidth = wide))
    layout(constraints.maxWidth, p.height) { p.place(-add, 0) }
}
