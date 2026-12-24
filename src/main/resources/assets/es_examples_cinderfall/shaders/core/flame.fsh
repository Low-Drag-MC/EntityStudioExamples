#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:fire.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
// squares across and up, how thick, how bright
uniform vec4 Flame;

in float vertexDistance;
in vec2 texCoord0;
in float age;
flat in float seed;

out vec4 fragColor;

// One tongue: burning gas that two eddies curl and pull apart as it cools.
void main() {
    float t = clamp(age, 0.0, 1.0);
    vec2 uv = ((floor(texCoord0 * Flame.xy) + 0.5) / Flame.xy - 0.5) * 2.0;
    float rim = 1.0 - smoothstep(0.79, 0.985, max(abs(uv.x), abs(uv.y)));
    float life = smoothstep(0.0, 0.115, t) * (1.0 - smoothstep(0.63, 1.0, t)) * rim;
    if (life < 0.002) {
        discard;
    }
    vec2 p = uv / vec2(0.32 + 0.74 * smoothstep(0.04, 0.74, t), 0.86 + 0.14 * t);
    p.x += 0.105 * sin(p.y * 4.6 + seed + 4.0 * t) + 0.046 * sin(10.0 * p.y - 8.0 * t + seed);
    vec2 w = p;
    for (int i = 0; i < 2; i++) {
        float side = float(i) * 2.0 - 1.0;
        vec2 at = vec2(side * (0.41 + 0.12 * sin(seed)), 0.17 * side + 0.58 * t - 0.28);
        w = fire_eddy(w, at, side * (1.1 + 0.41 * sin(seed + side)) * (0.5 + 0.5 * t), 5.8);
    }

    float around = length(w * vec2(1.0 + 0.49 * p.y, 1.0)) + 0.5 * smoothstep(0.49, 1.0, t);
    // so far out no gas is left, whatever the noise is
    if (around > 1.04) {
        discard;
    }

    vec2 q = w * vec2(2.48, 1.53) + vec2(13.7 * seed, -1.84 * t);
    float gas = 0.0;
    float share = 0.51;
    for (int i = 0; i < 3; i++) {
        gas += share * fire_noise(q);
        if (i == 1) {
            q = p * vec2(5.76, 2.69) + 0.54 * w + vec2(seed, -2.75 * t);
        }
        q = mat2(1.58, 1.31, -1.31, 1.58) * q + vec2(3.18, -0.73 * t);
        share *= 0.51;
    }

    float out_of = around + 0.66 * (gas - 0.46);
    float parting = abs(sin(6.8 * w.x + 4.3 * gas + 2.4 * w.y - 2.2 * t + seed));
    float gap = (1.0 - smoothstep(0.02, 0.29, parting)) * smoothstep(-0.38, 0.42, p.y + t * 0.47);
    float strands = sin(16.0 * w.x + 3.45 * w.y + gas * 6.0 - t * 4.0);
    float heat = clamp(1.64 - 1.49 * out_of - 0.91 * t + 0.124 * sin(seed) - 0.29 * gap + 0.081 * strands, 0.0, 1.0);
    float curl = exp(-abs(out_of - 0.55 + 0.065 * parting) * 38.0) * (1.0 - t);
    float skin = 1.0 - smoothstep(0.49, 0.63, out_of + 0.21 * gap);
    float alpha = life * Flame.z * (skin + 0.19 * curl);
    if (alpha < 0.004) {
        discard;
    }
    vec3 light = (fire_light(heat) + vec3(0.73, 0.22, 0.017) * curl) * Flame.w;
    alpha = clamp(alpha * (0.68 + 0.32 * smoothstep(0.05, 0.25, heat)), 0.0, 1.0);
    fragColor = linear_fog(vec4(light, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
