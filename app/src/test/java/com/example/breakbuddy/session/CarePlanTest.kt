package com.example.breakbuddy.session

import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.CareSuggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarePlanTest {
    // 4h, 25 min focus, 5 / 15 min breaks, long every 3 → 9 breaks, long after 3, 6, 9
    private val day = DayPlan.create(240, 25, 5, 15, 3)
    private val missions = CareSuggestions.all.filter {
        it.id in setOf("me_water", "me_stretch", "people_call", "home_dishes", "home_laundry", "pets_feed", "pets_water")
    }

    private fun areas(slots: Map<Int, String>) = day.breaks.map { b -> missions.first { it.id == slots[b.afterFocus] }.area }

    @Test
    fun everyBreakGetsAMission() {
        val slots = CarePlanner.fallback(day, missions)
        assertEquals(day.breaks.map { it.afterFocus }.toSet(), slots.keys)
    }

    @Test
    fun meAtLeastEveryTwoBreaks() {
        val a = areas(CarePlanner.fallback(day, missions))
        a.zipWithNext().forEach { (x, y) -> assertTrue("two breaks without Me: $a", x == CareArea.Me || y == CareArea.Me) }
    }

    @Test
    fun longMissionsOnlyOnLongBreaks() {
        val slots = CarePlanner.fallback(day, missions)
        day.breaks.filter { it.kind == BreakKind.Short }.forEach { b ->
            assertTrue(missions.first { it.id == slots[b.afterFocus] }.minutes <= b.minutes)
        }
        // Long breaks get the long missions (Call family, Dishes, Laundry) when Me isn't needed.
        val longOnes = day.breaks.filter { it.kind == BreakKind.Long }.map { missions.first { m -> m.id == slots[it.afterFocus] } }
        assertTrue(longOnes.any { it.minutes > 5 })
    }

    @Test
    fun aiAnswerIsRepaired() {
        // AI put Laundry (15 min) on a 5-min break and an unknown id on another: both are fixed.
        val proposed = mapOf(1 to "home_laundry", 2 to "nope", 3 to "home_laundry")
        val slots = CarePlanner.repair(day, missions, proposed)
        assertTrue(slots[1] != "home_laundry")
        assertTrue(slots[2] in missions.map { it.id })
        assertEquals("home_laundry", slots[3])
    }

    @Test
    fun dragMovesAndShifts() {
        val plan = CarePlan(mapOf(1 to "a", 2 to "b", 3 to "c"))
        assertEquals(mapOf(1 to "c", 2 to "a", 3 to "b"), plan.move(3, 1, listOf(1, 2, 3)).slots)
        assertEquals(plan.slots, CarePlan.decodeSlots(CarePlan.encodeSlots(plan.slots)))
    }
}
