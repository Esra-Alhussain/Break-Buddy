package com.example.breakbuddy.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.Mission
import com.example.breakbuddy.data.affirmation
import com.example.breakbuddy.ui.components.CareWheel
import com.example.breakbuddy.ui.components.careIcon
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.components.petal
import com.example.breakbuddy.ui.components.softColor
import kotlin.random.Random

private val Ink = Color(0xFF1D1B17)

/** Break screen card: area chip ("🐾 My pets"), the planned mission, "Done ✓" and "Swap". */
@Composable
fun MissionBreakCard(mission: Mission?, done: Boolean, onDone: () -> Unit, onSwap: (() -> Unit)?) {
    val area = mission?.area ?: CareArea.Me
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.clip(CircleShape).background(area.softColor).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(area.icon, null, tint = Ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(area.label, style = MaterialTheme.typography.labelLarge, color = Ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                mission?.name ?: "Rest a little",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            Box(Modifier.size(52.dp).clip(CircleShape).background(area.petal), contentAlignment = Alignment.Center) {
                Icon(careIcon(mission?.icon ?: "heart"), null, tint = Ink, modifier = Modifier.size(28.dp))
            }
        }
        mission?.let { Text(it.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (done) {
            Text("✓ Done. Lovely!", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDone,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = area.petal, contentColor = Ink)
                ) {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Done", style = MaterialTheme.typography.labelLarge)
                }
                if (onSwap != null) {
                    OutlinedButton(onClick = onSwap, modifier = Modifier.weight(1f).height(48.dp), shape = CircleShape) {
                        Icon(Icons.Filled.SwapHoriz, null, tint = Ink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Swap", style = MaterialTheme.typography.labelLarge, color = Ink)
                    }
                }
            }
        }
    }
}

/**
 * Mission done! The petal fills (animation), confetti falls, and Mochi says the area's line
 * (the bubble + voice are started by the caller). "Back to focus" closes it.
 */
@Composable
fun MissionDoneOverlay(
    mission: Mission,
    fillBefore: Map<CareArea, Float>,
    fillAfter: Map<CareArea, Float>,
    activeAreas: Set<CareArea>,
    voiceOn: Boolean,
    onToggleVoice: () -> Unit,
    buttonText: String,
    onBack: () -> Unit,
    onKeepResting: (() -> Unit)? = null
) {
    // Show the wheel as it was first, then let the petal grow.
    var filled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(350); filled = true }
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Taps don't fall through to the screen below.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
        ) {
            MochiBubbleSlot(voiceOn, onToggleVoice)
            CareWheel(
                fill = if (filled) fillAfter else fillBefore,
                size = 220.dp,
                active = activeAreas,
                modifier = Modifier.scale(pop.value)
            )
            Row(
                Modifier.clip(CircleShape).background(mission.area.softColor).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(mission.area.icon, null, tint = Ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("${mission.area.label} · +1", style = MaterialTheme.typography.titleMedium, color = Ink)
            }
            Text(
                mission.area.affirmation,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            BigButton(buttonText, onBack)
            onKeepResting?.let { SmallTextButton("Keep resting", it) }
        }
        Confetti(Modifier.fillMaxSize())
    }
}

/** Little paper pieces in the petal colors falling once from the top. */
@Composable
fun Confetti(modifier: Modifier = Modifier, pieces: Int = 70) {
    val colors = CareArea.entries.map { it.petal } + Color(0xFFEA6944) + Color(0xFF7BD8B8)
    val parts = remember {
        List(pieces) {
            floatArrayOf(Random.nextFloat(), Random.nextFloat() * 0.5f, 0.6f + Random.nextFloat() * 0.8f, Random.nextFloat() * 360f, Random.nextFloat())
        }
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2600, easing = LinearEasing)) }
    if (t.value >= 1f) return
    Canvas(modifier) {
        parts.forEachIndexed { i, (x, delay, speed, angle, sway) ->
            val p = ((t.value - delay * 0.4f) * speed).coerceAtLeast(0f)
            if (p <= 0f) return@forEachIndexed
            val px = size.width * x + kotlin.math.sin((p * 6 + sway * 6).toDouble()).toFloat() * 24f
            val py = -20f + p * (size.height + 40f)
            rotate(angle + p * 540f, pivot = Offset(px, py)) {
                drawRect(colors[i % colors.size].copy(alpha = 1f - t.value * 0.5f), topLeft = Offset(px - 6f, py - 4f), size = Size(12f, 8f))
            }
        }
    }
}
