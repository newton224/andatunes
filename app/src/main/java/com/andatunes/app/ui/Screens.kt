package com.andatunes.app.ui

import java.time.LocalTime
import com.andatunes.app.data.Recents
import androidx.compose.foundation.lazy.rememberLazyListState
import com.andatunes.app.data.Prefs
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Album
import com.andatunes.app.data.Track
import kotlinx.coroutines.delay

@Composable
fun Home(vm: PlayerViewModel, onSeeAll: (String) -> Unit, onAlbum: (Album) -> Unit) {
    val context = LocalContext.current
    val recents by produceState(emptyList<Track>(), vm.current?.key, vm.playing) {
        // The player saves the song a moment after it starts.
        value = Recents.all(context)
        delay(1500)
        value = Recents.all(context)
    }
    if (vm.trending.isEmpty() && recents.isEmpty()) {
        if (vm.loading) return Loading()
        return Empty("Could not load music. Check your internet.", "Try again") { vm.loadTrending() }
    }
    val picks = vm.trending.take(8)
    val rows = recents.ifEmpty { vm.trending.drop(8) }
    LazyColumn(Modifier.fillMaxSize()) {
        if (picks.isNotEmpty()) {
            item {
                val part = when (LocalTime.now().hour) {
                    in 5..11 -> "Morning"
                    in 12..16 -> "Afternoon"
                    in 17..21 -> "Evening"
                    else -> "Late-night"
                }
                Heading("$part picks", "Trending on Audius right now")
            }
            item { Picks(vm, picks) }
        } else if (!vm.loading) {
            item { TextButton(onClick = { vm.loadTrending() }) { Text("Trending did not load. Try again") } }
        }
        if (rows.isNotEmpty()) {
            item { Heading(if (recents.isEmpty()) "More to play" else "Recents") }
            item { RecentGrid(vm, rows) }
        }
        if (vm.albums.isNotEmpty()) {
            item { SectionTitle("New Albums") { onSeeAll("albums") } }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(vm.albums.take(10)) { AlbumCard(it, 104.dp) { onAlbum(it) } }
                }
            }
        }
        if (vm.trending.isNotEmpty()) item { SectionTitle("Song List") { onSeeAll("songs") } }
        items(minOf(vm.trending.size, 10)) { TrackRow(vm, vm.trending, it) }
    }
}

@Composable
private fun Heading(title: String, text: String? = null) {
    Column(Modifier.padding(24.dp, 16.dp, 24.dp, 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (text != null) Text(text, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Large cover cards that scroll sideways. */
@Composable
private fun Picks(vm: PlayerViewModel, tracks: List<Track>) {
    val state = rememberLazyListState()
    LaunchedEffect(Unit) {
        while (Prefs.autoBanner && tracks.size > 2) {
            delay(5000)
            if (!state.isScrollInProgress) {
                val next = if (state.canScrollForward) state.firstVisibleItemIndex + 1 else 0
                state.animateScrollToItem(next)
            }
        }
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(tracks.size) { i ->
            Column(Modifier.width(160.dp).clickable { vm.play(tracks, i) }) {
                Artwork(tracks[i].artwork, 160.dp, lift = 8.dp)
                Text(
                    tracks[i].title, Modifier.padding(top = 10.dp), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
                )
                Text(tracks[i].artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Songs in columns of three. */
@Composable
private fun RecentGrid(vm: PlayerViewModel, tracks: List<Track>) {
    LazyRow {
        items(tracks.chunked(3).size) { column ->
            Column(Modifier.fillParentMaxWidth(0.9f)) {
                for (i in column * 3 until minOf(column * 3 + 3, tracks.size)) TrackRow(vm, tracks, i)
            }
        }
    }
}

@Composable
private fun AlbumCard(album: Album, size: Dp, onClick: () -> Unit) {
    Column(Modifier.width(size).clickable(onClick = onClick)) {
        Artwork(album.artwork, size, lift = 12.dp)
        Text(
            album.title, Modifier.padding(top = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
        )
        Text(album.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun AlbumGrid(vm: PlayerViewModel, onAlbum: (Album) -> Unit) {
    LazyVerticalGrid(
        GridCells.Adaptive(140.dp),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(vm.albums) { AlbumCard(it, 140.dp) { onAlbum(it) } }
    }
}

@Composable
fun TrackList(vm: PlayerViewModel, tracks: List<Track>) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(tracks.size) { TrackRow(vm, tracks, it) }
    }
}

@Composable
fun SearchScreen(vm: PlayerViewModel) {
    val query = vm.searchQuery
    OutlinedTextField(
        value = query,
        onValueChange = { vm.searchQuery = it; vm.search(it) },
        placeholder = { Text("Songs and artists on Audius") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    )
    when {
        vm.searching -> Loading()
        query.isNotBlank() && vm.results.isEmpty() -> Empty("No songs found.")
        query.isNotBlank() -> TrackList(vm, vm.results)
    }
}

@Composable
fun Library(vm: PlayerViewModel) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) vm.loadPhone() }

    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("On this phone", "Favourites", "Downloaded", "Playlists").withIndex().toList()) { (i, label) ->
            FilterChip(selected = section == i, onClick = { section = i }, label = { Text(label) })
        }
    }
    when (section) {
        0 -> when {
            !granted -> Empty("Allow access to see the songs on your phone.", "Allow") { ask.launch(permission) }
            vm.phone.isEmpty() -> Empty("No songs found on this phone.", "Refresh") { vm.loadPhone() }
            else -> TrackList(vm, vm.phone)
        }
        1 -> if (vm.favorites.isEmpty()) Empty("Tap the heart on a song to save it here.")
        else TrackList(vm, vm.favorites)
        2 -> if (vm.downloads.isEmpty()) Empty("Songs you download will appear here.")
        else TrackList(vm, vm.downloads)
        else -> Playlists(vm)
    }
}

@Composable
private fun Playlists(vm: PlayerViewModel) {
    var open by rememberSaveable { mutableStateOf("") }
    val list = vm.playlists.firstOrNull { it.name == open }
    when {
        vm.playlists.isEmpty() -> Empty("Use a song's menu, then Add to playlist.")
        list == null -> LazyColumn(Modifier.fillMaxSize()) {
            items(vm.playlists) { p ->
                ListItem(
                    headlineContent = { Text(p.name, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(if (p.tracks.size == 1) "1 song" else "${p.tracks.size} songs") },
                    leadingContent = { Artwork(p.tracks.firstOrNull()?.artwork, 52.dp) },
                    modifier = Modifier.clickable { open = p.name },
                )
            }
        }
        else -> {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { open = "" }) { Text("‹ All playlists") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { vm.deletePlaylist(list.name) }) { Text("Delete") }
            }
            TrackList(vm, list.tracks)
        }
    }
}
