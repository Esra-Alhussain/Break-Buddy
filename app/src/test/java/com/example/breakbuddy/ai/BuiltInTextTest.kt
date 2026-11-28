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
    fun builtIn_hasALineForEveryMoment() {
        MochiMoment.entries.forEach { assertTrue(BuiltInText.line(it).isNotBlank()) }
    }

    @Test
    fun builtIn_neverRepeatsTheLastLine() {
        var last: String? = null
        repeat(50) {
            val line = BuiltInText.line(MochiMoment.MidFocus, avoid = last)
            assertTrue(line != last)
            last = line
        }
    }
}
