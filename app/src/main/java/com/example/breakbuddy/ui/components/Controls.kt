package com.example.breakbuddy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.FocusType
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings

// Icons for each chip, matching the design.
val FocusType.icon: ImageVector
    get() = when (this) {
        FocusType.Work -> Icons.Outlined.Work
        FocusType.Study -> Icons.AutoMirrored.Outlined.MenuBook
        FocusType.Coding -> Icons.Outlined.Code
        FocusType.Creative -> Icons.Outlined.Palette
        FocusType.Other -> Icons.Outlined.AutoAwesome
    }

val Recharge.icon: ImageVector
    get() = when (this) {
        Recharge.Move -> Icons.Outlined.AccessibilityNew
        Recharge.FreshAir -> Icons.Outlined.Park
        Recharge.Snack -> Icons.Outlined.Restaurant
        Recharge.Calm -> Icons.Outlined.SelfImprovement
        Recharge.Tidy -> Icons.Outlined.CleaningServices
        Recharge.Family -> Icons.Outlined.FamilyRestroom
        Recharge.Pet -> Icons.Outlined.Pets
    }

/** A pill chip with an icon. Colors are passed in, because focus chips are orange and recharge chips are mint. */
@Composable
fun IconChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    selectedColor: Color,
    onSelectedColor: Color,
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    raised: Boolean = false // small shadow, like the onboarding chips
) {
    Row(
        modifier = Modifier
            .then(if (raised) Modifier.shadow(1.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (selected) selectedColor else unselectedColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val color = if (selected) onSelectedColor else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** Icon for recharge items the user typed in themselves. */
val CustomRechargeIcon: ImageVector = Icons.Outlined.Star

/**
 * One-line text box, max 40 characters, with a small "12/40" counter.
 * It keeps its own text while you type (so the cursor never jumps) and reports each change.
 */
@Composable
fun ShortTextField(
    initial: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {}
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(UserSettings.MAX_CUSTOM_LENGTH)
            onValueChange(text)
        },
        placeholder = { Text(placeholder) },
        supportingText = { Text("${text.length}/${UserSettings.MAX_CUSTOM_LENGTH}") },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * "+ Add your own" chip. Tapping it shows a short text box with an "Add" button;
 * the typed item is handed to [onAdd] (which adds it as a selected chip).
 */
@Composable
fun AddOwnChip(onAdd: (String) -> Unit, unselectedColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open) {
        IconChip(
            label = "Add your own",
            icon = Icons.Filled.Add,
            selected = false,
            onClick = { open = true },
            selectedColor = unselectedColor,
            onSelectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedColor = unselectedColor
        )
    } else {
        var draft by rememberSaveable { mutableStateOf("") }
        fun add() {
            if (draft.isNotBlank()) onAdd(draft)
            open = false
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ShortTextField(
                initial = "",
                placeholder = "e.g. Play guitar",
                onValueChange = { draft = it },
                onDone = { add() },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { add() }) { Text("Add") }
        }
    }
}

/** A row of small pills where you pick one value, e.g. "25 min | 45 min". */
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

/** "−  4 hrs  +" control for the daily goal. */
@Composable
fun HoursStepper(
    hours: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    textStyle: TextStyle,
    buttonSize: Dp,
    spacing: Dp
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        RoundIconButton(Icons.Filled.Remove, "Decrease daily goal", buttonSize, enabled = hours > range.first) {
            onChange(hours - 1)
        }
        Text(
            text = if (hours == 1) "1 hr" else "$hours hrs",
            style = textStyle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 56.dp)
        )
        RoundIconButton(Icons.Filled.Add, "Increase daily goal", buttonSize, enabled = hours < range.last) {
            onChange(hours + 1)
        }
    }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(size / 2)
        )
    }
}
