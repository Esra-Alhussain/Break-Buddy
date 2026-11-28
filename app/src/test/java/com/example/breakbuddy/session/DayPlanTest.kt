package com.example.breakbuddy.session

import com.example.breakbuddy.data.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayPlanTest {

    @Test
    fun defaults_4h_25min_give10Blocks_9Breaks_lastBlockShorter() {
        val plan = DayPlan.from(UserSettings()) // 4h, 25 min, 5/15, long every 3
        assertEquals(10, plan.focusBlocks.size)
        assertEquals(9, plan.breaks.size)
        assertEquals(15, plan.focusBlocks.last().minutes) // 9 × 25 = 225, + 15 = 240
        assertEquals(240, plan.focusBlocks.sumOf { it.minutes })
    }

    @Test
    fun longBreaks_comeAfterEveryNthBlock() {
        val plan = DayPlan.from(UserSettings())
        val longAfter = plan.breaks.filter { it.kind == BreakKind.Long }.map { it.afterFocus }
        assertEquals(listOf(3, 6, 9), longAfter)
        assertTrue(plan.breaks.filter { it.kind == BreakKind.Long }.all { it.minutes == 15 })
        assertTrue(plan.breaks.filter { it.kind == BreakKind.Short }.all { it.minutes == 5 })
    }

    @Test
    fun segments_alternate_andEndWithFocus() {
        val plan = DayPlan.create(120, 45, 8, 20, 2) // 45, 45, 30
        val types = plan.segments.map { if (it is FocusSegment) "F" else "B" }
        assertEquals(listOf("F", "B", "F", "B", "F"), types)
        assertEquals(listOf(45, 45, 30), plan.focusBlocks.map { it.minutes })
        assertEquals(listOf(BreakKind.Short, BreakKind.Long), plan.breaks.map { it.kind })
        assertEquals(listOf(8, 20), plan.breaks.map { it.minutes })
    }

    @Test
    fun goalThatDividesEvenly_hasNoShortLastBlock() {
        val plan = DayPlan.create(300, 25, 5, 15, 3) // 5h
        assertEquals(12, plan.focusBlocks.size)
        assertEquals(11, plan.breaks.size)
        assertTrue(plan.focusBlocks.all { it.minutes == 25 })
    }
}
