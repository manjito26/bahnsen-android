package com.bahnseninstitute.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PortalColors = lightColorScheme(
    primary = Portal.Crimson,
    onPrimary = Color.White,
    primaryContainer = Portal.CrimsonSoft,
    onPrimaryContainer = Portal.Crimson,
    secondary = Portal.Amber,
    onSecondary = Portal.Ink,
    secondaryContainer = Color(0xFFF3E6C8),
    onSecondaryContainer = Portal.Ink,
    tertiary = Portal.Ink,
    onTertiary = Color.White,
    background = Portal.Paper,
    onBackground = Portal.Ink,
    surface = Portal.Panel,
    onSurface = Portal.Ink,
    surfaceVariant = Color(0xFFF5F5F5),
    onSurfaceVariant = Portal.Muted,
    outline = Portal.Line,
    error = Portal.Crimson,
    onError = Color.White,
)

@Composable
fun BahnsenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PortalColors,
        typography = BahnsenTypography,
        content = content,
    )
}
