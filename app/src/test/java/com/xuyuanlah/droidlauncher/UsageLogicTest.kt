package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.UsageLogic
import com.xuyuanlah.droidlauncher.data.UsageLogic.Event
import com.xuyuanlah.droidlauncher.data.UsageToday
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageLogicTest {
    private val min = 60_000L

    @Test
    fun addsUpVisitsAndCountsOpens() {
        val events = listOf(Event(10 * min, true), Event(15 * min, false), Event(60 * min, true), Event(62 * min, false))
        assertEquals(UsageToday(7 * min, 2), UsageLogic.summarize(events, 0, 100 * min))
    }

    @Test
    fun screenChangesInsideTheAppAreOneOpen() {
        val events = listOf(Event(10 * min, true), Event(11 * min, false), Event(11 * min + 500, true), Event(13 * min, false))
        val usage = UsageLogic.summarize(events, 0, 100 * min)
        assertEquals(1, usage.opens)
        assertEquals(3 * min - 500, usage.foregroundMs)
    }

    @Test
    fun visitStillOpenCountsUntilNow() {
        assertEquals(UsageToday(5 * min, 1), UsageLogic.summarize(listOf(Event(95 * min, true)), 0, 100 * min))
    }

    @Test
    fun visitThatStartedBeforeMidnightCountsFromDayStart() {
        assertEquals(UsageToday(4 * min, 0), UsageLogic.summarize(listOf(Event(4 * min, false)), 0, 100 * min))
    }

    @Test
    fun emptyIsZero() {
        assertEquals(UsageToday(0, 0), UsageLogic.summarize(emptyList(), 0, 100 * min))
    }

    @Test
    fun formatsDurations() {
        assertEquals("under a minute", UsageLogic.formatDuration(30_000))
        assertEquals("8 min", UsageLogic.formatDuration(8 * min))
        assertEquals("2 h", UsageLogic.formatDuration(120 * min))
        assertEquals("1 h 12 min", UsageLogic.formatDuration(72 * min))
        assertEquals("1 h 12 min today, opened 9 times", UsageLogic.describe(UsageToday(72 * min, 9)))
        assertEquals("Under a minute today, not opened yet", UsageLogic.describe(UsageToday(0, 0)))
    }
}
