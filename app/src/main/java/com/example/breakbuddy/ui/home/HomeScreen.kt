package com.example.breakbuddy.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.ai.MochiVoice
import com.example.breakbuddy.ui.components.ideaFor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import com.example.breakbuddy.ai.MochiTalk
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.delay
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.ui.components.BreakIdeaCards
import com.example.breakbuddy.ui.components.breakIdeasFrom
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.timer.Quest
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.MintSoft
import java.util.Calendar

private const val MINUTE_MS = 60_000L

/** Everything the Break screens need about the quest (kept together so HomeScreen stays readable). */
data class BreakQuestUi(
    val quest: Quest? = null,
    val locked: Boolean = false,
    val loading: Boolean = false, // AI is writing a quest
    val done: Boolean = false,
    val doneToday: Map<String, Int> = emptyMap(),
    val onNewQuest: () -> Unit = {},
    val picks: Set<String> = emptySet(), // marked during this break
    val lastPicks: Set<String> = emptySet(), // marked during the break that just ended
    val onTogglePick: (String) -> Unit = {},
    val onDone: () -> Unit = {}
)

/**
 * Home tab. Shows whatever state the [session] is in at time [now].
 * Buttons only report taps; BreakBuddyApp changes the session.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    session: Session,
    now: Long,
    settings: UserSettings,
    onStartFocus: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onResetTimer: () -> Unit,
    onEndFocus: () -> Unit,
    onSkipBreak: () -> Unit,
    onEditBreakIdeas: () -> Unit,
    quest: BreakQuestUi = BreakQuestUi(),
    onToggleVoice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ideas = breakIdeasFrom(settings)
    // The screens never scroll by themselves (Android can "focus" a card and jump to it).
    CompositionLocalProvider(LocalBringIntoViewSpec provides NoAutoScroll) {
    when (val state = session.state) {
        SessionState.Ready, is SessionState.Focus -> RingHome(
            session, now, settings, quest.doneToday, onStartFocus, onPause, onResume, onResetTimer, onEndFocus,
            onEditBreakIdeas, onToggleVoice, modifier
        )
        is SessionState.Break -> BreakScreen(
            session, state, now, ideas, quest.quest, quest.locked, quest.loading, quest.doneToday,
            quest.onNewQuest, quest.picks, quest.onTogglePick, onSkipBreak, onEditBreakIdeas,
            voiceOn = settings.mochiVoice, onToggleVoice = onToggleVoice, modifier = modifier
        )
        is SessionState.BreakFinished -> BreakFinishedScreen(
            quest = quest.quest,
            didOnBreak = quest.lastPicks.map { ideaFor(it) },
            questDone = quest.done,
            doneCount = quest.quest?.ideaId?.let { quest.doneToday[it] } ?: 0,
            onDone = quest.onDone,
            onStartNext = onStartFocus,
            voiceOn = settings.mochiVoice,
            onToggleVoice = onToggleVoice,
            modifier = modifier
        )
        // TEMPORARY placeholder until step 10.
        SessionState.DayComplete -> PlaceholderLayout(modifier, null, {}) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MochiBubbleSlot(settings.mochiVoice, onToggleVoice)
                MochiAlive(sleepiness = 0f, size = 180.dp, sparkles = true)
            }
            Placeholder("Day complete 🎋", "The full screen comes in step 10.")
        }
    }
    }
}

/** Turns off automatic "scroll to show the focused item"; only your finger scrolls. */
@OptIn(ExperimentalFoundationApi::class)
private val NoAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * Ready and Focus share this exact layout, so tapping "Start focus" only starts the ring:
 * nothing jumps. Ready = full ring standing still, Focus = ring shrinking.
 */
@Composable
private fun RingHome(
    session: Session,
    now: Long,
    settings: UserSettings,
    doneToday: Map<String, Int>,
    onStartFocus: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onResetTimer: () -> Unit,
    onEndFocus: () -> Unit,
    onEditBreakIdeas: () -> Unit,
    onToggleVoice: () -> Unit,
    modifier: Modifier
) {
    val plan = session.plan
    val focus = session.state as? SessionState.Focus
    val block = focus?.block ?: session.nextBlock
    val running = focus?.timer?.isRunning == true
    val energy = session.energyAt(now)
    val remainingMs = focus?.timer?.remaining(now) ?: (plan.focusBlock(block).minutes * MINUTE_MS)
    val ringLeft = focus?.let { remainingMs.toFloat() / it.timer.durationMs } ?: 1f
    val nextBreak = plan.breakAfter(block)

    // Start / Pause / Resume / next round: always show the top (header, bubble, ring).
    val scroll = rememberScrollState()
    LaunchedEffect(focus == null, running, block) { scroll.animateScrollTo(0) }
    var askEnd by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            // bottom padding = breathing room above the big button
            modifier = Modifier.weight(1f).verticalScroll(scroll).padding(top = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: always 2 single lines, so the ring never moves
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OneLine(
                    if (focus == null) greeting() else "Focus round $block of ${plan.focusBlocks.size}",
                    MaterialTheme.typography.headlineMedium
                )
                OneLine(
                    when {
                        focus == null -> "Ready to focus?"
                        running -> "Mochi's energy is draining…"
                        else -> "Paused. Mochi is waiting for you."
                    },
                    MaterialTheme.typography.bodyLarge,
                    muted = true
                )
            }

            // Bubble above the ring (never on top of Mochi), then the ring right under it.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MochiBubbleSlot(settings.mochiVoice, onToggleVoice)
            FocusRing(remaining = ringLeft, energy = energy) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Not played: the frame follows the energy (100 = awake, 0 = asleep).
                    MochiAlive(
                        sleepiness = 1f - energy / 100f, size = 150.dp,
                        slumped = focus != null && !running, // paused
                        sparkles = session.focusedMs(now) >= plan.goalMinutes * MINUTE_MS * 85 / 100 // near the goal
                    )
                    Text(formatClock(remainingMs), style = MaterialTheme.typography.displayMedium, modifier = Modifier.debugSkipToEnd())
                }
            }
            }

            BambooTrack(plan, session.blockFill(now), upcomingBlock = block, showMarker = focus != null, hopping = running)

            // What's next, updated live as the minutes go by
            val minsLeft = ((remainingMs + MINUTE_MS - 1) / MINUTE_MS).toInt()
            ComingUpCard(
                if (nextBreak == null) "Next: Day complete in $minsLeft min 🎋"
                else "Next: ${nextBreak.label()} in $minsLeft min 🍃"
            )

            val doneMs = session.focusedMs(now)
            Text(
                if (doneMs == 0L) "Today's goal: ${formatHours(plan.goalMinutes)}"
                else "${formatDuration(doneMs)} of ${formatHours(plan.goalMinutes)} today",
                style = MaterialTheme.typography.titleMedium
            )
            // Look-only in Ready / Focus; picking happens on the Break screen (step 7).
            BreakIdeaCards(
                ideas = breakIdeasFrom(settings),
                helper = if (nextBreak == null) "Last round · your day is done in ${formatClock(remainingMs)}"
                else "Pick one when your timer ends · unlocks in ${formatClock(remainingMs)}",
                pickable = false,
                pickedIds = emptySet(),
                onToggle = {},
                onEdit = onEditBreakIdeas,
                doneToday = doneToday
            )
        }

        // Bottom buttons
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BigButton(
                text = when {
                    focus == null -> "Start focus"
                    running -> "Pause"
                    else -> "Resume"
                },
                onClick = when {
                    focus == null -> onStartFocus
                    running -> onPause
                    else -> onResume
                }
            )
            if (focus != null) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (!running) {
                        SmallTextButton("Reset timer", onResetTimer)
                        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SmallTextButton("End session") { askEnd = true }
                }
            }
        }
    }


    if (askEnd) {
        AlertDialog(
            onDismissRequest = { askEnd = false },
            title = { Text("End this focus?") },
            text = { Text("Your progress is saved.") },
            confirmButton = { TextButton(onClick = { askEnd = false; onEndFocus() }) { Text("End") } },
            dismissButton = { TextButton(onClick = { askEnd = false }) { Text("Keep going") } }
        )
    }
}

/** How full each focus block is (0..1), for the bamboo track. */
private fun Session.blockFill(now: Long): List<Float> {
    val count = plan.focusBlocks.size
    return when (val s = state) {
        is SessionState.Focus -> List(count) { i ->
            when {
                i + 1 < s.block -> 1f
                i + 1 == s.block -> s.timer.elapsed(now).toFloat() / s.timer.durationMs
                else -> 0f
            }
        }
        SessionState.Ready -> List(count) { i -> if (i + 1 < nextBlock) 1f else 0f }
        is SessionState.Break -> List(count) { i -> if (i + 1 <= s.afterFocus) 1f else 0f }
        is SessionState.BreakFinished -> List(count) { i -> if (i + 1 < s.nextBlock) 1f else 0f }
        SessionState.DayComplete -> List(count) { 1f }
    }
}

// ---------- small pieces ----------

@Composable
private fun OneLine(text: String, style: androidx.compose.ui.text.TextStyle, muted: Boolean = false) {
    Text(
        text,
        style = style,
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ComingUpCard(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MintSoft.copy(alpha = 0.7f))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
internal fun BigButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
internal fun SmallTextButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/** Frame for the temporary Break / Day complete stand-ins. */
@Composable
private fun PlaceholderLayout(
    modifier: Modifier,
    buttonText: String?,
    onButton: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            modifier = Modifier.weight(1f).padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content
        )
        if (buttonText != null) {
            Box(Modifier.padding(vertical = 16.dp)) { BigButton(buttonText, onButton) }
        }
    }
}

@Composable
private fun Placeholder(title: String, note: String) {
    Spacer(Modifier.height(80.dp))
    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    if (note.isNotEmpty()) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- text helpers ----------

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning!"
    in 12..17 -> "Good afternoon!"
    else -> "Good evening!"
}

/** 18:39 */
internal fun formatClock(ms: Long): String {
    val totalSec = (ms + 999) / 1000 // round up: 25:00 at the start, 00:01 at the end
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}

/** "2h 35m" or "35m" */
private fun formatDuration(ms: Long): String {
    val totalMin = ms / MINUTE_MS
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** "4h" or "4h 30m" */
private fun formatHours(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes / 60}h ${minutes % 60}m"

@Preview(showBackground = true, heightDp = 850)
@Composable
private fun HomeReadyPreview() {
    BreakBuddyTheme {
        HomeScreen(Session(DayPlan.from(UserSettings())), 0, UserSettings(), {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, heightDp = 850)
@Composable
private fun HomeFocusPreview() {
    val session = Session(DayPlan.from(UserSettings())).startFocus(0)
    BreakBuddyTheme {
        HomeScreen(session, 8 * MINUTE_MS, UserSettings(), {}, {}, {}, {}, {}, {}, {})
    }
}
