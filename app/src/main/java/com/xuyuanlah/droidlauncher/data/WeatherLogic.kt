package com.xuyuanlah.droidlauncher.data

import kotlin.math.roundToInt

/** Pure weather rules, kept free of Android types so they run in JVM unit tests. */
object WeatherLogic {

    /** How long a reading stays fresh, as the scope doc asks (30 minutes). */
    const val MAX_AGE_MS = 30 * 60 * 1000L

    data class Condition(val symbol: String, val label: String)

    // U+FE0E asks for the text (monochrome) form of each symbol so it matches the white text.
    private const val TEXT = "︎"

    /** Maps a WMO weather code (as Open-Meteo returns it) to a symbol and a short label. */
    fun condition(code: Int, isDay: Boolean): Condition = when (code) {
        0 -> if (isDay) Condition("☀$TEXT", "Clear") else Condition("☾$TEXT", "Clear")
        1, 2 -> if (isDay) Condition("⛅$TEXT", "Partly cloudy") else Condition("☁$TEXT", "Partly cloudy")
        3 -> Condition("☁$TEXT", "Cloudy")
        45, 48 -> Condition("≋", "Fog")
        51, 53, 55, 56, 57 -> Condition("☂$TEXT", "Drizzle")
        61, 63, 65, 66, 67, 80, 81, 82 -> Condition("☂$TEXT", "Rain")
        71, 73, 75, 77, 85, 86 -> Condition("❄$TEXT", "Snow")
        95, 96, 99 -> Condition("⚡$TEXT", "Thunderstorm")
        else -> Condition("·", "Unknown")
    }

    /**
     * Which app a weather tap opens, as an index into [labels] (parallel to [keys]), or null for none.
     * The chosen app wins while it is installed; otherwise an app named exactly "Weather", then any
     * app with "weather" in its name (Pixel Weather, Samsung Weather, Breezy Weather, ...).
     */
    fun pickApp(keys: List<String>, labels: List<String>, chosen: String?): Int? {
        if (chosen != null) keys.indexOf(chosen).takeIf { it >= 0 }?.let { return it }
        labels.indexOfFirst { it.trim().equals("weather", ignoreCase = true) }.takeIf { it >= 0 }?.let { return it }
        return labels.indexOfFirst { it.contains("weather", ignoreCase = true) }.takeIf { it >= 0 }
    }

    /** "28°" from 27.6; the unit is implied by the setting. */
    fun temperature(value: Double): String = "${value.roundToInt()}°"

    /** Rounds a coordinate to about 1 km so the request does not carry the exact position. */
    fun coarse(value: Double): Double = (value * 100).roundToInt() / 100.0

    fun isFresh(fetchedAt: Long, now: Long): Boolean = fetchedAt > 0 && now - fetchedAt in 0 until MAX_AGE_MS
}
