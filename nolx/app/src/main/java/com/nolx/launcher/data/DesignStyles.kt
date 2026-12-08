package com.nolx.launcher.data

/**
 * Complete looks. A style sets the theme, home layout, icons, app drawer and wallpaper in one go;
 * every part can still be changed on its own afterwards.
 */
data class DesignStyle(
    val id: String,
    val name: String,
    val tagline: String,
    val themeId: String,
    val preset: String,
    val iconStyle: String,
    val iconShape: String,
    val iconSize: Int,
    val drawerLayout: String,
    val drawerColumns: Int,
    val searchAtBottom: Boolean,
    val wallpaperDim: Float,
    val bgEffect: String,
    val wallpaper: String,
    /** App drawer background opacity; lower lets the (blurred) wallpaper show through. */
    val drawerAlpha: Float = 0.92f,
    val blurDrawer: Boolean = false,
    /** Sideways home pages; off for the dashboard-type styles. */
    val pages: PagesConfig = PagesConfig(),
    val dynamicIsland: Boolean = false,
    val drawerRows: Int = 6,
    /** What this style shows over other apps when the user allows it. */
    val overlays: OverlayConfig = OverlayConfig(),
    /** Exact proportions of a real phone's home screen, see [PhoneGrids]. */
    val phoneGrid: String = "",
)

object DesignStyles {
    val all = listOf(
        DesignStyle("neon", "Neon HUD", "Cyberpunk dashboard with live system stats", "neon", "hud",
            "themed", "squircle", 54, "pages", 4, true, 0.3f, "scanlines", "neon_grid", overlays = OverlayConfig(ring = true, edgeLighting = true)),
        DesignStyle("island", "iPhone", "Dynamic Island, swipe-able pages, Today view, App Library, glass dock", "island", "island",
            "glass", "ios", 70, "library", 4, false, 0f, "none", "island_flow", drawerAlpha = 0.45f, blurDrawer = true,
            pages = PagesConfig(enabled = true, today = true, library = true, appPages = 2, columns = 4, rows = 6, indicator = "auto"),
            dynamicIsland = true, overlays = OverlayConfig(island = true, controlPanel = "ios"), phoneGrid = "iphone"),
        DesignStyle("oneui", "Galaxy", "Samsung One UI: big clock, home pages, dock and page dots", "oneui", "oneui",
            "original", "oneui", 70, "pages", 4, true, 0.05f, "none", "oneui_bloom", drawerAlpha = 0.55f, blurDrawer = true,
            pages = PagesConfig(enabled = true, today = false, library = false, appPages = 2, columns = 4, rows = 6, indicator = "dots"), overlays = OverlayConfig(edgePanel = true, edgeLighting = true, controlPanel = "oneui"), phoneGrid = "galaxy"),
        DesignStyle("pixel", "Pixel", "Clean Material You, colours from the wallpaper", "you", "pixel",
            "original", "circle", 56, "pages", 5, false, 0.05f, "none", "you_sage",
            pages = PagesConfig(enabled = true, today = true, library = false, appPages = 1, columns = 5, rows = 5, indicator = "dots")),
        DesignStyle("dot", "Dot Matrix", "Black and white, dot type, one red dot", "dot", "dot",
            "mono", "circle", 52, "alphabet", 4, true, 0f, "none", "dot_grid", overlays = OverlayConfig(ring = true)),
        DesignStyle("metro", "Metro", "Flat colour tiles and clean type", "metro", "metro",
            "original", "square", 54, "list", 4, false, 0.2f, "none", "metro_cobalt", overlays = OverlayConfig(edgePanel = true)),
        DesignStyle("tactical", "Tactical", "Amber military display with brackets", "tactical", "hud",
            "neon", "square", 52, "tabs", 4, true, 0.25f, "grid", "tactical_radar", overlays = OverlayConfig(ring = true)),
        DesignStyle("synth", "Retro Wave", "80s sunset, neon grid, music up front", "synth", "music",
            "neon", "teardrop", 54, "pages", 4, true, 0.15f, "none", "synth_sun", overlays = OverlayConfig(ring = true, edgeLighting = true)),
        DesignStyle("glass", "Frosted", "Soft glass panels over colour", "glass", "classic",
            "original", "rounded", 56, "folders", 4, true, 0.05f, "none", "glass_aurora", drawerAlpha = 0.55f, blurDrawer = true),
        DesignStyle("crimson", "Carbon", "Race dashboard: big clock, gauges, red accents", "crimson", "race",
            "themed", "rounded", 54, "tabs", 4, true, 0.2f, "none", "crimson_silk", overlays = OverlayConfig(ring = true, edgeLighting = true)),
        DesignStyle("minimal", "Minimal", "Just text. Nothing else", "mono", "minimal",
            "mono", "circle", 50, "list", 4, true, 0f, "none", "mono_black"),
        DesignStyle("paper", "Light", "Bright paper look with black type", "paper", "focus",
            "mono", "circle", 52, "alphabet", 4, true, 0f, "none", "paper_circle"),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** Names of what [style] shows over other apps, e.g. "Dynamic Island". */
    fun overlayNames(style: DesignStyle): List<String> = buildList {
        if (style.overlays.island) add("Dynamic Island")
        if (style.overlays.ring) add("camera ring")
        if (style.overlays.edgePanel) add("edge panel")
        if (style.overlays.edgeLighting) add("edge lighting")
        if (style.overlays.controlPanel == "ios") add("Control Center")
        if (style.overlays.controlPanel == "oneui") add("Quick panel")
    }

    /** Settings with [style] applied. Hidden/renamed apps, gestures and other personal choices are kept. */
    fun apply(s: LauncherSettings, style: DesignStyle, everywhere: Boolean = true): LauncherSettings {
        val preset = if (style.preset == "music" && !Edition.full) "hud" else style.preset
        return s.copy(
            styleId = style.id,
            themeId = style.themeId,
            accent = null,
            fontId = "theme",
            iconStyle = style.iconStyle,
            iconShape = style.iconShape,
            iconSize = style.iconSize,
            homeBlocks = Presets.byId(preset),
            todayBlocks = Presets.today(),
            pages = style.pages.copy(removed = s.pages.removed),
            dynamicIsland = style.dynamicIsland,
            phoneGrid = style.phoneGrid,
            overlays = if (everywhere) {
                s.overlays.copy(island = style.overlays.island, ring = style.overlays.ring,
                    edgePanel = style.overlays.edgePanel, edgeLighting = style.overlays.edgeLighting,
                    controlPanel = style.overlays.controlPanel, panelFromApps = true)
            } else {
                // The panel still opens on the home screen; just not over other apps.
                s.overlays.copy(island = false, ring = false, edgePanel = false, edgeLighting = false,
                    controlPanel = style.overlays.controlPanel, panelFromApps = false)
            },
            drawer = s.drawer.copy(
                layout = style.drawerLayout, columns = style.drawerColumns, rows = style.drawerRows,
                searchAtBottom = style.searchAtBottom, backgroundAlpha = style.drawerAlpha,
            ),
            blurDrawer = style.blurDrawer,
            wallpaperDim = style.wallpaperDim,
            bgEffect = style.bgEffect,
        )
    }
}
