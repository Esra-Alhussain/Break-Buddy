package com.example.breakbuddy.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.breakbuddy.R
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.MintSoft

/** Mochi frozen on one frame. [sleepiness] 0 = wide awake, 1 = asleep (never "played"). */
@Composable
fun MochiFrame(sleepiness: Float, size: Dp, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.buddy))
    LottieAnimation(
        composition = composition,
        progress = { sleepiness.coerceIn(0f, 1f) },
        modifier = modifier.size(size)
    )
}

/** Thick orange ring that shrinks as time runs out. [remaining] 1 = full, 0 = empty. */
@Composable
fun FocusRing(remaining: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    Box(modifier = modifier.size(240.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(240.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                AccentOrange, -90f, 360f * remaining.coerceIn(0f, 1f), false,
                Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** Small battery next to Mochi: green ≥60, yellow ≥30, red <30. No text. */
@Composable
fun BatteryIcon(energy: Float, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val fillColor = when {
        energy >= 60f -> Color(0xFF4CAF50)
        energy >= 30f -> Color(0xFFF4B400)
        else -> Color(0xFFE53935)
    }
    Canvas(modifier.size(width = 14.dp, height = 24.dp)) {
        val line = 2.dp.toPx()
        val capH = 3.dp.toPx()
        val capW = size.width * 0.45f
        // cap on top
        drawRoundRect(outline, Offset((size.width - capW) / 2, 0f), Size(capW, capH), CornerRadius(1.dp.toPx()))
        // body outline
        val bodyTop = capH
        val bodyH = size.height - capH
        drawRoundRect(
            outline, Offset(line / 2, bodyTop + line / 2), Size(size.width - line, bodyH - line),
            CornerRadius(3.dp.toPx()), style = Stroke(line)
        )
        // fill from the bottom
        val pad = line + 1.dp.toPx()
        val innerH = bodyH - 2 * pad
        val fillH = innerH * (energy / 100f).coerceIn(0f, 1f)
        if (fillH > 0f) {
            drawRoundRect(
                fillColor, Offset(pad, size.height - pad - fillH), Size(size.width - 2 * pad, fillH),
                CornerRadius(1.5.dp.toPx())
            )
        }
    }
}

/**
 * Today's bamboo track: the bar is your focus time for the day.
 * Each break sits where it happens; eaten breaks show a check, upcoming ones a leaf (bigger = long break).
 * [progress] 0..1 = focus time done / goal. [showMarker] shows Mochi's position (during focus).
 */
@Composable
fun BambooTrack(plan: DayPlan, progress: Float, showMarker: Boolean, modifier: Modifier = Modifier) {
    val goal = plan.goalMinutes.toFloat()
    // Where each break sits on the bar (0..1), from the focus minutes before it.
    val breakPositions = plan.breaks.map { brk ->
        brk to plan.focusBlocks.take(brk.afterFocus).sumOf { it.minutes } / goal
    }
    val p = progress.coerceIn(0f, 1f)

    BoxWithConstraints(modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.CenterStart) {
        val width = maxWidth
        // Shrink badges when there are many breaks, so they don't overlap.
        val gap = width / (plan.breaks.size + 1)
        val scale = (gap / 36.dp).coerceAtMost(1f)

        // Track + orange "done" fill
        Box(
            Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Box(Modifier.fillMaxWidth(p).height(14.dp).clip(CircleShape).background(AccentOrange))
        }

        breakPositions.forEach { (brk, pos) ->
            val eaten = pos <= p && p > 0f
            val base = if (brk.kind == BreakKind.Long) 32.dp else 24.dp
            val badge = base * scale
            Box(
                Modifier
                    .offset(x = (width * pos - badge / 2).coerceIn(0.dp, width - badge))
                    .size(badge)
                    .shadow(1.dp, CircleShape)
                    .clip(CircleShape)
                    .background(if (eaten) MaterialTheme.colorScheme.surfaceContainerLow else MintSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (eaten) Icons.Filled.Check else Icons.Filled.Eco,
                    contentDescription = null,
                    tint = if (eaten) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(badge * 0.58f)
                )
            }
        }

        if (showMarker) {
            val marker = min(28.dp, 28.dp * scale.coerceAtLeast(0.8f))
            Box(
                Modifier
                    .offset(x = (width * p - marker / 2).coerceIn(0.dp, width - marker))
                    .size(marker)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(marker * 0.57f).clip(CircleShape).background(AccentOrange))
            }
        } else {
            // Ready: small dot at the start, like the design
            Box(
                Modifier.offset(x = 4.dp).size(14.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
            )
        }
    }
}
