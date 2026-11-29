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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.airbnb.lottie.value.LottieFrameInfo
import com.airbnb.lottie.value.ScaleXY
import kotlin.random.Random
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableIntStateOf
import com.example.breakbuddy.ai.MochiEvent
import com.example.breakbuddy.ai.MochiTalk
import com.example.breakbuddy.ai.MochiVoice
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import com.example.breakbuddy.R
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.BreakSegment
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.timer.SessionController
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.MintSoft
import kotlinx.coroutines.delay

/**
 * Mochi on one frame of the animation. [sleepiness] 0 = wide awake, 1 = asleep (never "played").
 * To feel alive Mochi also:
 *  - breathes (a slow, gentle stretch; deeper when sleepy),
 *  - blinks now and then while awake (the eye layers are squashed for a moment),
 *  - glides between tired and recharged instead of jumping ([smooth]),
 *  - moves its mouth while [talking]; [mouth] says how wide it is right now (0 closed … 1 open).
 */
@Composable
fun MochiFrame(
    sleepiness: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    smooth: Boolean = true,
    talking: Boolean = false,
    mouth: () -> Float = { 0f }
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.buddy))

    // Smooth changes: e.g. at the end of a break Mochi slowly wakes up instead of snapping awake.
    val target = sleepiness.coerceIn(0f, 1f)
    val animated by animateFloatAsState(target, tween(1200), label = "sleepiness")
    val sleep = if (smooth) animated else target

    // Breathing: 0 → 1 → 0 over about 3.6 seconds, forever.
    val breath by rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "breath"
    )
    val depth = 0.018f + 0.017f * sleep

    // Blinking: 1 = eyes open, 0.1 = closed. Only while Mochi is awake enough (sleepy eyes have lids).
    val blink = remember { Animatable(1f) }
    val canBlink = sleep < 0.4f
    LaunchedEffect(canBlink) {
        if (!canBlink) { blink.snapTo(1f); return@LaunchedEffect }
        while (true) {
            delay(Random.nextLong(2500, 5500))
            repeat(if (Random.nextInt(4) == 0) 2 else 1) { // sometimes a double blink
                blink.animateTo(0.1f, tween(70))
                blink.animateTo(1f, tween(110))
                delay(120)
            }
        }
    }
    val eyeScale: (LottieFrameInfo<ScaleXY>) -> ScaleXY = { info ->
        val s = lerpScale(info)
        ScaleXY(s.scaleX, s.scaleY * blink.value)
    }
    // Talking: every frame, ask how wide the mouth should be (smoothed so it doesn't flicker).
    var open by remember { mutableFloatStateOf(0f) }
    val currentMouth by rememberUpdatedState(mouth)
    LaunchedEffect(talking) {
        if (!talking) { open = 0f; return@LaunchedEffect }
        while (true) {
            withFrameNanos { }
            open += (currentMouth().coerceIn(0f, 1f) - open) * 0.45f
        }
    }
    // While talking, the other mouths hide and the round open mouth (the yawn one) opens and closes.
    val hideMouth: (LottieFrameInfo<Int>) -> Int = { info ->
        if (talking) 0 else lerpInt(info)
    }
    val talkOpacity: (LottieFrameInfo<Int>) -> Int = { info ->
        if (talking) 100 else lerpInt(info)
    }
    val talkScale: (LottieFrameInfo<ScaleXY>) -> ScaleXY = { info ->
        if (talking) ScaleXY(0.5f + 0.1f * open, 0.12f + 0.5f * open) else lerpScale(info)
    }
    val props = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_SCALE, "eye_left", callback = eyeScale),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_SCALE, "eye_right", callback = eyeScale),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_big_smile", callback = hideMouth),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_gentle", callback = hideMouth),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_frown", callback = hideMouth),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_tired", callback = hideMouth),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_sigh", callback = hideMouth),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_OPACITY, "mouth_yawn", callback = talkOpacity),
        rememberLottieDynamicProperty(LottieProperty.TRANSFORM_SCALE, "mouth_yawn", callback = talkScale)
    )

    LottieAnimation(
        composition = composition,
        // reading blink + mouth here redraws Mochi on every blink / talking frame
        progress = { blink.value; open; sleep },
        dynamicProperties = props,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleY = 1f + depth * breath
                scaleX = 1f + depth * 0.3f * breath
                transformOrigin = TransformOrigin(0.5f, 0.85f) // breathe up from Mochi's feet
            }
    )
}

/**
 * Mochi with body reactions on top of [MochiFrame] (Compose animations, the Lottie file stays the same):
 *  - hop on Start / Resume / break end,
 *  - slump while [slumped] (paused),
 *  - a happy wiggle when the app opens,
 *  - twinkling sparkles while [sparkles] (near the goal, day complete).
 * It also talks with the voice (mouth follows [MochiVoice]).
 */
@Composable
fun MochiAlive(
    sleepiness: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    slumped: Boolean = false,
    sparkles: Boolean = false
) {
    val hop = remember { Animatable(0f) } // dp, negative = up
    val wiggle = remember { Animatable(0f) } // degrees
    val slump by animateFloatAsState(if (slumped) 1f else 0f, tween(600), label = "slump")

    // React to each new event once (not again when the screen comes back).
    val count = MochiTalk.reactions
    // A screen that opens together with the event (Break finished, Day complete) still plays it.
    var seen by remember {
        mutableIntStateOf(if (System.currentTimeMillis() - MochiTalk.reactedAt < 1500) count - 1 else count)
    }
    LaunchedEffect(count) {
        if (count == seen) return@LaunchedEffect
        seen = count
        when (MochiTalk.event) {
            MochiEvent.Start, MochiEvent.Resume, MochiEvent.BreakEnd -> {
                hop.animateTo(-24f, tween(170, easing = FastOutSlowInEasing))
                hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 400f))
            }
            MochiEvent.AppOpen, MochiEvent.DayComplete -> {
                repeat(3) {
                    wiggle.animateTo(8f, tween(150))
                    wiggle.animateTo(-8f, tween(150))
                }
                wiggle.animateTo(0f, tween(150))
            }
            else -> {}
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        MochiFrame(
            sleepiness = sleepiness, size = size,
            talking = MochiVoice.speaking, mouth = MochiVoice::mouthOpen,
            modifier = Modifier.graphicsLayer {
                translationY = (hop.value + 7f * slump).dp.toPx()
                rotationZ = wiggle.value - 4f * slump
                scaleY = 1f - 0.08f * slump
                scaleX = 1f + 0.03f * slump
                transformOrigin = TransformOrigin(0.5f, 0.9f)
            }
        )
        if (sparkles) Sparkles(Modifier.size(size))
    }
}

/** 6 small golden stars around Mochi that twinkle one after another. */
@Composable
private fun Sparkles(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "sparkles").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "t"
    )
    val spots = listOf(0.12f to 0.25f, 0.88f to 0.2f, 0.06f to 0.62f, 0.94f to 0.58f, 0.3f to 0.06f, 0.72f to 0.04f)
    Canvas(modifier) {
        spots.forEachIndexed { i, (x, y) ->
            val phase = (t + i / spots.size.toFloat()) % 1f
            val glow = kotlin.math.sin(phase * Math.PI).toFloat() // 0 → 1 → 0
            if (glow <= 0.05f) return@forEachIndexed
            val r = size.minDimension * (0.025f + 0.035f * glow)
            val c = Offset(size.width * x, size.height * y)
            val star = androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x, c.y - r)
                quadraticTo(c.x, c.y, c.x + r, c.y)
                quadraticTo(c.x, c.y, c.x, c.y + r)
                quadraticTo(c.x, c.y, c.x - r, c.y)
                quadraticTo(c.x, c.y, c.x, c.y - r)
                close()
            }
            drawPath(star, Color(0xFFFFC94D).copy(alpha = glow))
        }
    }
}

/** The value the animation file itself has at this frame (used when we don't change it). */
private fun lerpInt(info: LottieFrameInfo<Int>): Int {
    val start = info.startValue ?: 100
    val end = info.endValue ?: start
    return (start + (end - start) * info.interpolatedKeyframeProgress).toInt()
}

private fun lerpScale(info: LottieFrameInfo<ScaleXY>): ScaleXY {
    val start = info.startValue
    val end = info.endValue ?: start
    val p = info.interpolatedKeyframeProgress
    return ScaleXY(start.scaleX + (end.scaleX - start.scaleX) * p, start.scaleY + (end.scaleY - start.scaleY) * p)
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
    ringSize: Dp = RING_SIZE, // a bit smaller on the Break screen so everything fits
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(ringSize)) {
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
    }
}

/** Small battery: green ≥60, yellow ≥30, red <30. No text. */
@Composable
fun BatteryIcon(energy: Float, modifier: Modifier = Modifier, width: Dp = 16.dp, height: Dp = 28.dp) {
    val outline = MaterialTheme.colorScheme.outline
    val fillColor = when {
        energy >= 60f -> Color(0xFF4CAF50)
        energy >= 30f -> Color(0xFFF4B400)
        else -> Color(0xFFE53935)
    }
    Canvas(modifier.size(width = width, height = height)) {
        // Everything scales with the size, so the same battery works small (Home) and big (onboarding).
        val k = size.width / 16.dp.toPx()
        val line = 2.dp.toPx() * k
        val capH = 3.dp.toPx() * k
        val capW = size.width * 0.45f
        drawRoundRect(outline, Offset((size.width - capW) / 2, 0f), Size(capW, capH), CornerRadius(1.dp.toPx() * k))
        val bodyH = size.height - capH
        drawRoundRect(
            outline, Offset(line / 2, capH + line / 2), Size(size.width - line, bodyH - line),
            CornerRadius(3.dp.toPx() * k), style = Stroke(line)
        )
        val pad = line + 1.dp.toPx() * k
        val fillH = (bodyH - 2 * pad) * (energy / 100f).coerceIn(0f, 1f)
        if (fillH > 0f) {
            drawRoundRect(
                fillColor, Offset(pad, size.height - pad - fillH), Size(size.width - 2 * pad, fillH),
                CornerRadius(1.5.dp.toPx() * k)
            )
        }
    }
}

/**
 * Small Mochi with its speech bubble, shown where you pick your focus (Settings, welcome screens)
 * right after you choose: Mochi reacts to your choice.
 */
@Composable
fun MochiSaysAboutFocus(modifier: Modifier = Modifier) {
    val line = MochiTalk.bubble
    if (line == null || MochiTalk.bubbleEvent != MochiEvent.FocusChosen) return
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SpeechBubble(line, voiceOn = false, onToggleVoice = null)
        MochiFrame(sleepiness = 0f, size = 80.dp, talking = MochiVoice.speaking, mouth = MochiVoice::mouthOpen)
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
    modifier: Modifier = Modifier,
    hopping: Boolean = false, // the timer runs → Mochi's marker hops along
    skipped: Set<Int> = emptySet() // breaks that were skipped: pale leaf, no ✓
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
            val wasSkipped = brk.afterFocus < upcomingBlock && brk.afterFocus in skipped
            val eaten = brk.afterFocus < upcomingBlock && !wasSkipped
            val isNext = brk == nextBreak
            val badge = (if (brk.kind == BreakKind.Long) 32.dp else 24.dp) * scale

            // Pop: a leaf that was just eaten grows, bounces and turns into a ✓ (once per leaf).
            val id = brk.afterFocus
            val pop = remember(id) { Animatable(1f) }
            val burst = remember(id) { Animatable(0f) }
            var showCheck by remember(id) { mutableStateOf(eaten && id in PoppedLeaves.ids) }
            LaunchedEffect(id, eaten) {
                if (!eaten) { PoppedLeaves.ids.remove(id); showCheck = false; return@LaunchedEffect }
                if (id in PoppedLeaves.ids) { showCheck = true; return@LaunchedEffect }
                PoppedLeaves.ids.add(id)
                delay(500) // let the screen settle so you see it
                pop.animateTo(1.5f, tween(180, easing = FastOutSlowInEasing))
                showCheck = true
                launch { burst.snapTo(0.01f); burst.animateTo(1f, tween(500)); burst.snapTo(0f) }
                pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
            }
            val burstColor = MaterialTheme.colorScheme.secondary
            Box(
                Modifier
                    .offset(x = (width * pos - badge / 2).coerceIn(0.dp, width - badge))
                    .size(badge)
                    .drawBehind { // a mint ring flying out when the leaf pops
                        if (burst.value > 0f) drawCircle(
                            burstColor.copy(alpha = 1f - burst.value),
                            radius = size.minDimension / 2 * (1f + burst.value),
                            style = Stroke(2.dp.toPx())
                        )
                    }
                    .scale(if (isNext) pulse else pop.value)
                    .shadow(1.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        when {
                            wasSkipped -> MaterialTheme.colorScheme.surfaceContainerHigh
                            showCheck -> MaterialTheme.colorScheme.surfaceContainerLow
                            else -> MintSoft
                        }
                    )
                    .then(if (wasSkipped) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape) else Modifier)
                    .clickable { tapped = brk.afterFocus },
                contentAlignment = Alignment.Center
            ) {
                Crossfade(showCheck, label = "leafToCheck") { done ->
                    Icon(
                        if (done) Icons.Filled.Check else Icons.Filled.Eco,
                        contentDescription = brk.label(),
                        tint = if (wasSkipped) MaterialTheme.colorScheme.outline.copy(alpha = 0.5f) else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(badge * 0.58f)
                    )
                }
                if (tapped == brk.afterFocus) {
                    LeafLabel(if (wasSkipped) "${brk.label()} · skipped" else brk.label(), above = badge) { tapped = null }
                }
            }
        }

        // Mochi's marker: at the end of the orange fill
        val markerPos = blocks.indices.sumOf { i ->
            ((starts[i + 1] - starts[i]) * blockFill.getOrElse(i) { 0f }.coerceIn(0f, 1f)).toDouble()
        }.toFloat()
        val marker = 28.dp * scale.coerceAtLeast(0.8f)
        // Glides smoothly to its new spot, and hops every few seconds while the timer runs.
        // Never stand on the leaf just eaten (it would hide its ✓): stay just to the right of it.
        val leafRight = plan.breaks.find { it.afterFocus == upcomingBlock - 1 }?.let { brk ->
            val badge = (if (brk.kind == BreakKind.Long) 32.dp else 24.dp) * scale
            width * starts[brk.afterFocus] + badge / 2 + 2.dp
        } ?: 0.dp
        val markerTarget = (width * markerPos - marker / 2).coerceAtLeast(if (showMarker) leafRight else 0.dp)
        val markerX by animateDpAsState(markerTarget.coerceIn(0.dp, width - marker), tween(600), label = "markerX")
        val hop = remember { Animatable(0f) }
        LaunchedEffect(hopping) {
            if (!hopping) { hop.animateTo(0f); return@LaunchedEffect }
            while (true) {
                hop.animateTo(-10f, tween(160, easing = FastOutSlowInEasing))
                hop.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 600f))
                delay(3000)
            }
        }
        if (showMarker) {
            Box(
                Modifier
                    .offset(x = markerX)
                    .graphicsLayer { translationY = hop.value.dp.toPx() }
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

/** Leaves whose "pop into ✓" was already shown (kept while the app runs, so each pops once). */
private object PoppedLeaves { val ids = mutableSetOf<Int>() }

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

/**
 * Mochi's speech bubble, placed OUTSIDE the ring just above it, so it never covers Mochi.
 * Fixed height, so the ring doesn't move when a line appears. Empty until Mochi says something.
 */
@Composable
fun MochiBubbleSlot(voiceOn: Boolean, onToggleVoice: (() -> Unit)?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.BottomCenter) {
        MochiTalk.bubble?.let { SpeechBubble(it, voiceOn, onToggleVoice) }
    }
}

/** White speech bubble (max 2 lines) with a small tail in the middle pointing down at Mochi. Text fades when it changes. */
@Composable
fun SpeechBubble(text: String, voiceOn: Boolean, onToggleVoice: (() -> Unit)?, modifier: Modifier = Modifier) {
    val bubbleColor = MaterialTheme.colorScheme.surfaceContainerLowest
    AnimatedContent(targetState = text, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "bubble", modifier = modifier) { line ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .shadow(3.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(bubbleColor)
                    .padding(start = 12.dp, end = if (onToggleVoice != null) 4.dp else 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 4.dp)
                )
                // Small speaker: tap to mute / unmute Mochi's voice
                if (onToggleVoice != null) Icon(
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
            Canvas(Modifier.size(width = 16.dp, height = 9.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close()
                }
                drawPath(path, bubbleColor)
            }
        }
    }
}
