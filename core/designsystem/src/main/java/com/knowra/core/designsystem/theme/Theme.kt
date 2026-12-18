package com.knowra.core.designsystem.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = KnowraDarkPrimary,
    onPrimary = KnowraDarkOnPrimary,
    primaryContainer = KnowraDarkPrimaryContainer,
    onPrimaryContainer = KnowraDarkOnPrimaryContainer,
    secondary = KnowraDarkSecondary,
    onSecondary = KnowraDarkOnSecondary,
    secondaryContainer = KnowraDarkSecondaryContainer,
    onSecondaryContainer = KnowraDarkOnSecondaryContainer,
    tertiary = KnowraDarkTertiary,
    onTertiary = KnowraDarkOnTertiary,
    tertiaryContainer = KnowraDarkTertiaryContainer,
    onTertiaryContainer = KnowraDarkOnTertiaryContainer,
    background = KnowraDarkBackground,
    onBackground = KnowraDarkOnBackground,
    surface = KnowraDarkSurface,
    onSurface = KnowraDarkOnSurface,
    surfaceVariant = KnowraDarkSurfaceVariant,
    onSurfaceVariant = KnowraDarkOnSurfaceVariant,
    outline = KnowraDarkOutline,
    outlineVariant = KnowraDarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = KnowraLightPrimary,
    onPrimary = KnowraLightOnPrimary,
    primaryContainer = KnowraLightPrimaryContainer,
    onPrimaryContainer = KnowraLightOnPrimaryContainer,
    secondary = KnowraLightSecondary,
    onSecondary = KnowraLightOnSecondary,
    secondaryContainer = KnowraLightSecondaryContainer,
    onSecondaryContainer = KnowraLightOnSecondaryContainer,
    tertiary = KnowraLightTertiary,
    onTertiary = KnowraLightOnTertiary,
    tertiaryContainer = KnowraLightTertiaryContainer,
    onTertiaryContainer = KnowraLightOnTertiaryContainer,
    background = KnowraLightBackground,
    onBackground = KnowraLightOnBackground,
    surface = KnowraLightSurface,
    onSurface = KnowraLightOnSurface,
    surfaceVariant = KnowraLightSurfaceVariant,
    onSurfaceVariant = KnowraLightOnSurfaceVariant,
    outline = KnowraLightOutline,
    outlineVariant = KnowraLightOutlineVariant
)

@Composable
fun KnowraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KnowraTypography,
        shapes = KnowraShapes,
        content = content
    )
}
