package com.alijafari.red.astronomy.ar.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sky light for one instant: the sky-view LUTs lit by the Sun and by the Moon, the dark-sky
 * background (airglow + light pollution) and the eye's adaptation luminance. Shared by the GL sky
 * (as textures + uniforms) and by the Canvas glyphs (star visibility), so both see the same sky.
 */
class ArSkyLighting(
    val sunLut: FloatArray,
    val moonLut: FloatArray,
    /** Multiplier applied to [moonLut] (lunar/solar illuminance ratio). */
    val moonScale: Double,
    val sunElevRad: Double,
    val sunAzRad: Double,
    val moonElevRad: Double,
    val moonAzRad: Double,
    val bortle: Int,
    /** Zenith transmittance (linear RGB) for extinction of the Milky Way in the shader. */
    val zenithTransmittance: DoubleArray,
    /** Log-average luminance of the visible sky (cd/m²): the eye's adaptation level. */
    val adaptLuminance: Double
) {
    /** Sky luminance (cd/m², photopic) towards an apparent ENU direction, Milky Way excluded. */
    fun luminanceAt(e: Double, n: Double, u: Double): Double {
        val elev = asin(u.coerceIn(-1.0, 1.0))
        val az = atan2(e, n)
        val rgb = DoubleArray(3)
        val acc = DoubleArray(3)
        lutLookup(sunLut, elev, az - sunAzRad, rgb)
        acc[0] = rgb[0]; acc[1] = rgb[1]; acc[2] = rgb[2]
        if (moonScale > 0.0) {
            lutLookup(moonLut, elev, az - moonAzRad, rgb)
            for (i in 0..2) acc[i] += rgb[i] * moonScale
        }
        var l = SkyRenderModel.luminance(acc[0], acc[1], acc[2])
        if (elev > 0.0) l += SkyRenderModel.nightBackgroundLuminance(Math.toDegrees(elev), bortle, zenithTransmittance[1])
        return l
    }

    /** Sky surface brightness (V mag/arcsec²) towards an apparent ENU direction. */
    fun magArcsec2At(e: Double, n: Double, u: Double): Double = SkyRenderModel.luminanceToMagArcsec2(luminanceAt(e, n, u))

    /**
     * Display sRGB (0..1 per channel) of the sky towards an apparent ENU direction, Milky Way excluded,
     * computed exactly as the GL sky shader does (sky-view LUTs, airglow + light pollution, the green
     * airglow veil, the dark landscape with its ridge and textured ground below the horizon, same
     * exposure, Purkinje shift and tone curve). Used by the Canvas fallback when OpenGL ES 3 is
     * unavailable. [tmp] is scratch space (3 doubles).
     */
    fun displayColorAt(e: Double, n: Double, u: Double, out: DoubleArray, tmp: DoubleArray = DoubleArray(3)) {
        val elev = asin(u.coerceIn(-1.0, 1.0))
        val az = atan2(e, n)
        // Same ridge line and crest rule as the shader: the sky begins at this azimuth's crest,
        // never below the true horizon. (The fallback's bilinear grid softens the edge the way the
        // shader's explicit crest blend does.)
        val ridge = ridgeAlt(az)
        if (elev >= max(ridge, 0.0)) skyColorAt(elev, az, out, tmp)
        else groundColorAt(elev, az, ridge, out, tmp)
        SkyRenderModel.toneMap(out[0], out[1], out[2], adaptLuminance, out)
    }

    /** The sky above the landscape: LUTs, dark-sky background and the green airglow veil. */
    private fun skyColorAt(elev: Double, az: Double, out: DoubleArray, tmp: DoubleArray) {
        lutLookup(sunLut, elev, az - sunAzRad, tmp)
        out[0] = tmp[0]; out[1] = tmp[1]; out[2] = tmp[2]
        if (moonScale > 0.0) {
            lutLookup(moonLut, elev, az - moonAzRad, tmp)
            out[0] += tmp[0] * moonScale; out[1] += tmp[1] * moonScale; out[2] += tmp[2] * moonScale
        }
        val altDeg = Math.toDegrees(elev)
        val nb = SkyRenderModel.nightBackgroundLuminance(altDeg, bortle, zenithTransmittance[1])
        out[0] += nb; out[1] += nb; out[2] += nb * 1.08
        // The airglow veil (O I 557.7 nm) a few degrees up, as the GL shader draws it.
        val t = (altDeg - 7.0) / 8.5
        val band = SkyRenderModel.magArcsec2ToLuminance(SkyRenderModel.NATURAL_ZENITH_MAG_ARCSEC2) * exp(-t * t)
        out[0] += band * 0.14; out[1] += band * 0.5; out[2] += band * 0.24
    }

    /**
     * The dark landscape: the flat-ground base of the model, textured by noise on the ground plane
     * and hazed towards the crest — the same expressions as the shader's `terrainAt`.
     */
    private fun groundColorAt(elev: Double, az: Double, ridge: Double, out: DoubleArray, tmp: DoubleArray) {
        val h0 = Math.toRadians(0.5)
        lutLookup(sunLut, h0, az - sunAzRad, tmp)
        out[0] = tmp[0]; out[1] = tmp[1]; out[2] = tmp[2]
        if (moonScale > 0.0) {
            lutLookup(moonLut, h0, az - moonAzRad, tmp)
            out[0] += tmp[0] * moonScale; out[1] += tmp[1] * moonScale; out[2] += tmp[2] * moonScale
        }
        val nb = SkyRenderModel.nightBackgroundLuminance(0.5, bortle, zenithTransmittance[1])
        val depth = (-elev / Math.toRadians(25.0)).coerceIn(0.0, 1.0)
        val g = GROUND_GAIN * (1.0 - 0.75 * depth)
        val d = max(ridge - elev, Math.toRadians(0.05))
        val dist = min(1.0 / tan(d), 260.0)
        val gx = sin(az) * dist
        val gy = cos(az) * dist
        // The shader fades each octave against its screen-space footprint; the fallback's coarse
        // grid is the low-pass, so the same fades are taken on distance here.
        val o1 = SkyRenderModel.smoothstep(Math.toRadians(2.0), Math.toRadians(5.0), d)
        val o2 = SkyRenderModel.smoothstep(Math.toRadians(6.0), Math.toRadians(14.0), d)
        val o3 = SkyRenderModel.smoothstep(Math.toRadians(14.0), Math.toRadians(30.0), d)
        val n = (0.5 +
            0.45 * o1 * (vnoise2(gx * 1.1, gy * 1.1) - 0.5) +
            0.35 * o2 * (vnoise2(gx * 5.0, gy * 5.0) - 0.5) +
            0.30 * o3 * (vnoise2(gx * 19.0, gy * 19.0) - 0.5)).coerceIn(0.0, 1.0)
        val shade = 0.68 + 0.60 * n
        val haze = exp(-d / Math.toRadians(3.2)) * 0.5
        val rim = (1.0 - SkyRenderModel.smoothstep(0.0, Math.toRadians(0.6), d)) * 0.35 * GROUND_GAIN
        for (i in 0..2) {
            val skyH = out[i]
            val base = (skyH + nb) * g
            out[i] = base * shade * (1.0 - haze) + skyH * GROUND_GAIN * 1.7 * haze + skyH * rim
        }
    }

    companion object {
        /** Fraction of the near-horizon sky radiance returned by the dark landscape below the horizon. */
        const val GROUND_GAIN = 0.16

        /**
         * Ridge crest for an azimuth, radians above the true horizon — the same integer harmonics as
         * the GL shader's `ridgeAlt`, so the fallback's silhouette meets the GL silhouette.
         */
        private fun ridgeAlt(az: Double): Double {
            val h = 0.58 * sin(az * 2.0 + 1.1) +
                0.37 * sin(az * 3.0 - 2.3) +
                0.22 * sin(az * 5.0 + 4.1) +
                0.13 * sin(az * 8.0 + 0.7) +
                0.07 * sin(az * 13.0 - 1.9)
            return Math.toRadians(0.35 + 1.15 * h)
        }

        /** The shader's `hash21` (Hash without Sine, Dave Hoskins), in doubles. */
        private fun hash21(px: Double, py: Double): Double {
            var x = px * 0.1031
            var y = py * 0.1031
            var z = px * 0.1031
            x -= floor(x); y -= floor(y); z -= floor(z)
            val d = x * (y + 33.33) + y * (z + 33.33) + z * (x + 33.33)
            x += d; y += d; z += d
            val v = (x + y) * z
            return v - floor(v)
        }

        /** The shader's `vnoise2`: smooth value noise on the ground plane. */
        private fun vnoise2(px: Double, py: Double): Double {
            val ix = floor(px)
            val iy = floor(py)
            val fx = px - ix
            val fy = py - iy
            val ux = fx * fx * (3.0 - 2.0 * fx)
            val uy = fy * fy * (3.0 - 2.0 * fy)
            val a = hash21(ix, iy)
            val b = hash21(ix + 1.0, iy)
            val c = hash21(ix, iy + 1.0)
            val d = hash21(ix + 1.0, iy + 1.0)
            return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy
        }

        private fun lutLookup(lut: FloatArray, elev: Double, dAz: Double, out: DoubleArray) {
            val u = abs(AngleUtil.wrapPi(dAz)) / PI * SkyAtmosphere.SKY_LUT_W - 0.5
            val v = SkyAtmosphere.elevationToV(elev) * SkyAtmosphere.SKY_LUT_H - 0.5
            SkyAtmosphere.bilinear(lut, SkyAtmosphere.SKY_LUT_W, SkyAtmosphere.SKY_LUT_H, u, v, out)
        }

        /** Log-average luminance over the upper hemisphere (cos-weighted), including [extra] everywhere. */
        fun logAverage(sun: FloatArray, moon: FloatArray, moonScale: Double, extra: Double): Double {
            var sum = 0.0; var wsum = 0.0
            for (j in 0 until SkyAtmosphere.SKY_LUT_H) {
                val elev = SkyAtmosphere.vToElevation((j + 0.5) / SkyAtmosphere.SKY_LUT_H)
                if (elev <= 0.0) continue
                val w = cos(elev)
                for (i in 0 until SkyAtmosphere.SKY_LUT_W) {
                    val k = (j * SkyAtmosphere.SKY_LUT_W + i) * 3
                    var l = SkyRenderModel.luminance(sun[k].toDouble(), sun[k + 1].toDouble(), sun[k + 2].toDouble())
                    if (moonScale > 0.0) l += moonScale * SkyRenderModel.luminance(moon[k].toDouble(), moon[k + 1].toDouble(), moon[k + 2].toDouble())
                    sum += ln(max(l + extra, 1e-9)) * w
                    wsum += w
                }
            }
            return exp(sum / wsum)
        }
    }
}

/**
 * Builds [ArSkyLighting], re-using the expensive sky-view LUTs while the Sun and Moon have moved by
 * less than a small threshold (the sky changes imperceptibly within 0.1° of solar elevation).
 * Thread-confined: call from one background thread.
 */
class ArSkyLightingBuilder(private val atmosphere: SkyAtmosphere = SkyAtmosphere()) {

    private var lastSunElev = Double.NaN
    private var lastMoonElev = Double.NaN
    private var sunLut: FloatArray? = null
    private var moonLut: FloatArray? = null

    val atmosphereModel: SkyAtmosphere get() = atmosphere

    fun build(sunEnu: DoubleArray, moonEnu: DoubleArray, moonPhaseAngleDeg: Double, observerHeightM: Double, bortle: Int): ArSkyLighting {
        val sunElev = asin(sunEnu[2].coerceIn(-1.0, 1.0))
        val moonElev = asin(moonEnu[2].coerceIn(-1.0, 1.0))
        val hKm = (observerHeightM / 1000.0).coerceIn(0.002, 4.0)
        val sl = sunLut
        val sLut = if (sl == null || lastSunElev.isNaN() || abs(sunElev - lastSunElev) > Math.toRadians(0.1)) {
            atmosphere.buildSkyViewLut(sunElev, hKm).also { sunLut = it; lastSunElev = sunElev }
        } else sl
        val ml = moonLut
        val mLut = if (ml == null || lastMoonElev.isNaN() || abs(moonElev - lastMoonElev) > Math.toRadians(0.3)) {
            atmosphere.buildSkyViewLut(moonElev, hKm).also { moonLut = it; lastMoonElev = moonElev }
        } else ml
        val moonScale = SkyRenderModel.moonToSunIlluminanceRatio(moonPhaseAngleDeg)
        val tz = DoubleArray(3)
        atmosphere.extinctionRgb(PI / 2, hKm, tz)
        val night = SkyRenderModel.nightBackgroundLuminance(60.0, bortle, tz[1])
        val adapt = ArSkyLighting.logAverage(sLut, mLut, moonScale, night + SkyRenderModel.MILKY_WAY_PEAK_LUMINANCE * 0.2)
        return ArSkyLighting(
            sunLut = sLut,
            moonLut = mLut,
            moonScale = moonScale,
            sunElevRad = sunElev,
            sunAzRad = atan2(sunEnu[0], sunEnu[1]),
            moonElevRad = moonElev,
            moonAzRad = atan2(moonEnu[0], moonEnu[1]),
            bortle = bortle,
            zenithTransmittance = tz,
            adaptLuminance = adapt
        )
    }
}
