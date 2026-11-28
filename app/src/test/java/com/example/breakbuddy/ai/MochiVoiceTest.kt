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

    @Test
    fun pcmToWav_addsAPlayableHeader() {
        val pcm = ByteArray(480) // 10 ms of silence at 24 kHz, 16-bit mono
        val wav = pcmToWav(pcm)
        assertEquals(44 + 480, wav.size)
        assertEquals(true, isWav(wav))
        assertEquals(false, isWav(pcm))
        // sample rate stored at byte 24 (little endian)
        val rate = (wav[24].toInt() and 0xFF) or ((wav[25].toInt() and 0xFF) shl 8) or ((wav[26].toInt() and 0xFF) shl 16)
        assertEquals(24_000, rate)
    }
}
