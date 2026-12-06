package com.yansheng.lyrico.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

// Native Wear OS Material dark OLED color tokens
object LyricoColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF202124)
    val SurfaceElevated = Color(0xFF2B2D31)
    val Primary = Color(0xFF8AB4F8)
    val PrimaryVariant = Color(0xFF669DF6)
    val OnPrimary = Color(0xFF041E49)
    val Secondary = Color(0xFF81C995)
    val OnSecondary = Color(0xFF072711)
    val Warning = Color(0xFFFDD663)
    val Error = Color(0xFFF28B82)
    val OnError = Color(0xFF3C0806)
    val OnBackground = Color(0xFFFFFFFF)
    val OnSurfaceMuted = Color(0xFFBDC1C6)
}

private val WearColorPalette = Colors(
    primary = LyricoColors.Primary,
    primaryVariant = LyricoColors.PrimaryVariant,
    secondary = LyricoColors.Secondary,
    secondaryVariant = Color(0xFF5BB974),
    error = LyricoColors.Error,
    onPrimary = LyricoColors.OnPrimary,
    onSecondary = LyricoColors.OnSecondary,
    onError = LyricoColors.OnError,
    background = LyricoColors.Background,
    onBackground = LyricoColors.OnBackground,
    surface = LyricoColors.Surface,
    onSurface = LyricoColors.OnBackground,
    onSurfaceVariant = LyricoColors.OnSurfaceMuted
)

@Composable
fun LyricoWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WearColorPalette,
        content = content
    )
}
