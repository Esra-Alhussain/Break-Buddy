package com.example.breakbuddy.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.example.breakbuddy.ai.MochiEvent
import com.example.breakbuddy.ui.components.JustRest
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.ai.MochiTalk
import com.example.breakbuddy.ai.MochiVoice
import androidx.compose.foundation.layout.offset
import com.example.breakbuddy.session.Energy
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.timer.Quest
import com.example.breakbuddy.ui.components.BreakIdea
import com.example.breakbuddy.ui.components.BreakIdeaCards
import com.example.breakbuddy.ui.theme.MintSoft

/**
 * Break screen (mint): quest card, mint ring countdown around a sleeping Mochi, "Flip your phone to start".
 * Mochi slowly wakes up and the battery fills as the break goes on.
 */
@Composable
fun BreakScreen(
    session: Session,
    state: SessionState.Break,
    now: Long,
    ideas: List<BreakIdea>,
    quest: Quest?,
    questLocked: Boolean,
    questLoading: Boolean,
    doneToday: Map<String, Int>,
    onNewQuest: () -> Unit,
    picks: Set<String>,
    onTogglePick: (String) -> Unit,
    onSkip: () -> Unit,
    onEditIdeas: () -> Unit,
    voiceOn: Boolean = false,
    onToggleVoice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pickScope = rememberCoroutineScope()
    // Mochi announces the break first ("Break time! Pick what you'd like to do"), then the cards open.
    var waited by remember(state.afterFocus) { mutableStateOf(false) }
    LaunchedEffect(state.afterFocus) { delay(6_000); waited = true } // safety if Mochi stays quiet
    val announced = waited || picks.isNotEmpty() ||
        MochiTalk.bubbleEvent == MochiEvent.BreakStart || MochiTalk.bubbleEvent == MochiEvent.IdeaPicked
    val timer = state.timer
    val started = timer.isRunning || timer.accumulatedMs > 0
    val progress = timer.elapsed(now).toFloat() / timer.durationMs
    val refill = Energy.afterBreak(state.afterFocus, session.plan.longEvery)
    val breakLabel = session.plan.breakAfter(state.afterFocus)?.label() ?: "Break"

    // No quest yet for this break → pick one from the user's ideas.
    LaunchedEffect(state.afterFocus, quest == null) { if (quest == null) onNewQuest() }

    // A new break always opens at the top.
    val scroll = rememberScrollState()
    LaunchedEffect(state.afterFocus) { scroll.scrollTo(0) }

    Column(modifier.fillMaxSize().background(MintSoft).padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(top = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Break time!", style = MaterialTheme.typography.headlineLarge)
                Text(breakLabel, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            QuestCard(
                quest = quest,
                icon = ideas.find { it.id == quest?.ideaId }?.icon ?: Icons.Filled.Eco,
                locked = questLocked,
                loading = questLoading,
                onNewQuest = onNewQuest,
                onPickMyOwn = { pickScope.launch { scroll.animateScrollTo(scroll.maxValue) } } // jump to the cards
            )

            // Bubble between the quest card and the ring (never on top of Mochi).
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MochiBubbleSlot(voiceOn, onToggleVoice)
            FocusRing(
                remaining = 1f - progress,
                energy = refill * progress, // battery fills up during the break
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ringSize = 228.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MochiFrame(
                        sleepiness = 1f - progress * refill / 100f, size = 108.dp,
                        talking = MochiVoice.speaking, mouth = MochiVoice::mouthOpen
                    )
                    Text(
                        when {
                            timer.isRunning -> "Resting… lift to pause"
                            started -> "Paused · flip to continue"
                            else -> "Flip your phone to start"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(formatClock(timer.remaining(now)), style = MaterialTheme.typography.displayMedium, modifier = Modifier.debugSkipToEnd())
                }
            }
            }

            // What you do on this break: tap to mark done (several allowed), tap again to un-mark.
            BreakIdeaCards(
                ideas = ideas + JustRest,
                title = "What will you do? 🍃",
                helper = when {
                    !announced -> "Mochi is getting your break ready…"
                    picks.isEmpty() -> "Tap what you do. Pick as many as you like."
                    else -> "✓ ${picks.size} done. Every bit counts!"
                },
                pickable = announced,
                pickedIds = picks,
                onToggle = onTogglePick,
                onEdit = onEditIdeas,
                doneToday = doneToday,
                lockedMessage = "One moment, Mochi is announcing your break"
            )
        }
        Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
            SmallTextButton("Skip", onSkip)
        }
    }
}

@Composable
private fun QuestCard(
    quest: Quest?,
    icon: ImageVector,
    locked: Boolean,
    loading: Boolean,
    onNewQuest: () -> Unit,
    onPickMyOwn: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (quest?.picked == true) "Your pick" else "Your quest",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            // Where the quest came from: "AI: on device" / "AI: cloud" / "Built-in idea"
            if (!loading && quest?.source != null) SourceChip(quest.source)
        }
        // A new quest (or your pick) slides in smoothly.
        AnimatedContent(
            targetState = (if (loading || quest == null) null else quest.text) to icon,
            transitionSpec = {
                (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 3 }) togetherWith fadeOut(tween(200)) using
                    SizeTransform(clip = false)
            },
            label = "quest"
        ) { (text, shownIcon) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text ?: "Mochi is thinking…",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.size(40.dp).clip(CircleShape).background(MintSoft), contentAlignment = Alignment.Center) {
                    Icon(shownIcon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
                }
            }
        }
        if (quest?.picked == true) {
            Text(
                "✓ Your pick. Enjoy!",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
        } else if (locked) {
            Text(
                "🔒 Locked in. Enjoy!",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallTextButton("🔄 New quest") { if (!loading) onNewQuest() }
                Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                SmallTextButton("Pick my own", onPickMyOwn)
            }
        }
    }
}

/** Small chip showing where the AI ran (hackathon requirement). */
@Composable
private fun SourceChip(source: AiSource) {
    val text = when (source) {
        AiSource.OnDevice -> "AI: on device"
        AiSource.Cloud -> "AI: cloud"
        AiSource.BuiltIn -> "Built-in idea"
    }
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .clip(CircleShape)
            .background(MintSoft)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** "Mochi is recharged! ⚡" with the quest's "Done ✓" and a small celebration. No auto-start. */
@Composable
fun BreakFinishedScreen(
    quest: Quest?,
    didOnBreak: List<BreakIdea> = emptyList(),
    questDone: Boolean,
    doneCount: Int,
    onDone: () -> Unit,
    onStartNext: () -> Unit,
    voiceOn: Boolean = false,
    onToggleVoice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MochiBubbleSlot(voiceOn, onToggleVoice)
            Box {
                MochiAlive(sleepiness = 0f, size = 200.dp) // hops when the break ends
                BatteryIcon(100f, Modifier.align(Alignment.TopEnd))
            }
            Text("Mochi is recharged! ⚡", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Text(
                "Ready for the next focus?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (didOnBreak.isNotEmpty()) DidOnBreakCard(didOnBreak)
            else if (quest != null) DoneCard(quest, questDone, doneCount, onDone)
        }
        Box(Modifier.padding(vertical = 16.dp)) { BigButton("Start next focus", onStartNext) }
    }
}

/** "You did: …" with the activities marked during the break, and a small celebration. */
@Composable
private fun DidOnBreakCard(ideas: List<BreakIdea>) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow)) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MintSoft).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("🎉 🍃 ⭐", fontSize = 32.sp, modifier = Modifier.scale(pop.value))
        Text("On this break you did:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        ideas.forEach { idea ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(idea.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(idea.name, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun DoneCard(quest: Quest, done: Boolean, doneCount: Int, onDone: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val pop = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(done) {
        if (done && pop.value == 0f) pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MintSoft)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(quest.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (!done) {
            OutlinedButton(onClick = onDone, shape = CircleShape) {
                Text("Done ✓", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
        } else {
            // Small celebration: bouncy emoji + a kind line
            Text("🎉 🍃 ⭐", fontSize = 32.sp, modifier = Modifier.scale(pop.value))
            Text(
                if (quest.ideaId != null && doneCount > 0) "Nice! Done today ×$doneCount" else "Nice! Mochi loved that.",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
