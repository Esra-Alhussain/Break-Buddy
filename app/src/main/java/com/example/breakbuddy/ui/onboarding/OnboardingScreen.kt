package com.example.breakbuddy.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.breakbuddy.R
import com.example.breakbuddy.data.FocusType
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.data.addCustomRecharge
import com.example.breakbuddy.data.focusRounds
import com.example.breakbuddy.data.toggleCustomRecharge
import com.example.breakbuddy.ui.components.AddOwnChip
import com.example.breakbuddy.ui.components.CustomRechargeIcon
import com.example.breakbuddy.ui.components.HoursStepper
import com.example.breakbuddy.ui.components.IconChip
import com.example.breakbuddy.ui.components.ShortTextField
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.MintSoft

private const val PAGE_COUNT = 4

/**
 * The 4 welcome screens, shown only on first launch.
 * Your choices are kept here until the end, then handed to [onFinish] to be saved.
 */
@Composable
fun OnboardingScreen(onFinish: (UserSettings) -> Unit) {
    val defaults = UserSettings()
    // "Saveable" = kept when the phone rotates.
    var page by rememberSaveable { mutableIntStateOf(0) }
    var focusType by rememberSaveable { mutableStateOf(defaults.focusType) }
    var goalHours by rememberSaveable { mutableIntStateOf(defaults.dailyGoalHours) }
    var recharge by rememberSaveable { mutableStateOf(defaults.recharge) }
    var customFocus by rememberSaveable { mutableStateOf(defaults.customFocus) }
    var customRecharge by rememberSaveable { mutableStateOf(defaults.customRecharge) }
    var customRechargeOn by rememberSaveable { mutableStateOf(defaults.customRechargeOn) }

    // Phone's back button goes to the previous welcome screen.
    BackHandler(enabled = page > 0) { page-- }

    // Skip keeps the default recharge chips and drops any items typed on that page.
    fun finish(skip: Boolean) = onFinish(
        defaults.copy(
            focusType = focusType,
            customFocus = if (focusType == FocusType.Other) customFocus.trim() else "",
            dailyGoalHours = goalHours,
            recharge = if (skip) defaults.recharge else recharge,
            customRecharge = if (skip) emptyList() else customRecharge,
            customRechargeOn = if (skip) emptySet() else customRechargeOn,
            onboardingDone = true
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            when (page) {
                0 -> WelcomePage()
                1 -> HowItWorksPage()
                2 -> FocusPage(
                    focusType = focusType,
                    onFocusType = { focusType = it },
                    customFocus = customFocus,
                    onCustomFocus = { customFocus = it },
                    goalHours = goalHours,
                    onGoalHours = { goalHours = it },
                    focusMinutes = defaults.focusMinutes
                )
                else -> {
                    // Reuse the same add/toggle rules as Settings.
                    val custom = UserSettings(customRecharge = customRecharge, customRechargeOn = customRechargeOn)
                    fun applyCustom(s: UserSettings) {
                        customRecharge = s.customRecharge
                        customRechargeOn = s.customRechargeOn
                    }
                    RechargePage(
                        selected = recharge,
                        onToggle = { r -> recharge = if (r in recharge) recharge - r else recharge + r },
                        customItems = customRecharge,
                        customOn = customRechargeOn,
                        onToggleCustom = { applyCustom(custom.toggleCustomRecharge(it)) },
                        onAddCustom = { applyCustom(custom.addCustomRecharge(it)) }
                    )
                }
            }
        }

        // Bottom: main button, "Skip" on the last page, page dots
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val last = page == PAGE_COUNT - 1
            Button(
                onClick = { if (last) finish(skip = false) else page++ },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (last) "Let's start" else "Next", style = MaterialTheme.typography.labelLarge)
            }
            // Skip = start without changing the recharge chips (keeps the defaults).
            // It always takes up space (invisible on pages 1–3), so the button never moves.
            Text(
                "Skip",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .alpha(if (last) 1f else 0f)
                    .clip(CircleShape)
                    .clickable(enabled = last) { finish(skip = true) }
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
            PageDots(current = page)
        }
    }
}

@Composable
private fun ColumnScope.WelcomePage() {
    // Title + orange subtitle + Mochi grouped tightly, so there's no big gap above Mochi.
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Title("Hi! I'm Mochi 👋", minLines = 1)
        Text(
            "I'm your Focus Buddy!",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = AccentOrange,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
        Mochi(progress = 0f, modifier = Modifier.padding(top = 8.dp))
    }
    Text(
        "Let's work smart on what you want to achieve today, without burning out.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Static for now; the battery/leaf animation is added in step 10. */
@Composable
private fun ColumnScope.HowItWorksPage() {
    Title("Focus drains.\nBreaks refill.")
    Mochi(progress = 0.5f, modifier = Modifier.align(Alignment.CenterHorizontally))
    Text(
        "Focus  ·  Energy drains  ·  Break refills",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Caption("Small leaf ")
        Leaf(14)
        Caption(" = short break  ·  Big leaf ")
        Leaf(20)
        Caption(" = long break")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusPage(
    focusType: FocusType,
    onFocusType: (FocusType) -> Unit,
    customFocus: String,
    onCustomFocus: (String) -> Unit,
    goalHours: Int,
    onGoalHours: (Int) -> Unit,
    focusMinutes: Int
) {
    Title("Your focus")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What are you focusing on?", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FocusType.entries.forEach { type ->
                IconChip(
                    label = type.label,
                    icon = type.icon,
                    selected = type == focusType,
                    onClick = { onFocusType(type) },
                    selectedColor = MaterialTheme.colorScheme.primary,
                    onSelectedColor = MaterialTheme.colorScheme.onPrimary,
                    raised = true
                )
            }
        }
        if (focusType == FocusType.Other) {
            ShortTextField(initial = customFocus, placeholder = "What is it?", onValueChange = onCustomFocus)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("How long do you want to focus today?", style = MaterialTheme.typography.titleMedium)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            HoursStepper(
                hours = goalHours,
                range = UserSettings.GOAL_RANGE,
                onChange = onGoalHours,
                textStyle = MaterialTheme.typography.headlineLarge,
                buttonSize = 40.dp,
                spacing = 20.dp
            )
        }
        // Live line: updates as you tap − / +
        val rounds = focusRounds(goalHours, focusMinutes)
        Text(
            "Mochi will plan $rounds focus rounds and ${rounds - 1} breaks for you 🎋",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MintSoft.copy(alpha = 0.7f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RechargePage(
    selected: Set<Recharge>,
    onToggle: (Recharge) -> Unit,
    customItems: List<String>,
    customOn: Set<String>,
    onToggleCustom: (String) -> Unit,
    onAddCustom: (String) -> Unit
) {
    Title("What helps you recharge?")
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Recharge.entries.forEach { r ->
            IconChip(
                label = r.label,
                icon = r.icon,
                selected = r in selected,
                onClick = { onToggle(r) },
                selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                onSelectedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                raised = true
            )
        }
        customItems.forEach { item ->
            IconChip(
                label = item,
                icon = CustomRechargeIcon,
                selected = item in customOn,
                onClick = { onToggleCustom(item) },
                selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                onSelectedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                raised = true
            )
        }
        AddOwnChip(onAdd = onAddCustom)
    }
}

// ---------- small building blocks ----------

@Composable
private fun Title(text: String, minLines: Int = 2) {
    Text(
        text,
        style = MaterialTheme.typography.displayMedium,
        textAlign = TextAlign.Center,
        // Usually 2 lines tall, so whatever comes below starts at the same height on every page.
        minLines = minLines,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Leaf(sizeDp: Int) {
    Icon(Icons.Filled.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(sizeDp.dp))
}

/** Mochi frozen on one frame: 0 = wide awake, 1 = asleep. */
@Composable
private fun Mochi(progress: Float, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.buddy))
    LottieAnimation(composition = composition, progress = { progress }, modifier = modifier.size(220.dp))
}

/** 4 dots; the current one is a wider orange pill. */
@Composable
private fun PageDots(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PAGE_COUNT) { i ->
            Box(
                Modifier
                    .height(8.dp)
                    .width(if (i == current) 24.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    )
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun OnboardingPreview() {
    BreakBuddyTheme { OnboardingScreen(onFinish = {}) }
}
