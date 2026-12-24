package com.andatunes.app.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.andatunes.app.data.Prefs
import com.andatunes.app.playback.PlayerService
import com.andatunes.app.widget.CoverWidget
import com.andatunes.app.widget.SlimWidget
import com.andatunes.app.widget.SquareWidget
import com.andatunes.app.widget.WideWidget

@Composable
internal fun Choice(title: String, key: String, options: List<String>) {
    Text(title, Modifier.padding(start = 4.dp, top = 4.dp), fontWeight = FontWeight.SemiBold)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) {
            FilterChip(selected = Prefs.text(key, options.first()) == it, onClick = { Prefs.setText(key, it) }, label = { Text(it) })
        }
    }
}

@Composable
private fun Flag(title: String, key: String, default: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(
            Prefs.on(key, default), { Prefs.setOn(key, it) },
            colors = SwitchDefaults.colors(checkedTrackColor = Teal, checkedThumbColor = Color.White),
        )
    }
}

@Composable
fun LockSettings() {
    val context = LocalContext.current
    var preview by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    // Checks again after you return from the system's permission page.
    LaunchedEffect(Unit) {
        while (true) {
            allowed = Settings.canDrawOverlays(context)
            kotlinx.coroutines.delay(500)
        }
    }

    Flag("Show player on the lock screen", "lockPlayer", false)
    if (!allowed) {
        Text("Andatunes needs \"Display over other apps\" to do this.", color = Muted)
        Button(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            )
        }) { Text("Allow") }
    }
    Text(
        "On Xiaomi, Tecno and Infinix phones, also allow \"Show on lock screen\" in the app's permissions.",
        color = Muted, style = MaterialTheme.typography.bodySmall,
    )
    Button(
        onClick = { preview = true },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
    ) { Text("Preview") }
    Choice("Clock", "lockClock", clockStyles)
    Choice("Background", "lockBackground", backgroundStyles)
    Choice("Player card", "lockCard", cardStyles)
    Choice("Buttons", "lockButtons", buttonStyles)
    Choice("Progress", "lockProgress", progressStyles)
    Flag("Edge lights", "lockEdge", true)
    Flag("Shuffle and repeat buttons", "lockModes", true)
    Flag("Date", "lockDate", true)
    Flag("Keep screen on", "lockKeepOn", false)
    Choice("Buttons in the app's player", "playerButtons", buttonStyles)

    if (preview) Dialog(onDismissRequest = { preview = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        LockScreen(PlayerService.current) { preview = false }
    }
}

@Composable
fun WidgetSettings() {
    val context = LocalContext.current
    val manager = AppWidgetManager.getInstance(context)
    Text("Add one here, or long-press your home screen and choose Widgets.", color = Muted)
    listOf(
        Triple("Player", "Cover, progress, like and controls", WideWidget::class.java),
        Triple("Mini square", "Small, with controls", SquareWidget::class.java),
        Triple("Slim bar", "One row", SlimWidget::class.java),
        Triple("Big cover", "Large artwork", CoverWidget::class.java),
    ).forEach { (name, text, provider) ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
                .clickable {
                    if (manager.isRequestPinAppWidgetSupported) {
                        manager.requestPinAppWidget(ComponentName(context, provider), null, null)
                    }
                }.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(text, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Rounded.Add, "Add $name", tint = Teal)
        }
    }
}
