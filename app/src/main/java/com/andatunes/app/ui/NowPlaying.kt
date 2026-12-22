package com.andatunes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.andatunes.app.PlayerViewModel

@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit) {
    val track = vm.current ?: return
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.systemBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close") }
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        Icons.Rounded.Lyrics, "Lyrics",
                        tint = if (showLyrics) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                if (showLyrics) Lyrics(vm)
                else BoxWithConstraints { Artwork(track.artwork, minOf(maxWidth, maxHeight)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TitleBlock(track, Modifier.weight(1f))
                DownloadButton(vm, track)
            }

            var dragging by remember { mutableStateOf<Float?>(null) }
            val length = vm.durationMs.takeIf { it > 0 } ?: (track.durationSec * 1000)
            Slider(
                value = dragging ?: vm.positionMs.toFloat(),
                onValueChange = { dragging = it },
                onValueChangeFinished = { dragging?.let { vm.seek(it.toLong()) }; dragging = null },
                valueRange = 0f..length.coerceAtLeast(1).toFloat(),
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(clock(dragging?.toLong() ?: vm.positionMs), style = MaterialTheme.typography.labelSmall)
                Text(clock(length), style = MaterialTheme.typography.labelSmall)
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                Arrangement.SpaceEvenly,
                Alignment.CenterVertically,
            ) {
                val on = MaterialTheme.colorScheme.primary
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (vm.shuffle) on else LocalContentColor.current)
                }
                IconButton(onClick = vm::previous) { Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(40.dp)) }
                FilledIconButton(onClick = vm::toggle, modifier = Modifier.size(72.dp)) {
                    Icon(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", Modifier.size(44.dp))
                }
                IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(40.dp)) }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repeat",
                        tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) LocalContentColor.current else on,
                    )
                }
            }
        }
    }
}

@Composable
private fun Lyrics(vm: PlayerViewModel) {
    val lines = vm.lyrics
    when {
        vm.lyricsLoading -> CircularProgressIndicator()
        lines.isEmpty() -> Text("No lyrics found for this song.")
        else -> {
            val state = rememberLazyListState()
            val active = lines.indexOfLast { it.timeMs != null && it.timeMs <= vm.positionMs }
            LaunchedEffect(active) {
                if (active >= 0) state.animateScrollToItem((active - 2).coerceAtLeast(0))
            }
            LazyColumn(Modifier.fillMaxSize(), state) {
                itemsIndexed(lines) { i, line ->
                    val time = line.timeMs
                    Text(
                        line.text,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (i == active || time == null) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = time != null) { time?.let(vm::seek) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun clock(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)
