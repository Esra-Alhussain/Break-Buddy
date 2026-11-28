package com.example.breakbuddy.timer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs

/**
 * Tells when the phone lies face down, using the motion sensor (accelerometer).
 * Face down = gravity pulls "out of the back of the screen" (z ≈ −9.8).
 * A position must hold for half a second before it counts, so a wobble doesn't start/stop the break.
 */
class FlipDetector(context: Context, private val onChange: (faceDown: Boolean) -> Unit) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var reported: Boolean? = null // last position we told about
    private var candidate: Boolean? = null // position we're waiting on
    private var candidateSince = 0L

    val isAvailable: Boolean get() = accelerometer != null

    fun start() {
        Log.d("FlipDetector", if (accelerometer != null) "listening for flips" else "no motion sensor on this phone")
        accelerometer?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        sensors?.unregisterListener(this)
        reported = null
        candidate = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val now = SystemClock.elapsedRealtime()
        // A bit of a "dead zone" between the two, so it doesn't flicker when tilted.
        val position = when {
            z < -7f && abs(x) < 4f && abs(y) < 4f -> true // flat, screen down
            z > -3f -> false // lifted / screen up
            else -> return
        }
        if (position != candidate) {
            candidate = position
            candidateSince = now
            return
        }
        if (position != reported && now - candidateSince >= 500) {
            Log.d("FlipDetector", if (position) "face down" else "picked up")
            reported = position
            onChange(position)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
