package com.xuyuanlah.droidlauncher.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.time.LocalDate
import java.time.ZoneId

/** Reads the next event of today from the system calendar provider (needs READ_CALENDAR). */
class CalendarRepository(private val context: Context) {

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * Emits the next event now, whenever the calendar changes, every minute (so a finished event
     * drops off), and whenever [refresh] fires (for example after the permission is granted).
     */
    fun nextEvent(refresh: Flow<Unit>): Flow<EventInfo?> =
        merge(changes(), minuteTicks(), refresh)
            .conflate()
            .map { load() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    /** The rest of today's events for the agenda widget, refreshed like [nextEvent]. */
    fun agenda(refresh: Flow<Unit>, limit: Int = AGENDA_LIMIT): Flow<List<EventInfo>> =
        merge(changes(), minuteTicks(), refresh)
            .conflate()
            .map {
                val (now, endOfDay) = today()
                CustomWidgetLogic.agenda(instances(now, endOfDay), now, endOfDay, limit)
                    .map { EventInfo(it.id, it.title, it.begin, it.end, it.allDay) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    private fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        }.isSuccess
        awaitClose { if (registered) context.contentResolver.unregisterContentObserver(observer) }
    }

    private fun minuteTicks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            val now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }

    private fun today(): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        return System.currentTimeMillis() to LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun load(): EventInfo? {
        val (now, endOfDay) = today()
        return InfoLogic.nextEvent(instances(now, endOfDay), now, endOfDay)?.let { EventInfo(it.id, it.title, it.begin, it.end) }
    }

    /** Today's instances from [now] to [endOfDay], in start order; empty without the permission. */
    private fun instances(now: Long, endOfDay: Long): List<InfoLogic.EventInstance> {
        if (!hasPermission()) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .also {
                ContentUris.appendId(it, now)
                ContentUris.appendId(it, endOfDay)
            }
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
        )
        return try {
            context.contentResolver.query(
                uri,
                projection,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            InfoLogic.EventInstance(
                                id = cursor.getLong(0),
                                title = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "(No title)",
                                begin = cursor.getLong(2),
                                end = cursor.getLong(3),
                                allDay = cursor.getInt(4) != 0,
                                declined = cursor.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED,
                            ),
                        )
                    }
                }
            } ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    /** Opens [event] in the user's calendar app. */
    fun open(event: EventInfo) {
        val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Opens the calendar app on today. */
    fun openToday() {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also {
            ContentUris.appendId(it, System.currentTimeMillis())
        }.build()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private companion object {
        const val AGENDA_LIMIT = 6
    }
}
