package com.example.breakbuddy.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.example.breakbuddy.ai.MochiAi
import com.example.breakbuddy.ai.MochiEvent
import com.example.breakbuddy.data.BreakLog
import com.example.breakbuddy.data.BreakLogRepository
import com.example.breakbuddy.ui.components.ideaFor
import com.example.breakbuddy.ui.stats.StatsScreen
import java.time.LocalDate
import com.example.breakbuddy.ai.MochiTalk
import com.example.breakbuddy.ai.MochiVoice
import com.example.breakbuddy.ai.TalkInfo
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.timer.Quest
import com.example.breakbuddy.timer.SessionController
import com.example.breakbuddy.timer.TimerService
import androidx.core.content.ContextCompat
import com.example.breakbuddy.ui.components.BreakIdea
import com.example.breakbuddy.ui.components.breakIdeasFrom
import com.example.breakbuddy.ui.home.BreakQuestUi
import com.example.breakbuddy.ui.home.HomeScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.breakbuddy.R
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.data.CarePlanStore
import com.example.breakbuddy.data.CareSuggestions
import com.example.breakbuddy.data.affirmation
import com.example.breakbuddy.data.logId
import com.example.breakbuddy.data.careCounts
import com.example.breakbuddy.ui.home.CareUi
import com.example.breakbuddy.session.CarePlan
import com.example.breakbuddy.ui.settings.SettingsScreen
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.PeachSoft

/** The 3 tabs in the bottom bar. */
enum class Tab(val label: String, @DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_nav_home),
    Stats("Stats", R.drawable.ic_nav_stats),
    Settings("Settings", R.drawable.ic_nav_settings)
}

/**
 * The whole app: the current tab's screen on top, the bottom bar below.
 * [settings] are the saved settings; [onSettingsChange] saves new ones.
 */
@Composable
fun BreakBuddyApp(settings: UserSettings, onSettingsChange: (UserSettings) -> Unit) {
    // Which tab is open. "Saveable" = it survives rotating the phone.
    var currentTab by rememberSaveable { mutableStateOf(Tab.Home) }

    // Today's session lives in SessionController (shared with the background TimerService),
    // so it keeps going when you switch tabs, rotate the phone or leave the app.
    val context = LocalContext.current
    val session by SessionController.session.collectAsState()
    val nudge by SessionController.nudge.collectAsState()
    val quest by SessionController.quest.collectAsState()
    val questDone by SessionController.questDone.collectAsState()
    val picks by SessionController.picks.collectAsState()
    val lastPicks by SessionController.lastPicks.collectAsState()
    val carePlan by SessionController.carePlan.collectAsState()
    val planning by SessionController.planning.collectAsState()
    val celebrate by SessionController.celebrate.collectAsState()
    val allMissions = CareSuggestions.all + settings.care.custom
    // Saved break log (Stats + "done today ×N" on the cards, kept after closing the app).
    val breakLog by remember { BreakLogRepository(context).log }.collectAsState(initial = BreakLog())
    val doneToday = breakLog.day(LocalDate.now()).activities
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestSettings by rememberUpdatedState(settings)

    // Every quarter second: read the clock so the timer and Mochi move on screen.
    // While the app is on screen, Mochi also watches for things to react to (Start, Pause, break…).
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            SessionController.tick(now)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                val s = SessionController.session.value
                val set = latestSettings
                MochiTalk.watch(
                    context, s, now,
                    TalkInfo(set.focusForAi, (s.focusedMs(now) / 60_000).toInt(), s.plan.goalMinutes),
                    voiceOn = set.mochiVoice
                )
            }
            delay(250)
        }
    }
    // Settings changed before starting? Make a fresh plan with the new numbers.
    LaunchedEffect(settings) { SessionController.usePlan(settings) }

    // Care Wheel plan: load today's from the phone, or ask Mochi's AI to make one.
    // Planned again when the breaks or missions change, but only before the day has started.
    val planStore = remember { CarePlanStore(context) }
    val appScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        SessionController.onCarePlanChanged = { p -> appScope.launch { planStore.save(p) } }
    }
    val missions = settings.care.missions
    LaunchedEffect(session.plan, missions) {
        val s = SessionController.session.value
        val key = CarePlan.keyFor(s.plan, missions)
        val current = SessionController.carePlan.value ?: planStore.loadToday()
        val started = s.state != SessionState.Ready || s.focusedMsDone > 0
        if (current != null && (current.key == key || started)) {
            SessionController.setCarePlan(current, save = false)
            return@LaunchedEffect
        }
        SessionController.setPlanning(true)
        try {
            val (slots, source) = MochiAi.planDay(s.plan, missions)
            SessionController.setCarePlan(CarePlan(slots, source = source.name, key = key))
        } finally {
            SessionController.setPlanning(false)
        }
    }

    // Mochi stays quiet when the voice is turned off and while the break countdown runs (phone flipped).
    val breakRunning = (session.state as? SessionState.Break)?.timer?.isRunning == true
    LaunchedEffect(settings.mochiVoice, breakRunning) { if (!settings.mochiVoice || breakRunning) MochiVoice.stop() }

    // Android 13+: ask once if we may show notifications (timer + "Time for a break").
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // AI quest: one request at a time; "Mochi is thinking…" while it runs.
    val scope = rememberCoroutineScope()
    var questLoading by remember { mutableStateOf(false) }
    fun requestQuest() {
        if (questLoading) return
        questLoading = true
        scope.launch {
            try {
                askAiForQuest(breakIdeasFrom(settings), SessionController.quest.value, settings)
            } finally {
                questLoading = false
            }
        }
    }

    fun act(change: Session.(Long) -> Session) {
        now = System.currentTimeMillis()
        SessionController.act(now, change)
        if (SessionController.isActive) TimerService.start(context) // keep counting in the background
    }

    if (nudge) {
        AlertDialog(
            onDismissRequest = {}, // must pick Yes or No
            title = { Text("Welcome back!") },
            text = { Text("Still working?") },
            confirmButton = {
                TextButton(onClick = { SessionController.answerNudge(true, System.currentTimeMillis()) }) { Text("Yes") }
            },
            dismissButton = {
                TextButton(onClick = { SessionController.answerNudge(false, System.currentTimeMillis()) }) { Text("No") }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { BottomBar(currentTab = currentTab, onTabClick = { currentTab = it }) }
    ) { innerPadding ->
        val screenModifier = Modifier.padding(innerPadding)
        when (currentTab) {
            Tab.Home -> HomeScreen(
                session = session,
                now = now,
                settings = settings,
                onStartFocus = { act { startFocus(it) } },
                onPause = { act { pause(it) } },
                onResume = { act { resume(it) } },
                onResetTimer = { act { resetTimer(it) } },
                onEndFocus = { act { endFocus(it) } },
                onSkipBreak = { act { skipBreak(it) } },
                onEditBreakIdeas = { currentTab = Tab.Settings },
                onToggleVoice = { onSettingsChange(settings.copy(mochiVoice = !settings.mochiVoice)) },
                breaksToday = breakLog.day(LocalDate.now()).breaks,
                onSeeWeek = { currentTab = Tab.Stats },
                care = CareUi(
                    plan = carePlan,
                    missions = allMissions,
                    planning = planning,
                    celebrating = celebrate,
                    todayCounts = careCounts(doneToday),
                    onDone = {
                        val st = SessionController.session.value.state
                        val b = (st as? SessionState.Break)?.afterFocus ?: (st as? SessionState.BreakFinished)?.nextBlock?.minus(1)
                        val m = b?.let { carePlan?.missionAt(it, allMissions) }
                        if (b != null && m != null) {
                            SessionController.markMissionDone(b, m.logId())
                            MochiTalk.say(context, m.area.affirmation, settings.mochiVoice)
                        }
                    },
                    onSwap = {
                        val s = SessionController.session.value
                        val b = (s.state as? SessionState.Break)?.afterFocus
                        val seg = b?.let { s.plan.breakAfter(it) }
                        val pool = settings.care.missions
                        if (b != null && seg != null && pool.size > 1) {
                            val fits = pool.filter { it.minutes <= seg.minutes }.ifEmpty { pool }
                            val i = fits.indexOfFirst { it.id == carePlan?.slots?.get(b) }
                            val next = fits[(i + 1) % fits.size]
                            SessionController.updateCarePlan { it.swap(b, next.id) }
                        }
                    },
                    onBackToFocus = {
                        SessionController.endCelebration()
                        if (SessionController.session.value.state is SessionState.Break) act { finishBreak(it) }
                        act { startFocus(it) }
                    },
                    onKeepResting = if (session.state is SessionState.Break) ({ SessionController.endCelebration() }) else null,
                    onMove = { from, to ->
                        SessionController.updateCarePlan { p ->
                            val order = session.plan.breaks.map { it.afterFocus }
                                .filter { it >= session.nextBlock && it !in p.done }
                            p.move(from, to, order)
                        }
                    }
                ),
                quest = BreakQuestUi(
                    quest = quest,
                    locked = SessionController.isQuestLocked,
                    done = questDone,
                    doneToday = doneToday,
                    loading = questLoading,
                    onNewQuest = { requestQuest() },
                    picks = picks,
                    lastPicks = lastPicks,
                    onTogglePick = { id ->
                        // Marked as done → Mochi says something about it (un-marking stays quiet).
                        if (SessionController.togglePick(id)) {
                            val s = SessionController.session.value
                            MochiTalk.react(
                                context, MochiEvent.IdeaPicked,
                                TalkInfo(settings.focusForAi, (s.focusedMs(now) / 60_000).toInt(), s.plan.goalMinutes, pick = ideaFor(id).name),
                                voiceOn = settings.mochiVoice
                            )
                        } else {
                            MochiTalk.cancelPreparing(MochiEvent.IdeaPicked) // un-marked: no line about it
                        }
                    },
                    onDone = { SessionController.markQuestDone() }
                ),
                modifier = screenModifier
            )
            Tab.Stats -> StatsScreen(breakLog, LocalDate.now(), screenModifier)
            Tab.Settings -> SettingsScreen(
                settings,
                onChange = { new ->
                    // Picked a different focus type? Mochi reacts to it.
                    if (new.focusType != settings.focusType) {
                        val s = SessionController.session.value
                        MochiTalk.react(
                            context, MochiEvent.FocusChosen,
                            TalkInfo(new.focusForAi, (s.focusedMs(now) / 60_000).toInt(), s.plan.goalMinutes),
                            voiceOn = new.mochiVoice
                        )
                    }
                    onSettingsChange(new)
                },
                modifier = screenModifier
            )
        }
    }
}

/**
 * "🔄 New quest": a different idea from the user's list (for now its short example; AI comes in step 8).
 * With no ideas at all, a gentle general quest.
 */
/**
 * "🔄 New quest": picks one of the user's ideas (a different one than now) and asks the AI
 * to write a quest around it. The AI always answers (built-in text if it fails).
 */
private suspend fun askAiForQuest(ideas: List<BreakIdea>, current: Quest?, settings: UserSettings) {
    val session = SessionController.session.value
    val brk = session.state as? SessionState.Break ?: return
    val breakSeg = session.plan.breakAfter(brk.afterFocus)
    val idea = ideas.filter { it.id != current?.ideaId }.ifEmpty { ideas }.randomOrNull()
    val result = MochiAi.quest(
        focus = settings.focusForAi,
        ideaId = idea?.id,
        ideaName = idea?.name,
        ideaExample = idea?.example,
        minutesFocusedToday = (session.focusedMsDone / 60_000).toInt(),
        breakMinutes = breakSeg?.minutes ?: 5,
        longBreak = brk.kind == BreakKind.Long
    )
    // If the user picked their own idea while the AI was thinking, keep their pick.
    if (SessionController.quest.value?.picked != true) {
        SessionController.setQuest(Quest(result.text, idea?.id, source = result.source))
    }
}

@Composable
private fun BottomBar(currentTab: Tab, onTabClick: (Tab) -> Unit) {
    // White bar (95% opaque) with a thin line on top, like the design.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.95f))
            .navigationBarsPadding() // stay above the phone's own gesture bar
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            Tab.entries.forEach { tab ->
                BottomBarItem(
                    tab = tab,
                    selected = tab == currentTab,
                    onClick = { onTabClick(tab) }
                )
            }
        }
    }
}

@Composable
private fun BottomBarItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    // Selected tab: orange icon + text inside a soft peach pill.
    val contentColor =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) PeachSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null, // the label below already says what it is
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun BreakBuddyAppPreview() {
    BreakBuddyTheme { BreakBuddyApp(UserSettings(), onSettingsChange = {}) }
}
