package com.andatunes.app.ui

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
    if (vm.loading) return Loading()
    if (vm.trending.isEmpty()) return Empty("Nothing to show yet.", "Try again") { vm.loadTrending() }

    val featured = vm.trending.take(5)
    LazyColumn(Modifier.fillMaxSize()) {
        item { Banner(vm, featured) }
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
        item { SectionTitle("Song List") { onSeeAll("songs") } }
        items(minOf(vm.trending.size, 10)) { TrackRow(vm, vm.trending, it) }
    }
}

/** Sliding cards for the top trending songs. */
@Composable
private fun Banner(vm: PlayerViewModel, tracks: List<Track>) {
    val pager = rememberPagerState { tracks.size }
    LaunchedEffect(pager.settledPage) {
        if (!Prefs.autoBanner) return@LaunchedEffect
        delay(5000)
        pager.animateScrollToPage((pager.settledPage + 1) % tracks.size)
    }
    HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 24.dp), pageSpacing = 12.dp) { i ->
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.fillMaxWidth().height(150.dp).shadow(10.dp, shape).clip(shape).background(DarkTeal)
                .clickable { vm.play(tracks, i) },
        ) {
            AsyncImage(tracks[i].artwork, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, DarkTeal.copy(alpha = 0.9f))))
                    .padding(16.dp, 24.dp, 16.dp, 12.dp),
            ) {
                Text(tracks[i].title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tracks[i].artist, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1)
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
