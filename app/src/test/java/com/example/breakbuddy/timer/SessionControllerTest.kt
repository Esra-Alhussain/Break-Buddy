package com.example.breakbuddy.timer

import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.session.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SessionControllerTest {

    private val min = 60_000L
    private val focus get() = SessionController.session.value.state as SessionState.Focus

    @Before
    fun setUp() {
        SessionController.reset(DayPlan.create(60, 25, 5, 15, 3))
        SessionController.act(0) { startFocus(it) }
    }

    @Test
    fun screenOff_pausesFocus_screenOnSoon_continues() {
        SessionController.onScreenOff(5 * min)
        assertFalse(focus.timer.isRunning)
        SessionController.onScreenOn(8 * min) // 3 min off
        assertTrue(focus.timer.isRunning)
        assertFalse(SessionController.nudge.value)
        assertEquals(5 * min, focus.timer.elapsed(8 * min)) // the 3 minutes off didn't count
    }

    @Test
    fun screenOff10Minutes_asksStillWorking_yesContinues() {
        SessionController.onScreenOff(5 * min)
        SessionController.onScreenOn(16 * min) // 11 min off
        assertTrue(SessionController.nudge.value)
        assertFalse(focus.timer.isRunning) // waits for the answer
        SessionController.answerNudge(stillWorking = true, now = 17 * min)
        assertFalse(SessionController.nudge.value)
        assertTrue(focus.timer.isRunning)
    }

    @Test
    fun nudgeNo_endsTheSession_andKeepsTheMinutes() {
        SessionController.onScreenOff(5 * min)
        SessionController.onScreenOn(20 * min)
        SessionController.answerNudge(stillWorking = false, now = 21 * min)
        val s = SessionController.session.value
        assertSame(SessionState.Ready, s.state)
        assertEquals(5 * min, s.focusedMsDone)
    }

    @Test
    fun manualPause_isNotResumedByScreenOn() {
        SessionController.act(2 * min) { pause(it) }
        SessionController.onScreenOff(3 * min)
        SessionController.onScreenOn(4 * min)
        assertFalse(focus.timer.isRunning)
    }

    @Test
    fun tick_reportsWhenFocusEndsByItself() {
        var alerts = 0
        SessionController.onFocusFinished = { alerts++ }
        SessionController.tick(10 * min)
        assertEquals(0, alerts)
        SessionController.tick(25 * min)
        assertEquals(1, alerts)
        assertTrue(SessionController.session.value.state is SessionState.Break)
        SessionController.tick(26 * min)
        assertEquals(1, alerts) // only once
    }
}
