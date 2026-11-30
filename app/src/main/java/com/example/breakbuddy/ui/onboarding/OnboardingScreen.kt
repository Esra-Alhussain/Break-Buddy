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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import com.example.breakbuddy.ui.home.BatteryIcon
import com.example.breakbuddy.ui.home.MochiFrame
import com.example.breakbuddy.ui.home.MochiSaysAboutFocus
import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.ai.MochiEvent
import com.example.breakbuddy.ui.components.CareAreaCards
import com.example.breakbuddy.ui.components.CareMissionPicker
import com.example.breakbuddy.ui.components.CareWheel
import com.example.breakbuddy.ui.components.setupFill
import com.example.breakbuddy.ui.home.SourceChip
import com.example.breakbuddy.ui.home.FocusRing
import com.example.breakbuddy.ui.home.formatClock
import com.example.breakbuddy.data.CareArea
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import com.example.breakbuddy.ai.MochiTalk
import com.example.breakbuddy.ai.TalkInfo
import androidx.compose.ui.platform.LocalContext
import com.example.breakbuddy.data.FocusType
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.data.focusRounds
import com.example.breakbuddy.ui.components.HoursStepper
import com.example.breakbuddy.ui.components.IconChip
import com.example.breakbuddy.ui.components.ShortTextField
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.MintSoft

private const val PAGE_COUNT = 6 // 3 intro screens, your focus, who you care for, fill your Care Wheel
private const val SETUP_START = 3 // "Your focus" is the first setup page

/**
 * The welcome screens (first launch) followed by the Care Wheel setup:
 * Your focus → Who do you care for today? → Fill your Care Wheel → "✨ Mochi, plan my day".
 * Existing users who never filled their wheel start at [startPage] = SETUP_START.
 * Your choices are kept here until the end, then handed to [onFinish] to be saved.
 */
@Composable
fun OnboardingScreen(
    start: UserSettings = UserSettings(),
    setupOnly: Boolean = false,
    onFinish: (UserSettings) -> Unit
) {
    val defaults = start
    val firstPage = if (setupOnly) SETUP_START else 0
    // "Saveable" = kept when the phone rotates.
    var page by rememberSaveable { mutableIntStateOf(firstPage) }
    var focusType by rememberSaveable { mutableStateOf(defaults.focusType) }
    var goalHours by rememberSaveable { mutableIntStateOf(defaults.dailyGoalHours) }
    var customFocus by rememberSaveable { mutableStateOf(defaults.customFocus) }
    var care by remember { mutableStateOf(defaults.care) }
    var aiSource by remember { mutableStateOf<AiSource?>(null) }
    val context = LocalContext.current

    // Phone's back button goes to the previous screen.
    BackHandler(enabled = page > firstPage) { page-- }

    fun finish() = onFinish(
        defaults.copy(
            focusType = focusType,
            customFocus = if (focusType == FocusType.Other) customFocus.trim() else "",
            dailyGoalHours = goalHours,
            care = care,
            careSetupDone = true,
            onboardingDone = true
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            when (page) {
                0 -> IntroFocusPage(defaults.focusMinutes)
                1 -> IntroBreaksPage(defaults.shortBreakMinutes, defaults.longBreakMinutes, defaults.longBreakEvery)
                2 -> IntroWheelPage()
                3 -> FocusPage(
                    focusType = focusType,
                    onFocusType = {
                        if (it != focusType) {
                            // Mochi reacts to your choice (bubble + voice).
                            val choice = defaults.copy(focusType = it, customFocus = customFocus)
                            MochiTalk.react(context, MochiEvent.FocusChosen, TalkInfo(choice.focusForAi, 0, goalHours * 60), voiceOn = defaults.mochiVoice)
                        }
                        focusType = it
                    },
                    customFocus = customFocus,
                    onCustomFocus = { customFocus = it },
                    goalHours = goalHours,
                    onGoalHours = { goalHours = it },
                    focusMinutes = defaults.focusMinutes
                )
                4 -> {
                    Title("Who do you care for today?")
                    CareAreaCards(care = care, onChange = { care = it })
                }
                else -> {
                    // AI chip shows up once Mochi's AI has sorted something you added.
                    aiSource?.let { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { SourceChip(it) } }
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Title("Fill your Care Wheel", minLines = 1)
                        Spacer(Modifier.height(8.dp))
                        CareWheel(fill = setupFill(care::pickedIn), size = 144.dp, active = care.activeAreas)
                    }
                    CareMissionPicker(care = care, onChange = { care = it }, onAiSource = { aiSource = it })
                }
            }
        }

        // Bottom: main button + page dots
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val last = page == PAGE_COUNT - 1
            Button(
                onClick = { if (last) finish() else page++ },
                enabled = !last || care.missions.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (last) "✨ Mochi, plan my day" else "Next", style = MaterialTheme.typography.labelLarge)
            }
            PageDots(current = page - firstPage, count = PAGE_COUNT - firstPage)
        }
    }
}

/** Intro 1: Mochi in the focus ring counting down from e.g. 25:00 while the battery drains. Loops. */
@Composable
private fun ColumnScope.IntroFocusPage(focusMinutes: Int) {
    Title("Hi! I'm Mochi 👋", minLines = 1)
    val t by rememberInfiniteTransition(label = "focus").animateFloat(
        0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    val p = (t / 0.85f).coerceAtMost(1f) // drain, then a short pause before it starts again
    val energy = 100f * (1f - p)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FocusRing(remaining = 1f - p, energy = energy, ringSize = 250.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MochiFrame(sleepiness = p, size = 130.dp, smooth = false)
                Text(formatClock(((1f - p) * focusMinutes * 60_000L).toLong()), style = MaterialTheme.typography.displayMedium)
            }
        }
        BatteryIcon(energy, Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 8.dp), width = 26.dp, height = 46.dp)
    }
    IntroText("Focus for $focusMinutes minutes while Mochi's energy drains with yours.")
}

/** Intro 2: the bamboo path of breaks (5 / 5 / 15 min); the battery refills a bit, then fully. Loops. */
@Composable
private fun ColumnScope.IntroBreaksPage(shortMinutes: Int, longMinutes: Int, longEvery: Int) {
    Title("Breaks refill Mochi")
    val steps = longEvery // breaks shown: short, short, …, long
    val t by rememberInfiniteTransition(label = "breaks").animateFloat(
        0f, steps.toFloat() + 0.6f, infiniteRepeatable(tween(2200 * steps + 1300, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    val step = t.toInt().coerceAtMost(steps - 1) // which break we're at
    val inStep = (t - step).coerceIn(0f, 1f)
    val refillTo = if (step == steps - 1) 100f else 70f // short = partly, long = fully
    val energy = if (t >= steps) 100f
    else if (inStep < 0.5f) 100f - (100f - 25f) * (inStep / 0.5f) * (if (step == 0) 1f else 0.6f) // focus drains
    else 25f + (refillTo - 25f) * ((inStep - 0.5f) / 0.5f) // break refills
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        MochiFrame(sleepiness = 1f - energy / 100f, size = 150.dp, smooth = false)
        BatteryIcon(energy, width = 46.dp, height = 82.dp)
    }
    // The bamboo path: a leaf stop for every break, the long one bigger.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(steps) { i ->
            val long = i == steps - 1
            val lit = i < step || (i == step && inStep >= 0.5f) || t >= steps
            Box(
                Modifier.width(26.dp).height(8.dp).clip(CircleShape)
                    .background(if (i <= step) AccentOrange else MaterialTheme.colorScheme.surfaceContainerHighest)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
                Box(
                    Modifier.size(if (long) 48.dp else 38.dp).clip(CircleShape)
                        .background(if (lit) MintSoft else MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) { Leaf(if (long) 28 else 20) }
                Text(
                    "${if (long) longMinutes else shortMinutes} min",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (lit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    IntroText("After every round, a $shortMinutes-minute break. After $longEvery rounds, a $longMinutes-minute long break.")
}

/** Intro 3: the Care Wheel, its petals filling one after another. Loops. */
@Composable
private fun ColumnScope.IntroWheelPage() {
    Title("Your Care Wheel")
    val t by rememberInfiniteTransition(label = "wheel").animateFloat(
        0f, 5f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    val filled = t.toInt() // 0..4 petals full
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CareWheel(
            fill = CareArea.entries.associateWith { if (it.ordinal < filled) 1f else 0f },
            size = 230.dp
        )
    }
    IntroText("Fill your breaks with small care moments, and watch your day bloom.")
}

@Composable
private fun IntroText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    )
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
        MochiSaysAboutFocus()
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

/** One of the 3 story labels; the lit one is orange and bold, the others fade back. */
@Composable
private fun StoryLabel(text: String, lit: Boolean) {
    val color by animateColorAsState(
        if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        tween(400), label = "label"
    )
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (lit) FontWeight.ExtraBold else FontWeight.Medium),
        color = color
    )
}

@Composable
private fun StoryDot() {
    Text("  ·  ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
}

/** 4 dots; the current one is a wider orange pill. */
@Composable
private fun PageDots(current: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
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
