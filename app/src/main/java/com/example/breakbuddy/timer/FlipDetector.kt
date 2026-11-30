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
 * Tells when the phone lies face down, using only the motion sensor (accelerometer):
 * face down = gravity pulls "out of the back of the screen" (z ≈ −9.8), lying roughly flat.
 *
 * We used to also require the proximity sensor to be covered, but on many phones (e.g. Samsung
 * Galaxy S24) the default "proximity sensor" is a virtual palm sensor that never reports
 * "covered" on a table, so the break never started. The motion sensor alone is reliable.
 *
 * A wake-up version of the sensor is used when the phone has one, so flips are noticed even
 * while the screen is off (the service also holds a CPU wake lock during the break).
 * Face down must hold for 1 second, lifting for 0.5 seconds, so a wobble doesn't start/stop it.
 */
class FlipDetector(context: Context, private val onChange: (faceDown: Boolean) -> Unit) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
        ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var reported: Boolean? = null // last position we told about
    private var candidate: Boolean? = null // position we're waiting on
    private var candidateSince = 0L
    private var smooth: FloatArray? = null // gently smoothed x, y, z

    val isAvailable: Boolean get() = accelerometer != null

    fun start() {
        Log.d(TAG, accelerometer?.let { "listening for flips with ${it.name} (wake-up: ${it.isWakeUpSensor})" } ?: "no motion sensor on this phone")
        // No batching delay (last arg 0), so events arrive right away even with the screen off.
        accelerometer?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, 0) }
    }

    fun stop() {
        sensors?.unregisterListener(this)
        reported = null
        candidate = null
        smooth = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        val s = smooth?.also { for (i in 0..2) it[i] += 0.3f * (v[i] - it[i]) } ?: v.copyOf(3).also { smooth = it }
        val (x, y, z) = s
        val now = SystemClock.elapsedRealtime()
        // A "dead zone" between the two, so it doesn't flicker when tilted.
        val position = when {
            z < -7.5f && abs(x) < 4f && abs(y) < 4f -> true // roughly flat, screen down
            z > -4f -> false // lifted / tilted up / screen up
            else -> return
        }
        if (position != candidate) {
            candidate = position
            candidateSince = now
        }
        val hold = if (position) HOLD_DOWN_MS else HOLD_UP_MS
        if (position != reported && now - candidateSince >= hold) {
            Log.d(TAG, (if (position) "face down" else "picked up") + " (x=%.1f y=%.1f z=%.1f)".format(x, y, z))
            reported = position
            onChange(position)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val TAG = "FlipDetector"
        const val HOLD_DOWN_MS = 1000L
        const val HOLD_UP_MS = 500L
    }
}
