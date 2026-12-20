package com.alijafari.red.astronomy.ar.core

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * The landscape of the camera-off AR sky: a seamless, deterministic ridgeline around the horizon —
 * a band of distant mountains over a nearer, rougher hill line with treeline fuzz — plus the aerial
 * perspective and surface shading of the ground below it.
 *
 * Every formula here is mirrored 1:1 in the GLSL sky ([com.alijafari.red.astronomy.ar.android.ArSkyShaders]):
 * the same noise, the same constants, the same shading. The overlay uses [visibility] so that stars,
 * planets and satellites set behind the very same silhouette the GL sky draws, and
 * [ArSkyLighting.displayColorAt] shades the Canvas fallback identically.
 *
 * Heights are *apparent* elevations (radians) of the silhouette as seen from the observer, so the
 * overlay's apparent places and the shader's view rays agree without refraction bookkeeping.
 */
object ArTerrain {

    /**
     * Far ridgeline (radians, apparent): rolling mountains, 0.15°–1.90°. The large-scale modulation
     * [vnoise] at 0.8 gives whole sectors of the horizon taller massifs; [ridgedFbm] gives the
     * individual peaks and spurs (~10 massifs around the horizon, finer ridges below).
     */
    fun ridgeFarRad(azRad: Double): Double {
        val qx = cos(azRad); val qy = sin(azRad)
        val r = ridgedFbm(qx * 1.7 + 5.2, qy * 1.7 + 5.2)
        val m = vnoise(qx * 0.8 + 2.0, qy * 0.8 + 2.0)
        return Math.toRadians(0.15 + 1.75 * r * (0.62 + 0.38 * m))
    }

    /**
     * Near ridgeline (radians, apparent): rougher hills with treeline fuzz, ~0.02°–1.10°. Where it
     * rises above the far line it occludes it, exactly as a near hill hides a distant mountain.
     */
    fun ridgeNearRad(azRad: Double): Double {
        val qx = cos(azRad); val qy = sin(azRad)
        val r = ridgedFbm(qx * 3.3 + 21.0, qy * 3.3 + 21.0)
        val f = vnoise(qx * 90.0 + 97.0, qy * 90.0 + 97.0)
        return Math.toRadians(0.02 + 1.03 * r + 0.12 * (f - 0.5))
    }

    /** The silhouette: the apparent elevation below which the landscape hides the sky at [azRad]. */
    fun ridgeHeightRad(azRad: Double): Double = max(ridgeFarRad(azRad), ridgeNearRad(azRad))

    /**
     * Visibility (0..1) of something at apparent elevation [elevRad]: 0 behind the ridgeline, 1 in
     * open sky, with a [fadeRad]-wide soft band at the edge — so the Moon sets behind the mountains
     * instead of popping, and a star exactly at the silhouette is half-revealed.
     */
    fun visibility(azRad: Double, elevRad: Double, fadeRad: Double): Double {
        val h = ridgeHeightRad(azRad)
        val t = ((elevRad - (h - fadeRad)) / max(fadeRad, 1e-9)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /** Convenience: visibility from an ENU unit direction (as the overlay holds places). */
    fun visibilityEnu(e: Double, n: Double, u: Double, fadeRad: Double): Double =
        visibility(atan2(e, n), asin(u.coerceIn(-1.0, 1.0)), fadeRad)

    /**
     * Aerial perspective + surface shading of the ground at apparent elevation [elevRad] below the
     * silhouette, applied to the physical ground radiance `base` and the horizon sky radiance
     * `skyH` (3 channels each, written into [out]). Mirrors the GLSL terrain branch exactly.
     */
    fun shadeGround(azRad: Double, elevRad: Double, base: DoubleArray, skyH: DoubleArray, out: DoubleArray) {
        val hF = ridgeFarRad(azRad)
        val hN = ridgeNearRad(azRad)
        val qx = cos(azRad); val qy = sin(azRad)
        val tex = fbm(qx * 7.0 + elevRad * 6.0 + 32.0, qy * 7.0 + elevRad * 6.0 + 32.0)
        val fine = vnoise(qx * 30.0 + elevRad * 40.0 + 128.0, qy * 30.0 + elevRad * 40.0 + 128.0)
        val shade = 0.85 + 0.34 * (tex - 0.5) + 0.12 * (fine - 0.5)
        val dF = hF - elevRad
        val dN = hN - elevRad
        val nearness = smoothstep(0.0, Math.toRadians(0.35), dN)
        val farBand = ((hF - hN) / Math.toRadians(0.2)).coerceIn(0.0, 1.0) * (1.0 - nearness)
        val haze = exp(-max(dF, 0.0) / Math.toRadians(0.9)) * farBand +
            exp(-max(dN, 0.0) / Math.toRadians(0.45)) * nearness
        val mix = haze.coerceIn(0.0, 0.85)
        val rim = exp(-max(dF, 0.0) / Math.toRadians(0.12)) * farBand +
            exp(-max(dN, 0.0) / Math.toRadians(0.08)) * nearness
        for (i in 0..2) {
            val ground = base[i] * shade
            val hazed = skyH[i] * 0.42 + base[i] * 0.55
            out[i] = ground + (hazed - ground) * mix + skyH[i] * 0.15 * rim
        }
    }

    private fun smoothstep(e0: Double, e1: Double, x: Double): Double {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    // ------------------------------------------------------------------------------------------------
    // Value noise, identical to the GLSL in ArSkyShaders (hash21 / vnoise / fbm / ridgedFbm).
    // The lattice input is the azimuth circle (cos az, sin az), so everything wraps seamlessly;
    // lattice coordinates are kept non-negative by the callers' offsets.
    //
    // The lattice hash is INTEGER (bit-identical on every GPU and on the JVM): a float hash (a
    // fract of large products) wraps differently in float32 and double, and the overlay would hide
    // stars at a slightly different silhouette than the GL sky draws. With exact hash values the
    // two silhouettes agree to the rounding of the smooth interpolation (~1e-5 degrees).
    // ------------------------------------------------------------------------------------------------

    private fun hash21(ix: Int, iy: Int): UInt {
        var h = (ix.toUInt() * 1597334677u) xor (iy.toUInt() * 3812015801u)
        h = (h xor (h shr 15)) * 2246822519u
        h = (h xor (h shr 13)) * 3266489917u
        return h xor (h shr 16)
    }

    private fun hashTo01(ix: Int, iy: Int): Double = (hash21(ix, iy) shr 8).toDouble() / 16777216.0

    internal fun vnoise(px: Double, py: Double): Double {
        val ix = floor(px).toInt(); val iy = floor(py).toInt()
        val fx = px - ix; val fy = py - iy
        val ux = fx * fx * (3.0 - 2.0 * fx); val uy = fy * fy * (3.0 - 2.0 * fy)
        val a = hashTo01(ix, iy)
        val b = hashTo01(ix + 1, iy)
        val c = hashTo01(ix, iy + 1)
        val d = hashTo01(ix + 1, iy + 1)
        val lo = a + (b - a) * ux
        val hi = c + (d - c) * ux
        return lo + (hi - lo) * uy
    }

    private fun ridgedFbm(px: Double, py: Double): Double {
        var x = px; var y = py
        var s = 0.0; var a = 0.5; var n = 0.0
        repeat(5) {
            val v = 1.0 - abs(2.0 * vnoise(x, y) - 1.0)
            s += a * v * v
            n += a
            x = x * 2.03 + 7.13; y = y * 2.03 + 3.71
            a *= 0.5
        }
        return s / n
    }

    /** Broad surface variation of the ground (same as the GLSL fbm). */
    private fun fbm(px: Double, py: Double): Double {
        var x = px; var y = py
        var s = 0.0; var a = 0.5; var n = 0.0
        repeat(4) {
            s += a * vnoise(x, y)
            n += a
            x = x * 2.03 + 7.13; y = y * 2.03 + 3.71
            a *= 0.5
        }
        return s / n
    }
}
