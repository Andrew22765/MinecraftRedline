#version 150

uniform float GameTime;
uniform float CloudDensity;
uniform float CloudSpeed;
uniform float CloudHeight;
uniform int RaySteps;
uniform vec2 ScreenSize;
uniform vec3 SunDirection;

in vec2 vUv;
out vec4 fragColor;

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0,0,0));
    float n100 = hash31(i + vec3(1,0,0));
    float n010 = hash31(i + vec3(0,1,0));
    float n110 = hash31(i + vec3(1,1,0));
    float n001 = hash31(i + vec3(0,0,1));
    float n101 = hash31(i + vec3(1,0,1));
    float n011 = hash31(i + vec3(0,1,1));
    float n111 = hash31(i + vec3(1,1,1));
    float x00 = mix(n000, n100, f.x);
    float x10 = mix(n010, n110, f.x);
    float x01 = mix(n001, n101, f.x);
    float x11 = mix(n011, n111, f.x);
    return mix(mix(x00, x10, f.y), mix(x01, x11, f.y), f.z);
}

float fbm(vec3 p) {
    float value = 0.0;
    float amplitude = 0.55;
    mat3 octave = mat3(1.6, 1.2, 0.0, -1.2, 1.6, 0.0, 0.0, 0.0, 1.7);
    for (int i = 0; i < 5; i++) {
        value += noise3(p) * amplitude;
        p = octave * p;
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    vec2 screen = (gl_FragCoord.xy / max(ScreenSize, vec2(1.0))) * 2.0 - 1.0;
    vec3 ray = normalize(vec3(screen.x * 1.15, screen.y * 0.62 + 0.12, 1.0));
    float planeY = CloudHeight / 220.0;
    float travel = (planeY - 0.02) / max(ray.y, 0.035);
    vec3 p = vec3(ray.x * travel, planeY, ray.z * travel) * 0.018;
    p.xz += vec2(GameTime * CloudSpeed * 0.002, GameTime * CloudSpeed * 0.0007);

    int steps = clamp(RaySteps, 8, 128);
    float transmittance = 1.0;
    float lightAccum = 0.0;
    float stepLength = 1.4 / float(steps);

    for (int i = 0; i < 128; i++) {
        if (i >= steps || transmittance < 0.015) break;
        vec3 samplePoint = p + ray * (float(i) * stepLength);
        float shape = fbm(samplePoint * 1.9);
        float base = fbm(samplePoint * 0.72 + vec3(0.0, 4.0, 0.0));
        float density = smoothstep(0.56 - CloudDensity * 0.18, 0.82, shape * 0.72 + base * 0.48);
        density *= smoothstep(0.0, 0.16, samplePoint.y) * (1.0 - smoothstep(0.8, 1.0, samplePoint.y));
        float sun = clamp(dot(normalize(SunDirection), normalize(vec3(0.2, 1.0, 0.3))), 0.0, 1.0);
        float illumination = 0.62 + sun * 0.38 + fbm(samplePoint + SunDirection * 0.8) * 0.12;
        float absorb = density * stepLength * 1.8;
        lightAccum += transmittance * density * illumination;
        transmittance *= exp(-absorb);
    }

    float alpha = clamp(lightAccum * 0.14, 0.0, 0.78);
    vec3 cloudColor = mix(vec3(0.37, 0.43, 0.56), vec3(1.0, 0.91, 0.78), clamp(SunDirection.y, 0.0, 1.0));
    fragColor = vec4(cloudColor * lightAccum, alpha);
}
