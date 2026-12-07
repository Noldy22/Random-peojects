package com.nolx.launcher.ui.drawer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.Categories
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.components.AppIcon
import com.nolx.launcher.ui.components.frostColor
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.theme.LocalNolxTheme

/** One box in the App Library. */
data class LibraryGroup(val id: String, val title: String, val apps: List<AppEntry>)

object Library {
    const val SUGGESTED = "_suggested"
    const val RECENT = "_recent"

    fun groups(data: DrawerData): List<LibraryGroup> {
        val out = ArrayList<LibraryGroup>()
        val sugg = data.suggestions.ifEmpty { data.apps.take(4) }
        if (sugg.isNotEmpty()) out += LibraryGroup(SUGGESTED, "Suggestions", sugg.take(4))
        val recent = data.apps.sortedByDescending { it.installTime }.take(8)
        if (recent.isNotEmpty()) out += LibraryGroup(RECENT, "Recently Added", recent)
        for ((id, label) in Categories.all) {
            val l = data.apps.filter { data.categoryOf(it) == id }
            if (l.isNotEmpty()) out += LibraryGroup(id, label, l)
        }
        return out
    }

    fun title(id: String) = when (id) {
        SUGGESTED -> "Suggestions"
        RECENT -> "Recently Added"
        else -> Categories.label(id)
    }

    fun apps(id: String, data: DrawerData): List<AppEntry> = when (id) {
        SUGGESTED -> data.suggestions.ifEmpty { data.apps.take(4) }
        RECENT -> data.apps.sortedByDescending { it.installTime }.take(8)
        else -> data.apps.filter { data.categoryOf(it) == id }
    }
}

/**
 * iPhone-style App Library: apps sorted into boxes. Each box shows three big icons you can tap straight away,
 * plus a cluster of small ones that opens the whole group.
 */
@Composable
fun AppLibrary(state: LauncherState, data: DrawerData, modifier: Modifier = Modifier, showSearch: Boolean = true) {
    val t = LocalNolxTheme.current
    val groups = remember(data) { Library.groups(data) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showSearch) item(span = { GridItemSpan(maxLineSpan) }, key = "search") {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(frostColor(t))
                    .clickable { state.openDrawer(search = true) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = t.textDim, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("App Library", color = t.textDim, fontFamily = t.bodyFont, fontSize = 17.sp)
            }
        }
        items(groups, key = { it.id }) { g -> LibraryBox(state, g) }
    }
}

@Composable
private fun LibraryBox(state: LauncherState, g: LibraryGroup) {
    val t = LocalNolxTheme.current
    val shape = RoundedCornerShape(26.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(frostColor(t))
                .border(0.5.dp, Color.White.copy(alpha = if (t.isLight) 0.5f else 0.12f), shape)
                .padding(12.dp),
        ) {
            val gap = 12.dp
            val cell = (maxWidth - gap) / 2
            val special = g.id.startsWith("_")
            val big = if (!special && g.apps.size > 4) 3 else 4
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (c in 0..1) {
                            val i = r * 2 + c
                            Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                                if (i < big) {
                                    g.apps.getOrNull(i)?.let { AppIcon(it, size = cell - 8.dp, showLabel = false) }
                                } else {
                                    MiniCluster(g.apps.drop(3).take(4), cell) { state.haptic(); state.openFolder = g.id }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            g.title, color = t.text, fontFamily = t.bodyFont, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniCluster(apps: List<AppEntry>, cell: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val gap = 5.dp
    val mini = (cell - gap) / 2
    Column(
        Modifier.size(cell).clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (r in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0..1) {
                    val a = apps.getOrNull(r * 2 + c)
                    Box(Modifier.size(mini)) {
                        if (a != null) {
                            val bmp = rememberAppIcon(a)
                            if (bmp != null) Image(bmp, null, Modifier.size(mini))
                        }
                    }
                }
            }
        }
    }
}
