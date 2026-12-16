package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.BuiltInThemes
import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every built-in theme with a known background (solid or gradient) keeps its home screen text,
 * dimmed lines included, at WCAG AA (4.5:1), and its accent at 3:1 or better. Themes over the
 * wallpaper can't be measured here: what is behind them depends on the picture.
 */
class BuiltInThemesContrastTest {

    @Test
    fun builtInThemes_areReadable() {
        val failures = BuiltInThemes.ALL.mapNotNull { theme ->
            val s = theme.style
            val backgrounds = when (s.background) {
                BackgroundKind.Solid -> listOf(s.backgroundColor)
                BackgroundKind.Gradient -> listOf(s.backgroundColor, s.backgroundColor2)
                BackgroundKind.Wallpaper, BackgroundKind.Image -> return@mapNotNull null
            }
            // Auto colors as Look picks them; Auto mode is taken as dark, the common case for these themes.
            val dark = s.themeMode != ThemeMode.Light
            val text = s.textColor ?: if (dark) 0xFFFFFFFFL else ContrastLogic.LIGHT_THEME_TEXT
            val accent = s.accentColor ?: if (dark) ContrastLogic.DARK_ACCENT else ContrastLogic.LIGHT_ACCENT
            val textRatio = ContrastLogic.worstHomeText(text, backgrounds)
            val accentRatio = backgrounds.minOf { ContrastLogic.ratio(accent, it) }
            when {
                textRatio < ContrastLogic.AA_TEXT -> "${theme.name}: text ${ContrastLogic.format(textRatio)}"
                accentRatio < ContrastLogic.AA_LARGE -> "${theme.name}: accent ${ContrastLogic.format(accentRatio)}"
                else -> null
            }
        }
        assertTrue("Built-in themes under the contrast minimum: $failures", failures.isEmpty())
    }
}
