package com.ziimch.caturai

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LightSquare = Color(0xFFEBD9B4)
val DarkSquare = Color(0xFF9C7352)
val SelectedColor = Color(0xAA4CAF50)
val LastMoveColor = Color(0x88F2D43D)
val CheckColor = Color(0xCCE53935)

@Composable
fun CaturTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFFE0B66C))
    } else {
        lightColorScheme(primary = Color(0xFF7A4F2A))
    }
    MaterialTheme(colorScheme = colors, content = content)
}
