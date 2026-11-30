package com.example.breakbuddy.ai

import com.example.breakbuddy.data.Recharge

/** Where a text came from (shown as a small chip). */
enum class AiSource { OnDevice, Cloud, BuiltIn }

data class AiText(val text: String, val source: AiSource)

/** The moments Mochi reacts to with a line (speech bubble + voice). */
enum class MochiEvent { AppOpen, FocusChosen, Start, Pause, Resume, LastFive, BreakStart, IdeaPicked, BreakEnd, DayComplete }

/**
 * Built-in texts, used when the AI isn't available (offline, unsupported phone, error).
 * Gentle, off-screen, no medical claims.
 */
object BuiltInText {

    private val quests: Map<Recharge, List<String>> = mapOf(
        Recharge.Move to listOf(
            "Stand up and do 10 slow shoulder rolls.",
            "Walk to the farthest room in your home and back.",
            "Reach your arms up high, then gently touch your toes."
        ),
        Recharge.FreshAir to listOf(
            "Open a window and take in the air for a minute.",
            "Step outside and find three different sounds.",
            "Stand by a window and look at the farthest thing you can see."
        ),
        Recharge.Snack to listOf(
            "Drink a full glass of water, slowly.",
            "Grab a piece of fruit and enjoy it away from your desk.",
            "Make yourself a warm drink and sip it standing up."
        ),
        Recharge.Calm to listOf(
            "Close your eyes and take 5 slow, deep breaths.",
            "Breathe in for 4 counts, out for 6. Repeat five times.",
            "Sit back, relax your shoulders, and notice three things you can hear."
        ),
        Recharge.Tidy to listOf(
            "Clear one small spot on your desk.",
            "Put away three things that are out of place.",
            "Wipe your desk and line up your pens."
        ),
        Recharge.Family to listOf(
            "Go say hi to someone at home.",
            "Ask someone nearby how their day is going.",
            "Send a kind message to a family member, then put the phone down."
        ),
        Recharge.Pet to listOf(
            "Give your pet a little cuddle.",
            "Play with your pet for a few minutes.",
            "Refill your pet's water bowl and say hello."
        )
    )

    private val general = listOf(
        "Stand up, stretch, and look out of a window for a moment.",
        "Walk around your room once and roll your shoulders.",
        "Drink some water and rest your eyes on something far away."
    )

    /** A built-in quest for an idea. [ideaId] is a Recharge name, or "custom:<text>" for the user's own idea. */
    fun quest(ideaId: String?, ideaName: String?): String {
        val recharge = Recharge.entries.find { it.name == ideaId }
        return when {
            recharge != null -> quests.getValue(recharge).random()
            ideaName != null -> "Take your break for this: $ideaName."
            else -> general.random()
        }
    }

    // {p} = progress in words, e.g. "halfway there"
    private val lines: Map<MochiEvent, List<String>> = mapOf(
        MochiEvent.AppOpen to listOf("Welcome back! Ready to focus?", "Yay, you're here!", "Hello! Ready for a cozy day?"),
        MochiEvent.FocusChosen to listOf("Ooh, good choice!", "I love that. Let's do it together!", "Got it! I'll plan around that."),
        MochiEvent.Start to listOf("Here we go! I'm right beside you.", "Let's start gently.", "One round at a time. Go!"),
        MochiEvent.Pause to listOf("Pausing. We're {p}!", "Take your time. We're {p}.", "Little pause. We're {p}, nice!"),
        MochiEvent.Resume to listOf("Welcome back! Let's keep going.", "And we're off again!", "Back to it, together."),
        MochiEvent.LastFive to listOf("Just 5 more minutes!", "Almost break time. Finish strong!", "5 minutes left, you've got this."),
        MochiEvent.BreakStart to listOf("Break time! Pick what you'd like to do. 🍃", "You earned this! What will you do on your break?", "Bamboo time! Choose something nice below."),
        MochiEvent.IdeaPicked to listOf("Great pick! Enjoy it.", "Ooh, I love that one!", "Perfect choice. Have fun!"),
        MochiEvent.BreakEnd to listOf("I'm all recharged! Thank you.", "That felt great. Ready when you are!", "Full energy again!"),
        MochiEvent.DayComplete to listOf("We did it! Goal reached!", "All bamboo eaten. So proud of you!", "What a day! Rest well tonight.")
    )

    /** Mochi's very first words, right after the welcome screens. */
    const val FIRST_OPEN_LINE = "Hi, I'm Mochi! Let's focus together."

    /**
     * A built-in line for [event] that has a natural recording (and wasn't said recently), or null.
     * Recorded lines are used before asking the AI, so the natural voice is heard at the big moments.
     */
    fun recordedLine(
        event: MochiEvent,
        avoid: Collection<String> = emptyList(),
        progress: String = "on our way",
        hasRecording: (String) -> Boolean
    ): String? = lines.getValue(event)
        .map { it.replace("{p}", progress).replaceFirstChar { c -> c.uppercase() } }
        .filter { it !in avoid && hasRecording(it) }
        .randomOrNull()

    /**
     * A built-in line for [event], not one of the [avoid] lines (recently said) if possible.
     * Lines for which [hasRecording] is true (natural voice in the app) are picked first.
     */
    fun line(
        event: MochiEvent,
        avoid: Collection<String> = emptyList(),
        progress: String = "on our way",
        hasRecording: (String) -> Boolean = { false }
    ): String {
        val all = lines.getValue(event).map { it.replace("{p}", progress).replaceFirstChar { c -> c.uppercase() } }
        val fresh = all.filter { it !in avoid }.ifEmpty { all }
        return fresh.filter(hasRecording).ifEmpty { fresh }.random()
    }

    /** Every built-in line as it can be spoken (Pause lines once per progress phrase). */
    fun allLines(): List<String> = lines.flatMap { (_, list) ->
        list.flatMap { l ->
            if ("{p}" in l) PROGRESS_PHRASES.map { p -> l.replace("{p}", p).replaceFirstChar { it.uppercase() } } else listOf(l)
        }
    }.distinct() + FIRST_OPEN_LINE

    /** The 10 lines recorded first with the natural voice (welcome, start, pause, break start/end, day complete). */
    val FIRST_RECORDINGS = listOf(
        FIRST_OPEN_LINE,
        "Welcome back! Ready to focus?",
        "Yay, you're here!",
        "Here we go! I'm right beside you.",
        "One round at a time. Go!",
        "Take your time. We're halfway there.",
        "Break time! Pick what you'd like to do. 🍃",
        "You earned this! What will you do on your break?",
        "I'm all recharged! Thank you.",
        "Full energy again!",
        "We did it! Goal reached!"
    )
}

/**
 * Cleans what the AI sends back: first non-empty line, no wrapping quotes or "Mochi:" prefix,
 * shortened to [maxChars]. Returns null if nothing usable is left.
 */
fun cleanAiText(raw: String?, maxChars: Int): String? {
    val firstLine = raw?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() } ?: return null
    val text = firstLine
        .replace(Regex("""\*[^*]*\*"""), " ") // stage directions like *yawns*
        .replace("*", "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .removePrefix("Mochi:").trim()
        .trim('"', '“', '”', '\'', '*')
        .trim()
    if (text.isEmpty()) return null
    if (text.length <= maxChars) return text
    // Too long: cut at the last sentence end before the limit, or at a space.
    val cut = text.take(maxChars)
    val end = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf('!'))
    // A whole first sentence reads better than a half sentence, as long as it isn't tiny.
    return if (end >= maxChars / 3) cut.take(end + 1) else cut.substringBeforeLast(' ').trimEnd(',', ';') + "…"
}
