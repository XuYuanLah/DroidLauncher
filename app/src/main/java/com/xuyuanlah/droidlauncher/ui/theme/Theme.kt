package com.xuyuanlah.droidlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Text-first look over the wallpaper. Fonts, colors and light/dark come from settings in a later PR;
 * until then this is the single default style.
 */
private val LauncherColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Transparent,
    onBackground = Color.White,
    surface = Color(0xFF1B1F23),
    onSurface = Color.White,
)

@Composable
fun DroidLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LauncherColors, typography = Typography(), content = content)
}
