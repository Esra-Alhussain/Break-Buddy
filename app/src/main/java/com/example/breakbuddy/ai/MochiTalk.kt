package com.example.breakbuddy.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What Mochi knows when it writes a line. */
data class TalkInfo(val focus: String, val minutesFocused: Int, val goalMinutes: Int, val pick: String? = null)

/** Every phrase [progressWords] can give. */
val PROGRESS_PHRASES = listOf(
    "at today's goal", "almost at today's goal", "more than halfway", "halfway there", "a good part of the way", "just getting started"
)

/** Progress toward today's goal in friendly words, e.g. "halfway there". */
fun progressWords(minutesFocused: Int, goalMinutes: Int): String {
    val part = if (goalMinutes <= 0) 0f else minutesFocused.toFloat() / goalMinutes
    return when {
        part >= 1f -> "at today's goal"
        part >= 0.85f -> "almost at today's goal"
        part >= 0.6f -> "more than halfway"
        part >= 0.45f -> "halfway there"
        part >= 0.2f -> "a good part of the way"
        else -> "just getting started"
    }
}

/**
 * Mochi reacts to what happens: app open, focus choice, Start, Pause, Resume, last 5 minutes,
 * break start, break end, day complete. Each reaction = one AI line (built-in if AI fails)
 * shown in the speech bubble, starting together with the voice.
 */
object MochiTalk {
    /** The line in Mochi's speech bubble (null = nothing said yet). */
    var bubble by mutableStateOf<String?>(null)
        private set

    /** Which event the bubble's line is about. */
    var bubbleEvent by mutableStateOf<MochiEvent?>(null)
        private set

    /** The last event Mochi reacted to, and a counter that goes up with every reaction (for animations). */
    var event by mutableStateOf<MochiEvent?>(null)
        private set
    var reactions by mutableIntStateOf(0)
        private set

    /** When the last reaction happened (a screen that just opened can still play it). */
    var reactedAt = 0L
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    /** True right after the welcome screens: Mochi's first words are its introduction. */
    private var firstOpen = false
    fun markFirstOpen() { firstOpen = true }

    /** Say a line about [event]. A newer reaction replaces one that is still being prepared. */
    fun react(context: Context, event: MochiEvent, info: TalkInfo, voiceOn: Boolean) {
        job?.cancel()
        this.event = event
        reactedAt = System.currentTimeMillis()
        reactions++
        val app = context.applicationContext
        job = scope.launch {
            val line = if (event == MochiEvent.AppOpen && firstOpen) {
                firstOpen = false
                BuiltInText.FIRST_OPEN_LINE // "Hi, I'm Mochi! Let's focus together."
            } else MochiAi.line(event, info).text
            if (voiceOn) {
                MochiVoice.speak(app, line) { show(line, event) } // bubble appears with the first word
                delay(12_000)
            }
            show(line, event) // voice off, or safety if the voice never started
        }
    }

    /** Say an exact [line] (e.g. a care affirmation): bubble + voice, like a reaction. */
    fun say(context: Context, line: String, voiceOn: Boolean, event: MochiEvent = MochiEvent.IdeaPicked) {
        job?.cancel()
        this.event = event
        reactedAt = System.currentTimeMillis()
        reactions++
        val app = context.applicationContext
        job = scope.launch {
            if (voiceOn) {
                MochiVoice.speak(app, line) { show(line, event) }
                delay(12_000)
            }
            show(line, event)
        }
    }

    /** Drops a line that is still being written for [event] (e.g. the card was un-marked again). */
    fun cancelPreparing(event: MochiEvent) {
        if (this.event == event && job?.isActive == true) job?.cancel()
    }

    private fun show(line: String, event: MochiEvent) {
        bubble = line
        bubbleEvent = event
    }

    // ---------- watching the session for events ----------

    /** Where the session is, simplified to what Mochi reacts to. */
    private sealed interface Phase {
        data object Idle : Phase
        data class Running(val block: Int) : Phase
        data class Paused(val block: Int) : Phase
        data object OnBreak : Phase
        data object BreakDone : Phase
        data object Done : Phase
    }

    private var lastPhase: Phase? = null
    private var lastFiveBlock = -1

    /**
     * Called 4× a second while the app is on screen. Compares the session with the last look
     * and reacts to what changed. (While the app is hidden it isn't called, so coming back
     * after e.g. the break started still gets "Break time!".)
     */
    fun watch(context: Context, session: Session, now: Long, info: TalkInfo, voiceOn: Boolean) {
        val phase = when (val s = session.state) {
            SessionState.Ready -> Phase.Idle
            is SessionState.Focus -> if (s.timer.isRunning) Phase.Running(s.block) else Phase.Paused(s.block)
            is SessionState.Break -> Phase.OnBreak
            is SessionState.BreakFinished -> Phase.BreakDone
            SessionState.DayComplete -> Phase.Done
        }
        val prev = lastPhase
        lastPhase = phase
        val event = when {
            prev == null -> MochiEvent.AppOpen
            phase == prev -> null
            phase is Phase.Running && prev is Phase.Paused && prev.block == phase.block -> MochiEvent.Resume
            phase is Phase.Running -> MochiEvent.Start
            phase is Phase.Paused && prev is Phase.Running -> MochiEvent.Pause
            phase == Phase.OnBreak -> MochiEvent.BreakStart
            phase == Phase.BreakDone -> MochiEvent.BreakEnd
            phase == Phase.Done -> MochiEvent.DayComplete
            else -> null // e.g. "End session" back to Ready
        }

        // Last 5 minutes of a focus round: once per round (rounds shorter than 6 minutes skip it).
        val focus = session.state as? SessionState.Focus
        val inLastFive = focus != null && focus.timer.remaining(now) <= FIVE_MIN && focus.timer.durationMs > 6 * 60_000L
        if (event != null) {
            if (inLastFive) lastFiveBlock = focus!!.block // don't talk twice in a row
            react(context, event, info, voiceOn)
        } else if (inLastFive && focus!!.timer.isRunning && lastFiveBlock != focus.block) {
            lastFiveBlock = focus.block
            react(context, MochiEvent.LastFive, info, voiceOn)
        }
    }

    private const val FIVE_MIN = 5 * 60_000L
}
