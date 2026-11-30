package com.example.breakbuddy.ai

import android.util.Log
import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.CareSorter
import com.example.breakbuddy.data.Mission
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.BreakSegment
import com.example.breakbuddy.session.CarePlanner
import com.example.breakbuddy.session.DayPlan
import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ondevice.FirebaseAIOnDevice
import com.google.firebase.ai.ondevice.OnDeviceModelStatus
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Calendar

/**
 * All AI in the app, through Firebase AI Logic hybrid inference:
 * PREFER_ON_DEVICE = Gemini Nano on the phone when it can, cloud Gemini otherwise.
 * Every function always returns something: if the AI fails, a built-in text.
 */
@OptIn(PublicPreviewAPI::class) // on-device inference is an experimental Firebase feature
object MochiAi {
    private const val TAG = "MochiAi"
    private const val CLOUD_MODEL = "gemini-3.5-flash-lite" // fast + cheap, good for short texts
    private const val TIMEOUT_MS = 12_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = CLOUD_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 100
                temperature = 0.9f
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE, maxOutputTokens = 100, temperature = 0.9f)
        )
    }

    // Mochi's lines use a more creative model (higher temperature) than quests, for variety.
    private val lineModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = CLOUD_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 60
                temperature = 1.2f
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE, maxOutputTokens = 60, temperature = 1.2f)
        )
    }

    /** A different mood each time, so Mochi doesn't sound the same. */
    private val lineStyles = listOf(
        "playful and a little silly",
        "cozy and calm",
        "proud of the user",
        "curious, ask a tiny friendly question",
        "with a small bamboo or snack joke",
        "sleepy-cute red panda",
        "cheerful sports-coach energy, but gentle",
        "short and sweet, like a sticky note"
    )

    /** Mochi's last lines (AI or built-in), so it doesn't repeat itself. */
    private val recentLines = ArrayDeque<String>()
    private fun remember(line: String) {
        recentLines.addLast(line)
        while (recentLines.size > 6) recentLines.removeFirst()
    }

    /** At app start: if the phone can run Gemini Nano but hasn't downloaded it yet, start the download. */
    fun prepareOnDeviceModel() {
        scope.launch {
            try {
                val status = FirebaseAIOnDevice.checkStatus()
                val name = when (status) {
                    OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                    OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE (starting download)"
                    OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING (the phone is getting it)"
                    OnDeviceModelStatus.UNAVAILABLE -> "UNAVAILABLE (this phone can't run it; cloud will be used)"
                    else -> status.toString()
                }
                Log.i(TAG, "On-device model status: $name")
                if (status == OnDeviceModelStatus.DOWNLOADABLE) {
                    FirebaseAIOnDevice.download().collect { Log.i(TAG, "Download: $it") }
                }
            } catch (e: Exception) {
                Log.w(TAG, "On-device model check failed (cloud will be used)", e)
            }
        }
    }

    /** One break quest built around one of the user's ideas. Max 2 short sentences. */
    suspend fun quest(
        focus: String,
        ideaId: String?,
        ideaName: String?,
        ideaExample: String?,
        minutesFocusedToday: Int,
        breakMinutes: Int,
        longBreak: Boolean
    ): AiText {
        val idea = if (ideaName != null) "$ideaName (for example: ${ideaExample ?: ideaName})" else "anything relaxing"
        val prompt = """
            You are Mochi, a gentle red panda in a focus app.
            Suggest ONE activity for a ${breakMinutes}-minute ${if (longBreak) "long " else ""}break.
            Build it around this idea: $idea.
            The user is focusing on: $focus. They focused $minutesFocusedToday minutes today. It is ${timeOfDay()}.
            Rules: ONE or two very short sentences, at most 16 words in total. Kind and simple. Away from screens. No medical or health claims. No emojis.
            Reply with only the activity.
        """.trimIndent()
        return ask(prompt, maxChars = 110) ?: AiText(BuiltInText.quest(ideaId, ideaName), AiSource.BuiltIn)
    }

    /** One short line for Mochi's speech bubble, reacting to [event]. Never one of the last 6 lines. */
    suspend fun line(event: MochiEvent, info: TalkInfo): AiText {
        val progress = progressWords(info.minutesFocused, info.goalMinutes)
        // A fitting line with a natural recording? Use it, so Mochi's real voice is heard.
        BuiltInText.recordedLine(event, recentLines, progress, MochiVoice::hasRecording)?.let {
            remember(it)
            return AiText(it, AiSource.BuiltIn)
        }
        val eventText = when (event) {
            MochiEvent.AppOpen -> "the user just opened the app"
            MochiEvent.FocusChosen -> "the user just chose what to focus on today: ${info.focus}. React to that choice"
            MochiEvent.Start -> "the user just started a focus round"
            MochiEvent.Pause -> "the user paused the focus timer. Mention their progress: \"$progress\""
            MochiEvent.Resume -> "the user is continuing after a pause"
            MochiEvent.LastFive -> "only 5 minutes are left in this focus round"
            MochiEvent.BreakStart -> "the focus round is done and a break starts now; announce the break and invite them to pick what they'd like to do on it"
            MochiEvent.IdeaPicked -> "the user just picked this for their break: ${info.pick}. Cheer that choice"
            MochiEvent.BreakEnd -> "the break just ended and Mochi feels recharged"
            MochiEvent.DayComplete -> "the user reached today's focus goal; celebrate warmly"
        }
        val avoid = if (recentLines.isEmpty()) "" else
            "Do not repeat or closely copy any of these earlier lines: ${recentLines.joinToString(" | ")}"
        val prompt = """
            You are Mochi, a warm red panda buddy in a focus app.
            Write ONE short sentence (at most 10 words) to the user. What just happened: $eventText.
            It is ${timeOfDay()}. They are focusing on: ${info.focus}. Progress today: ${info.minutesFocused} of ${info.goalMinutes} minutes ($progress).
            Style this time: ${lineStyles.random()}.
            $avoid
            Rules: friendly and encouraging, no medical or health claims, no hashtags, at most one emoji (never 🐼, Mochi is a red panda).
            Reply with only the sentence.
        """.trimIndent()
        val result = ask(prompt, maxChars = 60, useModel = lineModel) // fits 2 lines in the bubble
            ?.takeIf { it.text !in recentLines }
            ?: AiText(BuiltInText.line(event, avoid = recentLines, progress = progress, hasRecording = MochiVoice::hasRecording), AiSource.BuiltIn)
        remember(result.text)
        return result
    }


    // Low temperature for sorting and planning: we want reliable, structured answers.
    private val planModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = CLOUD_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 400
                temperature = 0.2f
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE, maxOutputTokens = 256, temperature = 0.2f)
        )
    }

    /** "＋ Add your own": Mochi's AI puts the typed task in a care area. Keyword fallback if AI fails. */
    suspend fun sortMission(text: String): Pair<CareArea, AiSource> {
        val prompt = """
            Sort this small break task into exactly one care area.
            ME = caring for yourself (drink, stretch, read, rest, hobbies).
            PEOPLE = family, friends, kids, partner.
            HOME = chores and the house.
            PETS = animals.
            Task: "${text.trim()}"
            Reply with only one word: ME, PEOPLE, HOME or PETS.
        """.trimIndent()
        val answer = askRaw(prompt, planModel)
        val area = answer?.first?.uppercase()?.let { a ->
            when {
                "PEOPLE" in a -> CareArea.People
                "HOME" in a -> CareArea.Home
                "PETS" in a || "PET" in a -> CareArea.Pets
                "ME" in a -> CareArea.Me
                else -> null
            }
        }
        return if (area != null && answer != null) area to answer.second
        else CareSorter.byKeywords(text) to AiSource.BuiltIn
    }


    /**
     * Mochi plans the day: which mission goes in which break. Asks the hybrid model (on device first),
     * then checks and fixes the answer with the built-in rules. If AI fails, the built-in planner decides.
     */
    suspend fun planDay(day: DayPlan, missions: List<Mission>): Pair<Map<Int, String>, AiSource> {
        if (missions.isEmpty() || day.breaks.isEmpty()) return emptyMap<Int, String>() to AiSource.BuiltIn
        val missionLines = missions.mapIndexed { i, m ->
            "M${i + 1}: ${m.name} (${m.area.name.uppercase()}, ${m.minutes} min" +
                (m.repeatEveryMinutes?.let { ", every $it min" } ?: "") + ")"
        }
        var minute = 0
        val breakLines = mutableListOf<String>()
        day.segments.forEach { seg ->
            if (seg is BreakSegment) {
                breakLines += "B${day.breaks.indexOf(seg) + 1}: at $minute min, ${if (seg.kind == BreakKind.Long) "LONG" else "short"} ${seg.minutes} min"
            }
            minute += seg.minutes
        }
        val prompt = """
            You are Mochi, planning small care moments for the breaks of a focus day.
            Missions:
            ${missionLines.joinToString("\n")}
            Breaks:
            ${breakLines.joinToString("\n")}
            Rules: give every break exactly one mission. A ME mission at least every 2 breaks.
            A mission longer than a break only goes on a LONG break; LONG breaks get the longer missions.
            Spread repeating missions out by their repeat time. Mix the areas. Never the same mission twice in a row.
            Reply with only one line like: B1=M2, B2=M5, B3=M1
        """.trimIndent()
        val answer = askRaw(prompt, planModel, timeoutMs = 20_000L)
        val proposed = answer?.first?.let { text ->
            Regex("""B(\d+)\s*[=:]\s*M(\d+)""").findAll(text).mapNotNull { r ->
                val b = day.breaks.getOrNull(r.groupValues[1].toInt() - 1) ?: return@mapNotNull null
                val m = missions.getOrNull(r.groupValues[2].toInt() - 1) ?: return@mapNotNull null
                b.afterFocus to m.id
            }.toMap()
        }.orEmpty()
        // Count it as AI only if the AI placed at least half of the breaks.
        return if (answer != null && proposed.size * 2 >= day.breaks.size) {
            CarePlanner.repair(day, missions, proposed) to answer.second
        } else {
            CarePlanner.fallback(day, missions) to AiSource.BuiltIn
        }
    }

    /** Asks the hybrid model and returns the whole raw answer + where it ran, or null on failure. */
    private suspend fun askRaw(prompt: String, useModel: GenerativeModel, timeoutMs: Long = TIMEOUT_MS): Pair<String, AiSource>? = try {
        withTimeout(timeoutMs) {
            val response = useModel.generateContent(prompt)
            val text = response.text?.trim().takeUnless { it.isNullOrEmpty() } ?: return@withTimeout null
            val source = if (response.inferenceSource == InferenceSource.ON_DEVICE) AiSource.OnDevice else AiSource.Cloud
            Log.i(TAG, "AI raw ($source): $text")
            text to source
        }
    } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "AI timed out")
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "AI failed", e)
        null
    }

    /** Asks the hybrid model. Returns null if it fails, times out, or gives nothing usable. */
    private suspend fun ask(prompt: String, maxChars: Int, useModel: GenerativeModel = model): AiText? = try {
        withTimeout(TIMEOUT_MS) {
            val response = useModel.generateContent(prompt)
            val text = cleanAiText(response.text, maxChars) ?: return@withTimeout null
            val source = if (response.inferenceSource == InferenceSource.ON_DEVICE) AiSource.OnDevice else AiSource.Cloud
            Log.i(TAG, "AI ($source): $text")
            AiText(text, source)
        }
    } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "AI timed out, using built-in text")
        null
    } catch (e: CancellationException) {
        throw e // the screen went away; stop quietly
    } catch (e: Exception) {
        Log.w(TAG, "AI failed, using built-in text", e)
        null
    }

    private fun timeOfDay(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "morning"
        in 12..17 -> "afternoon"
        else -> "evening"
    }
}
