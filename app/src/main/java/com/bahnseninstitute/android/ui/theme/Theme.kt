package com.bahnseninstitute.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Burgundy = Color(0xFF6B2432)
val BurgundyDark = Color(0xFF8E3A4A)
val Gold = Color(0xFFC4A35A)
val Navy = Color(0xFF1F3347)
val Cream = Color(0xFFF6F1E8)
val Ink = Color(0xFF1C1416)

private val LightColors = lightColorScheme(
    primary = Burgundy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3D6DC),
    onPrimaryContainer = Color(0xFF3B0C16),
    secondary = Gold,
    onSecondary = Color(0xFF3B2E0B),
    secondaryContainer = Color(0xFFF3E6C8),
    onSecondaryContainer = Color(0xFF2B2108),
    tertiary = Navy,
    onTertiary = Color.White,
    background = Cream,
    onBackground = Ink,
    surface = Color(0xFFFFFBF6),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE9E0D4),
    onSurfaceVariant = Color(0xFF51443F),
    outline = Color(0xFF83746D),
)

private val DarkColors = darkColorScheme(
    primary = BurgundyDark,
    onPrimary = Color(0xFFFFEDEF),
    primaryContainer = Color(0xFF4E1823),
    onPrimaryContainer = Color(0xFFF8D5DB),
    secondary = Gold,
    onSecondary = Color(0xFF2B2108),
    secondaryContainer = Color(0xFF4A3C16),
    onSecondaryContainer = Color(0xFFF3E6C8),
    tertiary = Color(0xFF9BB6D3),
    onTertiary = Color(0xFF0E1C2A),
    background = Color(0xFF161113),
    onBackground = Color(0xFFF3EBE6),
    surface = Color(0xFF1D181A),
    onSurface = Color(0xFFF3EBE6),
    surfaceVariant = Color(0xFF3A3234),
    onSurfaceVariant = Color(0xFFD4C6C0),
    outline = Color(0xFF9C8C86),
)

@Composable
fun BahnsenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
