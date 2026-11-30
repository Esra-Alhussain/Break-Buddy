package com.example.breakbuddy.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.Mission
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.BreakSegment
import com.example.breakbuddy.session.CarePlan
import com.example.breakbuddy.session.FocusSegment
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.ui.components.CareWheel
import com.example.breakbuddy.ui.components.careIcon
import com.example.breakbuddy.ui.components.petal
import com.example.breakbuddy.ui.components.softColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import kotlin.math.abs

private val Ink = Color(0xFF1D1B17)
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

/** Everything Home needs about today's Care Wheel plan. */
data class CareUi(
    val plan: CarePlan? = null,
    val missions: List<Mission> = emptyList(), // every mission the plan can point to
    val planning: Boolean = false,
    val onMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    val onSwap: () -> Unit = {},
    val onDone: () -> Unit = {},
    val celebrating: Int? = null, // break whose mission was just done (celebration on screen)
    val onBackToFocus: () -> Unit = {},
    val onKeepResting: (() -> Unit)? = null,
    val todayCounts: Map<CareArea, Int> = emptyMap() // care moments done today, per area (from the log)
) {
    fun missionAt(afterFocus: Int): Mission? = plan?.missionAt(afterFocus, missions)

    /** Petal fill: done missions ÷ planned missions in that area. */
    fun wheelFill(without: Int? = null): Map<CareArea, Float> = CareArea.entries.associateWith { a ->
        val p = plan?.let { if (without != null) it.copy(done = it.done - without) else it }
        val planned = p?.plannedCount(a, missions) ?: 0
        if (planned == 0) 0f else (p?.doneCount(a, missions) ?: 0).toFloat() / planned
    }

    val activeAreas: Set<CareArea>
        get() = plan?.slots?.values?.mapNotNull { id -> missions.find { it.id == id }?.area }?.toSet().orEmpty() + CareArea.Me
}

/**
 * "Today" (Home, Ready state): greeting + today's Care Wheel with Mochi, the summary
 * "4h focus · 9 breaks · 2 long", a timeline of focus bars and break cards in petal colors
 * (drag ≡ to reorder, the next break glows, done ✓), and "Start focus".
 */
@Composable
fun TodayScreen(
    session: Session,
    now: Long,
    care: CareUi,
    voiceOn: Boolean,
    onToggleVoice: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = session.plan
    val next = session.nextBlock
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: greeting on the left, the small Care Wheel with Mochi on the right
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greetingText(), style = MaterialTheme.typography.headlineMedium)
                    Text("Here's your day!", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    val long = plan.breaks.count { it.kind == BreakKind.Long }
                    Text(
                        "${hoursText(plan.goalMinutes)} focus · ${plan.breaks.size} breaks · $long long",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                CareWheel(fill = care.wheelFill(), size = 112.dp, active = care.activeAreas)
            }
            MochiBubbleSlot(voiceOn, onToggleVoice, Modifier.fillMaxWidth())

            when {
                care.planning -> Row(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Mochi is planning your day…", style = MaterialTheme.typography.bodyLarge)
                }
                else -> {
                    care.plan?.source?.let { s -> AiSource.entries.find { it.name == s } }?.let {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { SourceChip(it) }
                    }
                    Timeline(session, now, care)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)) {
            BigButton(if (next == 1) "Start focus" else "Start focus · round $next", onStartFocus)
        }
    }
}

/**
 * Focus bars and break cards in time order. Times start now (or from when the day began).
 * Future breaks can be dragged by their ≡ handle to swap their missions around.
 */
@Composable
private fun Timeline(session: Session, now: Long, care: CareUi) {
    val plan = session.plan
    val next = session.nextBlock
    val nextBreak = plan.breaks.firstOrNull { it.afterFocus >= next && care.plan?.done?.contains(it.afterFocus) != true }
    val movable = plan.breaks.filter { it.afterFocus >= next && care.plan?.done?.contains(it.afterFocus) != true }.map { it.afterFocus }

    // Drag state: which break is dragged and how far; where each break card sits (to find the drop spot).
    var dragging by remember { mutableIntStateOf(-1) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val cardY = remember { mutableStateMapOf<Int, Float>() }

    // Clock times: the remaining blocks start now; finished ones are shown just before.
    var t = now - plan.segments.takeWhile { !(it is FocusSegment && it.index == next) }.sumOf { it.minutes } * 60_000L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plan.segments.forEach { seg ->
            val start = t
            t += seg.minutes * 60_000L
            when (seg) {
                is FocusSegment -> FocusBar(clock(start), seg.minutes, done = seg.index < next)
                is BreakSegment -> {
                    val b = seg.afterFocus
                    val mission = care.missionAt(b)
                    val isDragged = dragging == b
                    BreakCard(
                        mission = mission,
                        time = "${clock(start)} · ${seg.minutes} min" + when {
                            seg == nextBreak -> " · Next"
                            seg.kind == BreakKind.Long -> " · Long break"
                            else -> ""
                        },
                        done = care.plan?.done?.contains(b) == true,
                        glowing = seg == nextBreak,
                        draggable = b in movable && mission != null,
                        modifier = Modifier
                            .onGloballyPositioned { cardY[b] = it.boundsInParent().center.y }
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragged) dragY else 0f },
                        handle = Modifier.pointerInput(b) {
                            detectVerticalDragGestures(
                                onDragStart = { dragging = b; dragY = 0f },
                                onVerticalDrag = { change, amount -> change.consume(); dragY += amount },
                                onDragEnd = {
                                    val from = dragging
                                    val y = (cardY[from] ?: 0f) + dragY
                                    val to = movable.minByOrNull { abs((cardY[it] ?: 0f) - y) } ?: from
                                    if (to != from) care.onMove(from, to)
                                    dragging = -1; dragY = 0f
                                },
                                onDragCancel = { dragging = -1; dragY = 0f }
                            )
                        }
                    )
                }
            }
        }
    }
}

/** "09:30  ━━━━━━  25m": orange when done, pale when still to come. */
@Composable
private fun FocusBar(time: String, minutes: Int, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(time, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
        Box(
            Modifier.weight(1f).height(10.dp).clip(CircleShape)
                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
        )
        Text("${minutes}m", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
    }
}

/** A break card in its petal color: icon, mission name, time. Next = soft glow; done = ✓; future = ≡ handle. */
@Composable
fun BreakCard(
    mission: Mission?,
    time: String,
    done: Boolean,
    glowing: Boolean,
    draggable: Boolean,
    modifier: Modifier = Modifier,
    handle: Modifier = Modifier
) {
    val area = mission?.area ?: CareArea.Me
    val shape = RoundedCornerShape(20.dp)
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "glow"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (glowing) Modifier.shadow((10 * glow).dp, shape, ambientColor = area.petal, spotColor = area.petal) else Modifier.shadow(1.dp, shape))
            .clip(shape)
            .background(area.softColor)
            .then(if (glowing) Modifier.border(2.dp, area.petal, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(area.petal), contentAlignment = Alignment.Center) {
            Icon(careIcon(mission?.icon ?: "heart"), null, tint = Ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(mission?.name ?: "Free break", style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f))
        }
        when {
            done -> Box(Modifier.size(28.dp).clip(CircleShape).background(area.petal), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, "Done", tint = Ink, modifier = Modifier.size(18.dp))
            }
            draggable -> Icon(
                Icons.Filled.DragIndicator, "Drag to reorder",
                tint = Ink.copy(alpha = 0.6f),
                modifier = handle.size(40.dp).padding(8.dp)
            )
        }
    }
}

/** Compact card under the focus ring: "Next: 🐾 Feed the cat · in 12 min". */
@Composable
fun NextMissionCard(mission: Mission?, minutesLeft: Int, isLastRound: Boolean) {
    val area = mission?.area ?: CareArea.Me
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isLastRound) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f) else area.softColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isLastRound) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(area.petal), contentAlignment = Alignment.Center) {
                Icon(careIcon(mission?.icon ?: "heart"), null, tint = Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            if (isLastRound) "Next: Day complete in $minutesLeft min 🎋"
            else "Next: ${mission?.name ?: "a break"} · in $minutesLeft min",
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun clock(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(clockFormat)

private fun hoursText(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes / 60}h ${minutes % 60}m"

private fun greetingText(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning!"
    in 12..17 -> "Good afternoon!"
    else -> "Good evening!"
}

