package com.alijafari.red.astronomy.ar.android

/**
 * GLSL ES 3.00 sources of the AR "camera off" sky. Every formula mirrors the CPU reference in
 * `ar.core` (SkyAtmosphere sky-view LUT lookup, SkyRenderModel night background, Milky Way mapping and
 * tone mapping, ArRefraction.refractionFromApparentDeg, ArTerrain ridgeline and ground shading), so
 * the GL sky and the Canvas glyphs are exposed by the same "eye". See ArSkyShaderParityTest for the
 * source-level parity checks.
 *
 * The scene is the real, light-pollution-free night sky: airglow and zodiacal light over the
 * horizon, the NASA SVS Milky Way at its true place of date (refraction and extinction applied), and
 * a layered landscape below the silhouette — distant mountains over nearer hills, aerial
 * perspective, treeline fuzz and skyglow rimming the ridgelines.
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
uniform float uSunElev;       // radians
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

// ---- Procedural landscape and airglow (mirrors ArTerrain.kt / ArSkyLighting.kt on the CPU) ----

// Integer lattice hash, bit-identical to the CPU mirror in ArTerrain: a float hash (a fract of
// large products) wraps differently in float32 and double, and the overlay would hide stars at a
// slightly different silhouette than the sky draws. Lattice coordinates are non-negative.
uint hash21(ivec2 p) {
    uint h = uint(p.x) * 1597334677u ^ uint(p.y) * 3812015801u;
    h = (h ^ (h >> 15u)) * 2246822519u;
    h = (h ^ (h >> 13u)) * 3266489917u;
    return h ^ (h >> 16u);
}

float hashTo01(ivec2 p) {
    return float(hash21(p) >> 8u) * (1.0 / 16777216.0);
}

float vnoise(vec2 p) {
    ivec2 i = ivec2(floor(p));
    vec2 f = p - vec2(i);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hashTo01(i), hashTo01(i + ivec2(1, 0)), u.x),
               mix(hashTo01(i + ivec2(0, 1)), hashTo01(i + ivec2(1, 1)), u.x), u.y);
}

float ridgedFbm(vec2 p) {
    float s = 0.0; float a = 0.5; float n = 0.0;
    for (int k = 0; k < 5; k++) {
        float v = 1.0 - abs(2.0 * vnoise(p) - 1.0);
        s += a * v * v;
        n += a;
        p = p * 2.03 + vec2(7.13, 3.71);
        a *= 0.5;
    }
    return s / n;
}

float fbm(vec2 p) {
    float s = 0.0; float a = 0.5; float n = 0.0;
    for (int k = 0; k < 4; k++) {
        s += a * vnoise(p);
        n += a;
        p = p * 2.03 + vec2(7.13, 3.71);
        a *= 0.5;
    }
    return s / n;
}

// Far ridgeline: rolling mountains, 0.15°–1.90° (ArTerrain.ridgeFarRad).
float ridgeFar(float az) {
    vec2 q = vec2(cos(az), sin(az));
    float r = ridgedFbm(q * 1.7 + 5.2);
    float m = vnoise(q * 0.8 + 2.0);
    return radians(0.15 + 1.75 * r * (0.62 + 0.38 * m));
}

// Near ridgeline: rough hills and treeline fuzz, ~0.02°–1.10° (ArTerrain.ridgeNearRad).
float ridgeNear(float az) {
    vec2 q = vec2(cos(az), sin(az));
    float r = ridgedFbm(q * 3.3 + 21.0);
    float f = vnoise(q * 90.0 + 97.0);
    return radians(0.02 + 1.03 * r + 0.12 * (f - 0.5));
}

// Zodiacal light: sunlight scattered by interplanetary dust, a warm cone along the ecliptic that
// stands out in a real, light-pollution-free sky (GCRS direction g, Sun at gsun).
vec3 zodiacal(vec3 g, vec3 gsun) {
    float beta = asin(clamp(dot(g, vec3(0.0, -0.39777716, 0.91748214)), -1.0, 1.0));
    float psi = acos(clamp(dot(g, gsun), -1.0, 1.0));
    float lat = exp(-abs(beta) / radians(11.0));
    float lon = pow(radians(90.0) / max(psi, radians(22.0)), 1.1);
    float vis = 1.0 - smoothstep(radians(-9.0), radians(-2.0), uSunElev);
    return uNightNatural * 0.5 * lat * lon * vis * vec3(1.06, 1.0, 0.86);
}

// Airglow structure (O I 557.7 nm layer): a faint green, mottled band above the horizon on the
// long exposures of real night-sky photography.
float airglowStructure(float altDeg, vec2 q) {
    float band = exp(-pow((altDeg - 12.0) / 11.0, 2.0));
    return band * (0.55 + 0.75 * vnoise(q * 2.2 + vec2(8.0, 8.0 + altDeg * 0.35)));
}

// The sky above the landscape: atmosphere LUTs, airglow, zodiacal light and the Milky Way.
vec3 skyColor(vec3 d, float elev, float az) {
    vec3 col = lutSample(uSunLut, elev, az - uSunAz) + lutSample(uMoonLut, elev, az - uMoonAz) * uMoonScale;
    float altDeg = degrees(elev);
    col += nightBackground(altDeg) * vec3(1.0, 1.0, 1.08);
    vec2 q = vec2(cos(az), sin(az));
    col += uNightNatural * 0.10 * airglowStructure(altDeg, q) * vec3(0.62, 1.0, 0.86);
    // Apparent -> true altitude (Bennett 1982, scaled by pressure and temperature).
    float r = 0.0;
    if (altDeg > -1.0 && altDeg < 90.0) {
        r = max(0.0, (1.0 / tan(radians(altDeg + 7.31 / (altDeg + 4.4)))) * uRefrScale / 60.0);
    }
    float trueAlt = radians(altDeg - r);
    float hl = length(d.xy);
    vec2 hd = hl > 1e-6 ? d.xy / hl : vec2(0.0, 1.0);
    vec3 dt = vec3(hd * cos(trueAlt), sin(trueAlt));
    vec3 g = uEnuToGcrs * dt;
    vec3 gsun = uEnuToGcrs * vec3(sin(uSunAz) * cos(uSunElev), cos(uSunAz) * cos(uSunElev), sin(uSunElev));
    col += zodiacal(g, gsun);
    if (uMwReady > 0.5) {
        float ra = atan(g.y, g.x);
        float dec = asin(clamp(g.z, -1.0, 1.0));
        vec2 uv = vec2(fract(0.5 - ra / (2.0 * PI)), 0.5 - dec / PI);
        vec3 mw = textureLod(uMilkyWay, uv, uMwLod).rgb;
        // Exact sRGB decoding (IEC 61966-2-1), as SkyRenderModel.srgbToLinear.
        mw = clamp(mw, 0.0, 1.0);
        mw = mix(mw / 12.92, pow((mw + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), mw));
        vec3 mwL = uMwPeak * pow(mw, vec3(uMwGamma));
        col += mwL * exp(-uTau * airmass(altDeg));
    }
    return col;
}

// The landscape: the near-horizon sky it stands against, strongly dimmed (ArSkyLighting parity),
// then ridged silhouettes, aerial perspective and surface shading (ArTerrain.shadeGround parity).
vec3 groundColor(float elev, float az) {
    float h0 = radians(0.5);
    vec3 skyH = lutSample(uSunLut, h0, az - uSunAz) + lutSample(uMoonLut, h0, az - uMoonAz) * uMoonScale;
    float depth = clamp(-elev / radians(25.0), 0.0, 1.0);
    vec3 base = (skyH + vec3(nightBackground(0.5))) * uGroundGain * (1.0 - 0.75 * depth);
    vec2 q = vec2(cos(az), sin(az));
    float tex = fbm(q * 7.0 + elev * 6.0 + 32.0);
    float fine = vnoise(q * 30.0 + elev * 40.0 + 128.0);
    float shade = 0.85 + 0.34 * (tex - 0.5) + 0.12 * (fine - 0.5);
    float hF = ridgeFar(az);
    float hN = ridgeNear(az);
    float dF = hF - elev;
    float dN = hN - elev;
    float nearness = smoothstep(0.0, radians(0.35), dN);
    float farBand = clamp((hF - hN) / radians(0.2), 0.0, 1.0) * (1.0 - nearness);
    float haze = exp(-max(dF, 0.0) / radians(0.9)) * farBand + exp(-max(dN, 0.0) / radians(0.45)) * nearness;
    vec3 col = mix(base * shade, skyH * 0.42 + base * 0.55, clamp(haze, 0.0, 0.85));
    float rim = exp(-max(dF, 0.0) / radians(0.12)) * farBand + exp(-max(dN, 0.0) / radians(0.08)) * nearness;
    col += skyH * 0.15 * rim;
    return col;
}

void main() {
    vec3 dc = normalize(vec3(vNdc.x * uHalfTan.x, -vNdc.y * uHalfTan.y, 1.0));
    vec3 d = normalize(uCamToEnu * dc);
    float elev = asin(clamp(d.z, -1.0, 1.0));
    float az = atan(d.x, d.y);
    vec3 col;
    // The silhouette never rises past 2° (ridgeFar ≤ 1.90°); above 2.5° the pixel is always sky.
    if (elev >= radians(2.5)) {
        col = skyColor(d, elev, az);
    } else {
        float hF = ridgeFar(az);
        float hN = ridgeNear(az);
        col = (elev >= hF && elev >= hN) ? skyColor(d, elev, az) : groundColor(elev, az);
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
