package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.InfoLogic
import com.xuyuanlah.droidlauncher.data.InfoLogic.EventInstance
import com.xuyuanlah.droidlauncher.data.InfoLogic.PostedNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InfoLogicTest {

    private val hour = 3_600_000L
    private val now = 10 * hour
    private val endOfDay = 24 * hour

    private fun event(id: Long, begin: Long, end: Long, allDay: Boolean = false, declined: Boolean = false) =
        EventInstance(id, "e$id", begin, end, allDay, declined)

    @Test
    fun nextEvent_prefersNextUpcoming() {
        val events = listOf(
            event(1, 9 * hour, 11 * hour), // in progress
            event(2, 15 * hour, 16 * hour),
            event(3, 12 * hour, 13 * hour),
        )
        assertEquals(3L, InfoLogic.nextEvent(events, now, endOfDay)?.id)
    }

    @Test
    fun nextEvent_fallsBackToEventInProgress() {
        val events = listOf(event(1, 9 * hour, 11 * hour), event(2, 8 * hour, 9 * hour))
        assertEquals(1L, InfoLogic.nextEvent(events, now, endOfDay)?.id)
    }

    @Test
    fun nextEvent_skipsAllDayDeclinedAndTomorrow() {
        val events = listOf(
            event(1, 0, endOfDay, allDay = true),
            event(2, 11 * hour, 12 * hour, declined = true),
            event(3, endOfDay + hour, endOfDay + 2 * hour),
        )
        assertNull(InfoLogic.nextEvent(events, now, endOfDay))
    }

    @Test
    fun age_isShort() {
        assertEquals("now", InfoLogic.age(now - 30_000, now))
        assertEquals("now", InfoLogic.age(now + 5_000, now))
        assertEquals("5m", InfoLogic.age(now - 5 * 60_000, now))
        assertEquals("2h", InfoLogic.age(now - 2 * hour - 59 * 60_000, now))
        assertEquals("3d", InfoLogic.age(now - 73 * hour, now))
    }

    private fun posted(
        key: String,
        time: Long,
        pkg: String = "org.chat",
        ongoing: Boolean = false,
        clearable: Boolean = true,
        summary: Boolean = false,
        hasText: Boolean = true,
    ) = PostedNotification(key, pkg, time, ongoing, clearable, summary, hasText)

    @Test
    fun latestNotification_picksNewestShowable() {
        val items = listOf(
            posted("old", 1),
            posted("music", 9, ongoing = true),
            posted("summary", 8, summary = true),
            posted("pinned", 7, clearable = false),
            posted("empty", 6, hasText = false),
            posted("self", 5, pkg = "me"),
            posted("new", 4),
        )
        assertEquals("new", InfoLogic.latestNotification(items, "me")?.key)
        assertNull(InfoLogic.latestNotification(emptyList(), "me"))
    }
}
