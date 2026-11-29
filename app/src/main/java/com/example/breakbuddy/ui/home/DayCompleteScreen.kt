package com.example.breakbuddy.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.ui.theme.MintSoft

/**
 * "Day complete!": happy, sparkly Mochi with its bubble, today's summary
 * ("4h focused · 9 breaks · all bamboo eaten 🎋"), the full bamboo track, a kind message
 * and "See my week" (opens Stats).
 */
@Composable
fun DayCompleteScreen(
    session: Session,
    breaksToday: Int,
    voiceOn: Boolean,
    onToggleVoice: () -> Unit,
    onSeeWeek: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = session.plan
    val allEaten = session.breaksTaken >= plan.breaks.size
    val summary = buildString {
        append(focusedText(session.focusedMsDone))
        append(" focused · ")
        append(if (breaksToday == 1) "1 break" else "$breaksToday breaks")
        append(" · ")
        append(if (allEaten) "all bamboo eaten 🎋" else "${session.breaksTaken} of ${plan.breaks.size} leaves eaten 🍃")
    }
    // The title pops in once.
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }

    Column(Modifier.then(modifier).fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("🎉", fontSize = 40.sp, modifier = Modifier.scale(pop.value))
            Text(
                "Day complete!",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.scale(pop.value)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MochiBubbleSlot(voiceOn, onToggleVoice)
                MochiAlive(sleepiness = 0f, size = 190.dp, sparkles = true)
            }
            Text(
                summary,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            BambooTrack(plan, List(plan.focusBlocks.size) { 1f }, upcomingBlock = plan.focusBlocks.size + 1, showMarker = false, skipped = session.skippedBreaks)
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MintSoft).padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "You worked hard today. Time to rest and enjoy your evening!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center
                )
            }
        }
        Box(Modifier.padding(vertical = 16.dp)) { BigButton("See my week", onSeeWeek) }
    }
}

/** "4h", "3h 20m" or "45m". */
private fun focusedText(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}m"
    }
}
