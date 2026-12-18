package com.kuki.agent.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PrimaryPill(text: String, enabled: Boolean = true, destructive: Boolean = false,
                modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(980.dp))
            .background(if (destructive) c.destructive else c.buttonFill)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 28.dp, vertical = 14.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f),
            fontFamily = Inter, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SecondaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(980.dp))
            .border(1.dp, c.link, RoundedCornerShape(980.dp))
            .clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.link, fontFamily = Inter, fontSize = 17.sp,
            fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Text("$text ›", color = c.link, fontFamily = Inter, fontSize = 17.sp,
        modifier = Modifier.clickable { onClick() }.padding(vertical = 6.dp))
}

@Composable
fun AikoCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalAikoColors.current
    Box(modifier = modifier.clip(RoundedCornerShape(18.dp))
        .background(c.surface).padding(20.dp)) { content() }
}

@Composable
fun Orb(sizeDp: Int = 120, level: Float = 0f, listening: Boolean = false) {
    val c = LocalAikoColors.current
    val target = if (listening) 1f + (level.coerceIn(-2f, 10f) + 2f) / 60f else 1f
    val scale by animateFloatAsState(target, spring(dampingRatio = 0.8f, stiffness = 200f),
        label = "orb")
    Canvas(modifier = Modifier.size(sizeDp.dp).scale(scale)
        .semantics { contentDescription = "Aiko voice orb" }) {
        val r = size.minDimension / 2f
        if (listening) {
            drawCircle(color = c.accent.copy(alpha = 0.18f), radius = r * 1.18f)
            drawCircle(color = c.accent.copy(alpha = 0.10f), radius = r * 1.38f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF5AC8FA), Color(0xFF0071E3), Color(0xFF0040A0)),
                center = Offset(size.width * 0.36f, size.height * 0.32f),
                radius = r * 1.25f
            ),
            radius = r
        )
        drawCircle(color = Color.White.copy(alpha = 0.35f), radius = r * 0.22f,
            center = Offset(size.width * 0.36f, size.height * 0.30f))
    }
}

@Composable
fun Chip(text: String, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Box(modifier = Modifier.clip(RoundedCornerShape(980.dp)).background(c.surface)
        .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(text, color = c.textPrimary, fontFamily = Inter, fontSize = 15.sp)
    }
}

@Composable
fun StatusDot(ok: Boolean?) {
    val c = LocalAikoColors.current
    val color = when (ok) { true -> c.success; false -> c.destructive; null -> c.textTertiary }
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
}

@Composable
fun SectionTitle(text: String) {
    val c = LocalAikoColors.current
    Text(text.uppercase(), color = c.textSecondary, fontFamily = Inter,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp))
}

@Composable
fun IconCircle(icon: ImageVector, tint: Color, bg: Color) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun Hairline() {
    val c = LocalAikoColors.current
    Box(Modifier.heightIn(min = 1.dp).background(c.hairline)
        .padding(start = 20.dp).width(400.dp))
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
