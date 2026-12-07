package com.nolx.launcher.ui.settings

import com.nolx.launcher.data.Edition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.data.Align
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.AppSearch
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockStyles
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.Presets
import com.nolx.launcher.nolx
import com.nolx.launcher.system.Actions
import com.nolx.launcher.system.NotificationService
import com.nolx.launcher.system.Widgets
import com.nolx.launcher.ui.components.actionIcon
import com.nolx.launcher.ui.components.rememberAppIcon
import com.nolx.launcher.ui.home.defaultApps
import com.nolx.launcher.ui.theme.LocalNolxTheme

class Nav(val push: (String) -> Unit, val pop: () -> Unit, val replace: (String) -> Unit)

private fun blockIcon(type: BlockType) = when (type) {
    BlockType.CLOCK -> Icons.Rounded.Schedule
    BlockType.DATE -> Icons.Rounded.CalendarToday
    BlockType.GREETING -> Icons.Rounded.WavingHand
    BlockType.SEARCH -> Icons.Rounded.Search
    BlockType.STATS -> Icons.Rounded.Speed
    BlockType.MUSIC -> Icons.Rounded.MusicNote
    BlockType.FAVORITES -> Icons.Rounded.Star
    BlockType.QUICK_ACTIONS -> Icons.Rounded.Bolt
    BlockType.NOTE -> Icons.Rounded.StickyNote2
    BlockType.WIDGET -> Icons.Rounded.Widgets
    BlockType.DOCK -> Icons.Rounded.Dock
    BlockType.SPACER -> Icons.Rounded.Height
}

private fun blockSummary(b: HomeBlock): String {
    val style = BlockStyles.forType(b.type).firstOrNull { it.first == b.style }?.second ?: ""
    return when (b.type) {
        BlockType.SPACER -> if (b.heightDp == 0) "Flexible: fills free space" else "${b.heightDp} dp"
        BlockType.FAVORITES, BlockType.DOCK -> "$style · " + if (b.apps.isEmpty()) "automatic apps" else "${b.apps.size} apps"
        BlockType.NOTE -> b.text.take(40)
        BlockType.MUSIC -> if (Edition.full) style else "Hidden: needs NOLX Full"
        else -> style
    }
}

@Composable
fun HomeEditorScreen(settings: LauncherSettings, nav: Nav, today: Boolean = false) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val repo = ctx.nolx.settings
    var presetDialog by remember { mutableStateOf(false) }
    SettingsScaffold(
        if (today) "Today page" else "Home screen", nav.pop,
        actions = { if (!today) TextButton({ presetDialog = true }) { Text("Presets") } },
        floating = {
            ExtendedFloatingActionButton(
                onClick = { nav.push(if (today) "add_block:today" else "add_block") },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Add block") },
            )
        },
    ) {
        item {
            InfoText(
                if (today) "The Today page sits left of your main home page, like the iPhone's Today view. Fill it with widgets and blocks."
                else "Your home screen is a stack of blocks. Turn them on or off, move them, tap one to customise it. " +
                    "Flexible spacers push blocks apart, e.g. a clock at the top and the dock at the bottom. Tip: long-press any block on the home screen too.",
            )
        }
        if (!today) item {
            NavRow(Icons.Rounded.ViewCarousel, "Home pages", if (settings.pages.enabled) "On · swipe sideways between pages" else "Off · one home page") { nav.push("pages") }
        }
        val list = if (today) settings.todayBlocks else settings.homeBlocks
        itemsIndexed(list, key = { _, b -> b.id }) { i, b ->
            Card(Modifier.alpha(if (b.enabled) 1f else 0.5f)) {
                Row(
                    Modifier.fillMaxWidth().clickable { nav.push("block:${b.id}") }.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(blockIcon(b.type), null, tint = t.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.type.label, color = t.text, fontFamily = t.bodyFont, fontSize = 15.sp)
                        Text(blockSummary(b), color = t.textDim, fontFamily = t.bodyFont, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton({ repo.update { BlockOps.moveTo(it, i, i - 1, today) } }, enabled = i > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = if (i > 0) t.text else t.textDim.copy(alpha = 0.3f))
                    }
                    IconButton({ repo.update { BlockOps.moveTo(it, i, i + 1, today) } }, enabled = i < list.size - 1) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Move down", tint = if (i < list.size - 1) t.text else t.textDim.copy(alpha = 0.3f))
                    }
                    Switch(b.enabled, { on -> repo.update { BlockOps.replace(it, b.copy(enabled = on)) } }, modifier = Modifier.padding(end = 6.dp))
                }
            }
        }
    }
    if (presetDialog) {
        AlertDialog(
            onDismissRequest = { presetDialog = false },
            title = { Text("Start from a preset") },
            text = {
                Column {
                    Text("This replaces your current home layout. Your old layout is saved, you can bring it back in Backup.", fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    for ((id, name) in Presets.names) {
                        Text(
                            name, fontSize = 17.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                repo.backupCurrent()
                                settings.homeBlocks.filter { it.type == BlockType.WIDGET }.forEach { Widgets.delete(ctx, it.widgetId) }
                                repo.update { it.copy(homeBlocks = Presets.byId(id)) }
                                presetDialog = false
                            }.padding(vertical = 12.dp, horizontal = 8.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton({ presetDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun AddBlockScreen(nav: Nav, today: Boolean = false) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    SettingsScaffold("Add a block", nav.pop) {
        items(BlockType.entries.filter { Edition.full || it != BlockType.MUSIC }) { type ->
            NavRow(blockIcon(type), type.label, type.description) {
                if (type == BlockType.WIDGET) {
                    nav.replace(if (today) "widget:today" else "widget:new")
                } else {
                    val b = BlockOps.newBlock(type)
                    repo.update { BlockOps.add(it, b, today) }
                    nav.replace("block:${b.id}")
                }
            }
        }
    }
}

@Composable
fun BlockEditorScreen(settings: LauncherSettings, id: String, nav: Nav) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    val b = BlockOps.find(settings, id)
    if (b == null) {
        SettingsScaffold("Block", nav.pop) { item { InfoText("This block was removed.") } }
        return
    }
    fun upd(f: (HomeBlock) -> HomeBlock) = repo.update { s -> BlockOps.find(s, id)?.let { BlockOps.replace(s, f(it)) } ?: s }
    var confirmRemove by remember { mutableStateOf(false) }

    SettingsScaffold(b.type.label, nav.pop) {
        item { SwitchRow("Show on home screen", null, b.enabled) { on -> upd { it.copy(enabled = on) } } }
        if (b.type != BlockType.SPACER || true) {
            val styles = BlockStyles.forType(b.type)
            if (styles.size > 1) item { ChipsRow("Style", styles, b.style.ifEmpty { styles.first().first }) { s -> upd { it.copy(style = s) } } }
        }
        val alignable = b.type !in setOf(BlockType.SPACER, BlockType.WIDGET, BlockType.DOCK, BlockType.STATS)
        if (alignable) item {
            ChipsRow("Alignment", listOf("START" to "Left", "CENTER" to "Centre", "END" to "Right"), b.align.name) { a ->
                upd { it.copy(align = Align.valueOf(a)) }
            }
        }
        val scalable = b.type !in setOf(BlockType.SPACER, BlockType.WIDGET)
        if (scalable) item {
            SliderRow("Size", b.scale, 0.5f..2.2f, label = { "${(it * 100).toInt()}%" }) { v -> upd { it.copy(scale = (v * 20).toInt() / 20f) } }
        }
        val paneled = b.type in setOf(BlockType.STATS, BlockType.MUSIC, BlockType.FAVORITES, BlockType.NOTE)
        if (paneled) item { SwitchRow("Background panel", "A themed card behind this block", b.panel) { on -> upd { it.copy(panel = on) } } }

        when (b.type) {
            BlockType.CLOCK -> {
                item { SwitchRow("24-hour time", null, b.use24h) { on -> upd { it.copy(use24h = on) } } }
                item { SwitchRow("Show seconds", null, b.showSeconds) { on -> upd { it.copy(showSeconds = on) } } }
            }
            BlockType.GREETING -> item { TextFieldRow("Your name (optional)", b.text, singleLine = true) { v -> upd { it.copy(text = v) } } }
            BlockType.NOTE -> item { TextFieldRow("Note text", b.text, singleLine = false) { v -> upd { it.copy(text = v) } } }
            BlockType.FAVORITES, BlockType.DOCK -> {
                val isDock = b.type == BlockType.DOCK
                item {
                    SliderRow(if (isDock) "Number of apps" else "Columns", b.columns.toFloat(), (if (isDock) 2f else 1f)..7f,
                        steps = if (isDock) 4 else 5, label = { it.toInt().toString() }) { v -> upd { it.copy(columns = v.toInt()) } }
                }
                if (!isDock && b.style in setOf("grid", "tiles", "metro")) item {
                    SliderRow(if (b.style == "metro") "Tile groups" else "Rows", b.rows.toFloat(), 1f..8f, steps = 6, label = { it.toInt().toString() }) { v ->
                        upd { it.copy(rows = v.toInt()) }
                    }
                }
                item { SwitchRow("Show app names", null, b.showLabels) { on -> upd { it.copy(showLabels = on) } } }
                item { NavRow(Icons.Rounded.Apps, "Choose apps", if (b.apps.isEmpty()) "Automatic for now" else "${b.apps.size} chosen") { nav.push("pick_apps:${b.id}") } }
                if (b.apps.isNotEmpty()) item { NavRow(Icons.Rounded.AutoAwesome, "Go back to automatic apps", null) { upd { it.copy(apps = emptyList()) } } }
            }
            BlockType.QUICK_ACTIONS -> item { NavRow(Icons.Rounded.Bolt, "Choose buttons", "${b.actions.size} buttons") { nav.push("pick_actions:${b.id}") } }
            BlockType.MUSIC -> {
                if (!Edition.full) item { InfoText("The music card needs NOLX Full. It stays hidden on this edition. See Permissions & setup.") }
                item { SwitchRow("Hide when nothing is playing", null, b.hideWhenIdle) { on -> upd { it.copy(hideWhenIdle = on) } } }
                if (Edition.full && !NotificationService.isEnabled(ctx)) item {
                    NavRow(Icons.Rounded.NotificationsActive, "Allow music controls", "Needs notification access. Tap to open settings.", tint = Color(0xFFFFB000)) {
                        Actions.openNotificationAccess(ctx)
                    }
                }
            }
            BlockType.WIDGET -> {
                item { NavRow(Icons.Rounded.Widgets, if (b.widgetId < 0) "Choose widget" else "Change widget", null) { nav.push("widget:${b.id}") } }
                item { SliderRow("Height", (if (b.heightDp > 0) b.heightDp else 160).toFloat(), 60f..560f, label = { "${it.toInt()} dp" }) { v -> upd { it.copy(heightDp = v.toInt()) } } }
            }
            BlockType.SPACER -> {
                item { SwitchRow("Flexible", "Fills all free space, pushing blocks apart", b.heightDp == 0) { on -> upd { it.copy(heightDp = if (on) 0 else 24) } } }
                if (b.heightDp > 0) item { SliderRow("Height", b.heightDp.toFloat(), 4f..300f, label = { "${it.toInt()} dp" }) { v -> upd { it.copy(heightDp = v.toInt().coerceAtLeast(4)) } } }
            }
            else -> Unit
        }
        if (settings.pages.enabled && !BlockOps.isToday(settings, id)) item {
            SwitchRow("Keep on every page", "With home pages on: stays at the bottom of every page, like the dock", b.pinned) { on -> upd { it.copy(pinned = on) } }
        }
        section("Position")
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { NavRow(Icons.Rounded.ArrowUpward, "Move up", null) { repo.update { BlockOps.move(it, id, -1) } } }
                Box(Modifier.weight(1f)) { NavRow(Icons.Rounded.ArrowDownward, "Move down", null) { repo.update { BlockOps.move(it, id, 1) } } }
            }
        }
        item { NavRow(Icons.Rounded.DeleteOutline, "Remove this block", null, tint = Color(0xFFFF6B6B)) { confirmRemove = true } }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${b.type.label}?") },
            text = { Text("You can add it again later from Add block.") },
            confirmButton = {
                TextButton({
                    if (b.type == BlockType.WIDGET) Widgets.delete(ctx, b.widgetId)
                    repo.update { BlockOps.remove(it, id) }
                    confirmRemove = false
                    nav.pop()
                }) { Text("Remove") }
            },
            dismissButton = { TextButton({ confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun TextFieldRow(label: String, value: String, singleLine: Boolean, onDone: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Card {
        Column(Modifier.padding(12.dp)) {
            OutlinedTextField(
                text, { text = it; onDone(it) }, label = { Text(label) }, singleLine = singleLine,
                minLines = if (singleLine) 1 else 3, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun PickAppsScreen(settings: LauncherSettings, apps: List<AppEntry>, blockId: String, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val panel = blockId == "edge_panel"
    val b = if (panel) HomeBlock(id = "edge_panel", type = BlockType.FAVORITES, apps = settings.overlays.panelApps)
    else BlockOps.find(settings, blockId) ?: run { nav.pop(); return }
    val initial = remember(blockId) {
        if (panel) {
            com.nolx.launcher.ui.overlay.panelApps(settings.overlays, apps, ctx.nolx.settings.usage.value, settings.hiddenApps).map { it.key }
        } else b.apps.ifEmpty { defaultApps(apps, if (b.type == BlockType.DOCK) b.columns else b.columns * 2).map { it.key } }
    }
    val chosen = remember(blockId) { mutableStateListOf<String>().apply { addAll(initial) } }
    var query by remember { mutableStateOf("") }
    val labels: (AppEntry) -> String = { settings.renamedApps[it.key] ?: it.label }
    val shown = remember(query, apps) {
        val sorted = apps.sortedBy { labels(it).lowercase() }
        if (query.isBlank()) sorted else AppSearch.filter(sorted, query) { labels(it) }
    }
    SettingsScaffold(
        "Choose apps", nav.pop,
        actions = {
            TextButton({
                ctx.nolx.settings.update { s ->
                    if (panel) s.copy(overlays = s.overlays.copy(panelApps = chosen.toList()))
                    else BlockOps.replace(s, b.copy(apps = chosen.toList()))
                }
                nav.pop()
            }) { Text("Save", fontWeight = FontWeight.Bold) }
        },
    ) {
        item {
            InfoText(if (panel) "The edge panel shows up to 10 apps, in the order you pick them." else if (b.type == BlockType.DOCK) "The dock shows the first ${b.columns} apps you pick, in the order you pick them." else "Apps appear in the order you pick them.")
        }
        item {
            OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        }
        items(shown, key = { it.key }) { a ->
            val idx = chosen.indexOf(a.key)
            Card {
                Row(
                    Modifier.fillMaxWidth().clickable { if (idx >= 0) chosen.remove(a.key) else chosen.add(a.key) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val bmp = rememberAppIcon(a)
                    Box(Modifier.size(38.dp)) { if (bmp != null) Image(bmp, null, Modifier.size(38.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(labels(a), color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (idx >= 0) {
                        Box(Modifier.size(28.dp).background(t.accent, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${idx + 1}", color = if (t.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    } else {
                        Box(Modifier.size(28.dp).border(1.5.dp, t.textDim, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
fun PickActionsScreen(settings: LauncherSettings, blockId: String, nav: Nav) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val b = BlockOps.find(settings, blockId) ?: run { nav.pop(); return }
    val chosen = remember(blockId) { mutableStateListOf<String>().apply { addAll(b.actions) } }
    SettingsScaffold(
        "Quick buttons", nav.pop,
        actions = {
            TextButton({
                ctx.nolx.settings.update { s -> BlockOps.replace(s, b.copy(actions = chosen.toList())) }
                nav.pop()
            }) { Text("Save", fontWeight = FontWeight.Bold) }
        },
    ) {
        item { InfoText(if (Edition.full) "Buttons appear in the order you tick them. Lock, recents, screenshot and power need NOLX gestures turned on in Accessibility." else "Buttons appear in the order you tick them.") }
        items(Actions.quickActionIds.filter { Actions.available(it) }) { id ->
            val idx = chosen.indexOf(id)
            Card {
                Row(
                    Modifier.fillMaxWidth().clickable { if (idx >= 0) chosen.remove(id) else chosen.add(id) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(actionIcon(id), null, tint = t.accent)
                    Spacer(Modifier.width(14.dp))
                    Text(Actions.label(id) { null }, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Checkbox(checked = idx >= 0, onCheckedChange = null)
                    if (idx >= 0) Text("${idx + 1}", color = t.accent, modifier = Modifier.width(20.dp))
                    else Spacer(Modifier.width(20.dp))
                }
            }
        }
    }
}

@Composable
fun WidgetPickerScreen(target: String, nav: Nav, onPick: (Widgets.Provider, String) -> Unit) {
    val ctx = LocalContext.current
    val t = LocalNolxTheme.current
    val providers = remember { Widgets.providers(ctx) }
    var query by remember { mutableStateOf("") }
    val shown = remember(query) {
        if (query.isBlank()) providers else providers.filter { (it.label + " " + it.appLabel).contains(query, ignoreCase = true) }
    }
    SettingsScaffold("Choose a widget", nav.pop) {
        item { OutlinedTextField(query, { query = it }, label = { Text("Search widgets") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
        if (providers.isEmpty()) item { InfoText("No widgets found on this phone.") }
        var lastApp = ""
        for (p in shown) {
            if (p.appLabel != lastApp) {
                lastApp = p.appLabel
                section(p.appLabel)
            }
            item(key = p.info.provider.flattenToString() + p.user.hashCode()) {
                val icon = remember(p) {
                    try {
                        p.info.loadPreviewImage(ctx, 0) ?: p.info.loadIcon(ctx, 0)
                    } catch (_: Exception) { null }
                }
                val bmp = remember(icon) {
                    try {
                        icon?.let { dr ->
                            val w = dr.intrinsicWidth.coerceIn(1, 480)
                            val h = dr.intrinsicHeight.coerceIn(1, 480)
                            dr.toBitmap(w, h).asImageBitmap()
                        }
                    } catch (_: Exception) { null }
                }
                val d = ctx.resources.displayMetrics.density
                Card {
                    Row(Modifier.fillMaxWidth().clickable { onPick(p, target) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(t.background.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                            if (bmp != null) Image(bmp, null, Modifier.size(60.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.label, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
                            Text("${(p.info.minWidth / d).toInt()} × ${(p.info.minHeight / d).toInt()} dp", color = t.textDim, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
