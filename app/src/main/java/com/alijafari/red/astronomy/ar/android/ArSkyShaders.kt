package com.alijafari.red.astronomy.ar.android

/**
 * GLSL ES 3.00 sources of the AR "camera off" sky. Every formula mirrors the CPU reference in
 * `ar.core` (SkyAtmosphere sky-view LUT lookup, SkyRenderModel night background, Milky Way mapping and
 * tone mapping, ArRefraction.refractionFromApparentDeg), so the GL sky and the Canvas glyphs are exposed
 * by the same "eye". See ArSkyShaderParityTest for the source-level parity checks.
 *
 * The look is the one deep-sky frames give: a physically based atmosphere with the airglow veil a few
 * degrees up, the NASA SVS Milky Way at its true place with its bright complexes bleeding a soft halo,
 * and — below the horizon — a dark, textured landscape whose distant ridge is silhouetted against the
 * sky glow instead of the old flat gradient.
 */
object ArSkyShaders {

    const val VERTEX = """#version 300 es
precision highp float;
out vec2 vNdc;
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    vNdc = p * 2.0 - 1.0;
    gl_Position = vec4(vNdc, 0.0, 1.0);
}
"""

    const val FRAGMENT = """#version 300 es
precision highp float;
precision highp sampler2D;

in vec2 vNdc;
out vec4 fragColor;

uniform mat3 uCamToEnu;       // columns: camera right, camera down, boresight (ENU)
uniform vec2 uHalfTan;        // (W/2)/f, (H/2)/f
uniform sampler2D uSunLut;    // sky-view LUT lit by the Sun, linear sRGB cd/m2
uniform sampler2D uMoonLut;   // sky-view LUT for a unit-strength source at the Moon's elevation
uniform float uMoonScale;     // lunar/solar illuminance ratio
uniform float uLutScale;      // LUT texels are stored divided by this (half-float range)
uniform float uSunAz;         // radians, from north through east
uniform float uMoonAz;
uniform sampler2D uMilkyWay;  // NASA SVS Deep Star Maps 2020 Milky Way (sRGB, equirectangular, ICRS)
uniform float uMwReady;
uniform float uMwLod;
uniform mat3 uEnuToGcrs;
uniform float uMwPeak;        // cd/m2 for a linear texel of 1.0
uniform float uMwGamma;
uniform vec3 uTau;            // zenith optical depth per channel (Milky Way extinction)
uniform float uNightNatural;  // natural airglow at the zenith, cd/m2
uniform float uNightArtificial; // light pollution at the zenith, cd/m2
uniform float uZenithTv;      // zenith transmittance (photopic) for the airglow term
uniform float uExposure;
uniform float uScotopic;
uniform float uRefrScale;     // (P/1010) * (283/T)
uniform float uGroundGain;
uniform float uDitherSeed;

const float PI = 3.14159265358979;

float elevToV(float e) {
    float l = clamp(e, -0.5 * PI, 0.5 * PI);
    return 0.5 + 0.5 * sign(l) * sqrt(abs(l) / (0.5 * PI));
}

vec3 lutSample(sampler2D t, float elev, float dAz) {
    float a = abs(atan(sin(dAz), cos(dAz)));
    return texture(t, vec2(a / PI, elevToV(elev))).rgb * uLutScale;
}

float airmass(float altDeg) {
    float h = max(altDeg, -0.9);
    return 1.0 / (sin(radians(h)) + 0.50572 * pow(h + 6.07995, -1.6364));
}

float nightBackground(float altDeg) {
    // Krisciunas & Schaefer (1991) eq. 2, identical to SkyRenderModel.nightBackgroundLuminance.
    float alt = max(altDeg, 0.5);
    float sz = sin(radians(90.0 - alt));
    float x = 1.0 / sqrt(max(1e-3, 1.0 - 0.96 * sz * sz));
    float airglow = uNightNatural * x * pow(clamp(uZenithTv, 0.05, 1.0), x - 1.0);
    float dome = uNightArtificial * (1.0 + 4.0 * exp(-alt / 9.0));
    return airglow + dome;
}

float acesCurve(float x) {
    float v = max(x, 0.0);
    return clamp((v * (2.51 * v + 0.03)) / (v * (2.43 * v + 0.59) + 0.14), 0.0, 1.0);
}

// ---- The placeholder landscape (camera off) --------------------------------------------
// A distant ridge and a textured ground plane: dark terrain silhouetted against the sky glow,
// hazed by the air piled along its crest, foreshortening into a near-black foreground.

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
               mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x), u.y);
}

// Ridge crest for an azimuth: integer harmonics only, so the line is continuous across the
// 0/360° seam — rolling hills reaching up to ~1.9° and dipping to the flat horizon between them.
float ridgeAlt(float az) {
    float h = 0.58 * sin(az * 2.0 + 1.1)
            + 0.37 * sin(az * 3.0 - 2.3)
            + 0.22 * sin(az * 5.0 + 4.1)
            + 0.13 * sin(az * 8.0 + 0.7)
            + 0.07 * sin(az * 13.0 - 1.9);
    return radians(0.35 + 1.15 * h);
}

// Ground below the crest: noise on the ground plane (features foreshorten towards the horizon),
// lifted into haze near the crest where the air piles up, falling to near-black close by.
// [foot] is the ground plane's screen-space footprint in g-units per pixel: each octave fades out
// once its cells fall under a pixel, so the texture never crawls with aliasing near the horizon.
vec3 terrainAt(vec3 base, vec3 skyH, float elev, float az, float ridge, float foot) {
    float d = max(ridge - elev, radians(0.05));
    float dist = min(1.0 / tan(d), 260.0);
    vec2 g = vec2(sin(az), cos(az)) * dist;
    float o1 = 1.0 - smoothstep(0.15, 0.5, 1.1 * foot);
    float o2 = 1.0 - smoothstep(0.15, 0.5, 5.0 * foot);
    float o3 = 1.0 - smoothstep(0.15, 0.5, 19.0 * foot);
    float n = 0.5
            + 0.45 * o1 * (vnoise2(g * 1.1) - 0.5)
            + 0.35 * o2 * (vnoise2(g * 5.0) - 0.5)
            + 0.30 * o3 * (vnoise2(g * 19.0) - 0.5);
    float shade = mix(0.68, 1.28, clamp(n, 0.0, 1.0));
    float haze = exp(-d / radians(3.2)) * 0.5;
    vec3 ground = mix(base * shade, skyH * uGroundGain * 1.7, haze);
    // The crest rim: sky glow scattering around the ridge line.
    ground += skyH * uGroundGain * 0.35 * (1.0 - smoothstep(0.0, radians(0.6), d));
    return ground;
}

// The sky above the landscape: atmosphere LUTs, the dark-sky background, the green airglow veil
// a few degrees up (O I 557.7 nm — the signature of a truly dark sky in deep-exposure frames),
// and the NASA Milky Way with its bright complexes bleeding a soft halo into their surroundings.
// `dir` is the view direction in ENU (needed to place the Milky Way at its true coordinates).
vec3 skyColorAt(vec3 dir, float elev, float az) {
    vec3 col = lutSample(uSunLut, elev, az - uSunAz) + lutSample(uMoonLut, elev, az - uMoonAz) * uMoonScale;
    float altDeg = degrees(elev);
    col += nightBackground(altDeg) * vec3(1.0, 1.0, 1.08);
    col += uNightNatural * exp(-pow((altDeg - 7.0) / 8.5, 2.0)) * vec3(0.14, 0.5, 0.24);
    if (uMwReady > 0.5) {
        // Apparent -> true altitude (Bennett 1982, scaled by pressure and temperature).
        float r = 0.0;
        if (altDeg > -1.0 && altDeg < 90.0) {
            r = max(0.0, (1.0 / tan(radians(altDeg + 7.31 / (altDeg + 4.4)))) * uRefrScale / 60.0);
        }
        float trueAlt = radians(altDeg - r);
        float hl = length(dir.xy);
        vec2 hd = hl > 1e-6 ? dir.xy / hl : vec2(0.0, 1.0);
        vec3 dt = vec3(hd * cos(trueAlt), sin(trueAlt));
        vec3 g = uEnuToGcrs * dt;
        float ra = atan(g.y, g.x);
        float dec = asin(clamp(g.z, -1.0, 1.0));
        vec2 uv = vec2(fract(0.5 - ra / (2.0 * PI)), 0.5 - dec / PI);
        vec3 mw = textureLod(uMilkyWay, uv, uMwLod).rgb;
        // Exact sRGB decoding (IEC 61966-2-1), as SkyRenderModel.srgbToLinear.
        mw = clamp(mw, 0.0, 1.0);
        mw = mix(mw / 12.92, pow((mw + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), mw));
        vec3 mwL = uMwPeak * pow(mw, vec3(uMwGamma));
        // A wide tap of the same map: the bright complexes bleed a soft halo into the sky around
        // them, the way the long-exposure frames they come from do.
        vec3 mwb = clamp(textureLod(uMilkyWay, uv, uMwLod + 4.0).rgb, 0.0, 1.0);
        mwb = mix(mwb / 12.92, pow((mwb + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), mwb));
        mwL += uMwPeak * pow(mwb, vec3(uMwGamma)) * 0.4;
        col += mwL * exp(-uTau * airmass(altDeg));
    }
    return col;
}

// The dark landscape itself: the flat-ground base of the CPU model, textured and hazed.
vec3 groundColorAt(float elev, float az, float ridge, float foot) {
    float h0 = radians(0.5);
    vec3 skyH = lutSample(uSunLut, h0, az - uSunAz) + lutSample(uMoonLut, h0, az - uMoonAz) * uMoonScale;
    float depth = clamp(-elev / radians(25.0), 0.0, 1.0);
    vec3 base = (skyH + vec3(nightBackground(0.5))) * uGroundGain * (1.0 - 0.75 * depth);
    return terrainAt(base, skyH, elev, az, ridge, foot);
}

void main() {
    vec3 dc = normalize(vec3(vNdc.x * uHalfTan.x, -vNdc.y * uHalfTan.y, 1.0));
    vec3 d = normalize(uCamToEnu * dc);
    float elev = asin(clamp(d.z, -1.0, 1.0));
    float az = atan(d.x, d.y);
    // The camera-off landscape: this azimuth's ridge crest (never below the true horizon).
    float ridge = ridgeAlt(az);
    float terrainTop = max(ridge, 0.0);
    // The ground plane's screen-space footprint, taken in uniform control flow (derivatives are
    // undefined inside branches) so the terrain octaves can fade out below one pixel per cell.
    float dPre = max(ridge - elev, radians(0.05));
    vec2 gPre = vec2(sin(az), cos(az)) * min(1.0 / tan(dPre), 260.0);
    float foot = max(fwidth(gPre.x), fwidth(gPre.y));
    vec3 col;
    if (elev >= terrainTop) {
        col = skyColorAt(d, elev, az);
    } else if (terrainTop > 0.0 && elev > terrainTop - radians(0.10)) {
        // Crest edge: soften the silhouette against the sky instead of cutting it per-pixel.
        float w = 1.0 - smoothstep(terrainTop - radians(0.10), terrainTop, elev);
        col = mix(skyColorAt(d, elev, az), groundColorAt(elev, az, ridge, foot), w);
    } else {
        col = groundColorAt(elev, az, ridge, foot);
    }

    // ---- Tone mapping (identical to SkyRenderModel.toneMap) ----
    vec3 c = max(col, vec3(0.0)) * uExposure;
    if (uScotopic > 0.0) {
        float scot = 0.36 * c.g + 0.62 * c.b + 0.02 * c.r;
        c = c * (1.0 - uScotopic) + scot * vec3(0.62, 0.80, 1.18) * uScotopic;
    }
    float y = dot(c, vec3(0.2126, 0.7152, 0.0722));
    vec3 o = vec3(0.0);
    if (y > 1e-12) {
        float yd = acesCurve(y);
        c *= yd / y;
        float m = max(c.r, max(c.g, c.b));
        if (m > 1.0) {
            float sat = clamp((1.0 - yd) / max(m - yd, 1e-9), 0.0, 1.0);
            c = vec3(yd) + (c - vec3(yd)) * sat;
        }
        o = clamp(c, 0.0, 1.0);
    }
    vec3 lo = o * 12.92;
    vec3 hi = 1.055 * pow(o, vec3(1.0 / 2.4)) - 0.055;
    vec3 srgb = mix(lo, hi, step(vec3(0.0031308), o));
    // Triangular dither against banding in the dark gradients.
    float n1 = fract(sin(dot(gl_FragCoord.xy + uDitherSeed, vec2(12.9898, 78.233))) * 43758.5453);
    float n2 = fract(sin(dot(gl_FragCoord.yx + uDitherSeed * 1.7, vec2(39.3468, 11.135))) * 24634.6345);
    srgb += (n1 + n2 - 1.0) / 255.0;
    fragColor = vec4(clamp(srgb, 0.0, 1.0), 1.0);
}
"""
}
