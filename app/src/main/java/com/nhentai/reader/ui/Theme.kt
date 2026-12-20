package com.nhentai.reader.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5C8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A1630),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFFFB1C8),
    background = Color(0xFF0F0F12),
    surface = Color(0xFF141418),
    surfaceVariant = Color(0xFF1E1E24),
    onSurfaceVariant = Color(0xFFB9B9C3),
)

@Composable
fun NReaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
