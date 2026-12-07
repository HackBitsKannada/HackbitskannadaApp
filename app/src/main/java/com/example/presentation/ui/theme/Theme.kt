package com.example.presentation.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Vermilion,
    onPrimary = WarmIvory,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = OnVermilionContainer,
    secondary = MutedTeal,
    onSecondary = WarmIvory,
    secondaryContainer = MutedTealContainer,
    onSecondaryContainer = OnMutedTealContainer,
    tertiary = DeepCharcoal,
    onTertiary = WarmIvory,
    background = WarmIvory,
    onBackground = DeepCharcoal,
    surface = WarmIvory,
    onSurface = DeepCharcoal,
    surfaceVariant = SoftStone,
    onSurfaceVariant = MutedCharcoal,
    surfaceContainerLowest = WarmIvory,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = SoftStone,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = StoneSurfaceHigh,
    outline = EditorialOutline,
    outlineVariant = EditorialOutlineVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = SoftCoral,
    onPrimary = DarkCharcoal,
    primaryContainer = SoftCoralContainer,
    onPrimaryContainer = OnSoftCoralContainer,
    secondary = DarkTeal,
    onSecondary = DarkCharcoal,
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = OnDarkTealContainer,
    tertiary = WarmIvory,
    onTertiary = DarkCharcoal,
    background = DarkCharcoal,
    onBackground = WarmIvory,
    surface = DarkCharcoal,
    onSurface = WarmIvory,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkCharcoal,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

@Composable
fun HackBitsKannadaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isKannada: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = hackBitsTypography(isKannada = isKannada),
        shapes = HackBitsShapes,
        content = content,
    )
}
