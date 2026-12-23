package com.andatunes.app.playback

import com.andatunes.app.data.Stats
import com.andatunes.app.data.Prefs
import androidx.media3.common.Player
import android.os.Looper
import android.os.Handler
import android.content.SharedPreferences
import android.media.AudioManager
import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.andatunes.app.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Keeps music playing in the background and shows the media notification. */
class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null
    private var sound: Sound? = null
    private val clock = Handler(Looper.getMainLooper())
    private var countingId: String? = null
    private var heardMs = 0L
    private var counted = false
    private var apply: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private fun record(player: Player) {
        val item = player.currentMediaItem ?: return
        if (!player.isPlaying || !Prefs.history) return
        if (item.mediaId != countingId) {
            countingId = item.mediaId
            heardMs = 0
            counted = false
        }
        heardMs += TICK
        // A song counts as played after 30 seconds.
        val newPlay = !counted && heardMs >= 30_000
        if (newPlay) counted = true
        val data = item.mediaMetadata
        Stats.add(
            this, item.mediaId, data.title?.toString().orEmpty(), data.artist?.toString().orEmpty(),
            data.artworkUri?.toString(), TICK, newPlay,
        )
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        val audioId = getSystemService(AudioManager::class.java).generateAudioSessionId()
        player.setAudioSessionId(audioId)
        val effects = Sound(audioId).also { sound = it }
        apply = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            effects.apply()
            player.skipSilenceEnabled = Prefs.skipSilence
            player.setPlaybackSpeed(Prefs.speed)
            player.pauseAtEndOfMediaItems = Prefs.sleepAfterSong
        }.also {
            Prefs.store.registerOnSharedPreferenceChangeListener(it)
            it.onSharedPreferenceChanged(Prefs.store, null)
        }
        clock.post(object : Runnable {
            override fun run() {
                record(player)
                // Sleep timer: works while the app is closed.
                if (Prefs.sleepAt in 1..System.currentTimeMillis()) {
                    Prefs.sleepAt = 0
                    player.pause()
                }
                clock.postDelayed(this, TICK)
            }
        })
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) Prefs.sleepAfterSong = false
            }
        })
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(open)
            .setCallback(object : MediaSession.Callback {
                // The address is dropped between app and service, so restore it here.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                    mediaItems.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList(),
                )
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        clock.removeCallbacksAndMessages(null)
        apply?.let { Prefs.store.unregisterOnSharedPreferenceChangeListener(it) }
        sound?.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val TICK = 5_000L
    }
}
