package com.andatunes.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Saves favourites and listening history to a file you choose, and reads it back. */
object Backup {
    fun write(context: Context, target: Uri) {
        val data = JSONObject()
            .put("app", "Andatunes")
            .put("favorites", JSONArray(Favorites(context).all().map { it.toJson() }))
            .put("stats", Stats.raw(context))
        context.contentResolver.openOutputStream(target, "wt")!!.use { it.write(data.toString().toByteArray()) }
    }

    fun read(context: Context, source: Uri) {
        val text = context.contentResolver.openInputStream(source)!!.use { it.bufferedReader().readText() }
        val data = JSONObject(text)
        require(data.optString("app") == "Andatunes") { "This is not an Andatunes backup" }
        val saved = data.getJSONArray("favorites")
        val favorites = (0 until saved.length()).map { Track.fromJson(saved.getJSONObject(it)) }
        val store = Favorites(context)
        store.save((store.all() + favorites).distinctBy { it.key })
        Stats.replace(context, data.getJSONObject("stats"))
    }
}
