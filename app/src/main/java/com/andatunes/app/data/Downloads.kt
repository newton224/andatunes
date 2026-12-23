package com.andatunes.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/** Offline copies, kept in the app's private storage. */
class Downloads(context: Context) {
    private val dir = File(context.filesDir, "downloads").apply { mkdirs() }
    private val index = File(dir, "index.json")

    @Synchronized
    fun all(): List<Track> = runCatching {
        val a = JSONArray(index.readText())
        (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    @Synchronized
    private fun save(tracks: List<Track>) {
        index.writeText(JSONArray(tracks.map { it.toJson() }).toString())
    }

    suspend fun download(track: Track) = withContext(Dispatchers.IO) {
        require(track.downloadable) { "The artist has not allowed downloads" }
        val part = File(dir, "${track.id}.part")
        val done = File(dir, "${track.id}.audio")
        try {
            Http.open(AudiusApi.downloadUrl(track.id)).inputStream.use { input ->
                part.outputStream().use { input.copyTo(it) }
            }
            check(part.renameTo(done)) { "Could not save the file" }
        } finally {
            part.delete()
        }
        val saved = track.copy(uri = Uri.fromFile(done).toString())
        synchronized(Downloads::class.java) { save(all().filterNot { it.id == track.id } + saved) }
    }

    fun remove(track: Track) {
        File(dir, "${track.id}.audio").delete()
        save(all().filterNot { it.id == track.id })
    }
}
