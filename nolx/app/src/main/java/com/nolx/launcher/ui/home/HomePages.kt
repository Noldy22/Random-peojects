package com.nolx.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.Edition
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.components.AppIcon
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.drawer.AppLibrary
import com.nolx.launcher.ui.drawer.DrawerData
import com.nolx.launcher.ui.theme.LocalNolxTheme
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

sealed interface PageKind {
    data object Today : PageKind
    data object Main : PageKind
    data class Apps(val index: Int) : PageKind
    data object Library : PageKind
}

/** What blocks need to know about the paged home screen (the Search pill turns into page dots). */
@Stable
class HomePagesInfo(val pager: PagerState, val kinds: List<PageKind>) {
    /** Pages that get a dot: the main page and the app pages (like iOS, Today and App Library get none). */
    val dotPages: List<Int> = kinds.indices.filter { kinds[it] == PageKind.Main || kinds[it] is PageKind.Apps }
    val dotCount: Int get() = dotPages.size
    val activeDot: Int get() = dotPages.indexOf(pager.currentPage)
    var showDots by mutableStateOf(false)
}

val LocalHomePages = compositionLocalOf<HomePagesInfo?> { null }

@Composable
fun PageDotsRow(info: HomePagesInfo, small: Boolean = false) {
    val t = LocalNolxTheme.current
    val d = if (small) 6.dp else 7.dp
    Row(horizontalArrangement = Arrangement.spacedBy(if (small) 7.dp else 9.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until info.dotCount) {
            val active = i == info.activeDot
            Box(Modifier.size(d).clip(CircleShape).background(if (active) t.text else t.text.copy(alpha = 0.32f)))
        }
    }
}

private fun visible(b: HomeBlock) = b.enabled && (Edition.full || b.type != BlockType.MUSIC)

/**
 * Home screen as sideways pages: [Today] · Main · app pages… · [App Library].
 * Pinned blocks (dock, search pill) stay at the bottom of the main and app pages.
 */
@Composable
fun PagedHome(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    data: DrawerData,
    banners: @Composable () -> Unit,
) {
    val state = LocalLauncher.current
    val t = LocalNolxTheme.current
    val labels = LocalLabels.current
    val cfg = settings.pages
    val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
    // With a phone grid the page edges are the real phone's, so icons line up with its columns.
    val pad = grid?.edge ?: settings.homePaddingDp.dp

    val onHome = remember(settings.homeBlocks, apps) { homeAppKeys(settings.homeBlocks, apps) }
    val pageApps = remember(data, onHome, cfg.sort, cfg.removed, labels) {
        val pool = data.apps.filter { it.key !in onHome && it.key !in cfg.removed }
        when (cfg.sort) {
            "name" -> pool.sortedBy { labels(it).lowercase() }
            "recent" -> pool.sortedByDescending { it.installTime }
            else -> pool.sortedWith(compareByDescending<AppEntry> { data.usage[it.key] ?: 0 }.thenBy { labels(it).lowercase() })
        }
    }
    val perPage = cfg.columns * cfg.rows
    val appPageCount = min(cfg.appPages, ceil(pageApps.size / perPage.toFloat()).toInt())
    val kinds = remember(cfg.today, cfg.library, appPageCount) {
        buildList {
            if (cfg.today) add(PageKind.Today)
            add(PageKind.Main)
            repeat(appPageCount) { add(PageKind.Apps(it)) }
            if (cfg.library) add(PageKind.Library)
        }
    }
    val mainIndex = kinds.indexOf(PageKind.Main)
    val pager = rememberPagerState(initialPage = mainIndex) { kinds.size }
    val info = remember(pager, kinds) { HomePagesInfo(pager, kinds) }

    LaunchedEffect(pager.isScrollInProgress, info) {
        if (pager.isScrollInProgress) info.showDots = true else {
            delay(1100)
            info.showDots = false
        }
    }
    LaunchedEffect(state.homeTick) {
        if (state.homeTick > 0 && pager.currentPage != mainIndex) pager.animateScrollToPage(mainIndex)
    }

    val pinned = settings.homeBlocks.filter { it.pinned && visible(it) && !(it.type == BlockType.SPACER && it.heightDp == 0) }
    val body = settings.homeBlocks.filter { !it.pinned && visible(it) }
    val today = settings.todayBlocks.filter { visible(it) }

    // Tell the gesture detector what's on screen.
    val current = kinds.getOrNull(pager.currentPage)
    SideEffect {
        state.verticalLocked = current == PageKind.Library
        state.activeBlockIds = when (current) {
            PageKind.Main -> settings.homeBlocks.map { it.id }.toSet()
            PageKind.Today -> today.map { it.id }.toSet()
            else -> pinned.map { it.id }.toSet()
        }
    }

    val island = pinned.any { it.type == BlockType.SEARCH && it.style == "island" }
    val dotsRow = info.dotCount > 1 && when (cfg.indicator) {
        "dots" -> true
        "none" -> false
        else -> !island
    }
    var footerPx by remember { mutableIntStateOf(0) }
    val footer = with(LocalDensity.current) { footerPx.toDp() }
    val footerAlpha by remember(kinds) {
        derivedStateOf {
            val pos = pager.currentPage + pager.currentPageOffsetFraction
            val lo = floor(pos).toInt()
            val frac = pos - lo
            fun v(i: Int) = when (kinds.getOrNull(i)) {
                PageKind.Main, is PageKind.Apps -> 1f
                else -> 0f
            }
            (v(lo) * (1 - frac) + v(lo + 1) * frac).coerceIn(0f, 1f)
        }
    }

    CompositionLocalProvider(LocalHomePages provides info) {
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { kinds.getOrNull(it)?.toString() ?: "p$it" },
            ) { page ->
                when (val k = kinds.getOrNull(page)) {
                    PageKind.Today -> Box(Modifier.fillMaxSize().background(t.background.copy(alpha = 0.35f))) {
                        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = pad, vertical = 8.dp)) {
                            if (today.isEmpty()) {
                                Text(
                                    "Your Today page is empty.\nAdd widgets in Settings → Home pages → Today page.",
                                    color = t.textDim, fontFamily = t.bodyFont, fontSize = 14.sp, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                                )
                            } else {
                                BlockList(today, apps, settings)
                            }
                        }
                    }
                    PageKind.Main -> Column(
                        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = pad).padding(top = 8.dp, bottom = footer + 4.dp),
                    ) {
                        banners()
                        BlockList(body, apps, settings)
                    }
                    is PageKind.Apps -> {
                        val start = k.index * perPage
                        val slice = if (start < pageApps.size) pageApps.subList(start, min(pageApps.size, start + perPage)) else emptyList()
                        AppsPage(slice, cfg.columns, cfg.rows, settings.iconSize, cfg.showLabels,
                            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = if (grid != null) pad else (pad - 8.dp).coerceAtLeast(0.dp))
                                .padding(top = 14.dp, bottom = footer + 6.dp))
                    }
                    PageKind.Library -> Box(Modifier.fillMaxSize().background(t.background.copy(alpha = 0.35f))) {
                        AppLibrary(state, data, Modifier.windowInsetsPadding(WindowInsets.systemBars).padding(top = 10.dp))
                    }
                    null -> Unit
                }
            }

            if (footerAlpha > 0.01f || footerPx == 0) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .graphicsLayer { alpha = footerAlpha }
                        .onSizeChanged { footerPx = it.height }
                        .then(footerBottom(grid))
                        .padding(horizontal = pad),
                ) {
                    if (dotsRow) Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), contentAlignment = Alignment.Center) { PageDotsRow(info) }
                    BlockList(pinned, apps, settings)
                }
            }
        }
    }
}

@Composable
private fun AppsPage(slice: List<AppEntry>, cols: Int, rows: Int, iconSizeDp: Int, showLabels: Boolean, modifier: Modifier) {
    val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
    if (grid != null) {
        // Real phone spacing: rows a fixed distance apart from the top, like iOS and One UI.
        BoxWithConstraints(modifier.fillMaxSize()) {
            val pitch = if (grid.rowPitch * rows <= maxHeight) grid.rowPitch else maxHeight / rows
            Column(Modifier.fillMaxWidth()) {
                for (r in 0 until rows) {
                    Row(Modifier.height(pitch).fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        for (c in 0 until cols) {
                            val idx = r * cols + c
                            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                if (idx < slice.size) AppIcon(slice[idx], size = iconSizeDp.dp, showLabel = showLabels)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val rowH = maxHeight / rows
        val labelSpace = if (showLabels) 30.dp else 10.dp
        val icon = minOf(iconSizeDp.dp, rowH - labelSpace, maxWidth / cols - 14.dp).coerceAtLeast(28.dp)
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until rows) {
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (idx < slice.size) AppIcon(slice[idx], size = icon, showLabel = showLabels, labelSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Space under the dock. iPhone: the dock sits 3.3% of the screen width above the bottom edge
 * (over the gesture bar, as on iOS); with on-screen navigation buttons it stays above them.
 */
@Composable
private fun footerBottom(grid: com.nolx.launcher.ui.components.PhoneGridMetrics?): Modifier {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return if (grid != null && grid.hasDockPlatter && nav < 32.dp) {
        Modifier.padding(bottom = maxOf(grid.dockBottom, 10.dp))
    } else {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 8.dp)
    }
}
