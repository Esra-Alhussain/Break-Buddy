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
    val onboardingDone: Boolean = false
) {
    companion object {
        val GOAL_RANGE = 1..10 // hours per day
    }
}

/** Focus rounds needed to reach the goal (the last one may be shorter). Breaks sit between rounds. */
fun focusRounds(goalHours: Int, focusMinutes: Int): Int =
    ceil(goalHours * 60.0 / focusMinutes).toInt()
