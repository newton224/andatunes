package com.andatunes.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andatunes.app.data.Prefs
import kotlin.math.abs
import kotlin.math.ln

/** Preset gains in decibels at 60, 230, 910, 3600 and 14000 Hz. */
private val presets = listOf(
    "Flat" to listOf(0, 0, 0, 0, 0),
    "Bass" to listOf(7, 4, 0, 0, 0),
    "Vocal" to listOf(-2, 0, 4, 3, 0),
    "Treble" to listOf(0, 0, 0, 4, 6),
    "Hip hop" to listOf(5, 3, -1, 1, 3),
    "Dance" to listOf(5, 1, 0, 2, 4),
)
private val anchors = listOf(60, 230, 910, 3600, 14000)

@Composable
fun EqualizerControls() {
    val bands = Prefs.eqBands
    if (bands.isEmpty()) {
        Text("This phone does not offer an equalizer.", Modifier.padding(8.dp), color = Muted)
        return
    }
    val (min, max) = Prefs.eqRange
    val levels = Prefs.eqLevels.let { saved -> List(bands.size) { saved.getOrNull(it) ?: 0 } }
    val colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Muted.copy(alpha = 0.25f))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Equalizer on", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Switch(
            Prefs.eqOn, { Prefs.eqOn = it },
            colors = SwitchDefaults.colors(checkedTrackColor = Teal, checkedThumbColor = Color.White),
        )
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { (name, gains) ->
            // Match each of the phone's bands to the closest preset frequency.
            val values = bands.map { hz ->
                val nearest = anchors.indices.minByOrNull { abs(ln(anchors[it].toDouble()) - ln(hz.coerceAtLeast(1).toDouble())) }!!
                (gains[nearest] * 100).coerceIn(min, max)
            }
            FilterChip(
                selected = Prefs.eqOn && levels == values,
                onClick = {
                    Prefs.eqLevels = values
                    Prefs.eqOn = true
                },
                label = { Text(name) },
            )
        }
    }
    bands.forEachIndexed { i, hz ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (hz >= 1000) "%.1f kHz".format(hz / 1000f) else "$hz Hz",
                Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium,
            )
            Slider(
                levels[i].toFloat(),
                { v -> Prefs.eqLevels = levels.toMutableList().also { it[i] = v.toInt() } },
                Modifier.weight(1f), enabled = Prefs.eqOn, valueRange = min.toFloat()..max.toFloat(), colors = colors,
            )
            Text("%+d dB".format(levels[i] / 100), Modifier.width(48.dp), style = MaterialTheme.typography.labelMedium)
        }
    }
    Text("Bass boost", fontWeight = FontWeight.SemiBold)
    Slider(
        Prefs.bass.toFloat(), { Prefs.bass = it.toInt() },
        enabled = Prefs.eqOn, valueRange = 0f..1000f, colors = colors,
    )
}
