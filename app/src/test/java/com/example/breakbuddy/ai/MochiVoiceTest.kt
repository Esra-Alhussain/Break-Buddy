package com.example.breakbuddy.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class MochiVoiceTest {

    @Test
    fun stripEmojis_removesEmojisButKeepsText() {
        assertEquals("You've got this!", stripEmojis("You've got this! 🐾"))
        assertEquals("Settle in, you've got this.", stripEmojis("Settle in 🍵, you've got this."))
        assertEquals("Nice job!", stripEmojis("Nice job! ⭐️👍🏽"))
        assertEquals("Almost there!", stripEmojis("Almost there!"))
        assertEquals("", stripEmojis("🎉🎋"))
    }
}
