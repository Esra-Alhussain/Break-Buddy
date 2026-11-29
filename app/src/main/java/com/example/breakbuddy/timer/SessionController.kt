package com.example.breakbuddy.timer

import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.session.Timer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The break quest. [ideaId] = which break idea it belongs to (for "done today ×N");
 * [picked] = chosen by the user; [source] = where the text came from (AI on device / cloud / built-in).
 */
data class Quest(val text: String, val ideaId: String?, val picked: Boolean = false, val source: AiSource? = null)

/**
 * Holds today's session for the whole app (one copy, shared by the screen and the background service).
 * Screens read [session] and call actions; the service calls [tick] every second.
 */
object SessionController {
    /** Screen off for this long → "Welcome back! Still working?" */
    const val NUDGE_AFTER_MS = 10 * 60_000L

    private val _session = MutableStateFlow(Session(DayPlan.from(UserSettings())))
    val session: StateFlow<Session> = _session

    private val _nudge = MutableStateFlow(false)
    /** true = show "Welcome back! Still working?" */
    val nudge: StateFlow<Boolean> = _nudge

    private val _quest = MutableStateFlow<Quest?>(null)
    /** This break's quest (null = not chosen yet; the Break screen picks one). */
    val quest: StateFlow<Quest?> = _quest

    private val _questDone = MutableStateFlow(false)
    /** "Done ✓" was tapped for this break's quest. */
    val questDone: StateFlow<Boolean> = _questDone

    private val _doneToday = MutableStateFlow<Map<String, Int>>(emptyMap())
    /** How many times each break idea was done today ("done today ×N"). */
    val doneToday: StateFlow<Map<String, Int>> = _doneToday

    private var autoPausedAt: Long? = null // when the screen-off auto-pause happened

    /** Called when a timer ends by itself: focus → break / day complete, or break → break finished. */
    var onTimerFinished: ((Session) -> Unit)? = null

    /** True while a timer is in play (focus or break): the service should be running. */
    val isActive: Boolean
        get() = _session.value.state.let { it is SessionState.Focus || it is SessionState.Break }

    /** The quest locks once the break countdown has started (phone flipped). */
    val isQuestLocked: Boolean
        get() = (_session.value.state as? SessionState.Break)?.timer?.let { it.isRunning || it.accumulatedMs > 0 } ?: true

    /** New settings: rebuild the day plan, but only before anything has started today. */
    fun usePlan(settings: UserSettings) {
        val s = _session.value
        if (s.state == SessionState.Ready && s.focusedMsDone == 0L) {
            _session.value = Session(DayPlan.from(settings))
        }
    }

    /** Runs a button action, e.g. act(now) { startFocus(it) }. */
    fun act(now: Long, change: Session.(Long) -> Session) = set(_session.value.change(now))

    /** Lets timers move on. Tells [onTimerFinished] when a timer just ended by itself. */
    fun tick(now: Long) {
        val old = _session.value
        val new = old.update(now)
        if (new === old) return
        set(new)
        onTimerFinished?.invoke(new)
    }

    private fun set(new: Session) {
        val old = _session.value
        _session.value = new
        // A new break starts with a fresh quest; all ideas unlock again.
        val newBreak = new.state as? SessionState.Break
        if (newBreak != null && (old.state as? SessionState.Break)?.afterFocus != newBreak.afterFocus) {
            _quest.value = null
            _questDone.value = false
        }
    }

    // ---------- break quest ----------

    /** Sets the quest ("New quest" or "Pick my own"). Ignored once the phone was flipped. */
    fun setQuest(quest: Quest?) {
        if (_session.value.state is SessionState.Break && !isQuestLocked) _quest.value = quest
    }

    /**
     * "Pick my own": works during the whole break (also after the phone was flipped) until an idea
     * is picked. The pick then stays until the next break. Returns true if it was picked.
     */
    fun pickIdea(quest: Quest): Boolean {
        if (_session.value.state !is SessionState.Break || _quest.value?.picked == true) return false
        _quest.value = quest.copy(picked = true)
        return true
    }

    /** "Done ✓" after the break: counts the idea once for today. */
    fun markQuestDone() {
        if (_questDone.value) return
        _questDone.value = true
        val id = _quest.value?.ideaId ?: return
        _doneToday.value = _doneToday.value + (id to (_doneToday.value[id] ?: 0) + 1)
    }

    // ---------- phone flip (break) ----------

    fun onFaceDown(now: Long) = act(now) { phoneFaceDown(it) }
    fun onPickedUp(now: Long) = act(now) { phonePickedUp(it) }

    // ---------- screen off / on (focus) ----------

    /** Screen turned off: pause a running focus timer. */
    fun onScreenOff(now: Long) {
        val s = _session.value.state
        if (s is SessionState.Focus && s.timer.isRunning) {
            act(now) { pause(it) }
            autoPausedAt = now
        }
    }

    /** Screen back on: continue, or ask "Still working?" if it was off for 10+ minutes. */
    fun onScreenOn(now: Long) {
        val pausedAt = autoPausedAt ?: return // we didn't pause it (e.g. you tapped Pause yourself)
        autoPausedAt = null
        if (_session.value.state !is SessionState.Focus) return
        if (now - pausedAt >= NUDGE_AFTER_MS) _nudge.value = true else act(now) { resume(it) }
    }

    /** Answer to the nudge: Yes = continue, No = end the session (minutes are saved). */
    fun answerNudge(stillWorking: Boolean, now: Long) {
        _nudge.value = false
        act(now) { if (stillWorking) resume(it) else endFocus(it) }
    }

    // ---------- debug only ----------

    /**
     * TESTING SHORTCUT (only reachable in debug builds): jump to the last 5 seconds
     * of the current focus round or break, so you don't wait 25 minutes.
     */
    fun debugSkipToEnd(now: Long) {
        fun Timer.nearEnd() = copy(
            accumulatedMs = (durationMs - 5_000L).coerceAtLeast(0L),
            runningSince = if (isRunning) now else null
        )
        val s = _session.value
        when (val st = s.state) {
            is SessionState.Focus -> set(s.copy(state = st.copy(timer = st.timer.nearEnd())))
            is SessionState.Break -> set(s.copy(state = st.copy(timer = st.timer.nearEnd())))
            else -> Unit
        }
    }

    /** For tests only: start from a clean state. */
    internal fun reset(plan: DayPlan) {
        _session.value = Session(plan)
        _nudge.value = false
        _quest.value = null
        _questDone.value = false
        _doneToday.value = emptyMap()
        autoPausedAt = null
        onTimerFinished = null
    }
}
