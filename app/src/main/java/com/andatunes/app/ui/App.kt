package com.andatunes.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.account.AccountViewModel
import com.andatunes.app.data.Track
import kotlinx.coroutines.launch

@Composable
fun App(vm: PlayerViewModel, account: AccountViewModel) {
    // "", "search", "songs", "albums", "album" or "profile"
    var screen by rememberSaveable { mutableStateOf("") }
    var albumTitle by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.openPlayer) {
        if (vm.openPlayer) {
            expanded = true
            vm.openPlayer = false
        }
    }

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

    val pager = rememberPagerState { 4 }
    var showOutput by remember { mutableStateOf(false) }
    // Where Back goes from the settings list.
    var settingsFrom by rememberSaveable { mutableStateOf("") }
    fun openSettings() {
        settingsFrom = ""
        screen = "settings"
    }
    val scope = rememberCoroutineScope()
    fun back() {
        screen = when {
            screen == "album" -> "albums"
            screen == "settings" -> settingsFrom
            screen.startsWith("settings/") -> "settings"
            else -> ""
        }
    }
    BackHandler(screen.isNotEmpty()) { back() }

    CompositionLocalProvider(
        LocalOpenArtist provides { artist ->
            vm.searchQuery = artist
            vm.search(artist)
            screen = "search"
            expanded = false
        },
    ) {
    Box(Modifier.fillMaxSize().background(Cream)) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                // The pager stays in place so the other screens return to the same spot.
                Column(Modifier.fillMaxSize()) {
                    HorizontalPager(pager, Modifier.weight(1f)) { page ->
                        val openAlbum: (com.andatunes.app.data.Album) -> Unit = { album ->
                            albumTitle = album.title
                            vm.openAlbum(album)
                            screen = "album"
                        }
                        Column(Modifier.fillMaxSize()) {
                            when (page) {
                                0 -> {
                                    HomeHeader(
                                        account.photo, account.name,
                                        onProfile = { screen = "profile" },
                                        onOutput = { showOutput = true },
                                        onSound = { screen = "settings/Equalizer" },
                                        onSearch = { screen = "search" },
                                    )
                                    Home(vm, { screen = it }, openAlbum)
                                }
                                1 -> {
                                    TabTitle("Explore")
                                    AlbumGrid(vm, openAlbum)
                                }
                                2 -> {
                                    TabTitle("Library")
                                    Library(vm)
                                }
                                else -> {
                                    TabTitle("Liked")
                                    if (vm.favorites.isEmpty()) Empty("Tap the heart on a song to save it here.")
                                    else TrackList(vm, vm.favorites)
                                }
                            }
                        }
                    }
                }
                if (screen.isNotEmpty()) Column(Modifier.fillMaxSize().background(Cream)) {
                    val title = when (screen) {
                        "search" -> "Search"
                        "songs" -> "Song List"
                        "albums" -> "New Albums"
                        "profile" -> "Profile"
                        "settings" -> "Settings"
                        "album" -> albumTitle
                        else -> screen.removePrefix("settings/")
                    }
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { back() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                        Text(
                            title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    when (screen) {
                        "search" -> SearchScreen(vm)
                        "songs" -> TrackList(vm, vm.trending)
                        "profile" -> ProfileScreen(account) {
                            settingsFrom = "profile"
                            screen = "settings"
                        }
                        "settings" -> SettingsList { screen = "settings/$it" }
                        "albums" -> AlbumGrid(vm) { album ->
                            albumTitle = album.title
                            vm.openAlbum(album)
                            screen = "album"
                        }
                        else -> if (screen.startsWith("settings/")) {
                            SettingsPage(screen.removePrefix("settings/"), vm, account)
                        } else when {
                            vm.albumLoading -> Loading()
                            vm.albumSongs.isEmpty() -> Empty("No songs available in this album.")
                            else -> TrackList(vm, vm.albumSongs)
                        }
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            vm.current?.let { MiniPlayer(vm, it) { expanded = true } }
            BottomBar(
                selected = when {
                    screen.startsWith("settings") -> 4
                    screen.isEmpty() -> pager.currentPage
                    else -> -1
                },
                onTab = {
                    screen = ""
                    scope.launch { pager.animateScrollToPage(it) }
                },
                onSettings = ::openSettings,
            )
        }
        if (expanded && vm.current != null) NowPlaying(
            vm,
            onSettings = {
                expanded = false
                openSettings()
            },
        ) { expanded = false }
        if (showOutput) OutputSheet { showOutput = false }
    }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, track: Track, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        color = DarkTeal,
        contentColor = Color.White,
        shape = shape,
        modifier = Modifier.padding(16.dp, 8.dp).shadow(12.dp, shape).clickable(onClick = onOpen),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp, 8.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.GraphicEq, null, tint = Teal)
            Artwork(track.artwork, 44.dp, Modifier.padding(start = 12.dp).size(44.dp), 0.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MutedOnDark,
                )
            }
            IconButton(onClick = vm::previous) { Icon(Icons.Rounded.SkipPrevious, "Previous") }
            FilledIconButton(
                onClick = vm::toggle,
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Coral, contentColor = Color.White),
            ) {
                Icon(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause")
            }
            IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Next") }
        }
    }
}

@Composable
private fun TabTitle(title: String) {
    Text(
        title, Modifier.padding(24.dp, 16.dp, 24.dp, 8.dp),
        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
    )
}
