package com.example.breakbuddy.ui.home

import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.breakbuddy.R
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.BreakSegment
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.timer.SessionController
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.MintSoft
import kotlinx.coroutines.delay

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

val RING_SIZE = 256.dp

/**
 * Thick orange ring that shrinks as time runs out. [remaining] 1 = full, 0 = empty.
 * The battery sits outside the ring, at its top right.
 */
@Composable
fun FocusRing(
    remaining: Float,
    energy: Float,
    modifier: Modifier = Modifier,
    color: Color = AccentOrange, // mint for breaks
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    bubble: String? = null, // Mochi's speech bubble (top-left of the ring)
    voiceOn: Boolean = false, // 🔊 / 🔇 on the bubble
    onToggleVoice: () -> Unit = {},
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.size(RING_SIZE), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(RING_SIZE)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * remaining.coerceIn(0f, 1f), false,
                Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        content()
        BatteryIcon(energy, Modifier.align(Alignment.TopEnd))
        if (bubble != null) SpeechBubble(bubble, voiceOn, onToggleVoice, Modifier.align(Alignment.TopStart))
    }
}

/** Small battery: green ≥60, yellow ≥30, red <30. No text. */
@Composable
fun BatteryIcon(energy: Float, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val fillColor = when {
        energy >= 60f -> Color(0xFF4CAF50)
        energy >= 30f -> Color(0xFFF4B400)
        else -> Color(0xFFE53935)
    }
    Canvas(modifier.size(width = 16.dp, height = 28.dp)) {
        val line = 2.dp.toPx()
        val capH = 3.dp.toPx()
        val capW = size.width * 0.45f
        drawRoundRect(outline, Offset((size.width - capW) / 2, 0f), Size(capW, capH), CornerRadius(1.dp.toPx()))
        val bodyH = size.height - capH
        drawRoundRect(
            outline, Offset(line / 2, capH + line / 2), Size(size.width - line, bodyH - line),
            CornerRadius(3.dp.toPx()), style = Stroke(line)
        )
        val pad = line + 1.dp.toPx()
        val fillH = (bodyH - 2 * pad) * (energy / 100f).coerceIn(0f, 1f)
        if (fillH > 0f) {
            drawRoundRect(
                fillColor, Offset(pad, size.height - pad - fillH), Size(size.width - 2 * pad, fillH),
                CornerRadius(1.5.dp.toPx())
            )
        }
    }
}

/** "5-min break" / "15-min long break" */
fun BreakSegment.label(): String =
    if (kind == BreakKind.Long) "$minutes-min long break" else "$minutes-min break"

/**
 * Today's bamboo track. Each focus block is a segment that fills orange as you focus;
 * the leaves between them are the breaks (bigger = long break).
 * [blockFill] how full each block is (0..1). [upcomingBlock] the block being worked on (or next):
 * breaks before it are eaten (✓), the first break after it gently pulses.
 * Tap a leaf to see how long that break is.
 */
@Composable
fun BambooTrack(
    plan: DayPlan,
    blockFill: List<Float>,
    upcomingBlock: Int,
    showMarker: Boolean,
    modifier: Modifier = Modifier
) {
    val goal = plan.goalMinutes.toFloat()
    val blocks = plan.focusBlocks
    // Start of each block on the bar (0..1)
    val starts = blocks.runningFold(0) { acc, b -> acc + b.minutes }.map { it / goal }
    val nextBreak = plan.breaks.firstOrNull { it.afterFocus >= upcomingBlock }
    val fillColor = AccentOrange
    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    var tapped by remember { mutableStateOf<Int?>(null) }

    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulseScale"
    )

    BoxWithConstraints(modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.CenterStart) {
        val width = maxWidth
        val scale = ((width / (plan.breaks.size + 1)) / 36.dp).coerceAtMost(1f)

        // Track with one orange fill per focus block
        Canvas(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
            drawRect(trackColor)
            blocks.forEachIndexed { i, _ ->
                val fill = blockFill.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                if (fill > 0f) {
                    val x0 = starts[i] * size.width
                    val w = (starts[i + 1] - starts[i]) * size.width * fill
                    drawRect(fillColor, Offset(x0, 0f), Size(w, size.height))
                }
            }
        }

        plan.breaks.forEach { brk ->
            val pos = starts[brk.afterFocus]
            val eaten = brk.afterFocus < upcomingBlock
            val isNext = brk == nextBreak
            val badge = (if (brk.kind == BreakKind.Long) 32.dp else 24.dp) * scale
            Box(
                Modifier
                    .offset(x = (width * pos - badge / 2).coerceIn(0.dp, width - badge))
                    .size(badge)
                    .scale(if (isNext) pulse else 1f)
                    .shadow(1.dp, CircleShape)
                    .clip(CircleShape)
                    .background(if (eaten) MaterialTheme.colorScheme.surfaceContainerLow else MintSoft)
                    .clickable { tapped = brk.afterFocus },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (eaten) Icons.Filled.Check else Icons.Filled.Eco,
                    contentDescription = brk.label(),
                    tint = if (eaten) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(badge * 0.58f)
                )
                if (tapped == brk.afterFocus) {
                    LeafLabel(brk.label(), above = badge) { tapped = null }
                }
            }
        }

        // Mochi's marker: at the end of the orange fill
        val markerPos = blocks.indices.sumOf { i ->
            ((starts[i + 1] - starts[i]) * blockFill.getOrElse(i) { 0f }.coerceIn(0f, 1f)).toDouble()
        }.toFloat()
        val marker = 28.dp * scale.coerceAtLeast(0.8f)
        if (showMarker) {
            Box(
                Modifier
                    .offset(x = (width * markerPos - marker / 2).coerceIn(0.dp, width - marker))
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
            Box(
                Modifier
                    .offset(x = (width * markerPos).coerceIn(4.dp, width - 18.dp))
                    .size(14.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
            )
        }
    }
}

/** Small dark bubble above a leaf; disappears after 2 seconds or when you tap elsewhere. */
@Composable
private fun LeafLabel(text: String, above: Dp, onDismiss: () -> Unit) {
    val offsetPx = with(LocalDensity.current) { (above + 8.dp).roundToPx() }
    LaunchedEffect(text) {
        delay(2000)
        onDismiss()
    }
    Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, -offsetPx), onDismissRequest = onDismiss) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.inverseSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/**
 * TESTING SHORTCUT: in debug builds (installed from Android Studio), long-press the timer
 * to jump to the last 5 seconds. In the real app this does nothing.
 */
@Composable
fun Modifier.debugSkipToEnd(): Modifier {
    val context = LocalContext.current
    val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    if (!isDebug) return this
    return pointerInput(Unit) {
        detectTapGestures(onLongPress = {
            SessionController.debugSkipToEnd(System.currentTimeMillis())
            Toast.makeText(context, "Debug: jumped to the last 5 seconds", Toast.LENGTH_SHORT).show()
        })
    }
}

/** White speech bubble with a small tail pointing down-right toward Mochi. Text fades when it changes. */
@Composable
fun SpeechBubble(text: String, voiceOn: Boolean, onToggleVoice: () -> Unit, modifier: Modifier = Modifier) {
    val bubbleColor = MaterialTheme.colorScheme.surfaceContainerLowest
    AnimatedContent(targetState = text, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "bubble", modifier = modifier) { line ->
        Column(horizontalAlignment = Alignment.End) {
            Row(
                modifier = Modifier
                    .widthIn(max = 170.dp)
                    .shadow(3.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(bubbleColor)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 4.dp)
                )
                // Small speaker: tap to mute / unmute Mochi's voice
                Icon(
                    if (voiceOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (voiceOn) "Mute Mochi's voice" else "Unmute Mochi's voice",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleVoice)
                        .padding(6.dp)
                        .size(16.dp)
                )
            }
            // tail
            Canvas(Modifier.padding(end = 18.dp).size(width = 14.dp, height = 8.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width * 0.8f, size.height); close()
                }
                drawPath(path, bubbleColor)
            }
        }
    }
}
