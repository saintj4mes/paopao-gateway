package com.vernu.sms.ui.theme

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// PaoPao Connect Plum & Linen v2 palette — matches Branch Studio & Storefront Dashboard.
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF70405C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5EDF2),
    onPrimaryContainer = Color(0xFF352A35),
    secondary = Color(0xFF216347),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDF7F0),
    onSecondaryContainer = Color(0xFF164A34),
    background = Color(0xFFFAF5F4),
    onBackground = Color(0xFF352A35),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF352A35),
    surfaceVariant = Color(0xFFF5EEF2),
    onSurfaceVariant = Color(0xFF695965),
    outline = Color(0xFFA68F9C),
    outlineVariant = Color(0xFFDFD2D9),
    error = Color(0xFFA12C43),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF9FB),
    surfaceContainer = Color(0xFFF7F0F3),
    surfaceContainerHigh = Color(0xFFF2E8EE),
    surfaceContainerHighest = Color(0xFFEDE1E8),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE7B8D2),
    onPrimary = Color(0xFF3E1C30),
    primaryContainer = Color(0xFF5A314A),
    onPrimaryContainer = Color(0xFFF8E6F0),
    secondary = Color(0xFF8FD3B3),
    onSecondary = Color(0xFF0E3826),
    secondaryContainer = Color(0xFF1A4F38),
    onSecondaryContainer = Color(0xFFD9F3E5),
    background = Color(0xFF1D171C),
    onBackground = Color(0xFFF4ECF0),
    surface = Color(0xFF261E24),
    onSurface = Color(0xFFF4ECF0),
    surfaceVariant = Color(0xFF3B2F38),
    onSurfaceVariant = Color(0xFFD0C1CB),
    outline = Color(0xFF9E8A96),
    outlineVariant = Color(0xFF473943),
    error = Color(0xFFFFB3BE),
    surfaceContainerLowest = Color(0xFF181217),
    surfaceContainerLow = Color(0xFF241C22),
    surfaceContainer = Color(0xFF2B2229),
    surfaceContainerHigh = Color(0xFF352A32),
    surfaceContainerHighest = Color(0xFF40333C),
)

@Composable
fun TextbeeTheme(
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
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            // Up to Android 14 the navigation bar stays dark, so its icons stay light there
            if (Build.VERSION.SDK_INT >= 35) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
