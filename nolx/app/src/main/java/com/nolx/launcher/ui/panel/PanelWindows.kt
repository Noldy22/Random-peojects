package com.nolx.launcher.ui.panel

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.nolx.launcher.data.ControlPanelStyles
import com.nolx.launcher.system.OverlayWindow
import com.nolx.launcher.system.SystemOverlays
import kotlin.math.abs

/**
 * An invisible strip over part of the status bar, in other apps. Swiping down on it opens NOLX's
 * panel: controls near the top-right corner, notifications anywhere else, like the real phones.
 * It steps aside while an app is full screen, so videos and games keep their own top-edge swipe.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PanelStripContent(win: OverlayWindow, xStart: Int, screenWidth: Int, style: String) {
    val bars = WindowInsets.areStatusBarsVisible
    LaunchedEffect(bars) { win.setTouchable(bars) }
    Box(
        Modifier.fillMaxSize().pointerInput(xStart, style) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val slop = 8.dp.toPx()
                var opened = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    val d = ch.position - down.position
                    if (!opened && d.y > slop && d.y > abs(d.x)) {
                        opened = true
                        val x = xStart + down.position.x
                        val controls = x >= screenWidth * (1f - ControlPanelStyles.controlsZone(style))
                        SystemOverlays.openControlPanel(if (controls) PanelPage.CONTROLS else PanelPage.NOTIFICATIONS)
                    }
                    ch.consume()
                }
            }
        },
    )
}
