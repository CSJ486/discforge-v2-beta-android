package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = OpticalPrimaryDark,
    onPrimary = OpticalOnPrimaryDark,
    primaryContainer = OpticalPrimaryContainerDark,
    onPrimaryContainer = OpticalOnPrimaryContainerDark,
    secondary = OpticalSecondaryDark,
    onSecondary = OpticalOnSecondaryDark,
    secondaryContainer = OpticalSecondaryContainerDark,
    onSecondaryContainer = OpticalOnSecondaryContainerDark,
    tertiary = OpticalTertiaryDark,
    onTertiary = OpticalOnTertiaryDark,
    tertiaryContainer = OpticalTertiaryContainerDark,
    onTertiaryContainer = OpticalOnTertiaryContainerDark,
    background = OpticalBackgroundDark,
    onBackground = OpticalOnBackgroundDark,
    surface = OpticalSurfaceDark,
    onSurface = OpticalOnSurfaceDark,
    surfaceVariant = OpticalSurfaceVariantDark,
    onSurfaceVariant = OpticalOnSurfaceVariantDark,
    surfaceContainerLow = OpticalSurfaceContainerLowDark,
    surfaceContainer = OpticalSurfaceContainerDark,
    surfaceContainerHigh = OpticalSurfaceContainerHighDark,
    outline = OpticalOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = OpticalPrimaryLight,
    onPrimary = OpticalOnPrimaryLight,
    primaryContainer = OpticalPrimaryContainerLight,
    onPrimaryContainer = OpticalOnPrimaryContainerLight,
    secondary = OpticalSecondaryLight,
    onSecondary = OpticalOnSecondaryLight,
    secondaryContainer = OpticalSecondaryContainerLight,
    onSecondaryContainer = OpticalOnSecondaryContainerLight,
    tertiary = OpticalTertiaryLight,
    onTertiary = OpticalOnTertiaryLight,
    tertiaryContainer = OpticalTertiaryContainerLight,
    onTertiaryContainer = OpticalOnTertiaryContainerLight,
    background = OpticalBackgroundLight,
    onBackground = OpticalOnBackgroundLight,
    surface = OpticalSurfaceLight,
    onSurface = OpticalOnSurfaceLight,
    surfaceVariant = OpticalSurfaceVariantLight,
    onSurfaceVariant = OpticalOnSurfaceVariantLight,
    surfaceContainerLow = OpticalSurfaceContainerLowLight,
    surfaceContainer = OpticalSurfaceContainerLight,
    surfaceContainerHigh = OpticalSurfaceContainerHighLight,
    outline = OpticalOutlineLight
)

val DiscForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, DARK, LIGHT
}

@Composable
fun DiscForgeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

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
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DiscForgeTypography,
        shapes = DiscForgeShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground
        ) {
            content()
        }
    }
}
