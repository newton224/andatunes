package com.andatunes.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

data class Played(val key: String, val title: String, val artist: String, val artwork: String?, val ms: Long, val plays: Int)

data class Summary(
    val totalMs: Long,
    val plays: Int,
    val distinct: Int,
    val hours: List<Long>,
    val tracks: List<Played>,
    val artists: List<Played>,
)

/** Listening history, kept on this phone only. One entry per day. */
object Stats {
    private fun file(context: Context) = File(context.filesDir, "stats.json")

    @Synchronized
    fun raw(context: Context): JSONObject =
        runCatching { JSONObject(file(context).readText()) }.getOrDefault(JSONObject())

    @Synchronized
    fun replace(context: Context, data: JSONObject) = file(context).writeText(data.toString())

    @Synchronized
    fun add(context: Context, key: String, title: String, artist: String, artwork: String?, ms: Long, newPlay: Boolean) {
        val all = raw(context)
        val now = LocalDateTime.now()
        val date = now.toLocalDate().toString()
        val day = all.optJSONObject(date) ?: JSONObject()
            .put("hours", JSONArray(List(24) { 0L })).put("tracks", JSONObject())
        val hours = day.getJSONArray("hours")
        hours.put(now.hour, hours.optLong(now.hour) + ms)
        val tracks = day.getJSONObject("tracks")
        val t = tracks.optJSONObject(key) ?: JSONObject()
        t.put("title", title).put("artist", artist).put("artwork", artwork ?: "")
            .put("ms", t.optLong("ms") + ms).put("plays", t.optInt("plays") + if (newPlay) 1 else 0)
        tracks.put(key, t)
        all.put(date, day)
        replace(context, all)
    }

    /** days = null means all time. */
    fun summary(context: Context, days: Long?): Summary {
        val all = raw(context)
        val from = days?.let { LocalDate.now().minusDays(it - 1).toString() }
        val hours = LongArray(24)
        val tracks = mutableMapOf<String, Played>()
        for (date in all.keys()) {
            if (from != null && date < from) continue
            val day = all.getJSONObject(date)
            val h = day.getJSONArray("hours")
            for (i in 0 until 24) hours[i] += h.optLong(i)
            val list = day.getJSONObject("tracks")
            for (key in list.keys()) {
                val t = list.getJSONObject(key)
                val old = tracks[key]
                tracks[key] = Played(
                    key, t.optString("title"), t.optString("artist"), t.optString("artwork").ifEmpty { null },
                    (old?.ms ?: 0) + t.optLong("ms"), (old?.plays ?: 0) + t.optInt("plays"),
                )
            }
        }
        val artists = tracks.values.groupBy { it.artist }.map { (name, list) ->
            Played(name, name, name, list.maxByOrNull { it.ms }?.artwork, list.sumOf { it.ms }, list.sumOf { it.plays })
        }
        return Summary(
            totalMs = tracks.values.sumOf { it.ms },
            plays = tracks.values.sumOf { it.plays },
            distinct = tracks.size,
            hours = hours.toList(),
            tracks = tracks.values.sortedByDescending { it.ms }.take(5),
            artists = artists.sortedByDescending { it.ms }.take(3),
        )
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
    }
}
