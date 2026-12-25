#version 330 core

#moj_import <fog.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform float GameTime;

in float vertexDistance;
in vec3 at;
flat in vec3 eye;
in vec3 seen;
in float strength;

out vec4 fragColor;

const int STEPS = 24;
const float SHOCKS = 5.5;
const float CORE_ENDS = 0.66;

const vec3 CORE = vec3(0.72, 0.88, 1.0);
const vec3 NEAR = vec3(0.10, 0.30, 1.0);
const vec3 MIDDLE = vec3(0.48, 0.20, 0.95);
const vec3 TAIL = vec3(1.0, 0.36, 0.08);

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

// -0.5 to 0.5
float noise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    vec2 e = vec2(0.0, 1.0);
    vec4 low = vec4(hash(cell), hash(cell + e.yxx), hash(cell + e.xyx), hash(cell + e.yyx));
    vec4 high = vec4(hash(cell + e.xxy), hash(cell + e.yxy), hash(cell + e.xyy), hash(cell + e.yyy));
    vec4 mid = mix(low, high, f.z);
    vec2 row = mix(mid.xz, mid.yw, f.x);
    return mix(row.x, row.y, f.y) - 0.5;
}

// The light a block of the flame gives off at `p`.
vec3 burning(vec3 p, float t) {
    float z = p.z;
    // blown about the more the farther it is from the nozzle, and torn there
    vec2 sway = vec2(noise(vec3(z * 2.6 - t * 9.0, 1.7, t)), noise(vec3(z * 2.6 - t * 9.0, 9.2, t))) * z * z * 0.7;
    float r = length(p.xy - sway);
    float torn = noise(vec3(p.xy * 2.6, z * 3.2 - t * 13.0)) + 0.5 * noise(vec3(p.xy * 5.5, z * 7.0 - t * 21.0));

    float rim = mix(0.30, 0.74, smoothstep(0.0, 0.22, z)) * pow(max(1.0 - z, 0.0), 0.7) + torn * (0.08 + 0.55 * z);
    float plume = smoothstep(rim, rim * 0.15, r) * (1.0 - z);
    vec3 hue = mix(NEAR, MIDDLE, smoothstep(0.02, 0.42, z + torn * 0.3));
    hue = mix(hue, TAIL, smoothstep(0.30, 0.80, z + torn * 0.5));
    vec3 light = hue * plume * plume * 5.5;

    // the core, pinched and bright where its shocks cross
    float shock = 0.5 + 0.5 * cos(6.2832 * (z * SHOCKS - 0.1));
    float thin = max(1.0 - z / CORE_ENDS, 0.0);
    float waist = 0.20 * sqrt(thin) * (0.5 + 0.5 * shock);
    float core = smoothstep(waist, waist * 0.2, r) * thin;
    return light + CORE * core * (3.0 + 15.0 * shock * shock * shock);
}

// Marched through from the side of its box that is seen to the one behind.
void main() {
    if (!gl_FrontFacing) {
        discard;
    }
    vec3 way = at - eye;
    vec3 inverse = 1.0 / (way + vec3(equal(way, vec3(0.0))) * 1e-5);
    vec3 a = (vec3(-1.0, -1.0, 0.0) - eye) * inverse;
    vec3 b = (vec3(1.0, 1.0, 1.0) - eye) * inverse;
    vec3 leaves = max(a, b);
    // 1 where it comes in: the way is from the eye to there
    float through = min(leaves.x, min(leaves.y, leaves.z)) - 1.0;
    if (through <= 0.0) {
        discard;
    }
    float t = fract(GameTime) * 1200.0;
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float part = through / float(STEPS);
    vec3 light = vec3(0.0);
    for (int i = 0; i < STEPS; i++) {
        light += burning(eye + way * (1.0 + part * (float(i) + jitter)), t);
    }
    light *= part * length(seen) * strength * linear_fog_fade(vertexDistance, FogStart, FogEnd);
    if (max(light.r, max(light.g, light.b)) < 0.004) {
        discard;
    }
    fragColor = vec4(light, 1.0);
}
