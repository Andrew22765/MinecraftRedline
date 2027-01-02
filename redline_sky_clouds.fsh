#version 150
#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 MainDepthSize;
};
in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform RedlineSkyConfig {
    float CloudDensity;
    float CloudSpeed;
    float CloudHeight;
    float SkyEnabled;
    float SunEnabled;
    float MoonEnabled;
    float StarfieldEnabled;
    float BlackHoleEnabled;
    float BlackHoleStrength;
    float MoonPhase;
    float RaySteps;
    vec4 CloudTint;
    vec4 SkyTopTint;
};

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i + vec3(0,0,0));
    float n100 = hash13(i + vec3(1,0,0));
    float n010 = hash13(i + vec3(0,1,0));
    float n110 = hash13(i + vec3(1,1,0));
    float n001 = hash13(i + vec3(0,0,1));
    float n101 = hash13(i + vec3(1,0,1));
    float n011 = hash13(i + vec3(0,1,1));
    float n111 = hash13(i + vec3(1,1,1));
    float x00 = mix(n000, n100, f.x);
    float x10 = mix(n010, n110, f.x);
    float x01 = mix(n001, n101, f.x);
    float x11 = mix(n011, n111, f.x);
    return mix(mix(x00, x10, f.y), mix(x01, x11, f.y), f.z);
}

float fbm(vec3 p) {
    float sum = 0.0;
    float amplitude = 0.52;
    mat3 rotate = mat3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);
    for (int octave = 0; octave < 5; ++octave) {
        sum += amplitude * noise3(p);
        p = rotate * p * 2.03 + 13.17;
        amplitude *= 0.48;
    }
    return sum;
}

vec3 skyGradient(vec2 uv) {
    float horizon = smoothstep(0.0, 1.0, uv.y);
    vec3 horizonColor = mix(vec3(0.76, 0.79, 0.84), CloudTint.rgb * 0.90, 0.34);
    vec3 zenith = mix(vec3(0.055, 0.085, 0.16), SkyTopTint.rgb, 0.46);
    return mix(horizonColor, zenith, horizon);
}

float drawStars(vec2 uv, float time) {
    vec2 grid = uv * vec2(420.0, 230.0);
    vec2 cell = floor(grid);
    vec2 local = fract(grid) - 0.5;
    float rnd = hash12(cell);
    float twinkle = 0.62 + 0.38 * sin(time * (1.2 + rnd * 2.8) + rnd * 22.0);
    float radius = mix(0.012, 0.045, hash12(cell + 17.31));
    float star = 1.0 - smoothstep(radius * 0.35, radius, length(local));
    return star * step(0.992, rnd) * twinkle;
}

vec4 renderClouds(vec2 uv, vec2 aspectUv, float time) {
    float horizonMask = smoothstep(0.43, 0.69, uv.y);
    float densityScale = clamp(CloudDensity, 0.05, 1.0);
    float steps = clamp(RaySteps, 8.0, 64.0);
    float accumulated = 0.0;
    float lightAccum = 0.0;
    vec2 drift = vec2(time * CloudSpeed * 0.012, -time * CloudSpeed * 0.006);

    for (int i = 0; i < 64; ++i) {
        if (float(i) >= steps) break;
        float t = (float(i) + 0.5) / steps;
        float altitude = mix(0.08, 1.0, t);
        float heightParallax = 160.0 / max(70.0, CloudHeight);
        vec2 p = aspectUv * (0.78 + altitude * 0.46) * heightParallax;
        p += drift * (0.55 + altitude * 1.4);
        vec3 q = vec3(p * 2.1, altitude * 3.25 + 0.21);
        float shape = fbm(q);
        float detail = fbm(q * 2.35 + vec3(8.7, 2.1, 4.3));
        float erosion = fbm(q * 4.8 + vec3(1.3, 5.2, 0.9));
        float field = shape * 0.68 + detail * 0.24 + erosion * 0.08;
        float threshold = 0.54 - densityScale * 0.17;
        float softEdge = smoothstep(threshold - 0.055, threshold + 0.12, field);
        float layerWeight = (0.22 + 0.78 * (1.0 - t)) * horizonMask / steps;
        float sampleDensity = softEdge * layerWeight * (0.48 + densityScale * 1.35);
        float before = accumulated;
        accumulated += (1.0 - accumulated) * sampleDensity;
        float sunFacing = clamp(0.5 + (detail - shape) * 2.6, 0.0, 1.0);
        lightAccum += (accumulated - before) * sunFacing;
    }

    accumulated = clamp(accumulated * 2.35, 0.0, 0.88);
    float silverLining = clamp(lightAccum * 4.2, 0.0, 1.0);
    vec3 cloudLit = mix(CloudTint.rgb * 0.68, vec3(1.0, 0.94, 0.83), silverLining * 0.64);
    cloudLit *= 0.78 + silverLining * 0.38;
    return vec4(cloudLit, accumulated);
}

vec3 celestial(vec2 uv, float time) {
    vec3 color = vec3(0.0);
    if (SunEnabled > 0.5) {
        vec2 sunPos = vec2(0.73, 0.73);
        float sunDist = length((uv - sunPos) * vec2(1.0, 1.28));
        float sunHalo = exp(-sunDist * 23.0) * 0.48 + exp(-sunDist * 7.0) * 0.18;
        float sunDisk = 1.0 - smoothstep(0.035, 0.043, sunDist);
        color += vec3(1.0, 0.84, 0.59) * (sunHalo + sunDisk * 1.85);
    }

    if (MoonEnabled > 0.5) {
    vec2 moonPos = vec2(0.25, 0.79);
    vec2 moonP = (uv - moonPos) * vec2(1.0, 1.12) / 0.036;
    float moonR = length(moonP);
    float moonDisk = 1.0 - smoothstep(0.91, 1.0, moonR);
    float phaseAngle = MoonPhase * 6.2831853;
    vec2 terminator = vec2(cos(phaseAngle), sin(phaseAngle) * 0.18);
    float litSide = smoothstep(-0.035, 0.035, dot(moonP, terminator));
    float moonCrater = fbm(vec3(moonP * 2.7, 3.6)) * 0.18;
    float moonGlow = exp(-moonR * 1.55) * 0.32;
    vec3 moonColor = mix(vec3(0.20, 0.23, 0.33), vec3(0.86, 0.91, 1.0), litSide);
    moonColor *= 0.87 + moonCrater;
    color += moonColor * moonDisk * 1.2 + vec3(0.48, 0.60, 1.0) * moonGlow;
    }
    return color;
}

vec3 blackHole(vec2 uv, float time, out float mask) {
    vec2 center = vec2(0.50, 0.58);
    vec2 delta = uv - center;
    float radius = length(delta);
    float strength = clamp(BlackHoleStrength, 0.0, 1.0);
    float eventHorizon = 0.031;
    float ring = exp(-pow((radius - 0.067) * 92.0, 2.0));
    float diskBand = exp(-pow((radius - 0.088) * 39.0, 2.0));
    float angle = atan(delta.y, delta.x);
    float swirl = sin(angle * 5.0 + time * 0.9 + radius * 45.0) * 0.5 + 0.5;
    float disk = diskBand * (0.64 + 0.36 * swirl) * strength;
    float halo = exp(-radius * 24.0) * 0.14 * strength;
    float lens = strength * 0.012 / max(radius, 0.017);
    mask = 1.0 - smoothstep(eventHorizon * 0.92, eventHorizon * 1.08, radius);
    vec3 hot = mix(vec3(1.0, 0.30, 0.07), vec3(0.45, 0.72, 1.0), clamp(0.5 + delta.y * 5.0, 0.0, 1.0));
    return hot * (disk * 1.8 + ring * 0.95 + halo) + vec3(lens * 0.4);
}

void main() {
    vec4 scene = texture(InSampler, texCoord);
    float depth = texture(MainDepthSampler, texCoord).r;
    if (depth < 0.99998) {
        fragColor = scene;
        return;
    }

    vec2 uv = texCoord;
    vec2 aspectUv = (uv - 0.5) * vec2(1.78, 1.0);
    float time = GameTime * 24000.0;
    vec3 baseSky = SkyEnabled > 0.5 ? skyGradient(uv) : scene.rgb;
    if (StarfieldEnabled > 0.5) {
        float stars = drawStars(uv, time) * smoothstep(0.46, 0.86, uv.y);
        baseSky += vec3(0.70, 0.80, 1.0) * stars;
    }
    if (SkyEnabled > 0.5) baseSky += celestial(uv, time);

    if (BlackHoleEnabled > 0.5) {
        float horizonMask;
        vec3 holeGlow = blackHole(uv, time, horizonMask);
        vec2 center = vec2(0.50, 0.58);
        vec2 d = uv - center;
        float r = max(length(d), 0.02);
        vec2 warped = center + d * (1.0 + BlackHoleStrength * 0.018 / (r * r + 0.001));
        vec3 warpedBackground = texture(InSampler, clamp(warped, 0.001, 0.999)).rgb;
        baseSky = mix(baseSky, warpedBackground,
                clamp(BlackHoleStrength * 0.72 * (1.0 - horizonMask), 0.0, 0.78));
        baseSky += holeGlow;
        baseSky *= 1.0 - horizonMask * 0.95;
    }

    vec4 cloud = renderClouds(uv, aspectUv, time);
    float cloudAlpha = cloud.a * (CloudDensity > 0.0 ? 1.0 : 0.0);
    vec3 result = mix(baseSky, cloud.rgb, cloudAlpha);
    float horizonFade = smoothstep(0.0, 0.05, uv.y);
    result = mix(scene.rgb, result, SkyEnabled > 0.5 ? 1.0 : max(cloudAlpha, horizonFade * 0.0));
    fragColor = vec4(result, scene.a);
}
