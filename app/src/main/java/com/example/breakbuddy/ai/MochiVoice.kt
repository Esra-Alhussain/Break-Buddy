package com.example.breakbuddy.ai

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice as GeminiVoice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale

/**
 * Mochi's voice. Speaks in every phone mode; only the 🔊/🔇 button or the Settings switch turns it off.
 * 1. Natural voice: Gemini's speech model (cloud) turns the line into a human-sounding recording.
 * 2. Backup (offline / slow / error): the phone's own text-to-speech, best voice installed.
 */
@OptIn(PublicPreviewAPI::class) // Gemini speech output is a preview Firebase feature
object MochiVoice {
    private const val TAG = "MochiVoice"
    private const val GOOGLE_TTS = "com.google.android.tts"
    private const val SPEECH_MODEL = "gemini-3.8-flash-lite-tts" // fast natural speech
    private const val GEMINI_VOICE = "Leda" // youthful and warm, fits a small red panda
    private const val CLOUD_TIMEOUT_MS = 8_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var player: MediaPlayer? = null

    private val speechModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = SPEECH_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = GeminiVoice(GEMINI_VOICE), languageCode = "en-US")
            }
        )
    }

    // Backup: the phone's text-to-speech
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null // a line that arrived before the phone voice was ready

    fun speak(context: Context, text: String) {
        val spoken = stripEmojis(text)
        if (spoken.isBlank()) return
        stop()
        val appContext = context.applicationContext
        job = scope.launch {
            val wav = naturalVoice(spoken)
            if (wav != null) play(appContext, wav) else phoneVoice(appContext, spoken)
        }
    }

    fun stop() {
        job?.cancel()
        pending = null
        player?.run { runCatching { stop() }; release() }
        player = null
        tts?.stop()
    }

    /** Asks Gemini for a recording of the line. Returns WAV bytes, or null if it fails or is too slow. */
    private suspend fun naturalVoice(text: String): ByteArray? = try {
        withTimeout(CLOUD_TIMEOUT_MS) {
            val response = speechModel.generateContent(text)
            val audio = response.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<InlineDataPart>()?.firstOrNull()?.inlineData
            audio?.let { if (isWav(it)) it else pcmToWav(it) } // the docs say WAV; raw PCM gets a header
        }
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) { Log.w(TAG, "Natural voice too slow, using phone voice"); null } else throw e
    } catch (e: Exception) {
        Log.w(TAG, "Natural voice failed, using phone voice", e)
        null
    }

    private suspend fun play(context: Context, wav: ByteArray) {
        val file = File(context.cacheDir, "mochi_line.wav")
        withContext(Dispatchers.IO) { file.writeBytes(wav) }
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            setDataSource(file.path)
            setOnCompletionListener { it.release(); if (player === it) player = null }
            prepare()
            start()
        }
        Log.i(TAG, "Speaking with natural voice (Gemini $GEMINI_VOICE)")
    }

    private fun phoneVoice(appContext: Context, spoken: String) {
        if (!ready) {
            pending = spoken
            init(appContext)
            return
        }
        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "mochi")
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

/** True if the bytes are already a WAV file ("RIFF" header). */
fun isWav(bytes: ByteArray): Boolean =
    bytes.size > 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE"

/** Wraps raw 16-bit mono PCM (24 kHz, what Gemini speech sends) in a 44-byte WAV header so it can be played. */
fun pcmToWav(pcm: ByteArray, sampleRate: Int = 24_000): ByteArray {
    val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt(36 + pcm.size); put("WAVE".toByteArray())
        put("fmt ".toByteArray()); putInt(16); putShort(1) // PCM
        putShort(1) // mono
        putInt(sampleRate); putInt(sampleRate * 2) // byte rate = rate × 1 channel × 2 bytes
        putShort(2); putShort(16) // block align, bits per sample
        put("data".toByteArray()); putInt(pcm.size)
    }.array()
    return header + pcm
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
