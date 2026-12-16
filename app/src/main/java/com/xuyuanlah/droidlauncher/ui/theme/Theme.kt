package com.xuyuanlah.droidlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.xuyuanlah.droidlauncher.data.ContrastLogic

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
            surface = Color(ContrastLogic.DARK_SURFACE),
            onSurface = Color.White,
        )
    } else {
        lightColorScheme(
            primary = look.accent,
            onPrimary = Color.White,
            background = Color.Transparent,
            onBackground = look.text,
            surface = Color(ContrastLogic.LIGHT_SURFACE),
            onSurface = Color(ContrastLogic.LIGHT_THEME_TEXT),
        )
    }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
    }
}
