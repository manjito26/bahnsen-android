package com.bahnseninstitute.android.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val PortalColors = lightColorScheme(
    primary = Portal.Amber,
    onPrimary = Portal.PlayGoldOn,
    primaryContainer = Portal.RowActive,
    onPrimaryContainer = Portal.Ink,
    secondary = Portal.Amber,
    onSecondary = Portal.PlayGoldOn,
    secondaryContainer = Color(0xFFF3E6C8),
    onSecondaryContainer = Portal.Ink,
    tertiary = Portal.Ink,
    onTertiary = Color.White,
    background = Portal.Paper,
    onBackground = Portal.Ink,
    surface = Portal.Panel,
    onSurface = Portal.Ink,
    surfaceVariant = Portal.PanelHead,
    onSurfaceVariant = Portal.Muted,
    outline = Portal.Line,
    error = Portal.Crimson,
    onError = Color.White,
)

@Composable
fun BahnsenTheme(
    lightNavigationIcons: Boolean = true,
    content: @Composable () -> Unit,
) {
    ApplySystemBars(lightNavigationIcons)
    MaterialTheme(
        colorScheme = PortalColors,
        typography = BahnsenTypography,
        content = content,
    )
}

@Composable
fun ApplySystemBars(lightNavigationIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val activity = view.context.findActivity() ?: return@SideEffect
        val window = activity.window
        if (activity is ComponentActivity) {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = if (lightNavigationIcons) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                },
            )
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = AndroidColor.TRANSPARENT
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = lightNavigationIcons
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
