package com.example.breakbuddy.timer

import com.example.breakbuddy.ai.AiSource
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.session.CarePlan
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

    private val _picks = MutableStateFlow<Set<String>>(emptySet())
    /** Break ideas the user marked as done during this break (several allowed). */
    val picks: StateFlow<Set<String>> = _picks

    /** Picks of the break that just ended (shown on "Mochi is recharged!"). */
    private val _lastPicks = MutableStateFlow<Set<String>>(emptySet())
    val lastPicks: StateFlow<Set<String>> = _lastPicks

    /** Saves to the break log: (break ran to the end?, activities done). Set by the app at start. */
    var onLog: ((completedBreak: Boolean, activities: Set<String>) -> Unit)? = null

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
        // A new break starts with a fresh quest and no picks.
        val oldBreak = old.state as? SessionState.Break
        val newBreak = new.state as? SessionState.Break
        if (newBreak != null && oldBreak?.afterFocus != newBreak.afterFocus) {
            _quest.value = null
            _questDone.value = false
            _picks.value = emptySet()
        }
        // A break just ended (ran out, or skipped): save it with what the user did.
        if (oldBreak != null && newBreak == null) {
            val completed = new.state is SessionState.BreakFinished
            val done = _picks.value
            _lastPicks.value = done
            _doneToday.value = done.fold(_doneToday.value) { m, id -> m + (id to (m[id] ?: 0) + 1) }
            onLog?.invoke(completed || done.isNotEmpty(), done) // counts if it ran to the end or you did something
            _picks.value = emptySet()
        }
    }


    // ---------- Care Wheel plan (which mission in which break) ----------

    private val _carePlan = MutableStateFlow<CarePlan?>(null)
    /** Today's Care Wheel plan (null = not made yet). */
    val carePlan: StateFlow<CarePlan?> = _carePlan

    private val _planning = MutableStateFlow(false)
    /** true while Mochi's AI is planning the day. */
    val planning: StateFlow<Boolean> = _planning

    /** Saves the plan on the phone. Set by the app at start. */
    var onCarePlanChanged: ((CarePlan) -> Unit)? = null

    fun setPlanning(on: Boolean) { _planning.value = on }

    /** A new or loaded plan. [save] = also write it to the phone. */
    fun setCarePlan(plan: CarePlan, save: Boolean = true) {
        _carePlan.value = plan
        if (save) onCarePlanChanged?.invoke(plan)
    }

    /** Changes the plan (drag to reorder, swap, done) and saves it. */
    fun updateCarePlan(change: (CarePlan) -> CarePlan) {
        val p = _carePlan.value ?: return
        setCarePlan(change(p))
    }


    private val _celebrate = MutableStateFlow<Int?>(null)
    /** The break whose mission was just done (shows the "mission done" celebration), or null. */
    val celebrate: StateFlow<Int?> = _celebrate

    /** "Done ✓" on a break's mission: the petal fills, the celebration shows, and it's saved to the log. */
    fun markMissionDone(afterFocus: Int, logId: String) {
        val p = _carePlan.value ?: return
        if (afterFocus in p.done) return
        setCarePlan(p.markDone(afterFocus))
        _celebrate.value = afterFocus
        onLog?.invoke(false, setOf(logId))
    }

    fun endCelebration() { _celebrate.value = null }

    // ---------- break quest ----------

    /** Sets the quest ("New quest" or "Pick my own"). Ignored once the phone was flipped. */
    fun setQuest(quest: Quest?) {
        if (_session.value.state is SessionState.Break && !isQuestLocked) _quest.value = quest
    }

    /** During a break: tap a break idea to mark it done, tap again to un-mark it. Returns true if now marked. */
    fun togglePick(id: String): Boolean {
        if (_session.value.state !is SessionState.Break) return false
        val marked = id !in _picks.value
        _picks.value = if (marked) _picks.value + id else _picks.value - id
        return marked
    }

    /** "Done ✓" after the break: counts the idea once for today. */
    fun markQuestDone() {
        if (_questDone.value) return
        _questDone.value = true
        val id = _quest.value?.ideaId ?: return
        if (id in _lastPicks.value) return // already saved with the break
        _doneToday.value = _doneToday.value + (id to (_doneToday.value[id] ?: 0) + 1)
        onLog?.invoke(false, setOf(id))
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
            // a break always runs out after the jump, even if the phone wasn't flipped yet
            is SessionState.Break -> set(s.copy(state = st.copy(timer = st.timer.nearEnd().start(now))))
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
        _picks.value = emptySet()
        _lastPicks.value = emptySet()
        onLog = null
        autoPausedAt = null
        onTimerFinished = null
    }
}
