package com.example.breakbuddy.timer

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.breakbuddy.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Background helper that keeps the timer going while you use other apps.
 * Android lets it live as long as it shows a notification (a "foreground service").
 * It stops itself when no timer is in play (Ready, Break finished, Day complete).
 */
class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var shownKey: String? = null // what the notification shows now (to avoid needless updates)

    // Screen off → auto-pause focus. Screen on → continue (or "Still working?" after 10+ min).
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> SessionController.onScreenOff(now)
                Intent.ACTION_SCREEN_ON -> SessionController.onScreenOn(now)
            }
            refreshNotification()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        SessionController.onTimerFinished = { Notifications.showBreakAlert(this, it) }

        // Every second: move the timer on, update the notification, stop when nothing is running.
        scope.launch {
            while (isActive) {
                SessionController.tick(System.currentTimeMillis())
                if (!SessionController.isActive) {
                    stopSelf()
                    break
                }
                updateBreakHelpers()
                refreshNotification()
                delay(1000)
            }
        }
    }

    // ---------- break: flip detection + staying awake ----------

    private val flipDetector by lazy {
        FlipDetector(this) { faceDown ->
            val now = System.currentTimeMillis()
            if (faceDown) SessionController.onFaceDown(now) else SessionController.onPickedUp(now)
            refreshNotification()
        }
    }
    private var listeningForFlip = false

    // During the whole break (phone face down, screen usually off), keep the CPU awake so
    // flips are noticed and the "Mochi is recharged" sound comes on time.
    // Safety limit: the break time left + 15 minutes, then it lets go by itself.
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusBuddy:break")
            .apply { setReferenceCounted(false) }
    }

    private fun updateBreakHelpers() {
        val brk = SessionController.session.value.state as? SessionState.Break
        if (brk != null && !listeningForFlip) {
            flipDetector.start()
            listeningForFlip = true
        } else if (brk == null && listeningForFlip) {
            flipDetector.stop()
            listeningForFlip = false
        }
        if (brk != null) {
            if (!wakeLock.isHeld) wakeLock.acquire(brk.timer.remaining(System.currentTimeMillis()) + 15 * 60_000L)
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = System.currentTimeMillis()
        val notification = Notifications.timer(this, SessionController.session.value, now)
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notifications.TIMER_ID, notification, type)
        shownKey = null
        refreshNotification()
        // If Android kills the app, the in-memory session is gone, so don't restart an empty service.
        return START_NOT_STICKY
    }

    /** Updates the timer notification only when what it shows changes. */
    private fun refreshNotification() {
        val now = System.currentTimeMillis()
        val session = SessionController.session.value
        val key = when (val s = session.state) {
            // the end time changes after a pause, so it's part of the key (rounded to the second)
            is SessionState.Focus -> "focus-${s.block}-${s.timer.isRunning}-${(now + s.timer.remaining(now)) / 1000}"
            is SessionState.Break -> "break-${s.afterFocus}-${s.timer.isRunning}-${(now + s.timer.remaining(now)) / 1000}"
            else -> "other"
        }
        if (key == shownKey) return
        shownKey = key
        getSystemService(NotificationManager::class.java)
            .notify(Notifications.TIMER_ID, Notifications.timer(this, session, now))
    }

    override fun onDestroy() {
        scope.cancel()
        unregisterReceiver(screenReceiver)
        if (listeningForFlip) flipDetector.stop()
        if (wakeLock.isHeld) wakeLock.release()
        SessionController.onTimerFinished = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        /** Starts the service (safe to call again while it's running). */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, TimerService::class.java))
        }
    }
}
