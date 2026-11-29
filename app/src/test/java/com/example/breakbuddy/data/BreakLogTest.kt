package com.example.breakbuddy.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BreakLogTest {
    private val today = LocalDate.of(2026, 11, 29) // a Sunday

    @Test
    fun record_countsBreaksAndActivities() {
        val log = BreakLog()
            .record(today, completedBreak = true, activities = listOf("Move", "rest"))
            .record(today, completedBreak = false, activities = listOf("Move")) // skipped break: no count
        assertEquals(1, log.day(today).breaks)
        assertEquals(mapOf("Move" to 2, "rest" to 1), log.day(today).activities)
    }

    @Test
    fun encodeDecode_keepsEverything_evenOddIds() {
        val log = BreakLog()
            .record(today, true, listOf("custom:Tea, with=honey|lemon", "Move"))
            .record(today.minusDays(3), true, emptyList())
        assertEquals(log, BreakLog.decode(log.encode()))
    }

    @Test
    fun streak_countsDaysInARow_andTodayWithoutBreaksDoesNotBreakIt() {
        val log = BreakLog()
            .record(today.minusDays(1), true, emptyList())
            .record(today.minusDays(2), true, emptyList())
            .record(today.minusDays(4), true, emptyList())
        assertEquals(2, log.streak(today)) // today empty → counts yesterday and the day before
        assertEquals(3, log.record(today, true, emptyList()).streak(today))
        assertEquals(0, BreakLog().streak(today))
    }

    @Test
    fun week_isMondayToSunday_andActivitiesAddUp() {
        val log = BreakLog()
            .record(today, true, listOf("Move"))
            .record(today.minusDays(2), true, listOf("Move", "rest"))
            .record(today.minusDays(9), true, listOf("rest")) // last week: not counted
        val week = log.weekDays(today)
        assertEquals(LocalDate.of(2026, 11, 23), week.first())
        assertEquals(today, week.last())
        assertEquals(listOf("Move" to 2, "rest" to 1), log.activities(week.first(), today))
    }
}
