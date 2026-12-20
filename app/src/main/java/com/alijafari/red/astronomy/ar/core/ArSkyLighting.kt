package com.alijafari.red.astronomy.ar.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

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
     * Display sRGB (0..1 per channel) of the sky towards an apparent ENU direction, computed exactly
     * as the GL sky shader does (sky-view LUTs, airglow + zodiacal light, the landscape below the
     * ridgeline, same exposure, Purkinje shift and tone curve). Used by the Canvas fallback when
     * OpenGL ES 3 is unavailable and to composite the Moon against the simulated sky. [tmp] is
     * scratch space (3 doubles). Pass [enuToGcrs] (row-major ENU→GCRS, as [ArSkyGlFrame.enuToGcrs])
     * to get the zodiacal cone at its true place; without the matrix the cone is skipped.
     */
    fun displayColorAt(
        e: Double, n: Double, u: Double, out: DoubleArray,
        tmp: DoubleArray = DoubleArray(3), enuToGcrs: DoubleArray? = null
    ) {
        val elev = asin(u.coerceIn(-1.0, 1.0))
        val az = atan2(e, n)
        if (elev >= ArTerrain.ridgeHeightRad(az)) {
            lutLookup(sunLut, elev, az - sunAzRad, tmp)
            out[0] = tmp[0]; out[1] = tmp[1]; out[2] = tmp[2]
            if (moonScale > 0.0) {
                lutLookup(moonLut, elev, az - moonAzRad, tmp)
                out[0] += tmp[0] * moonScale; out[1] += tmp[1] * moonScale; out[2] += tmp[2] * moonScale
            }
            val altDeg = Math.toDegrees(elev)
            val nb = SkyRenderModel.nightBackgroundLuminance(altDeg, bortle, zenithTransmittance[1])
            out[0] += nb; out[1] += nb; out[2] += nb * 1.08
            // Airglow structure (the green O I layer of long exposures), as the GL sky draws it.
            val ag = 0.10 * airglowStructure(altDeg, cos(az), sin(az)) *
                SkyRenderModel.magArcsec2ToLuminance(SkyRenderModel.NATURAL_ZENITH_MAG_ARCSEC2)
            out[0] += ag * 0.62; out[1] += ag; out[2] += ag * 0.86
            if (enuToGcrs != null) {
                zodiacal(e, n, u, enuToGcrs, tmp)
                out[0] += tmp[0]; out[1] += tmp[1]; out[2] += tmp[2]
            }
        } else {
            // Landscape: the near-horizon sky it stands against, strongly dimmed, then ridged
            // silhouettes, aerial perspective and surface shading (ArTerrain.shadeGround).
            val h0 = Math.toRadians(0.5)
            lutLookup(sunLut, h0, az - sunAzRad, tmp)
            val skyH = doubleArrayOf(tmp[0], tmp[1], tmp[2])
            if (moonScale > 0.0) {
                lutLookup(moonLut, h0, az - moonAzRad, tmp)
                skyH[0] += tmp[0] * moonScale; skyH[1] += tmp[1] * moonScale; skyH[2] += tmp[2] * moonScale
            }
            val nb = SkyRenderModel.nightBackgroundLuminance(0.5, bortle, zenithTransmittance[1])
            val depth = (-elev / Math.toRadians(25.0)).coerceIn(0.0, 1.0)
            val g = GROUND_GAIN * (1.0 - 0.75 * depth)
            val base = doubleArrayOf((skyH[0] + nb) * g, (skyH[1] + nb) * g, (skyH[2] + nb) * g)
            ArTerrain.shadeGround(az, elev, base, skyH, out)
        }
        SkyRenderModel.toneMap(out[0], out[1], out[2], adaptLuminance, out)
    }

    /** Airglow structure (O I 557.7 nm layer), mirroring the GLSL airglowStructure. */
    private fun airglowStructure(altDeg: Double, qx: Double, qy: Double): Double {
        val band = exp(-Math.pow((altDeg - 12.0) / 11.0, 2.0))
        return band * (0.55 + 0.75 * ArTerrain.vnoise(qx * 2.2 + 8.0, qy * 2.2 + 8.0 + altDeg * 0.35))
    }

    /**
     * Zodiacal light (cd/m² per channel) towards an apparent ENU direction, mirroring the GLSL
     * zodiacal(): a warm cone along the ecliptic, strongest towards the Sun, only under a dark sky.
     */
    private fun zodiacal(e: Double, n: Double, u: Double, enuToGcrs: DoubleArray, out: DoubleArray) {
        val g = M3.mulVec(enuToGcrs, doubleArrayOf(e, n, u))
        val ce = cos(sunElevRad); val se = sin(sunElevRad)
        val gsun = M3.mulVec(
            enuToGcrs,
            doubleArrayOf(sin(sunAzRad) * ce, cos(sunAzRad) * ce, se)
        )
        // North ecliptic pole in GCRS (J2000): (0, −sin ε, cos ε), ε = 23.4392911°.
        val beta = asin((g[1] * -0.39777716 + g[2] * 0.91748214).coerceIn(-1.0, 1.0))
        val psi = acos((g[0] * gsun[0] + g[1] * gsun[1] + g[2] * gsun[2]).coerceIn(-1.0, 1.0))
        val lat = exp(-abs(beta) / Math.toRadians(11.0))
        val lon = Math.pow(Math.toRadians(90.0) / max(psi, Math.toRadians(22.0)), 1.1)
        val t = ((sunElevRad - Math.toRadians(-9.0)) / (Math.toRadians(-2.0) - Math.toRadians(-9.0)))
            .coerceIn(0.0, 1.0)
        val vis = 1.0 - t * t * (3.0 - 2.0 * t)
        val lum = SkyRenderModel.magArcsec2ToLuminance(SkyRenderModel.NATURAL_ZENITH_MAG_ARCSEC2) *
            0.5 * lat * lon * vis
        out[0] = lum * 1.06; out[1] = lum; out[2] = lum * 0.86
    }

    companion object {
        /** Fraction of the near-horizon sky radiance returned by the dark landscape below the horizon. */
        const val GROUND_GAIN = 0.16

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
