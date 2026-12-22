package com.andatunes.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Source
import com.andatunes.app.data.Track
import kotlinx.coroutines.delay

private val Faded = Color.White.copy(alpha = 0.6f)
private val Rail = Color.White.copy(alpha = 0.2f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit, onArtist: (String) -> Unit) {
    val track = vm.current ?: return
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    BackHandler { if (showLyrics) showLyrics = false else onClose() }
    LightStatusIcons()

    // The empty pointerInput stops taps reaching the screen behind.
    Box(Modifier.fillMaxSize().background(Ink).pointerInput(Unit) { detectTapGestures { } }) {
        Backdrop(track)
        Column(Modifier.fillMaxSize()) {
            var pulled by remember { mutableFloatStateOf(0f) }
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(showLyrics) {
                    if (!showLyrics) detectVerticalDragGestures(
                        onDragStart = { pulled = 0f },
                        onDragEnd = { if (pulled > 150f) onClose() },
                    ) { _, amount -> pulled += amount }
                },
            ) {
                if (showLyrics) Lyrics(vm, Modifier.statusBarsPadding().padding(32.dp, 56.dp, 32.dp, 0.dp))
                else Cover(track)

                Column(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().clickable(onClick = onClose)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Faded))
                    Text(
                        "Playing from ${vm.playingFrom}", Modifier.padding(top = 10.dp),
                        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            track.title, Modifier.basicMarquee(), maxLines = 1, color = Color.White,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Faded,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    TrackMenu(vm, track, onDark = true)
                }

                // The line being sung. Tap it for the full lyrics.
                val line = vm.lyrics.lastOrNull { it.timeMs != null && it.timeMs <= vm.positionMs && it.text.isNotBlank() }?.text
                    ?: when {
                        vm.lyricsLoading -> "Finding lyrics..."
                        vm.lyrics.isEmpty() -> "No lyrics found"
                        else -> "Lyrics"
                    }
                Row(
                    Modifier.fillMaxWidth().clickable { showLyrics = !showLyrics }.padding(top = 20.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        line, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = Color.White, fontWeight = FontWeight.SemiBold,
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Faded)
                }

                Progress(vm, track)

                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    Arrangement.SpaceEvenly,
                    Alignment.CenterVertically,
                ) {
                    Control(Icons.Rounded.FastRewind, "Previous", 56.dp, vm::previous)
                    Box(
                        Modifier.size(80.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Coral, Accent)))
                            .clickable(onClick = vm::toggle),
                        Alignment.Center,
                    ) {
                        Icon(
                            if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Play or pause", Modifier.size(48.dp), Color.White,
                        )
                    }
                    Control(Icons.Rounded.FastForward, "Next", 56.dp, vm::next)
                }

                Volume()
                Footer(
                    track, showLyrics,
                    onLyrics = { showLyrics = !showLyrics },
                    onArtist = { onArtist(track.artist) },
                    onQueue = { showQueue = true },
                )
            }
        }
    }

    if (showQueue) ModalBottomSheet(onDismissRequest = { showQueue = false }, containerColor = Cream) {
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Queue", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = vm::toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (vm.shuffle) Coral else Muted)
            }
            IconButton(onClick = vm::cycleRepeat) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repeat", tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Muted else Coral,
                )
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

/** White status bar icons while the dark player is open. */
@Composable
private fun LightStatusIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as Activity).window
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
        }
    }
}

/** A tiny copy of the cover stretched to full screen gives a soft blur on every Android version. */
@Composable
private fun Backdrop(track: Track) {
    val context = LocalContext.current
    AsyncImage(
        ImageRequest.Builder(context).data(track.artwork).size(12).allowHardware(false).build(),
        null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High,
    )
    Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.65f)))
}

/** Large cover that fades out into the backdrop. */
@Composable
private fun Cover(track: Track) {
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0.65f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
        Alignment.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.size(120.dp), Teal)
        // Audius also provides a sharper 1000px version of each cover.
        var url by remember(track.key) { mutableStateOf(track.artwork?.replace("480x480", "1000x1000")) }
        AsyncImage(
            url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            onError = { url = track.artwork },
        )
    }
}

@Composable
private fun Control(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, Modifier.size(72.dp)) { Icon(icon, label, Modifier.size(size), Color.White) }
}

/** Rounded bar. Tap or drag to set the value. */
@Composable
private fun Bar(value: Float, fill: Color, modifier: Modifier, onDrag: (Float) -> Unit, onDone: (Float) -> Unit) {
    val drag by rememberUpdatedState(onDrag)
    val done by rememberUpdatedState(onDone)
    Box(
        modifier.height(32.dp)
            .pointerInput(Unit) { detectTapGestures { done((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                var last = 0f
                detectHorizontalDragGestures(
                    onDragStart = { last = (it.x / size.width).coerceIn(0f, 1f); drag(last) },
                    onDragEnd = { done(last) },
                    onDragCancel = { done(last) },
                ) { change, _ ->
                    last = (change.position.x / size.width).coerceIn(0f, 1f)
                    drag(last)
                }
            },
        Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Rail)) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).fillMaxHeight().background(fill))
        }
    }
}

@Composable
private fun Progress(vm: PlayerViewModel, track: Track) {
    var drag by remember(track.key) { mutableStateOf<Float?>(null) }
    val length = vm.durationMs.takeIf { it > 0 } ?: (track.durationSec * 1000)
    val fraction = drag ?: if (length > 0) vm.positionMs.toFloat() / length else 0f

    Bar(fraction, Color.White, Modifier.fillMaxWidth(), { drag = it }) {
        vm.seek((it * length).toLong())
        drag = null
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        val at = (fraction * length).toLong().coerceIn(0, length.coerceAtLeast(0))
        Text(clock(at), color = Faded, style = MaterialTheme.typography.labelSmall)
        Text("-" + clock((length - at).coerceAtLeast(0)), color = Faded, style = MaterialTheme.typography.labelSmall)
    }
}

/** Controls the phone's media volume. */
@Composable
private fun Volume() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    fun read() = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    var level by remember { mutableFloatStateOf(read()) }
    var touching by remember { mutableStateOf(false) }
    // Keeps the bar in step with the volume buttons.
    LaunchedEffect(Unit) {
        while (true) {
            if (!touching) level = read()
            delay(400)
        }
    }
    fun set(v: Float) {
        level = v
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * max), 0) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Faded)
        Bar(level, Coral, Modifier.weight(1f).padding(horizontal = 16.dp), { touching = true; set(it) }) {
            set(it)
            touching = false
        }
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Faded)
    }
}

@Composable
private fun Footer(track: Track, lyricsOpen: Boolean, onLyrics: () -> Unit, onArtist: () -> Unit, onQueue: () -> Unit) {
    val context = LocalContext.current
    val phone = remember {
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        IconButton(onClick = onLyrics) {
            Icon(Icons.Rounded.Lyrics, "Lyrics", tint = if (lyricsOpen) Coral else Color.White)
        }
        Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
            // Opens Bluetooth settings to pick a speaker or headphones.
            IconButton(
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } },
                Modifier.width(64.dp),
            ) { Icon(Icons.Rounded.PhoneAndroid, "Output device", tint = Color.White) }
            IconButton(onClick = onArtist, Modifier.width(64.dp), enabled = track.source == Source.AUDIUS) {
                Icon(
                    Icons.Rounded.Person, "More from this artist",
                    tint = if (track.source == Source.AUDIUS) Color.White else Rail,
                )
            }
        }
        IconButton(onClick = onQueue) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = Color.White) }
    }
    Text(
        phone, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Faded,
        style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun Lyrics(vm: PlayerViewModel, modifier: Modifier) {
    val lines = vm.lyrics
    Box(modifier.fillMaxSize(), Alignment.Center) {
        when {
            vm.lyricsLoading -> CircularProgressIndicator(color = Coral)
            lines.isEmpty() -> Text("No lyrics found for this song.", color = Faded)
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
                            color = if (i == active || time == null) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.fillMaxWidth()
                                .clickable(enabled = time != null) { time?.let(vm::seek) }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun clock(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)
