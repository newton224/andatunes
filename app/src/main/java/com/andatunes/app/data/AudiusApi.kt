package com.andatunes.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Read-only Audius REST API. No key is needed for these calls. */
object AudiusApi {
    private const val BASE = "https://api.audius.co/v1"
    private const val APP = "app_name=Andatunes"

    suspend fun trending(): List<Track> = fetch("$BASE/tracks/trending?$APP&limit=50")

    suspend fun search(query: String): List<Track> =
        fetch("$BASE/tracks/search?query=${Http.encode(query)}&$APP&limit=50")

    suspend fun albums(): List<Album> = withContext(Dispatchers.IO) {
        val data = JSONObject(Http.text("$BASE/playlists/trending?type=album&$APP&limit=20")).getJSONArray("data")
        (0 until data.length()).mapNotNull { i ->
            val o = data.getJSONObject(i)
            val id = o.optString("id").ifEmpty { return@mapNotNull null }
            Album(
                id = id,
                title = o.optString("playlist_name"),
                artist = o.optJSONObject("user")?.optString("name").orEmpty(),
                artwork = o.optJSONObject("artwork")?.optString("480x480")?.ifEmpty { null },
            )
        }
    }

    suspend fun albumTracks(id: String): List<Track> = fetch("$BASE/playlists/$id/tracks?$APP")

    fun downloadUrl(id: String) = "$BASE/tracks/$id/download?$APP"

    private suspend fun fetch(url: String): List<Track> = withContext(Dispatchers.IO) {
        val data = JSONObject(Http.text(url)).getJSONArray("data")
        (0 until data.length()).mapNotNull { parse(data.getJSONObject(it)) }
    }

    private fun parse(o: JSONObject): Track? {
        // Skip tracks that are paid or otherwise locked.
        if (o.optBoolean("is_stream_gated")) return null
        val id = o.optString("id").ifEmpty { return null }
        val art = o.optJSONObject("artwork")
        return Track(
            id = id,
            title = o.optString("title"),
            artist = o.optJSONObject("user")?.optString("name").orEmpty(),
            durationSec = o.optLong("duration"),
            artwork = art?.optString("480x480")?.ifEmpty { null },
            uri = "$BASE/tracks/$id/stream?$APP",
            source = Source.AUDIUS,
            link = o.optString("permalink").let { if (it.startsWith("/")) "https://audius.co$it" else "" },
            downloadable = o.optBoolean("is_downloadable") && !o.optBoolean("is_download_gated"),
        )
    }
}
