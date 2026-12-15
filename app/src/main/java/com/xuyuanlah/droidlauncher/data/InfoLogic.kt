package com.xuyuanlah.droidlauncher.data

/** Pure rules for the info lines, kept free of Android types so they run in JVM unit tests. */
object InfoLogic {

    /** One calendar instance as read from CalendarContract.Instances. */
    data class EventInstance(
        val id: Long,
        val title: String,
        val begin: Long,
        val end: Long,
        val allDay: Boolean,
        val declined: Boolean,
    )

    /**
     * The event to show for the rest of today: the next one that has not started yet, or, when
     * nothing else is left today, the one in progress. All-day and declined events are skipped.
     */
    fun nextEvent(instances: List<EventInstance>, now: Long, endOfDay: Long): EventInstance? {
        val timed = instances.filter { !it.allDay && !it.declined && it.end > now && it.begin < endOfDay }
        return timed.filter { it.begin >= now }.minByOrNull { it.begin }
            ?: timed.filter { it.begin < now }.maxByOrNull { it.begin }
    }

    /** Short age of a notification: "now", "5m", "2h", "3d". */
    fun age(postedAt: Long, now: Long): String {
        val minutes = (now - postedAt).coerceAtLeast(0) / 60_000
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            minutes < 24 * 60 -> "${minutes / 60}h"
            else -> "${minutes / (24 * 60)}d"
        }
    }

    /** The parts of a posted notification that decide whether it may be previewed. */
    data class PostedNotification(
        val key: String,
        val packageName: String,
        val postTime: Long,
        val ongoing: Boolean,
        val clearable: Boolean,
        val groupSummary: Boolean,
        val hasText: Boolean,
    )

    /**
     * The single most recent notification worth previewing. Ongoing ones (music, navigation,
     * foreground services), group summaries, empty ones and the launcher's own are skipped.
     */
    fun latestNotification(items: List<PostedNotification>, ownPackage: String): PostedNotification? =
        items
            .filter { !it.ongoing && it.clearable && !it.groupSummary && it.hasText && it.packageName != ownPackage }
            .maxByOrNull { it.postTime }
}
