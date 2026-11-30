package com.example.breakbuddy.session

private const val MINUTE_MS = 60_000L

/**
 * A pausable countdown. It doesn't tick by itself: you ask it "how much time at [now]?".
 * That way it keeps working when the app is in the background, and tests can jump in time.
 */
data class Timer(
    val durationMs: Long,
    val accumulatedMs: Long = 0, // time counted before the last pause
    val runningSince: Long? = null // null = paused / not started
) {
    val isRunning: Boolean get() = runningSince != null

    fun elapsed(now: Long): Long =
        (accumulatedMs + (runningSince?.let { now - it } ?: 0)).coerceIn(0, durationMs)

    fun remaining(now: Long): Long = durationMs - elapsed(now)
    fun isDone(now: Long): Boolean = elapsed(now) >= durationMs

    fun start(now: Long): Timer = if (isRunning) this else copy(runningSince = now)
    fun pause(now: Long): Timer = if (!isRunning) this else copy(accumulatedMs = elapsed(now), runningSince = null)
}

/** The 5 Home states. */
sealed interface SessionState {
    /** Before the first focus block. */
    data object Ready : SessionState

    /** Focusing on block [block]. Energy drains from [startEnergy] to 0. */
    data class Focus(val block: Int, val startEnergy: Float, val timer: Timer) : SessionState

    /** Break after focus block [afterFocus]. The countdown runs only while the phone is face down. */
    data class Break(val afterFocus: Int, val kind: BreakKind, val timer: Timer) : SessionState

    /** Break is over; waiting for "Start next focus" (no auto-start). */
    data class BreakFinished(val nextBlock: Int) : SessionState

    /** Focus time reached the daily goal. */
    data object DayComplete : SessionState
}

/**
 * One day's session: the plan + where we are now.
 * Every action returns a NEW Session (nothing changes in place), which makes it easy to test.
 * Actions that don't fit the current state are ignored (they return the same session).
 */
data class Session(
    val plan: DayPlan,
    val state: SessionState = SessionState.Ready,
    val energy: Float = Energy.FULL, // energy outside of focus (start energy of the next focus)
    val focusedMsDone: Long = 0, // time from finished focus blocks
    val breaksTaken: Int = 0, // breaks that ran to the end (not skipped)
    val nextBlock: Int = 1, // block that "Start focus" begins from Ready (changes after "End session")
    val skippedBreaks: Set<Int> = emptySet(), // breaks (by the focus block before them) that were skipped
) {
    val goalMs: Long get() = plan.goalMinutes * MINUTE_MS

    /** Mochi's energy right now (0–100). */
    fun energyAt(now: Long): Float = when (val s = state) {
        is SessionState.Focus -> Energy.duringFocus(s.startEnergy, s.timer.elapsed(now), s.timer.durationMs)
        else -> energy
    }

    /** Total focus time today, including the running block ("2h 35m of 4h"). */
    fun focusedMs(now: Long): Long = focusedMsDone +
        ((state as? SessionState.Focus)?.timer?.elapsed(now) ?: 0)

    // ---------- actions ----------

    /** "Start focus" (from Ready) or "Start next focus" (from Break finished). */
    fun startFocus(now: Long): Session = when (val s = state) {
        SessionState.Ready -> beginFocus(block = nextBlock, now = now)
        is SessionState.BreakFinished -> beginFocus(block = s.nextBlock, now = now)
        else -> this
    }

    fun pause(now: Long): Session = updateFocusTimer { it.pause(now) }
    fun resume(now: Long): Session = updateFocusTimer { it.start(now) }

    /** "Reset timer": the current block starts again from 0 (stays paused if it was paused). */
    fun resetTimer(now: Long): Session = updateFocusTimer { t ->
        val fresh = Timer(durationMs = t.durationMs)
        if (t.isRunning) fresh.start(now) else fresh
    }

    /**
     * "End session": stop this focus block early. The minutes already focused count toward the goal,
     * energy stays where it is, and we go back to Ready. "Start focus" then begins this block again.
     */
    fun endFocus(now: Long): Session {
        val s = state as? SessionState.Focus ?: return this
        val done = focusedMsDone + s.timer.elapsed(now)
        return copy(
            state = if (done >= goalMs) SessionState.DayComplete else SessionState.Ready,
            energy = energyAt(now),
            focusedMsDone = done,
            nextBlock = s.block
        )
    }

    /** Phone turned face down: the break countdown starts / continues. */
    fun phoneFaceDown(now: Long): Session = updateBreakTimer { it.start(now) }

    /** Phone picked up: the break countdown pauses. */
    fun phonePickedUp(now: Long): Session = updateBreakTimer { it.pause(now) }

    /** "Skip": no refill, energy stays where it is, and the next focus block starts right away. */
    fun skipBreak(now: Long): Session {
        val s = state as? SessionState.Break ?: return this
        return copy(skippedBreaks = skippedBreaks + s.afterFocus).beginFocus(block = s.afterFocus + 1, now = now)
    }

    /**
     * Mission done before the break timer ended: the break counts as taken (energy refills like a
     * normal break) and we go to "Break finished". "Back to focus" then starts the next block.
     */
    fun finishBreak(now: Long): Session {
        val s = state as? SessionState.Break ?: return this
        return copy(
            state = SessionState.BreakFinished(nextBlock = s.afterFocus + 1),
            energy = Energy.afterBreak(s.afterFocus, plan.longEvery),
            breaksTaken = breaksTaken + 1
        )
    }

    /**
     * Call this regularly (e.g. every second). It moves on when a timer has finished:
     * focus done → break (or day complete), break done → break finished.
     */
    fun update(now: Long): Session = when (val s = state) {
        is SessionState.Focus -> if (!s.timer.isDone(now)) this else finishFocus(s)
        is SessionState.Break -> if (!s.timer.isDone(now)) this else copy(
            state = SessionState.BreakFinished(nextBlock = s.afterFocus + 1),
            energy = Energy.afterBreak(s.afterFocus, plan.longEvery),
            breaksTaken = breaksTaken + 1
        )
        else -> this
    }

    // ---------- helpers ----------

    private fun beginFocus(block: Int, now: Long): Session {
        val segment = plan.focusBlock(block)
        val timer = Timer(durationMs = segment.minutes * MINUTE_MS).start(now)
        return copy(state = SessionState.Focus(block, startEnergy = energy, timer = timer))
    }

    private fun finishFocus(s: SessionState.Focus): Session {
        val done = focusedMsDone + s.timer.durationMs
        val next = plan.breakAfter(s.block)
        val newState = if (done >= goalMs || next == null) {
            SessionState.DayComplete
        } else {
            // The break waits for the phone to be flipped (timer not started).
            SessionState.Break(s.block, next.kind, Timer(durationMs = next.minutes * MINUTE_MS))
        }
        return copy(state = newState, energy = 0f, focusedMsDone = done)
    }

    private fun updateFocusTimer(change: (Timer) -> Timer): Session {
        val s = state as? SessionState.Focus ?: return this
        return copy(state = s.copy(timer = change(s.timer)))
    }

    private fun updateBreakTimer(change: (Timer) -> Timer): Session {
        val s = state as? SessionState.Break ?: return this
        return copy(state = s.copy(timer = change(s.timer)))
    }
}
