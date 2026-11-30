package com.example.breakbuddy.ui.stats

import com.example.breakbuddy.data.CareArea
import com.example.breakbuddy.data.careCounts
import com.example.breakbuddy.ui.components.CareWheel
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.components.petal
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.BreakLog
import com.example.breakbuddy.ui.components.ideaFor
import com.example.breakbuddy.ui.home.MochiFrame
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.MintSoft
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Stats tab: breaks today, day streak, this week's breaks (bar chart), what you did on breaks
 * (today / this week) and a kind line from Mochi. Everything comes from the saved [log].
 */
@Composable
fun StatsScreen(log: BreakLog, today: LocalDate, modifier: Modifier = Modifier) {
    val week = log.weekDays(today)
    val todayLog = log.day(today)
    val streak = log.streak(today)
    var showWeek by remember { mutableStateOf(false) }
    val activities = if (showWeek) log.activities(week.first(), today) else log.activities(today, today)
    val weekBreaks = week.sumOf { log.day(it).breaks }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Your week", style = MaterialTheme.typography.headlineMedium)

        // Two tiles: breaks today + day streak
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("🍃", todayLog.breaks.toString(), if (todayLog.breaks == 1) "break today" else "breaks today", Modifier.weight(1f))
            StatTile("🔥", streak.toString(), if (streak == 1) "day streak" else "day streak", Modifier.weight(1f))
        }

        // This week: breaks per day
        Card {
            Text("Breaks this week", style = MaterialTheme.typography.titleMedium)
            Text(
                "$weekBreaks ${if (weekBreaks == 1) "break" else "breaks"} so far · tap a bar for the number",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WeekChart(week.map { it to log.day(it).breaks }, today)
        }

        // This week's Care Wheels: one small flower per day (3 care moments in an area = a full petal)
        Card {
            Text("Your week's Care Wheels", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                week.forEach { day ->
                    val counts = careCounts(log.day(day).activities)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CareWheel(
                            fill = counts.mapValues { (_, n) -> (n / 3f).coerceAtMost(1f) },
                            size = 40.dp,
                            modifier = Modifier.alpha(if (day.isAfter(today)) 0.35f else 1f)
                        )
                        Text(
                            day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Care moments per area: today / this week
        Card {
            Text("Care moments", style = MaterialTheme.typography.titleMedium)
            Row(
                Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Segment("Today", selected = !showWeek) { showWeek = false }
                Segment("This week", selected = showWeek) { showWeek = true }
            }
            val counts = careCounts(activities.toMap())
            if (counts.values.sum() == 0) {
                Text(
                    if (showWeek) "Nothing yet this week. Your first care moment is coming 🌸"
                    else "Nothing yet today. Tap Done ✓ on your next break mission 🌸",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                CareArea.entries.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(a.petal), contentAlignment = Alignment.Center) {
                            Icon(a.icon, null, tint = Color(0xFF1D1B17), modifier = Modifier.size(20.dp))
                        }
                        Text(a.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("×${counts[a] ?: 0}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        // A kind line from Mochi
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MintSoft).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MochiFrame(sleepiness = 0f, size = 64.dp)
            Text(mochiLine(todayLog.breaks + todayLog.activities.values.sum(), weekBreaks, streak), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}

/** Mochi's kind line for the Stats screen. [today] = breaks + activities today. */
private fun mochiLine(today: Int, week: Int, streak: Int): String = when {
    streak >= 3 -> "$streak days in a row! Every break counted 🎋"
    today >= 3 -> "Every break counted! I'm so full of bamboo 🎋"
    today > 0 -> "Every break counted! Thank you for resting with me."
    week > 0 -> "A fresh day. One small break is a great start 🍃"
    else -> "Breaks help us both. Let's take one together soon 🍃"
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(2.dp, shape).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun StatTile(emoji: String, value: String, label: String, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.shadow(2.dp, shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(emoji, style = MaterialTheme.typography.titleLarge)
        Text(value, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

/**
 * Monday … Sunday bars (one series: breaks per day). Thin bars with rounded tops on a shared baseline,
 * today in orange, future days as a faint stub. Tap a bar to see its number (today's is always shown).
 */
@Composable
private fun WeekChart(days: List<Pair<LocalDate, Int>>, today: LocalDate) {
    var tapped by remember { mutableStateOf<LocalDate?>(null) }
    val max = (days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(3)
    val barColor = MaterialTheme.colorScheme.secondary
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val baseline = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { (date, count) ->
            val isToday = date == today
            val future = date.isAfter(today)
            val showValue = (isToday || tapped == date) && !future
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { tapped = if (tapped == date) null else date },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (showValue) count.toString() else " ",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                    val barW = 18.dp.toPx()
                    val x = (size.width - barW) / 2
                    val h = if (future || count == 0) 4.dp.toPx() else size.height * count / max
                    val color = when {
                        future || count == 0 -> stubColor
                        isToday -> AccentOrange
                        else -> barColor
                    }
                    // Rounded top (4dp), flat bottom on the baseline
                    val r = 4.dp.toPx().coerceAtMost(h / 2)
                    val top = size.height - h
                    val path = Path().apply {
                        moveTo(x, size.height)
                        lineTo(x, top + r)
                        quadraticTo(x, top, x + r, top)
                        lineTo(x + barW - r, top)
                        quadraticTo(x + barW, top, x + barW, top + r)
                        lineTo(x + barW, size.height)
                        close()
                    }
                    drawPath(path, color)
                    drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                }
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
