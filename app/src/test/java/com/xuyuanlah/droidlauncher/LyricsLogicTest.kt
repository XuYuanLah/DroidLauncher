package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.LyricLine
import com.xuyuanlah.droidlauncher.data.LyricsLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsLogicTest {
    @Test
    fun parse_readsTimestampsAndSkipsTags() {
        val lrc = """
            [ar:Someone]
            [00:01.50]First line
            [00:05.2]Second
            [01:00.123][02:00.00]Chorus
            no stamp here
            [00:07.00]
        """.trimIndent()
        val lines = LyricsLogic.parse(lrc)
        assertEquals(
            listOf(
                LyricLine(1_500, "First line"),
                LyricLine(5_200, "Second"),
                LyricLine(7_000, ""),
                LyricLine(60_123, "Chorus"),
                LyricLine(120_000, "Chorus"),
            ),
            lines,
        )
        assertTrue(LyricsLogic.parse(null).isEmpty())
    }

    @Test
    fun indexAt_findsCurrentLine() {
        val lines = listOf(LyricLine(1_000, "a"), LyricLine(5_000, "b"), LyricLine(9_000, "c"))
        assertEquals(-1, LyricsLogic.indexAt(lines, 500))
        assertEquals(0, LyricsLogic.indexAt(lines, 1_000))
        assertEquals(1, LyricsLogic.indexAt(lines, 8_999))
        assertEquals(2, LyricsLogic.indexAt(lines, 100_000))
        assertEquals(-1, LyricsLogic.indexAt(emptyList(), 100))
    }

    @Test
    fun position_advancesOnlyWhilePlaying() {
        assertEquals(12_000, LyricsLogic.position(10_000, 1_000, 1f, true, 3_000, 200_000))
        assertEquals(10_000, LyricsLogic.position(10_000, 1_000, 1f, false, 3_000, 200_000))
        assertEquals(200_000, LyricsLogic.position(199_000, 0 + 1, 1f, true, 5_000, 200_000))
        assertEquals(14_000, LyricsLogic.position(10_000, 1_000, 2f, true, 3_000, 0))
    }

    @Test
    fun clock_formats() {
        assertEquals("0:00", LyricsLogic.clock(0))
        assertEquals("3:05", LyricsLogic.clock(185_400))
        assertEquals("1:02:09", LyricsLogic.clock(3_729_000))
    }

    @Test
    fun cleanTitleAndArtist() {
        assertEquals("Song", LyricsLogic.cleanTitle("Song (feat. Someone)"))
        assertEquals("Song", LyricsLogic.cleanTitle("Song - Remastered 2011"))
        assertEquals("Song", LyricsLogic.cleanTitle("Song [Live]"))
        assertEquals("Love (Me)", LyricsLogic.cleanTitle("Love (Me)"))
        assertEquals("A", LyricsLogic.mainArtist("A, B & C"))
        assertEquals("A", LyricsLogic.mainArtist("A feat. B"))
        assertEquals("Simon & Garfunkel".substringBefore(" &"), LyricsLogic.mainArtist("Simon & Garfunkel"))
    }
}
