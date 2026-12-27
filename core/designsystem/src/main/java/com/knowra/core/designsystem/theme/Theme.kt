package com.knowra.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KnowraColorScheme = darkColorScheme(
    primary = KnowraPrimary,
    onPrimary = KnowraOnPrimary,
    primaryContainer = KnowraPrimaryContainer,
    onPrimaryContainer = KnowraOnPrimaryContainer,
    secondary = KnowraSecondary,
    onSecondary = KnowraOnSecondary,
    secondaryContainer = KnowraSecondaryContainer,
    onSecondaryContainer = KnowraOnSecondaryContainer,
    tertiary = KnowraTertiary,
    onTertiary = KnowraOnTertiary,
    tertiaryContainer = KnowraTertiaryContainer,
    onTertiaryContainer = KnowraOnTertiaryContainer,
    error = KnowraError,
    onError = KnowraOnError,
    errorContainer = KnowraErrorContainer,
    onErrorContainer = KnowraOnErrorContainer,
    background = KnowraBackground,
    onBackground = KnowraOnBackground,
    surface = KnowraSurface,
    onSurface = KnowraOnBackground,
    surfaceVariant = KnowraSurfaceVariant,
    onSurfaceVariant = KnowraOnSurfaceVariant,
    surfaceContainerLowest = KnowraBackground,
    surfaceContainerLow = KnowraSurface,
    surfaceContainer = KnowraSurfaceRaised,
    surfaceContainerHigh = KnowraSurfaceRaised,
    surfaceContainerHighest = KnowraSurfaceVariant,
    surfaceTint = KnowraSurface,
    outline = KnowraOutline,
    outlineVariant = KnowraOutlineVariant
)

@Composable
fun KnowraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KnowraColorScheme,
        typography = KnowraTypography,
        shapes = KnowraShapes,
        content = content
    )
}
