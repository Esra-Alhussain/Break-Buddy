package com.example.breakbuddy.ai

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mochi's voice. Speaks in every phone mode; only the 🔊/🔇 button or the Settings switch turns it off.
 * 1. Built-in lines that have a natural recording (made once with Gemini's voice, shipped in
 *    assets/voice) play that recording.
 * 2. Everything else: the phone's own text-to-speech with the best Google voice, tuned to sound cute.
 * Gemini's voice is never called while the app runs; only the debug-only [recordMissing] uses it,
 * to make new recordings for the assets.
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

    /** True while Mochi's voice is actually playing (the screen moves Mochi's mouth). */
    var speaking by mutableStateOf(false)
        private set

    private var onStart: (() -> Unit)? = null // tells the screen "the voice starts now": show the bubble
    private var envelope: FloatArray? = null // loudness of the Gemini recording, one value per 40 ms
    private const val WINDOW_MS = 40

    /**
     * Speaks [text]. [onStart] runs once, the moment the sound starts (or right away if the voice
     * can't speak), so the speech bubble and the voice begin together.
     */
    fun speak(context: Context, text: String, onStart: () -> Unit = {}) {
        val spoken = stripEmojis(text)
        stop(fire = false)
        if (spoken.isBlank()) { onStart(); return }
        this.onStart = onStart
        val appContext = context.applicationContext
        job = scope.launch {
            val wav = shippedRecording(appContext, spoken)
            if (wav != null) play(appContext, wav) else phoneVoice(appContext, spoken)
        }
    }

    fun stop() = stop(fire = true)

    /** [fire]: still show a bubble that was waiting for the voice (e.g. when the voice is muted). */
    private fun stop(fire: Boolean) {
        job?.cancel()
        pending = null
        player?.run { runCatching { stop() }; release() }
        player = null
        tts?.stop()
        speaking = false
        envelope = null
        if (fire) started() else onStart = null
    }

    /** Runs the waiting onStart once. */
    private fun started() {
        val callback = onStart ?: return
        onStart = null
        callback()
    }

    /**
     * How wide Mochi's mouth should be right now: 0 = closed, 1 = wide open.
     * Natural voice: follows the real loudness of the recording at the current play position.
     * Phone voice (we can't hear its sound): a natural-looking talking rhythm.
     */
    fun mouthOpen(): Float {
        if (!speaking) return 0f
        val p = player
        val env = envelope
        if (p != null && env != null) {
            val pos = runCatching { p.currentPosition }.getOrDefault(0)
            return env.getOrElse(pos / WINDOW_MS) { 0f }
        }
        val t = SystemClock.uptimeMillis() / 1000.0
        return (0.45 + 0.55 * sin(t * 15.0) * (0.55 + 0.45 * sin(t * 2.7))).toFloat().coerceIn(0f, 1f)
    }

    // ---------- natural recordings shipped with the app (assets/voice/<name>.wav) ----------

    private var shipped: Set<String> = emptySet()

    /** At app start: see which recordings ship with the app, and get the phone voice ready early. */
    fun prepare(context: Context) {
        val app = context.applicationContext
        shipped = app.assets.list("voice").orEmpty().filter { it.endsWith(".wav") }.toSet()
        Log.i(TAG, "${shipped.size} natural recordings in the app")
        init(app)
    }

    /** File name of a line's recording: a short fingerprint of the exact text. */
    fun recordingName(text: String): String =
        java.security.MessageDigest.getInstance("SHA-1")
            .digest("$GEMINI_VOICE|${stripEmojis(text)}".toByteArray())
            .joinToString("") { "%02x".format(it) } + ".wav"

    /** True if this line has a natural recording in the app. */
    fun hasRecording(text: String): Boolean = recordingName(text) in shipped

    private suspend fun shippedRecording(context: Context, text: String): ByteArray? {
        val name = recordingName(text)
        if (name !in shipped) return null
        return withContext(Dispatchers.IO) { runCatching { context.assets.open("voice/$name").use { it.readBytes() } }.getOrNull() }
            ?.also { Log.i(TAG, "Playing natural recording for: $text") }
    }

    /**
     * DEBUG ONLY: records [lines] that don't have a recording yet with Gemini's voice (one call each,
     * stops at the daily limit) into files/voice on the phone, plus files/voice/index.txt
     * (name → text). tools/pull_voice.sh then copies them into app/src/main/assets/voice.
     */
    suspend fun recordMissing(context: Context, lines: List<String>) {
        val dir = File(context.filesDir, "voice").apply { mkdirs() }
        for (line in lines) {
            val name = recordingName(line)
            if (name in shipped || File(dir, name).exists()) continue
            val wav = naturalVoice(stripEmojis(line)) ?: break // limit reached or offline: try again another day
            withContext(Dispatchers.IO) {
                File(dir, name).writeBytes(wav)
                File(dir, "index.txt").appendText("$name\t$line\n")
            }
            Log.i(TAG, "Recorded natural voice: $line")
        }
    }

    /** After a "quota exceeded" answer, don't ask Gemini again for a while (saves waiting). */
    private var cloudPausedUntil = 0L
    private const val QUOTA_PAUSE_MS = 30 * 60_000L

    /** Asks Gemini for a recording of the line. Returns WAV bytes, or null if it fails or is too slow. */
    private suspend fun naturalVoice(text: String): ByteArray? = if (SystemClock.elapsedRealtime() < cloudPausedUntil) {
        Log.i(TAG, "Natural voice paused (daily limit reached), using phone voice")
        null
    } else try {
        withTimeout(CLOUD_TIMEOUT_MS) {
            val response = speechModel.generateContent(text)
            val audio = response.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<InlineDataPart>()?.firstOrNull()?.inlineData
            audio?.let { if (isWav(it)) it else pcmToWav(it) } // the docs say WAV; raw PCM gets a header
        }
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) { Log.w(TAG, "Natural voice too slow, using phone voice"); null } else throw e
    } catch (e: com.google.firebase.ai.type.QuotaExceededException) {
        cloudPausedUntil = SystemClock.elapsedRealtime() + QUOTA_PAUSE_MS
        Log.w(TAG, "Natural voice: Gemini speech limit reached (free plan = 10 per day). Phone voice for 30 min.")
        null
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
            setOnCompletionListener {
                it.release()
                if (player === it) { player = null; speaking = false; envelope = null }
            }
            prepare()
        }
        envelope = loudness(wav)
        player?.start()
        speaking = true
        started() // bubble appears now, together with the first word
        Log.i(TAG, "Speaking with natural voice (Gemini $GEMINI_VOICE)")
    }

    /** Loudness of 16-bit mono WAV audio, one value (0..1) per 40 ms, scaled so normal speech ≈ 1. */
    private fun loudness(wav: ByteArray): FloatArray? = runCatching {
        var data = 12 // find the "data" chunk after the header
        while (data + 8 <= wav.size && String(wav, data, 4, Charsets.US_ASCII) != "data") {
            data += 8 + java.nio.ByteBuffer.wrap(wav, data + 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        }
        data += 8
        val rate = java.nio.ByteBuffer.wrap(wav, 24, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        val perWindow = rate * WINDOW_MS / 1000
        val samples = (wav.size - data) / 2
        val rms = FloatArray(samples / perWindow) { w ->
            var sum = 0.0
            for (i in 0 until perWindow) {
                val at = data + (w * perWindow + i) * 2
                val v = ((wav[at].toInt() and 0xFF) or (wav[at + 1].toInt() shl 8)).toShort().toDouble()
                sum += v * v
            }
            sqrt(sum / perWindow).toFloat()
        }
        val loud = rms.sorted().let { it[(it.size * 0.9).toInt().coerceAtMost(it.size - 1)] }.coerceAtLeast(1f)
        FloatArray(rms.size) { i -> ((rms[i] / loud - 0.08f) / 0.92f).coerceIn(0f, 1f) }
    }.getOrNull()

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
            if (status != TextToSpeech.SUCCESS) { scope.launch { started() }; return@TextToSpeech }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                // These arrive on a background thread; hop back to the main thread.
                override fun onStart(id: String?) { scope.launch { speaking = true; started() } }
                override fun onDone(id: String?) { scope.launch { speaking = false } }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { scope.launch { speaking = false; started() } }
                override fun onStop(id: String?, interrupted: Boolean) { scope.launch { speaking = false } }
            })
            tts?.apply {
                language = Locale.US
                voices.orEmpty().filter { it.locale.language == "en" }
                    .sortedByDescending { it.quality }.take(8)
                    .forEach { Log.i(TAG, "Available voice: ${it.name} q${it.quality} net=${it.isNetworkConnectionRequired}") }
                bestVoice(voices, isOnline(appContext))?.let {
                    voice = it
                    Log.i(TAG, "Voice: ${it.name} (quality ${it.quality})")
                }
                setPitch(1.25f) // higher: a small, cute red panda
                setSpeechRate(1.0f) // friendly, not slow
            }
            ready = true
            pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "mochi") }
            pending = null
        }, engine)
    }

    /** Highest quality English voice that is installed; voices stored on the phone first (work offline). */
    /**
     * Google voices that sound warm and young, best first. "sfg" is a soft US female voice.
     * The -local version works offline; the -network one only when online.
     */
    private val PREFERRED_VOICES = listOf("en-us-x-sfg-local", "en-us-x-sfg-network", "en-us-x-tpf-local", "en-us-x-tpf-network")

    private fun bestVoice(voices: Set<Voice>?, online: Boolean): Voice? {
        val usable = voices.orEmpty()
            .filter { it.locale.language == "en" }
            .filterNot { it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true }
            .filter { online || !it.isNetworkConnectionRequired }
        PREFERRED_VOICES.forEach { name -> usable.find { it.name == name }?.let { return it } }
        return usable.sortedWith(
            compareByDescending<Voice> { it.quality }
                .thenBy { it.isNetworkConnectionRequired } // on-device first
                .thenBy { if (it.locale.country == "US") 0 else 1 }
        ).firstOrNull()
    }

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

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
