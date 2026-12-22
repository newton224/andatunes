package com.andatunes.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Track

private val tabs = listOf(
    "Listen Now" to Icons.Rounded.PlayCircle,
    "Search" to Icons.Rounded.Search,
    "Library" to Icons.Rounded.LibraryMusic,
)

@Composable
fun App(vm: PlayerViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    val context = LocalContext.current
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Box {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column {
                    vm.current?.let { MiniPlayer(vm, it) { expanded = true } }
                    NavigationBar {
                        tabs.forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(icon, null) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                Text(
                    tabs[tab].first,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 8.dp),
                )
                when (tab) {
                    0 -> ListenNow(vm)
                    1 -> SearchScreen(vm)
                    else -> Library(vm)
                }
            }
        }
        if (expanded && vm.current != null) NowPlaying(vm) { expanded = false }
    }
}

@Composable
private fun ListenNow(vm: PlayerViewModel) {
    when {
        vm.loading -> Loading()
        vm.trending.isEmpty() -> Empty("Nothing to show yet.", "Try again") { vm.loadTrending() }
        else -> TrackList(vm, vm.trending, "Trending on Audius")
    }
}

@Composable
private fun SearchScreen(vm: PlayerViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it; vm.search(it) },
        placeholder = { Text("Songs and artists on Audius") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
    when {
        vm.searching -> Loading()
        query.isNotBlank() && vm.results.isEmpty() -> Empty("No songs found.")
        query.isNotBlank() -> TrackList(vm, vm.results)
    }
}

@Composable
private fun Library(vm: PlayerViewModel) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) vm.loadPhone() }

    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("On this phone", "Downloaded").forEachIndexed { i, label ->
            FilterChip(selected = section == i, onClick = { section = i }, label = { Text(label) })
        }
    }
    if (section == 0) {
        when {
            !granted -> Empty("Allow access to see the songs on your phone.", "Allow") { ask.launch(permission) }
            vm.phone.isEmpty() -> Empty("No songs found on this phone.", "Refresh") { vm.loadPhone() }
            else -> TrackList(vm, vm.phone)
        }
    } else {
        if (vm.downloads.isEmpty()) Empty("Songs you download will appear here.")
        else TrackList(vm, vm.downloads)
    }
}

@Composable
private fun TrackList(vm: PlayerViewModel, tracks: List<Track>, header: String? = null) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (header != null) item {
            Text(header, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(20.dp, 8.dp))
        }
        itemsIndexed(tracks) { i, track ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.play(tracks, i) }.padding(20.dp, 8.dp, 8.dp, 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(track.artwork, 52.dp)
                TitleBlock(track, Modifier.weight(1f).padding(horizontal = 12.dp), vm.current?.key == track.key)
                DownloadButton(vm, track)
            }
        }
    }
}

@Composable
fun DownloadButton(vm: PlayerViewModel, track: Track) {
    when {
        track.key in vm.downloading -> Box(Modifier.size(48.dp), Alignment.Center) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        vm.isDownloaded(track) -> IconButton(onClick = { vm.removeDownload(track) }) {
            Icon(Icons.Rounded.DownloadDone, "Remove download", tint = MaterialTheme.colorScheme.primary)
        }
        track.downloadable -> IconButton(onClick = { vm.download(track) }) {
            Icon(Icons.Rounded.Download, "Download")
        }
    }
}

@Composable
fun TitleBlock(track: Track, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(modifier) {
        Text(
            track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Artwork(url: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size / 8))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        Alignment.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.size(size / 2), MaterialTheme.colorScheme.primary)
        AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, track: Track, onOpen: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(track.artwork, 44.dp)
            TitleBlock(track, Modifier.weight(1f).padding(horizontal = 12.dp))
            IconButton(onClick = vm::toggle) {
                Icon(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause")
            }
            IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Next") }
        }
    }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

@Composable
private fun Empty(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) Button(onClick = onAction, modifier = Modifier.padding(top = 16.dp)) { Text(action) }
    }
}
