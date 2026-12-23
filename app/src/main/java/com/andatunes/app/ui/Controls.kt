package com.andatunes.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

val buttonStyles = listOf("Classic", "Tiles", "Glass", "Outline", "Minimal")

/** One playback button drawn in the chosen style. */
@Composable
private fun Tile(style: String, main: Boolean, active: Boolean, icon: ImageVector, label: String, onClick: () -> Unit) {
    val size: Dp = if (main) 68.dp else 48.dp
    val shape = if (style == "Tiles") RoundedCornerShape(if (main) 22.dp else 14.dp) else CircleShape
    val look = when (style) {
        "Tiles" -> Modifier.background(if (main) Coral else if (active) Teal else Color.White.copy(alpha = 0.14f))
        "Glass" -> Modifier
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f))))
            .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
        "Outline" -> Modifier.border(2.dp, if (main || active) Coral else Color.White.copy(alpha = 0.5f), shape)
        "Minimal" -> Modifier
        else -> if (main) Modifier.background(Coral) else Modifier
    }
    Box(Modifier.size(size).clip(shape).then(look).clickable(onClick = onClick), Alignment.Center) {
        val tint = if (active && style != "Tiles") Coral else Color.White
        Icon(icon, label, Modifier.size(if (main) 40.dp else if (label == "Previous" || label == "Next") 32.dp else 24.dp), tint)
    }
}

@Composable
fun ControlRow(
    style: String,
    playing: Boolean,
    shuffle: Boolean,
    repeatMode: Int,
    showModes: Boolean,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    last: (@Composable () -> Unit)? = null,
    first: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        first?.invoke()
        if (showModes) Tile(style, false, shuffle, Icons.Rounded.Shuffle, "Shuffle", onShuffle)
        Tile(style, false, false, Icons.Rounded.SkipPrevious, "Previous", onPrevious)
        Tile(style, true, false, if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", onToggle)
        Tile(style, false, false, Icons.Rounded.SkipNext, "Next", onNext)
        if (showModes) Tile(
            style, false, repeatMode != Player.REPEAT_MODE_OFF,
            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", onRepeat,
        )
        last?.invoke()
    }
}
