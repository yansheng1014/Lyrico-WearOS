package com.yansheng.lyrico.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Wear OS Material 3 Expressive dark OLED color tokens (matching WearRipple M3 aesthetic)
object LyricoColors {
    val Background = Color(0xFF000000)
    val SurfaceContainer = Color(0xFF1D2024)
    val SurfaceContainerHigh = Color(0xFF272B30)
    val Primary = Color(0xFFA8C7FA)
    val OnPrimary = Color(0xFF062E6F)
    val PrimaryContainer = Color(0xFF0842A0)
    val OnPrimaryContainer = Color(0xFFD3E3FD)
    val Secondary = Color(0xFF81C995)
    val OnSecondary = Color(0xFF072711)
    val Warning = Color(0xFFFDD663)
    val Error = Color(0xFFF2B8B5)
    val OnError = Color(0xFF601410)
    val OnBackground = Color(0xFFE8EAED)
    val OnSurfaceVariant = Color(0xFFBDC1C6)
}

private val LyricoM3ColorScheme = ColorScheme(
    primary = LyricoColors.Primary,
    onPrimary = LyricoColors.OnPrimary,
    primaryContainer = LyricoColors.PrimaryContainer,
    onPrimaryContainer = LyricoColors.OnPrimaryContainer,
    secondary = LyricoColors.Secondary,
    onSecondary = LyricoColors.OnSecondary,
    error = LyricoColors.Error,
    onError = LyricoColors.OnError,
    background = LyricoColors.Background,
    onBackground = LyricoColors.OnBackground,
    surfaceContainerLow = Color(0xFF15181B),
    surfaceContainer = LyricoColors.SurfaceContainer,
    surfaceContainerHigh = LyricoColors.SurfaceContainerHigh,
    onSurface = LyricoColors.OnBackground,
    onSurfaceVariant = LyricoColors.OnSurfaceVariant
)

@Composable
fun LyricoWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LyricoM3ColorScheme,
        content = content
    )
}
