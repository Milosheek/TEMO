package com.example.skupsie.session

import kotlin.math.*

/** Units: milliseconds, m/s², radians/second, degrees. Tune on physical devices. */
data class DetectionParameters(
    val preparationMs: Long = 4000,
    val stableMs: Long = 2500,
    val confirmationMs: Long = 500,
    val filterSeconds: Double = 0.25,
    val movementAcceleration: Double = 1.4,
    val stableAcceleration: Double = 0.35,
    val movementDegrees: Double = 25.0,
    val returnDegrees: Double = 15.0,
    val movementRotation: Double = 0.8,
    val stableRotation: Double = 0.15,
    val maxSampleGapMs: Long = 2000
)
enum class DetectionPhase { SETTLING, ARMED, LIFTED }
data class DetectionReading(val phase: DetectionPhase, val lifted: Boolean = false, val gap: Boolean = false)

/** A heuristic, not a measurement of height. Gravity reference stays fixed until re-armed. */
class LiftDetector(val parameters: DetectionParameters = DetectionParameters()) {
    var phase = DetectionPhase.SETTLING
        private set
    private var previous: Long? = null
    private var gravity: DoubleArray? = null
    private var reference: DoubleArray? = null
    private var stableSince: Long? = null
    private var movementSince: Long? = null

    fun sample(timeMs: Long, x: Double, y: Double, z: Double, rotation: Double = 0.0): DetectionReading {
        if (!listOf(x, y, z, rotation).all { it.isFinite() }) return DetectionReading(phase)
        val last = previous
        if (last != null && timeMs <= last) return DetectionReading(phase)
        previous = timeMs
        if (last != null && timeMs - last > parameters.maxSampleGapMs) {
            gravity = null; reference = null; stableSince = null; movementSince = null
            phase = DetectionPhase.SETTLING
            return DetectionReading(phase, gap = true)
        }
        val raw = doubleArrayOf(x, y, z)
        val filtered = gravity
        if (filtered == null) { gravity = raw; return DetectionReading(phase) }
        val alpha = exp(-((timeMs - (last ?: timeMs)) / 1000.0) / parameters.filterSeconds)
        for (i in 0..2) filtered[i] = alpha * filtered[i] + (1 - alpha) * raw[i]
        val acceleration = sqrt((0..2).sumOf { (raw[it] - filtered[it]).pow(2) })
        val baseline = reference
        val angle = if (baseline == null) 0.0 else {
            val lengths = sqrt(baseline.sumOf { it * it } * filtered.sumOf { it * it })
            if (lengths < 1.0) 180.0 else Math.toDegrees(acos(
                ((0..2).sumOf { baseline[it] * filtered[it] } / lengths).coerceIn(-1.0, 1.0)))
        }
        val stable = acceleration < parameters.stableAcceleration && rotation < parameters.stableRotation
        when (phase) {
            DetectionPhase.SETTLING, DetectionPhase.LIFTED -> {
                val returned = phase == DetectionPhase.SETTLING || angle < parameters.returnDegrees
                if (stable && returned) {
                    if (stableSince == null) stableSince = timeMs
                    if (timeMs - stableSince!! >= parameters.stableMs) {
                        reference = filtered.copyOf()
                        phase = DetectionPhase.ARMED
                        movementSince = null
                    }
                } else stableSince = null
            }
            DetectionPhase.ARMED -> {
                val moving = acceleration > parameters.movementAcceleration ||
                    angle > parameters.movementDegrees ||
                    (rotation > parameters.movementRotation && acceleration > parameters.stableAcceleration)
                if (moving) {
                    if (movementSince == null) movementSince = timeMs
                    if (timeMs - movementSince!! >= parameters.confirmationMs) {
                        phase = DetectionPhase.LIFTED; stableSince = null
                        return DetectionReading(phase, lifted = true)
                    }
                } else movementSince = null
            }
        }
        return DetectionReading(phase)
    }
}
