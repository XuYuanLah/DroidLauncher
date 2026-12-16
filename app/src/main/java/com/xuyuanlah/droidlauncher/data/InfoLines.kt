package com.xuyuanlah.droidlauncher.data

import android.app.PendingIntent

/**
 * Info lines that come from other sources. Each is null until its source has data and the user has
 * the line turned on, and a null line is not drawn, so the home screen never shows placeholder data.
 */
data class InfoLines(
    val weather: WeatherInfo? = null,
    val nextEvent: EventInfo? = null,
    val notification: NotificationInfo? = null,
    val music: MusicInfo? = null,
    val lyrics: LyricsState = LyricsState.Off,
)

/** Current weather: "28°", "Clear" and a text symbol for the condition. */
data class WeatherInfo(val temperature: String, val condition: String, val symbol: String = "")

/** Next calendar event today. Times are epoch milliseconds. */
data class EventInfo(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean = false)

/** The single notification shown on the home screen. */
data class NotificationInfo(
    val key: String,
    val packageName: String,
    val app: String,
    val postTime: Long,
    val sender: String,
    val text: String,
    val contentIntent: PendingIntent? = null,
    val autoCancel: Boolean = false,
)
