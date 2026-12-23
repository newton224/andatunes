package com.andatunes.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** App settings, saved on the phone and observed by the screens. */
object Prefs {
    lateinit var store: SharedPreferences
        private set

    private var version by mutableStateOf(0)

    fun init(context: Context) {
        if (!::store.isInitialized) store = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    private fun flag(key: String, default: Boolean): Boolean {
        version
        return store.getBoolean(key, default)
    }

    private fun set(key: String, value: Boolean) {
        store.edit().putBoolean(key, value).apply()
        version++
    }

    var dark get() = flag("dark", false); set(v) = set("dark", v)
    var autoBanner get() = flag("autoBanner", true); set(v) = set("autoBanner", v)
    var autoplay get() = flag("autoplay", true); set(v) = set("autoplay", v)
    var skipSilence get() = flag("skipSilence", false); set(v) = set("skipSilence", v)
    var wifiOnly get() = flag("wifiOnly", false); set(v) = set("wifiOnly", v)
    var hideShort get() = flag("hideShort", true); set(v) = set("hideShort", v)
    var history get() = flag("history", true); set(v) = set("history", v)

    /** When the sleep timer stops the music; 0 means off. */
    var sleepAt: Long
        get() {
            version
            return store.getLong("sleepAt", 0)
        }
        set(v) {
            store.edit().putLong("sleepAt", v).apply()
            version++
        }

    var sleepAfterSong get() = flag("sleepAfterSong", false); set(v) = set("sleepAfterSong", v)

    fun lyricsOffset(key: String): Long {
        version
        return store.getLong("offset:$key", 0)
    }

    fun setLyricsOffset(key: String, ms: Long) {
        store.edit().putLong("offset:$key", ms).apply()
        version++
    }

    var speed: Float
        get() {
            version
            return store.getFloat("speed", 1f)
        }
        set(v) {
            store.edit().putFloat("speed", v).apply()
            version++
        }
}
