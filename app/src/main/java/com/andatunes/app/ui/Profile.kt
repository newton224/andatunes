package com.andatunes.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.andatunes.app.account.AccountViewModel
import com.andatunes.app.data.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun Avatar(photo: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Teal), Alignment.Center) {
        Icon(Icons.Rounded.Person, "Profile", Modifier.size(size * 0.6f), Color.White)
        AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun ProfileScreen(account: AccountViewModel, onSettings: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp, 8.dp, 24.dp, 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(account.photo, 72.dp)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(
                    account.name.ifEmpty { "Your name" },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                Text(account.bio.ifEmpty { "Your music in numbers" }, color = Muted, maxLines = 2)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings") }
        }
        TextButton(onClick = { editing = !editing }) { Text(if (editing) "Close editor" else "Edit profile") }
        if (editing) Editor(account) { editing = false }
        Statistics()
    }
}

@Composable
private fun Editor(account: AccountViewModel, onSaved: () -> Unit) {
    var name by remember(account.name) { mutableStateOf(account.name) }
    var bio by remember(account.bio) { mutableStateOf(account.bio) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        it?.let(account::setPhoto)
    }
    val field = RoundedCornerShape(16.dp)

    TextButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
        Text("Change photo")
    }
    account.email?.let { Text(it, color = Muted) }
    OutlinedTextField(
        name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, shape = field,
    )
    OutlinedTextField(
        bio, { bio = it.take(150) }, Modifier.fillMaxWidth().padding(top = 8.dp),
        label = { Text("About you") }, minLines = 2, shape = field,
    )
    Button(
        onClick = { account.saveProfile(name, bio); onSaved() },
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
    ) { Text("Save", fontWeight = FontWeight.Bold) }
}

@Composable
private fun Statistics() {
    val context = LocalContext.current
    var range by rememberSaveable { mutableIntStateOf(0) }
    val days = listOf(7L, 30L, null)[range]
    // Refreshes while music is playing.
    val summary by produceState(Stats.summary(context, days), range) {
        while (true) {
            value = withContext(Dispatchers.IO) { Stats.summary(context, days) }
            delay(5000)
        }
    }

    Text("Listening statistics", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("This week", "This month", "All time").forEachIndexed { i, label ->
            FilterChip(selected = range == i, onClick = { range = i }, label = { Text(label) })
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(20.dp)).background(DarkTeal).padding(20.dp),
    ) {
        Text("TOTAL LISTENING TIME", color = MutedOnDark, style = MaterialTheme.typography.labelMedium)
        Text(duration(summary.totalMs), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("Time spent with your music", color = MutedOnDark)
    }

    val peak = summary.hours.indices.maxByOrNull { summary.hours[it] }?.takeIf { summary.hours[it] > 0 }
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile(Icons.Rounded.PlayArrow, "${summary.plays}", "Total plays", Modifier.weight(1f))
        Tile(Icons.Rounded.MusicNote, "${summary.distinct}", "Tracks", Modifier.weight(1f))
        Tile(Icons.Rounded.Schedule, peak?.let { "%02d:00".format(it) } ?: "—", "Peak hour", Modifier.weight(1f))
    }

    Panel {
        Text("Listening by hour", fontWeight = FontWeight.Bold)
        val top = summary.hours.max().coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().height(96.dp).padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            summary.hours.forEachIndexed { hour, ms ->
                Box(
                    Modifier.weight(1f).fillMaxHeight((ms.toFloat() / top).coerceAtLeast(0.04f))
                        .clip(RoundedCornerShape(3.dp)).background(if (hour == peak) Coral else Teal),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "23").forEach { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall) }
        }
    }

    if (summary.tracks.isEmpty()) {
        Text("Play some music and your favourites will show here.", Modifier.padding(top = 16.dp), color = Muted)
        return
    }
    Panel {
        Text("Most played tracks", fontWeight = FontWeight.Bold)
        summary.tracks.forEachIndexed { i, t ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(24.dp), color = Accent, fontWeight = FontWeight.Bold)
                Artwork(t.artwork, 44.dp, lift = 2.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(t.artist, maxLines = 1, color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Text(if (t.plays == 1) "1 play" else "${t.plays} plays", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    Panel {
        Text("Top artists", fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            summary.artists.forEachIndexed { i, a ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape)) { Artwork(a.artwork, 64.dp, lift = 0.dp) }
                    Text("#${i + 1}", color = Accent, style = MaterialTheme.typography.labelMedium)
                    Text(a.title, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(duration(a.ms), color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp), content = content)
}

@Composable
private fun Tile(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Card).padding(12.dp)) {
        Icon(icon, null, tint = Teal)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}
