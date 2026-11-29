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
 * Tells when the phone lies face down.
 * - Motion sensor (accelerometer): face down = gravity pulls "out of the back of the screen" (z ≈ −9.8),
 *   lying almost flat.
 * - Proximity sensor (next to the earpiece, if the phone has one): must be covered, like when the
 *   screen lies on a table. This stops false starts when the phone is only tilted or held.
 * A position must hold for 1 second before it counts, so a wobble doesn't start/stop the break.
 */
class FlipDetector(context: Context, private val onChange: (faceDown: Boolean) -> Unit) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximity = sensors?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private var reported: Boolean? = null // last position we told about
    private var candidate: Boolean? = null // position we're waiting on
    private var candidateSince = 0L
    private var covered = proximity == null // no proximity sensor → rely on the motion sensor only
    private var last = FloatArray(3)

    val isAvailable: Boolean get() = accelerometer != null

    fun start() {
        Log.d(TAG, if (accelerometer != null) "listening for flips (proximity sensor: ${proximity != null})" else "no motion sensor on this phone")
        accelerometer?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        proximity?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        sensors?.unregisterListener(this)
        reported = null
        candidate = null
        covered = proximity == null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
            // "near" = something closer than the sensor's range (most phones report 0 = near, 5 = far)
            covered = event.values[0] < (proximity?.maximumRange ?: 5f).coerceAtMost(5f)
            evaluate()
            return
        }
        last = event.values.copyOf()
        evaluate()
    }

    private fun evaluate() {
        val (x, y, z) = last
        val now = SystemClock.elapsedRealtime()
        // A "dead zone" between the two, so it doesn't flicker when tilted.
        val position = when {
            z < -8.5f && abs(x) < 3f && abs(y) < 3f && covered -> true // flat, screen down, on the table
            z > -3f || !covered -> false // lifted / screen up / screen not covered
            else -> return
        }
        if (position != candidate) {
            candidate = position
            candidateSince = now
            return
        }
        if (position != reported && now - candidateSince >= HOLD_MS) {
            Log.d(TAG, (if (position) "face down" else "picked up") + " (x=%.1f y=%.1f z=%.1f covered=$covered)".format(x, y, z))
            reported = position
            onChange(position)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val TAG = "FlipDetector"
        const val HOLD_MS = 1000L
    }
}
