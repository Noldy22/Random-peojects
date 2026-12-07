package com.nolx.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nolx.launcher.data.DesignStyles
import com.nolx.launcher.data.Edition
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.OverlayConfig
import com.nolx.launcher.nolx
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.NolxAccessibilityService
import com.nolx.launcher.system.SystemOverlays

/** Theme features that stay on screen in every app. */
@Composable
fun OverlaysScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    val o = settings.overlays
    fun upd(f: (OverlayConfig) -> OverlayConfig) = repo.update { it.copy(overlays = f(it.overlays)) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val canDraw = remember(tick) { SystemOverlays.canDrawOverlays(ctx) }
    val a11y = remember(tick) { NolxAccessibilityService.isRunning }
    val ready = canDraw || a11y
    val style = DesignStyles.byId(settings.styleId)

    SettingsScaffold("Show in other apps", nav.pop) {
        item {
            InfoText(
                "Keep your theme going after you leave the home screen. These float over every app, in your theme's colours" +
                    (style?.let { s -> DesignStyles.overlayNames(s).takeIf { it.isNotEmpty() }?.let { " (the ${s.name} style uses the ${it.joinToString(" and ")})" } } ?: "") + ".",
            )
        }
        item {
            StatusCard(
                Icons.Rounded.Layers, "Display over other apps", ready,
                if (a11y) "Drawn by NOLX gestures, above the status bar, so everything can be tapped."
                else "Lets NOLX draw these on top of other apps. Nothing on screen is read.",
                "Allow",
            ) { Actions.start(ctx, SystemOverlays.permissionIntent(ctx)) }
        }
        if (!ready) item {
            InfoText(
                "If the switch is greyed out (\"Restricted setting\"): open NOLX app info below, tap ⋮ (top right), " +
                    "tap \"Allow restricted settings\", then come back and tap Allow again. Android may also refuse during a phone call.",
            )
        }
        if (!ready) item { NavRow(Icons.Rounded.Info, "Open NOLX app info", null) { Actions.openAppInfoForSelf(ctx) } }

        section("Features")
        item {
            SwitchRow(
                "Dynamic Island",
                "The black pill around the camera, in every app: music, charging, low battery, silent mode, headphones, torch" +
                    if (a11y) "" else ". It opens by itself when something happens; the small pill sits under the status bar, so a tap there pulls down notifications",
                o.island,
            ) { on -> upd { it.copy(island = on) }; if (on) repo.update { it.copy(dynamicIsland = true) } }
        }
        item {
            SwitchRow("Camera ring", "A battery ring around the front camera, styled for your theme. Spins while charging, turns red when low", o.ring) { on -> upd { it.copy(ring = on) } }
        }
        item {
            SwitchRow("Edge panel", "A slim handle on the side of the screen. Tap it or swipe in to get your favourite apps anywhere", o.edgePanel) { on -> upd { it.copy(edgePanel = on) } }
        }
        item {
            SwitchRow("Edge lighting", "The screen edges glow in your theme colours", o.edgeLighting) { on -> upd { it.copy(edgeLighting = on) } }
        }

        if (o.edgePanel) {
            section("Edge panel")
            item { ChipsRow("Side", listOf("right" to "Right", "left" to "Left"), if (o.panelRight) "right" else "left") { v -> upd { it.copy(panelRight = v == "right") } } }
            item {
                SliderRow("Handle height", o.panelY, 0.05f..0.85f, label = { "${(it * 100).toInt()}%" }) { v -> upd { it.copy(panelY = v) } }
            }
            item {
                NavRow(Icons.Rounded.Apps, "Panel apps", if (o.panelApps.isEmpty()) "Your most used apps" else "${o.panelApps.size} chosen") { nav.push("pick_apps:edge_panel") }
            }
        }
        if (o.edgeLighting) {
            section("Edge lighting")
            item { SwitchRow("When you plug in", null, o.lightOnCharge) { on -> upd { it.copy(lightOnCharge = on) } } }
            if (Edition.full) {
                item { SwitchRow("When a notification arrives", "Needs notification access", o.lightOnNotification) { on -> upd { it.copy(lightOnNotification = on) } } }
            } else {
                item { InfoText("Glowing for new notifications needs notification access, which is in the NOLX Full edition.") }
            }
            if (ready) item { NavRow(Icons.Rounded.Lightbulb, "Try it now", null) { SystemOverlays.flash(ctx) } }
        }

        section("When to hide")
        item {
            SwitchRow("Hide in full-screen apps", "Videos, games and photos. Always hidden in landscape", o.hideInFullscreen) { on -> upd { it.copy(hideInFullscreen = on) } }
        }
        if (Edition.full && !a11y) item {
            InfoText("Tip: with NOLX gestures (accessibility) turned on, these are drawn above the status bar, so the small island can be tapped too.")
        }
    }
}

/** Opens the permission screen if overlays are wanted but can't be drawn yet. */
fun needsOverlayPermission(ctx: android.content.Context, s: LauncherSettings): Boolean = s.overlays.any && !SystemOverlays.available(ctx)
