package com.andatunes.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Track

/** Big page title with little page dots underneath. */
@Composable
fun PageHeader(title: String, page: Int, pages: Int, action: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(24.dp, 12.dp, 16.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(pages) {
                    Box(
                        Modifier.size(if (it == page) 14.dp else 5.dp, 5.dp).clip(CircleShape)
                            .background(if (it == page) Coral else Muted.copy(alpha = 0.4f)),
                    )
                }
            }
        }
        action()
    }
}

@Composable
fun SectionTitle(title: String, onSeeAll: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(24.dp, 18.dp, 24.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (onSeeAll != null) Text(
            "See all  ›", Modifier.clickable(onClick = onSeeAll).padding(8.dp),
            color = Accent, style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
fun Artwork(url: String?, size: Dp, modifier: Modifier = Modifier, lift: Dp = 8.dp) {
    val shape = RoundedCornerShape(size / 8)
    Box(modifier.size(size).shadow(lift, shape).clip(shape).background(Card), Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.size(size / 2), Teal)
        AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun TrackRow(vm: PlayerViewModel, tracks: List<Track>, index: Int) {
    val track = tracks[index]
    Row(
        Modifier.fillMaxWidth().clickable { vm.play(tracks, index) }.padding(24.dp, 8.dp, 12.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track.artwork, 52.dp)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                color = if (vm.current?.key == track.key) Accent else Ink,
            )
            Text(
                track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = Muted,
            )
        }
        TrackMenu(vm, track)
    }
}

/** The two-dot menu: favourite and download. */
@Composable
fun TrackMenu(vm: PlayerViewModel, track: Track, onDark: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            modifier = if (onDark) Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.18f)) else Modifier,
        ) {
            val tint = if (onDark) Color.White else Muted
            if (track.key in vm.downloading) CircularProgressIndicator(Modifier.size(18.dp), color = tint, strokeWidth = 2.dp)
            else if (onDark) Icon(Icons.Rounded.MoreHoriz, "More", tint = tint)
            else Text("••", color = tint, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Card) {
            val close = { open = false }
            DropdownMenuItem(
                text = { Text(if (vm.isFavorite(track)) "Remove from favourites" else "Add to favourites") },
                onClick = { vm.toggleFavorite(track); close() },
            )
            when {
                vm.isDownloaded(track) -> DropdownMenuItem(
                    text = { Text("Remove download") },
                    onClick = { vm.removeDownload(track); close() },
                )
                track.downloadable -> DropdownMenuItem(
                    text = { Text("Download") },
                    onClick = { vm.download(track); close() },
                )
                track.source == com.andatunes.app.data.Source.AUDIUS -> DropdownMenuItem(
                    text = { Text("Artist has not allowed download") }, enabled = false, onClick = {},
                )
            }
        }
    }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Teal) }

@Composable
fun Empty(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(text, color = Muted)
        if (action != null) Button(onClick = onAction, modifier = Modifier.padding(top = 16.dp)) { Text(action) }
    }
}
