package com.nolx.launcher.ui.home

import android.content.pm.ShortcutInfo
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.Categories
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.nolx
import com.nolx.launcher.system.AppLauncher
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.ui.LauncherState
import com.nolx.launcher.ui.components.LocalLabels
import com.nolx.launcher.ui.components.NPanel
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.opaqueSurface
import com.nolx.launcher.ui.components.panelShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun Scrim(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) { content() }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, tint: Color? = null, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint ?: t.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, color = tint ?: t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
    }
}

@Composable
private fun SheetPanel(content: @Composable () -> Unit) {
    val t = LocalNolxTheme.current
    NPanel(
        Modifier.fillMaxWidth().padding(12.dp).windowInsetsPadding(WindowInsets.navigationBars)
            .background(t.opaqueSurface(), t.panelShape())
            .clickable(remember { MutableInteractionSource() }, null) { },
        padding = PaddingValues(12.dp),
    ) {
        Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) { content() }
    }
}

@Composable
fun AppMenuOverlay(state: LauncherState, settings: LauncherSettings, allApps: List<AppEntry>) {
    val app = state.menuApp
    AnimatedVisibility(app != null, enter = fadeIn(), exit = fadeOut()) {
        val a = app ?: return@AnimatedVisibility
        Scrim({ state.menuApp = null }) {
            AppMenu(state, a, settings, allApps)
        }
    }
}

@Composable
private fun AppMenu(state: LauncherState, app: AppEntry, settings: LauncherSettings, allApps: List<AppEntry>) {
    val t = LocalNolxTheme.current
    val ctx = LocalContext.current
    val labels = LocalLabels.current
    val repo = ctx.nolx.settings
    val shortcuts by produceState(initialValue = emptyList<ShortcutInfo>(), app.key) {
        value = withContext(Dispatchers.IO) { AppLauncher.shortcuts(ctx, app) }
    }
    val hidden = app.key in settings.hiddenApps
    val docks = settings.homeBlocks.filter { it.type == BlockType.DOCK || it.type == BlockType.FAVORITES }
    SheetPanel {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            val bmp = rememberAppIcon(app)
            if (bmp != null) Image(bmp, null, Modifier.size(48.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(labels(app), color = t.text, fontFamily = t.displayFont, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Categories.label(settings.categoryOverrides[app.key] ?: app.category) + if (app.isWork) " · Work" else "",
                    color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp)
            }
        }
        if (shortcuts.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            for (s in shortcuts) {
                val icon = remember(s.id) { try { AppLauncher.shortcutIcon(ctx, s)?.toBitmap(96, 96)?.asImageBitmap() } catch (_: Exception) { null } }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { state.menuApp = null; AppLauncher.startShortcut(ctx, s) }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) Image(icon, null, Modifier.size(24.dp)) else Icon(Icons.Rounded.Bolt, null, tint = t.accent)
                    Spacer(Modifier.width(16.dp))
                    Text((s.shortLabel ?: s.longLabel ?: "").toString(), color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(t.textDim.copy(alpha = 0.2f)))
        }
        for (b in docks) {
            val current = if (b.apps.isEmpty()) defaultApps(allApps, if (b.type == BlockType.DOCK) b.columns else b.columns * 2).map { it.key } else b.apps
            if (app.key in current) {
                MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from ${blockName(b, docks)}") {
                    repo.update { s -> BlockOps.replace(s, b.copy(apps = current - app.key)) }
                    state.menuApp = null
                }
            } else {
                MenuRow(Icons.Rounded.AddCircleOutline, "Add to ${blockName(b, docks)}") {
                    repo.update { s -> BlockOps.replace(s, b.copy(apps = current + app.key)) }
                    state.menuApp = null
                }
            }
        }
        if (settings.pages.enabled && settings.pages.appPages > 0) {
            val removed = app.key in settings.pages.removed
            val onMain = remember(settings.homeBlocks, allApps) { homeAppKeys(settings.homeBlocks, allApps) }.contains(app.key)
            if (removed) {
                MenuRow(Icons.Rounded.AddCircleOutline, "Add back to home pages") {
                    repo.update { s -> s.copy(pages = s.pages.copy(removed = s.pages.removed - app.key)) }
                    state.menuApp = null
                }
            } else if (!onMain) {
                MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from home pages") {
                    repo.update { s -> s.copy(pages = s.pages.copy(removed = s.pages.removed + app.key)) }
                    state.menuApp = null
                }
            }
        }
        MenuRow(Icons.Rounded.Edit, "Rename") { state.renameApp = app; state.menuApp = null }
        MenuRow(Icons.Rounded.Category, "Change category") { state.categoryApp = app; state.menuApp = null }
        MenuRow(if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, if (hidden) "Unhide" else "Hide from drawer") {
            repo.update { s -> s.copy(hiddenApps = if (hidden) s.hiddenApps - app.key else s.hiddenApps + app.key) }
            if (!hidden) Toast.makeText(ctx, "Hidden. Find it in Settings → Hidden apps, or by searching.", Toast.LENGTH_LONG).show()
            state.menuApp = null
        }
        MenuRow(Icons.Rounded.Info, "App info") { state.menuApp = null; AppLauncher.appInfo(ctx, app) }
        MenuRow(Icons.Rounded.DeleteOutline, "Uninstall", tint = Color(0xFFFF6B6B)) { state.menuApp = null; AppLauncher.uninstall(ctx, app) }
    }
}

private fun blockName(b: HomeBlock, all: List<HomeBlock>): String {
    val base = if (b.type == BlockType.DOCK) "dock" else "favourites"
    val same = all.filter { it.type == b.type }
    return if (same.size > 1) "$base ${same.indexOf(b) + 1}" else base
}

@Composable
fun RenameDialog(state: LauncherState, settings: LauncherSettings) {
    val app = state.renameApp ?: return
    val ctx = LocalContext.current
    var text by remember(app.key) { mutableStateOf(settings.renamedApps[app.key] ?: app.label) }
    AlertDialog(
        onDismissRequest = { state.renameApp = null },
        title = { Text("Rename app") },
        text = {
            OutlinedTextField(text, { text = it }, singleLine = true, label = { Text("Name (original: ${app.label})") })
        },
        confirmButton = {
            TextButton({
                val v = text.trim()
                ctx.nolx.settings.update { s ->
                    s.copy(renamedApps = if (v.isEmpty() || v == app.label) s.renamedApps - app.key else s.renamedApps + (app.key to v))
                }
                state.renameApp = null
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton({
                ctx.nolx.settings.update { s -> s.copy(renamedApps = s.renamedApps - app.key) }
                state.renameApp = null
            }) { Text("Reset") }
        },
    )
}

@Composable
fun CategoryDialog(state: LauncherState, settings: LauncherSettings) {
    val app = state.categoryApp ?: return
    val ctx = LocalContext.current
    val current = settings.categoryOverrides[app.key] ?: app.category
    AlertDialog(
        onDismissRequest = { state.categoryApp = null },
        title = { Text("Category") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(Categories.all) { (id, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            ctx.nolx.settings.update { s ->
                                s.copy(categoryOverrides = if (id == app.category) s.categoryOverrides - app.key else s.categoryOverrides + (app.key to id))
                            }
                            state.categoryApp = null
                        }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = id == current, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton({ state.categoryApp = null }) { Text("Close") } },
    )
}

@Composable
fun HomeMenuOverlay(state: LauncherState) {
    AnimatedVisibility(state.homeMenu, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
        Scrim({ state.homeMenu = false }) {
            SheetPanel {
                MenuRow(Icons.Rounded.DashboardCustomize, "Edit home screen") { state.openSettings("home") }
                MenuRow(Icons.Rounded.AddBox, "Add a block") { state.openSettings("add_block") }
                MenuRow(Icons.Rounded.Widgets, "Add an Android widget") { state.openSettings("widget:new") }
                MenuRow(Icons.Rounded.Palette, "Themes & colours") { state.openSettings("look") }
                MenuRow(Icons.Rounded.Wallpaper, "Wallpaper") { state.homeMenu = false; state.runAction("wallpaper") }
                MenuRow(Icons.Rounded.Settings, "Launcher settings") { state.openSettings("main") }
            }
        }
    }
}

@Composable
fun BlockMenuOverlay(state: LauncherState) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val block = state.blockMenu
    AnimatedVisibility(block != null, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
        val b = block ?: return@AnimatedVisibility
        val repo = ctx.nolx.settings
        Scrim({ state.blockMenu = null }) {
            SheetPanel {
                Text(b.type.label, color = t.accent, fontFamily = t.displayFont, fontSize = 18.sp, modifier = Modifier.padding(12.dp))
                MenuRow(Icons.Rounded.Tune, "Customise this block") { state.openSettings("block:${b.id}") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { MenuRow(Icons.Rounded.ArrowUpward, "Move up") { repo.update { BlockOps.move(it, b.id, -1) } } }
                    Box(Modifier.weight(1f)) { MenuRow(Icons.Rounded.ArrowDownward, "Move down") { repo.update { BlockOps.move(it, b.id, 1) } } }
                }
                MenuRow(Icons.Rounded.DeleteOutline, "Remove block", tint = Color(0xFFFF6B6B)) {
                    if (b.type == BlockType.WIDGET) Widgets.delete(ctx, b.widgetId)
                    repo.update { BlockOps.remove(it, b.id) }
                    state.blockMenu = null
                    Toast.makeText(ctx, "Removed. Add it back any time from Edit home.", Toast.LENGTH_SHORT).show()
                }
                MenuRow(Icons.Rounded.DashboardCustomize, "Edit whole home screen") { state.openSettings("home") }
                MenuRow(Icons.Rounded.Settings, "Launcher settings") { state.openSettings("main") }
            }
        }
    }
}
