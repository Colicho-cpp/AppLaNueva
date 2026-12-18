package com.tomas.lanueva.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta cálida de panadería (marrón tostado). Los botones de cobro usan colores propios.
private val Light = lightColorScheme(
    primary = Color(0xFF8A4B14),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2),
    onPrimaryContainer = Color(0xFF2E1500),
    secondary = Color(0xFF755846),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCC7),
    onSecondaryContainer = Color(0xFF2B1709),
    tertiary = Color(0xFF606134),
    background = Color(0xFFFFFBF8),
    surface = Color(0xFFFFFBF8),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF1E8),
    surfaceContainer = Color(0xFFFAEBE0),
    surfaceContainerHigh = Color(0xFFF4E5DA),
    surfaceContainerHighest = Color(0xFFEEDFD4),
    error = Color(0xFFBA1A1A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB77C),
    onPrimary = Color(0xFF4C2700),
    primaryContainer = Color(0xFF6C3A00),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFE4BFA8),
    onSecondary = Color(0xFF422B1C),
    secondaryContainer = Color(0xFF5B4130),
    onSecondaryContainer = Color(0xFFFFDCC7),
    tertiary = Color(0xFFC9C893),
    background = Color(0xFF1A120D),
    surface = Color(0xFF1A120D),
    surfaceContainerLowest = Color(0xFF140D08),
    surfaceContainerLow = Color(0xFF231A14),
    surfaceContainer = Color(0xFF271E18),
    surfaceContainerHigh = Color(0xFF322822),
    surfaceContainerHighest = Color(0xFF3D332C),
)

/** Colores de los botones de cobro: el celeste de Mercado Pago y un verde "billete". */
object PayColors {
    val transfer = Color(0xFF009EE3)
    val onTransfer = Color.White
    val cash = Color(0xFF2E7D32)
    val onCash = Color.White
}

@Composable
fun LaNuevaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
