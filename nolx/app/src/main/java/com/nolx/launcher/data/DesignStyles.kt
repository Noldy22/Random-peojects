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
)

object DesignStyles {
    val all = listOf(
        DesignStyle("neon", "Neon HUD", "Cyberpunk dashboard with live system stats", "neon", "hud",
            "themed", "squircle", 54, "pages", 4, true, 0.3f, "scanlines", "neon_grid"),
        DesignStyle("island", "Island", "iPhone style: widget card, app grid, glass dock", "island", "island",
            "original", "squircle", 60, "folders", 4, false, 0f, "none", "island_flow", drawerAlpha = 0.5f, blurDrawer = true),
        DesignStyle("pixel", "Pixel", "Clean Material You, colours from the wallpaper", "you", "pixel",
            "original", "circle", 56, "pages", 5, false, 0.05f, "none", "you_sage"),
        DesignStyle("dot", "Dot Matrix", "Black and white, dot type, one red dot", "dot", "dot",
            "mono", "circle", 52, "alphabet", 4, true, 0f, "none", "dot_grid"),
        DesignStyle("metro", "Metro", "Flat colour tiles and clean type", "metro", "metro",
            "original", "square", 54, "list", 4, false, 0.2f, "none", "metro_cobalt"),
        DesignStyle("tactical", "Tactical", "Amber military display with brackets", "tactical", "hud",
            "neon", "square", 52, "tabs", 4, true, 0.25f, "grid", "tactical_radar"),
        DesignStyle("synth", "Retro Wave", "80s sunset, neon grid, music up front", "synth", "music",
            "neon", "teardrop", 54, "pages", 4, true, 0.15f, "none", "synth_sun"),
        DesignStyle("glass", "Frosted", "Soft glass panels over colour", "glass", "classic",
            "original", "rounded", 56, "folders", 4, true, 0.05f, "none", "glass_aurora", drawerAlpha = 0.55f, blurDrawer = true),
        DesignStyle("crimson", "Carbon", "Race dashboard: big clock, gauges, red accents", "crimson", "race",
            "themed", "rounded", 54, "tabs", 4, true, 0.2f, "none", "crimson_silk"),
        DesignStyle("minimal", "Minimal", "Just text. Nothing else", "mono", "minimal",
            "mono", "circle", 50, "list", 4, true, 0f, "none", "mono_black"),
        DesignStyle("paper", "Light", "Bright paper look with black type", "paper", "focus",
            "mono", "circle", 52, "alphabet", 4, true, 0f, "none", "paper_circle"),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** Settings with [style] applied. Hidden/renamed apps, gestures and other personal choices are kept. */
    fun apply(s: LauncherSettings, style: DesignStyle): LauncherSettings {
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
            drawer = s.drawer.copy(
                layout = style.drawerLayout, columns = style.drawerColumns, searchAtBottom = style.searchAtBottom,
                backgroundAlpha = style.drawerAlpha,
            ),
            blurDrawer = style.blurDrawer,
            wallpaperDim = style.wallpaperDim,
            bgEffect = style.bgEffect,
        )
    }
}
