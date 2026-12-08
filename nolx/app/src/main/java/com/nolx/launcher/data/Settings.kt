package com.nolx.launcher.data

import kotlinx.serialization.Serializable
import java.util.UUID

/** Everything the user can customise. Stored as JSON; unknown or broken values fall back to defaults. */
@Serializable
data class LauncherSettings(
    val version: Int = 1,
    // ---- Look ----
    val themeId: String = "neon",
    /** ARGB accent override, or null to use the theme's own accent. */
    val accent: Long? = null,
    /** "theme" uses the theme's own font. */
    val fontId: String = "theme",
    /** 0 = show wallpaper as-is, 1 = pure black. */
    val wallpaperDim: Float = 0.45f,
    val bgEffect: String = "none",
    /** Last design style applied (see [DesignStyles]); only used to highlight it in settings. */
    val styleId: String = "neon",
    /** Change the system wallpaper to match when the theme or style changes. */
    val wallpaperAuto: Boolean = true,
    /** Old lock-screen switch (off by default); replaced by [lockMatch]. Kept so old backups load. */
    val wallpaperLock: Boolean = false,
    /** Put the theme's wallpaper on the lock screen too, so it matches the home screen. */
    val lockMatch: Boolean = true,
    /** Bundled wallpaper last applied, or null. */
    val wallpaperId: String? = null,
    /** Bundled wallpaper last put on the lock screen, or null. */
    val lockWallpaperId: String? = null,
    /** iPhone-style black pill around the front camera, showing music, charging and the torch. */
    val dynamicIsland: Boolean = false,
    val blurDrawer: Boolean = false,
    val showStatusBar: Boolean = true,
    val allowRotation: Boolean = false,
    val haptics: Boolean = true,
    val uiScale: Float = 1f,
    // ---- Icons ----
    val iconStyle: String = "themed",
    val iconShape: String = "squircle",
    val iconPack: String? = null,
    val iconSize: Int = 54,
    val showBadges: Boolean = true,
    // ---- Home ----
    val homeBlocks: List<HomeBlock> = Presets.hud(),
    val homePaddingDp: Int = 20,
    /** Sideways home pages (iPhone / Samsung style). */
    val pages: PagesConfig = PagesConfig(),
    /** Blocks on the Today page, left of the main page. */
    val todayBlocks: List<HomeBlock> = Presets.today(),
    /** Features that also show over other apps (island, camera ring, edge panel, edge lighting). */
    val overlays: OverlayConfig = OverlayConfig(),
    /** "iphone" or "galaxy": icon size, grid, labels and dock measured from that phone ("" = free layout). */
    val phoneGrid: String = "",
    /** Set once older iPhone/Galaxy setups have been moved to the measured proportions. */
    val phoneGridMigrated: Boolean = true,
    // ---- Drawer ----
    val drawer: DrawerConfig = DrawerConfig(),
    // ---- Gestures ----
    val gestures: GestureConfig = GestureConfig(),
    // ---- Apps ----
    val hiddenApps: Set<String> = emptySet(),
    val renamedApps: Map<String, String> = emptyMap(),
    val categoryOverrides: Map<String, String> = emptyMap(),
    val onboarded: Boolean = false,
)

@Serializable
data class HomeBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: BlockType = BlockType.SPACER,
    val enabled: Boolean = true,
    val align: Align = Align.START,
    /** Variant id per block type, see [BlockStyles]. */
    val style: String = "",
    val apps: List<String> = emptyList(),
    val actions: List<String> = emptyList(),
    val columns: Int = 4,
    /** Rows of apps for favourites grids. */
    val rows: Int = 2,
    /** Size multiplier. */
    val scale: Float = 1f,
    val text: String = "",
    val use24h: Boolean = false,
    val showSeconds: Boolean = false,
    val showLabels: Boolean = true,
    val panel: Boolean = true,
    val hideWhenIdle: Boolean = false,
    /** For SPACER: 0 = flexible (fills free space). For WIDGET: height. */
    val heightDp: Int = 0,
    val widgetId: Int = -1,
    val widgetProvider: String = "",
    /** With home pages on: stays at the bottom on every page (dock, search pill). */
    val pinned: Boolean = false,
)

/** Theme features that stay on screen over every app. Need "Display over other apps" (or NOLX Gestures in Full). */
@Serializable
data class OverlayConfig(
    /** Dynamic Island in every app. */
    val island: Boolean = false,
    /** Glowing battery ring around the front camera. */
    val ring: Boolean = false,
    /** Samsung-style edge panel: a handle on the side of the screen that slides out your apps. */
    val edgePanel: Boolean = false,
    /** Glow around the screen edges when you plug in or get a notification. */
    val edgeLighting: Boolean = false,
    val lightOnCharge: Boolean = true,
    val lightOnNotification: Boolean = true,
    /** Hide the island and ring while an app is full screen (videos, games). */
    val hideInFullscreen: Boolean = true,
    val panelRight: Boolean = true,
    /** Handle position, 0 = top of the screen, 1 = bottom. */
    val panelY: Float = 0.3f,
    /** Apps in the edge panel; empty = most used. */
    val panelApps: List<String> = emptyList(),
    /**
     * NOLX's own control panel and notifications, drawn like the phone the style copies:
     * "ios" (Control Center + Notification Center) or "oneui" (Quick panel + notifications). "" = Android's own.
     */
    val controlPanel: String = "",
    /** Also open it from the top of the screen in other apps (needs NOLX Gestures, Full edition). */
    val panelFromApps: Boolean = true,
) {
    /** Features drawn with "Display over other apps". */
    val drawn get() = island || ring || edgePanel || edgeLighting

    /** Anything at all over other apps (the panel's swipe strips need NOLX gestures). */
    val any get() = drawn || (controlPanel.isNotEmpty() && panelFromApps)
}

/** Sideways home pages. The main page holds your blocks; pages of apps, Today and App Library sit around it. */
@Serializable
data class PagesConfig(
    val enabled: Boolean = false,
    /** Widgets page left of the main page. */
    val today: Boolean = true,
    /** iPhone-style App Library after the last page. */
    val library: Boolean = false,
    /** Pages of apps after the main page. */
    val appPages: Int = 2,
    val columns: Int = 4,
    val rows: Int = 6,
    val showLabels: Boolean = true,
    /** "usage", "name" or "recent". */
    val sort: String = "usage",
    /** "auto" (dots or the search pill), "dots", "none". */
    val indicator: String = "auto",
    /** Apps taken off the app pages (still in the app drawer). */
    val removed: Set<String> = emptySet(),
)

@Serializable
enum class BlockType(val label: String, val description: String) {
    CLOCK("Clock", "Time in many styles"),
    DATE("Date", "Today's date"),
    GREETING("Greeting", "Good morning / evening message"),
    SEARCH("Search bar", "Tap to search your apps"),
    STATS("System stats", "Battery, RAM and storage"),
    MUSIC("Now playing", "Music controls (needs notification access)"),
    FAVORITES("Favourite apps", "A grid or list of apps you pick"),
    QUICK_ACTIONS("Quick actions", "Flashlight, camera, lock and more"),
    NOTE("Note", "Your own text: a quote, reminder or motto"),
    WIDGET("Android widget", "Any widget from your installed apps"),
    DOCK("Dock", "Your main apps along the bottom"),
    SPACER("Spacer", "Empty space to push things around"),
}

@Serializable
enum class Align { START, CENTER, END }

@Serializable
data class DrawerConfig(
    val layout: String = "pages",
    val columns: Int = 4,
    val rows: Int = 6,
    val sort: String = "name",
    val searchAtBottom: Boolean = true,
    val autoKeyboard: Boolean = false,
    val showLabels: Boolean = true,
    val showSuggestions: Boolean = true,
    val backgroundAlpha: Float = 0.85f,
    val launchOnEnter: Boolean = true,
    val searchHidden: Boolean = true,
    val webSearch: Boolean = true,
)

@Serializable
data class GestureConfig(
    val swipeUp: String = "drawer",
    val swipeDown: String = "notifications",
    val swipeLeft: String = "none",
    val swipeRight: String = "search",
    val doubleTap: String = if (Edition.full) "lock" else "none",
)

object BlockStyles {
    fun forType(type: BlockType): List<Pair<String, String>> = when (type) {
        BlockType.CLOCK -> listOf(
            "digital" to "Digital", "stacked" to "Stacked", "hud" to "HUD",
            "minimal" to "Minimal", "words" to "Words", "analog" to "Analog", "segment" to "Segment",
            "widget" to "Widget card", "pair" to "Calendar + clock (iPhone)", "oneui" to "Big clock (Samsung)",
        )
        BlockType.DATE -> listOf("full" to "Full", "short" to "Short", "hud" to "HUD", "numeric" to "Numeric", "glance" to "At a glance")
        BlockType.GREETING -> listOf("normal" to "Normal", "big" to "Big", "terminal" to "Terminal")
        BlockType.SEARCH -> listOf("pill" to "Pill", "line" to "Underline", "terminal" to "Terminal", "island" to "Small pill", "material" to "Material bar")
        BlockType.STATS -> listOf("bars" to "Bars", "rings" to "Rings", "compact" to "Compact")
        BlockType.MUSIC -> listOf("card" to "Card", "compact" to "Compact", "minimal" to "Minimal")
        BlockType.FAVORITES -> listOf("grid" to "Icon grid", "list" to "Text list", "row" to "Icon row", "tiles" to "Tiles", "metro" to "Metro tiles")
        BlockType.QUICK_ACTIONS -> listOf("circles" to "Circles", "chips" to "Chips", "bar" to "Bar")
        BlockType.NOTE -> listOf("plain" to "Plain", "quote" to "Quote", "terminal" to "Terminal")
        BlockType.WIDGET -> listOf("plain" to "Plain")
        BlockType.DOCK -> listOf("panel" to "Panel", "flat" to "Flat", "floating" to "Floating", "glass" to "Glass dock")
        BlockType.SPACER -> listOf("space" to "Empty", "line" to "Divider line")
    }

    fun default(type: BlockType) = forType(type).first().first
}

object Presets {
    private val allNames = listOf(
        "hud" to "HUD dashboard",
        "minimal" to "Minimal text",
        "classic" to "Classic grid",
        "focus" to "Focus",
        "music" to "Music lover",
        "island" to "Island (iPhone style)",
        "pixel" to "Pixel",
        "dot" to "Dot matrix",
        "metro" to "Metro tiles",
        "race" to "Race dashboard",
        "oneui" to "One UI (Samsung style)",
    )

    /** The music preset is built around the music card, which only the full edition has. */
    val names get() = if (Edition.full) allNames else allNames.filter { it.first != "music" }

    fun byId(id: String): List<HomeBlock> = when (id) {
        "minimal" -> minimal()
        "classic" -> classic()
        "focus" -> focus()
        "music" -> music()
        "island" -> island()
        "pixel" -> pixel()
        "dot" -> dot()
        "metro" -> metro()
        "race" -> race()
        "oneui" -> oneui()
        else -> hud()
    }

    private fun b(type: BlockType, style: String = BlockStyles.default(type), f: HomeBlock.() -> HomeBlock = { this }) =
        HomeBlock(type = type, style = style).f()

    fun hud() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 24) },
        b(BlockType.CLOCK, "hud") { copy(align = Align.START, showSeconds = true) },
        b(BlockType.DATE, "hud"),
        b(BlockType.SPACER) { copy(heightDp = 16) },
        b(BlockType.STATS, "bars"),
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.MUSIC, "card") { copy(hideWhenIdle = false) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.QUICK_ACTIONS, "circles") {
            copy(align = Align.CENTER, actions = listOf("flashlight", "camera", "wifi", if (Edition.full) "lock" else "alarm", "settings_launcher"))
        },
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.SEARCH, "terminal"),
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.DOCK, "panel") { copy(columns = 5) },
    )

    fun minimal() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 40) },
        b(BlockType.CLOCK, "minimal") { copy(scale = 1.4f) },
        b(BlockType.DATE, "short"),
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "list") { copy(columns = 1, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 40) },
    )

    fun classic() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 16) },
        b(BlockType.CLOCK, "stacked") { copy(align = Align.CENTER) },
        b(BlockType.DATE, "full") { copy(align = Align.CENTER) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "grid") { copy(columns = 4, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.SEARCH, "pill"),
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.DOCK, "flat") { copy(columns = 5) },
    )

    fun focus() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.CLOCK, "words") { copy(align = Align.START) },
        b(BlockType.GREETING, "normal"),
        b(BlockType.SPACER) { copy(heightDp = 16) },
        b(BlockType.NOTE, "quote") { copy(text = "Discipline is choosing between what you want now and what you want most.") },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.DOCK, "floating") { copy(columns = 4) },
    )

    /**
     * iPhone style: two small widgets (calendar and clock) on top, a 4-wide grid of apps,
     * and the Search pill and glass dock pinned to the bottom of every page.
     */
    fun island() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 10) },
        b(BlockType.CLOCK, "pair"),
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "grid") { copy(columns = 4, rows = 4, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.SEARCH, "island") { copy(align = Align.CENTER, pinned = true) },
        b(BlockType.SPACER) { copy(heightDp = 12, pinned = true) },
        b(BlockType.DOCK, "glass") { copy(columns = 4, showLabels = false, pinned = true) },
    )

    /** Samsung One UI: big clock and date, a row of apps, Google-style search bar, dock on every page. */
    fun oneui() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 34) },
        b(BlockType.CLOCK, "oneui") { copy(align = Align.CENTER) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "grid") { copy(columns = 4, rows = 1, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 14) },
        b(BlockType.SEARCH, "material"),
        b(BlockType.SPACER) { copy(heightDp = 6) },
        b(BlockType.DOCK, "flat") { copy(columns = 4, showLabels = false, pinned = true) },
    )

    /** Default Today page: search, a widget card, battery rings, music and quick buttons. */
    fun today() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 8) },
        b(BlockType.SEARCH, "pill"),
        b(BlockType.SPACER) { copy(heightDp = 14) },
        b(BlockType.CLOCK, "widget"),
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.STATS, "rings"),
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.MUSIC, "card") { copy(hideWhenIdle = true) },
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.QUICK_ACTIONS, "circles") {
            copy(align = Align.CENTER, actions = listOf("flashlight", "camera", "wifi", "alarm", "settings_launcher"))
        },
        b(BlockType.SPACER) { copy(heightDp = 0) },
    )

    /** Stock-Pixel feel: date at a glance, a row of apps, dock and a search bar at the bottom. */
    fun pixel() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 28) },
        b(BlockType.DATE, "glance"),
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "grid") { copy(columns = 5, rows = 1, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 10) },
        b(BlockType.DOCK, "flat") { copy(columns = 5, showLabels = false) },
        b(BlockType.SPACER) { copy(heightDp = 14) },
        b(BlockType.SEARCH, "material"),
    )

    /** Dot matrix: big dot-type clock, stats line, text app list and a mono dock. */
    fun dot() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 30) },
        b(BlockType.CLOCK, "stacked") { copy(scale = 1.05f) },
        b(BlockType.DATE, "short"),
        b(BlockType.SPACER) { copy(heightDp = 10) },
        b(BlockType.STATS, "compact"),
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.FAVORITES, "list") { copy(columns = 1, panel = false, scale = 0.9f) },
        b(BlockType.SPACER) { copy(heightDp = 18) },
        b(BlockType.DOCK, "panel") { copy(columns = 4, showLabels = false) },
    )

    /** Metro: time and date, then a wall of colour tiles. */
    fun metro() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 18) },
        b(BlockType.CLOCK, "minimal") { copy(scale = 1.1f) },
        b(BlockType.DATE, "full"),
        b(BlockType.SPACER) { copy(heightDp = 18) },
        b(BlockType.FAVORITES, "metro") { copy(columns = 4, rows = 3, panel = false) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.SEARCH, "line"),
        b(BlockType.SPACER) { copy(heightDp = 8) },
    )

    /** Race dashboard: centred clock, gauge rings, quick chips and a floating dock. */
    fun race() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 24) },
        b(BlockType.CLOCK, "digital") { copy(align = Align.CENTER, scale = 1.15f) },
        b(BlockType.DATE, "short") { copy(align = Align.CENTER) },
        b(BlockType.SPACER) { copy(heightDp = 20) },
        b(BlockType.STATS, "rings"),
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.QUICK_ACTIONS, "chips") { copy(align = Align.CENTER, actions = listOf("flashlight", "camera", "wifi")) },
        b(BlockType.SPACER) { copy(heightDp = 14) },
        b(BlockType.DOCK, "floating") { copy(columns = 5) },
    )

    fun music() = listOf(
        b(BlockType.SPACER) { copy(heightDp = 24) },
        b(BlockType.CLOCK, "segment") { copy(align = Align.CENTER) },
        b(BlockType.DATE, "short") { copy(align = Align.CENTER) },
        b(BlockType.SPACER) { copy(heightDp = 0) },
        b(BlockType.MUSIC, "card"),
        b(BlockType.SPACER) { copy(heightDp = 16) },
        b(BlockType.FAVORITES, "row") { copy(columns = 5, panel = true) },
        b(BlockType.SPACER) { copy(heightDp = 12) },
        b(BlockType.DOCK, "panel") { copy(columns = 5) },
    )
}

object DrawerLayouts {
    val all = listOf(
        "pages" to "Horizontal pages",
        "folders" to "Category folders",
        "tabs" to "Category tabs",
        "alphabet" to "A–Z columns (sideways)",
        "grid" to "Vertical grid",
        "list" to "Text list",
        "library" to "App Library (iPhone)",
    )
    val descriptions = mapOf(
        "library" to "Smart category boxes like the iPhone App Library: tap a big icon to open it, the small ones to see the whole group.",
        "pages" to "Swipe left and right through pages of apps, like a home screen. No vertical scrolling.",
        "folders" to "Apps grouped into smart folders (Social, Games, Media…). Tap a folder to open it.",
        "tabs" to "Swipe sideways between categories, each on its own page.",
        "alphabet" to "Apps in letter columns that scroll sideways. Tap a letter to jump.",
        "grid" to "The classic vertical-scrolling grid.",
        "list" to "A clean list of names, no icons in the way.",
    )
}

object SortModes {
    val all = listOf("name" to "A–Z", "usage" to "Most used", "recent" to "Recently installed")
}

/** The phone control panels NOLX can draw. */
object ControlPanelStyles {
    val all = listOf("" to "Android's own", "ios" to "iPhone", "oneui" to "Galaxy")
    val ids = all.map { it.first }.toSet()

    /** Share of the screen width, from the right edge, where a swipe down opens the controls instead of notifications. */
    fun controlsZone(style: String): Float = if (style == "oneui") 0.25f else 0.38f
}
