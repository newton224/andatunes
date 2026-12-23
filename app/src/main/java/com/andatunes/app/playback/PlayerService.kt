package com.andatunes.app.playback

import androidx.media3.session.SessionResult
import androidx.media3.session.SessionCommand
import android.os.Bundle
import com.andatunes.app.widget.Widgets
import com.andatunes.app.lock.LockActivity
import androidx.media3.session.CommandButton
import android.provider.Settings
import android.content.IntentFilter
import android.content.Context
import android.content.BroadcastReceiver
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

    private var widgets: Widgets? = null

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (Prefs.on("lockPlayer", false) && current?.isPlaying == true && Settings.canDrawOverlays(context)) {
                runCatching {
                    context.startActivity(Intent(context, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    /** Shuffle and repeat in the media notification. */
    private fun buttons(player: Player): List<CommandButton> {
        val shuffle = CommandButton.Builder(
            if (player.shuffleModeEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
        ).setDisplayName("Shuffle").setSessionCommand(SHUFFLE).build()
        val icon = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> CommandButton.ICON_REPEAT_OFF
            Player.REPEAT_MODE_ALL -> CommandButton.ICON_REPEAT_ALL
            else -> CommandButton.ICON_REPEAT_ONE
        }
        val repeat = CommandButton.Builder(icon).setDisplayName("Repeat").setSessionCommand(REPEAT).build()
        return listOf(shuffle, repeat)
    }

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
        current = player
        widgets = Widgets(this, player).also { it.update() }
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
        // Show the lock screen player when the screen goes off during music.
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                widgets?.update()
                if (events.containsAny(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED)) {
                    session?.setMediaButtonPreferences(buttons(p))
                }
            }
        })
        clock.post(object : Runnable {
            override fun run() {
                record(player)
                if (player.isPlaying) widgets?.progress()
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

                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(
                        MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                            .add(SHUFFLE).add(REPEAT).build(),
                    ).build()

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    val p = session.player
                    when (customCommand.customAction) {
                        SHUFFLE.customAction -> p.shuffleModeEnabled = !p.shuffleModeEnabled
                        REPEAT.customAction -> p.repeatMode = (p.repeatMode + 2) % 3
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()
        session?.setMediaButtonPreferences(buttons(player))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        clock.removeCallbacksAndMessages(null)
        apply?.let { Prefs.store.unregisterOnSharedPreferenceChangeListener(it) }
        sound?.release()
        widgets?.stopped()
        current = null
        runCatching { unregisterReceiver(screenOff) }
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        private val SHUFFLE = SessionCommand("shuffle", Bundle.EMPTY)
        private val REPEAT = SessionCommand("repeat", Bundle.EMPTY)

        /** The player, for widgets and the lock screen in this same app. */
        var current: ExoPlayer? = null
            private set

        private const val TICK = 5_000L
    }
}
