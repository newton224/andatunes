package com.andatunes.app.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.data.Prefs
import com.andatunes.app.data.Track

fun deviceName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(vm: PlayerViewModel, onClose: () -> Unit) {
    val queue = vm.queueList
    val index = vm.currentIndex
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Cream,
    ) {
        Text(
            "Queue", Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
        )
        Row(Modifier.padding(24.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggle(Icons.Rounded.Shuffle, "Shuffle", vm.shuffle, vm::toggleShuffle)
            Toggle(
                if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                "Repeat", vm.repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat,
            )
            Toggle(Icons.Rounded.AllInclusive, "AutoPlay", Prefs.autoplay, vm::toggleAutoplay)
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            queue.getOrNull(index)?.let {
                item { Label("Now playing") }
                item { QueueRow(it, true, {}) { Icon(Icons.Rounded.GraphicEq, null, tint = Teal) } }
            }
            item { Label(if (Prefs.autoplay) "Up next · AutoPlay adds similar music" else "Up next") }
            items(queue.size - index - 1) { n ->
                val i = index + 1 + n
                val item = queue.getOrNull(i) ?: return@items
                QueueRow(item, false, { vm.jumpTo(i) }) {
                    if (n > 0) IconButton(onClick = { vm.moveUp(i) }) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = Muted)
                    }
                    IconButton(onClick = { vm.removeFromQueue(i) }) { Icon(Icons.Rounded.Close, "Remove", tint = Muted) }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.items(count: Int, content: @Composable (Int) -> Unit) =
    items(count = count.coerceAtLeast(0), key = null) { content(it) }

@Composable
private fun Label(text: String) =
    Text(text, Modifier.padding(24.dp, 8.dp), color = Muted, style = MaterialTheme.typography.labelLarge)

@Composable
private fun Toggle(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(72.dp, 40.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (on) Teal else Card,
            contentColor = if (on) Color.White else Muted,
        ),
    ) { Icon(icon, label) }
}

@Composable
private fun QueueRow(track: Track, playing: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(24.dp, 6.dp, 12.dp, 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track.artwork, 48.dp, lift = 2.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (playing) Accent else Ink, fontWeight = FontWeight.SemiBold,
            )
            Text(track.artist, maxLines = 1, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        trailing()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutputSheet(onClose: () -> Unit) {
    val context = LocalContext.current
    fun open() {
        // The system's output switcher, with Bluetooth settings as a fallback.
        val switcher = Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
            .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
        runCatching { context.startActivity(switcher) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Cream) {
        Column(Modifier.padding(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Audio output", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutputRow(Icons.Rounded.PhoneAndroid, deviceName(context), "This phone") {}
            OutputRow(Icons.Rounded.Speaker, "Speakers and headphones", "Choose a Bluetooth device", ::open)
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Card).padding(16.dp, 8.dp)) { Volume(Muted) }
            WithOthers()
        }
    }
}

@Composable
private fun OutputRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Teal)
        Column(Modifier.padding(start = 16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(text, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Lets music carry on while other apps play their own sound. */
@Composable
fun WithOthers() {
    val context = LocalContext.current
    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Card).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Keep playing with other apps", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Switch(
                Prefs.on("withOthers", false), { Prefs.setOn("withOthers", it) },
                colors = SwitchDefaults.colors(checkedTrackColor = Teal, checkedThumbColor = Color.White),
            )
        }
        Text(
            "Videos in TikTok or Facebook will not pause your music. To send music to Bluetooth and videos " +
                "to the phone speaker, your phone must support it. On Samsung, turn on Separate app sound " +
                "and pick Andatunes. Many other phones send both to Bluetooth.",
            color = Muted, style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) } }) {
            Text("Open sound settings", color = Teal)
        }
    }
}
