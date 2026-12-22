package com.andatunes.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.andatunes.app.data.Prefs
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Coral = Color(0xFFE76F51)
val Teal = Color(0xFF2A9D8F)
val DarkTeal = Color(0xFF264653)
private val LightCream = Color(0xFFF4EDE4)

val Cream get() = if (Prefs.dark) Color(0xFF12232A) else LightCream          // page background
val Ink get() = if (Prefs.dark) LightCream else DarkTeal                     // text
val Card get() = if (Prefs.dark) Color(0xFF1D343D) else Color(0xFFFFFAF4)    // cards and menus
val Muted get() = if (Prefs.dark) Color(0xFF9DB4B9) else Color(0xFF5E757D)
val MutedOnDark = Color(0xFFB9CDD1)
val Accent get() = if (Prefs.dark) Coral else Color(0xFFC4533A)

@Composable
fun AndatunesTheme(content: @Composable () -> Unit) {
    val base = if (Prefs.dark) darkColorScheme() else lightColorScheme()
    val colors = base.copy(
        primary = Ink, onPrimary = Cream,
        secondary = Teal, onSecondary = Color.White,
        background = Cream, onBackground = Ink,
        surface = Cream, onSurface = Ink, onSurfaceVariant = Muted,
        surfaceContainer = Card, surfaceContainerLow = Card, surfaceContainerHighest = Card,
        secondaryContainer = Teal, onSecondaryContainer = Color.White,
        outline = Teal,
    )
    MaterialTheme(colorScheme = colors, content = content)
}
