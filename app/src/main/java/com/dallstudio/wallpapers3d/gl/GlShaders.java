package com.dallstudio.wallpapers3d.gl;

import android.opengl.GLES20;
import android.util.Log;

public class GlShaders {

    private static final String TAG = "Aura3DShaders";

    // 1. Studio 3D Model + Procedural Sky Dome Shader
    public static final String MODEL_VERTEX_SHADER =
            "uniform mat4 uMVPMatrix;\n" +
            "uniform mat4 uModelMatrix;\n" +
            "uniform float uFlipY;\n" +
            "uniform float uFlipX;\n" +
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "attribute vec2 aTexCoord;\n" +
            "varying vec3 vLocalPos;\n" +
            "varying vec3 vWorldPos;\n" +
            "varying vec3 vNormal;\n" +
            "varying vec2 vTexCoord;\n" +
            "void main() {\n" +
            "    vLocalPos = aPosition;\n" +
            "    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);\n" +
            "    vWorldPos = worldPos.xyz;\n" +
            "    vNormal = mat3(uModelMatrix[0].xyz, uModelMatrix[1].xyz, uModelMatrix[2].xyz) * aNormal;\n" +
            "    float u = (uFlipX > 0.5) ? (1.0 - aTexCoord.x) : aTexCoord.x;\n" +
            "    float v = (uFlipY > 0.5) ? (1.0 - aTexCoord.y) : aTexCoord.y;\n" +
            "    vTexCoord = vec2(u, v);\n" +
            "    gl_Position = uMVPMatrix * vec4(aPosition, 1.0);\n" +
            "}\n";

    public static final String MODEL_FRAGMENT_SHADER =
            "#ifdef GL_FRAGMENT_PRECISION_HIGH\n" +
            "precision highp float;\n" +
            "#else\n" +
            "precision mediump float;\n" +
            "#endif\n" +
            "uniform sampler2D uTexture;\n" +
            "uniform float uHasTexture;\n" +
            "uniform vec3 uCameraPos;\n" +
            "uniform float uLightIntensity;\n" +
            "uniform float uSceneExposure;\n" +
            "uniform float uTime;\n" +
            "uniform int uPartType;\n" +    // 0=3D model, 1=suelo (floor), 2=domo (procedural sky)
            "uniform int uDomeMode;\n" +    // 0=meadow_bokeh, 1=golden_sunset, 2=starry_night, 3=spring_sky, 4=pastel_dream
            "uniform int uColorMode;\n" +   // 0=natural, 1=vibrant, 2=pastel, 3=mono_amoled, 4=warm_gold
            "uniform int uFlowerColor;\n" + // 0=multicolor, 1=red, 2=pink, 3=yellow, 4=white, 5=blue, 6=purple
            "uniform vec2 uGroundAoScales;\n" + // x=activeFlowerScale, y=hongosScale (0 if hidden)
            "varying vec3 vLocalPos;\n" +
            "varying vec3 vWorldPos;\n" +
            "varying vec3 vNormal;\n" +
            "varying vec2 vTexCoord;\n" +
            "\n" +
            "vec3 rgb2hsv(vec3 c) {\n" +
            "    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);\n" +
            "    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));\n" +
            "    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));\n" +
            "    float d = q.x - min(q.w, q.y);\n" +
            "    float e = 1.0e-5;\n" +
            "    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);\n" +
            "}\n" +
            "\n" +
            "vec3 hsv2rgb(vec3 c) {\n" +
            "    vec3 p = abs(fract(c.xxx + vec3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0);\n" +
            "    return c.z * mix(vec3(1.0), clamp(p - 1.0, 0.0, 1.0), c.y);\n" +
            "}\n" +
            "\n" +
            "vec3 applyFlowerColor(vec3 col, int rawFc) {\n" +
            "    if (rawFc <= 0) return col;\n" +
            "    bool isWhiteBase = (rawFc > 10);\n" +
            "    int fc = isWhiteBase ? (rawFc - 10) : rawFc;\n" +
            "    vec3 hsv = rgb2hsv(col);\n" +
            "    float isGreen = smoothstep(0.16, 0.21, hsv.x) * (1.0 - smoothstep(0.42, 0.48, hsv.x)) * smoothstep(0.18, 0.28, hsv.y);\n" +
            "    float isPollen = smoothstep(0.112, 0.124, hsv.x) * (1.0 - smoothstep(0.145, 0.158, hsv.x)) * smoothstep(0.64, 0.78, hsv.y) * 0.82;\n" +
            "    float keepOrig = max(isGreen, isPollen);\n" +
            "    float luma = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "    float t;\n" +
            "    float sat;\n" +
            "    float val;\n" +
            "    if (isWhiteBase) {\n" +
            "        // White/ivory petals (Lirios & Orquideas): inject rich botanical saturation on pale petals,\n" +
            "        // while preserving 68% of natural saturated stamens/labellum in the center\n" +
            "        float isCenterAccent = smoothstep(0.32, 0.58, hsv.y) * (1.0 - isGreen);\n" +
            "        keepOrig = max(keepOrig, isCenterAccent * 0.68);\n" +
            "        float veinDepth = clamp((0.98 - luma) * 3.2, 0.0, 1.0);\n" +
            "        t = mix(0.48, 0.88, veinDepth);\n" +
            "        sat = (fc == 4) ? (hsv.y * 0.15) : mix(0.62, 0.86, veinDepth);\n" +
            "        val = clamp(mix(hsv.z, luma * 1.04, 0.35), 0.0, 1.0);\n" +
            "    } else {\n" +
            "        t = smoothstep(0.05, 0.92, hsv.y);\n" +
            "        sat = clamp(mix(hsv.y, pow(hsv.y, 0.78), 0.55), 0.0, 1.0);\n" +
            "        val = clamp(mix(hsv.z, luma * 1.18, 0.28), 0.0, 1.0);\n" +
            "    }\n" +
            "    vec3 target = hsv;\n" +
            "    if (fc == 1) {\n" +
            "        float h = fract(mix(0.015, -0.025, t));\n" +
            "        target = vec3(h, clamp(sat * 1.15, 0.0, 1.0), val * mix(1.0, 0.86, t));\n" +
            "    } else if (fc == 2) {\n" +
            "        float h = mix(0.945, 0.885, t);\n" +
            "        target = vec3(h, clamp(sat * 1.06, 0.0, 1.0), val * mix(1.02, 0.95, t));\n" +
            "    } else if (fc == 3) {\n" +
            "        float h = mix(0.148, 0.072, t);\n" +
            "        target = vec3(h, clamp(sat * 1.12, 0.0, 1.0), clamp(val * mix(1.04, 0.96, t), 0.0, 1.0));\n" +
            "    } else if (fc == 4) {\n" +
            "        target = vec3(0.11, hsv.y * 0.09, clamp(mix(val, 1.0, 0.22), 0.0, 1.0));\n" +
            "    } else if (fc == 5) {\n" +
            "        float h = mix(0.555, 0.635, t);\n" +
            "        target = vec3(h, clamp(sat * 1.12, 0.0, 1.0), val * mix(1.02, 0.92, t));\n" +
            "    } else if (fc == 6) {\n" +
            "        float h = mix(0.755, 0.825, t);\n" +
            "        target = vec3(h, clamp(sat * 1.10, 0.0, 1.0), val * mix(1.0, 0.90, t));\n" +
            "    }\n" +
            "    return mix(hsv2rgb(target), col, keepOrig);\n" +
            "}\n" +
            "\n" +
            "vec3 applyColorFilter(vec3 col, int mode) {\n" +
            "    float luma = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "    if (mode == 1) {\n" +
            "        col = mix(vec3(luma), col, 1.38);\n" +
            "        col = pow(max(col, vec3(0.0)), vec3(0.95));\n" +
            "    } else if (mode == 2) {\n" +
            "        col = mix(vec3(luma), col, 0.72) + vec3(0.08, 0.07, 0.10);\n" +
            "    } else if (mode == 3) {\n" +
            "        float c = smoothstep(0.04, 0.96, luma);\n" +
            "        col = vec3(c * 0.96, c * 0.97, c);\n" +
            "    } else if (mode == 4) {\n" +
            "        col = mix(col, vec3(luma) * vec3(1.18, 0.96, 0.74), 0.42);\n" +
            "    }\n" +
            "    return clamp(col, 0.0, 1.0);\n" +
            "}\n" +
            "\n" +
            "// --- Procedural 3D Sky & Atmosphere Helpers (0% seams, 0% textures) ---\n" +
            "float hash21(vec2 p) {\n" +
            "    vec2 q = fract(p * vec2(123.34, 456.21));\n" +
            "    q += dot(q, q + 45.32);\n" +
            "    return fract(q.x * q.y);\n" +
            "}\n" +
            "\n" +
            "float vnoise2(vec2 p) {\n" +
            "    vec2 i = floor(p);\n" +
            "    vec2 f = fract(p);\n" +
            "    vec2 u = f * f * (3.0 - 2.0 * f);\n" +
            "    float a = hash21(i);\n" +
            "    float b = hash21(i + vec2(1.0, 0.0));\n" +
            "    float c = hash21(i + vec2(0.0, 1.0));\n" +
            "    float d = hash21(i + vec2(1.0, 1.0));\n" +
            "    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);\n" +
            "}\n" +
            "\n" +
            "float fbm2(vec2 p) {\n" +
            "    float v = 0.55 * vnoise2(p);\n" +
            "    v += 0.30 * vnoise2(p * 2.07 + vec2(3.1, 1.7));\n" +
            "    v += 0.15 * vnoise2(p * 4.19 + vec2(7.3, 5.9));\n" +
            "    return v;\n" +
            "}\n" +
            "\n" +
            "vec3 hash33(vec3 p) {\n" +
            "    p = fract(p * vec3(0.1031, 0.1030, 0.0973));\n" +
            "    p += dot(p, p.yxz + 33.33);\n" +
            "    return fract((p.xxy + p.yxx) * p.zyx);\n" +
            "}\n" +
            "\n" +
            "vec3 evalStarLayer(vec3 dir, float scale, float time, float thresh) {\n" +
            "    vec3 p = dir * scale;\n" +
            "    vec3 id = floor(p);\n" +
            "    vec3 f = fract(p);\n" +
            "    vec3 rnd = hash33(id);\n" +
            "    if (rnd.z < thresh) return vec3(0.0);\n" +
            "    vec3 center = vec3(0.22) + rnd * 0.56;\n" +
            "    float d = length(f - center);\n" +
            "    float core = smoothstep(0.17, 0.015, d);\n" +
            "    float tw = 0.70 + 0.30 * sin(time * (1.3 + rnd.x * 2.6) + rnd.y * 6.28318);\n" +
            "    vec3 sCol = mix(vec3(0.76, 0.88, 1.00), vec3(1.00, 0.94, 0.80), rnd.x);\n" +
            "    float amp = smoothstep(thresh, 1.0, rnd.z);\n" +
            "    return sCol * (core * core * tw * amp);\n" +
            "}\n" +
            "\n" +
            "vec3 evalBokehOrbs(vec3 dir, float time, int mode) {\n" +
            "    float hMask = smoothstep(0.025, 0.16, dir.y);\n" +
            "    if (hMask <= 0.001) return vec3(0.0);\n" +
            "    vec3 acc = vec3(0.0);\n" +
            "    for (int i = 0; i < 10; i++) {\n" +
            "        float fi = float(i);\n" +
            "        float ang = fi * 2.39996 + sin(time * 0.14 + fi * 1.7) * 0.08;\n" +
            "        float yB;\n" +
            "        if (mode == 2) {\n" +
            "            yB = 0.08 + 0.24 * fract(fi * 0.37 + 0.13) + sin(time * 0.42 + fi * 2.1) * 0.032;\n" +
            "        } else {\n" +
            "            yB = 0.12 + 0.44 * fract(fi * 0.37 + 0.19) + sin(time * 0.18 + fi * 1.9) * 0.024;\n" +
            "        }\n" +
            "        float rXZ = sqrt(max(0.01, 1.0 - yB * yB));\n" +
            "        vec3 bDir = vec3(cos(ang) * rXZ, yB, sin(ang) * rXZ);\n" +
            "        float c = dot(dir, bDir);\n" +
            "        if (mode == 2 || mode == 7) {\n" +
            "            // Nocturnal glowing fireflies & bioluminescent spores\n" +
            "            float core = smoothstep(0.9970, 0.9996, c);\n" +
            "            float halo = smoothstep(0.9860, 0.9990, c) * 0.28;\n" +
            "            float pulse = 0.50 + 0.50 * sin(time * (1.1 + fract(fi * 0.29) * 1.5) + fi * 2.3);\n" +
            "            vec3 fCol;\n" +
            "            if (mode == 7) {\n" +
            "                fCol = mix(vec3(0.20, 0.95, 0.85), vec3(0.92, 0.35, 0.90), fract(fi * 0.61));\n" +
            "            } else {\n" +
            "                fCol = mix(vec3(0.56, 0.98, 0.44), vec3(1.00, 0.88, 0.38), fract(fi * 0.61));\n" +
            "            }\n" +
            "            acc += fCol * ((core + halo) * pulse * 0.85);\n" +
            "        } else {\n" +
            "            // Macro f/1.4 optical lens bokeh discs with soft outer rim\n" +
            "            float rad = 0.072 + 0.052 * fract(fi * 0.53);\n" +
            "            float cosR = 1.0 - 0.5 * rad * rad;\n" +
            "            float disc = smoothstep(cosR - 0.0030, cosR + 0.0008, c);\n" +
            "            float ring = smoothstep(cosR - 0.0012, cosR + 0.0005, c) * (1.0 - smoothstep(cosR + 0.0008, cosR + 0.0038, c));\n" +
            "            float pulse = 0.82 + 0.18 * sin(time * 0.55 + fi * 1.8);\n" +
            "            vec3 bCol;\n" +
            "            if (mode == 1) {\n" +
            "                bCol = mix(vec3(1.00, 0.72, 0.36), vec3(1.00, 0.90, 0.64), fract(fi * 0.41));\n" +
            "            } else if (mode == 4) {\n" +
            "                bCol = mix(vec3(1.00, 0.88, 0.94), vec3(0.86, 0.94, 1.00), fract(fi * 0.47));\n" +
            "            } else if (mode == 5) {\n" +
            "                bCol = mix(vec3(0.24, 0.94, 0.76), vec3(0.58, 0.48, 0.98), fract(fi * 0.47));\n" +
            "            } else if (mode == 8) {\n" +
            "                bCol = mix(vec3(1.00, 0.45, 0.32), vec3(1.00, 0.82, 0.42), fract(fi * 0.41));\n" +
            "            } else {\n" +
            "                bCol = mix(vec3(0.98, 0.94, 0.68), vec3(0.72, 0.96, 0.72), fract(fi * 0.43));\n" +
            "            }\n" +
            "            acc += bCol * ((disc * 0.085 + ring * 0.055) * pulse);\n" +
            "        }\n" +
            "    }\n" +
            "    return acc * hMask;\n" +
            "}\n" +
            "\n" +
            "vec3 evalLightningFlash(vec3 dir, float time) {\n" +
            "    float hMask = smoothstep(0.05, 0.28, dir.y) * (1.0 - smoothstep(0.55, 0.90, dir.y));\n" +
            "    if (hMask <= 0.001) return vec3(0.0);\n" +
            "    float flashCycle = fract(time * 0.18);\n" +
            "    float burst = smoothstep(0.94, 0.96, flashCycle) * (1.0 - smoothstep(0.96, 0.99, flashCycle));\n" +
            "    float flicker = sin(time * 45.0) * 0.3 + 0.7;\n" +
            "    vec3 flashCol = vec3(0.75, 0.85, 1.00);\n" +
            "    return flashCol * burst * flicker * hMask * 0.75;\n" +
            "}\n" +
            "\n" +
            "vec3 evalSkyDome(vec3 dir, int mode, float time, float skyExp) {\n" +
            "    float h = clamp(dir.y, 0.0, 1.0);\n" +
            "    vec3 col;\n" +
            "\n" +
            "    if (mode == 1) {\n" +
            "        // 1. GOLDEN SUNSET (Atardecer Dorado)\n" +
            "        vec3 sunDir = normalize(vec3(0.60, 0.17, -0.78));\n" +
            "        vec3 sunHoriz = normalize(vec3(sunDir.x, 0.0, sunDir.z));\n" +
            "        float azSun = max(dir.x * sunHoriz.x + dir.z * sunHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.30, 0.23, 0.14) + vec3(0.24, 0.13, 0.05) * pow(azSun, 2.2);\n" +
            "        vec3 cLow = vec3(0.84, 0.48, 0.25) + vec3(0.14, 0.08, 0.04) * pow(azSun, 2.0);\n" +
            "        vec3 cMid = vec3(0.70, 0.37, 0.46);\n" +
            "        vec3 cTop = vec3(0.19, 0.18, 0.39);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.14, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.12, 0.42, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.38, 0.92, h));\n" +
            "\n" +
            "        // Sunset clouds on seamless curved sky plane\n" +
            "        float cloudMask = smoothstep(0.07, 0.24, h) * (1.0 - smoothstep(0.62, 0.95, h));\n" +
            "        if (cloudMask > 0.001) {\n" +
            "            vec2 skyUv = dir.xz / (h + 0.28) + vec2(time * 0.010, time * 0.005);\n" +
            "            float cl = smoothstep(0.47, 0.78, fbm2(skyUv * 1.65));\n" +
            "            vec3 clCol = mix(vec3(0.46, 0.28, 0.42), vec3(1.00, 0.72, 0.42), pow(azSun, 1.5));\n" +
            "            col = mix(col, clCol, cl * cloudMask * 0.52);\n" +
            "        }\n" +
            "\n" +
            "        float sunDot = max(dot(dir, sunDir), 0.0);\n" +
            "        float aboveHoriz = smoothstep(0.01, 0.10, h);\n" +
            "        col += vec3(1.00, 0.58, 0.24) * pow(sunDot, 6.0) * 0.38 * aboveHoriz;\n" +
            "        col += vec3(1.00, 0.92, 0.72) * smoothstep(0.9955, 0.9992, sunDot) * 0.78 * aboveHoriz;\n" +
            "        col += evalBokehOrbs(dir, time, 1);\n" +
            "\n" +
            "    } else if (mode == 2) {\n" +
            "        // 2. STARRY NIGHT (Noche Magica + Aurora + Luciernagas)\n" +
            "        vec3 moonDir = normalize(vec3(-0.48, 0.52, -0.71));\n" +
            "        vec3 moonHoriz = normalize(vec3(moonDir.x, 0.0, moonDir.z));\n" +
            "        float azMoon = max(dir.x * moonHoriz.x + dir.z * moonHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.055, 0.105, 0.095) + vec3(0.025, 0.040, 0.055) * pow(azMoon, 2.0);\n" +
            "        vec3 cMid = vec3(0.038, 0.085, 0.165);\n" +
            "        vec3 cTop = vec3(0.010, 0.020, 0.058);\n" +
            "        col = mix(cGround, cMid, smoothstep(0.0, 0.22, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.18, 0.88, h));\n" +
            "\n" +
            "        // Soft waving aurora borealis ribbon\n" +
            "        float aurMask = smoothstep(0.14, 0.34, h) * (1.0 - smoothstep(0.55, 0.85, h));\n" +
            "        float aurWave = sin(dir.x * 3.8 + dir.z * 2.6 + time * 0.18) * 0.5 + 0.5;\n" +
            "        float aurBand = exp(-pow((h - (0.34 + aurWave * 0.10)) * 9.5, 2.0));\n" +
            "        vec3 aurCol = mix(vec3(0.08, 0.62, 0.48), vec3(0.28, 0.34, 0.78), aurWave);\n" +
            "        col += aurCol * (aurBand * aurMask * 0.22);\n" +
            "\n" +
            "        // 3D seamless twinkling stars\n" +
            "        float starVis = smoothstep(0.08, 0.30, h);\n" +
            "        if (starVis > 0.001) {\n" +
            "            vec3 stars = evalStarLayer(dir, 44.0, time, 0.76) + evalStarLayer(dir, 86.0, time * 0.8, 0.82) * 0.65;\n" +
            "            col += stars * starVis;\n" +
            "        }\n" +
            "\n" +
            "        // Silvery moon & halo\n" +
            "        float moonDot = max(dot(dir, moonDir), 0.0);\n" +
            "        float mVis = smoothstep(0.05, 0.20, h);\n" +
            "        col += vec3(0.32, 0.46, 0.68) * pow(moonDot, 12.0) * 0.30 * mVis;\n" +
            "        col += vec3(0.90, 0.95, 1.00) * smoothstep(0.9974, 0.9990, moonDot) * 0.88 * mVis;\n" +
            "        col += evalBokehOrbs(dir, time, 2);\n" +
            "\n" +
            "    } else if (mode == 3) {\n" +
            "        // 3. CLEAR SPRING SKY (Manana Clara + Colinas en Bruma + Nubes)\n" +
            "        vec3 sunDir = normalize(vec3(0.52, 0.56, -0.65));\n" +
            "        vec3 sunHoriz = normalize(vec3(sunDir.x, 0.0, sunDir.z));\n" +
            "        float azSun = max(dir.x * sunHoriz.x + dir.z * sunHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.28, 0.36, 0.22) + vec3(0.08, 0.08, 0.04) * pow(azSun, 2.2);\n" +
            "        vec3 cHorizSky = vec3(0.68, 0.84, 0.94) + vec3(0.10, 0.08, 0.04) * pow(azSun, 2.5);\n" +
            "        vec3 cZenith = vec3(0.24, 0.54, 0.88);\n" +
            "\n" +
            "        // Sky above misty distant hills\n" +
            "        vec3 sky = mix(cHorizSky, cZenith, smoothstep(0.10, 0.88, h));\n" +
            "        float cloudMask = smoothstep(0.12, 0.28, h) * (1.0 - smoothstep(0.75, 0.98, h));\n" +
            "        if (cloudMask > 0.001) {\n" +
            "            vec2 skyUv = dir.xz / (h + 0.30) + vec2(time * 0.012, time * 0.006);\n" +
            "            float n = fbm2(skyUv * 1.55);\n" +
            "            float cl = smoothstep(0.48, 0.76, n);\n" +
            "            vec3 clCol = mix(vec3(0.84, 0.91, 0.97), vec3(1.00, 0.99, 0.96), smoothstep(0.52, 0.80, n));\n" +
            "            sky = mix(sky, clCol, cl * cloudMask * 0.68);\n" +
            "        }\n" +
            "        float sunDot = max(dot(dir, sunDir), 0.0);\n" +
            "        sky += vec3(1.00, 0.95, 0.82) * pow(sunDot, 9.0) * 0.28 * smoothstep(0.05, 0.22, h);\n" +
            "\n" +
            "        // Distant soft rolling hills veiled in morning mist (0% sharp edges)\n" +
            "        float hillFarH = 0.105 + 0.024 * sin(dir.x * 3.2 + dir.z * 2.7) + 0.014 * cos(dir.z * 5.1 - dir.x * 2.2);\n" +
            "        float hillNearH = 0.062 + 0.018 * cos(dir.x * 4.3 - dir.z * 3.1) + 0.010 * sin(dir.x * 6.4 + dir.z * 1.9);\n" +
            "        vec3 cHillFar = mix(vec3(0.44, 0.58, 0.60), cHorizSky, 0.35);\n" +
            "        vec3 cHillNear = mix(cGround, vec3(0.34, 0.46, 0.32), 0.55);\n" +
            "        col = sky;\n" +
            "        col = mix(cHillFar, col, smoothstep(hillFarH - 0.022, hillFarH + 0.022, h));\n" +
            "        col = mix(cHillNear, col, smoothstep(hillNearH - 0.020, hillNearH + 0.020, h));\n" +
            "        col = mix(cGround, col, smoothstep(0.0, 0.045, h));\n" +
            "\n" +
            "    } else if (mode == 4) {\n" +
            "        // 4. PASTEL DREAM (Bruma Pastel)\n" +
            "        vec3 sunDir = normalize(vec3(0.45, 0.38, -0.81));\n" +
            "        vec3 sunHoriz = normalize(vec3(sunDir.x, 0.0, sunDir.z));\n" +
            "        float azSun = max(dir.x * sunHoriz.x + dir.z * sunHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.33, 0.37, 0.30) + vec3(0.10, 0.07, 0.08) * pow(azSun, 2.0);\n" +
            "        vec3 cLow = vec3(0.76, 0.75, 0.72);\n" +
            "        vec3 cMid = vec3(0.85, 0.73, 0.81);\n" +
            "        vec3 cTop = vec3(0.56, 0.65, 0.88);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.18, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.15, 0.50, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.45, 0.92, h));\n" +
            "        float sunDot = max(dot(dir, sunDir), 0.0);\n" +
            "        col += vec3(1.00, 0.92, 0.95) * pow(sunDot, 6.0) * 0.24 * smoothstep(0.02, 0.18, h);\n" +
            "        col += evalBokehOrbs(dir, time, 4);\n" +
            "\n" +
            "    } else if (mode == 5) {\n" +
            "        // 5. AURORA BOREAL (Aurora Boreal Nocturna)\n" +
            "        vec3 cGround = vec3(0.04, 0.09, 0.08);\n" +
            "        vec3 cLow = vec3(0.06, 0.22, 0.28);\n" +
            "        vec3 cMid = vec3(0.08, 0.12, 0.32);\n" +
            "        vec3 cTop = vec3(0.02, 0.03, 0.14);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.16, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.14, 0.52, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.48, 0.95, h));\n" +
            "        float aurMask = smoothstep(0.12, 0.32, h) * (1.0 - smoothstep(0.60, 0.90, h));\n" +
            "        float aurWave1 = sin(dir.x * 4.2 + dir.z * 3.1 + time * 0.22) * 0.5 + 0.5;\n" +
            "        float aurWave2 = cos(dir.x * 2.8 - dir.z * 4.5 + time * 0.15) * 0.5 + 0.5;\n" +
            "        float aurBand = exp(-pow((h - (0.32 + aurWave1 * 0.12)) * 11.0, 2.0));\n" +
            "        vec3 aurCol = mix(vec3(0.08, 0.82, 0.55), vec3(0.45, 0.32, 0.92), aurWave2);\n" +
            "        col += aurCol * (aurBand * aurMask * 0.45);\n" +
            "        float starVis = smoothstep(0.06, 0.28, h);\n" +
            "        if (starVis > 0.001) {\n" +
            "            vec3 stars = evalStarLayer(dir, 50.0, time, 0.74) + evalStarLayer(dir, 92.0, time * 0.85, 0.80) * 0.70;\n" +
            "            col += stars * starVis;\n" +
            "        }\n" +
            "        col += evalBokehOrbs(dir, time, 5);\n" +
            "\n" +
            "    } else if (mode == 7) {\n" +
            "        // 7. BIOLUMINESCENT FOREST (Bosque Bioluminiscente)\n" +
            "        vec3 cGround = vec3(0.03, 0.05, 0.12);\n" +
            "        vec3 cLow = vec3(0.06, 0.10, 0.26);\n" +
            "        vec3 cMid = vec3(0.12, 0.08, 0.30);\n" +
            "        vec3 cTop = vec3(0.04, 0.02, 0.12);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.18, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.15, 0.50, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.45, 0.92, h));\n" +
            "        float starVis = smoothstep(0.10, 0.32, h);\n" +
            "        if (starVis > 0.001) {\n" +
            "            vec3 stars = evalStarLayer(dir, 60.0, time * 0.9, 0.78);\n" +
            "            col += stars * starVis * 0.60;\n" +
            "        }\n" +
            "        col += evalBokehOrbs(dir, time, 7);\n" +
            "\n" +
            "    } else if (mode == 8) {\n" +
            "        // 8. CRIMSON DUSK (Crepusculo Carmesi)\n" +
            "        vec3 sunDir = normalize(vec3(0.55, 0.12, -0.82));\n" +
            "        vec3 sunHoriz = normalize(vec3(sunDir.x, 0.0, sunDir.z));\n" +
            "        float azSun = max(dir.x * sunHoriz.x + dir.z * sunHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.32, 0.15, 0.12) + vec3(0.20, 0.08, 0.04) * pow(azSun, 2.0);\n" +
            "        vec3 cLow = vec3(0.88, 0.28, 0.22) + vec3(0.12, 0.06, 0.02) * pow(azSun, 2.0);\n" +
            "        vec3 cMid = vec3(0.78, 0.20, 0.45);\n" +
            "        vec3 cTop = vec3(0.24, 0.08, 0.32);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.14, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.12, 0.42, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.38, 0.92, h));\n" +
            "        float sunDot = max(dot(dir, sunDir), 0.0);\n" +
            "        float aboveHoriz = smoothstep(0.01, 0.10, h);\n" +
            "        col += vec3(1.00, 0.42, 0.18) * pow(sunDot, 5.0) * 0.45 * aboveHoriz;\n" +
            "        col += vec3(1.00, 0.85, 0.50) * smoothstep(0.9950, 0.9990, sunDot) * 0.85 * aboveHoriz;\n" +
            "        col += evalBokehOrbs(dir, time, 8);\n" +
            "\n" +
            "    } else if (mode == 11) {\n" +
            "        // 11. DISTANT LIGHTNING (Tormenta Lejana - PRO)\n" +
            "        vec3 cGround = vec3(0.06, 0.06, 0.10);\n" +
            "        vec3 cLow = vec3(0.14, 0.13, 0.22);\n" +
            "        vec3 cMid = vec3(0.16, 0.14, 0.26);\n" +
            "        vec3 cTop = vec3(0.05, 0.04, 0.12);\n" +
            "        col = mix(cGround, cLow, smoothstep(0.0, 0.15, h));\n" +
            "        col = mix(col, cMid, smoothstep(0.12, 0.48, h));\n" +
            "        col = mix(col, cTop, smoothstep(0.44, 0.92, h));\n" +
            "        float cloudMask = smoothstep(0.08, 0.28, h) * (1.0 - smoothstep(0.65, 0.92, h));\n" +
            "        if (cloudMask > 0.001) {\n" +
            "            vec2 skyUv = dir.xz / (h + 0.30) + vec2(time * 0.006, time * 0.002);\n" +
            "            float n = fbm2(skyUv * 1.6);\n" +
            "            col = mix(col, vec3(0.24, 0.22, 0.35), n * cloudMask * 0.55);\n" +
            "        }\n" +
            "        col += evalLightningFlash(dir, time);\n" +
            "\n" +
            "    } else {\n" +
            "        // 0. MEADOW BOKEH (Default: Jardin Macro Bokeh f/1.4)\n" +
            "        vec3 sunDir = normalize(vec3(0.54, 0.42, -0.73));\n" +
            "        vec3 sunHoriz = normalize(vec3(sunDir.x, 0.0, sunDir.z));\n" +
            "        float azSun = max(dir.x * sunHoriz.x + dir.z * sunHoriz.z, 0.0);\n" +
            "        vec3 cGround = vec3(0.27, 0.34, 0.18) + vec3(0.11, 0.09, 0.03) * pow(azSun, 2.4);\n" +
            "        vec3 cCanopy = vec3(0.35, 0.49, 0.30) + vec3(0.14, 0.13, 0.04) * pow(azSun, 2.0);\n" +
            "        vec3 cHaze = vec3(0.56, 0.74, 0.70);\n" +
            "        vec3 cSky = vec3(0.34, 0.60, 0.86);\n" +
            "        col = mix(cGround, cCanopy, smoothstep(0.0, 0.18, h));\n" +
            "        col = mix(col, cHaze, smoothstep(0.15, 0.45, h));\n" +
            "        col = mix(col, cSky, smoothstep(0.40, 0.92, h));\n" +
            "\n" +
            "        // Soft out-of-focus garden foliage depth swells\n" +
            "        float foliageMask = smoothstep(0.02, 0.13, h) * (1.0 - smoothstep(0.20, 0.46, h));\n" +
            "        float swell = sin(dir.x * 4.1 + dir.z * 2.9) * 0.5 + cos(dir.z * 5.2 - dir.x * 3.3) * 0.5;\n" +
            "        col += vec3(0.05, 0.08, 0.02) * swell * foliageMask;\n" +
            "\n" +
            "        float sunDot = max(dot(dir, sunDir), 0.0);\n" +
            "        col += vec3(1.00, 0.92, 0.66) * pow(sunDot, 6.5) * 0.30 * smoothstep(0.02, 0.18, h);\n" +
            "        col += evalBokehOrbs(dir, time, 0);\n" +
            "    }\n" +
            "\n" +
            "    col *= skyExp;\n" +
            "    col = col / (vec3(1.0) + max(vec3(0.0), col - vec3(0.88)) * 0.38);\n" +
            "    return clamp(col, 0.0, 1.0);\n" +
            "}\n" +
            "\n" +
            "void main() {\n" +
            "    float skyExp = mix(1.0, clamp(uSceneExposure / 1.15, 0.45, 1.80), 0.70);\n" +
            "    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));\n" +
            "    float dither = (ign - 0.5) / 255.0;\n" +
            "\n" +
            "    // Pure Procedural Sky Dome path (0 seams, 0 faceting, 0 textures)\n" +
            "    if (uPartType == 2) {\n" +
            "        vec3 relPos = vec3(vLocalPos.x, max(vLocalPos.y + 0.015, 0.0), vLocalPos.z);\n" +
            "        vec3 skyDir = normalize(relPos);\n" +
            "        vec3 skyCol = evalSkyDome(skyDir, uDomeMode, uTime, skyExp);\n" +
            "        skyCol = applyColorFilter(skyCol, uColorMode);\n" +
            "        gl_FragColor = vec4(clamp(skyCol + vec3(dither), 0.0, 1.0), 1.0);\n" +
            "        return;\n" +
            "    }\n" +
            "\n" +
            "    vec3 N = normalize(vNormal);\n" +
            "    if (!gl_FrontFacing) {\n" +
            "        N = -N;\n" +
            "    }\n" +
            "    vec3 V = normalize(uCameraPos - vWorldPos);\n" +
            "    if (dot(N, V) < 0.0) {\n" +
            "        N = -N;\n" +
            "    }\n" +
            "\n" +
            "    vec3 baseColor;\n" +
            "    float alpha = 1.0;\n" +
            "    if (uHasTexture > 0.5) {\n" +
            "        vec2 sampleUv = (vTexCoord.x > 1.0) ? vec2(fract(vTexCoord.x), vTexCoord.y) : vTexCoord;\n" +
            "        vec4 tex = texture2D(uTexture, sampleUv);\n" +
            "        int effectiveFc = uFlowerColor;\n" +
            "        if (effectiveFc == 0 && vTexCoord.x > 1.0) {\n" +
            "            effectiveFc = int(floor(vTexCoord.x + 0.01));\n" +
            "        }\n" +
            "        baseColor = applyFlowerColor(tex.rgb, effectiveFc);\n" +
            "        alpha = tex.a;\n" +
            "        if (alpha < 0.25) discard;\n" +
            "    } else {\n" +
            "        baseColor = vec3(0.83, 0.85, 0.90);\n" +
            "    }\n" +
            "\n" +
            "    // Atmosphere-harmonized 3-point + hemisphere lighting\n" +
            "    float hemiFactor = N.y * 0.5 + 0.5;\n" +
            "    vec3 ambGround = vec3(0.20, 0.23, 0.19);\n" +
            "    vec3 ambSky = vec3(0.46, 0.50, 0.54);\n" +
            "    vec3 keyTint = vec3(1.00, 0.98, 0.93) * 0.72;\n" +
            "    vec3 fillTint = vec3(0.78, 0.88, 1.00) * 0.28;\n" +
            "    float rimBoost = 0.26;\n" +
            "    if (uDomeMode == 1) {\n" +
            "        // Golden sunset warm light\n" +
            "        ambGround = vec3(0.24, 0.18, 0.16);\n" +
            "        ambSky = vec3(0.54, 0.42, 0.46);\n" +
            "        keyTint = vec3(1.08, 0.86, 0.66) * 0.74;\n" +
            "        fillTint = vec3(0.72, 0.64, 0.92) * 0.26;\n" +
            "        rimBoost = 0.30;\n" +
            "    } else if (uDomeMode == 2) {\n" +
            "        // Enchanted starry moonlight (keeps flowers glowing softly while grounding grass)\n" +
            "        ambGround = vec3(0.10, 0.14, 0.17);\n" +
            "        ambSky = vec3(0.24, 0.33, 0.48);\n" +
            "        keyTint = vec3(0.74, 0.86, 1.04) * 0.54;\n" +
            "        fillTint = vec3(0.42, 0.68, 0.72) * 0.24;\n" +
            "        rimBoost = (uPartType == 1) ? 0.08 : 0.36;\n" +
            "    } else if (uDomeMode == 3) {\n" +
            "        // Crisp spring morning\n" +
            "        ambGround = vec3(0.21, 0.25, 0.21);\n" +
            "        ambSky = vec3(0.48, 0.54, 0.62);\n" +
            "        keyTint = vec3(1.02, 0.99, 0.95) * 0.73;\n" +
            "    } else if (uDomeMode == 4) {\n" +
            "        // Dreamy soft pastel\n" +
            "        ambGround = vec3(0.25, 0.24, 0.28);\n" +
            "        ambSky = vec3(0.52, 0.49, 0.58);\n" +
            "        keyTint = vec3(1.00, 0.95, 0.98) * 0.70;\n" +
            "    } else if (uDomeMode == 5) {\n" +
            "        // Aurora Boreal\n" +
            "        ambGround = vec3(0.08, 0.16, 0.16);\n" +
            "        ambSky = vec3(0.20, 0.38, 0.44);\n" +
            "        keyTint = vec3(0.65, 0.95, 0.90) * 0.62;\n" +
            "        fillTint = vec3(0.50, 0.35, 0.75) * 0.30;\n" +
            "        rimBoost = 0.38;\n" +
            "    } else if (uDomeMode == 7) {\n" +
            "        // Bioluminescent Forest\n" +
            "        ambGround = vec3(0.06, 0.08, 0.18);\n" +
            "        ambSky = vec3(0.22, 0.18, 0.42);\n" +
            "        keyTint = vec3(0.55, 0.85, 1.00) * 0.55;\n" +
            "        fillTint = vec3(0.85, 0.45, 0.85) * 0.32;\n" +
            "        rimBoost = 0.40;\n" +
            "    } else if (uDomeMode == 8) {\n" +
            "        // Crimson Dusk\n" +
            "        ambGround = vec3(0.28, 0.14, 0.12);\n" +
            "        ambSky = vec3(0.60, 0.26, 0.36);\n" +
            "        keyTint = vec3(1.12, 0.75, 0.50) * 0.76;\n" +
            "        fillTint = vec3(0.80, 0.40, 0.65) * 0.28;\n" +
            "        rimBoost = 0.32;\n" +
            "    } else if (uDomeMode == 11) {\n" +
            "        // Distant Lightning\n" +
            "        ambGround = vec3(0.08, 0.08, 0.12);\n" +
            "        ambSky = vec3(0.22, 0.22, 0.36);\n" +
            "        keyTint = vec3(0.70, 0.82, 1.05) * 0.60;\n" +
            "        fillTint = vec3(0.45, 0.38, 0.65) * 0.28;\n" +
            "        rimBoost = 0.36;\n" +
            "    }\n" +
            "\n" +
            "    vec3 ambient = mix(ambGround, ambSky, hemiFactor);\n" +
            "    vec3 L1 = normalize(vec3(0.58, 0.78, 0.52));\n" +
            "    float diff1 = max(dot(N, L1), 0.0);\n" +
            "    vec3 keyCol = keyTint * diff1;\n" +
            "\n" +
            "    vec3 L2 = normalize(vec3(-0.68, 0.35, -0.32));\n" +
            "    float diff2 = max(dot(N, L2), 0.0);\n" +
            "    vec3 fillCol = fillTint * diff2;\n" +
            "\n" +
            "    // Detect green botanical foliage so leaves/stems stay natural instead of petal-glowing\n" +
            "    float leafMask = smoothstep(0.02, 0.14, baseColor.g - max(baseColor.r, baseColor.b));\n" +
            "\n" +
            "    // Basal Contact AO & Mossy Root Blend for all 3D flowers & mushrooms (0 texture reads)\n" +
            "    float hGround = max(vLocalPos.y + 0.014, 0.0);\n" +
            "    float baseRimFade = (uPartType == 0) ? smoothstep(0.004, 0.068, hGround) : 1.0;\n" +
            "    float baseAO = (uPartType == 0) ? mix(0.46, 1.0, smoothstep(0.0, 0.068, hGround)) : 1.0;\n" +
            "    if (uPartType == 0 && hGround < 0.030) {\n" +
            "        float mossCreep = 1.0 - smoothstep(0.0, 0.028, hGround);\n" +
            "        baseColor = mix(baseColor, vec3(0.15, 0.22, 0.09), mossCreep * 0.42);\n" +
            "    }\n" +
            "\n" +
            "    vec3 H1 = normalize(L1 + V);\n" +
            "    float specPower = (uHasTexture > 0.5) ? 26.0 : 36.0;\n" +
            "    float specStrength = (uPartType == 1) ? 0.04 : ((uHasTexture > 0.5) ? 0.16 : 0.24);\n" +
            "    float spec = pow(max(dot(N, H1), 0.0), specPower) * specStrength * mix(1.0, 0.45, leafMask) * baseRimFade;\n" +
            "\n" +
            "    // Translucent petal Fresnel / Rim glow\n" +
            "    float ndv = max(dot(N, V), 0.0);\n" +
            "    float fresnel = pow(1.0 - ndv, 2.4);\n" +
            "    float wrapBack = max(dot(-N, L1) * 0.5 + 0.5, 0.0) * 0.32;\n" +
            "    vec3 rimTint = mix(vec3(0.96, 0.94, 1.00), min(baseColor * 1.45 + vec3(0.18), vec3(1.0)), 0.78);\n" +
            "    vec3 rimCol = (uPartType == 1) ? vec3(0.0) : (rimTint * fresnel * (rimBoost + wrapBack) * mix(1.0, 0.22, leafMask) * baseRimFade);\n" +
            "\n" +
            "    vec3 lit = (baseColor * (ambient + keyCol + fillCol) + vec3(spec) + rimCol) * baseAO;\n" +
            "    lit *= uLightIntensity;\n" +
            "    lit = lit / (vec3(1.0) + max(vec3(0.0), lit - vec3(0.85)) * 0.35);\n" +
            "\n" +
            "    // Floor Contact Shadows (under active flower + 6 mushroom clusters) & Horizon Mist\n" +
            "    if (uPartType == 1) {\n" +
            "        float rFloor = length(vLocalPos.xz);\n" +
            "        float floorAO = 1.0;\n" +
            "        if (uGroundAoScales.x > 0.01 && rFloor < 0.32 * uGroundAoScales.x) {\n" +
            "            float fShadow = mix(0.46, 1.0, smoothstep(0.020, 0.24, rFloor / uGroundAoScales.x));\n" +
            "            float bladeTipLift = smoothstep(-0.002, 0.048, vLocalPos.y);\n" +
            "            floorAO *= mix(fShadow, 0.96, bladeTipLift);\n" +
            "        }\n" +
            "        if (uGroundAoScales.y > 0.01 && rFloor < 0.78 * uGroundAoScales.y) {\n" +
            "            vec2 pH = vLocalPos.xz / uGroundAoScales.y;\n" +
            "            float dH = min(\n" +
            "                min(length(pH - vec2(-0.391, 0.335)), length(pH - vec2(-0.184, 0.463))),\n" +
            "                min(min(length(pH - vec2(0.228, 0.434)), length(pH - vec2(0.455, 0.274))),\n" +
            "                    min(length(pH - vec2(-0.423, -0.224)), length(pH - vec2(0.348, -0.353))))\n" +
            "            );\n" +
            "            floorAO *= mix(0.50, 1.0, smoothstep(0.018, 0.135, dH));\n" +
            "        }\n" +
            "        lit *= floorAO;\n" +
            "        float edgeFog = smoothstep(1.95, 3.70, rFloor);\n" +
            "        vec2 horizXZ = (rFloor > 1e-4) ? (vLocalPos.xz / rFloor) : vec2(0.0, 1.0);\n" +
            "        vec3 skyHoriz = evalSkyDome(vec3(horizXZ.x, 0.0, horizXZ.y), uDomeMode, uTime, skyExp);\n" +
            "        lit = mix(lit, skyHoriz, edgeFog);\n" +
            "    }\n" +
            "\n" +
            "    lit = applyColorFilter(lit, uColorMode);\n" +
            "    gl_FragColor = vec4(clamp(lit + vec3(dither), 0.0, 1.0), alpha);\n" +
            "}\n";


    // 2. Atmospheric Studio Backdrop Gradient Shader
    public static final String BACKDROP_VERTEX_SHADER =
            "attribute vec3 aPosition;\n" +
            "attribute vec2 aTexCoord;\n" +
            "varying vec2 vUv;\n" +
            "void main() {\n" +
            "    vUv = aTexCoord;\n" +
            "    gl_Position = vec4(aPosition.xy, 0.999, 1.0);\n" +
            "}\n";

    public static final String BACKDROP_FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "uniform vec3 uTopColor;\n" +
            "uniform vec3 uBottomColor;\n" +
            "uniform vec3 uGlowColor;\n" +
            "varying vec2 vUv;\n" +
            "void main() {\n" +
            "    vec3 base = mix(uBottomColor, uTopColor, smoothstep(0.0, 1.0, vUv.y));\n" +
            "    float dist = distance(vUv, vec2(0.5, 0.46));\n" +
            "    float glow = 1.0 - smoothstep(0.0, 0.68, dist);\n" +
            "    vec3 col = base + uGlowColor * (glow * 0.22);\n" +
            "    gl_FragColor = vec4(col, 1.0);\n" +
            "}\n";

    // 3. Animated Water Pond Disc Shader
    public static final String WATER_VERTEX_SHADER =
            "uniform mat4 uMVPMatrix;\n" +
            "attribute vec3 aPosition;\n" +
            "attribute vec2 aTexCoord;\n" +
            "varying vec2 vUv;\n" +
            "void main() {\n" +
            "    vUv = aTexCoord;\n" +
            "    gl_Position = uMVPMatrix * vec4(aPosition, 1.0);\n" +
            "}\n";

    public static final String WATER_FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "uniform sampler2D uTexture;\n" +
            "uniform float uHasTexture;\n" +
            "uniform float uTime;\n" +
            "uniform float uLightIntensity;\n" +
            "varying vec2 vUv;\n" +
            "void main() {\n" +
            "    vec2 centered = vUv - vec2(0.5);\n" +
            "    float r = length(centered) * 2.0;\n" +
            "    if (r > 1.0) discard;\n" +
            "    float edgeAlpha = 1.0 - smoothstep(0.68, 1.0, r);\n" +
            "    float ripple = sin(r * 18.0 - uTime * 2.2) * 0.008;\n" +
            "    float angle = uTime * 0.06;\n" +
            "    float ca = cos(angle);\n" +
            "    float sa = sin(angle);\n" +
            "    vec2 rotUv = vec2(centered.x * ca - centered.y * sa, centered.x * sa + centered.y * ca) + vec2(0.5 + ripple);\n" +
            "    vec3 col;\n" +
            "    if (uHasTexture > 0.5) {\n" +
            "        col = texture2D(uTexture, rotUv).rgb * uLightIntensity;\n" +
            "    } else {\n" +
            "        col = mix(vec3(0.08, 0.22, 0.36), vec3(0.16, 0.38, 0.56), 0.5 + ripple * 20.0) * uLightIntensity;\n" +
            "    }\n" +
            "    gl_FragColor = vec4(col, edgeAlpha * 0.86);\n" +
            "}\n";

    public static int createProgram(String vertexSource, String fragmentSource) {
        int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource);
        if (vs == 0) return 0;
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource);
        if (fs == 0) {
            GLES20.glDeleteShader(vs);
            return 0;
        }
        int program = GLES20.glCreateProgram();
        if (program == 0) return 0;

        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);

        int[] linkStatus = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0);
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);

        if (linkStatus[0] != GLES20.GL_TRUE) {
            Log.e(TAG, "Program link error: " + GLES20.glGetProgramInfoLog(program));
            GLES20.glDeleteProgram(program);
            return 0;
        }
        return program;
    }

    private static int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        if (shader == 0) return 0;
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] compiled = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0);
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile error (" + type + "): " + GLES20.glGetShaderInfoLog(shader));
            GLES20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }
}
