package com.nolx.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.PagesConfig
import com.nolx.launcher.nolx

/** Settings for sideways home pages. */
@Composable
fun PagesScreen(settings: LauncherSettings, nav: Nav) {
    val ctx = LocalContext.current
    val repo = ctx.nolx.settings
    val p = settings.pages
    fun upd(f: (PagesConfig) -> PagesConfig) = repo.update { it.copy(pages = f(it.pages)) }

    SettingsScaffold("Home pages", nav.pop) {
        item {
            InfoText(
                "Swipe left and right between home pages, like on an iPhone or a Samsung phone. Your main page keeps your blocks; " +
                    "the next pages fill up with the rest of your apps. Swipe up still opens all apps.",
            )
        }
        item {
            SwitchRow("Sideways home pages", null, p.enabled) { on ->
                repo.update { s ->
                    // Turning pages on for the first time: keep the dock on every page.
                    val blocks = if (on && s.homeBlocks.none { it.pinned }) {
                        s.homeBlocks.map { if (it.type == BlockType.DOCK) it.copy(pinned = true) else it }
                    } else s.homeBlocks
                    s.copy(pages = s.pages.copy(enabled = on), homeBlocks = blocks)
                }
            }
        }
        if (!p.enabled) return@SettingsScaffold

        section("Pages")
        item { SwitchRow("Today page", "Widgets page on the left, like the iPhone Today view", p.today) { on -> upd { it.copy(today = on) } } }
        if (p.today) item { NavRow(Icons.Rounded.Today, "Edit Today page", "${settings.todayBlocks.count { it.enabled }} blocks") { nav.push("today") } }
        item { SwitchRow("App Library", "iPhone-style smart groups after the last page", p.library) { on -> upd { it.copy(library = on) } } }
        item {
            SliderRow("Pages of apps", p.appPages.toFloat(), 0f..8f, steps = 7, label = { it.toInt().toString() }) { v -> upd { it.copy(appPages = v.toInt()) } }
        }

        section("App pages")
        item { SliderRow("Columns", p.columns.toFloat(), 3f..6f, steps = 2, label = { it.toInt().toString() }) { v -> upd { it.copy(columns = v.toInt()) } } }
        item { SliderRow("Rows", p.rows.toFloat(), 3f..8f, steps = 4, label = { it.toInt().toString() }) { v -> upd { it.copy(rows = v.toInt()) } } }
        item { SwitchRow("Show app names", null, p.showLabels) { on -> upd { it.copy(showLabels = on) } } }
        item {
            ChipsRow("Order", listOf("usage" to "Most used", "name" to "A–Z", "recent" to "Newest"), p.sort) { v -> upd { it.copy(sort = v) } }
        }
        item {
            ChipsRow("Page indicator", listOf("auto" to "Automatic", "dots" to "Dots", "none" to "None"), p.indicator) { v -> upd { it.copy(indicator = v) } }
        }
        if (p.removed.isNotEmpty()) item {
            NavRow(Icons.Rounded.AutoAwesome, "Put back ${p.removed.size} removed apps", "Apps you took off the home pages") { upd { it.copy(removed = emptySet()) } }
        }
        item {
            InfoText(
                "Tip: long-press an app on a page and choose \"Remove from home pages\" to keep it only in the app drawer. " +
                    "In the home screen editor, \"Keep on every page\" pins a block (like the dock or search pill) to the bottom of every page.",
            )
        }
        item { NavRow(Icons.Rounded.Widgets, "Edit main page", "Blocks on your main home page") { nav.push("home") } }
    }
}
