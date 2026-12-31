package app.talkdak.dialer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import app.talkdak.dialer.core.AvatarStyle
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** TD + handset mark drawn in Compose, no image dependency, crisp any size. */
@Composable
fun TDMark(size: Dp = 96.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).semantics { contentDescription = "TalkDak logo" }) {
        val s = this.size.minDimension / 512f
        fun x(v: Float) = v * s
        // navy rounded square (stays navy in both themes: it is the brand tile)
        drawRoundRect(Color(0xFF020617), cornerRadius = CornerRadius(x(112f), x(112f)))
        // T white
        drawPath(Path().apply {
            moveTo(x(76f), x(190f)); lineTo(x(234f), x(190f)); lineTo(x(234f), x(236f))
            lineTo(x(178f), x(236f)); lineTo(x(178f), x(394f)); lineTo(x(132f), x(394f))
            lineTo(x(132f), x(236f)); lineTo(x(76f), x(236f)); close()
        }, Color(0xFFF8FAFC))
        // D emerald (even-odd via two paths: outer then navy counter)
        drawPath(Path().apply {
            moveTo(x(252f), x(190f)); lineTo(x(316f), x(190f))
            cubicTo(x(376f), x(190f), x(416f), x(232f), x(416f), x(292f))
            cubicTo(x(416f), x(352f), x(376f), x(394f), x(316f), x(394f))
            lineTo(x(252f), x(394f)); close()
        }, Color(0xFF34D399))
        drawPath(Path().apply {
            moveTo(x(298f), x(236f)); lineTo(x(298f), x(348f)); lineTo(x(315f), x(348f))
            cubicTo(x(350f), x(348f), x(371f), x(327f), x(371f), x(292f))
            cubicTo(x(371f), x(257f), x(350f), x(236f), x(315f), x(236f)); close()
        }, Color(0xFF020617))
        // handset riding the D (simplified diagonal receiver)
        drawArc(Color(0xFF34D399), startAngle = 130f, sweepAngle = 150f, useCenter = false,
            topLeft = Offset(x(330f), x(60f)), size = Size(x(130f), x(130f)),
            style = Stroke(width = x(34f), cap = StrokeCap.Round))
        // sound arcs
        drawArc(Color(0xFF34D399), startAngle = -55f, sweepAngle = 75f, useCenter = false,
            topLeft = Offset(x(392f), x(42f)), size = Size(x(116f), x(116f)),
            style = Stroke(width = x(13f), cap = StrokeCap.Round))
        drawArc(Color(0xFF34D399), startAngle = -55f, sweepAngle = 75f, useCenter = false,
            topLeft = Offset(x(408f), x(66f)), size = Size(x(72f), x(72f)),
            style = Stroke(width = x(13f), cap = StrokeCap.Round))
    }
}

/** Pulsing live dot, ONLINE only, never decoration on unknown state. */
@Composable
fun PulseDot(color: Color = Emerald400, size: Dp = 10.dp) {
    // Looping pulse only on the full motion tier; floor/elder/reduced
    // phones get the still dot (same meaning, no battery cost).
    val scale = if (LocalMotionPolicy.current.infiniteAllowed)
        infiniteScale(1f, 1.7f, 900, "pulse") else 1.35f
    Box(Modifier.size(size * 2), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape).background(color.copy(alpha = 0.35f)))
        Box(Modifier.size(size).clip(CircleShape).background(color))
    }
}

@Composable
fun StatusPill(text: String, color: Color, pulsing: Boolean = false) {
    Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.16f)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (pulsing) PulseDot(color, 8.dp)
            else Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AvatarInitial(name: String, size: Dp = 52.dp, ring: Boolean = false) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
    val style = talkDakAvatarStyle
    val shape = if (style == AvatarStyle.SQUARE) RoundedCornerShape(size * 0.3f) else CircleShape
    val ringScale = if (ring && LocalMotionPolicy.current.infiniteAllowed)
        infiniteScale(1f, 1.25f, 1100, "ring") else 1.12f
    Box(Modifier.size(size * 1.4f), contentAlignment = Alignment.Center) {
        if (ring) Box(Modifier.size(size).graphicsLayer { scaleX = ringScale; scaleY = ringScale }
            .clip(shape).background(Emerald400.copy(alpha = 0.25f)))
        val base = Modifier.size(size).clip(shape)
        val styled = when (style) {
            AvatarStyle.GRADIENT -> base.background(
                Brush.linearGradient(listOf(Emerald400, Navy800)))
            AvatarStyle.RING -> base.background(Navy900)
                .border(3.dp, Emerald400, shape)
            else -> base.background(Navy800)
        }
        Box(styled, contentAlignment = Alignment.Center) {
            Text(initial,
                color = if (style == AvatarStyle.GRADIENT) OnEmerald else Emerald400,
                fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(text.uppercase(), color = Emerald400, fontSize = 13.sp,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
fun TrustChip(text: String) {
    Surface(shape = RoundedCornerShape(999.dp), color = Navy800) {
        Text(text, color = Ink50, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        TDMark(72.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, color = Ink50, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, color = Ink400, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Looping scale in its own composable scope: callers may invoke it
 *  conditionally (full motion tier only) without conditional remember. */
@Composable
private fun infiniteScale(from: Float, to: Float, ms: Int, label: String): Float {
    val t = rememberInfiniteTransition(label = label)
    val v by t.animateFloat(from, to,
        infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Reverse),
        label = label)
    return v
}

/** Press-scale feedback for premium keys/buttons. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val policy = LocalMotionPolicy.current
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && policy.enabled) policy.pressScale else 1f,
        tween(policy.pressMs), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun rememberPressSource() = remember { MutableInteractionSource() }

/** Simple drawn nav glyphs, no emoji, no icon dependency. */
@Composable
fun NavGlyph(kind: Int, selected: Boolean) {
    val policy = LocalMotionPolicy.current
    val c by animateColorAsState(
        if (selected) Emerald400 else Ink400, tween(policy.fadeMs), label = "navColor")
    val scale by animateFloatAsState(
        if (selected && policy.enabled) 1.15f else 1f,
        tween(policy.screenMs), label = "navScale")
    Canvas(Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale }) {
        val w = size.width; val h = size.height; val sw = w * 0.09f
        when (kind) {
            0 -> { // dialpad dots
                for (r in 0..2) for (col in 0..2)
                    drawCircle(c, w * 0.09f, Offset(w * (0.25f + col * 0.25f), h * (0.25f + r * 0.25f)))
            }
            1 -> { // person
                drawCircle(c, w * 0.18f, Offset(w / 2, h * 0.34f), style = Stroke(sw))
                drawArc(c, 200f, 140f, false, Offset(w * 0.18f, h * 0.52f),
                    Size(w * 0.64f, h * 0.64f), style = Stroke(sw, cap = StrokeCap.Round))
            }
            2 -> { // clock/log
                drawCircle(c, w * 0.38f, Offset(w / 2, h / 2), style = Stroke(sw))
                drawLine(c, Offset(w / 2, h / 2), Offset(w / 2, h * 0.28f), sw, StrokeCap.Round)
                drawLine(c, Offset(w / 2, h / 2), Offset(w * 0.68f, h * 0.58f), sw, StrokeCap.Round)
            }
            3 -> { // handset arc
                drawArc(c, 130f, 150f, false, Offset(w * 0.14f, h * 0.14f),
                    Size(w * 0.72f, h * 0.72f), style = Stroke(w * 0.16f, cap = StrokeCap.Round))
            }
            else -> { // gear-ish sliders
                listOf(0.32f, 0.52f, 0.72f).forEachIndexed { i, y ->
                    drawLine(c, Offset(w * 0.16f, h * y), Offset(w * 0.84f, h * y), sw, StrokeCap.Round)
                    drawCircle(c, w * 0.11f, Offset(w * listOf(0.62f, 0.36f, 0.58f)[i], h * y))
                }
            }
        }
    }
}
