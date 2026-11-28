package com.example.breakbuddy.ai

import com.example.breakbuddy.data.Recharge

/** Where a text came from (shown as a small chip). */
enum class AiSource { OnDevice, Cloud, BuiltIn }

data class AiText(val text: String, val source: AiSource)

/** The moments Mochi talks about on Home. */
enum class MochiMoment { Starting, MidFocus, BackFromBreak, NearGoal }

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

    private val lines: Map<MochiMoment, List<String>> = mapOf(
        MochiMoment.Starting to listOf("Let's start gently. I'm right here.", "Ready when you are!", "One round at a time."),
        MochiMoment.MidFocus to listOf("You're doing great. Keep going.", "Nice and steady.", "I'm cheering for you."),
        MochiMoment.BackFromBreak to listOf("Welcome back! Fresh start.", "Recharged and ready!", "That break did us good."),
        MochiMoment.NearGoal to listOf("Almost there!", "So close to today's goal!", "Just a little more, you've got this.")
    )

    /** A built-in line for the moment, never the same as [avoid] (the last line shown). */
    fun line(moment: MochiMoment, avoid: String? = null): String =
        lines.getValue(moment).filter { it != avoid }.random()
}

/**
 * Cleans what the AI sends back: first non-empty line, no wrapping quotes or "Mochi:" prefix,
 * shortened to [maxChars]. Returns null if nothing usable is left.
 */
fun cleanAiText(raw: String?, maxChars: Int): String? {
    val firstLine = raw?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() } ?: return null
    val text = firstLine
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
