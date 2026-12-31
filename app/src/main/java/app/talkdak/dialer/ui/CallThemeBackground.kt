package app.talkdak.dialer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import app.talkdak.dialer.core.CallTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated call-screen backdrop, floor-proof: one Canvas, a few soft
 * circles/rings, no blur, no images. Elder mode or Minimal Dark renders
 * a single still frame (no infinite transition running at all).
 */
/** Infinite phase in its own composable scope (conditional call safe). */
@Composable
private fun callThemePhase(): Float {
    val transition = rememberInfiniteTransition(label = "callTheme")
    val v by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "callThemePhase")
    return v
}

@Composable
fun CallThemeBackground(theme: CallTheme, elder: Boolean, content: @Composable () -> Unit) {
    // Motion policy caps the backdrop too: reduced/off/floor = still frame.
    val motion = theme.animated && !elder && LocalMotionPolicy.current.infiniteAllowed
    val t: Float = if (motion) callThemePhase() else 0.25f
    val phase = t * 2f * PI.toFloat()

    val base = when (theme) {
        CallTheme.AURORA -> Brush.verticalGradient(
            listOf(Color(0xFF0F172A), Color(0xFF134E4A), Color(0xFF1E1B4B)))
        CallTheme.EMERALD_PULSE -> Brush.radialGradient(
            listOf(Color(0xFF064E3B), Color(0xFF020617)))
        CallTheme.SUNSET_GLASS -> Brush.verticalGradient(
            listOf(Color(0xFF7C2D12), Color(0xFFBE185D), Color(0xFF312E81)))
        CallTheme.MINIMAL_DARK -> Brush.verticalGradient(
            listOf(Color(0xFF050505), Color(0xFF050505)))
    }

    Box(Modifier.fillMaxSize().background(base)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            when (theme) {
                CallTheme.AURORA -> {
                    // Drifting soft gradient waves (large translucent orbs).
                    drawCircle(Color(0xFF0D9488).copy(alpha = 0.55f), w * 0.62f,
                        Offset(w * (0.12f + 0.10f * sin(phase)), h * (0.10f + 0.05f * cos(phase))))
                    drawCircle(Color(0xFF7C3AED).copy(alpha = 0.45f), w * 0.66f,
                        Offset(w * (0.92f + 0.08f * cos(phase)), h * (0.88f + 0.05f * sin(phase))))
                    drawCircle(Color(0xFF059669).copy(alpha = 0.35f), w * 0.42f,
                        Offset(w * (0.55f + 0.12f * sin(phase + 2f)), h * (0.48f + 0.06f * cos(phase + 2f))))
                }
                CallTheme.EMERALD_PULSE -> {
                    // Rings expanding from the avatar area, fading out.
                    val center = Offset(w / 2f, h * 0.30f)
                    repeat(3) { i ->
                        val p = (t + i / 3f) % 1f
                        drawCircle(Color(0xFF34D399).copy(alpha = 0.65f * (1f - p)),
                            radius = w * (0.16f + 0.52f * p), center = center,
                            style = Stroke(width = 3f))
                    }
                }
                CallTheme.SUNSET_GLASS -> {
                    // Warm sun orb + floating glass circles.
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFFFDE68A), Color(0xFFF97316))),
                        w * 0.30f,
                        Offset(w * 0.88f, h * (0.16f + 0.02f * sin(phase))))
                    drawCircle(Color.White.copy(alpha = 0.16f), w * 0.20f,
                        Offset(w * 0.06f, h * (0.72f + 0.03f * cos(phase))))
                    drawCircle(Color.White.copy(alpha = 0.20f), w * 0.10f,
                        Offset(w * 0.86f, h * (0.52f + 0.03f * sin(phase + 1.5f))))
                    drawCircle(Color.White.copy(alpha = 0.35f), w * 0.20f,
                        Offset(w * 0.06f, h * (0.72f + 0.03f * cos(phase))),
                        style = Stroke(width = 2f))
                }
                CallTheme.MINIMAL_DARK -> {
                    // One quiet emerald line under the avatar. Still.
                    drawLine(Color(0xFF34D399),
                        Offset(w * 0.44f, h * 0.40f), Offset(w * 0.56f, h * 0.40f),
                        strokeWidth = 6f)
                }
            }
        }
        content()
    }
}
