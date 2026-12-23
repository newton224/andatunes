package com.andatunes.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Prefs
import com.andatunes.app.data.Source
import com.andatunes.app.data.Stats
import com.andatunes.app.data.Track

/** Lets any song menu jump to an artist's songs. */
val LocalOpenArtist = staticCompositionLocalOf<(String) -> Unit> { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongSheet(vm: PlayerViewModel, track: Track, onClose: () -> Unit) {
    var page by remember { mutableStateOf("") }
    val context = LocalContext.current
    val openArtist = LocalOpenArtist.current
    fun done(action: () -> Unit) {
        action()
        onClose()
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Cream,
        contentColor = Ink,
    ) {
        Row(Modifier.padding(24.dp, 0.dp, 24.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(track.artwork, 56.dp, lift = 2.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Text(track.artist, maxLines = 1, color = Muted)
            }
        }
        HorizontalDivider(color = Muted.copy(alpha = 0.2f))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            when (page) {
                "playlist" -> {
                    var name by remember { mutableStateOf("") }
                    OutlinedTextField(
                        name, { name = it.take(40) }, Modifier.fillMaxWidth().padding(24.dp, 12.dp),
                        label = { Text("New playlist name") }, singleLine = true,
                    )
                    Action(Icons.Rounded.Add, "Create and add") { if (name.isNotBlank()) done { vm.addToPlaylist(name, track) } }
                    vm.playlists.forEach { p ->
                        Action(Icons.AutoMirrored.Rounded.PlaylistPlay, p.name) { done { vm.addToPlaylist(p.name, track) } }
                    }
                }
                "info" -> {
                    val plays = remember { Stats.summary(context, null).tracks.firstOrNull { it.key == track.key }?.plays }
                    Info("Title", track.title)
                    Info("Artist", track.artist)
                    Info("Length", "%d:%02d".format(track.durationSec / 60, track.durationSec % 60))
                    Info("Source", if (track.source == Source.AUDIUS) "Audius" else "This phone")
                    Info("Download", if (vm.isDownloaded(track)) "Saved on this phone" else if (track.downloadable) "Allowed" else "Not available")
                    if (plays != null) Info("Your plays", "$plays")
                }
                "sleep" -> {
                    val left = (Prefs.sleepAt - System.currentTimeMillis()) / 60_000
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        Action(Icons.Rounded.Bedtime, "$minutes minutes") {
                            done {
                                Prefs.sleepAfterSong = false
                                Prefs.sleepAt = System.currentTimeMillis() + minutes * 60_000L
                                vm.message = "Music stops in $minutes minutes"
                            }
                        }
                    }
                    Action(Icons.Rounded.MusicNote, "End of this song") {
                        done {
                            Prefs.sleepAt = 0
                            Prefs.sleepAfterSong = true
                        }
                    }
                    if (Prefs.sleepAt > 0 || Prefs.sleepAfterSong) {
                        Action(Icons.Rounded.Close, if (Prefs.sleepAt > 0) "Turn off (${left + 1} min left)" else "Turn off") {
                            done {
                                Prefs.sleepAt = 0
                                Prefs.sleepAfterSong = false
                            }
                        }
                    }
                }
                "equalizer" -> Column(Modifier.padding(24.dp, 8.dp)) { EqualizerControls() }
                "offset" -> {
                    val offset = Prefs.lyricsOffset(track.key)
                    Text(
                        "Lyrics offset: %+.1f seconds".format(offset / 1000f),
                        Modifier.padding(24.dp, 16.dp), fontWeight = FontWeight.Bold,
                    )
                    Action(Icons.Rounded.FastForward, "Show lyrics earlier") { Prefs.setLyricsOffset(track.key, offset + 500) }
                    Action(Icons.Rounded.FastRewind, "Show lyrics later") { Prefs.setLyricsOffset(track.key, offset - 500) }
                    Action(Icons.Rounded.Refresh, "Reset") { Prefs.setLyricsOffset(track.key, 0) }
                }
                else -> {
                    val loved = vm.isFavorite(track)
                    val disliked = track.key in vm.disliked
                    Action(if (loved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (loved) "Remove like" else "Like") {
                        done { vm.toggleFavorite(track) }
                    }
                    Action(Icons.Rounded.ThumbDown, if (disliked) "Remove dislike" else "Dislike") { done { vm.toggleDislike(track) } }
                    Action(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") { page = "playlist" }
                    when {
                        vm.isDownloaded(track) -> Action(Icons.Rounded.Delete, "Remove download") { done { vm.removeDownload(track) } }
                        track.downloadable -> Action(Icons.Rounded.Download, "Download") { done { vm.download(track) } }
                    }
                    Action(Icons.Rounded.Radio, "Start radio") { done { vm.startRadio(track) } }
                    Action(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") { done { vm.addToQueue(track, true) } }
                    Action(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") { done { vm.addToQueue(track, false) } }
                    if (track.source == Source.AUDIUS) {
                        Action(Icons.Rounded.Person, "Open artist") { done { openArtist(track.artist) } }
                    }
                    Action(Icons.Rounded.Info, "Song info") { page = "info" }
                    Action(Icons.Rounded.Equalizer, "Equalizer") { page = "equalizer" }
                    Action(Icons.Rounded.Bedtime, "Sleep timer") { page = "sleep" }
                    Action(Icons.Rounded.Tune, "Lyrics offset") { page = "offset" }
                    Action(Icons.Rounded.Share, "Share") { done { share(context, track) } }
                }
            }
        }
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(24.dp, 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Teal)
        Text(label, Modifier.padding(start = 20.dp))
    }
}

@Composable
private fun Info(label: String, value: String) {
    Column(Modifier.padding(24.dp, 8.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
        Text(value)
    }
}

private fun share(context: Context, track: Track) {
    val text = listOf("${track.title} by ${track.artist}", track.link).filter { it.isNotEmpty() }.joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share song"))
}
