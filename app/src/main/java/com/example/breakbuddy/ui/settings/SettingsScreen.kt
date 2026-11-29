package com.example.breakbuddy.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.example.breakbuddy.ui.home.MochiSaysAboutFocus
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.FocusType
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.data.addCustomRecharge
import com.example.breakbuddy.data.toggleCustomRecharge
import com.example.breakbuddy.ui.components.AddOwnChip
import com.example.breakbuddy.ui.components.CustomRechargeIcon
import com.example.breakbuddy.ui.components.HoursStepper
import com.example.breakbuddy.ui.components.IconChip
import com.example.breakbuddy.ui.components.ShortTextField
import com.example.breakbuddy.ui.components.SegmentedChoice
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.theme.BreakBuddyTheme

/**
 * The Settings tab. It only shows [settings] and reports changes through [onChange];
 * saving happens outside (in BreakBuddyApp), so this screen is easy to preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onChange: (UserSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)

        // Card 1: rhythm + daily goal
        SettingsCard {
            SettingRow("Focus length", first = true) {
                SegmentedChoice(listOf(25, 45), settings.focusMinutes, { "$it min" }) {
                    onChange(settings.copy(focusMinutes = it))
                }
            }
            SettingRow("Short break") {
                SegmentedChoice(listOf(5, 8), settings.shortBreakMinutes, { "$it min" }) {
                    onChange(settings.copy(shortBreakMinutes = it))
                }
            }
            SettingRow("Long break") {
                SegmentedChoice(listOf(15, 20), settings.longBreakMinutes, { "$it min" }) {
                    onChange(settings.copy(longBreakMinutes = it))
                }
            }
            SettingRow("Long break every") {
                SegmentedChoice(listOf(2, 3, 4), settings.longBreakEvery, { "$it" }) {
                    onChange(settings.copy(longBreakEvery = it))
                }
            }
            SettingRow("Daily goal") {
                HoursStepper(
                    hours = settings.dailyGoalHours,
                    range = UserSettings.GOAL_RANGE,
                    onChange = { onChange(settings.copy(dailyGoalHours = it)) },
                    textStyle = MaterialTheme.typography.titleMedium,
                    buttonSize = 32.dp,
                    spacing = 8.dp
                )
            }
        }

        // Card 2: focus type (one choice, orange)
        SettingsCard {
            Text("What are you focusing on?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusType.entries.forEach { type ->
                    IconChip(
                        label = type.label,
                        icon = type.icon,
                        selected = type == settings.focusType,
                        onClick = { onChange(settings.copy(focusType = type)) },
                        selectedColor = MaterialTheme.colorScheme.primary,
                        onSelectedColor = MaterialTheme.colorScheme.onPrimary,
                        unselectedColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                }
            }
            if (settings.focusType == FocusType.Other) {
                ShortTextField(
                    initial = settings.customFocus,
                    placeholder = "What is it?",
                    onValueChange = { onChange(settings.copy(customFocus = it)) }
                )
            }
            MochiSaysAboutFocus()
        }

        // Card 3: recharge (several choices, mint)
        SettingsCard {
            Text("What helps you recharge?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Recharge.entries.forEach { r ->
                    val isOn = r in settings.recharge
                    IconChip(
                        label = r.label,
                        icon = r.icon,
                        selected = isOn,
                        onClick = {
                            onChange(settings.copy(recharge = if (isOn) settings.recharge - r else settings.recharge + r))
                        },
                        selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                        onSelectedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        unselectedColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                }
                settings.customRecharge.forEach { item ->
                    IconChip(
                        label = item,
                        icon = CustomRechargeIcon,
                        selected = item in settings.customRechargeOn,
                        onClick = { onChange(settings.toggleCustomRecharge(item)) },
                        selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                        onSelectedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        unselectedColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                }
                AddOwnChip(
                    onAdd = { onChange(settings.addCustomRecharge(it)) },
                    unselectedColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            }
        }

        // Card 4: Mochi's voice (same setting as the 🔊 on Mochi's speech bubble)
        SettingsCard {
            SettingRow("Mochi's voice", first = true) {
                Switch(
                    checked = settings.mochiVoice,
                    onCheckedChange = { onChange(settings.copy(mochiVoice = it)) }
                )
            }
            Text(
                "Mochi reads its lines aloud with your phone's voice. You can also tap 🔊 on Mochi's bubble.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Two small lines at the bottom
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "Uses on-device AI when your phone supports it.",
                "Mochi's rhythm is a gentle guide, not a medical rule."
            ).forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** White rounded card with a soft warm shadow. */
@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = Color(0xFF3B0900), spotColor = Color(0x223B0900))
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/** One line in the card: label on the left, control on the right, thin line above (except the first). */
@Composable
private fun SettingRow(label: String, first: Boolean = false, control: @Composable () -> Unit) {
    if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        control()
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun SettingsScreenPreview() {
    BreakBuddyTheme { SettingsScreen(UserSettings(), onChange = {}) }
}
