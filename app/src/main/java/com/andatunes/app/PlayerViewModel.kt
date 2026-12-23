package com.andatunes.app

import org.json.JSONArray
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.andatunes.app.data.FileTracks
import android.os.Bundle
import com.andatunes.app.data.Shelf
import com.andatunes.app.data.Playlist
import com.andatunes.app.data.Source
import com.andatunes.app.data.Prefs
import android.net.ConnectivityManager
import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.andatunes.app.data.Album
import com.andatunes.app.data.AudiusApi
import com.andatunes.app.data.Favorites
import com.andatunes.app.data.Downloads
import com.andatunes.app.data.LocalLibrary
import com.andatunes.app.data.LyricLine
import com.andatunes.app.data.LyricsApi
import com.andatunes.app.data.Track
import com.andatunes.app.playback.PlayerService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Downloads(app)
    private var controller: MediaController? = null
    private val queue = mutableMapOf<String, Track>()
    private val favoriteStore = Favorites(app)

    var searchQuery by mutableStateOf("")
    var playingFrom by mutableStateOf(""); private set
    private val shelf = Shelf(app)
    var playlists by mutableStateOf(shelf.playlists()); private set
    var disliked by mutableStateOf(shelf.disliked()); private set
    var queueList by mutableStateOf<List<Track>>(emptyList()); private set
    var favorites by mutableStateOf(favoriteStore.all()); private set
    var albums by mutableStateOf<List<Album>>(emptyList()); private set
    var albumSongs by mutableStateOf<List<Track>>(emptyList()); private set
    var albumLoading by mutableStateOf(false); private set
    private var albumJob: Job? = null

    var trending by mutableStateOf<List<Track>>(emptyList()); private set
    var results by mutableStateOf<List<Track>>(emptyList()); private set
    var phone by mutableStateOf<List<Track>>(emptyList()); private set
    var downloads by mutableStateOf(store.all()); private set
    var downloading by mutableStateOf<Set<String>>(emptySet()); private set
    var loading by mutableStateOf(false); private set
    var searching by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    var current by mutableStateOf<Track?>(null); private set
    var playing by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0L); private set
    var durationMs by mutableStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF); private set

    var lyrics by mutableStateOf<List<LyricLine>>(emptyList()); private set
    var lyricsLoading by mutableStateOf(false); private set
    private var lyricsJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val token = SessionToken(app, ComponentName(app, PlayerService::class.java))
            val c = MediaController.Builder(app, token).buildAsync().await()
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = sync()
                override fun onPlayerError(error: PlaybackException) {
                    message = "Could not play this song. Check your connection."
                }
            })
            sync()
            pending?.let { playFile(it) }
            while (true) {
                positionMs = c.currentPosition.coerceAtLeast(0)
                delay(250)
            }
        }
        loadTrending()
    }

    private fun sync() {
        val c = controller ?: return
        playing = c.isPlaying
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
        durationMs = c.duration.coerceAtLeast(0)
        val item = c.currentMediaItem
        val track = item?.let { queue[it.mediaId] }
        if (track != current) {
            current = track
            loadLyrics(track)
        }
        currentIndex = c.currentMediaItemIndex
        if (Prefs.autoplay && track != null && c.repeatMode == Player.REPEAT_MODE_OFF &&
            currentIndex == c.mediaItemCount - 1
        ) extendQueue(track)
    }

    private fun loadLyrics(track: Track?) {
        lyricsJob?.cancel()
        lyrics = emptyList()
        lyricsLoading = track != null
        if (track == null) return
        lyricsJob = viewModelScope.launch {
            lyrics = runCatching { LyricsApi.find(track) }.getOrDefault(emptyList())
            lyricsLoading = false
        }
    }

    private fun trendingFile() = File(getApplication<Application>().cacheDir, "trending.json")

    fun loadTrending() {
        viewModelScope.launch {
            loading = true
            if (trending.isEmpty()) runCatching {
                val saved = JSONArray(trendingFile().readText())
                trending = (0 until saved.length()).map { Track.fromJson(saved.getJSONObject(it)) }
            }
            // Try a few times, as mobile connections often drop a first request.
            var result = runCatching { AudiusApi.trending() }
            for (wait in listOf(2_000L, 5_000L)) {
                if (result.isSuccess) break
                delay(wait)
                result = runCatching { AudiusApi.trending() }
            }
            result.onSuccess {
                trending = it
                runCatching { trendingFile().writeText(JSONArray(it.map(Track::toJson)).toString()) }
            }
                .onFailure { message = "Could not load music. Check your connection." }
            loading = false
        }
        viewModelScope.launch { runCatching { AudiusApi.albums() }.onSuccess { albums = it } }
    }

    fun openAlbum(album: Album) {
        albumJob?.cancel()
        albumSongs = emptyList()
        albumLoading = true
        albumJob = viewModelScope.launch {
            runCatching { AudiusApi.albumTracks(album.id) }
                .onSuccess { albumSongs = it }
                .onFailure { message = "Could not load this album." }
            albumLoading = false
        }
    }

    fun isFavorite(t: Track) = favorites.any { it.key == t.key }

    fun toggleFavorite(t: Track) {
        favorites = if (isFavorite(t)) favorites.filterNot { it.key == t.key } else listOf(t) + favorites
        favoriteStore.save(favorites)
    }

    var currentIndex by mutableStateOf(0); private set
    private var extending = false

    /** AutoPlay: add more music when the queue reaches its last song. */
    private fun extendQueue(last: Track) {
        if (extending) return
        extending = true
        viewModelScope.launch {
            val more = runCatching {
                val byArtist = if (last.source == Source.AUDIUS) AudiusApi.search(last.artist) else emptyList()
                (byArtist.take(5) + trending.shuffled()).distinctBy { it.key }
                    .filter { it.key !in queue && it.key !in disliked }.take(10)
            }.getOrDefault(emptyList())
            controller?.let { c ->
                more.forEach { queue[it.key] = it }
                queueList = queueList + more
                c.addMediaItems(more.map(::mediaItem))
            }
            extending = false
        }
    }

    fun toggleAutoplay() {
        Prefs.autoplay = !Prefs.autoplay
        sync()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index !in queueList.indices) return
        queueList = queueList.filterIndexed { i, _ -> i != index }
        c.removeMediaItem(index)
    }

    fun moveUp(index: Int) {
        val c = controller ?: return
        if (index !in 1 until queueList.size) return
        queueList = queueList.toMutableList().apply { add(index - 1, removeAt(index)) }
        c.moveMediaItem(index, index - 1)
    }

    fun removeAllDownloads() {
        downloads.forEach { store.remove(it) }
        downloads = store.all()
        message = "Downloads removed"
    }

    fun reloadSaved() {
        favorites = favoriteStore.all()
        playlists = shelf.playlists()
        downloads = store.all()
    }

    fun addToQueue(t: Track, next: Boolean) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return play(listOf(t), 0)
        val index = if (next) (c.currentMediaItemIndex + 1).coerceAtMost(queueList.size) else queueList.size
        queue[t.key] = t
        queueList = queueList.toMutableList().apply { add(index, t) }
        c.addMediaItem(index, mediaItem(t))
        message = if (next) "Playing next" else "Added to queue"
    }

    /** The chosen song followed by similar music. */
    fun startRadio(t: Track) {
        viewModelScope.launch {
            val similar = runCatching {
                if (t.source == Source.AUDIUS) AudiusApi.search(t.artist) else emptyList()
            }.getOrDefault(emptyList())
            val list = (listOf(t) + (similar.take(8) + trending.shuffled()).filter { it.key !in disliked })
                .distinctBy { it.key }.take(25)
            play(list, 0)
            message = "Radio started"
        }
    }

    fun toggleDislike(t: Track) {
        val add = t.key !in disliked
        disliked = if (add) disliked + t.key else disliked - t.key
        shelf.saveDisliked(disliked)
        if (add) {
            if (isFavorite(t)) toggleFavorite(t)
            if (current?.key == t.key) next()
            message = "AutoPlay and radio will skip this song"
        }
    }

    fun addToPlaylist(name: String, t: Track) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val old = playlists.firstOrNull { it.name.equals(clean, true) }
        playlists = if (old == null) playlists + Playlist(clean, listOf(t)) else playlists.map {
            if (it === old) it.copy(tracks = (it.tracks + t).distinctBy { track -> track.key }) else it
        }
        shelf.savePlaylists(playlists)
        message = "Added to ${old?.name ?: clean}"
    }

    fun deletePlaylist(name: String) {
        playlists = playlists.filterNot { it.name == name }
        shelf.savePlaylists(playlists)
    }

    fun jumpTo(index: Int) {
        controller?.run {
            seekTo(index, 0)
            prepare()
            play()
        }
    }

    fun search(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            results = emptyList()
            searching = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(400)
            searching = true
            runCatching { AudiusApi.search(query.trim()) }
                .onSuccess { results = it }
                .onFailure { message = "Search failed. Check your connection." }
            searching = false
        }
    }

    fun loadPhone() {
        viewModelScope.launch {
            phone = runCatching { LocalLibrary.songs(getApplication()) }.getOrDefault(emptyList())
                .filter { !Prefs.hideShort || it.durationSec >= 30 }
        }
    }

    private var pending: Uri? = null

    /** Plays a file opened from another app, such as a file manager. */
    fun playFile(uri: Uri) {
        if (controller == null) {
            pending = uri
            return
        }
        pending = null
        viewModelScope.launch {
            val track = withContext(Dispatchers.IO) { FileTracks.read(getApplication(), uri) }
            play(listOf(track), 0)
            playingFrom = "Files"
            openPlayer = true
        }
    }

    /** Set when the full player should appear. */
    var openPlayer by mutableStateOf(false)

    fun play(tracks: List<Track>, index: Int) {
        val c = controller ?: return
        // Prefer the offline copy when there is one.
        playingFrom = when {
            tracks === results -> "Search"
            tracks === trending -> "Trending"
            tracks === albumSongs -> "Album"
            tracks === favorites -> "Favourites"
            tracks === downloads -> "Downloads"
            tracks === phone -> "This phone"
            else -> "Trending"
        }
        val offline = downloads.associateBy { it.key }
        val list = tracks.map { offline[it.key] ?: it }
        queue.clear()
        list.forEach { queue[it.key] = it }
        queueList = list
        c.setMediaItems(list.map(::mediaItem), index, 0)
        c.prepare()
        c.play()
    }

    private fun mediaItem(t: Track): MediaItem {
        val uri = Uri.parse(t.uri)
        return MediaItem.Builder()
            .setMediaId(t.key)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(t.title).setArtist(t.artist)
                    .setArtworkUri(t.artwork?.let(Uri::parse))
                    // The whole song travels along so widgets can save it as a favourite.
                    .setExtras(Bundle().apply { putString("track", t.toJson().toString()) })
                    .build(),
            )
            .build()
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            c.prepare()
            c.play()
        }
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seek(ms: Long) { controller?.seekTo(ms); positionMs = ms }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun isDownloaded(t: Track) = downloads.any { it.key == t.key }

    fun download(t: Track) {
        if (t.key in downloading) return
        val network = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        if (Prefs.wifiOnly && network.isActiveNetworkMetered) {
            message = "Downloads are set to Wi-Fi only"
            return
        }
        viewModelScope.launch {
            downloading = downloading + t.key
            runCatching { store.download(t) }
                .onSuccess { message = "Downloaded ${t.title}" }
                .onFailure { message = "Download failed: ${it.message}" }
            downloads = store.all()
            downloading = downloading - t.key
        }
    }

    fun removeDownload(t: Track) {
        store.remove(t)
        downloads = store.all()
    }

    override fun onCleared() {
        controller?.release()
    }
}
