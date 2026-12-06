package com.nolx.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle

fun NolxTheme.opaqueSurface(): Color =
    if (surface.alpha < 0.99f) surface.compositeOver(Color(0xFF151A24)) else surface

@Composable
fun NolxThemeProvider(theme: NolxTheme, content: @Composable () -> Unit) {
    val scheme = remember(theme) {
        val surf = theme.opaqueSurface()
        val onAccent = if (theme.accent.red * 0.3f + theme.accent.green * 0.59f + theme.accent.blue * 0.11f > 0.55f) Color.Black else Color.White
        if (theme.isLight) {
            lightColorScheme(
                primary = theme.accent, onPrimary = onAccent, secondary = theme.accent2, tertiary = theme.accent2,
                background = theme.background, onBackground = theme.text, surface = surf, onSurface = theme.text,
                surfaceVariant = surf, onSurfaceVariant = theme.textDim, surfaceContainer = surf, surfaceContainerHigh = surf,
                surfaceContainerHighest = surf, surfaceContainerLow = surf, outline = theme.textDim,
                primaryContainer = theme.accent.copy(alpha = 0.2f).compositeOver(surf), onPrimaryContainer = theme.text,
                secondaryContainer = theme.accent.copy(alpha = 0.18f).compositeOver(surf), onSecondaryContainer = theme.text,
            )
        } else {
            darkColorScheme(
                primary = theme.accent, onPrimary = onAccent, secondary = theme.accent2, tertiary = theme.accent2,
                background = theme.background, onBackground = theme.text, surface = surf, onSurface = theme.text,
                surfaceVariant = theme.accent.copy(alpha = 0.08f).compositeOver(surf), onSurfaceVariant = theme.textDim,
                surfaceContainer = surf, surfaceContainerHigh = theme.accent.copy(alpha = 0.05f).compositeOver(surf),
                surfaceContainerHighest = theme.accent.copy(alpha = 0.1f).compositeOver(surf), surfaceContainerLow = surf,
                outline = theme.textDim.copy(alpha = 0.6f), outlineVariant = theme.textDim.copy(alpha = 0.25f),
                primaryContainer = theme.accent.copy(alpha = 0.22f).compositeOver(surf), onPrimaryContainer = theme.text,
                secondaryContainer = theme.accent.copy(alpha = 0.18f).compositeOver(surf), onSecondaryContainer = theme.text,
            )
        }
    }
    val typography = remember(theme) {
        val base = Typography()
        fun TextStyle.b() = copy(fontFamily = theme.bodyFont)
        fun TextStyle.d() = copy(fontFamily = theme.displayFont)
        base.copy(
            displayLarge = base.displayLarge.d(), displayMedium = base.displayMedium.d(), displaySmall = base.displaySmall.d(),
            headlineLarge = base.headlineLarge.d(), headlineMedium = base.headlineMedium.d(), headlineSmall = base.headlineSmall.d(),
            titleLarge = base.titleLarge.d(), titleMedium = base.titleMedium.b(), titleSmall = base.titleSmall.b(),
            bodyLarge = base.bodyLarge.b(), bodyMedium = base.bodyMedium.b(), bodySmall = base.bodySmall.b(),
            labelLarge = base.labelLarge.b(), labelMedium = base.labelMedium.b(), labelSmall = base.labelSmall.b(),
        )
    }
    CompositionLocalProvider(LocalNolxTheme provides theme) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
