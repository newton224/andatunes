package com.andatunes.app.data

import android.content.Context
import org.json.JSONArray
import java.io.File

/** The songs played last, newest first. */
object Recents {
    private fun file(context: Context) = File(context.filesDir, "recents.json")

    @Synchronized
    fun all(context: Context): List<Track> = runCatching {
        val a = JSONArray(file(context).readText())
        (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    @Synchronized
    fun add(context: Context, track: Track) {
        val list = (listOf(track) + all(context).filterNot { it.key == track.key }).take(30)
        file(context).writeText(JSONArray(list.map { it.toJson() }).toString())
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
    }
}
