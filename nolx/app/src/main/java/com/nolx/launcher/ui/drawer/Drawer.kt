package com.nolx.launcher.ui.drawer

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.AppSearch
import com.nolx.launcher.data.Calc
import com.nolx.launcher.data.Categories
import com.nolx.launcher.data.DrawerConfig
import com.nolx.launcher.system.Actions
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.LocalLauncher
import com.nolx.launcher.ui.components.AppIcon
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.components.NLabel
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.opaqueSurface
import com.nolx.launcher.ui.components.panelShape
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class DrawerData(
    val apps: List<AppEntry>,
    val hidden: List<AppEntry>,
    val suggestions: List<AppEntry>,
    val categoryOf: (AppEntry) -> String,
    val usage: Map<String, Int> = emptyMap(),
)

private fun Modifier.pullDownToClose(state: LauncherState, heightPx: () -> Float): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        var started = false
        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            if (over > 0) {
                change.consume()
                started = true
            }
        }
        if (drag != null && started) {
            var p = state.drawerNow
            tracker.addPosition(drag.uptimeMillis, drag.position)
            verticalDrag(drag.id) { ch ->
                tracker.addPosition(ch.uptimeMillis, ch.position)
                val dy = ch.position.y - ch.previousPosition.y
                p = (p - dy / heightPx()).coerceIn(0f, 1f)
                state.setDrawer(p)
                ch.consume()
            }
            state.settleDrawer(tracker.calculateVelocity().y)
        }
    }
}

@Composable
fun AppDrawer(state: LauncherState, cfg: DrawerConfig, data: DrawerData, iconSizeDp: Int, heightPx: Float) {
    val t = LocalNolxTheme.current
    val iconSize = iconSizeDp.dp
    val h = { heightPx }
    val nested = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0 && state.drawerNow < 1f) {
                    state.setDrawer((state.drawerNow - available.y / h()).coerceIn(0f, 1f))
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0) {
                    state.setDrawer((state.drawerNow - available.y / h()).coerceIn(0f, 1f))
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.drawerNow < 1f && state.drawer.targetValue > 0f) {
                    state.settleDrawer(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(t.background.copy(alpha = cfg.backgroundAlpha))
            .nestedScroll(nested)
            .pullDownToClose(state, h),
    ) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.ime)),
        ) {
            if (!cfg.searchAtBottom) SearchField(state, cfg, data)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.query.isNotBlank()) {
                    SearchResults(state, cfg, data, iconSize)
                } else {
                    Column(Modifier.fillMaxSize()) {
                        if (cfg.showSuggestions && data.suggestions.isNotEmpty() && cfg.layout !in setOf("list", "grid", "library")) {
                            Suggestions(data.suggestions, iconSize, cfg.showLabels)
                        }
                        Box(Modifier.weight(1f)) {
                            when (cfg.layout) {
                                "folders" -> FoldersLayout(state, data, iconSize, cfg)
                                "tabs" -> TabsLayout(data, iconSize, cfg)
                                "alphabet" -> AlphabetLayout(data.apps, iconSize)
                                "grid" -> GridLayout(data, iconSize, cfg)
                                "list" -> ListLayout(data.apps)
                                "library" -> AppLibrary(state, data, showSearch = false)
                                else -> PagedApps(data.apps, cfg.columns, cfg.rows, iconSize, cfg.showLabels)
                            }
                        }
                    }
                }
            }
            if (cfg.searchAtBottom) SearchField(state, cfg, data)
        }
        // Category folder popup
        val folder = state.openFolder
        if (folder != null && state.query.isBlank()) {
            CategoryFolder(state, folder, data, iconSize, cfg.showLabels)
        }
    }
}

// ------------------------------------------------------------------ search

@Composable
private fun SearchField(state: LauncherState, cfg: DrawerConfig, data: DrawerData) {
    val t = LocalNolxTheme.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val labels = LocalLabels.current
    val ctx = LocalContext.current

    LaunchedEffect(state.focusSearch) {
        if (state.focusSearch > 0) {
            try { focus.requestFocus(); keyboard?.show() } catch (_: Exception) { }
        }
    }
    LaunchedEffect(state.hideKeyboard) {
        if (state.hideKeyboard > 0) {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }
    val opened = state.drawer.targetValue > 0.5f
    LaunchedEffect(opened, cfg.autoKeyboard) {
        if (opened && cfg.autoKeyboard) {
            try { focus.requestFocus(); keyboard?.show() } catch (_: Exception) { }
        }
    }

    val shape = RoundedCornerShape(if (t.corner > 20.dp) 50 else 14)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(shape)
            .background(if (t.isLight) Color.Black.copy(alpha = 0.06f) else t.opaqueSurface().copy(alpha = 0.85f))
            .border(1.dp, t.accent.copy(alpha = 0.35f), shape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = t.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
            if (state.query.isEmpty()) {
                Text("Search ${data.apps.size} apps", color = t.textDim, fontFamily = t.bodyFont, fontSize = 16.sp)
            }
            BasicTextField(
                value = state.query,
                onValueChange = { state.query = it },
                singleLine = true,
                textStyle = TextStyle(color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp),
                cursorBrush = SolidColor(t.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    val results = searchApps(state.query, data, cfg, labels)
                    val first = results.firstOrNull()
                    if (first != null && cfg.launchOnEnter) state.launch(first)
                    else if (cfg.webSearch && state.query.isNotBlank()) webSearch(ctx, state.query)
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (state.query.isNotEmpty()) {
            IconBtn(Icons.Rounded.Close, t.textDim) { state.query = "" }
        } else {
            IconBtn(Icons.Rounded.Settings, t.textDim) { state.openSettings("drawer") }
        }
    }
}

@Composable
private fun IconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

private fun searchApps(q: String, data: DrawerData, cfg: DrawerConfig, labels: (AppEntry) -> String): List<AppEntry> {
    val pool = if (cfg.searchHidden) data.apps + data.hidden else data.apps
    return AppSearch.filter(pool, q) { labels(it) + " " + it.label }
}

private fun webSearch(ctx: android.content.Context, q: String) {
    val i = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)
    if (!Actions.start(ctx, i)) Actions.start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
}

@Composable
private fun SearchResults(state: LauncherState, cfg: DrawerConfig, data: DrawerData, iconSize: Dp) {
    val t = LocalNolxTheme.current
    val labels = LocalLabels.current
    val ctx = LocalContext.current
    val q = state.query
    val results = remember(q, data, cfg.searchHidden) { searchApps(q, data, cfg, labels) }
    val calc = remember(q) { Calc.tryEval(q) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(cfg.columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        reverseLayout = false,
    ) {
        if (calc != null) item(span = { GridItemSpan(maxLineSpan) }) {
            ResultChip(Icons.Rounded.Calculate, "= $calc", "Tap to copy") {
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("result", calc))
            }
        }
        items(results, key = { it.key }) { a ->
            Box(contentAlignment = Alignment.Center) { AppIcon(a, size = iconSize, showLabel = true) }
        }
        if (results.isEmpty() && calc == null) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("No apps match \"$q\"", color = t.textDim, fontFamily = t.bodyFont, modifier = Modifier.padding(16.dp))
        }
        if (cfg.webSearch) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ResultChip(Icons.Rounded.Language, "Search the web", "\"$q\"") { webSearch(ctx, q) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                ResultChip(Icons.Rounded.Shop, "Search Play Store", "\"$q\"") {
                    Actions.start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q))))
                }
            }
        }
    }
}

@Composable
private fun ResultChip(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp))
            .background(t.opaqueSurface().copy(alpha = 0.7f)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = t.accent)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
            Text(sub, color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ shared bits

@Composable
private fun Suggestions(list: List<AppEntry>, iconSize: Dp, showLabels: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        NLabel("Suggested", modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp), size = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (a in list.take(5)) AppIcon(a, size = iconSize * 0.9f, showLabel = showLabels, labelSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun PageDots(state: PagerState) {
    val t = LocalNolxTheme.current
    if (state.pageCount <= 1) return
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
        for (i in 0 until state.pageCount) {
            val active = i == state.currentPage
            val w by animateDpAsState(if (active) 22.dp else 7.dp, label = "dot")
            Box(
                Modifier.padding(horizontal = 3.dp).height(7.dp).width(w).clip(RoundedCornerShape(4.dp))
                    .background(if (active) t.accent else t.textDim.copy(alpha = 0.35f)),
            )
        }
    }
}

/** Fixed pages of apps that you swipe through sideways. */
@Composable
fun PagedApps(apps: List<AppEntry>, cols: Int, rows: Int, iconSize: Dp, showLabels: Boolean, modifier: Modifier = Modifier) {
    val perPage = max(1, cols * rows)
    val pageCount = max(1, ceil(apps.size / perPage.toFloat()).toInt())
    val pager = rememberPagerState { pageCount }
    Column(modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val rowH = maxHeight / rows
            val labelSpace = if (showLabels) 30.dp else 10.dp
            val icon = minOf(iconSize, rowH - labelSpace, maxWidth / cols - 18.dp).coerceAtLeast(28.dp)
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { it }) { page ->
                val start = page * perPage
                val slice = if (start < apps.size) apps.subList(start, min(apps.size, start + perPage)) else emptyList()
                Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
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
        PageDots(pager)
    }
}

// ------------------------------------------------------------------ folders

@Composable
private fun FoldersLayout(state: LauncherState, data: DrawerData, iconSize: Dp, cfg: DrawerConfig) {
    val t = LocalNolxTheme.current
    val groups = remember(data) {
        Categories.all.map { (id, label) -> Triple(id, label, data.apps.filter { data.categoryOf(it) == id }) }.filter { it.third.isNotEmpty() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(groups, key = { it.first }) { (id, label, apps) ->
            NPanel(
                Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) { state.haptic(); state.openFolder = id },
                padding = PaddingValues(10.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val mini = 28.dp
                    val four = apps.take(4)
                    for (r in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (c in 0..1) {
                                val a = four.getOrNull(r * 2 + c)
                                Box(Modifier.size(mini)) {
                                    if (a != null) {
                                        val bmp = rememberAppIcon(a)
                                        if (bmp != null) Image(bmp, null, Modifier.size(mini))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        if (t.uppercaseLabels) label.uppercase() else label, color = t.text, fontFamily = t.bodyFont,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text("${apps.size}", color = t.accent, fontFamily = t.displayFont, fontSize = 11.sp)
                }
            }
        }
    }
}

/** Pop-up showing every app of a category (or an App Library group). */
@Composable
fun CategoryFolder(state: LauncherState, id: String, data: DrawerData, iconSize: Dp, showLabels: Boolean) {
    val apps = remember(id, data) { Library.apps(id, data) }
    FolderPopup(state, Library.title(id), apps, iconSize, showLabels)
}

@Composable
private fun FolderPopup(state: LauncherState, title: String, apps: List<AppEntry>, iconSize: Dp, showLabels: Boolean) {
    val t = LocalNolxTheme.current
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f))
            .clickable(remember { MutableInteractionSource() }, null) { state.openFolder = null },
        contentAlignment = Alignment.Center,
    ) {
        val cols = 4
        val rows = min(4, max(1, ceil(apps.size / cols.toFloat()).toInt()))
        NPanel(
            Modifier.padding(20.dp).fillMaxWidth()
                .background(t.opaqueSurface(), t.panelShape())
                .clickable(remember { MutableInteractionSource() }, null) { },
            padding = PaddingValues(vertical = 16.dp, horizontal = 6.dp),
        ) {
            Column {
                Text(
                    title.let { if (t.uppercaseLabels) it.uppercase() else it },
                    color = t.accent, fontFamily = t.displayFont, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 14.dp, bottom = 8.dp), style = TextStyle(shadow = t.glowShadow()),
                )
                Box(Modifier.fillMaxWidth().height((rows * (iconSize.value + 38)).dp + if (apps.size > 16) 28.dp else 0.dp)) {
                    PagedApps(apps, cols, rows, iconSize, showLabels)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ tabs

@Composable
private fun TabsLayout(data: DrawerData, iconSize: Dp, cfg: DrawerConfig) {
    val t = LocalNolxTheme.current
    val groups = remember(data) {
        Categories.all.map { (id, label) -> Triple(id, label, data.apps.filter { data.categoryOf(it) == id }) }.filter { it.third.isNotEmpty() }
    }
    if (groups.isEmpty()) return
    val pager = rememberPagerState { groups.size }
    val scope = rememberCoroutineScope()
    val tabState = rememberLazyListState()
    LaunchedEffect(pager.currentPage) {
        try { tabState.animateScrollToItem(max(0, pager.currentPage - 1)) } catch (_: Exception) { }
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(state = tabState, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(groups) { i, g ->
                val active = i == pager.currentPage
                Text(
                    (if (t.uppercaseLabels) g.second.uppercase() else g.second) + "  ${g.third.size}",
                    color = if (active) (if (t.isLight) Color.White else Color.Black) else t.text,
                    fontFamily = t.bodyFont, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) t.accent else t.opaqueSurface().copy(alpha = 0.6f))
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
            val apps = groups[page].third
            LazyVerticalGrid(columns = GridCells.Fixed(cfg.columns), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
                items(apps, key = { it.key }) { a -> Box(contentAlignment = Alignment.Center) { AppIcon(a, size = iconSize, showLabel = cfg.showLabels, labelSize = 11.5.sp) } }
            }
        }
    }
}

// ------------------------------------------------------------------ alphabet

private fun letterOf(label: String): Char {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

private sealed interface AlphaSlot {
    data class Header(val letter: Char) : AlphaSlot
    data class App(val app: AppEntry) : AlphaSlot
}

@Composable
private fun AlphabetLayout(apps: List<AppEntry>, iconSize: Dp) {
    val t = LocalNolxTheme.current
    val labels = LocalLabels.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val byLetter = remember(apps) {
        apps.sortedBy { labels(it).lowercase() }.groupBy { letterOf(labels(it)) }.toSortedMap(compareBy { if (it == '#') '~' else it })
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val itemH = 56.dp
        val stripH = 48.dp
        val perCol = max(3, ((maxHeight - stripH - 8.dp) / itemH).toInt())
        // Newspaper-style flow: letter headers inline, columns filled top to bottom, then sideways.
        val columns = remember(byLetter, perCol) {
            val cols = ArrayList<List<AlphaSlot>>()
            var cur = ArrayList<AlphaSlot>()
            for ((letter, list) in byLetter) {
                // never leave a header alone at the bottom of a column
                if (cur.size >= perCol - 1) { cols += cur; cur = ArrayList() }
                cur += AlphaSlot.Header(letter)
                for (a in list) {
                    if (cur.size >= perCol) { cols += cur; cur = ArrayList() }
                    cur += AlphaSlot.App(a)
                }
            }
            if (cur.isNotEmpty()) cols += cur
            cols
        }
        val letterIndex = remember(columns) {
            val m = HashMap<Char, Int>()
            columns.forEachIndexed { i, col -> col.forEach { if (it is AlphaSlot.Header && it.letter !in m) m[it.letter] = i } }
            m
        }
        Column(Modifier.fillMaxSize()) {
            LazyRow(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 10.dp)) {
                items(columns.size) { idx ->
                    Column(Modifier.width(150.dp).fillMaxHeight().padding(horizontal = 4.dp)) {
                        for (slot in columns[idx]) {
                            when (slot) {
                                is AlphaSlot.Header -> Box(Modifier.height(itemH).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                                    Text(
                                        slot.letter.toString(), color = t.accent, fontFamily = t.displayFont, fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold, style = TextStyle(shadow = t.glowShadow()),
                                        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                                    )
                                }
                                is AlphaSlot.App -> AlphaItem(slot.app, itemH)
                            }
                        }
                    }
                }
            }
            LazyRow(
                Modifier.fillMaxWidth().height(stripH),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(byLetter.keys.toList()) { l ->
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(t.opaqueSurface().copy(alpha = 0.6f))
                            .clickable { letterIndex[l]?.let { scope.launch { listState.animateScrollToItem(it) } } },
                        contentAlignment = Alignment.Center,
                    ) { Text(l.toString(), color = t.text, fontFamily = t.displayFont, fontSize = 14.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlphaItem(a: AppEntry, h: Dp) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val labels = LocalLabels.current
    val bmp = rememberAppIcon(a)
    val badge = com.nolx.launcher.ui.components.LocalBadges.current[a.packageName] ?: 0
    Row(
        Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = { state.launch(a) }, onLongClick = { state.markChildLongPress(); state.haptic(); state.menuApp = a })
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp)) {
            if (bmp != null) Image(bmp, null, Modifier.size(40.dp))
            if (badge > 0) Box(Modifier.align(Alignment.TopEnd).size(9.dp).background(t.accent2, CircleShape))
        }
        Spacer(Modifier.width(10.dp))
        Text(labels(a), color = t.text, fontFamily = t.bodyFont, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
    }
}

// ------------------------------------------------------------------ vertical grid & list

@Composable
private fun GridLayout(data: DrawerData, iconSize: Dp, cfg: DrawerConfig) {
    LazyVerticalGrid(columns = GridCells.Fixed(cfg.columns), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
        if (cfg.showSuggestions && data.suggestions.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Suggestions(data.suggestions, iconSize, cfg.showLabels) }
        }
        items(data.apps, key = { it.key }) { a ->
            Box(contentAlignment = Alignment.Center) { AppIcon(a, size = iconSize, showLabel = cfg.showLabels, labelSize = 11.5.sp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListLayout(apps: List<AppEntry>) {
    val t = LocalNolxTheme.current
    val state = LocalLauncher.current
    val labels = LocalLabels.current
    val grouped = remember(apps) { apps.sortedBy { labels(it).lowercase() }.groupBy { letterOf(labels(it)) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
        grouped.forEach { (letter, list) ->
            item(key = "h$letter") {
                Text(letter.toString(), color = t.accent, fontFamily = t.displayFont, fontSize = 14.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            }
            items(list, key = { it.key }) { a ->
                val bmp = rememberAppIcon(a)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .combinedClickable(onClick = { state.launch(a) }, onLongClick = { state.markChildLongPress(); state.haptic(); state.menuApp = a }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (bmp != null) Image(bmp, null, Modifier.size(30.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(labels(a), color = t.text, fontFamily = t.bodyFont, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun Modifier.combinedClickable(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    this.then(Modifier.pointerInput(onClick, onLongClick) {
        detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick() })
    })
