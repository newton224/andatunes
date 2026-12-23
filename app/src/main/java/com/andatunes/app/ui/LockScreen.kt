package com.andatunes.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.andatunes.app.data.Prefs
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val clockStyles = listOf("Stacked", "Classic", "Analog", "Flip", "Sideways")
val backgroundStyles = listOf("Cover", "Black", "Teal", "Sunset")
val cardStyles = listOf("Glass", "Teal", "Coral", "Bare")
val progressStyles = listOf("Wave", "Bar")

private data class Now(
    val title: String = "Nothing playing",
    val artist: String = "",
    val art: String? = null,
    val playing: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val position: Long = 0,
    val length: Long = 0,
)

private fun read(p: Player?): Now {
    val data = p?.currentMediaItem?.mediaMetadata ?: return Now()
    return Now(
        data.title?.toString().orEmpty(), data.artist?.toString().orEmpty(), data.artworkUri?.toString(),
        p.isPlaying, p.shuffleModeEnabled, p.repeatMode, p.currentPosition.coerceAtLeast(0), p.duration.coerceAtLeast(0),
    )
}

/** Also used for the preview in settings, where it needs no lock. */
@Composable
fun LockScreen(player: Player?, onUnlock: () -> Unit) {
    val now by produceState(read(player), player) {
        while (true) {
            value = read(player)
            delay(300)
        }
    }
    val time by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000)
        }
    }
    val background = Prefs.text("lockBackground", "Cover")
    var pulled by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = { pulled = 0f },
                onDragEnd = { if (pulled < -200f) onUnlock() },
            ) { _, amount -> pulled += amount }
        },
    ) {
        when (background) {
            "Cover" -> {
                val context = LocalContext.current
                AsyncImage(
                    ImageRequest.Builder(context).data(now.art).size(12).build(), null,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                )
                Box(Modifier.fillMaxSize().background(DarkTeal.copy(alpha = 0.6f)))
            }
            "Teal" -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Teal, DarkTeal, Color.Black))))
            "Sunset" -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Coral, DarkTeal))))
        }
        if (Prefs.on("lockEdge", true)) EdgeLights(now.playing)

        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Clock(Prefs.text("lockClock", "Stacked"), time) }
            if (Prefs.on("lockDate", true)) Text(
                time.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
                Modifier.padding(bottom = 16.dp), color = Color.White.copy(alpha = 0.8f),
            )
            PlayerCard(player, now)
            Text("Swipe up to unlock", Modifier.padding(top = 16.dp), color = Color.White.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun Clock(style: String, time: LocalDateTime) {
    val hour = "%02d".format(time.hour)
    val minute = "%02d".format(time.minute)
    when (style) {
        "Classic" -> Text("$hour:$minute", color = Color.White, fontSize = 88.sp, fontWeight = FontWeight.Thin)
        "Sideways" -> Text(
            "$hour:$minute", Modifier.sideways(), color = Color(0xFFF4EDE4),
            fontSize = 96.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
        )
        "Flip" -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(hour, minute).forEach {
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(DarkTeal).padding(18.dp, 8.dp)) {
                    Text(it, color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.matchParentSize(), Alignment.Center) {
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.Black.copy(alpha = 0.6f)))
                    }
                }
            }
        }
        "Analog" -> Canvas(Modifier.size(220.dp)) {
            val radius = size.minDimension / 2
            for (i in 0 until 60) {
                val angle = i * PI / 30
                val inner = radius * if (i % 5 == 0) 0.85f else 0.93f
                drawLine(
                    Color.White.copy(alpha = if (i % 5 == 0) 0.9f else 0.35f),
                    center + Offset((sin(angle) * inner).toFloat(), (-cos(angle) * inner).toFloat()),
                    center + Offset((sin(angle) * radius).toFloat(), (-cos(angle) * radius).toFloat()),
                    2.dp.toPx(),
                )
            }
            fun hand(turn: Double, length: Float, color: Color, width: Float) {
                val angle = turn * 2 * PI
                drawLine(
                    color, center,
                    center + Offset((sin(angle) * radius * length).toFloat(), (-cos(angle) * radius * length).toFloat()),
                    width, StrokeCap.Round,
                )
            }
            hand((time.hour % 12 + time.minute / 60.0) / 12, 0.5f, Color.White, 7.dp.toPx())
            hand(time.minute / 60.0, 0.72f, Teal, 5.dp.toPx())
            hand(time.second / 60.0, 0.8f, Coral, 2.dp.toPx())
            drawCircle(Coral, 6.dp.toPx())
        }
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(hour, color = Color.White, fontSize = 120.sp, lineHeight = 120.sp, fontWeight = FontWeight.Black)
            Text(minute, color = Coral, fontSize = 120.sp, lineHeight = 120.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** Turns text on its side and swaps its width and height to match. */
private fun Modifier.sideways() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            (placeable.height - placeable.width) / 2, (placeable.width - placeable.height) / 2,
        ) { rotationZ = -90f }
    }
}

@Composable
private fun PlayerCard(player: Player?, now: Now) {
    val style = Prefs.text("lockCard", "Glass")
    val shape = RoundedCornerShape(28.dp)
    val look = when (style) {
        "Glass" -> Modifier
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.07f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Teal.copy(alpha = 0.3f), Coral.copy(alpha = 0.6f))), shape)
        "Teal" -> Modifier.background(DarkTeal)
        "Coral" -> Modifier.background(Color(0xFFC4533A))
        else -> Modifier
    }
    Column(Modifier.fillMaxWidth().clip(shape).then(look).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(now.art, 60.dp, lift = 0.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(now.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Text(now.artist, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            }
        }
        val fraction = if (now.length > 0) now.position.toFloat() / now.length else 0f
        Canvas(Modifier.fillMaxWidth().height(28.dp).padding(vertical = 4.dp)) {
            val mid = size.height / 2
            val path = Path().apply {
                moveTo(0f, mid)
                if (Prefs.text("lockProgress", "Wave") == "Wave") {
                    var x = 0f
                    while (x < size.width) {
                        x = min(x + 4f, size.width)
                        val t = x / size.width
                        lineTo(x, mid + sin(t * 12 * PI).toFloat() * sin(t * PI).toFloat() * size.height * 0.4f)
                    }
                } else lineTo(size.width, mid)
            }
            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            drawPath(path, Color.White.copy(alpha = 0.25f), style = stroke)
            drawContext.canvas.save()
            drawContext.canvas.clipRect(0f, 0f, size.width * fraction, size.height)
            drawPath(path, if (style == "Coral") Color.White else Coral, style = stroke)
            drawContext.canvas.restore()
        }
        ControlRow(
            Prefs.text("lockButtons", "Classic"), now.playing, now.shuffle, now.repeat, Prefs.on("lockModes", true),
            onShuffle = { player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } },
            onPrevious = { player?.seekToPrevious() },
            onToggle = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
            onNext = { player?.seekToNext() },
            onRepeat = { player?.let { it.repeatMode = (it.repeatMode + 2) % 3 } },
        )
    }
}

/** A band of light that travels round the screen edge while music plays. */
@Composable
private fun EdgeLights(playing: Boolean) {
    val turn by rememberInfiniteTransition(label = "edge").animateFloat(
        0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "turn",
    )
    Canvas(Modifier.fillMaxSize()) {
        if (!playing) return@Canvas
        val width = 6.dp.toPx()
        // Only the colours turn; the outline stays on the screen edge.
        val colors = listOf(Coral, Teal, Color.Transparent, Coral, Teal, Color.Transparent, Coral)
        val angle = turn
        val shader = android.graphics.SweepGradient(
            center.x, center.y, colors.map { c -> android.graphics.Color.argb(c.alpha, c.red, c.green, c.blue) }.toIntArray(), null,
        )
        shader.setLocalMatrix(android.graphics.Matrix().apply { setRotate(angle, center.x, center.y) })
        drawRoundRect(
            androidx.compose.ui.graphics.ShaderBrush(shader),
            topLeft = Offset(width / 2, width / 2),
            size = androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius(36.dp.toPx()),
            style = Stroke(width),
        )
    }
}
