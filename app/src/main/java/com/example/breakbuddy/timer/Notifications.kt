package com.example.breakbuddy.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.breakbuddy.MainActivity
import com.example.breakbuddy.R
import com.example.breakbuddy.session.BreakKind
import com.example.breakbuddy.session.Session
import com.example.breakbuddy.session.SessionState
import com.example.breakbuddy.ui.theme.AccentOrange
import androidx.compose.ui.graphics.toArgb

/** The two kinds of notifications: the quiet ongoing timer, and the "Time for a break" alert. */
object Notifications {
    private const val CHANNEL_TIMER = "timer"
    private const val CHANNEL_ALERTS = "alerts"
    const val TIMER_ID = 1
    private const val ALERT_ID = 2

    /** Channels = the notification categories you see in the phone's settings. */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER, "Timer", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the running focus or break timer"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Break reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "\"Time for a break\" with sound when a focus round ends"
                enableVibration(true)
            }
        )
    }

    /** The always-there notification while a timer is in play. Tapping it opens the app. */
    fun timer(context: Context, session: Session, now: Long): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_leaf)
            .setColor(AccentOrange.toArgb())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp(context))

        when (val s = session.state) {
            is SessionState.Focus -> {
                builder.setContentTitle("Focus round ${s.block} of ${session.plan.focusBlocks.size}")
                if (s.timer.isRunning) {
                    // The phone counts down by itself; we only set the end time.
                    builder.setContentText("Mochi's energy is draining…")
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setWhen(now + s.timer.remaining(now))
                        .setShowWhen(true)
                } else {
                    builder.setContentText("Paused. Tap to come back to Mochi.").setShowWhen(false)
                }
            }
            is SessionState.Break -> {
                builder.setContentTitle("Break time 🍃")
                if (s.timer.isRunning) {
                    builder.setContentText("Mochi is resting. Enjoy your break.")
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setWhen(now + s.timer.remaining(now))
                        .setShowWhen(true)
                } else {
                    builder.setContentText("Flip your phone face down to start.").setShowWhen(false)
                }
            }
            else -> builder.setContentTitle("Focus Buddy").setShowWhen(false)
        }
        return builder.build()
    }

    /** Sound + vibration when a timer ends by itself (focus → break / day complete, break → recharged). */
    fun showBreakAlert(context: Context, session: Session) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return // you said no to notifications

        val (title, text) = when (val s = session.state) {
            is SessionState.Break -> {
                val minutes = session.plan.breakAfter(s.afterFocus)?.minutes ?: 0
                val kind = if (s.kind == BreakKind.Long) "long break" else "break"
                "Time for a break 🍃" to "Mochi is sleepy. Take your $minutes-min $kind."
            }
            is SessionState.BreakFinished -> "Mochi is recharged! ⚡" to "Tap when you're ready for the next focus."
            SessionState.DayComplete -> "Day complete 🎋" to "You reached today's goal. Mochi is proud of you!"
            else -> return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_leaf)
            .setColor(AccentOrange.toArgb())
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH) // older Android: sound + pop-up
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        NotificationManagerCompat.from(context).notify(ALERT_ID, notification)
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
