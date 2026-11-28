package com.example.breakbuddy.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.breakbuddy.data.Recharge
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.session.DayPlan
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.ui.components.icon
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.MintSoft
import java.util.Calendar

/**
 * Home tab. Shows whatever state the [session] is in at time [now].
 * Buttons only report taps; BreakBuddyApp changes the session.
 */
@Composable
fun HomeScreen(
    session: Session,
    now: Long,
    settings: UserSettings,
    onStartFocus: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkipBreak: () -> Unit,
    onEditBreakIdeas: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (val state = session.state) {
        SessionState.Ready -> HomeLayout(
            modifier = modifier,
            buttonText = "Start focus",
            onButton = onStartFocus
        ) { ReadyContent(session, settings, onEditBreakIdeas) }

        is SessionState.Focus -> HomeLayout(
            modifier = modifier,
            buttonText = if (state.timer.isRunning) "Pause" else "Resume",
            onButton = if (state.timer.isRunning) onPause else onResume
        ) { FocusContent(session, state, now) }

        // TEMPORARY placeholders so you can keep testing. Real screens: step 7 (break) and step 10 (day complete).
        is SessionState.Break -> HomeLayout(modifier, "Skip break", onSkipBreak) {
            Placeholder("Break time 🎋", "The break screen comes in step 7.")
        }
        is SessionState.BreakFinished -> HomeLayout(modifier, "Start next focus", onStartFocus) {
            Placeholder("Mochi is recharged! ⚡", "")
        }
        SessionState.DayComplete -> HomeLayout(modifier, null, {}) {
            Placeholder("Day complete 🎋", "The full screen comes in step 10.")
        }
    }
}

/** Shared frame: scrollable content, one big button at the bottom. */
@Composable
private fun HomeLayout(
    modifier: Modifier,
    buttonText: String?,
    onButton: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content
        )
        if (buttonText != null) {
            Button(
                onClick = onButton,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text(buttonText, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ReadyContent(session: Session, settings: UserSettings, onEditBreakIdeas: () -> Unit) {
    Text(
        "${greeting()} Ready to focus?",
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center
    )
    MochiFrame(sleepiness = 0f, size = 192.dp)
    BambooTrack(session.plan, progress = 0f, showMarker = false)
    Text("Today's goal: ${formatHours(session.plan.goalMinutes)}", style = MaterialTheme.typography.titleMedium)
    BreakIdeasRow(settings, onEditBreakIdeas)
}

@Composable
private fun FocusContent(session: Session, state: SessionState.Focus, now: Long) {
    val energy = session.energyAt(now)
    val remainingMs = state.timer.remaining(now)

    FocusRing(remaining = remainingMs.toFloat() / state.timer.durationMs) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(22.dp)) // balances the battery, so Mochi stays centered
                // Not played: the frame follows the energy (100 = awake, 0 = asleep).
                MochiFrame(sleepiness = 1f - energy / 100f, size = 128.dp)
                BatteryIcon(energy, Modifier.padding(start = 8.dp))
            }
            Text(formatClock(remainingMs), style = MaterialTheme.typography.displayMedium)
        }
    }
    Text(
        if (state.timer.isRunning) "Mochi's energy is draining…" else "Paused. Mochi is waiting for you.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    BambooTrack(session.plan, progress = session.focusedMs(now).toFloat() / session.goalMs, showMarker = true)
    Text(
        "${formatDuration(session.focusedMs(now))} of ${formatHours(session.plan.goalMinutes)} today",
        style = MaterialTheme.typography.titleMedium
    )
}

/** "Mochi's break ideas for you:" + mint icons of your recharge chips + a pencil that opens Settings. */
@Composable
private fun BreakIdeasRow(settings: UserSettings, onEdit: () -> Unit) {
    val icons: List<ImageVector> =
        Recharge.entries.filter { it in settings.recharge }.map { it.icon } +
            settings.customRecharge.filter { it in settings.customRechargeOn }.map { Icons.Filled.Eco }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "Mochi's break ideas for you:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        icons.take(5).forEach { icon ->
            Box(Modifier.size(24.dp).clip(CircleShape).background(MintSoft), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(14.dp))
            }
        }
        Box(
            Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onEdit),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Edit, contentDescription = "Edit break ideas",
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun Placeholder(title: String, note: String) {
    Spacer(Modifier.height(80.dp))
    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    if (note.isNotEmpty()) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- text helpers ----------

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning!"
    in 12..17 -> "Good afternoon!"
    else -> "Good evening!"
}

/** 18:39 */
private fun formatClock(ms: Long): String {
    val totalSec = (ms + 999) / 1000 // round up, so it shows 25:00 at the start and 00:01 at the end
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}

/** "2h 35m" or "35m" */
private fun formatDuration(ms: Long): String {
    val totalMin = ms / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** "4h" or "4h 30m" */
private fun formatHours(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes / 60}h ${minutes % 60}m"

@Preview(showBackground = true, heightDp = 750)
@Composable
private fun HomeReadyPreview() {
    BreakBuddyTheme {
        HomeScreen(Session(DayPlan.from(UserSettings())), 0, UserSettings(), {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, heightDp = 750)
@Composable
private fun HomeFocusPreview() {
    val session = Session(DayPlan.from(UserSettings())).startFocus(0)
    BreakBuddyTheme {
        HomeScreen(session, 8 * 60_000L, UserSettings(), {}, {}, {}, {}, {})
    }
}
