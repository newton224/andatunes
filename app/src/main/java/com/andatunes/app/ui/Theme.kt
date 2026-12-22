package com.andatunes.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Coral = Color(0xFFE76F51)
val Cream = Color(0xFFF4EDE4)
val Ink = Color(0xFF264653)      // deep teal: text and dark surfaces
val Teal = Color(0xFF2A9D8F)
val Card = Color(0xFFFFFAF4)     // lighter cream for menus and placeholders
val Muted = Color(0xFF5E757D)
val MutedOnDark = Color(0xFFB9CDD1)
val Accent = Color(0xFFC4533A)   // deeper coral, readable as text on cream

@Composable
fun AndatunesTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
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
