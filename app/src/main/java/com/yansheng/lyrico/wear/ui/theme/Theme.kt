package com.yansheng.lyrico.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

object LyricoColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF141820)
    val SurfaceElevated = Color(0xFF1E2633)
    val Primary = Color(0xFF38BDF8)
    val PrimaryVariant = Color(0xFF0284C7)
    val Secondary = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)
    val OnBackground = Color(0xFFF8FAFC)
    val OnSurfaceMuted = Color(0xFF94A3B8)
}

private val WearColorPalette = Colors(
    primary = LyricoColors.Primary,
    primaryVariant = LyricoColors.PrimaryVariant,
    secondary = LyricoColors.Secondary,
    secondaryVariant = Color(0xFF16A34A),
    error = LyricoColors.Error,
    onPrimary = Color(0xFF00141E),
    onSecondary = Color(0xFF001A09),
    onError = Color(0xFFFFFFFF),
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
