package com.example.breakbuddy.timer

import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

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

    private var autoPausedAt: Long? = null // when the screen-off auto-pause happened

    /** Called when a focus block ends by itself (the service uses it for the alert). */
    var onFocusFinished: ((Session) -> Unit)? = null

    /** True while a timer is in play (focus or break): the service should be running. */
    val isActive: Boolean
        get() = _session.value.state.let { it is SessionState.Focus || it is SessionState.Break }

    /** New settings: rebuild the day plan, but only before anything has started today. */
    fun usePlan(settings: UserSettings) {
        val s = _session.value
        if (s.state == SessionState.Ready && s.focusedMsDone == 0L) {
            _session.value = Session(DayPlan.from(settings))
        }
    }

    /** Runs a button action, e.g. act(now) { startFocus(it) }. */
    fun act(now: Long, change: Session.(Long) -> Session) {
        _session.value = _session.value.change(now)
    }

    /** Lets timers move on. Tells [onFocusFinished] when a focus block just ended by itself. */
    fun tick(now: Long) {
        val old = _session.value
        val new = old.update(now)
        if (new === old) return
        _session.value = new
        if (old.state is SessionState.Focus && new.state !is SessionState.Focus) onFocusFinished?.invoke(new)
    }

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

    /** For tests only: start from a clean state. */
    internal fun reset(plan: DayPlan) {
        _session.value = Session(plan)
        _nudge.value = false
        autoPausedAt = null
        onFocusFinished = null
    }
}
