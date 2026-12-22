package com.htp.gamebooster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B0E14)
val CardDark = Color(0xFF141923)
val CardElevated = Color(0xFF1B2230)
val BorderSubtle = Color(0xFF263044)

val NeonCyan = Color(0xFF00E5FF)
val FireOrange = Color(0xFFFF5722)
val EmeraldOk = Color(0xFF00E676)
val AmberWarn = Color(0xFFFFB300)
val DangerRed = Color(0xFFFF5252)

val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val HtpColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF001F24),
    secondary = FireOrange,
    onSecondary = Color.White,
    background = BgDark,
    onBackground = TextPrimary,
    surface = CardDark,
    onSurface = TextPrimary,
    surfaceVariant = CardElevated,
    onSurfaceVariant = TextMuted,
    outline = BorderSubtle
)

@Composable
fun HtpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HtpColorScheme,
        content = content
    )
}
