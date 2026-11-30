package com.example.breakbuddy.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareTest {
    @Test
    fun fourSuggestionsPerArea() {
        CareArea.entries.forEach { assertEquals(4, CareSuggestions.forArea(it).size) }
        assertEquals("1 min · every 1 h", CareSuggestions.all.first { it.id == "pets_water" }.detail)
    }

    @Test
    fun meIsAlwaysOn() {
        val s = CareSetup().toggleArea(CareArea.Me)
        assertTrue(CareArea.Me in s.activeAreas)
        assertTrue(CareArea.Pets in s.toggleArea(CareArea.Pets).activeAreas)
    }

    @Test
    fun customMissionIsAddedPickedAndSaved() {
        val s = CareSetup().addCustom("  Water the plants ", CareArea.Home).addCustom("water the plants", CareArea.Home)
        assertEquals(1, s.custom.size)
        assertTrue(s.custom[0].id in s.picked)
        assertTrue(CareArea.Home in s.areas)
        assertEquals(s.custom, CareSetup.decodeCustom(CareSetup.encodeCustom(s.custom)))
    }

    @Test
    fun keywordSorter() {
        assertEquals(CareArea.Pets, CareSorter.byKeywords("Walk the dog"))
        assertEquals(CareArea.People, CareSorter.byKeywords("Call mom"))
        assertEquals(CareArea.Home, CareSorter.byKeywords("Water the plants"))
        assertEquals(CareArea.Me, CareSorter.byKeywords("Play guitar"))
    }

    @Test
    fun missionsOnlyFromActiveAreas() {
        val s = CareSetup(picked = setOf("me_water", "pets_feed"))
        assertEquals(listOf("me_water"), s.missions.map { it.id })
        assertEquals(2, s.toggleArea(CareArea.Pets).missions.size)
    }

    @Test
    fun careCountsPerArea() {
        val c = careCounts(mapOf("care:Pets:Feed" to 2, "care:Me:Stretch" to 1, "Move" to 3))
        assertEquals(2, c[CareArea.Pets])
        assertEquals(1, c[CareArea.Me])
        assertEquals(0, c[CareArea.Home])
    }
}
