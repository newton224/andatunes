package com.andatunes.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** timeMs is null when the lyrics are not synced. */
data class LyricLine(val timeMs: Long?, val text: String)

/** Lyrics from lrclib.net, a free community database. */
object LyricsApi {
    private val stamp = Regex("""\[(\d+):(\d+(?:\.\d+)?)]""")

    suspend fun find(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        val title = track.title.replace(Regex("""\s*[(\[].*?[)\]]"""), "").trim().ifEmpty { track.title }
        var url = "https://lrclib.net/api/search?track_name=${Http.encode(title)}"
        val artistKnown = track.artist.isNotBlank() && track.artist != "<unknown>"
        if (artistKnown) url += "&artist_name=${Http.encode(track.artist)}"
        val results = JSONArray(Http.text(url))

        // Only accept a match of about the same length, so the timing fits.
        val matches = (0 until results.length()).map { results.getJSONObject(it) }
            .filter { track.durationSec == 0L || abs(it.optDouble("duration", 0.0) - track.durationSec) <= 4 }
        val synced = matches.firstNotNullOfOrNull { it.field("syncedLyrics") }
        if (synced != null) return@withContext parseSynced(synced)
        matches.firstNotNullOfOrNull { it.field("plainLyrics") }
            ?.lines()?.map { LyricLine(null, it) } ?: emptyList()
    }

    private fun JSONObject.field(name: String): String? =
        if (isNull(name)) null else optString(name).ifBlank { null }

    fun parseSynced(lrc: String): List<LyricLine> = lrc.lines().mapNotNull { line ->
        val m = stamp.find(line) ?: return@mapNotNull null
        val ms = m.groupValues[1].toLong() * 60_000 + (m.groupValues[2].toDouble() * 1000).toLong()
        LyricLine(ms, line.substring(m.range.last + 1).trim())
    }
}
