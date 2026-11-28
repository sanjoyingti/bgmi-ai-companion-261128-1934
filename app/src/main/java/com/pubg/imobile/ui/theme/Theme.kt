package com.pubg.imobile.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = DeepBlack,
    primaryContainer = AccentGreenDim,
    onPrimaryContainer = TextPrimary,
    secondary = SkyBlue,
    onSecondary = DeepBlack,
    tertiary = Violet,
    onTertiary = DeepBlack,
    background = DeepBlack,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSoft,
    error = DangerRed,
    onError = Color.Black
)

private val LightScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB9F2D5),
    onPrimaryContainer = LightText,
    secondary = Color(0xFF1177A8),
    onSecondary = Color.White,
    background = LightSurface,
    onBackground = LightText,
    surface = LightSurface2,
    onSurface = LightText,
    surfaceVariant = Color(0xFFE6EAEE),
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = Color(0xFFB3261E),
    onError = Color.White
)

@Composable
fun CompanionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = scheme.background.toArgb()
            window.navigationBarColor = scheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = CompanionTypography,
        content = content
    )
}
