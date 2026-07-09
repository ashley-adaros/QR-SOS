package com.sosmoto.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = HazardAmber,
    onPrimary = PaperSurface,
    secondary = EmergencyRed,
    onSecondary = PaperSurface,
    error = EmergencyRed,
    background = Paper,
    surface = PaperSurface,
    onBackground = InkOnPaper,
    onSurface = InkOnPaper,
    surfaceVariant = InkOnPaper.copy(alpha = 0.06f),
    onSurfaceVariant = InkSoftOnPaper
)

private val DarkColors = darkColorScheme(
    primary = HazardAmberDark,
    onPrimary = Asphalt,
    secondary = EmergencyRedDark,
    onSecondary = Asphalt,
    error = EmergencyRedDark,
    background = Asphalt,
    surface = AsphaltSurface,
    onBackground = InkOnAsphalt,
    onSurface = InkOnAsphalt,
    surfaceVariant = InkOnAsphalt.copy(alpha = 0.06f),
    onSurfaceVariant = InkSoftOnAsphalt
)

@Composable
fun SosMotoTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        content = content
    )
}
