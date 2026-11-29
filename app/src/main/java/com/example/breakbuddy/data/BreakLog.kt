package com.example.breakbuddy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate

/** One day: how many breaks ran to the end, and how often each break activity was done. */
data class DayLog(val breaks: Int = 0, val activities: Map<String, Int> = emptyMap()) {
    val isEmpty: Boolean get() = breaks == 0 && activities.isEmpty()
}

/**
 * Every day's breaks, by date. Activities are break-idea ids: a chip name ("Move"),
 * "custom:<typed text>", or "rest" (Just rest).
 */
data class BreakLog(val days: Map<LocalDate, DayLog> = emptyMap()) {

    fun day(date: LocalDate): DayLog = days[date] ?: DayLog()

    /** A break ended: count it (if it ran to the end) and add the activities the user did. */
    fun record(date: LocalDate, completedBreak: Boolean, activities: Collection<String>): BreakLog {
        val old = day(date)
        val counts = old.activities.toMutableMap()
        activities.forEach { counts[it] = (counts[it] ?: 0) + 1 }
        val new = DayLog(old.breaks + if (completedBreak) 1 else 0, counts)
        return copy(days = days + (date to new))
    }

    /** Days in a row with at least one break, up to today (today without breaks yet doesn't break it). */
    fun streak(today: LocalDate): Int {
        var d = if (day(today).isEmpty) today.minusDays(1) else today
        var count = 0
        while (!day(d).isEmpty) { count++; d = d.minusDays(1) }
        return count
    }

    /** Monday … Sunday of the week that contains [today]. */
    fun weekDays(today: LocalDate): List<LocalDate> {
        val monday = today.with(DayOfWeek.MONDAY)
        return (0L..6L).map { monday.plusDays(it) }
    }

    /** How often each activity was done from [from] to [to] (both included), most first. */
    fun activities(from: LocalDate, to: LocalDate): List<Pair<String, Int>> {
        val total = mutableMapOf<String, Int>()
        days.filterKeys { !it.isBefore(from) && !it.isAfter(to) }.values.forEach { d ->
            d.activities.forEach { (id, n) -> total[id] = (total[id] ?: 0) + n }
        }
        return total.toList().sortedByDescending { it.second }
    }

    /** Saved as text: one line per day, "2026-11-29|3|Move=2,rest=1" (ids URL-encoded). */
    fun encode(): String = days.toSortedMap().entries.joinToString("\n") { (date, d) ->
        "$date|${d.breaks}|" + d.activities.entries.joinToString(",") { (id, n) -> "${enc(id)}=$n" }
    }

    companion object {
        fun decode(text: String?): BreakLog {
            if (text.isNullOrBlank()) return BreakLog()
            val days = text.lines().mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size != 3) return@mapNotNull null
                runCatching {
                    val acts = parts[2].split(",").filter { it.isNotBlank() }.associate {
                        val (id, n) = it.split("=")
                        dec(id) to n.toInt()
                    }
                    LocalDate.parse(parts[0]) to DayLog(parts[1].toInt(), acts)
                }.getOrNull()
            }.toMap()
            return BreakLog(days)
        }

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")
    }
}

// Its own small file on the phone, next to the settings.
private val Context.breakLogStore: DataStore<Preferences> by preferencesDataStore(name = "break_log")
private val LOG_KEY = stringPreferencesKey("days")

/** Saves and reads the break log (for Stats, the streak and "done today ×N"). */
class BreakLogRepository(context: Context) {
    private val store = context.applicationContext.breakLogStore

    val log: Flow<BreakLog> = store.data.map { BreakLog.decode(it[LOG_KEY]) }

    suspend fun record(date: LocalDate, completedBreak: Boolean, activities: Collection<String>) {
        if (!completedBreak && activities.isEmpty()) return
        store.edit { it[LOG_KEY] = BreakLog.decode(it[LOG_KEY]).record(date, completedBreak, activities).encode() }
    }
}
