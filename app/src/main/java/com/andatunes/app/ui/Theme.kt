package com.andatunes.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF1E1E22)
val Muted = Color(0xFFA5A5AD)
val Accent = Color(0xFFF0455A)
val Soft = Color(0xFFF2F2F5)

@Composable
fun AndatunesTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Ink, onPrimary = Color.White,
        background = Color.White, onBackground = Ink,
        surface = Color.White, onSurface = Ink, onSurfaceVariant = Muted,
        surfaceContainer = Color.White, secondaryContainer = Soft, onSecondaryContainer = Ink,
    )
    MaterialTheme(colorScheme = colors, content = content)
}
