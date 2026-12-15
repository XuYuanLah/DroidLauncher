package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.WeatherLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherLogicTest {

    @Test
    fun condition_mapsWmoCodes() {
        assertEquals("Clear", WeatherLogic.condition(0, isDay = true).label)
        assertEquals("Rain", WeatherLogic.condition(63, isDay = true).label)
        assertEquals("Snow", WeatherLogic.condition(75, isDay = false).label)
        assertEquals("Thunderstorm", WeatherLogic.condition(95, isDay = true).label)
        assertEquals("Unknown", WeatherLogic.condition(42, isDay = true).label)
    }

    @Test
    fun temperature_rounds() {
        assertEquals("28°", WeatherLogic.temperature(27.6))
        assertEquals("-3°", WeatherLogic.temperature(-3.4))
    }

    @Test
    fun coarse_roundsToTwoDecimals() {
        assertEquals(1.35, WeatherLogic.coarse(1.35214), 1e-9)
        assertEquals(103.82, WeatherLogic.coarse(103.8198), 1e-9)
    }

    @Test
    fun isFresh_forThirtyMinutes() {
        val now = 10_000_000L
        assertFalse(WeatherLogic.isFresh(0, now))
        assertTrue(WeatherLogic.isFresh(now - 29 * 60_000, now))
        assertFalse(WeatherLogic.isFresh(now - 30 * 60_000, now))
    }

    @Test
    fun pickApp_prefersChosenThenExactNameThenAnyWeatherApp() {
        val keys = listOf("cam", "breezy", "pixel", "notes")
        val labels = listOf("Camera", "Breezy Weather", "Weather", "Notes")
        assertEquals(3, WeatherLogic.pickApp(keys, labels, chosen = "notes"))
        assertEquals(2, WeatherLogic.pickApp(keys, labels, chosen = null))
        assertEquals(2, WeatherLogic.pickApp(keys, labels, chosen = "uninstalled"))
        assertEquals(1, WeatherLogic.pickApp(keys.take(2), labels.take(2), chosen = null))
        assertEquals(null, WeatherLogic.pickApp(listOf("cam"), listOf("Camera"), chosen = null))
    }
}
