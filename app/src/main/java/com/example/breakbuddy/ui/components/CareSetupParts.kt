package com.example.breakbuddy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.ai.MochiAi
import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.CareSetup
import com.example.breakbuddy.data.CareSorter
import com.example.breakbuddy.data.Mission
import kotlinx.coroutines.launch

private val Ink = Color(0xFF1D1B17)

/** "Who do you care for today?": 4 big cards in 2 rows. Me is locked on ("You matter too"). */
@Composable
fun CareAreaCards(care: CareSetup, onChange: (CareSetup) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CareArea.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { area ->
                    val on = area in care.activeAreas
                    val shape = RoundedCornerShape(24.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 132.dp)
                            .shadow(if (on) 4.dp else 1.dp, shape)
                            .clip(shape)
                            .background(if (on) area.softColor else MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(2.dp, if (on) area.petal else Color.Transparent, shape)
                            .clickable(enabled = !area.alwaysOn) { onChange(care.toggleArea(area)) }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(area.petal),
                                contentAlignment = Alignment.Center
                            ) { Icon(area.icon, null, tint = Ink, modifier = Modifier.size(24.dp)) }
                            Spacer(Modifier.weight(1f))
                            when {
                                area.alwaysOn -> Icon(Icons.Filled.Lock, "Always on", tint = Ink.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                on -> Icon(Icons.Filled.Check, "Selected", tint = Ink, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(area.label, style = MaterialTheme.typography.titleMedium)
                        if (area.alwaysOn) {
                            Text("You matter too", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mission tiles for every chosen area (4 suggestions + your own), "Don't forget yourself 💛" if Me is empty,
 * and "＋ Add your own" (Mochi's AI sorts it into an area). [onAiSource] reports where the sorting ran.
 */
@Composable
fun CareMissionPicker(care: CareSetup, onChange: (CareSetup) -> Unit, onAiSource: (AiSource) -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CareArea.entries.filter { it in care.activeAreas }.forEach { area ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(area.petal))
                    Spacer(Modifier.width(6.dp))
                    Text(area.label, style = MaterialTheme.typography.titleMedium)
                }
                care.available.filter { it.area == area }.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            MissionTile(
                                mission = m,
                                selected = m.id in care.picked,
                                onClick = { onChange(care.toggleMission(m.id)) },
                                onRemove = if (m.custom) ({ onChange(care.removeCustom(m.id)) }) else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (care.pickedIn(CareArea.Me) == 0) {
            Text(
                "Don't forget yourself 💛",
                style = MaterialTheme.typography.labelLarge,
                color = Ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CareArea.Me.softColor)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        AddOwnMission(onAdd = { name, area -> onChange(care.addCustom(name, area)) }, onAiSource = onAiSource)
    }
}

/** One mission: name + minutes. Picked = petal color with a ✓. Own missions have a small ✕ to remove. */
@Composable
fun MissionTile(
    mission: Mission,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .heightIn(min = 64.dp)
            .shadow(1.dp, shape)
            .clip(shape)
            .background(if (selected) mission.area.petal else MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(mission.name, style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                mission.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) Ink else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) Icon(Icons.Filled.Check, "Picked", tint = Ink, modifier = Modifier.size(18.dp))
        if (onRemove != null) {
            Icon(
                Icons.Filled.Close, "Remove",
                tint = Ink.copy(alpha = 0.5f),
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onRemove).padding(6.dp)
            )
        }
    }
}

/**
 * "＋ Add your own": type anything; a chip shows where it goes ("→ My home", tap to change).
 * Tapping Add asks Mochi's AI to sort it (unless you chose the area yourself); keywords if AI fails.
 */
@Composable
private fun AddOwnMission(onAdd: (String, CareArea) -> Unit, onAiSource: (AiSource) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<CareArea?>(null) } // area tapped by the user
    var sorting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (!open) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable { open = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add your own", style = MaterialTheme.typography.labelLarge)
        }
        return
    }
    val guess = chosen ?: CareSorter.byKeywords(draft)
    fun add() {
        val text = draft.trim()
        if (text.isEmpty()) { open = false; return }
        val manual = chosen
        if (manual != null) {
            onAdd(text, manual)
            draft = ""; chosen = null; open = false
            return
        }
        sorting = true
        scope.launch {
            val (area, source) = MochiAi.sortMission(text)
            onAiSource(source)
            onAdd(text, area)
            sorting = false
            draft = ""; chosen = null; open = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ShortTextField(
            initial = draft,
            placeholder = "Type anything, Mochi will sort it",
            onValueChange = { draft = it },
            onDone = { if (!sorting) add() }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Tap the chip to pick the area yourself.
            Text(
                "→ ${guess.label}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(guess.softColor)
                    .border(1.5.dp, guess.petal, CircleShape)
                    .clickable { chosen = CareArea.entries[(guess.ordinal + 1) % CareArea.entries.size] }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Spacer(Modifier.weight(1f))
            if (sorting) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Mochi is sorting…", style = MaterialTheme.typography.bodyMedium)
            } else {
                TextButton(onClick = { open = false; draft = ""; chosen = null }) { Text("Cancel") }
                TextButton(onClick = { add() }) { Text("Add") }
            }
        }
    }
}
