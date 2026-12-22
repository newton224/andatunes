package com.andatunes.app.data

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Songs marked with the heart. */
class Favorites(context: Context) {
    private val file = File(context.filesDir, "favorites.json")

    fun all(): List<Track> = runCatching {
        val a = JSONArray(file.readText())
        (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun save(tracks: List<Track>) = file.writeText(JSONArray(tracks.map { it.toJson() }).toString())
}
