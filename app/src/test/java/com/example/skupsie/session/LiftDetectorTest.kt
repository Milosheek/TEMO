package com.example.skupsie.session

import org.junit.Assert.*
import org.junit.Test

class LiftDetectorTest {
    private class Trace {
        val detector = LiftDetector()
        var time = 0L
        var events = 0
        fun hold(ms: Int, x: Double = 0.0, z: Double = 9.81, noise: Double = 0.0, gyro: Double = 0.0) {
            repeat(ms / 20) {
                time += 20
                val result = detector.sample(time, x + if (it % 2 == 0) noise else -noise, 0.0, z, gyro)
                if (result.lifted) events++
            }
        }
    }
    @Test fun stationaryAndSmallTableVibrationsDoNotCount() {
        val t = Trace()
        t.hold(4000)
        assertEquals(DetectionPhase.ARMED, t.detector.phase)
        t.hold(10000, noise = 0.12)
        assertEquals(0, t.events)
    }
    @Test fun sustainedTiltCountsOnceWhileHeldAndRearmsAfterReturn() {
        val t = Trace()
        t.hold(4000)
        t.hold(3000, x = 9.81, z = 0.0)
        t.hold(10000, x = 9.81, z = 0.0, noise = 0.1)
        assertEquals(1, t.events)
        assertEquals(DetectionPhase.LIFTED, t.detector.phase)
        t.hold(5000)
        assertEquals(DetectionPhase.ARMED, t.detector.phase)
        t.hold(3000, x = 9.81, z = 0.0)
        assertEquals(2, t.events)
    }
    @Test fun briefImpulseDoesNotCount() {
        val t = Trace()
        t.hold(4000)
        t.hold(60, x = 3.0)
        t.hold(4000)
        assertEquals(0, t.events)
    }
    @Test fun movingDuringCalibrationDoesNotArm() {
        val t = Trace()
        t.hold(5000, noise = 3.0, gyro = 1.0)
        assertEquals(DetectionPhase.SETTLING, t.detector.phase)
        assertEquals(0, t.events)
        t.hold(5000)
        assertEquals(DetectionPhase.ARMED, t.detector.phase)
    }
    @Test fun sustainedAccelerationWithoutGyroscopeCounts() {
        val t = Trace()
        t.hold(4000)
        t.hold(2000, noise = 3.0)
        assertEquals(1, t.events)
    }
    @Test fun gapInvalidatesBaselineInsteadOfInventingEvent() {
        val t = Trace()
        t.hold(4000)
        val result = t.detector.sample(t.time + 3000, 9.81, 0.0, 0.0)
        assertTrue(result.gap)
        assertFalse(result.lifted)
        assertEquals(DetectionPhase.SETTLING, result.phase)
    }
    @Test fun duplicateTimestampsAndInvalidNumbersAreIgnored() {
        val d = LiftDetector()
        d.sample(100, 0.0, 0.0, 9.81)
        assertFalse(d.sample(100, 10.0, 0.0, 0.0).lifted)
        assertFalse(d.sample(120, Double.NaN, 0.0, 0.0).lifted)
    }
}
