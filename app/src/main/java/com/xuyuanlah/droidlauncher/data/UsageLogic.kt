package com.xuyuanlah.droidlauncher.data

/** One app's screen time so far today. */
data class UsageToday(val foregroundMs: Long, val opens: Int)

/**
 * Turns an app's activity resume and pause events into today's screen time and number of opens.
 * Pure so it runs in JVM unit tests; UsageRepository feeds it from UsageStatsManager.
 */
object UsageLogic {
    /** A pause followed by a resume within this long (switching screens inside the app) is one visit. */
    const val SAME_VISIT_MS = 2_000L

    /** [resumed] is true for ACTIVITY_RESUMED and false for ACTIVITY_PAUSED. */
    data class Event(val time: Long, val resumed: Boolean)

    fun summarize(events: List<Event>, dayStart: Long, now: Long): UsageToday {
        var total = 0L
        var opens = 0
        var since: Long? = null
        var lastEnd: Long? = null
        var seenAny = false
        for (e in events.sortedBy { it.time }) {
            val t = e.time.coerceIn(dayStart, now)
            if (e.resumed) {
                if (since == null) {
                    val end = lastEnd
                    if (end == null || t - end > SAME_VISIT_MS) opens++
                    since = t
                }
            } else {
                val start = since ?: if (!seenAny) dayStart else null
                if (start != null) total += t - start
                since = null
                lastEnd = t
            }
            seenAny = true
        }
        since?.let { total += now - it }
        return UsageToday(total.coerceAtLeast(0), opens)
    }

    /** "1 h 12 min", "8 min" or "under a minute". */
    fun formatDuration(ms: Long): String {
        val minutes = ms / 60_000
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            minutes < 1 -> "under a minute"
            hours == 0L -> "$minutes min"
            rest == 0L -> "$hours h"
            else -> "$hours h $rest min"
        }
    }

    /** The pause screen's usage line, e.g. "1 h 12 min today, opened 9 times". */
    fun describe(usage: UsageToday): String {
        val time = if (usage.foregroundMs < 60_000) "Under a minute today" else formatDuration(usage.foregroundMs) + " today"
        val opens = when (usage.opens) {
            0 -> "not opened yet"
            1 -> "opened once"
            else -> "opened ${usage.opens} times"
        }
        return "$time, $opens"
    }
}
