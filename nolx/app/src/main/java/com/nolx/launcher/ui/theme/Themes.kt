package com.nolx.launcher.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nolx.launcher.R
import com.nolx.launcher.data.LauncherSettings

/** How blocks are boxed: FROST is an iPhone-style translucent card, DOTTED a dot-matrix outline. */
enum class PanelStyle { NONE, SOLID, GLASS, NEON, BRACKETS, FROST, DOTTED }

@Immutable
data class NolxTheme(
    val id: String,
    val name: String,
    val tagline: String,
    val background: Color,
    val surface: Color,
    val accent: Color,
    val accent2: Color,
    val text: Color,
    val textDim: Color,
    val isLight: Boolean,
    val displayFont: FontFamily,
    val bodyFont: FontFamily,
    val corner: Dp,
    val panel: PanelStyle,
    val glow: Boolean,
    val uppercaseLabels: Boolean,
    val defaultEffect: String,
)

object Fonts {
    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    val orbitron = FontFamily(
        Font(R.font.orbitron, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.orbitron, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
    )
    val rajdhani = FontFamily(
        Font(R.font.rajdhani_medium, FontWeight.Normal),
        Font(R.font.rajdhani_bold, FontWeight.Bold),
    )
    val shareTech = FontFamily(Font(R.font.sharetech_mono, FontWeight.Normal))

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    val spaceGrotesk = FontFamily(
        Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(420))),
        Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
    val audiowide = FontFamily(Font(R.font.audiowide, FontWeight.Normal))

    val inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_semibold, FontWeight.Bold),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
    )
    val doto = FontFamily(Font(R.font.doto_bold, FontWeight.Normal), Font(R.font.doto_bold, FontWeight.Bold))

    val all = listOf(
        "theme" to "Theme default",
        "inter" to "Inter",
        "doto" to "Doto (dot matrix)",
        "orbitron" to "Orbitron",
        "rajdhani" to "Rajdhani",
        "sharetech" to "Share Tech Mono",
        "grotesk" to "Space Grotesk",
        "audiowide" to "Audiowide",
        "sans" to "System sans",
        "serif" to "Serif",
        "mono" to "Monospace",
    )

    fun byId(id: String): FontFamily? = when (id) {
        "orbitron" -> orbitron
        "rajdhani" -> rajdhani
        "sharetech" -> shareTech
        "grotesk" -> spaceGrotesk
        "audiowide" -> audiowide
        "inter" -> inter
        "doto" -> doto
        "sans" -> FontFamily.SansSerif
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> null
    }
}

object Themes {
    val neon = NolxTheme(
        id = "neon", name = "Neon Cyberpunk", tagline = "Black glass, electric cyan, hot magenta",
        background = Color(0xFF04020A), surface = Color(0xFF0C0A1A), accent = Color(0xFF00F0FF), accent2 = Color(0xFFFF2BD6),
        text = Color(0xFFE6FBFF), textDim = Color(0xFF7FA3B5), isLight = false,
        displayFont = Fonts.orbitron, bodyFont = Fonts.rajdhani, corner = 6.dp, panel = PanelStyle.NEON,
        glow = true, uppercaseLabels = true, defaultEffect = "scanlines",
    )
    val tactical = NolxTheme(
        id = "tactical", name = "Tactical HUD", tagline = "Military display, amber readouts, sharp corners",
        background = Color(0xFF050705), surface = Color(0xFF0D120D), accent = Color(0xFFFFB000), accent2 = Color(0xFF7CFF4F),
        text = Color(0xFFF2EBD9), textDim = Color(0xFF8C8A78), isLight = false,
        displayFont = Fonts.shareTech, bodyFont = Fonts.shareTech, corner = 0.dp, panel = PanelStyle.BRACKETS,
        glow = false, uppercaseLabels = true, defaultEffect = "grid",
    )
    val glass = NolxTheme(
        id = "glass", name = "Frosted Glass", tagline = "Soft translucent panels over your wallpaper",
        background = Color(0xFF0B0E16), surface = Color(0x26FFFFFF), accent = Color(0xFF9CC2FF), accent2 = Color(0xFFFFC2E2),
        text = Color(0xFFFFFFFF), textDim = Color(0xCCDDE4F0), isLight = false,
        displayFont = Fonts.spaceGrotesk, bodyFont = Fonts.spaceGrotesk, corner = 28.dp, panel = PanelStyle.GLASS,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )
    val mono = NolxTheme(
        id = "mono", name = "Minimal Mono", tagline = "Pure black, white type, nothing extra",
        background = Color(0xFF000000), surface = Color(0xFF111111), accent = Color(0xFFFFFFFF), accent2 = Color(0xFF9E9E9E),
        text = Color(0xFFFFFFFF), textDim = Color(0xFF8A8A8A), isLight = false,
        displayFont = FontFamily.SansSerif, bodyFont = FontFamily.SansSerif, corner = 16.dp, panel = PanelStyle.NONE,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )
    val synth = NolxTheme(
        id = "synth", name = "Retro Wave", tagline = "Sunset pink, purple night, 80s arcade",
        background = Color(0xFF0E0420), surface = Color(0xFF1C0B36), accent = Color(0xFFFF4FD8), accent2 = Color(0xFFFFB347),
        text = Color(0xFFFFF0FB), textDim = Color(0xFFB79AD0), isLight = false,
        displayFont = Fonts.audiowide, bodyFont = Fonts.rajdhani, corner = 14.dp, panel = PanelStyle.NEON,
        glow = true, uppercaseLabels = true, defaultEffect = "grid",
    )
    val crimson = NolxTheme(
        id = "crimson", name = "Crimson Carbon", tagline = "Carbon black with race-red accents",
        background = Color(0xFF070707), surface = Color(0xFF151515), accent = Color(0xFFFF1E3C), accent2 = Color(0xFFFFFFFF),
        text = Color(0xFFF5F5F5), textDim = Color(0xFF9A9A9A), isLight = false,
        displayFont = Fonts.rajdhani, bodyFont = Fonts.rajdhani, corner = 10.dp, panel = PanelStyle.SOLID,
        glow = false, uppercaseLabels = true, defaultEffect = "none",
    )
    val paper = NolxTheme(
        id = "paper", name = "Minimal Light", tagline = "Clean off-white, black type",
        background = Color(0xFFF4F2EE), surface = Color(0xFFFFFFFF), accent = Color(0xFF111111), accent2 = Color(0xFF6B6B6B),
        text = Color(0xFF111111), textDim = Color(0xFF6B6B6B), isLight = true,
        displayFont = Fonts.spaceGrotesk, bodyFont = Fonts.spaceGrotesk, corner = 18.dp, panel = PanelStyle.SOLID,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )

    val island = NolxTheme(
        id = "island", name = "Island", tagline = "iPhone style: frosted cards, full-colour icons, big widgets",
        background = Color(0xFF000000), surface = Color(0x33FFFFFF), accent = Color(0xFF0A84FF), accent2 = Color(0xFFFF453A),
        text = Color(0xFFFFFFFF), textDim = Color(0xD9EBEBF5), isLight = false,
        displayFont = Fonts.inter, bodyFont = Fonts.inter, corner = 24.dp, panel = PanelStyle.FROST,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )
    val oneui = NolxTheme(
        id = "oneui", name = "One UI", tagline = "Samsung style: big clock, soft frosted cards, blue accents",
        background = Color(0xFF000000), surface = Color(0x40FFFFFF), accent = Color(0xFF3E91FF), accent2 = Color(0xFF4CD964),
        text = Color(0xFFFFFFFF), textDim = Color(0xCCF2F2F2), isLight = false,
        displayFont = FontFamily.SansSerif, bodyFont = FontFamily.SansSerif, corner = 26.dp, panel = PanelStyle.FROST,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )
    val dot = NolxTheme(
        id = "dot", name = "Dot Matrix", tagline = "Black, white and one red dot. Pixel-dot type",
        background = Color(0xFF000000), surface = Color(0xFF0E0E0E), accent = Color(0xFFFF2B2B), accent2 = Color(0xFFFFFFFF),
        text = Color(0xFFFFFFFF), textDim = Color(0xFF9A9A9A), isLight = false,
        displayFont = Fonts.doto, bodyFont = Fonts.shareTech, corner = 22.dp, panel = PanelStyle.DOTTED,
        glow = false, uppercaseLabels = true, defaultEffect = "none",
    )
    val metro = NolxTheme(
        id = "metro", name = "Metro Tiles", tagline = "Flat colour tiles, sharp squares, clean type",
        background = Color(0xFF000000), surface = Color(0xFF1F1F1F), accent = Color(0xFF1BA1E2), accent2 = Color(0xFFF09609),
        text = Color(0xFFFFFFFF), textDim = Color(0xFFB0B0B0), isLight = false,
        displayFont = Fonts.inter, bodyFont = Fonts.inter, corner = 0.dp, panel = PanelStyle.SOLID,
        glow = false, uppercaseLabels = false, defaultEffect = "none",
    )

    private fun you(context: Context): NolxTheme {
        val base = NolxTheme(
            id = "you", name = "Material You", tagline = "Colours taken from your wallpaper",
            background = Color(0xFF101318), surface = Color(0xFF1D2128), accent = Color(0xFFA8C7FA), accent2 = Color(0xFFD0BCFF),
            text = Color(0xFFE2E2E9), textDim = Color(0xFFC4C6D0), isLight = false,
            displayFont = FontFamily.SansSerif, bodyFont = FontFamily.SansSerif, corner = 24.dp, panel = PanelStyle.SOLID,
            glow = false, uppercaseLabels = false, defaultEffect = "none",
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return base
        return try {
            val cs = dynamicDarkColorScheme(context)
            base.copy(
                background = cs.background, surface = cs.surfaceContainerHigh, accent = cs.primary, accent2 = cs.tertiary,
                text = cs.onSurface, textDim = cs.onSurfaceVariant,
            )
        } catch (_: Exception) {
            base
        }
    }

    val ids = listOf("neon", "island", "oneui", "you", "dot", "metro", "tactical", "glass", "synth", "crimson", "mono", "paper")

    fun byId(id: String, context: Context): NolxTheme = when (id) {
        "tactical" -> tactical
        "island" -> island
        "oneui" -> oneui
        "dot" -> dot
        "metro" -> metro
        "glass" -> glass
        "mono" -> mono
        "synth" -> synth
        "crimson" -> crimson
        "paper" -> paper
        "you" -> you(context)
        else -> neon
    }

    /** The theme with the user's accent and font choices applied. */
    fun resolve(settings: LauncherSettings, context: Context): NolxTheme {
        var t = byId(settings.themeId, context)
        settings.accent?.let { t = t.copy(accent = Color(it.toInt())) }
        Fonts.byId(settings.fontId)?.let { t = t.copy(displayFont = it, bodyFont = it) }
        return t
    }

    val accentPalette = listOf(
        0xFF00F0FF, 0xFFFF2BD6, 0xFF7CFF4F, 0xFFFFB000, 0xFFFF1E3C, 0xFF8A5CFF,
        0xFF2979FF, 0xFFFF6D00, 0xFF00E5A0, 0xFFFFEA00, 0xFFFFFFFF, 0xFFFF80AB,
    )
}

val LocalNolxTheme = staticCompositionLocalOf { Themes.neon }

fun Color.argb(): Int = toArgb()
