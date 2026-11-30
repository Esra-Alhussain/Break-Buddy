package com.example.breakbuddy.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {

    private val min = 60_000L

    // Small day: 1h, 25-min blocks (25, 25, 10), 5/15 breaks, long every 2.
    private val plan = DayPlan.create(goalMinutes = 60, focusMinutes = 25, shortBreakMinutes = 5, longBreakMinutes = 15, longEvery = 2)
    private val start = Session(plan)

    @Test
    fun startsReady_withFullEnergy() {
        assertSame(SessionState.Ready, start.state)
        assertEquals(100f, start.energyAt(0), 0.01f)
    }

    @Test
    fun focus_drainsEnergy_andCountsFocusTime() {
        val s = start.startFocus(now = 0)
        val focus = s.state as SessionState.Focus
        assertEquals(1, focus.block)
        assertEquals(50f, s.energyAt(12 * min + 30_000), 0.01f) // halfway through 25 min
        assertEquals(10 * min, s.focusedMs(10 * min))
    }

    @Test
    fun pause_stopsTheClock_resumeContinues() {
        val paused = start.startFocus(0).pause(10 * min)
        // 30 minutes pass while paused: nothing changes
        assertEquals(10 * min, paused.focusedMs(40 * min))
        assertTrue(paused.update(40 * min).state is SessionState.Focus)
        val resumed = paused.resume(40 * min)
        assertEquals(15 * min, resumed.focusedMs(45 * min))
    }

    @Test
    fun focusEnds_breakWaitsForPhoneFlip_energyZero() {
        val s = start.startFocus(0).update(25 * min)
        val brk = s.state as SessionState.Break
        assertEquals(BreakKind.Short, brk.kind)
        assertFalse(brk.timer.isRunning)
        assertEquals(0f, s.energyAt(25 * min), 0.01f)
        // Waiting without flipping: the break never ends
        assertTrue(s.update(60 * min).state is SessionState.Break)
    }

    @Test
    fun break_countsOnlyWhileFaceDown_thenRefills() {
        var s = start.startFocus(0).update(25 * min) // break: 5 min
        s = s.phoneFaceDown(26 * min).phonePickedUp(28 * min) // 2 min counted
        assertTrue(s.update(40 * min).state is SessionState.Break) // picked up: paused
        s = s.phoneFaceDown(40 * min) // 3 more minutes needed
        assertTrue(s.update(42 * min).state is SessionState.Break)
        s = s.update(43 * min)
        assertEquals(SessionState.BreakFinished(nextBlock = 2), s.state)
        assertEquals(100f, s.energyAt(43 * min), 0.01f) // 1st short break → 100
        assertEquals(1, s.breaksTaken)
    }

    @Test
    fun noAutoStart_nextFocusNeedsATap_andStartsFromRefilledEnergy() {
        var s = start.startFocus(0).update(25 * min).phoneFaceDown(25 * min).update(30 * min)
        assertTrue(s.update(99 * min).state is SessionState.BreakFinished) // stays until tapped
        s = s.startFocus(100 * min)
        val focus = s.state as SessionState.Focus
        assertEquals(2, focus.block)
        assertEquals(100f, focus.startEnergy, 0.01f)
    }

    @Test
    fun skip_keepsEnergy_andStartsNextFocus() {
        var s = start.startFocus(0).update(25 * min)
        s = s.skipBreak(26 * min)
        val focus = s.state as SessionState.Focus
        assertEquals(2, focus.block)
        assertEquals(0f, s.energyAt(26 * min), 0.01f) // stays where it was
        assertEquals(0, s.breaksTaken)
    }

    @Test
    fun fullDay_endsInDayComplete_withoutBreakAfterLastBlock() {
        var t = 0L
        var s = start.startFocus(t)
        // block 1 → short break → block 2 → long break → block 3 (10 min) → done
        t += 25 * min; s = s.update(t)
        assertEquals(BreakKind.Short, (s.state as SessionState.Break).kind)
        s = s.phoneFaceDown(t); t += 5 * min; s = s.update(t).startFocus(t)
        t += 25 * min; s = s.update(t)
        assertEquals(BreakKind.Long, (s.state as SessionState.Break).kind)
        s = s.phoneFaceDown(t); t += 15 * min; s = s.update(t)
        assertEquals(100f, s.energy, 0.01f) // long break → 100
        s = s.startFocus(t)
        t += 10 * min; s = s.update(t)
        assertSame(SessionState.DayComplete, s.state)
        assertEquals(60 * min, s.focusedMs(t))
        assertEquals(2, s.breaksTaken)
    }

    @Test
    fun resetTimer_startsTheBlockAgain_keepsPausedState() {
        val s = start.startFocus(0).pause(10 * min).resetTimer(12 * min)
        val focus = s.state as SessionState.Focus
        assertFalse(focus.timer.isRunning)
        assertEquals(0L, focus.timer.elapsed(20 * min))
        assertEquals(100f, s.energyAt(20 * min), 0.01f)
    }

    @Test
    fun skipBreak_isRemembered_forThePaleLeaf() {
        val s = start.startFocus(0).update(25 * min).skipBreak(25 * min)
        assertEquals(setOf(1), s.skippedBreaks)
        assertEquals(0, s.breaksTaken)
    }

    @Test
    fun endFocus_savesProgress_andReadyRestartsTheSameBlock() {
        var s = start.startFocus(0).update(25 * min).skipBreak(25 * min) // block 2, energy 0
        s = s.endFocus(35 * min) // 10 min into block 2
        assertSame(SessionState.Ready, s.state)
        assertEquals(35 * min, s.focusedMs(35 * min)) // 25 + 10 saved
        s = s.startFocus(40 * min)
        assertEquals(2, (s.state as SessionState.Focus).block)
    }

    @Test
    fun endFocus_reachingTheGoal_completesTheDay() {
        val oneBlock = Session(DayPlan.create(25, 25, 5, 15, 3)).startFocus(0)
        assertSame(SessionState.DayComplete, oneBlock.endFocus(25 * min).state)
    }

    @Test
    fun actionsThatDontFitTheState_areIgnored() {
        assertSame(start, start.pause(0))
        assertSame(start, start.skipBreak(0))
        assertSame(start, start.phoneFaceDown(0))
        val focusing = start.startFocus(0)
        assertSame(focusing, focusing.startFocus(5 * min))
    }

    @Test
    fun missionDoneEarly_finishesBreak_withRefill() {
        val onBreak = start.startFocus(0).update(25 * min)
        val finished = onBreak.finishBreak(26 * min)
        assertEquals(SessionState.BreakFinished(nextBlock = 2), finished.state)
        assertEquals(100f, finished.energy, 0.01f)
        assertEquals(1, finished.breaksTaken)
    }
}
