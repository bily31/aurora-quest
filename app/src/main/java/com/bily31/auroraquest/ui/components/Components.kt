package com.bily31.auroraquest.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bily31.auroraquest.ui.theme.AqColors
import com.bily31.auroraquest.ui.theme.LocalReducedMotion
import com.bily31.auroraquest.ui.theme.MonoNumber
import kotlin.math.PI
import kotlin.math.sin

/** Layered night gradient, star field and drifting aurora ribbons. Static when motion is reduced. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val phase = if (LocalReducedMotion.current) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "aurora")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
            label = "phase"
        )
        animated
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(AqColors.Night, AqColors.Deep, AqColors.Night)))
            drawRect(
                Brush.radialGradient(
                    listOf(AqColors.Violet.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.12f),
                    radius = size.maxDimension * 0.55f
                )
            )
            listOf(accent, AqColors.Violet, AqColors.Cyan).forEachIndexed { band, color ->
                val baseY = size.height * (0.14f + band * 0.11f)
                val path = Path()
                for (step in 0..32) {
                    val x = size.width * step / 32f
                    val y = baseY + sin(step / 32f * 5f + phase + band * 1.7f) * size.height * 0.035f
                    if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color.copy(alpha = 0.07f), style = Stroke(70.dp.toPx(), cap = StrokeCap.Round))
                drawPath(path, color.copy(alpha = 0.12f), style = Stroke(22.dp.toPx(), cap = StrokeCap.Round))
            }
            // Fixed star positions from a low-discrepancy sequence; only the twinkle moves.
            for (i in 1..90) {
                val x = (i * 0.618034f % 1f) * size.width
                val y = (i * 0.754877f % 1f) * size.height
                val twinkle = 0.35f + 0.3f * sin(phase * 3f + i)
                drawCircle(AqColors.Ink.copy(alpha = twinkle), (0.6f + i % 3 * 0.5f).dp.toPx(), Offset(x, y))
            }
        }
        content()
    }
}

/** Translucent panel with a gradient edge. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(AqColors.Panel.copy(alpha = 0.82f), AqColors.Deep.copy(alpha = 0.66f))),
                shape
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        AqColors.Violet.copy(alpha = 0.35f),
                        Color.Transparent
                    )
                ),
                shape
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** Circular gauge that fills smoothly. */
@Composable
fun RadialGauge(label: String, value: Int, max: Int, color: Color, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val target = if (max > 0) (value.toFloat() / max).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduced) snap() else tween(700, easing = FastOutSlowInEasing),
        label = "gauge"
    )
    Column(
        modifier.clearAndSetSemantics { contentDescription = "$label $value of $max" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val width = 8.dp.toPx()
                val inset = Offset(width / 2, width / 2)
                val arc = Size(size.width - width, size.height - width)
                drawArc(color.copy(alpha = 0.18f), 135f, 270f, false, inset, arc, style = Stroke(width, cap = StrokeCap.Round))
                drawArc(color, 135f, 270f * fraction, false, inset, arc, style = Stroke(width, cap = StrokeCap.Round))
            }
            Text("$value", style = MonoNumber, color = AqColors.Ink, maxLines = 1)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center)
    }
}

/** Small line chart of recent telemetry samples in the 0..max range. */
@Composable
fun TelemetrySparkline(values: List<Int>, max: Int, color: Color, description: String, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { contentDescription = description }
    ) {
        if (values.isEmpty() || max <= 0) return@Canvas
        fun point(i: Int): Offset {
            val x = if (values.size == 1) size.width else size.width * i / (values.size - 1)
            val y = size.height - size.height * (values[i].toFloat() / max).coerceIn(0f, 1f)
            return Offset(x, y)
        }
        drawLine(color.copy(alpha = 0.2f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        for (i in 1 until values.size) {
            drawLine(color, point(i - 1), point(i), 2.5.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(color, 4.dp.toPx(), point(values.lastIndex))
    }
}

/** Staggered entrance for list items. */
@Composable
fun StaggeredIn(index: Int, content: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, tween(320, delayMillis = (index.coerceIn(0, 10)) * 45))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 24.dp.toPx()
        }
    ) { content() }
}

/** Primary button with a 48dp touch target and press feedback. */
@Composable
fun AqButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = text
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.96f else 1f,
        animationSpec = if (reduced) snap() else tween(100),
        label = "press"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = description }
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
    }
}
