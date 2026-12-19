package com.alijafari.red.astronomy.ui.demo

import com.alijafari.red.astronomy.ar.core.M3
import com.alijafari.red.astronomy.domain.TimeMachineState
import kotlin.math.PI

/**
 * Demo-only rigid sidereal interpolation between expensive apparent-sky snapshots. This is a
 * presentation approximation: the normal AR/time-machine calculations remain authoritative.
 * [snapshotEnuFromTod] is the true-of-date to ENU rotation at the frozen snapshot epoch.
 */
object ArDemoMotion {
    private const val SIDEREAL_DAY_MS = 86_164_090.5
    private const val SIMULATED_MS_PER_SECOND = 3_600_000.0
    private const val DURATION_SECONDS = 3.0

    /** Three hours of simulated travel with a gentle start/stop and the real time range respected. */
    fun simulatedDeltaMs(elapsedSeconds: Double, reverse: Boolean, startTimeMs: Long): Double {
        val t = (elapsedSeconds / DURATION_SECONDS).coerceIn(0.0, 1.0)
        val eased = t * t * (3.0 - 2.0 * t)
        val signed = DURATION_SECONDS * SIMULATED_MS_PER_SECOND * eased * if (reverse) -1.0 else 1.0
        return signed.coerceIn(
            (TimeMachineState.MIN_TIMESTAMP_MS - startTimeMs).toDouble(),
            (TimeMachineState.MAX_TIMESTAMP_MS - startTimeMs).toDouble()
        )
    }

    /** Camera attitude in snapshot ENU, equivalent to rotating the frozen sky forward in time. */
    fun cameraInSnapshotFrame(
        snapshotEnuFromTod: DoubleArray,
        deviceToEnu: DoubleArray,
        simulatedDeltaMs: Double
    ): DoubleArray {
        return M3.mul(inverseSkyRotation(snapshotEnuFromTod, simulatedDeltaMs), deviceToEnu)
    }

    /** Current ENU to snapshot ENU, also used for the Milky Way shader lookup. */
    fun inverseSkyRotation(snapshotEnuFromTod: DoubleArray, simulatedDeltaMs: Double): DoubleArray {
        val angle = 2.0 * PI * simulatedDeltaMs / SIDEREAL_DAY_MS
        return M3.mul(
            M3.mul(snapshotEnuFromTod, M3.rotZ(-angle)),
            M3.transpose(snapshotEnuFromTod)
        )
    }
}
