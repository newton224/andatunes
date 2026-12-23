package com.andatunes.app.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.andatunes.app.data.Prefs

/** The phone's equalizer and bass boost, attached to our player only. */
class Sound(sessionId: Int) {
    // Some phones do not offer these effects, so each one may be missing.
    private val equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
    private val bass = runCatching { BassBoost(0, sessionId) }.getOrNull()

    init {
        // Tell the screens which bands this phone has.
        equalizer?.let { eq ->
            val bands = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            val range = eq.bandLevelRange
            Prefs.store.edit()
                .putString("eqBands", bands.joinToString(","))
                .putInt("eqMin", range[0].toInt())
                .putInt("eqMax", range[1].toInt())
                .apply()
        }
    }

    fun apply() {
        val on = Prefs.eqOn
        runCatching {
            equalizer?.let { eq ->
                val levels = Prefs.eqLevels
                for (i in 0 until eq.numberOfBands) {
                    eq.setBandLevel(i.toShort(), (levels.getOrNull(i) ?: 0).toShort())
                }
                eq.enabled = on
            }
        }
        runCatching {
            bass?.let {
                it.setStrength(Prefs.bass.toShort())
                it.enabled = on && Prefs.bass > 0
            }
        }
    }

    fun release() {
        equalizer?.release()
        bass?.release()
    }
}
