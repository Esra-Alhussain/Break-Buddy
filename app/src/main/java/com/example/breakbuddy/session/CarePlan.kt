package com.example.breakbuddy.session

import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.Mission

/**
 * Today's Care Wheel plan: which mission goes in which break.
 * [slots] = break (by the focus block before it, like BreakSegment.afterFocus) → mission id.
 * [done] = breaks whose mission was done. [source] = "OnDevice" / "Cloud" / "BuiltIn" (where it was planned).
 * [key] = what the plan was made from (breaks + missions), so we know when to plan again.
 */
data class CarePlan(
    val slots: Map<Int, String>,
    val done: Set<Int> = emptySet(),
    val source: String = "BuiltIn",
    val key: String = ""
) {
    fun missionAt(afterFocus: Int, missions: List<Mission>): Mission? =
        slots[afterFocus]?.let { id -> missions.find { it.id == id } }

    /** Drag to reorder: the mission at break [from] moves to break [to]; the ones between shift by one. */
    fun move(from: Int, to: Int, order: List<Int>): CarePlan {
        val i = order.indexOf(from)
        val j = order.indexOf(to)
        if (i < 0 || j < 0 || i == j) return this
        val ids = order.map { slots[it] }.toMutableList()
        val moved = ids.removeAt(i)
        ids.add(j, moved)
        return copy(slots = order.zip(ids).mapNotNull { (b, id) -> id?.let { b to it } }.toMap())
    }

    fun swap(afterFocus: Int, missionId: String): CarePlan = copy(slots = slots + (afterFocus to missionId))
    fun markDone(afterFocus: Int): CarePlan = copy(done = done + afterFocus)

    /** How many missions were done per area (fills the petals). */
    fun doneCount(area: CareArea, missions: List<Mission>): Int =
        done.count { missionAt(it, missions)?.area == area }

    fun plannedCount(area: CareArea, missions: List<Mission>): Int =
        slots.keys.count { missionAt(it, missions)?.area == area }

    companion object {
        /** A short "fingerprint" of the inputs: if breaks or missions change, the plan is made again. */
        fun keyFor(day: DayPlan, missions: List<Mission>): String =
            day.breaks.joinToString(",") { "${it.afterFocus}${it.kind.name.first()}${it.minutes}" } +
                "|" + missions.joinToString(",") { it.id }

        // Saved as text: "1=me_water;2=pets_feed"
        fun encodeSlots(slots: Map<Int, String>): String = slots.entries.joinToString(";") { "${it.key}=${it.value}" }
        fun decodeSlots(text: String?): Map<Int, String> = text.orEmpty().split(";").mapNotNull {
            val (b, id) = it.split("=").takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            b.toIntOrNull()?.let { n -> n to id }
        }.toMap()
    }
}

/**
 * Puts missions into breaks with Mochi's rules:
 *  - a Me mission at least every 2 breaks,
 *  - repeating missions ("every 1 h") spread out by their repeat time,
 *  - missions longer than a short break only on long breaks (and long breaks prefer them),
 *  - otherwise mix areas and use the least-used mission, never the same one twice in a row.
 * [fallback] is the built-in planner (used when AI fails); [repair] checks and fixes an AI answer.
 */
object CarePlanner {
    fun fallback(day: DayPlan, missions: List<Mission>): Map<Int, String> = plan(day, missions, proposed = emptyMap())

    /** Keeps the AI's choices that follow the rules; fills or fixes the rest with the built-in rules. */
    fun repair(day: DayPlan, missions: List<Mission>, proposed: Map<Int, String>): Map<Int, String> =
        plan(day, missions, proposed)

    private fun plan(day: DayPlan, missions: List<Mission>, proposed: Map<Int, String>): Map<Int, String> {
        if (missions.isEmpty()) return emptyMap()
        val result = mutableMapOf<Int, String>()
        val used = mutableMapOf<String, Int>()
        val areaUsed = mutableMapOf<CareArea, Int>()
        val lastAt = mutableMapOf<String, Int>() // minute of the day a mission was last placed
        val hasMe = missions.any { it.area == CareArea.Me }
        var previousWasMe = true // the first break may be anything
        var previousId: String? = null
        var minute = 0

        for (seg in day.segments) {
            if (seg is FocusSegment) { minute += seg.minutes; continue }
            val b = seg as BreakSegment
            val fits = missions.filter { it.minutes <= b.minutes }.ifEmpty { missions }
            val mustMe = hasMe && !previousWasMe
            fun due(m: Mission) = m.repeatEveryMinutes != null &&
                (lastAt[m.id] == null || minute - lastAt.getValue(m.id) >= m.repeatEveryMinutes)
            fun leastUsed(list: List<Mission>): Mission? = list
                .sortedWith(compareBy<Mission>({ it.id == previousId }, { used[it.id] ?: 0 }, { areaUsed[it.area] ?: 0 }))
                .firstOrNull()

            val ai = proposed[b.afterFocus]?.let { id -> fits.find { it.id == id } }
                ?.takeIf { !mustMe || it.area == CareArea.Me }
            val pick = ai
                ?: (if (mustMe) leastUsed(fits.filter { it.area == CareArea.Me }.sortedByDescending { due(it) })
                    ?: leastUsed(missions.filter { it.area == CareArea.Me }) else null)
                ?: (if (b.kind == BreakKind.Long) leastUsed(fits.filter { it.minutes > shortestBreak(day) }) else null)
                ?: fits.filter { due(it) }.let { leastUsed(it) }
                ?: leastUsed(fits.filter { it.minutes <= shortestBreak(day) }.ifEmpty { fits })!!

            result[b.afterFocus] = pick.id
            used[pick.id] = (used[pick.id] ?: 0) + 1
            areaUsed[pick.area] = (areaUsed[pick.area] ?: 0) + 1
            lastAt[pick.id] = minute
            previousWasMe = pick.area == CareArea.Me
            previousId = pick.id
            minute += b.minutes
        }
        return result
    }

    private fun shortestBreak(day: DayPlan): Int = day.breaks.minOfOrNull { it.minutes } ?: 0
}
