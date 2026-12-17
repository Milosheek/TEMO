package com.example.skupsie.session

import android.content.Context
import android.hardware.*
import android.os.SystemClock
import kotlin.math.sqrt

interface MotionSource {
    val available: Boolean
    val lastSampleMs: Long
    fun start(): Boolean
    fun stop()
}
class MotionMonitor(context: Context, private val onReading: (DetectionReading) -> Unit) : SensorEventListener, MotionSource {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val detector = LiftDetector()
    private var rotation = 0.0
    private var gyroTime = 0L
    override var lastSampleMs = 0L
        private set
    override val available get() = accelerometer != null
    override fun start(): Boolean {
        lastSampleMs = SystemClock.elapsedRealtime()
        return try {
            val registered = accelerometer?.let { manager.registerListener(this, it, 20_000) } == true
            if (registered) gyro?.let { manager.registerListener(this, it, 20_000) }
            registered
        } catch (_: SecurityException) { stop(); false }
    }
    override fun stop() { manager.unregisterListener(this) }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onSensorChanged(event: SensorEvent) {
        val time = event.timestamp / 1_000_000
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            rotation = sqrt(event.values.take(3).sumOf { it.toDouble() * it })
            gyroTime = time
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            lastSampleMs = SystemClock.elapsedRealtime()
            onReading(detector.sample(time, event.values[0].toDouble(), event.values[1].toDouble(),
                event.values[2].toDouble(), if (time - gyroTime in 0..500) rotation else 0.0))
        }
    }
}
