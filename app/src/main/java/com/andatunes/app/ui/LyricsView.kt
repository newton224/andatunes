package com.andatunes.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Prefs

val lyricStyles = listOf("Focus", "Word by word", "Spotlight", "Highlight", "Glow", "Clean")
val lyricSizes = listOf("Medium", "Large", "Small")
val lyricAligns = listOf("Left", "Centre")

@Composable
fun Lyrics(vm: PlayerViewModel, offset: Long, modifier: Modifier, onTouch: () -> Unit) {
    val lines = vm.lyrics
    val style = Prefs.text("lyricStyle", lyricStyles.first())
    val size = when (Prefs.text("lyricSize", lyricSizes.first())) {
        "Small" -> 20.sp
        "Large" -> 34.sp
        else -> 26.sp
    }
    val centred = style == "Spotlight" || Prefs.text("lyricAlign", lyricAligns.first()) == "Centre"

    Box(modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTouch() } }, Alignment.Center) {
        when {
            vm.lyricsLoading -> CircularProgressIndicator(color = Coral)
            lines.isEmpty() -> Text("No lyrics found for this song.", color = Color.White.copy(alpha = 0.6f))
            else -> {
                val state = rememberLazyListState()
                val position = vm.positionMs + offset
                val active = lines.indexOfLast { it.timeMs != null && it.timeMs <= position }
                LaunchedEffect(active, style) {
                    if (active >= 0) state.animateScrollToItem((active - 1).coerceAtLeast(0))
                }
                LazyColumn(Modifier.fillMaxSize(), state) {
                    itemsIndexed(lines) { i, line ->
                        val time = line.timeMs
                        // Lyrics without timing are all shown bright.
                        val now = i == active || time == null
                        val color by animateColorAsState(
                            if (now) Color.White else Color.White.copy(alpha = if (style == "Clean") 0.55f else 0.35f),
                            label = "line",
                        )
                        val scale by animateFloatAsState(
                            if (style != "Spotlight" || now) 1f else 0.7f, label = "scale",
                        )
                        // How much of the line has been sung, estimated from its length in time.
                        val text = buildAnnotatedString {
                            if (style == "Word by word" && i == active && time != null) {
                                val end = lines.getOrNull(i + 1)?.timeMs ?: (time + 4000)
                                val length = ((end - time) * 0.85f).coerceAtLeast(1f)
                                val sung = ((position - time) / length).coerceIn(0f, 1f) * line.text.length
                                var start = 0
                                line.text.split(" ").forEach { word ->
                                    withStyle(SpanStyle(color = if (start <= sung) Coral else Color.White.copy(alpha = 0.5f))) {
                                        append(word)
                                    }
                                    append(" ")
                                    start += word.length + 1
                                }
                            } else append(line.text)
                        }
                        Text(
                            text,
                            style = TextStyle(
                                fontSize = size,
                                lineHeight = size * 1.25f,
                                fontWeight = if (style == "Clean" && !now) FontWeight.Medium else FontWeight.Bold,
                                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
                                shadow = if (style == "Glow" && now) Shadow(Coral, blurRadius = 36f) else null,
                            ),
                            color = color,
                            modifier = Modifier.fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(if (centred) 0.5f else 0f, 0.5f)
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (style == "Highlight" && i == active) Coral else Color.Transparent)
                                .clickable {
                                    onTouch()
                                    time?.let { vm.seek((it - offset).coerceAtLeast(0)) }
                                }
                                // Soft focus on other lines (Android 12 and newer).
                                .then(
                                    if (style == "Focus" && !now) Modifier.blur(1.5.dp, BlurredEdgeTreatment.Unbounded)
                                    else Modifier,
                                )
                                .padding(horizontal = if (style == "Highlight") 12.dp else 0.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LyricsStyleChoices() {
    Choice("Style", "lyricStyle", lyricStyles)
    Choice("Text size", "lyricSize", lyricSizes)
    Choice("Alignment", "lyricAlign", lyricAligns)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsStyleSheet(onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Cream) {
        Column(Modifier.padding(16.dp, 0.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lyrics style", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            LyricsStyleChoices()
        }
    }
}
