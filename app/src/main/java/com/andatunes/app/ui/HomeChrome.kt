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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalTime

@Composable
fun HomeHeader(photo: String?, name: String, onProfile: () -> Unit, onOutput: () -> Unit, onSettings: () -> Unit, onSearch: () -> Unit) {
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
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings") }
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

/** The page names under the header: tap one, or swipe. */
@Composable
fun TopTabs(selected: Int, onTab: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), Arrangement.SpaceBetween) {
        listOf("Home", "Explore", "Library", "Liked").forEachIndexed { i, title ->
            val on = selected == i
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { onTab(i) }.padding(10.dp, 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = if (on) Ink else Muted,
                )
                Box(
                    Modifier.padding(top = 2.dp).size(18.dp, 4.dp).clip(CircleShape)
                        .background(if (on) Coral else Color.Transparent),
                )
            }
        }
    }
}
