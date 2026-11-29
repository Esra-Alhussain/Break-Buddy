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
        SessionController.onTimerFinished = { alerts++ }
        SessionController.tick(10 * min)
        assertEquals(0, alerts)
        SessionController.tick(25 * min)
        assertEquals(1, alerts)
        assertTrue(SessionController.session.value.state is SessionState.Break)
        SessionController.tick(26 * min)
        assertEquals(1, alerts) // only once
    }

    @Test
    fun debugSkip_jumpsToLast5Seconds() {
        SessionController.debugSkipToEnd(1 * min)
        assertEquals(5_000L, focus.timer.remaining(1 * min))
        assertTrue(focus.timer.isRunning)
        SessionController.tick(1 * min + 5_000L)
        assertTrue(SessionController.session.value.state is SessionState.Break)
    }

    // ---------- step 7: break, flip, quest ----------

    private fun goToBreak() = SessionController.tick(25 * min) // block 1 done → break (5 min)

    @Test
    fun flip_startsBreak_liftPauses_breakEndRefillsAndAlerts() {
        var alerts = 0
        goToBreak()
        SessionController.onTimerFinished = { alerts++ }
        SessionController.onFaceDown(26 * min)
        SessionController.onPickedUp(28 * min) // 2 min counted
        SessionController.tick(40 * min)
        assertTrue(SessionController.session.value.state is SessionState.Break)
        SessionController.onFaceDown(40 * min)
        SessionController.tick(43 * min) // 3 more → done
        assertEquals(SessionState.BreakFinished(nextBlock = 2), SessionController.session.value.state)
        assertEquals(1, alerts)
    }

    @Test
    fun pickIdea_worksAfterFlip_andStaysUntilNextBreak() {
        goToBreak()
        SessionController.onFaceDown(26 * min)
        SessionController.onPickedUp(27 * min) // flipped once: New quest is locked…
        assertTrue(SessionController.isQuestLocked)
        assertTrue(SessionController.pickIdea(Quest("Breathe", "Calm"))) // …but picking still works
        assertEquals("Calm", SessionController.quest.value?.ideaId)
        assertTrue(SessionController.quest.value?.picked == true)
        assertFalse(SessionController.pickIdea(Quest("Stretch", "Move"))) // the pick stays
        assertEquals("Calm", SessionController.quest.value?.ideaId)
    }

    @Test
    fun quest_canChangeBeforeFlip_locksAfterFlip() {
        goToBreak()
        assertFalse(SessionController.isQuestLocked)
        SessionController.setQuest(Quest("Stretch", "Move"))
        SessionController.setQuest(Quest("Breathe", "Calm", picked = true))
        assertEquals("Calm", SessionController.quest.value?.ideaId)
        SessionController.onFaceDown(26 * min)
        assertTrue(SessionController.isQuestLocked)
        SessionController.setQuest(Quest("Walk", "FreshAir"))
        assertEquals("Calm", SessionController.quest.value?.ideaId) // locked
    }

    @Test
    fun done_countsOncePerBreak_andNextBreakStartsFresh() {
        goToBreak()
        SessionController.setQuest(Quest("Breathe", "Calm"))
        SessionController.onFaceDown(25 * min)
        SessionController.tick(30 * min) // break finished
        SessionController.markQuestDone()
        SessionController.markQuestDone() // second tap does nothing
        assertEquals(1, SessionController.doneToday.value["Calm"])

        SessionController.act(31 * min) { startFocus(it) }
        SessionController.tick(56 * min) // block 2 done → new break
        assertEquals(null, SessionController.quest.value) // fresh quest, ideas unlocked
        assertFalse(SessionController.questDone.value)
        assertEquals(1, SessionController.doneToday.value["Calm"]) // count kept for today
    }
}
