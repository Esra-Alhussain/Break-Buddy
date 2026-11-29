package com.example.breakbuddy.ai

import com.example.breakbuddy.data.Recharge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInTextTest {

    @Test
    fun clean_takesFirstLine_andRemovesQuotesAndPrefix() {
        assertEquals("Take a short walk.", cleanAiText("\n  \"Take a short walk.\"\nSecond line", 100))
        assertEquals("Keep going!", cleanAiText("Mochi: Keep going!", 100))
    }

    @Test
    fun clean_emptyOrBlank_isNull() {
        assertNull(cleanAiText(null, 100))
        assertNull(cleanAiText("   \n  ", 100))
        assertNull(cleanAiText("\"\"", 100))
    }

    @Test
    fun clean_tooLong_isShortenedNicely() {
        val long = "Stand up and stretch your arms. Then walk to the kitchen and drink a full glass of cold water slowly."
        val result = cleanAiText(long, 60)!!
        assertTrue(result.length <= 61)
        assertEquals("Stand up and stretch your arms.", result) // cut at the sentence end
    }

    @Test
    fun builtIn_hasAQuestForEveryIdea_andForOwnIdeas() {
        Recharge.entries.forEach { assertTrue(BuiltInText.quest(it.name, it.label).isNotBlank()) }
        assertEquals("Take your break for this: Water plants.", BuiltInText.quest("custom:Water plants", "Water plants"))
        assertTrue(BuiltInText.quest(null, null).isNotBlank())
    }

    @Test
    fun builtIn_hasALineForEveryEvent() {
        MochiEvent.entries.forEach { assertTrue(BuiltInText.line(it).isNotBlank()) }
    }

    @Test
    fun builtIn_neverRepeatsTheLastLine() {
        var last: String? = null
        repeat(50) {
            val line = BuiltInText.line(MochiEvent.Start, avoid = listOfNotNull(last))
            assertTrue(line != last)
            last = line
        }
    }

    @Test
    fun firstRecordings_areRealBuiltInLines() {
        val all = BuiltInText.allLines()
        BuiltInText.FIRST_RECORDINGS.forEach { assertTrue("not a built-in line: $it", it in all) }
    }

    @Test
    fun recordedLine_onlyFittingRecordedLines_andNotRecentOnes() {
        val recorded = setOf("Take your time. We're halfway there.", "Yay, you're here!")
        assertEquals("Take your time. We're halfway there.",
            BuiltInText.recordedLine(MochiEvent.Pause, progress = "halfway there", hasRecording = { it in recorded }))
        // Different progress → the recorded pause line doesn't fit
        assertEquals(null, BuiltInText.recordedLine(MochiEvent.Pause, progress = "just getting started", hasRecording = { it in recorded }))
        // Said recently → not again
        assertEquals(null, BuiltInText.recordedLine(MochiEvent.AppOpen, avoid = listOf("Yay, you're here!"), hasRecording = { it in recorded }))
    }

    @Test
    fun builtIn_prefersLinesWithARecording() {
        val recorded = "Full energy again!"
        repeat(10) { assertEquals(recorded, BuiltInText.line(MochiEvent.BreakEnd, hasRecording = { it == recorded })) }
    }

    @Test
    fun clean_removesStageDirections() {
        assertEquals("Let's do a tiny bit of work.", cleanAiText("*Yawns* Let's do a tiny bit of work.", 60))
    }

    @Test
    fun builtIn_pauseLineMentionsProgress() {
        repeat(10) { assertTrue(BuiltInText.line(MochiEvent.Pause, progress = "halfway there").contains("halfway there", ignoreCase = true)) }
    }

    @Test
    fun progressWords_fitTheProgress() {
        assertEquals("halfway there", progressWords(120, 240))
        assertEquals("almost at today's goal", progressWords(220, 240))
        assertEquals("just getting started", progressWords(5, 240))
    }
}
