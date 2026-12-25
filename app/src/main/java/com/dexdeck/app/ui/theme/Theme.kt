package com.dexdeck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Matching ceonandi.github.io portfolio: pure black editorial monochrome
val Bg = Color(0xFF000000)
val CardBg = Color(0xFF0A0A0A)
val Border = Color(0xFF2A2A2A)
val Accent = Color(0xFFFFFFFF)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFA0A0A0)
val Success = Color(0xFFE8E8E8)
val Warning = Color(0xFFA0A0A0)
val Danger = Color(0xFFFFFFFF)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    secondary = Accent,
    background = Bg,
    surface = CardBg,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    outline = Border
)

@Composable
fun DeXDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
