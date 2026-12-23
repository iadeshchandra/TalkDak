package app.talkdak.dialer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// docs/DESIGN.md tokens — emerald means go/live, amber honesty, red end-call.
val Navy950 = Color(0xFF020617); val Navy900 = Color(0xFF0B1226); val Navy800 = Color(0xFF131C38)
val Emerald400 = Color(0xFF34D399); val Emerald600 = Color(0xFF059669)
val Amber400 = Color(0xFFFBBF24); val Red500 = Color(0xFFEF4444)
val Ink50 = Color(0xFFF8FAFC); val Ink400 = Color(0xFF94A3B8)

private val TalkDakColors = darkColorScheme(
    primary = Emerald400, onPrimary = Navy950,
    background = Navy950, onBackground = Ink50,
    surface = Navy900, onSurface = Ink50,
    surfaceVariant = Navy800, onSurfaceVariant = Ink400,
    error = Red500,
)

@Composable fun TalkDakTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TalkDakColors, content = content)
}
