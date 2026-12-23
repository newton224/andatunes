package com.andatunes.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(val name: String, val tracks: List<Track>)

/** Your playlists and disliked songs, kept on this phone. */
class Shelf(context: Context) {
    private val playlistFile = File(context.filesDir, "playlists.json")
    private val dislikeFile = File(context.filesDir, "disliked.json")

    fun playlists(): List<Playlist> = runCatching {
        val a = JSONArray(playlistFile.readText())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val t = o.getJSONArray("tracks")
            Playlist(o.getString("name"), (0 until t.length()).map { Track.fromJson(t.getJSONObject(it)) })
        }
    }.getOrDefault(emptyList())

    fun savePlaylists(list: List<Playlist>) = playlistFile.writeText(
        JSONArray(list.map { p -> JSONObject().put("name", p.name).put("tracks", JSONArray(p.tracks.map { it.toJson() })) })
            .toString(),
    )

    fun disliked(): Set<String> = runCatching {
        val a = JSONArray(dislikeFile.readText())
        (0 until a.length()).map { a.getString(it) }.toSet()
    }.getOrDefault(emptySet())

    fun saveDisliked(keys: Set<String>) = dislikeFile.writeText(JSONArray(keys.toList()).toString())
}
