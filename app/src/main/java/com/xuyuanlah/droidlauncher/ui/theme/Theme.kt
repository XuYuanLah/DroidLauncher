package com.xuyuanlah.droidlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * Text-first look over the wallpaper. Colors and light or dark follow the user's [Look]; the
 * settings screen uses the same accent so it previews the choice.
 */
@Composable
fun DroidLauncherTheme(look: Look = LocalLook.current, content: @Composable () -> Unit) {
    val colors = if (look.dark) {
        darkColorScheme(
            primary = look.accent,
            onPrimary = Color.Black,
            background = Color.Transparent,
            onBackground = look.text,
            surface = Color(0xFF1B1F23),
            onSurface = Color.White,
        )
    } else {
        lightColorScheme(
            primary = look.accent,
            onPrimary = Color.White,
            background = Color.Transparent,
            onBackground = look.text,
            surface = Color(0xFFF6F7F8),
            onSurface = Color(0xFF15181B),
        )
    }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
    }
}
