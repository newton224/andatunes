package com.andatunes.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime

@Composable
fun HomeHeader(photo: String?, name: String, onProfile: () -> Unit, onOutput: () -> Unit, onSound: () -> Unit, onSearch: () -> Unit) {
    val hour = LocalTime.now().hour
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    Column(Modifier.padding(20.dp, 12.dp, 12.dp, 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(photo, 56.dp, Modifier.border(2.dp, Coral, CircleShape).clickable(onClick = onProfile))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(greeting, color = Muted, style = MaterialTheme.typography.bodyMedium)
                Text(
                    name.ifBlank { "Music lover" }, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOutput) { Icon(Icons.Rounded.Bluetooth, "Bluetooth and output") }
            IconButton(onClick = onSound) { Icon(Icons.Rounded.Tune, "Sound settings") }
        }
        Row(
            Modifier.padding(top = 14.dp, end = 8.dp).fillMaxWidth().clip(CircleShape).background(Card)
                .border(1.dp, Teal.copy(alpha = 0.4f), CircleShape).clickable(onClick = onSearch).padding(20.dp, 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Coral)
            Text("Search songs and artists", Modifier.padding(start = 14.dp), color = Muted)
        }
    }
}

@Composable
fun BottomBar(selected: Int, onTab: (Int) -> Unit, onSettings: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    val items = listOf(
        "HOME" to Icons.Rounded.Home,
        "EXPLORE" to Icons.Rounded.Explore,
        "LIBRARY" to Icons.Rounded.LibraryMusic,
        "LIKED" to Icons.Rounded.Favorite,
        "SETTINGS" to Icons.Rounded.Settings,
    )
    Row(
        Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp).fillMaxWidth().shadow(10.dp, shape).clip(shape)
            .background(DarkTeal).padding(6.dp),
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val on = selected == i
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(if (on) Coral else Color.Transparent)
                    .clickable { if (i == 4) onSettings() else onTab(i) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val tint = if (on) Color.White else MutedOnDark
                Icon(icon, null, tint = tint)
                Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
