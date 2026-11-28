package com.example.breakbuddy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.ui.theme.MintSoft

/** One break idea as shown in the sheet. [id] is the chip name or the typed text. */
data class BreakIdea(val id: String, val name: String, val icon: ImageVector, val example: String)

/** A short example of what each built-in idea could look like (gentle, off-screen, no medical claims). */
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
 * Bottom sheet listing the user's break ideas, each with a switch. Reused in two places:
 * - Home (Ready / Focus): [pickable] = false → all switches off and disabled, with a 🔒 note.
 * - Break screen (step 7): [pickable] = true → turn one on; while one is on, the others are locked.
 *
 * [pickedId] the idea that is on (or null). [onPick] gets the tapped id (or null when turned off).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakIdeasSheet(
    ideas: List<BreakIdea>,
    pickable: Boolean,
    pickedId: String?,
    onPick: (String?) -> Unit,
    onEditIdeas: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Your break ideas", style = MaterialTheme.typography.headlineMedium)
            if (!pickable) {
                Text(
                    "🔒 You can pick one when your break starts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ideas.isEmpty()) {
                Text(
                    "No ideas yet. Add some in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ideas.forEach { idea ->
                val isOn = idea.id == pickedId
                // Locked = can't be switched: not break time yet, or another idea is already on.
                val enabled = pickable && (pickedId == null || isOn)
                IdeaRow(idea, isOn, enabled) { on -> onPick(if (on) idea.id else null) }
            }
            TextButton(onClick = onEditIdeas, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Edit ideas", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun IdeaRow(idea: BreakIdea, isOn: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .alpha(if (enabled || isOn) 1f else 0.6f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MintSoft), contentAlignment = Alignment.Center) {
            Icon(idea.icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(idea.name, style = MaterialTheme.typography.titleMedium)
            Text(
                idea.example,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
        }
        Switch(
            checked = isOn,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.secondary,
                checkedThumbColor = MaterialTheme.colorScheme.onSecondary
            )
        )
    }
}
