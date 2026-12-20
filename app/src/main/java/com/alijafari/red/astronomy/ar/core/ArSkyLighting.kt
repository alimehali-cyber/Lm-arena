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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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
     * airglow band, the zodiacal-light cone, dark landscape below the horizon, same exposure, Purkinje
     * shift and tone curve). Used by the Canvas fallback when OpenGL ES 3 is unavailable and to
     * composite the Moon's disc exactly as the GL sky draws the sky around it. [tmp] is scratch space
     * (3 doubles).
     */
    fun displayColorAt(e: Double, n: Double, u: Double, out: DoubleArray, tmp: DoubleArray = DoubleArray(3)) {
        val elev = asin(u.coerceIn(-1.0, 1.0))
        val az = atan2(e, n)
        if (elev >= 0.0) {
            lutLookup(sunLut, elev, az - sunAzRad, tmp)
            out[0] = tmp[0]; out[1] = tmp[1]; out[2] = tmp[2]
            if (moonScale > 0.0) {
                lutLookup(moonLut, elev, az - moonAzRad, tmp)
                out[0] += tmp[0] * moonScale; out[1] += tmp[1] * moonScale; out[2] += tmp[2] * moonScale
            }
            val altDeg = Math.toDegrees(elev)
            val nb = SkyRenderModel.nightBackgroundLuminance(altDeg, bortle, zenithTransmittance[1])
            out[0] += nb; out[1] += nb; out[2] += nb * 1.08
            // Night-only terms (invisible once the Sun is up), same gate as the GL shader.
            if (sin(sunElevRad) < 0.342) {
                // Airglow band: the OI 557.7 nm layer seen edge-on near the horizon, with the slow
                // azimuthal undulation of gravity waves in the mesosphere, dimmed by extinction —
                // the same term the GL shader adds.
                val band = exp(-max(altDeg, 0.0) / 8.0)
                if (band > 0.02) {
                    val wave = 0.78 + 0.44 * vnoise(3.5 * cos(az) + 47.0, 3.5 * sin(az) + 47.0)
                    val ag = NATURAL_ZENITH_LUMINANCE * 0.85 * band * wave *
                        exp(-0.055 * (kastenYoungAirmass(altDeg) - 1.0))
                    out[0] += 0.40 * ag; out[1] += ag; out[2] += 0.58 * ag
                }
                // Zodiacal light + Gegenschein, extincted per channel like the Milky Way in the shader.
                val zl = zodiacalLuminance(e, n, u)
                if (zl > 0.0) {
                    val x = kastenYoungAirmass(altDeg)
                    out[0] += zl * zenithTransmittance[0].pow(x)
                    out[1] += 0.97 * zl * zenithTransmittance[1].pow(x)
                    out[2] += 0.92 * zl * zenithTransmittance[2].pow(x)
                }
            }
        } else {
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
            out[0] = (out[0] + nb) * g; out[1] = (out[1] + nb) * g; out[2] = (out[2] + nb) * g
        }
        SkyRenderModel.toneMap(out[0], out[1], out[2], adaptLuminance, out)
    }

    /**
     * Zodiacal light + Gegenschein towards an apparent ENU direction, in cd/m² — the same cone the
     * GL shader builds from the J2000 ecliptic. The CPU path has no frame matrix, so the ecliptic
     * plane is approximated by the Sun–Moon great circle (both points lie on the real ecliptic);
     * the pole's sign cancels in |β| and in the longitude difference from the Sun.
     */
    private fun zodiacalLuminance(e: Double, n: Double, u: Double): Double {
        // Sun direction in ENU.
        val sx = sin(sunAzRad) * cos(sunElevRad)
        val sy = cos(sunAzRad) * cos(sunElevRad)
        val sz = sin(sunElevRad)
        // Moon direction in ENU.
        val mx = sin(moonAzRad) * cos(moonElevRad)
        val my = cos(moonAzRad) * cos(moonElevRad)
        val mz = sin(moonElevRad)
        // Plane pole p = s x m (degenerate only in exact Sun–Moon alignment).
        var px = sy * mz - sz * my
        var py = sz * mx - sx * mz
        var pz = sx * my - sy * mx
        val plen = sqrt(px * px + py * py + pz * pz)
        if (plen < 1e-6) return 0.0
        px /= plen; py /= plen; pz /= plen
        // Orthonormal basis of the plane: x towards the Sun, y = p x s.
        var eyx = py * sz - pz * sy
        var eyy = pz * sx - px * sz
        var eyz = px * sy - py * sx
        val eylen = sqrt(eyx * eyx + eyy * eyy + eyz * eyz)
        if (eylen < 1e-9) return 0.0
        eyx /= eylen; eyy /= eylen; eyz /= eylen
        val beta = asin((e * px + n * py + u * pz).coerceIn(-1.0, 1.0))
        val lon = atan2(e * eyx + n * eyy + u * eyz, e * sx + n * sy + u * sz)
        val dLon = abs(AngleUtil.wrapPi(lon))
        val cone = exp(-dLon / 1.35) + 0.5 * exp(-((PI - dLon) / 0.4).pow(2))
        val lat = exp(-(abs(beta) / Math.toRadians(6.0)).pow(1.7))
        return ZODIACAL_PEAK_LUMINANCE * cone * lat
    }

    companion object {
        /** Fraction of the near-horizon sky radiance returned by the dark landscape below the horizon. */
        const val GROUND_GAIN = 0.16

        /** cd/m² of the zodiacal-light cone at its core (≈20.7 V mag/arcsec²), as in the GL shader. */
        private const val ZODIACAL_PEAK_LUMINANCE = 5.5e-5

        /** Natural (airglow + zodiacal + starlight) zenith luminance fed to the airglow band. */
        private val NATURAL_ZENITH_LUMINANCE =
            SkyRenderModel.magArcsec2ToLuminance(SkyRenderModel.NATURAL_ZENITH_MAG_ARCSEC2)

        /** Kasten & Young (1989) air mass, identical to airmass() in the GL shader. */
        private fun kastenYoungAirmass(altDeg: Double): Double {
            val h = max(altDeg, -0.9)
            return 1.0 / (sin(Math.toRadians(h)) + 0.50572 * (h + 6.07995).pow(-1.6364))
        }

        private fun frac(v: Double): Double = v - floor(v)

        /** Dave Hoskins' hash, identical to hash21() in the GL shader. */
        private fun hash21(x: Double, y: Double): Double {
            // p2 mirrors p3.z = p.x of the shader's vec3(p.xyx) input.
            var p0 = frac(x * 0.1031)
            var p1 = frac(y * 0.1031)
            var p2 = frac(x * 0.1031)
            val d = p0 * (p1 + 33.33) + p1 * (p2 + 33.33) + p2 * (p0 + 33.33)
            p0 += d; p1 += d; p2 += d
            return frac((p0 + p1) * p2)
        }

        /** Smooth value noise, identical to vnoise() in the GL shader. */
        private fun vnoise(x: Double, y: Double): Double {
            val ix = floor(x); val iy = floor(y)
            val fx = x - ix; val fy = y - iy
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
