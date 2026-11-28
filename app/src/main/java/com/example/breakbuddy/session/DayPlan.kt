package com.example.breakbuddy.session

import com.example.breakbuddy.data.UserSettings

/** One piece of the day: a focus block or a break. */
sealed interface Segment {
    val minutes: Int
}

/** Focus block number [index] (1, 2, 3…). The last one can be shorter, so the total matches the goal. */
data class FocusSegment(val index: Int, override val minutes: Int) : Segment

/** The break that comes after focus block [afterFocus]. */
data class BreakSegment(val afterFocus: Int, val kind: BreakKind, override val minutes: Int) : Segment

/**
 * The whole day, in order: focus, break, focus, break, …, focus.
 * There's no break after the last focus block: the day is complete then.
 * This is what the bamboo track will show.
 */
data class DayPlan(
    val goalMinutes: Int,
    val longEvery: Int,
    val segments: List<Segment>
) {
    val focusBlocks: List<FocusSegment> get() = segments.filterIsInstance<FocusSegment>()
    val breaks: List<BreakSegment> get() = segments.filterIsInstance<BreakSegment>()

    fun focusBlock(index: Int): FocusSegment = focusBlocks[index - 1]
    fun breakAfter(focusIndex: Int): BreakSegment? = breaks.find { it.afterFocus == focusIndex }

    companion object {
        fun from(s: UserSettings): DayPlan = create(
            goalMinutes = s.dailyGoalHours * 60,
            focusMinutes = s.focusMinutes,
            shortBreakMinutes = s.shortBreakMinutes,
            longBreakMinutes = s.longBreakMinutes,
            longEvery = s.longBreakEvery
        )

        fun create(
            goalMinutes: Int,
            focusMinutes: Int,
            shortBreakMinutes: Int,
            longBreakMinutes: Int,
            longEvery: Int
        ): DayPlan {
            require(goalMinutes > 0 && focusMinutes > 0 && longEvery > 0)
            val segments = mutableListOf<Segment>()
            var left = goalMinutes
            var index = 1
            while (left > 0) {
                val minutes = minOf(focusMinutes, left)
                segments += FocusSegment(index, minutes)
                left -= minutes
                if (left > 0) { // a break only if more focus follows
                    val kind = Energy.breakKind(index, longEvery)
                    val breakMinutes = if (kind == BreakKind.Long) longBreakMinutes else shortBreakMinutes
                    segments += BreakSegment(index, kind, breakMinutes)
                }
                index++
            }
            return DayPlan(goalMinutes, longEvery, segments)
        }
    }
}
