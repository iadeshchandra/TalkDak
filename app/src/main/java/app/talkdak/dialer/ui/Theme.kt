package app.talkdak.dialer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import app.talkdak.dialer.core.AccentTheme
import app.talkdak.dialer.core.AvatarStyle

// docs/DESIGN.md tokens, emerald means go/live, amber honesty, red end-call.
// Dark is the flagship look; light mirrors tokens on warm paper. Palette
// reads are snapshot-backed so every screen recolours on toggle.
var talkDakLight by mutableStateOf(false)
/** User accent + avatar style, snapshot-backed like light mode. */
var talkDakAccent by mutableStateOf(AccentTheme.EMERALD)
var talkDakAvatarStyle by mutableStateOf(AvatarStyle.CLASSIC)

val Navy950: Color get() = if (talkDakLight) Color(0xFFFAF9F6) else Color(0xFF020617)
val Navy900: Color get() = if (talkDakLight) Color(0xFFFFFFFF) else Color(0xFF0B1226)
val Navy800: Color get() = if (talkDakLight) Color(0xFFE6ECE8) else Color(0xFF131C38)
val Emerald400: Color get() = Color(if (talkDakLight) talkDakAccent.lightArgb else talkDakAccent.darkArgb)
val Emerald600: Color get() = Color(talkDakAccent.lightArgb)
val Amber400: Color get() = if (talkDakLight) Color(0xFFB45309) else Color(0xFFFBBF24)
val Red500: Color get() = Color(0xFFEF4444)
val Ink50: Color get() = if (talkDakLight) Color(0xFF0B1226) else Color(0xFFF8FAFC)
val Ink400: Color get() = if (talkDakLight) Color(0xFF475569) else Color(0xFF94A3B8)
// Text on emerald call button: navy on dark, white on light emerald-600.
val OnEmerald: Color get() = if (talkDakLight) Color(0xFFFFFFFF) else Color(0xFF020617)

@Composable fun TalkDakTheme(light: Boolean = false,
    accent: AccentTheme = AccentTheme.EMERALD,
    avatarStyle: AvatarStyle = AvatarStyle.CLASSIC,
    content: @Composable () -> Unit) {
    talkDakLight = light; talkDakAccent = accent; talkDakAvatarStyle = avatarStyle
    val scheme = if (light) lightColorScheme(
        primary = Emerald600, onPrimary = Color.White,
        background = Navy950, onBackground = Ink50,
        surface = Navy900, onSurface = Ink50,
        surfaceVariant = Navy800, onSurfaceVariant = Ink400,
        error = Red500,
    ) else darkColorScheme(
        primary = Emerald400, onPrimary = Color(0xFF020617),
        background = Navy950, onBackground = Ink50,
        surface = Navy900, onSurface = Ink50,
        surfaceVariant = Navy800, onSurfaceVariant = Ink400,
        error = Red500,
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
