package com.andatunes.app.ui

import android.widget.Toast
import android.net.ConnectivityManager
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.animation.AnimatedVisibility
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Prefs
import com.andatunes.app.data.Source
import com.andatunes.app.data.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val Faded = Color.White.copy(alpha = 0.6f)
private val Rail = Color.White.copy(alpha = 0.2f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(vm: PlayerViewModel, onSettings: () -> Unit, onClose: () -> Unit) {
    val track = vm.current ?: return
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val showLyrics = pager.currentPage == 1
    fun toggleLyrics() {
        scope.launch { pager.animateScrollToPage(1 - pager.currentPage) }
    }
    var showQueue by remember { mutableStateOf(false) }
    var showOutput by remember { mutableStateOf(false) }
    BackHandler { if (showLyrics) toggleLyrics() else onClose() }
    // On the lyrics page the controls hide after a few seconds; tap to bring them back.
    var controls by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    LaunchedEffect(showLyrics, touched, vm.lyrics.size) {
        controls = true
        if (showLyrics && vm.lyrics.isNotEmpty()) {
            delay(5000)
            controls = false
        }
    }
    val offset = Prefs.lyricsOffset(track.key)
    LightStatusIcons()

    // The empty pointerInput stops taps reaching the screen behind.
    Box(Modifier.fillMaxSize().background(DarkTeal).pointerInput(Unit) { detectTapGestures { } }) {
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
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    if (page == 0) Cover(track)
                    else Column(Modifier.statusBarsPadding().padding(24.dp, 56.dp, 24.dp, 0.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Artwork(track.artwork, 56.dp, lift = 0.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(track.artist, maxLines = 1, color = Faded)
                            }
                            val loved = vm.isFavorite(track)
                            IconButton(onClick = { vm.toggleFavorite(track) }) {
                                Icon(
                                    if (loved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    "Favourite", tint = if (loved) Coral else Color.White,
                                )
                            }
                            TrackMenu(vm, track, onDark = true)
                        }
                        Lyrics(vm, offset, Modifier.weight(1f).padding(top = 12.dp)) { touched++ }
                        if (vm.lyrics.isNotEmpty()) Text(
                            "Lyrics by LRCLIB", Modifier.padding(vertical = 8.dp),
                            color = Faded, style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Column(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        // Shade so the icons stay readable on bright covers.
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .statusBarsPadding().clickable(onClick = onClose).padding(8.dp).padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Faded))
                    if (!showLyrics) Text(
                        "Playing from ${vm.playingFrom}", Modifier.padding(top = 10.dp),
                        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            AnimatedVisibility(controls || !showLyrics) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp)) {
                if (!showLyrics) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            track.title.uppercase(), Modifier.basicMarquee(), maxLines = 1, color = Color.White,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            letterSpacing = 4.sp,
                        )
                        Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Faded)
                    }
                    val loved = vm.isFavorite(track)
                    IconButton(onClick = { vm.toggleFavorite(track) }) {
                        Icon(
                            if (loved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            "Favourite", tint = if (loved) Coral else Color.White,
                        )
                    }
                    TrackMenu(vm, track, onDark = true)
                }

                // The line being sung. Tap it for the full lyrics.
                if (!showLyrics) {
                val line = vm.lyrics.lastOrNull { it.timeMs != null && it.timeMs <= vm.positionMs + offset && it.text.isNotBlank() }?.text
                    ?: when {
                        vm.lyricsLoading -> "Finding lyrics..."
                        vm.lyrics.isEmpty() -> "No lyrics found"
                        else -> "Lyrics"
                    }
                Row(
                    Modifier.fillMaxWidth().clickable { toggleLyrics() }.padding(top = 20.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        line, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = Color.White, fontWeight = FontWeight.SemiBold,
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Faded)
                }
                }

                Progress(vm, track)

                ControlRow(
                    Prefs.text("playerButtons", "Classic"), vm.playing, vm.shuffle, vm.repeatMode, false,
                    vm::toggleShuffle, vm::previous, vm::toggle, vm::next, vm::cycleRepeat,
                    Modifier.padding(vertical = 8.dp),
                    first = {
                        IconButton(onClick = vm::cycleRepeat) {
                            Icon(
                                if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                "Repeat", tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Color.White else Coral,
                            )
                        }
                    },
                    last = {
                        IconButton(onClick = { showQueue = true }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = Color.White)
                        }
                    },
                )

                Volume()
                Footer(
                    vm, track, showLyrics,
                    onLyrics = ::toggleLyrics,
                    onSettings = onSettings,
                    onOutput = { showOutput = true },
                )
            }
            }
        }
    }

    if (showQueue) QueueSheet(vm) { showQueue = false }
    if (showOutput) OutputSheet { showOutput = false }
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
            bars.isAppearanceLightStatusBars = !Prefs.dark
            bars.isAppearanceLightNavigationBars = !Prefs.dark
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
    Box(Modifier.fillMaxSize().background(DarkTeal.copy(alpha = 0.65f)))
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
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.Gray.copy(alpha = 0.35f))) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).fillMaxHeight().background(fill))
        }
    }
}

/** A wavy line that fills as the song plays. Tap or drag to seek. */
@Composable
private fun Progress(vm: PlayerViewModel, track: Track) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val length = vm.durationMs.takeIf { it > 0 } ?: (track.durationSec * 1000)
    val fraction = drag ?: if (length > 0) (vm.positionMs.toFloat() / length).coerceIn(0f, 1f) else 0f

    Column(Modifier.fillMaxWidth()) {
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
            drawPath(path, Rail, style = stroke)
            clipRect(right = head) { drawPath(path, Teal, style = stroke) }
            val knob = Offset(head, waveY(head))
            drawCircle(Teal, 7.dp.toPx(), knob)
            drawCircle(Color.White, 2.5.dp.toPx(), knob)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(clock((fraction * length).toLong()), color = Faded, style = MaterialTheme.typography.labelSmall)
            Text(clock(length), color = Faded, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Controls the phone's media volume. */
@Composable
fun Volume(tint: Color = Faded) {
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
        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = tint)
        Bar(level, Coral, Modifier.weight(1f).padding(horizontal = 16.dp), { touching = true; set(it) }) {
            set(it)
            touching = false
        }
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = tint)
    }
}

@Composable
private fun Footer(vm: PlayerViewModel, track: Track, lyricsOpen: Boolean, onLyrics: () -> Unit, onSettings: () -> Unit, onOutput: () -> Unit) {
    val context = LocalContext.current
    val phone = remember { deviceName(context) }
    val saved = vm.isDownloaded(track)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        IconButton(onClick = onLyrics) {
            Icon(Icons.Rounded.Lyrics, "Lyrics", tint = if (lyricsOpen) Coral else Color.White)
        }
        Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
            IconButton(onClick = onOutput, Modifier.width(64.dp)) { Icon(Icons.Rounded.PhoneAndroid, "Output device", tint = Color.White) }
            IconButton(onClick = onSettings, Modifier.width(64.dp)) { Icon(Icons.Rounded.Settings, "Settings", tint = Color.White) }
        }
        IconButton(onClick = {
            // A toast, because the app's message bar is hidden behind this screen.
            val problem = when {
                track.source != Source.AUDIUS -> "This song is already on your phone"
                saved -> "Already downloaded"
                !track.downloadable -> "The artist has not allowed downloads"
                Prefs.wifiOnly && context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered ->
                    "Downloads are set to Wi-Fi only"
                else -> null
            }
            if (problem != null) Toast.makeText(context, problem, Toast.LENGTH_SHORT).show() else vm.download(track)
        }) {
            if (track.key in vm.downloading) CircularProgressIndicator(Modifier.size(20.dp), color = Coral, strokeWidth = 2.dp)
            else Icon(
                if (saved) Icons.Rounded.DownloadDone else Icons.Rounded.Download, "Download",
                tint = if (saved) Teal else if (track.downloadable) Color.White else Faded,
            )
        }
    }
    Text(
        phone, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Faded,
        style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun Lyrics(vm: PlayerViewModel, offset: Long, modifier: Modifier, onTouch: () -> Unit) {
    val lines = vm.lyrics
    Box(modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTouch() } }, Alignment.Center) {
        when {
            vm.lyricsLoading -> CircularProgressIndicator(color = Coral)
            lines.isEmpty() -> Text("No lyrics found for this song.", color = Faded)
            else -> {
                val state = rememberLazyListState()
                val active = lines.indexOfLast { it.timeMs != null && it.timeMs <= vm.positionMs + offset }
                LaunchedEffect(active) {
                    if (active >= 0) state.animateScrollToItem((active - 1).coerceAtLeast(0))
                }
                LazyColumn(Modifier.fillMaxSize(), state) {
                    itemsIndexed(lines) { i, line ->
                        val time = line.timeMs
                        val now = i == active || time == null
                        Text(
                            line.text,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (now) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    onTouch()
                                    time?.let { vm.seek((it - offset).coerceAtLeast(0)) }
                                }
                                // Soft focus on other lines (Android 12 and newer).
                                .then(if (now) Modifier else Modifier.blur(1.5.dp, BlurredEdgeTreatment.Unbounded))
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun clock(ms: Long): String = "%02d:%02d".format(ms / 60_000, ms / 1000 % 60)
