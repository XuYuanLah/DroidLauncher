package com.xuyuanlah.droidlauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume

/** A place picked in settings for the weather line. */
data class City(val name: String, val latitude: Double, val longitude: Double)

/**
 * Current weather from Open-Meteo (free, no key, non-commercial use). This is the launcher's only
 * network request; coordinates are rounded to about 1 km before they leave the phone.
 */
class WeatherRepository(private val context: Context) {

    fun hasLocationPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Weather for [city], or for the phone's coarse location when [city] is null. Null on any failure. */
    suspend fun current(city: City?, fahrenheit: Boolean): WeatherInfo? = withContext(Dispatchers.IO) {
        val (lat, lon) = city?.let { it.latitude to it.longitude } ?: currentLocation() ?: return@withContext null
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${WeatherLogic.coarse(lat)}&longitude=${WeatherLogic.coarse(lon)}" +
            "&current=temperature_2m,weather_code,is_day" +
            (if (fahrenheit) "&temperature_unit=fahrenheit" else "")
        runCatching {
            val current = JSONObject(get(url)).getJSONObject("current")
            val condition = WeatherLogic.condition(current.getInt("weather_code"), current.optInt("is_day", 1) == 1)
            WeatherInfo(
                temperature = WeatherLogic.temperature(current.getDouble("temperature_2m")),
                condition = condition.label,
                symbol = condition.symbol,
            )
        }.getOrNull()
    }

    /** Up to five places matching [query], for the fixed-city setting. */
    suspend fun searchCity(query: String): List<City> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=5&format=json&name=" +
            URLEncoder.encode(query.trim(), "UTF-8")
        runCatching {
            val results = JSONObject(get(url)).optJSONArray("results") ?: return@runCatching emptyList()
            (0 until results.length()).map { i ->
                val r = results.getJSONObject(i)
                val parts = listOf(r.optString("name"), r.optString("admin1"), r.optString("country"))
                    .filter { it.isNotBlank() }.distinct()
                City(parts.joinToString(", "), r.getDouble("latitude"), r.getDouble("longitude"))
            }
        }.getOrDefault(emptyList())
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        return try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    // Permission is checked at the top; lint cannot follow that through the early return.
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = if (manager.hasProvider(LocationManager.FUSED_PROVIDER)) {
            LocationManager.FUSED_PROVIDER
        } else {
            LocationManager.NETWORK_PROVIDER
        }
        val last = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        val lastAgeMs = last?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000 }
        if (last != null && lastAgeMs != null && lastAgeMs < 60 * 60 * 1000L) return last.latitude to last.longitude

        val fresh = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    manager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
        val best = fresh ?: last ?: return null
        return best.latitude to best.longitude
    }
}
