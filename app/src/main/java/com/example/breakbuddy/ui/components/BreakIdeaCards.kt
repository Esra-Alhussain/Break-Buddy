package com.example.breakbuddy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.ui.theme.MintSoft
import kotlinx.coroutines.delay

/** One break idea. [id] is the chip name or "custom:<typed text>". [example] is kept for quests later. */
data class BreakIdea(val id: String, val name: String, val icon: ImageVector, val example: String)

/** A short example of each built-in idea (gentle, off-screen, no medical claims). */
private val Recharge.example: String
    get() = when (this) {
        Recharge.Move -> "Stretch your arms and roll your shoulders"
        Recharge.FreshAir -> "Step outside or open a window"
        Recharge.Snack -> "Drink a glass of water or grab a snack"
        Recharge.Calm -> "Take 5 slow, deep breaths"
        Recharge.Tidy -> "Clear one small spot on your desk"
        Recharge.Family -> "Say hi to someone at home"
        Recharge.Pet -> "Give your pet a little cuddle"
    }

/** The user's break ideas: the recharge chips they turned on + their own added items. */
fun breakIdeasFrom(settings: UserSettings): List<BreakIdea> =
    Recharge.entries.filter { it in settings.recharge }.map { BreakIdea(it.name, it.label, it.icon, it.example) } +
        settings.customRecharge.filter { it in settings.customRechargeOn }
            .map { BreakIdea("custom:$it", it, Icons.Filled.Eco, "Your own idea") }

/**
 * "Your next break 🍃" section: title + Edit link, a helper line, and a swipeable row of compact cards.
 * Reused in two places:
 * - Home (Ready / Focus): [pickable] = false → cards are soft with a small 🔒; tapping one shows [lockedMessage].
 * - Break screen (step 7): [pickable] = true → tap a card to pick it (✓, it becomes the quest);
 *   the others lock until you tap your pick again or the next break starts.
 * [pickedId] the picked idea (or null). [onPick] gets the tapped id (or null when the pick is tapped again).
 */
@Composable
fun BreakIdeaCards(
    ideas: List<BreakIdea>,
    helper: String,
    pickable: Boolean,
    pickedId: String?,
    onPick: (String?) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    doneToday: Map<String, Int> = emptyMap(),
    title: String = "Your next break 🍃",
    lockedMessage: String = "Available when your break starts"
) {
    var hint by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "Edit ✏️",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(helper, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (ideas.isEmpty()) {
            Text(
                "No break ideas yet. Tap Edit to add some.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ideas, key = { it.id }) { idea ->
                val isPicked = idea.id == pickedId
                // Locked = can't be picked: not break time yet, or another idea is already picked.
                val locked = !pickable || (pickedId != null && !isPicked)
                IdeaCard(idea, isPicked, locked, doneToday[idea.id] ?: 0) {
                    when {
                        !pickable -> hint = lockedMessage
                        locked -> hint = "Tap your pick again to change it"
                        else -> onPick(if (isPicked) null else idea.id)
                    }
                }
            }
        }

        // Small dark message after tapping a locked card; disappears after 2 seconds.
        hint?.let { text ->
            LaunchedEffect(text) { delay(2000); hint = null }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/** Compact card: icon + name. Picked = mint with ✓. Locked = soft (faded) with a small 🔒. */
@Composable
private fun IdeaCard(idea: BreakIdea, isPicked: Boolean, locked: Boolean, doneCount: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .padding(vertical = 4.dp) // room for the shadow
            .width(96.dp)
            .shadow(if (locked) 0.dp else 2.dp, shape)
            .clip(shape)
            .background(
                if (isPicked) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLowest
            )
            .then(if (isPicked) Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, shape) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp).alpha(if (locked) 0.5f else 1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(MintSoft), contentAlignment = Alignment.Center) {
                Icon(idea.icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
            Text(
                idea.name,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2, // all cards the same height
                overflow = TextOverflow.Ellipsis
            )
            // Always takes one line, so cards stay the same height
            Text(
                if (doneCount > 0) "done today ×$doneCount" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1
            )
        }
        when {
            isPicked -> Icon(
                Icons.Filled.CheckCircle, "Picked", tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
            )
            locked -> Icon(
                Icons.Outlined.Lock, "Locked", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(14.dp)
            )
        }
    }
}
