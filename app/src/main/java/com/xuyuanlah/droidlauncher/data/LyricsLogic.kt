package com.xuyuanlah.droidlauncher.data

import java.util.Locale

/** One timed line of synced lyrics. */
data class LyricLine(val timeMs: Long, val text: String)

/** Lyrics for a track: timed lines when synced lyrics exist, else plain text, or an instrumental mark. */
data class Lyrics(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val instrumental: Boolean = false,
)

/** Where the lyrics for the current track stand. */
sealed interface LyricsState {
    /** Lyrics are turned off in settings, or nothing is playing. */
    data object Off : LyricsState
    data object Loading : LyricsState
    /** The lyrics service has nothing for this track (or could not be reached). */
    data object Missing : LyricsState
    data class Ready(val lyrics: Lyrics) : LyricsState
}

/** Pure rules for lyrics and playback position, free of Android types so they run in JVM tests. */
object LyricsLogic {
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    /**
     * Parses LRC text ("[01:02.50]Words") into lines sorted by time. A line may carry several
     * timestamps; metadata tags such as [ar:...] and lines without a timestamp are skipped.
     */
    fun parse(lrc: String?): List<LyricLine> {
        if (lrc.isNullOrBlank()) return emptyList()
        val out = mutableListOf<LyricLine>()
        lrc.lineSequence().forEach { raw ->
            val stamps = TIMESTAMP.findAll(raw).toList()
            if (stamps.isEmpty()) return@forEach
            val text = raw.substring(stamps.last().range.last + 1).trim()
            stamps.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out += LyricLine(min * 60_000 + sec * 1_000 + ms, text)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    /** Index of the line being sung at [positionMs], or -1 before the first line. */
    fun indexAt(lines: List<LyricLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.lastIndex
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    /**
     * Where playback is now. Players report a position with the time it was taken; while playing
     * it advances by [speed]. Clamped to 0..[durationMs] when the duration is known.
     */
    fun position(positionMs: Long, updatedAtMs: Long, speed: Float, playing: Boolean, nowMs: Long, durationMs: Long): Long {
        val moved = if (playing && updatedAtMs > 0) ((nowMs - updatedAtMs).coerceAtLeast(0) * speed).toLong() else 0L
        val p = (positionMs + moved).coerceAtLeast(0)
        return if (durationMs > 0) p.coerceAtMost(durationMs) else p
    }

    /** "3:05", or "1:02:09" past an hour. */
    fun clock(ms: Long): String {
        val total = (ms.coerceAtLeast(0) / 1000)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
    }

    /**
     * Title without the extras players add that lyric sites leave out:
     * "Song (feat. X)", "Song - Remastered 2011", "Song [Live]".
     */
    fun cleanTitle(title: String): String {
        var t = title
        t = t.replace(Regex("""\s*[(\[](feat\.?|ft\.?|with)\s[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("""\s+-\s+.*(remaster|live|version|edit|mix|mono|stereo).*$""", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("""\s*[(\[][^)\]]*(remaster|live|version|edit|mono|stereo)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
        return t.trim().ifEmpty { title.trim() }
    }

    /** First artist of "A, B & C" or "A feat. B", which is how lyric sites usually list the track. */
    fun mainArtist(artist: String): String =
        artist.split(Regex("""\s*(,|&|;|\sfeat\.?\s|\sft\.?\s|\sx\s)\s*""", RegexOption.IGNORE_CASE))
            .firstOrNull { it.isNotBlank() }?.trim() ?: artist.trim()
}
