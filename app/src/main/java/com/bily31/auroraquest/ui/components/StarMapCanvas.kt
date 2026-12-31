package com.bily31.auroraquest.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bily31.auroraquest.engine.GameEngine
import com.bily31.auroraquest.engine.GameState
import com.bily31.auroraquest.engine.StarSystem
import com.bily31.auroraquest.engine.SystemType
import com.bily31.auroraquest.ui.theme.AqColors
import com.bily31.auroraquest.ui.theme.LocalReducedMotion
import kotlin.math.hypot
import kotlin.math.sin

private const val GRID = 9
private const val MIN_ZOOM = 0.6f
private const val MAX_ZOOM = 4f

private fun typeColor(type: SystemType): Color = when (type) {
    SystemType.TERRA -> AqColors.Teal
    SystemType.ICE -> AqColors.Cyan
    SystemType.DESERT -> AqColors.Amber
    SystemType.GAS -> AqColors.Violet
    SystemType.DERELICT -> AqColors.Muted
    SystemType.NEBULA -> AqColors.Danger
}

/**
 * Interactive star map. Drag to pan, pinch to zoom, tap to select a system.
 * Highlights jump range, routes to reachable systems, scanned systems and the ship position.
 */
@Composable
fun StarMapCanvas(
    state: GameState,
    selectedId: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val reduced = LocalReducedMotion.current
    val pulse = if (reduced) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "starPulse")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse"
        )
        animated
    }
    val accent = MaterialTheme.colorScheme.primary
    val currentState by rememberUpdatedState(state)
    val currentSelect by rememberUpdatedState(onSelect)

    fun cell(size: IntSize): Float = minOf(size.width, size.height) / GRID.toFloat()

    fun project(system: StarSystem, size: IntSize, z: Float, p: Offset): Offset {
        val c = cell(size)
        return Offset(
            size.width / 2f + (system.x - 4) * c * z + p.x,
            size.height / 2f + (system.y - 4) * c * z + p.y
        )
    }

    val current = GameEngine.currentSystem(state)
    val reachableIds = GameEngine.reachable(state).map { it.id }.toSet()
    val description = "Star map. Ship at ${current.name}. ${reachableIds.size} systems within reach. " +
        "Drag to pan, pinch to zoom, tap a system to select it."

    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    zoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    pan += panChange
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val size = canvasSize
                    if (size == IntSize.Zero) return@detectTapGestures
                    val hit = currentState.systems
                        .map { it to hypot(project(it, size, zoom, pan).x - tap.x, project(it, size, zoom, pan).y - tap.y) }
                        .filter { it.second <= 28.dp.toPx() }
                        .minByOrNull { it.second }
                    if (hit != null) currentSelect(hit.first.id)
                }
            }
    ) {
        val size = IntSize(this.size.width.toInt(), this.size.height.toInt())
        val c = cell(size)
        val origin = project(current, size, zoom, pan)

        // Sector grid
        for (i in 0 until GRID) {
            val gx = size.width / 2f + (i - 4) * c * zoom + pan.x
            val gy = size.height / 2f + (i - 4) * c * zoom + pan.y
            drawLine(AqColors.Muted.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, this.size.height), 1.dp.toPx())
            drawLine(AqColors.Muted.copy(alpha = 0.08f), Offset(0f, gy), Offset(this.size.width, gy), 1.dp.toPx())
        }

        // Jump range ring around the ship
        val rangePx = GameEngine.jumpRange(state).toFloat() * c * zoom
        drawCircle(accent.copy(alpha = 0.07f), rangePx, origin)
        drawCircle(
            accent.copy(alpha = 0.45f), rangePx, origin,
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        )

        // Jump routes to reachable systems
        state.systems.filter { it.id in reachableIds }.forEach { target ->
            val end = project(target, size, zoom, pan)
            drawLine(accent.copy(alpha = 0.55f), origin, end, 2.dp.toPx())
        }

        // Systems
        state.systems.forEach { system ->
            val center = project(system, size, zoom, pan)
            val base = typeColor(system.type)
            val isCurrent = system.id == state.currentSystemId
            val isReachable = system.id in reachableIds
            val radius = (6f + system.danger) * (0.8f + 0.2f * zoom.coerceAtMost(2f))
            val glow = radius * (1.8f + 0.7f * sin((pulse * 2f - 1f) * 1.57f + system.id * 0.5f).coerceAtLeast(0f))
            val alpha = if (system.scanned || system.visited) 1f else 0.4f

            drawCircle(base.copy(alpha = 0.16f * alpha), glow * 1.4f, center)
            drawCircle(base.copy(alpha = alpha), radius.dp.toPx() / 2.6f, center)
            if (system.scanned) {
                drawCircle(AqColors.Ink.copy(alpha = 0.7f), radius.dp.toPx() / 2.6f + 4.dp.toPx(), center, style = Stroke(1.dp.toPx()))
            }
            if (system.hasRelic && system.scanned && !system.relicCollected) {
                drawCircle(AqColors.Amber, 3.dp.toPx(), center + Offset(0f, -radius.dp.toPx() / 2.6f - 9.dp.toPx()))
            }
            if (isReachable && !isCurrent) {
                drawCircle(accent.copy(alpha = 0.8f), radius.dp.toPx() / 2.6f + 8.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
            }
            if (isCurrent) {
                drawCircle(accent, radius.dp.toPx() / 2.6f + 10.dp.toPx() + pulse * 4.dp.toPx(), center, style = Stroke(2.5.dp.toPx()))
            }
            if (system.id == selectedId) {
                drawCircle(AqColors.Ink, radius.dp.toPx() / 2.6f + 15.dp.toPx(), center, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            }
        }
    }
}
