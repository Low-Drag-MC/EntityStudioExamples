#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:fire.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
// squares across and up, how thick, how much of the fire's light its underside catches
uniform vec4 Flame;

in float vertexDistance;
in vec2 texCoord0;
in float age;
flat in float each;
in vec3 seen;

out vec4 fragColor;

// One puff of a fire's smoke: two lobes rolling over as they widen, lit from under while they are young.
void main() {
    float t = clamp(age, 0.0, 1.0);
    float seed = each * 0.37;
    vec2 uv = ((floor(texCoord0 * Flame.xy) + 0.5) / Flame.xy - 0.5) * 2.0;
    float rim = 1.0 - smoothstep(0.76, 0.98, max(abs(uv.x), abs(uv.y)));
    float life = smoothstep(0.04, 0.25, t) * (1.0 - smoothstep(0.47, 0.99, t)) * rim;
    if (life < 0.003) {
        discard;
    }
    vec2 p = uv / (0.34 + 0.79 * smoothstep(0.03, 0.86, t));
    vec2 w = p + 0.078 * sin(p.yx * vec2(6.0, 4.0) + vec2(seed, seed * 2.4) + t * 2.6);
    w += 0.034 * sin(12.0 * p.yx + 4.0 * w + vec2(-2.0, 3.0) * t + seed);
    for (int i = 0; i < 2; i++) {
        float side = float(i) * 2.0 - 1.0;
        vec2 at = vec2(side * (0.31 + 0.12 * cos(seed * 3.12 + side)), 0.04 + 0.19 * sin(2.0 * seed + side));
        w = fire_eddy(w, at, side * (1.05 + 0.64 * cos(4.0 * seed + side)) * (0.33 + t), 4.8);
    }

    vec2 q = 2.94 * w + vec2(7.8 * seed, -1.54 * t);
    float cloud = 0.0;
    float share = 0.53;
    for (int i = 0; i < 3; i++) {
        cloud += share * fire_noise(q);
        if (i == 1) {
            q = 5.4 * p + vec2(seed * 9.7, -t * 1.8) + w * 0.92;
        }
        q = mat2(1.63, 1.29, -1.29, 1.63) * q + vec2(-t, 3.26);
        share *= 0.51;
    }

    float out_of = length(w) * 0.27 + length(p) * 0.73 + (0.92 + 0.18 * t) * (cloud - 0.49)
            + 0.33 * smoothstep(0.46, 1.0, t);
    float mass = 0.54 * (1.0 - smoothstep(0.5, 0.66, out_of)) + 0.46 * (1.0 - smoothstep(0.33, 0.42, out_of));
    float alpha = mass * life * Flame.z * fire_clear_of_eyes(seen);
    if (alpha < 0.004) {
        discard;
    }
    float under = clamp(0.5 - w.y * 0.78 + 0.18 * sin(seed), 0.0, 1.0);
    float edge = exp(-abs(out_of - 0.594) * 12.0);
    float lit = (1.0 - smoothstep(0.09, 0.72, t)) * under * under;
    vec3 light = mix(vec3(0.101, 0.067, 0.111), vec3(0.318, 0.238, 0.285), smoothstep(0.43, 0.52, cloud + p.y * 0.21));
    light += vec3(1.4, 0.294, 0.032) * Flame.w * lit * (0.24 + 0.58 * edge + 0.26 * mass);
    light += vec3(0.18, 0.112, 0.086) * edge * (1.0 - mass);
    fragColor = linear_fog(vec4(light, clamp(alpha, 0.0, 1.0)), vertexDistance, FogStart, FogEnd, FogColor);
}
