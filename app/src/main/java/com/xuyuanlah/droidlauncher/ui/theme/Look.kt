package com.xuyuanlah.droidlauncher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.FontRepository
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.TextSpec
import com.xuyuanlah.droidlauncher.data.ThemeMode

/** The resolved look: [Style] turned into colors and text styles that the home screen draws with. */
@Immutable
data class Look(
    val style: Style,
    val dark: Boolean,
    val text: Color,
    val dimText: Color,
    val accent: Color,
    val clock: TextStyle,
    val info: TextStyle,
    val label: TextStyle,
    val lyrics: TextStyle,
)

private val DefaultLook = Look(
    style = Style(),
    dark = true,
    text = Color.White,
    dimText = Color.White.copy(alpha = 0.72f),
    accent = Color(0xFFB8C7D9),
    clock = TextStyle(fontSize = 72.sp, fontWeight = FontWeight.Light),
    info = TextStyle(fontSize = 16.sp),
    label = TextStyle(fontSize = 16.sp),
    lyrics = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
)

val LocalLook = staticCompositionLocalOf { DefaultLook }

/** Builds the [Look] for [style]; [fontsVersion] changes when fonts are imported or deleted. */
@Composable
fun rememberLook(style: Style, fonts: FontRepository, fontsVersion: Int = 0): Look {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (style.themeMode) {
        ThemeMode.Auto -> systemDark
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }
    return remember(style, dark, fontsVersion) {
        val text = style.textColor?.let { Color(it) } ?: if (dark) Color.White else Color(ContrastLogic.LIGHT_THEME_TEXT)
        val accent = style.accentColor?.let { Color(it) }
            ?: if (style.wallpaperColors) {
                (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
            } else if (dark) {
                Color(ContrastLogic.DARK_ACCENT)
            } else {
                Color(ContrastLogic.LIGHT_ACCENT)
            }
        fun spec(spec: TextSpec) = TextStyle(
            fontFamily = family(spec.font, spec.weight, fonts),
            fontWeight = FontWeight(spec.weight),
            fontSize = spec.size.sp,
            color = text,
        )
        Look(
            style = style,
            dark = dark,
            text = text,
            // ContrastLogic checks this alpha against the backgrounds in its unit tests.
            dimText = text.copy(alpha = ContrastLogic.DIM_ALPHA),
            accent = accent,
            clock = spec(style.clockText),
            info = spec(style.infoText),
            label = spec(style.labelText),
            lyrics = spec(style.lyricsText),
        )
    }
}

/** System families come from Compose; bundled and imported fonts from [FontRepository]. */
fun family(id: String, weight: Int, fonts: FontRepository): FontFamily = when (id) {
    FontIds.SANS -> FontFamily.SansSerif
    FontIds.SERIF -> FontFamily.Serif
    FontIds.MONO -> FontFamily.Monospace
    else -> fonts.typeface(id, weight)?.let { FontFamily(it) } ?: FontFamily.SansSerif
}
