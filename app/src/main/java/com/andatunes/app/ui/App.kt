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

    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    fun back() {
        screen = when {
            screen == "album" -> "albums"
            screen == "settings" -> "profile"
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
                    // One header for both pages: tap a title, or swipe.
                    HomeHeader(
                        photo = account.photo,
                        page = pager.currentPage,
                        onPage = { scope.launch { pager.animateScrollToPage(it) } },
                        onProfile = { screen = "profile" },
                        onSearch = { screen = "search" },
                    )
                    HorizontalPager(pager, Modifier.weight(1f)) { page ->
                    Column(Modifier.fillMaxSize()) {
                        if (page == 0) Home(vm, { screen = it }) { album ->
                            albumTitle = album.title
                            vm.openAlbum(album)
                            screen = "album"
                        } else Library(vm)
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
                        "profile" -> ProfileScreen(account) { screen = "settings" }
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
        }
        if (expanded && vm.current != null) NowPlaying(vm) { expanded = false }
    }
    }
}

@Composable
private fun HomeHeader(photo: String?, page: Int, onPage: (Int) -> Unit, onProfile: () -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(photo, 40.dp, Modifier.clickable(onClick = onProfile))
        Spacer(Modifier.width(8.dp))
        listOf("Music", "Library").forEachIndexed { i, title ->
            val selected = page == i
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPage(i) }.padding(8.dp, 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Ink else Muted,
                )
                Box(
                    Modifier.padding(top = 2.dp).size(18.dp, 4.dp).clip(CircleShape)
                        .background(if (selected) Coral else Color.Transparent),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        FilledIconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search") }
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
