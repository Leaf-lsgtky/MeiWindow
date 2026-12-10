package com.repl.bubbledrawer.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The eight 功能 entries used to be plain text rows — eight lines that all looked the same,
 * so you had to read every one to know what it did. Each row now carries a small looping
 * animation that shows the gesture / window behaviour it configures:
 *
 * All glyphs share one 2.4s ping-pong phase. The animated value is read **inside the draw
 * lambda only** (`.value`), so a running glyph invalidates drawing and never recomposes the
 * row — same trick as [StatusCard]'s glow. Only the visible rows of the LazyColumn compose,
 * so at most a few canvases are live at once.
 */
enum class FeatureGlyph {
    Trigger, Fan, Panel, Manage, LightOpen, Freeform, Extend, Other,
}

@Composable
fun AnimatedFeatureRow(
    glyph: FeatureGlyph,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    val accent = MiuixTheme.colorScheme.primary
    val line = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val surface = MiuixTheme.colorScheme.surfaceContainerHighest

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(surface.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            FeatureGlyphCanvas(glyph, accent, line, Modifier.size(44.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Chevron(tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun FeatureGlyphCanvas(
    glyph: FeatureGlyph,
    accent: Color,
    line: Color,
    modifier: Modifier = Modifier,
) {
    val phase = rememberInfiniteTransition(label = "feature_${glyph.name}").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "phase",
    )
    Canvas(modifier = modifier) {
        when (glyph) {
            FeatureGlyph.Trigger -> drawTrigger(phase.value, accent, line)
            FeatureGlyph.Fan -> drawFan(phase.value, accent, line)
            FeatureGlyph.Panel -> drawPanel(phase.value, accent, line)
            FeatureGlyph.Manage -> drawManage(phase.value, accent, line)
            FeatureGlyph.LightOpen -> drawLightOpen(phase.value, accent, line)
            FeatureGlyph.Freeform -> drawFreeform(phase.value, accent, line)
            FeatureGlyph.Extend -> drawExtend(phase.value, accent, line)
            FeatureGlyph.Other -> drawOther(phase.value, accent, line)
        }
    }
}

/* ---------- shared primitives ---------- */

private fun DrawScope.outlinePhone(line: Color) {
    val u = size.minDimension
    val pad = u * 0.2f
    drawRoundRect(
        topLeft = Offset(pad, u * 0.08f),
        size = Size(u - 2 * pad, u * 0.84f),
        cornerRadius = CornerRadius(u * 0.14f),
        color = line.copy(alpha = 0.45f),
        style = Stroke(width = u * 0.035f),
    )
}

private fun DrawScope.quadratic(a: Offset, c: Offset, b: Offset, t: Float): Offset {
    val mt = 1f - t
    return Offset(
        mt * mt * a.x + 2 * mt * t * c.x + t * t * b.x,
        mt * mt * a.y + 2 * mt * t * c.y + t * t * b.y,
    )
}

/* ---------- the eight glyphs ---------- */

/** Corner trigger zone with a finger tracing an arc into the screen. */
private fun DrawScope.drawTrigger(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    outlinePhone(line)
    drawArc(
        color = accent.copy(alpha = 0.18f + 0.22f * p),
        startAngle = 180f,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(u * 0.2f, u * 0.62f),
        size = Size(u * 0.34f, u * 0.34f),
    )
    val start = Offset(u * 0.24f, u * 0.82f)
    val control = Offset(u * 0.18f, u * 0.44f)
    val end = quadratic(start, control, Offset(u * 0.62f, u * 0.38f), p)
    var prev = start
    for (i in 1..14) {
        val t = i / 14f * p
        val next = quadratic(start, control, Offset(u * 0.62f, u * 0.38f), t)
        drawLine(accent.copy(alpha = 0.25f + 0.6f * t), prev, next, strokeWidth = u * 0.035f)
        prev = next
    }
    drawCircle(accent, radius = u * 0.07f, center = end)
    drawCircle(Color.White.copy(alpha = 0.65f), radius = u * 0.025f, center = end)
}

/** Radial fan opening from the bottom anchor, icons arcing out. */
private fun DrawScope.drawFan(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    val anchor = Offset(u * 0.5f, u * 0.86f)
    val half = 22f + 56f * p
    val count = 7
    for (i in 0 until count) {
        val deg = -90f + (i - (count - 1) / 2f) * (half * 2 / (count - 1))
        val rad = Math.toRadians(deg.toDouble())
        val r = u * 0.66f
        val dot = Offset(anchor.x + r * cos(rad).toFloat(), anchor.y + r * sin(rad).toFloat())
        drawLine(line.copy(alpha = 0.5f), anchor, dot, strokeWidth = u * 0.022f)
        drawCircle(accent.copy(alpha = 0.55f + 0.45f * p), radius = u * 0.062f, center = dot)
        drawCircle(line.copy(alpha = 0.7f), radius = u * 0.024f, center = dot)
    }
    drawCircle(accent, radius = u * 0.065f, center = anchor)
}

/** More-apps panel unfolding as a grid of icons. */
private fun DrawScope.drawPanel(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    val scale = 0.6f + 0.4f * p
    val w = u * 0.68f * scale
    val h = u * 0.6f * scale
    val left = (u - w) / 2
    val top = (u - h) / 2
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.1f),
        color = accent.copy(alpha = 0.14f + 0.16f * p),
    )
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.1f),
        color = accent.copy(alpha = 0.5f + 0.5f * p),
        style = Stroke(width = u * 0.03f),
    )
    for (row in 0..2) {
        for (col in 0..2) {
            val dot = Offset(
                left + w * (0.2f + col * 0.3f),
                top + h * (0.2f + row * 0.3f),
            )
            drawRoundRect(
                topLeft = Offset(dot.x - u * 0.045f, dot.y - u * 0.045f),
                size = Size(u * 0.09f, u * 0.09f),
                cornerRadius = CornerRadius(u * 0.025f),
                color = accent.copy(alpha = 0.45f + 0.55f * p),
            )
        }
    }
}

/** App rows being reordered by dragging the middle one. */
private fun DrawScope.drawManage(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    for (i in 0..2) {
        var y = u * (0.2f + i * 0.28f)
        if (i == 1) y -= u * 0.14f * p
        val active = i == 1
        drawRoundRect(
            topLeft = Offset(u * 0.12f, y),
            size = Size(u * 0.76f, u * 0.16f),
            cornerRadius = CornerRadius(u * 0.05f),
            color = if (active) accent.copy(alpha = 0.35f + 0.4f * p)
            else line.copy(alpha = 0.28f),
        )
        drawCircle(
            color = if (active) accent else line.copy(alpha = 0.5f),
            radius = u * 0.035f,
            center = Offset(u * 0.24f, y + u * 0.08f),
        )
        drawLine(
            color = if (active) accent else line.copy(alpha = 0.45f),
            start = Offset(u * 0.36f, y + u * 0.08f),
            end = Offset(u * 0.74f, y + u * 0.08f),
            strokeWidth = u * 0.03f,
        )
    }
}

/** A notification strip collapsing into a floating window. */
private fun DrawScope.drawLightOpen(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    drawRoundRect(
        topLeft = Offset(u * 0.12f, u * 0.12f),
        size = Size(u * 0.76f, u * 0.24f),
        cornerRadius = CornerRadius(u * 0.05f),
        color = line.copy(alpha = 0.22f * (1 - p) + 0.12f),
    )
    drawLine(
        color = accent.copy(alpha = 0.5f + 0.5f * (1 - p)),
        start = Offset(u * 0.22f, u * 0.24f),
        end = Offset(u * 0.76f, u * 0.24f),
        strokeWidth = u * 0.035f,
    )
    val side = u * (0.26f + 0.16f * p)
    val cx = u * (0.5f - 0.1f * p)
    val cy = u * (0.72f - 0.24f * p)
    val left = cx - side / 2
    val top = cy - side * 0.42f
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(side, side * 0.84f),
        cornerRadius = CornerRadius(u * 0.05f),
        color = accent.copy(alpha = 0.16f + 0.18f * p),
    )
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(side, side * 0.84f),
        cornerRadius = CornerRadius(u * 0.05f),
        color = accent.copy(alpha = 0.6f + 0.4f * p),
        style = Stroke(width = u * 0.03f),
    )
}

/** A floating window moving/resizing inside the screen. */
private fun DrawScope.drawFreeform(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    outlinePhone(line)
    val w = u * (0.3f + 0.18f * p)
    val h = w * 0.78f
    val cx = u * (0.45f + 0.07f * sin(p * PI).toFloat())
    val cy = u * (0.62f - 0.2f * p)
    val left = cx - w / 2
    val top = cy - h / 2
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.055f),
        color = accent.copy(alpha = 0.18f),
    )
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.055f),
        color = accent,
        style = Stroke(width = u * 0.032f),
    )
    for (x in listOf(left, left + w)) {
        for (y in listOf(top, top + h)) {
            drawCircle(accent, radius = u * 0.03f, center = Offset(x, y))
        }
    }
}

/** Floating window with a contact strip and long-press menu sliding out. */
private fun DrawScope.drawExtend(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    val left = u * 0.42f
    val top = u * 0.34f
    val w = u * 0.42f
    val h = u * 0.4f
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.06f),
        color = accent.copy(alpha = 0.16f),
    )
    drawRoundRect(
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(u * 0.06f),
        color = accent.copy(alpha = 0.8f),
        style = Stroke(width = u * 0.03f),
    )
    // avatar strip: three dots appearing one after another
    for (i in 0..2) {
        val appear = (p * 3 - i).coerceIn(0f, 1f)
        drawCircle(
            color = accent.copy(alpha = appear),
            radius = u * 0.055f,
            center = Offset(u * (0.14f + i * 0.14f), u * 0.3f),
        )
    }
    // long-press menu bubble
    val menuAlpha = (p * 2 - 0.55f).coerceIn(0f, 1f)
    drawRoundRect(
        topLeft = Offset(u * 0.36f, u * 0.78f),
        size = Size(u * 0.32f, u * 0.14f),
        cornerRadius = CornerRadius(u * 0.04f),
        color = accent.copy(alpha = 0.35f * menuAlpha),
    )
}

/** "Other": a mini-window with a forbidden-offset sign. */
private fun DrawScope.drawOther(p: Float, accent: Color, line: Color) {
    val u = size.minDimension
    drawRoundRect(
        topLeft = Offset(u * 0.16f, u * 0.2f),
        size = Size(u * 0.44f, u * 0.42f),
        cornerRadius = CornerRadius(u * 0.06f),
        color = line.copy(alpha = 0.3f),
    )
    drawRoundRect(
        topLeft = Offset(u * 0.16f, u * 0.2f),
        size = Size(u * 0.44f, u * 0.42f),
        cornerRadius = CornerRadius(u * 0.06f),
        color = line.copy(alpha = 0.55f),
        style = Stroke(width = u * 0.028f),
    )
    val miniSide = u * 0.28f
    drawRoundRect(
        topLeft = Offset(u * 0.58f, u * 0.64f),
        size = Size(miniSide, miniSide * 0.8f),
        cornerRadius = CornerRadius(u * 0.045f),
        color = accent.copy(alpha = 0.2f + 0.16f * p),
    )
    val cx = u * 0.72f
    val cy = u * 0.74f
    val r = u * 0.16f
    drawCircle(accent.copy(alpha = 0.35f + 0.6f * p), radius = r, center = Offset(cx, cy), style = Stroke(width = u * 0.03f))
    val d = r * 0.7f
    drawLine(
        color = accent.copy(alpha = 0.35f + 0.6f * p),
        start = Offset(cx - d, cy - d),
        end = Offset(cx + d, cy + d),
        strokeWidth = u * 0.03f,
    )
}

/** Right-side chevron, drawn locally so the glyph file has no icon dependency. */
@Composable
private fun Chevron(tint: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val u = size.minDimension
        drawLine(tint, Offset(u * 0.38f, u * 0.22f), Offset(u * 0.66f, u * 0.5f), strokeWidth = u * 0.09f)
        drawLine(tint, Offset(u * 0.66f, u * 0.5f), Offset(u * 0.38f, u * 0.78f), strokeWidth = u * 0.09f)
    }
}
