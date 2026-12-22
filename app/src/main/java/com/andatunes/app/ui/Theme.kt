package com.andatunes.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Coral = Color(0xFFFF5A3D)

@Composable
fun AndatunesTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Coral, onPrimary = Color.White, background = Color.Black, surface = Color.Black,
            surfaceContainer = Color(0xFF161618), secondaryContainer = Color(0xFF3A1D18),
        )
    } else {
        lightColorScheme(
            primary = Coral, onPrimary = Color.White, background = Color.White, surface = Color.White,
            surfaceContainer = Color(0xFFF4F4F6), secondaryContainer = Color(0xFFFFE0DA),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
