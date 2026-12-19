package com.alijafari.red.astronomy.ui.demo

import com.alijafari.red.astronomy.ar.core.M3
import kotlin.math.PI

/**
 * Demo-only rigid sidereal interpolation between expensive apparent-sky snapshots. This is a
 * presentation approximation: the normal AR/time-machine calculations remain authoritative.
 * [snapshotEnuFromTod] is the true-of-date to ENU rotation at the frozen snapshot epoch.
 */
object ArDemoMotion {
    private const val SIDEREAL_DAY_MS = 86_164_090.5
    const val SIMULATED_MS_PER_SECOND = 3_600_000.0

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
