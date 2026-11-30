package com.example.breakbuddy.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.CareArea

/**
 * The Care Wheel: a flower with 4 petals (Me on top, My people right, My home bottom, My pets left).
 * [fill] says how full each petal is (0 = empty, 1 = full); a petal fills from the middle outward.
 * Areas not in [active] are drawn as a pale outline. [center] is drawn in the middle (e.g. Mochi);
 * without it a small red panda face is shown, like the design.
 */
@Composable
fun CareWheel(
    fill: Map<CareArea, Float>,
    size: Dp,
    modifier: Modifier = Modifier,
    active: Set<CareArea> = CareArea.entries.toSet(),
    center: (@Composable () -> Unit)? = null
) {
    // Each petal glides to its new fill with a little bounce.
    val animated = CareArea.entries.associateWith { area ->
        val f by animateFloatAsState(
            (fill[area] ?: 0f).coerceIn(0f, 1f),
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "petal"
        )
        f
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // The design draws the flower in a 180 × 180 box; scale it to our size.
            scale(this.size.minDimension / 180f, pivot = Offset.Zero) {
                CareArea.entries.forEach { area ->
                    drawPetal(petalPath(area), area, animated.getValue(area), area in active)
                }
                drawCircle(Color(0xFFFFF8F0), radius = 24f, center = Offset(90f, 90f))
                drawCircle(Color.White, radius = 24f, center = Offset(90f, 90f), style = Stroke(3f))
                if (center == null) drawPandaFace()
            }
        }
        center?.invoke()
    }
}

private fun DrawScope.drawPetal(path: Path, area: CareArea, fill: Float, active: Boolean) {
    if (!active) {
        drawPath(path, Color(0xFFF3EDE5))
        drawPath(path, Color(0xFFE7E2DA), style = Stroke(1.5f))
        return
    }
    drawPath(path, Color(area.soft))
    if (fill > 0f) {
        // A growing circle from the middle, cut to the petal shape.
        clipPath(path) { drawCircle(Color(area.color), radius = 12f + fill * 70f, center = Offset(90f, 90f)) }
    }
    drawPath(path, Color(area.color).copy(alpha = 0.6f), style = Stroke(1.5f))
}

/** Petal shapes copied from the design's SVG (viewBox 0 0 180 180). */
private fun petalPath(area: CareArea): Path = Path().apply {
    when (area) {
        CareArea.Me -> { moveTo(90f, 80f); cubicTo(68f, 54f, 68f, 18f, 90f, 12f); cubicTo(112f, 18f, 112f, 54f, 90f, 80f) }
        CareArea.People -> { moveTo(100f, 90f); cubicTo(126f, 68f, 162f, 68f, 168f, 90f); cubicTo(162f, 112f, 126f, 112f, 100f, 90f) }
        CareArea.Home -> { moveTo(90f, 100f); cubicTo(112f, 126f, 112f, 162f, 90f, 168f); cubicTo(68f, 162f, 68f, 126f, 90f, 100f) }
        CareArea.Pets -> { moveTo(80f, 90f); cubicTo(54f, 112f, 18f, 112f, 12f, 90f); cubicTo(18f, 68f, 54f, 68f, 80f, 90f) }
    }
    close()
}

private fun DrawScope.drawPandaFace() {
    // Orange face, cream muzzle, two eyes (from the design).
    drawOval(Color(0xFFD95D39), topLeft = Offset(75f, 77f), size = androidx.compose.ui.geometry.Size(30f, 26f))
    val muzzle = Path().apply {
        moveTo(77f, 93f); cubicTo(77f, 89f, 83f, 88f, 86f, 90f); cubicTo(88f, 88f, 92f, 88f, 94f, 90f)
        cubicTo(97f, 88f, 103f, 89f, 103f, 93f); cubicTo(103f, 98f, 97f, 101f, 90f, 101f); cubicTo(83f, 101f, 77f, 98f, 77f, 93f); close()
    }
    drawPath(muzzle, Color(0xFFFFF8F0))
    drawCircle(Color(0xFF1D1B17), 2.5f, Offset(84f, 90f))
    drawCircle(Color(0xFF1D1B17), 2.5f, Offset(96f, 90f))
}

/** Default petal size for missions picked in setup: 4 missions = a full petal. */
fun setupFill(pickedPerArea: (CareArea) -> Int): Map<CareArea, Float> =
    CareArea.entries.associateWith { (pickedPerArea(it) / 4f).coerceAtMost(1f) }

