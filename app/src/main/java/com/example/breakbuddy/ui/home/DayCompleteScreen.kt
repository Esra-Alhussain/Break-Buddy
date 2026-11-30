package com.example.breakbuddy.ui.home

import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.ui.components.CareWheel
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.components.softColor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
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
    careToday: Map<CareArea, Int> = emptyMap(),
    activeAreas: Set<CareArea> = CareArea.entries.toSet(),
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
                "What a balanced day!",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.scale(pop.value)
            )
            Text(
                "You did your work and still cared for what matters.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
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
            // Today's Care Wheel, fully bloomed, with the care moments per area.
            CareWheel(fill = activeAreas.associateWith { 1f }, size = 200.dp, active = activeAreas)
            CareCountRow(careToday, activeAreas)
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MintSoft).padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Time to rest and enjoy your evening 🌙",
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

/** "💛 Me 3 · 🧡 My people 1 …": one soft pill per area with today's care moments. */
@Composable
fun CareCountRow(counts: Map<CareArea, Int>, areas: Set<CareArea> = CareArea.entries.toSet()) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        CareArea.entries.filter { it in areas }.forEach { a ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(a.softColor).padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(a.icon, null, tint = Color(0xFF1D1B17), modifier = Modifier.size(18.dp))
                Text("${counts[a] ?: 0}", style = MaterialTheme.typography.titleMedium)
                Text(a.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
