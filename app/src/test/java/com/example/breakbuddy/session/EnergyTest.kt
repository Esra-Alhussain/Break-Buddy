package com.example.breakbuddy.session

import org.junit.Assert.assertEquals
import org.junit.Test

class EnergyTest {

    @Test
    fun focus_drainsInAStraightLineToZero() {
        val block = 25 * 60_000L
        assertEquals(100f, Energy.duringFocus(100f, 0, block), 0.01f)
        assertEquals(50f, Energy.duringFocus(100f, block / 2, block), 0.01f)
        assertEquals(0f, Energy.duringFocus(100f, block, block), 0.01f)
        assertEquals(0f, Energy.duringFocus(100f, block * 2, block), 0.01f) // never below 0
    }

    @Test
    fun focus_drainsFromItsStartingValue() {
        val block = 10 * 60_000L
        assertEquals(42.5f, Energy.duringFocus(85f, block / 2, block), 0.01f)
    }

    @Test
    fun shortBreaks_refill100_85_70_thenLongBreakResets() {
        // long break every 4 blocks
        assertEquals(100f, Energy.afterBreak(1, 4), 0.01f)
        assertEquals(85f, Energy.afterBreak(2, 4), 0.01f)
        assertEquals(70f, Energy.afterBreak(3, 4), 0.01f)
        assertEquals(100f, Energy.afterBreak(4, 4), 0.01f) // long
        assertEquals(100f, Energy.afterBreak(5, 4), 0.01f) // new cycle
        assertEquals(85f, Energy.afterBreak(6, 4), 0.01f)
    }

    @Test
    fun breakKind_longEveryNBlocks() {
        assertEquals(BreakKind.Short, Energy.breakKind(1, 3))
        assertEquals(BreakKind.Short, Energy.breakKind(2, 3))
        assertEquals(BreakKind.Long, Energy.breakKind(3, 3))
        assertEquals(BreakKind.Long, Energy.breakKind(2, 2))
        assertEquals(BreakKind.Long, Energy.breakKind(4, 2))
    }
}
