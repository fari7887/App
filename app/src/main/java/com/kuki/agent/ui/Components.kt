package com.kuki.agent.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState { IDLE, LISTENING, THINKING, ACTING, SPEAKING }

@Composable
private fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.97f else 1f,
        spring(dampingRatio = 0.75f, stiffness = 500f), label = "press"
    )
    return this.scale(scale)
}

@Composable
fun PrimaryPill(text: String, enabled: Boolean = true, destructive: Boolean = false,
                modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(source)
            .shadow(if (enabled) 14.dp else 0.dp, RoundedCornerShape(980.dp),
                ambientColor = c.shadow.copy(alpha = 0.25f),
                spotColor = c.shadow.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(980.dp))
            .then(
                if (destructive) Modifier.background(c.destructive)
                else Modifier.background(CtaGradient)
            )
            .clickable(interactionSource = source, indication = null, enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick()
            }
            .padding(horizontal = 28.dp, vertical = 16.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = (if (destructive) Color.White else Color(0xFF14141A))
                .copy(alpha = if (enabled) 1f else 0.4f),
            fontFamily = Inter, fontSize = 17.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SecondaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(source)
            .clip(RoundedCornerShape(980.dp))
            .background(c.card.copy(alpha = if (c.dark) 0.7f else 1f))
            .border(1.dp, c.hairline, RoundedCornerShape(980.dp))
            .clickable(interactionSource = source, indication = null) { onClick() }
            .padding(horizontal = 24.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.textPrimary, fontFamily = Inter, fontSize = 17.sp,
            fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Text("$text ›", color = c.link, fontFamily = Inter, fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.clickable { onClick() }.padding(vertical = 6.dp))
}

@Composable
fun AikoCard(modifier: Modifier = Modifier, tint: Color? = null,
             content: @Composable () -> Unit) {
    val c = LocalAikoColors.current
    Box(
        modifier = modifier
            .shadow(18.dp, RoundedCornerShape(28.dp),
                ambientColor = c.shadow.copy(alpha = if (c.dark) 0.5f else 0.10f),
                spotColor = c.shadow.copy(alpha = if (c.dark) 0.5f else 0.10f))
            .clip(RoundedCornerShape(28.dp))
            .background(tint ?: c.card)
            .border(1.dp, c.hairline.copy(alpha = if (c.dark) 0.7f else 0.5f),
                RoundedCornerShape(28.dp))
            .padding(22.dp)
    ) { content() }
}

/** Aiko's face: glowing gradient orb with two eyes (dark-glass bot + mascot references). */
@Composable
fun Orb(sizeDp: Int = 120, level: Float = 0f, listening: Boolean = false,
        state: OrbState = if (listening) OrbState.LISTENING else OrbState.IDLE) {
    val c = LocalAikoColors.current
    val transition = rememberInfiniteTransition(label = "orb")
    val breathe by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2600, easing = LinearEasing), RepeatMode.Reverse
        ), label = "breathe"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "orbit"
    )
    val blinkPhase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
        label = "blink"
    )
    val levelScale = if (state == OrbState.LISTENING)
        1f + (level.coerceIn(-2f, 10f) + 2f) / 55f else 1f
    val scale by animateFloatAsState(
        levelScale + breathe * 0.015f,
        spring(dampingRatio = 0.8f, stiffness = 200f), label = "orbScale"
    )
    Canvas(
        modifier = Modifier.size(sizeDp.dp).scale(scale)
            .semantics { contentDescription = "Aiko" }
    ) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        // Glow halo
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF8B5CF6).copy(alpha = 0.35f),
                    Color(0xFF3B82F6).copy(alpha = 0.16f), Color.Transparent),
                center = center, radius = r * 1.45f
            ), radius = r * 1.45f, center = center
        )
        // Listening rings
        if (state == OrbState.LISTENING) {
            val ring = 1.08f + breathe * 0.10f
            drawCircle(color = Color(0xFF8B5CF6).copy(alpha = 0.35f),
                radius = r * ring, center = center, style = Stroke(2.5f))
            drawCircle(color = Color(0xFF22D3EE).copy(alpha = 0.22f),
                radius = r * (ring + 0.14f), center = center, style = Stroke(2f))
        }
        // Body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFC4B5FD), Color(0xFF7C5CFF),
                    Color(0xFF2563EB), Color(0xFF0EA5E9)),
                center = Offset(size.width * 0.36f, size.height * 0.30f),
                radius = r * 1.35f
            ), radius = r, center = center
        )
        // Glass highlight
        drawCircle(color = Color.White.copy(alpha = 0.38f), radius = r * 0.20f,
            center = Offset(size.width * 0.36f, size.height * 0.28f))
        // Eyes
        val blinking = blinkPhase > 0.94f && state == OrbState.IDLE
        val eyeW = r * 0.13f
        val eyeH = when {
            blinking -> r * 0.02f
            state == OrbState.LISTENING -> r * 0.20f
            state == OrbState.SPEAKING -> r * 0.10f
            else -> r * 0.16f
        }
        val lookX = if (state == OrbState.THINKING)
            cos(Math.toRadians(orbit.toDouble())).toFloat() * r * 0.07f else 0f
        val lookY = if (state == OrbState.THINKING)
            sin(Math.toRadians(orbit.toDouble())).toFloat() * r * 0.05f else 0f
        listOf(-0.30f, 0.30f).forEach { dx ->
            val ex = center.x + dx * r + lookX
            val ey = center.y - r * 0.05f + lookY
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(ex - eyeW / 2f, ey - eyeH / 2f),
                size = androidx.compose.ui.geometry.Size(eyeW, eyeH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(eyeW / 2f)
            )
        }
        // Mouth: small arc when speaking/acting, dot otherwise
        if (state == OrbState.SPEAKING || state == OrbState.ACTING) {
            drawArc(
                color = Color.White.copy(alpha = 0.9f),
                startAngle = 20f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(center.x - r * 0.22f, center.y + r * 0.12f),
                size = androidx.compose.ui.geometry.Size(r * 0.44f, r * 0.36f),
                style = Stroke(r * 0.055f, cap = StrokeCap.Round)
            )
        }
        // Processing orbit dots
        if (state == OrbState.THINKING) {
            repeat(3) { i ->
                val a = Math.toRadians((orbit + i * 120f).toDouble())
                drawCircle(
                    color = Color(0xFF22D3EE).copy(alpha = 0.9f - i * 0.25f),
                    radius = r * 0.055f,
                    center = Offset(
                        center.x + cos(a).toFloat() * r * 1.22f,
                        center.y + sin(a).toFloat() * r * 1.22f
                    )
                )
            }
        }
    }
}

@Composable
fun Chip(text: String, tint: Color? = null, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(source)
            .shadow(8.dp, RoundedCornerShape(980.dp),
                ambientColor = c.shadow.copy(alpha = 0.10f),
                spotColor = c.shadow.copy(alpha = 0.10f))
            .clip(RoundedCornerShape(980.dp))
            .background(tint ?: c.card)
            .border(1.dp, c.hairline.copy(alpha = 0.6f), RoundedCornerShape(980.dp))
            .clickable(interactionSource = source, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(text, color = if (tint != null) c.onPastel else c.textPrimary,
            fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun StatusDot(ok: Boolean?) {
    val c = LocalAikoColors.current
    val color = when (ok) { true -> c.success; false -> c.destructive; null -> c.textTertiary }
    Box(
        Modifier.size(10.dp).clip(CircleShape).background(color)
            .border(2.dp, color.copy(alpha = 0.3f), CircleShape)
    )
}

@Composable
fun SectionTitle(text: String) {
    val c = LocalAikoColors.current
    Text(text.uppercase(), color = c.textSecondary, fontFamily = Inter,
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 28.dp, bottom = 10.dp))
}

@Composable
fun IconCircle(icon: ImageVector, tint: Color, bg: Color) {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(bg),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun Hairline() {
    val c = LocalAikoColors.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
}

/** Black premium banner (wellness reference) with mini orb + status. */
@Composable
fun PremiumBanner(title: String, subtitle: String, ok: Boolean?,
                  modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(source) else Modifier)
            .shadow(20.dp, RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(28.dp))
            .background(BannerGradient)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
            .then(
                if (onClick != null)
                    Modifier.clickable(interactionSource = source, indication = null) { onClick() }
                else Modifier
            )
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Orb(52)
        Spacer(Modifier.width(16.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontFamily = Inter, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.65f), fontFamily = Inter,
                fontSize = 14.sp, lineHeight = 19.sp)
        }
        if (ok != null) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(if (ok) "✓" else "›", color = Color(0xFF14141A),
                    fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

val MicIcon: ImageVector = androidx.compose.ui.graphics.vector.ImageVector.Builder(
    name = "Mic", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
        moveTo(12f, 14f)
        curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
        verticalLineTo(5f)
        curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
        curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f)
        verticalLineTo(11f)
        curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
        close()
        moveTo(17.3f, 11f)
        curveTo(17.3f, 14.42f, 14.92f, 17.3f, 12f, 17.3f)
        curveTo(9.08f, 17.3f, 6.7f, 14.42f, 6.7f, 11f)
        horizontalLineTo(5f)
        curveTo(5f, 15.08f, 8.08f, 18.41f, 11f, 18.92f)
        verticalLineTo(21f)
        horizontalLineTo(13f)
        verticalLineTo(18.92f)
        curveTo(15.92f, 18.41f, 19f, 15.08f, 19f, 11f)
        close()
    }
}.build()

/**
 * Voice waveform driven by REAL state: listening bars follow mic RMS level
 * history; speaking bars animate only while TTS is actually playing;
 * thinking shows travelling dots. No animation when idle.
 */
@Composable
fun VoiceWaveform(state: OrbState, level: Float, modifier: Modifier = Modifier) {
    val history = remember { mutableStateListOf<Float>() }
    androidx.compose.runtime.LaunchedEffect(level, state) {
        if (state == OrbState.LISTENING) {
            history.add(((level + 2f) / 12f).coerceIn(0.05f, 1f))
            while (history.size > 28) history.removeAt(0)
        }
    }
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wavePhase"
    )
    Canvas(modifier = modifier.size(width = 240.dp, height = 56.dp)
        .semantics { contentDescription = "Voice waveform" }) {
        val bars = 28
        val step = size.width / bars
        val barW = step * 0.45f
        for (i in 0 until bars) {
            val amp = when (state) {
                OrbState.LISTENING -> history.getOrElse(i) { 0.06f }
                OrbState.SPEAKING ->
                    0.25f + 0.65f * kotlin.math.abs(
                        sin(phase + i * 0.55f) * sin(phase * 0.6f + i * 0.2f))
                OrbState.THINKING ->
                    0.10f + 0.35f * kotlin.math.abs(sin(phase - i * 0.45f))
                OrbState.ACTING ->
                    0.15f + 0.30f * kotlin.math.abs(sin(phase + i * 0.4f))
                OrbState.IDLE -> 0.06f
            }
            val h = (size.height * amp).coerceAtLeast(4f)
            val x = step * i + step / 2f
            val color = when (state) {
                OrbState.LISTENING -> Color(0xFF30D158)
                OrbState.SPEAKING -> Color(0xFFF472B6)
                else -> Color(0xFF22D3EE)
            }
            drawLine(
                color = color.copy(alpha = 0.45f + 0.55f * amp),
                start = Offset(x, (size.height - h) / 2f),
                end = Offset(x, (size.height + h) / 2f),
                strokeWidth = barW, cap = StrokeCap.Round
            )
        }
    }
}
