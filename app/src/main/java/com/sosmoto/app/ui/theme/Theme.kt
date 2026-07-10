package com.sosmoto.app.ui.theme

import androidx.compose.material3.MaterialTheme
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

// Fijo en claro a propósito: el modo oscuro automático no le gustó al usuario
// en pruebas reales, así que la app ya no sigue el tema del sistema.
@Composable
fun SosMotoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
