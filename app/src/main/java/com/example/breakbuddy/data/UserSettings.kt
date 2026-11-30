package com.example.breakbuddy.data

import kotlin.math.ceil

/** What you're focusing on (one choice). */
enum class FocusType(val label: String) {
    Work("Work"),
    Study("Study"),
    Coding("Coding"),
    Creative("Creative project"),
    Other("Something else")
}

/** What helps you recharge (several choices). */
enum class Recharge(val label: String) {
    Move("Move my body"),
    FreshAir("Fresh air"),
    Snack("Snack & water"),
    Calm("Calm & breathe"),
    Tidy("Tidy up"),
    Family("Family time"),
    Pet("Pet time")
}

/** Everything the user can set. The values here are the defaults. */
data class UserSettings(
    val focusMinutes: Int = 25, // 25 or 45
    val shortBreakMinutes: Int = 5, // 5 or 8
    val longBreakMinutes: Int = 15, // 15 or 20
    val longBreakEvery: Int = 3, // 2, 3 or 4 focus blocks
    val dailyGoalHours: Int = 4,
    val focusType: FocusType = FocusType.Work,
    val recharge: Set<Recharge> = setOf(Recharge.Move, Recharge.FreshAir, Recharge.Calm),
    val customFocus: String = "", // typed text when focusType is "Something else"
    val customRecharge: List<String> = emptyList(), // "Add your own" items, in the order added
    val customRechargeOn: Set<String> = emptySet(), // which of those are selected
    val mochiVoice: Boolean = true, // Mochi reads its lines aloud
    val care: CareSetup = CareSetup(), // Care Wheel: areas + chosen missions + own missions
    val careSetupDone: Boolean = false, // "Fill your Care Wheel" finished once
    val onboardingDone: Boolean = false
) {
    companion object {
        val GOAL_RANGE = 1..10 // hours per day
        const val MAX_CUSTOM_LENGTH = 40 // characters for typed-in items
    }

    /** Focus for the AI quest prompt: the typed text if "Something else" was filled in. */
    val focusForAi: String
        get() = customFocus.trim().takeIf { focusType == FocusType.Other && it.isNotEmpty() }
            ?: focusType.label

    /** Recharge ideas for the AI quest prompt: selected chips + selected own items. */
    val rechargeForAi: List<String>
        get() = Recharge.entries.filter { it in recharge }.map { it.label } +
            customRecharge.filter { it in customRechargeOn }
}

/** Adds a typed recharge item (trimmed, max length) and selects it. Ignores empty text and duplicates. */
fun UserSettings.addCustomRecharge(text: String): UserSettings {
    val item = text.trim().take(UserSettings.MAX_CUSTOM_LENGTH)
    if (item.isEmpty()) return this
    val exists = item in customRecharge || Recharge.entries.any { it.label.equals(item, ignoreCase = true) }
    return if (exists) this else copy(customRecharge = customRecharge + item, customRechargeOn = customRechargeOn + item)
}

/** Turns a typed recharge item on or off. */
fun UserSettings.toggleCustomRecharge(item: String): UserSettings =
    copy(customRechargeOn = if (item in customRechargeOn) customRechargeOn - item else customRechargeOn + item)

/** Focus rounds needed to reach the goal (the last one may be shorter). Breaks sit between rounds. */
fun focusRounds(goalHours: Int, focusMinutes: Int): Int =
    ceil(goalHours * 60.0 / focusMinutes).toInt()
