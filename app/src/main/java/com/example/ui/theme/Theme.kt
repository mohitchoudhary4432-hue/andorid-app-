package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AegisColorScheme = darkColorScheme(
    primary = AegisPrimary,
    onPrimary = Color.Black,
    primaryContainer = AegisPrimary.copy(alpha = 0.2f),
    onPrimaryContainer = AegisPrimary,
    secondary = AegisSecondary,
    onSecondary = Color.Black,
    secondaryContainer = AegisSecondary.copy(alpha = 0.2f),
    onSecondaryContainer = AegisSecondary,
    tertiary = AegisTertiary,
    onTertiary = Color.Black,
    background = AegisBackground,
    onBackground = AegisTextPrimary,
    surface = AegisSurface,
    onSurface = AegisTextPrimary,
    surfaceVariant = AegisSurfaceElevated,
    onSurfaceVariant = AegisTextPrimary,
    outline = AegisBorder,
    error = AegisError,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(), // We force Aegis Slate theme style
    dynamicColor: Boolean = false,              // We disable dynamic system light theme to keep Aegis signature premium look
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AegisColorScheme,
        typography = Typography,
        content = content
    )
}
