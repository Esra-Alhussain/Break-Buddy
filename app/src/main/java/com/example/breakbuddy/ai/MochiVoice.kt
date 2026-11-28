package com.example.breakbuddy.ai

import android.content.Context
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * Mochi's voice: the phone's built-in text-to-speech (on the device).
 * Speaks in every phone mode; only the 🔊/🔇 button or the Settings switch turns it off.
 * Picks the most natural-sounding English voice installed (Google's engine if available).
 */
object MochiVoice {
    private const val TAG = "MochiVoice"
    private const val GOOGLE_TTS = "com.google.android.tts"

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null // a line that arrived before the voice engine was ready

    fun speak(context: Context, text: String) {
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
        // Google's speech engine usually sounds much more human than the basic one.
        val engine = if (isInstalled(appContext, GOOGLE_TTS)) GOOGLE_TTS else null
        tts = TextToSpeech(appContext, { status ->
            Log.i(TAG, if (status == TextToSpeech.SUCCESS) "Voice engine ready (${engine ?: "phone default"})" else "Voice engine failed ($status)")
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            tts?.apply {
                language = Locale.US
                bestVoice(voices)?.let {
                    voice = it
                    Log.i(TAG, "Voice: ${it.name} (quality ${it.quality})")
                }
                setPitch(1.1f) // just a little brighter, still natural
                setSpeechRate(0.95f) // calm and friendly
            }
            ready = true
            pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "mochi") }
            pending = null
        }, engine)
    }

    /** Highest quality English voice that is installed; voices stored on the phone first (work offline). */
    private fun bestVoice(voices: Set<Voice>?): Voice? = voices.orEmpty()
        .filter { it.locale.language == "en" }
        .filterNot { it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true }
        .sortedWith(
            compareByDescending<Voice> { it.quality }
                .thenBy { it.isNetworkConnectionRequired } // on-device first
                .thenBy { if (it.locale.country == "US") 0 else 1 }
        )
        .firstOrNull()

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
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
