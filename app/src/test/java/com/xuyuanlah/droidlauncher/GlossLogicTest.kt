package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.GlossLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlossLogicTest {

    private val dims = 0..90 step 5
    private val positions = (0..200).map { it / 200f }

    @Test
    fun stops_areOrderedAndInRange() {
        for (dim in dims) {
            for (stops in listOf(GlossLogic.veilStops(dim, true), GlossLogic.veilStops(dim, false), GlossLogic.sheenStops(dim))) {
                assertEquals(0f, stops.first().at)
                assertEquals(1f, stops.last().at)
                stops.zipWithNext().forEach { (a, b) -> assertTrue("dim $dim: stops out of order", a.at <= b.at) }
                stops.forEach { assertTrue("dim $dim: alpha ${it.alpha}", it.alpha in 0f..1f) }
            }
        }
    }

    @Test
    fun noDim_drawsNothing() {
        assertTrue(GlossLogic.veilStops(0, dark = true).all { it.alpha == 0f })
        assertTrue(GlossLogic.veilStops(0, dark = false).all { it.alpha == 0f })
        assertTrue(GlossLogic.sheenStops(0).all { it.alpha == 0f })
    }

    @Test
    fun glossy_hasASheenAndADeeperBottom() {
        for (dim in 10..90 step 5) {
            val veil = GlossLogic.veilStops(dim, dark = true)
            assertTrue("dim $dim: no sheen", GlossLogic.sheen(dim) > 0f)
            assertTrue("dim $dim: bottom not deeper", GlossLogic.alphaAt(veil, 1f) > GlossLogic.flat(dim))
            assertTrue(GlossLogic.sheen(dim) <= GlossLogic.MAX_SHEEN)
        }
    }

    /** Light text on a dark theme: black veil, then the white sheen. */
    @Test
    fun darkTheme_keepsFlatDimContrast() = checkContrast(dark = true)

    /** Dark text on a light theme: white veil, then the white sheen. */
    @Test
    fun lightTheme_keepsFlatDimContrast() = checkContrast(dark = false)

    /**
     * Over every gray from black to white, at every point of the diagonal: wherever the home text
     * (full and dimmed) passes WCAG AA (4.5:1) on the flat dim, it passes on the glossy one too.
     * Every layer is rounded to 8 bits as it is blended, which can cost up to 0.1 near the line.
     */
    private fun checkContrast(dark: Boolean) {
        val text = if (dark) 0xFFFFFFFFL else ContrastLogic.LIGHT_THEME_TEXT
        val tint = if (dark) 0xFF000000L else 0xFFFFFFFFL
        for (dim in dims) {
            val veil = GlossLogic.veilStops(dim, dark)
            val sheen = GlossLogic.sheenStops(dim)
            for (gray in 0..255 step 5) {
                val pixel = 0xFF000000L or (gray.toLong() shl 16) or (gray.toLong() shl 8) or gray.toLong()
                val flat = ContrastLogic.over(ContrastLogic.withAlpha(tint, GlossLogic.flat(dim)), pixel)
                val flatRatio = ContrastLogic.worstHomeText(text, listOf(flat))
                for (t in positions) {
                    val veiled = ContrastLogic.over(ContrastLogic.withAlpha(tint, GlossLogic.alphaAt(veil, t)), pixel)
                    val glossy = ContrastLogic.over(ContrastLogic.withAlpha(0xFFFFFFFFL, GlossLogic.alphaAt(sheen, t)), veiled)
                    val ratio = ContrastLogic.worstHomeText(text, listOf(glossy))
                    if (flatRatio >= ContrastLogic.AA_TEXT) {
                        assertTrue(
                            "dim $dim, gray $gray at $t: ${ContrastLogic.format(ratio)} vs flat ${ContrastLogic.format(flatRatio)}",
                            ratio >= ContrastLogic.AA_TEXT - 0.1,
                        )
                    }
                }
            }
        }
    }

    /** On the brightest wallpaper (dark theme) the glossy dim is never lighter than the flat one. */
    @Test
    fun darkTheme_brightWallpaperNeverLighter() {
        for (dim in dims) {
            val veil = GlossLogic.veilStops(dim, dark = true)
            val sheen = GlossLogic.sheenStops(dim)
            for (t in positions) {
                val a = GlossLogic.alphaAt(veil, t)
                val s = GlossLogic.alphaAt(sheen, t)
                assertTrue("dim $dim at $t", (1 - a) * (1 - s) + s <= 1 - GlossLogic.flat(dim) + 1e-5f)
            }
        }
    }

    @Test
    fun alphaAt_interpolates() {
        val stops = listOf(GlossLogic.Stop(0f, 0f), GlossLogic.Stop(0.5f, 1f), GlossLogic.Stop(0.5f, 0.2f), GlossLogic.Stop(1f, 0.2f))
        assertEquals(0.5f, GlossLogic.alphaAt(stops, 0.25f), 1e-6f)
        assertEquals(1f, GlossLogic.alphaAt(stops, 0.5f), 1e-6f)
        assertEquals(0.2f, GlossLogic.alphaAt(stops, 0.75f), 1e-6f)
    }
}
