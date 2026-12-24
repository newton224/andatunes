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

    private val brackets = Regex("""\s*[(\[{].*?[)\]}]""")
    private val extras = Regex("""(?i)\s*(\||//).*$|\s+(feat\.?|ft\.?|prod\.?)\s.*$|\b(official|video|audio|lyrics?|visualizer)\b""")

    private fun clean(text: String) = text.replace('_', ' ').replace(brackets, "").replace(extras, "").trim()

    private fun plain(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

    suspend fun find(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        var title = clean(track.title).ifEmpty { track.title }
        var artist = if (track.artist == "<unknown>") "" else clean(track.artist)
        // Uploads are often named "Artist - Title".
        if (" - " in title) {
            artist = title.substringBefore(" - ").trim()
            title = title.substringAfter(" - ").trim()
        }
        val wanted = plain(title)
        fun search(query: String): List<JSONObject> {
            val results = JSONArray(Http.text("https://lrclib.net/api/search?$query"))
            return (0 until results.length()).map { results.getJSONObject(it) }.filter {
                // The wrong song's lyrics are worse than none, so the names must agree.
                val name = plain(clean(it.optString("trackName")))
                name.isNotEmpty() && (name == wanted || (wanted.length > 4 && (wanted in name || name in wanted)))
            }
        }
        fun sameLength(o: JSONObject) =
            track.durationSec == 0L || abs(o.optDouble("duration", 0.0) - track.durationSec) <= 4

        var matches = search(
            "track_name=${Http.encode(title)}" + if (artist.isEmpty()) "" else "&artist_name=${Http.encode(artist)}",
        )
        if (matches.isEmpty()) matches = search("q=${Http.encode("$title $artist".trim())}")

        // Timed lyrics only fit a recording of about the same length.
        val synced = matches.filter(::sameLength).firstNotNullOfOrNull { it.field("syncedLyrics") }
        if (synced != null) return@withContext parseSynced(synced)
        // Untimed words still help, as long as the artist is the same.
        val singer = plain(artist)
        matches.filter {
            sameLength(it) || (singer.isNotEmpty() && singer in plain(it.optString("artistName")))
        }.firstNotNullOfOrNull { it.field("plainLyrics") }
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
