package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/** What to look lyrics up by. Duration in milliseconds, 0 when the player does not say. */
data class TrackKey(val title: String, val artist: String, val album: String, val durationMs: Long)

/**
 * Lyrics from LRCLIB (lrclib.net): free, no key, community-made synced lyrics. Only the track's
 * title, artist, album and length are sent, and only while lyrics are turned on in settings.
 * Results, misses included, are kept in memory so a track is looked up once per session.
 */
class LyricsRepository(context: Context) {

    private val userAgent = run {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "dev"
        "DroidLauncher/$version (https://github.com/XuYuanLah/DroidLauncher)"
    }

    private val cache = object : LinkedHashMap<TrackKey, Lyrics?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TrackKey, Lyrics?>?) = size > 60
    }

    /** Lyrics for [key], or null when LRCLIB has none or cannot be reached. */
    suspend fun lyrics(key: TrackKey): Lyrics? {
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val found = withContext(Dispatchers.IO) { runCatching { lookUp(key) } }
        // A network failure is not remembered, so the next play tries again.
        if (found.isSuccess) synchronized(cache) { cache[key] = found.getOrNull() }
        return found.getOrNull()
    }

    private fun lookUp(key: TrackKey): Lyrics? {
        val title = LyricsLogic.cleanTitle(key.title)
        val artist = LyricsLogic.mainArtist(key.artist)
        // Exact match first (it is fast and served from LRCLIB's cache), then a search.
        val exact = buildString {
            append("https://lrclib.net/api/get?track_name=").append(Uri.encode(title))
            append("&artist_name=").append(Uri.encode(artist))
            if (key.album.isNotBlank()) append("&album_name=").append(Uri.encode(key.album))
            if (key.durationMs in 1_000..3_600_000) append("&duration=").append(key.durationMs / 1000)
        }
        get(exact)?.let { body -> toLyrics(JSONObject(body))?.let { return it } }

        val search = "https://lrclib.net/api/search?track_name=" + Uri.encode(title) +
            "&artist_name=" + Uri.encode(artist)
        val results = get(search)?.let(::JSONArray) ?: return null
        val candidates = (0 until results.length()).map { results.getJSONObject(it) }
        // Prefer synced lyrics of about the same length; the length check skips other versions.
        val closeLength = { o: JSONObject ->
            key.durationMs <= 0 || abs(o.optDouble("duration", 0.0) * 1000 - key.durationMs) < 5_000
        }
        val best = candidates.firstOrNull { closeLength(it) && !it.isNull("syncedLyrics") }
            ?: candidates.firstOrNull { closeLength(it) }
            ?: candidates.firstOrNull { !it.isNull("syncedLyrics") }
        return best?.let(::toLyrics)
    }

    private fun toLyrics(o: JSONObject): Lyrics? {
        val synced = LyricsLogic.parse(o.optString("syncedLyrics").takeUnless { o.isNull("syncedLyrics") })
        val plain = o.optString("plainLyrics").takeUnless { o.isNull("plainLyrics") || it.isBlank() }
        val instrumental = o.optBoolean("instrumental", false)
        if (synced.isEmpty() && plain == null && !instrumental) return null
        return Lyrics(synced = synced, plain = plain, instrumental = instrumental)
    }

    /** Body of a 200 response; null for 404. Other failures throw so they are not cached. */
    private fun get(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("User-Agent", userAgent)
        try {
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null
            check(code == HttpURLConnection.HTTP_OK) { "HTTP $code" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
