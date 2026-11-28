package com.example.breakbuddy.ai

import android.content.Context
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/**
 * Mochi's voice: Android's built-in TextToSpeech (works offline, on the device).
 * Slightly higher pitch + friendly speed. Stays quiet when the phone is on silent or vibrate.
 */
object MochiVoice {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null // a line that arrived before the voice engine was ready

    fun speak(context: Context, text: String) {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) { // silent / vibrate → no voice
            Log.i("MochiVoice", "Skipped: phone is on silent or vibrate")
            return
        }
        val spoken = stripEmojis(text)
        if (spoken.isBlank()) return
        if (!ready) {
            pending = spoken
            init(context.applicationContext)
            return
        }
        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "mochi")
    }

    fun stop() {
        pending = null
        tts?.stop()
    }

    private fun init(appContext: Context) {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            Log.i("MochiVoice", if (status == TextToSpeech.SUCCESS) "Voice engine ready" else "Voice engine failed ($status)")
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            tts?.apply {
                language = Locale.US
                // Prefer a voice that works without internet.
                voices?.filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
                    ?.minByOrNull { it.latency }
                    ?.let { voice = it }
                setPitch(1.35f) // a bit higher: small red panda
                setSpeechRate(1.05f) // friendly, not rushed
            }
            ready = true
            pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "mochi") }
            pending = null
        }
    }
}

/** Removes emojis (and their invisible joiners) so the voice doesn't read "paw prints". */
fun stripEmojis(text: String): String {
    val sb = StringBuilder()
    text.codePoints().forEach { cp ->
        val isEmoji = Character.getType(cp) == Character.OTHER_SYMBOL.toInt() ||
            cp in 0xFE00..0xFE0F || cp == 0x200D || cp in 0x1F3FB..0x1F3FF || cp in 0x1F000..0x1FAFF
        if (!isEmoji) sb.appendCodePoint(cp)
    }
    return sb.toString()
        .replace(Regex("\\s+"), " ")
        .replace(Regex(" ([,.!?;:])"), "$1") // no space left before punctuation
        .trim()
}
