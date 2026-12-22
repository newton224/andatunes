package com.andatunes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Track
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit) {
    val track = vm.current ?: return
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    var showQueue by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    // The empty pointerInput stops taps reaching the screen behind.
    Surface(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, Modifier.padding(start = 8.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Close")
                }
                Box(Modifier.weight(1f)) {
                    PageHeader(if (pager.currentPage == 0) "Play" else "Lyrics", pager.currentPage, 2) {
                        TrackMenu(vm, track) { close ->
                            DropdownMenuItem(
                                text = { Text(if (pager.currentPage == 0) "Show lyrics" else "Show cover") },
                                onClick = {
                                    close()
                                    scope.launch { pager.animateScrollToPage(1 - pager.currentPage) }
                                },
                            )
                        }
                    }
                }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                if (page == 0) Cover(vm, track)
                else Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), Alignment.Center) { Lyrics(vm) }
            }
            Row(Modifier.padding(32.dp, 8.dp, 20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title.uppercase(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = 4.sp,
                    )
                    Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted)
                }
                val loved = vm.isFavorite(track)
                IconButton(onClick = { vm.toggleFavorite(track) }) {
                    Icon(
                        if (loved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Favourite", tint = if (loved) Coral else Muted,
                    )
                }
            }
            Progress(vm, track)
            Row(
                Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 24.dp),
                Arrangement.SpaceEvenly,
                Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repeat", tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Ink else Accent,
                    )
                }
                IconButton(onClick = vm::previous) { Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(36.dp)) }
                FilledIconButton(
                    onClick = vm::toggle,
                    modifier = Modifier.size(68.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Coral, contentColor = Color.White),
                ) {
                    Icon(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", Modifier.size(40.dp))
                }
                IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(36.dp)) }
                IconButton(onClick = { showQueue = true }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue") }
            }
        }
    }

    if (showQueue) ModalBottomSheet(onDismissRequest = { showQueue = false }, containerColor = Cream) {
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Queue", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = vm::toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (vm.shuffle) Coral else Ink)
            }
        }
        LazyColumn {
            itemsIndexed(vm.queueList) { i, item ->
                ListItem(
                    headlineContent = {
                        Text(item.title, maxLines = 1, color = if (item.key == track.key) Accent else Ink)
                    },
                    supportingContent = { Text(item.artist, maxLines = 1, color = Muted) },
                    leadingContent = { Artwork(item.artwork, 44.dp) },
                    modifier = Modifier.clickable { vm.jumpTo(i) },
                )
            }
        }
    }
}

/** Sleeve with a record sliding out, and the next cover peeking from the side. */
@Composable
private fun Cover(vm: PlayerViewModel, track: Track) {
    val index = vm.queueList.indexOfFirst { it.key == track.key }
    val next = vm.queueList.getOrNull(index + 1)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = minOf(maxWidth * 0.68f, maxHeight * 0.9f)
        Canvas(Modifier.align(Alignment.CenterStart).offset(x = 32.dp + size * 0.22f).size(size * 0.86f)) {
            drawCircle(Ink)
            for (ring in 1..4) drawCircle(Color.White.copy(alpha = 0.08f), this.size.minDimension * (0.18f + ring * 0.065f), style = Stroke(1.dp.toPx()))
            drawCircle(Coral, this.size.minDimension * 0.16f)
        }
        Artwork(track.artwork, size, Modifier.align(Alignment.CenterStart).offset(x = 32.dp), 24.dp)
        if (next != null) Artwork(
            next.artwork, size * 0.75f,
            Modifier.align(Alignment.CenterEnd).offset(x = size * 0.62f).clickable { vm.next() },
        )
    }
}

/** A wavy line that fills as the song plays. Tap or drag to seek. */
@Composable
private fun Progress(vm: PlayerViewModel, track: Track) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val length = vm.durationMs.takeIf { it > 0 } ?: (track.durationSec * 1000)
    val fraction = drag ?: if (length > 0) (vm.positionMs.toFloat() / length).coerceIn(0f, 1f) else 0f

    Column(Modifier.padding(horizontal = 32.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(48.dp)
                .pointerInput(track.key, length) {
                    detectTapGestures { vm.seek((it.x / size.width * length).toLong().coerceIn(0, length)) }
                }
                .pointerInput(track.key, length) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { drag?.let { vm.seek((it * length).toLong()) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            val mid = size.height / 2
            // Uneven wave that flattens towards both ends.
            fun waveY(x: Float): Float {
                val t = x / size.width
                val envelope = sin(PI * t).toFloat()
                return mid + envelope * envelope * size.height * 0.28f * sin(t * 4.5 * PI).toFloat()
            }
            val path = Path().apply {
                moveTo(0f, waveY(0f))
                var x = 0f
                while (x < size.width) {
                    x = minOf(x + 4f, size.width)
                    lineTo(x, waveY(x))
                }
            }
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
            val head = size.width * fraction
            drawPath(path, Ink.copy(alpha = 0.15f), style = stroke)
            clipRect(right = head) { drawPath(path, Teal, style = stroke) }
            val knob = Offset(head, waveY(head))
            drawCircle(Teal, 7.dp.toPx(), knob)
            drawCircle(Color.White, 2.5.dp.toPx(), knob)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(clock((fraction * length).toLong()), color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(clock(length), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Lyrics(vm: PlayerViewModel) {
    val lines = vm.lyrics
    when {
        vm.lyricsLoading -> CircularProgressIndicator(color = Teal)
        lines.isEmpty() -> Text("No lyrics found for this song.", color = Muted)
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
                        color = if (i == active || time == null) Ink else Ink.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = time != null) { time?.let(vm::seek) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun clock(ms: Long): String = "%02d:%02d".format(ms / 60_000, ms / 1000 % 60)
