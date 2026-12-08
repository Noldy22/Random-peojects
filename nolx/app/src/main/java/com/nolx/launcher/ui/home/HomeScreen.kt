package com.nolx.launcher.ui.home

import com.nolx.launcher.data.Edition
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.GestureConfig
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.system.AppLauncher
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.drawer.AppDrawer
import com.nolx.launcher.ui.drawer.CategoryFolder
import com.nolx.launcher.ui.drawer.DrawerData
import com.nolx.launcher.ui.theme.LocalNolxTheme
import kotlin.math.abs

private sealed interface Phase {
    data object Up : Phase
    data object Moved : Phase
    data object Cancel : Phase
}

/**
 * One gesture detector for the whole home screen: swipes, double-tap, long-press,
 * and dragging the drawer open with your finger.
 */
private fun Modifier.homeGestures(
    state: LauncherState,
    gestures: GestureConfig,
    pagesMode: Boolean,
    onLongPress: (Offset) -> Unit,
): Modifier = pointerInput(gestures, pagesMode) {
    val slop = viewConfiguration.touchSlop
    val longPressMs = viewConfiguration.longPressTimeoutMillis
    val doubleTapMs = viewConfiguration.doubleTapTimeoutMillis
    val minSwipe = 56.dp.toPx()
    var lastTapTime = 0L
    var lastTapPos = Offset.Zero

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (state.drawerNow > 0.02f) return@awaitEachGesture
        val start = down.position
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var last: PointerInputChange = down

        val phase: Phase? = withTimeoutOrNull(longPressMs) {
            while (true) {
                val ev = awaitPointerEvent()
                if (ev.changes.size > 1) return@withTimeoutOrNull Phase.Cancel
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull Phase.Cancel
                tracker.addPosition(ch.uptimeMillis, ch.position)
                last = ch
                if (!ch.pressed) return@withTimeoutOrNull Phase.Up
                if ((ch.position - start).getDistance() > slop) return@withTimeoutOrNull Phase.Moved
            }
            @Suppress("UNREACHABLE_CODE") Phase.Cancel
        }

        when (phase) {
            null -> {
                // Long press, unless an icon already handled it.
                val onIcon = state.iconBounds.values.any { it.contains(start) }
                if (!onIcon && state.childLongPressAt < down.uptimeMillis) onLongPress(start)
                do {
                    val ev = awaitPointerEvent()
                    ev.changes.forEach { it.consume() }
                } while (ev.changes.any { it.pressed })
            }
            Phase.Up -> {
                if (last.isConsumed) {
                    lastTapTime = 0L
                } else if (last.uptimeMillis - lastTapTime < doubleTapMs && (start - lastTapPos).getDistance() < 100.dp.toPx()) {
                    lastTapTime = 0L
                    state.runAction(gestures.doubleTap)
                } else {
                    lastTapTime = last.uptimeMillis
                    lastTapPos = start
                }
            }
            Phase.Moved -> {
                val d = last.position - start
                val vertical = abs(d.y) > abs(d.x)
                if (pagesMode && (!vertical || state.verticalLocked)) {
                    // Sideways swipes turn pages; a scrolling page (App Library) keeps vertical swipes.
                    do {
                        val ev = awaitPointerEvent()
                    } while (ev.changes.any { it.pressed })
                } else if (vertical && d.y < 0 && gestures.swipeUp == "drawer") {
                    // Finger-following drawer.
                    val h = size.height.toFloat()
                    var p = (state.drawerNow - d.y / h).coerceIn(0f, 1f)
                    state.setDrawer(p)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(ch.uptimeMillis, ch.position)
                        if (!ch.pressed) break
                        p = (p - ch.positionChange().y / h).coerceIn(0f, 1f)
                        state.setDrawer(p)
                        ch.consume()
                    }
                    state.settleDrawer(tracker.calculateVelocity().y)
                } else {
                    var end = last
                    while (end.pressed) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(ch.uptimeMillis, ch.position)
                        end = ch
                    }
                    val total = end.position - start
                    val v = tracker.calculateVelocity()
                    val vert = abs(total.y) > abs(total.x)
                    val dist = if (vert) abs(total.y) else abs(total.x)
                    val vel = if (vert) abs(v.y) else abs(v.x)
                    if (dist > minSwipe || (dist > slop * 2 && vel > 900f)) {
                        if (vert && total.y > 0) {
                            state.swipeDown(gestures.swipeDown, start.x / size.width.coerceAtLeast(1))
                        } else {
                            val action = if (vert) gestures.swipeUp else if (total.x < 0) gestures.swipeLeft else gestures.swipeRight
                            state.runAction(action)
                        }
                    }
                }
            }
            Phase.Cancel -> Unit
        }
    }
}

@Composable
fun HomeScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    drawerData: DrawerData,
    isDefault: Boolean,
    showSafeModeNote: Boolean,
) {
    val state = LocalLauncher.current
    val t = LocalNolxTheme.current
    val progress = state.drawer.value

    // Back on the bare home screen does nothing (registered first = lowest priority).
    BackHandler(enabled = true) { }
    BackHandler(enabled = progress > 0f || state.menuApp != null || state.homeMenu || state.blockMenu != null || state.openFolder != null) {
        when {
            state.menuApp != null -> state.menuApp = null
            state.homeMenu -> state.homeMenu = false
            state.blockMenu != null -> state.blockMenu = null
            state.openFolder != null -> state.openFolder = null
            else -> state.closeDrawer()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        // Wallpaper dimming and background effect
        Box(Modifier.fillMaxSize().background(t.background.copy(alpha = settings.wallpaperDim)))
        val effect = if (settings.bgEffect == "theme") t.defaultEffect else settings.bgEffect
        if (effect != "none") Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - progress }) { BackgroundEffect(effect, t) }

        // Home content
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f - progress
                    val s = 1f - 0.06f * progress
                    scaleX = s; scaleY = s
                }
                .homeGestures(state, settings.gestures, settings.pages.enabled) { pos ->
                    state.haptic(android.view.HapticFeedbackConstants.LONG_PRESS)
                    val active = if (settings.pages.enabled) state.activeBlockIds else null
                    val hit = state.blockBounds.entries.firstOrNull { (id, r) -> r.contains(pos) && (active == null || id in active) }?.key
                    val block = hit?.let { BlockOps.find(settings, it) }?.takeIf { it.type != BlockType.SPACER }
                    if (block != null) state.blockMenu = block else state.homeMenu = true
                },
        ) {
            val banners: @Composable () -> Unit = {
                if (!isDefault) DefaultBanner()
                if (showSafeModeNote) SafeModeBanner()
            }
            if (settings.pages.enabled) {
                PagedHome(settings, apps, drawerData, banners)
            } else {
                Column(
                    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = com.nolx.launcher.ui.components.LocalPhoneGrid.current?.edge ?: settings.homePaddingDp.dp, vertical = 8.dp),
                ) {
                    banners()
                    BlockList(settings.homeBlocks.filter { it.enabled && (Edition.full || it.type != BlockType.MUSIC) }, apps, settings)
                }
            }
        }

        // App Library groups open as a pop-up over the home screen.
        val folder = state.openFolder
        if (folder != null && progress < 0.01f) {
            CategoryFolder(state, folder, drawerData, settings.iconSize.dp, true)
        }

        // App drawer
        if (progress > 0.001f) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationY = (1f - progress) * heightPx * 0.85f
                    alpha = progress.coerceIn(0f, 1f)
                },
            ) {
                AppDrawer(state, settings.drawer, drawerData, settings.iconSize, heightPx)
            }
        }

        if (settings.dynamicIsland && !com.nolx.launcher.system.SystemOverlays.islandActive) DynamicIsland(settings, apps)

        AppMenuOverlay(state, settings, apps)
        HomeMenuOverlay(state)
        BlockMenuOverlay(state)
        RenameDialog(state, settings)
        CategoryDialog(state, settings)
    }
}

/** Blocks stacked top to bottom; flexible spacers share the free height. */
@Composable
fun ColumnScope.BlockList(blocks: List<HomeBlock>, apps: List<AppEntry>, settings: LauncherSettings) {
    val state = LocalLauncher.current
    for (b in blocks) {
        if (b.type == BlockType.SPACER && b.heightDp == 0) {
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .onGloballyPositioned { state.blockBounds[b.id] = it.boundsInRoot() },
                contentAlignment = Alignment.Center,
            ) { SpacerLine(b) }
        } else {
            Box(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { state.blockBounds[b.id] = it.boundsInRoot() }
                    .then(if (b.type == BlockType.SPACER) Modifier.height(b.heightDp.dp) else Modifier),
                contentAlignment = when (b.align) {
                    com.nolx.launcher.data.Align.START -> Alignment.TopStart
                    com.nolx.launcher.data.Align.CENTER -> Alignment.TopCenter
                    com.nolx.launcher.data.Align.END -> Alignment.TopEnd
                },
            ) {
                BlockContent(b, apps, settings)
            }
        }
    }
}

@Composable
private fun BlockContent(b: HomeBlock, apps: List<AppEntry>, settings: LauncherSettings) {
    val iconSize = settings.iconSize.dp
    when (b.type) {
        BlockType.CLOCK -> ClockBlock(b)
        BlockType.DATE -> DateBlock(b)
        BlockType.GREETING -> GreetingBlock(b)
        BlockType.SEARCH -> SearchBlock(b)
        BlockType.STATS -> StatsBlock(b)
        BlockType.MUSIC -> MusicBlock(b)
        BlockType.FAVORITES -> {
            val dockKeys = remember(settings.homeBlocks, apps) {
                settings.homeBlocks.filter { it.type == BlockType.DOCK && it.enabled }.flatMap { d ->
                    if (d.apps.isEmpty()) defaultApps(apps, d.columns).map { it.key } else d.apps
                }.toSet()
            }
            FavoritesBlock(b, apps, iconSize, dockKeys)
        }
        BlockType.QUICK_ACTIONS -> QuickActionsBlock(b)
        BlockType.NOTE -> NoteBlock(b)
        BlockType.WIDGET -> WidgetBlock(b)
        BlockType.DOCK -> DockBlock(b, apps, iconSize)
        BlockType.SPACER -> SpacerLine(b)
    }
}

@Composable
private fun DefaultBanner() {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    var dismissed by remember { mutableStateOf(false) }
    if (dismissed) return
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
            .background(t.accent.copy(alpha = 0.18f))
            .clickable {
                try {
                    (ctx as? android.app.Activity)?.startActivityForResult(AppLauncher.defaultLauncherIntent(ctx), 41)
                } catch (_: Exception) {
                }
                dismissed = true
            }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Home, null, tint = t.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Make NOLX your home screen", color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp)
            Text("Tap here, then pick NOLX", color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SafeModeBanner() {
    val t = LocalNolxTheme.current
    var dismissed by remember { mutableStateOf(false) }
    if (dismissed) return
    Text(
        "NOLX crashed twice, so your layout was reset to stay safe. You can restore it in Settings → Backup. (Tap to hide)",
        color = t.text, fontFamily = t.bodyFont, fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
            .background(Color(0x55FF4D4D)).clickable { dismissed = true }.padding(14.dp),
    )
}

@Composable
fun ProvideLauncherLocals(state: LauncherState, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLauncher provides state, content = content)
}
