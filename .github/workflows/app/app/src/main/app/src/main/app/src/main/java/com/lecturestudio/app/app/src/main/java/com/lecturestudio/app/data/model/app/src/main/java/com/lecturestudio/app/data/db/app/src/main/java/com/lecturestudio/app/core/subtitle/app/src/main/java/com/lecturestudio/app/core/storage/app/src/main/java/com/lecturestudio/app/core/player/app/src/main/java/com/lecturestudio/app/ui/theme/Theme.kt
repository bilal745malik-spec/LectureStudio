package com.lecturestudio.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg0 = Color(0xFF0A0A0C)
val Bg1 = Color(0xFF111115)
val Bg2 = Color(0xFF16161B)
val Bg3 = Color(0xFF22222A)
val AccentOrange = Color(0xFFF97316)
val AccentOrangeSoft = Color(0x26F97316)
val TextPrimary = Color(0xFFF4F4F6)
val TextSecondary = Color(0xFFA1A1B0)

private val DarkPalette = darkColorScheme(
    primary = AccentOrange,
    onPrimary = Bg0,
    background = Bg0,
    onBackground = TextPrimary,
    surface = Bg2,
    onSurface = TextPrimary,
    surfaceVariant = Bg3,
    onSurfaceVariant = TextSecondary
)

@Composable
fun LectureStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkPalette, content = content)
}
