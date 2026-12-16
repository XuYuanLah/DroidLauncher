package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.ClockPresets
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.SavedTheme
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.ThemeLogic
import com.xuyuanlah.droidlauncher.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeLogicTest {

    @Test
    fun apply_takesLookKeepsLayout() {
        val mine = Style(align = Align.Center, gestures = Style.DEFAULT_GESTURES + (Gesture.SwipeLeft to "search"))
        val theme = Style(themeMode = ThemeMode.Light, background = BackgroundKind.Gradient, hideStatusBar = true, align = Align.End, glossyDim = false)
        val result = ThemeLogic.apply(mine, theme)
        assertEquals(ThemeMode.Light, result.themeMode)
        assertEquals(BackgroundKind.Gradient, result.background)
        assertTrue(result.hideStatusBar)
        assertEquals(false, result.glossyDim)
        assertEquals(Align.Center, result.align)
        assertEquals("search", result.gestures[Gesture.SwipeLeft])
    }

    @Test
    fun codec_roundTripsNamesAndStyles() {
        val themes = listOf(
            SavedTheme("t1", "Night\tdrive", Style(themeMode = ThemeMode.Dark, dim = 40)),
            SavedTheme("t2", "Paper", Style(themeMode = ThemeMode.Light, textColor = 0xFF101010)),
        )
        val decoded = ThemeLogic.decode(ThemeLogic.encode(themes))
        assertEquals("Night drive", decoded[0].name)
        assertEquals(themes[0].style, decoded[0].style)
        assertEquals(themes[1], decoded[1])
        assertEquals(2, ThemeLogic.upsert(decoded, SavedTheme("t2", "Paper 2", Style())).size)
    }

    @Test
    fun clockPresets_useKnownFontsAndFormats() {
        ClockPresets.ALL.forEach { p ->
            assertTrue(p.name, p.font in FontIds.SYSTEM || p.font in FontIds.BUNDLED)
            assertTrue(p.name, p.dateFormat in Style.DATE_FORMATS)
            assertEquals(p, ClockPresets.matching(ClockPresets.apply(Style(), p)))
        }
    }
}
