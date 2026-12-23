package com.andatunes.app.data

import org.json.JSONObject

enum class Source { AUDIUS, PHONE }

data class Album(val id: String, val title: String, val artist: String, val artwork: String?)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val artwork: String?,
    val uri: String,
    val source: Source,
    val downloadable: Boolean = false,
    val link: String = "",
) {
    val key: String get() = "${source.name}:$id"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("artist", artist)
        .put("duration", durationSec).put("artwork", artwork ?: "")
        .put("uri", uri).put("source", source.name).put("downloadable", downloadable).put("link", link)

    companion object {
        fun fromJson(o: JSONObject) = Track(
            o.getString("id"), o.getString("title"), o.getString("artist"),
            o.optLong("duration"), o.optString("artwork").ifEmpty { null },
            o.getString("uri"), Source.valueOf(o.getString("source")), o.optBoolean("downloadable"), o.optString("link"),
        )
    }
}
