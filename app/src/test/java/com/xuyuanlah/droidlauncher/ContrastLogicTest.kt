package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastLogicTest {

    private val white = 0xFFFFFFFFL
    private val black = 0xFF000000L

    private fun assertAtLeast(min: Double, actual: Double, what: String) =
        assertTrue("$what: ${ContrastLogic.format(actual)} is under ${ContrastLogic.format(min)}", actual >= min)

    @Test
    fun ratio_matchesWcagReferenceValues() {
        assertEquals(21.0, ContrastLogic.ratio(black, white), 0.01)
        assertEquals(21.0, ContrastLogic.ratio(white, black), 0.01)
        assertEquals(1.0, ContrastLogic.ratio(0xFF336699L, 0xFF336699L), 0.001)
        // #767676 is the lightest gray that passes AA on white; #777777 just fails.
        assertTrue(ContrastLogic.ratio(0xFF767676L, white) >= ContrastLogic.AA_TEXT)
        assertTrue(ContrastLogic.ratio(0xFF777777L, white) < ContrastLogic.AA_TEXT)
    }

    @Test
    fun over_blendsTranslucentColors() {
        assertEquals(0xFF808080L, ContrastLogic.over(0x80FFFFFFL, black))
        assertEquals(white, ContrastLogic.over(white, black))
        assertEquals(black, ContrastLogic.over(0x00FFFFFFL, black))
    }

    @Test
    fun withAlpha_scalesAlphaOnly() {
        assertEquals(0x80FFFFFFL, ContrastLogic.withAlpha(white, 0.5f))
        assertEquals(0x00123456L, ContrastLogic.withAlpha(0xFF123456L, 0f))
    }

    @Test
    fun format_roundsDownSoNearMissesNeverPass() {
        assertEquals("4.4:1", ContrastLogic.format(4.49))
        assertEquals("21:1", ContrastLogic.format(21.0))
        assertEquals("7:1", ContrastLogic.format(7.04))
    }

    @Test
    fun verdict_followsThresholds() {
        assertEquals("hard to read", ContrastLogic.verdict(2.0))
        assertEquals("fine for big text only, hard for small text", ContrastLogic.verdict(3.5))
        assertEquals("easy to read", ContrastLogic.verdict(4.5))
        assertEquals("very easy to read", ContrastLogic.verdict(12.0))
    }

    @Test
    fun defaultDarkLook_passesAaOnDefaultBackgrounds() {
        val d = Style()
        // White text and its dimmed form over the default solid color and both gradient ends.
        assertAtLeast(ContrastLogic.AA_TEXT, ContrastLogic.worstHomeText(white, listOf(d.backgroundColor)), "solid")
        assertAtLeast(
            ContrastLogic.AA_TEXT,
            ContrastLogic.worstHomeText(white, listOf(d.backgroundColor, d.backgroundColor2)),
            "gradient",
        )
    }

    @Test
    fun settingsColors_passAa() {
        // Body text and secondary text on the settings surface, dark and light.
        assertAtLeast(7.0, ContrastLogic.ratio(white, ContrastLogic.DARK_SURFACE), "dark settings text")
        assertAtLeast(7.0, ContrastLogic.ratio(ContrastLogic.LIGHT_THEME_TEXT, ContrastLogic.LIGHT_SURFACE), "light settings text")
        assertAtLeast(
            ContrastLogic.AA_TEXT,
            ContrastLogic.worstHomeText(ContrastLogic.LIGHT_THEME_TEXT, listOf(ContrastLogic.LIGHT_SURFACE)),
            "light dim text",
        )
        // The accent is used for section titles and text buttons.
        assertAtLeast(ContrastLogic.AA_TEXT, ContrastLogic.ratio(ContrastLogic.DARK_ACCENT, ContrastLogic.DARK_SURFACE), "dark accent")
        assertAtLeast(ContrastLogic.AA_TEXT, ContrastLogic.ratio(ContrastLogic.LIGHT_ACCENT, ContrastLogic.LIGHT_SURFACE), "light accent")
    }

    @Test
    fun worstHomeText_catchesPoorChoices() {
        // Light gray text on a white background is flagged, and so is a gradient with one bad end.
        assertTrue(ContrastLogic.worstHomeText(0xFFCCCCCCL, listOf(white)) < ContrastLogic.AA_TEXT)
        assertTrue(ContrastLogic.worstHomeText(white, listOf(black, 0xFFEEEEEEL)) < ContrastLogic.AA_LARGE)
    }
}
