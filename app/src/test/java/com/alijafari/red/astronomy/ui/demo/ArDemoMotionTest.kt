package com.alijafari.red.astronomy.ui.demo

import com.alijafari.red.astronomy.ar.core.ArObserver
import com.alijafari.red.astronomy.ar.core.ArSkyFrame
import com.alijafari.red.astronomy.ar.core.ArTimeScales
import com.alijafari.red.astronomy.ar.core.M3
import com.alijafari.red.astronomy.domain.TimeMachineState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ArDemoMotionTest {
    @Test fun identityAndReverseAreContinuous() {
        val frame = ArSkyFrame(ArTimeScales.jdUtcFromEpochMillis(1_735_689_600_000L), ArObserver(48.2, 16.37))
        val original = M3.rotX(0.3)
        val zero = ArDemoMotion.cameraInSnapshotFrame(frame.enuFromTod, original, 0.0)
        for (i in 0..8) assertEquals(original[i], zero[i], 1e-12)
        val forward = ArDemoMotion.cameraInSnapshotFrame(frame.enuFromTod, M3.identity(), 3_600_000.0)
        val reverse = ArDemoMotion.cameraInSnapshotFrame(frame.enuFromTod, M3.identity(), -3_600_000.0)
        val product = M3.mul(forward, reverse)
        for (i in 0..8) assertEquals(if (i % 4 == 0) 1.0 else 0.0, product[i], 1e-12)
        assertTrue(M3.orthonormalityError(forward) < 1e-12)
    }

    @Test fun interpolatedEarthRotationTracksTheAstrometryFrame() {
        val epoch = 1_735_689_600_000L
        for (latitude in listOf(-35.0, 0.0, 48.2, 89.0)) {
            val observer = ArObserver(latitude, 16.37)
            val before = ArSkyFrame(ArTimeScales.jdUtcFromEpochMillis(epoch), observer)
            val after = ArSkyFrame(ArTimeScales.jdUtcFromEpochMillis(epoch + 3_600_000L), observer)
            val original = M3.mulVec(before.enuFromGcrs, doubleArrayOf(1.0, 0.0, 0.0))
            val expected = M3.mulVec(after.enuFromGcrs, doubleArrayOf(1.0, 0.0, 0.0))
            val camera = ArDemoMotion.cameraInSnapshotFrame(before.enuFromTod, M3.identity(), 3_600_000.0)
            val moved = M3.mulTVec(camera, original)
            assertTrue("latitude $latitude", (0..2).all { abs(moved[it] - expected[it]) < 0.0001 })
        }
    }

    @Test fun demoEasesInAndOutAndRespectsTimeBounds() {
        val start = 1_735_689_600_000L
        val delta = { t: Double -> ArDemoMotion.simulatedDeltaMs(t, false, start) }
        assertEquals(0.0, delta(-1.0), 0.0)
        assertEquals(5_400_000.0, delta(1.5), 0.001)
        assertEquals(10_800_000.0, delta(3.0), 0.001)
        assertEquals(delta(3.0), delta(4.0), 0.0)
        assertEquals(-delta(1.5), ArDemoMotion.simulatedDeltaMs(1.5, true, start), 0.001)
        assertTrue(delta(0.01) < delta(1.51) - delta(1.5))
        assertEquals(1_000.0, ArDemoMotion.simulatedDeltaMs(3.0, false, TimeMachineState.MAX_TIMESTAMP_MS - 1_000), 0.001)
    }
}
