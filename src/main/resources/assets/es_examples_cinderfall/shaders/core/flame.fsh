#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// blocks across and tall; how much wider than the flame its quad is, for what flies off to its sides; 0
uniform vec4 Flame;

in float vertexDistance;
in vec2 texCoord0;
flat in float seed;

out vec4 fragColor;

// Cells of noise it rises by a second: as the lava's (lava.glsl), a whole number of 64 cells in 1200 seconds.
const float FLAME_SWAY = 32.0 / 15.0;
const float FLAME_RISE = 56.0 / 15.0;
const float FLAME_LICK = 96.0 / 15.0;

// Noise that rises, eating into a round foot drawn up to a point: the more the higher, so it comes apart into tongues.
void main() {
    float seconds = lava_seconds(GameTime);
    float across = Flame.x;
    float up = clamp(texCoord0.y, 0.0, 1.0);
    float x = (texCoord0.x - 0.5) * across * Flame.z;
    float y = up * Flame.y;

    float bend = lava_fbm(vec2(x * 0.55 + seed, y * 0.6 - seconds * FLAME_SWAY)) - 0.5;
    float xs = x + bend * (0.2 + 1.1 * up) * across * 0.42;
    float foot = 1.0 - clamp(up / 0.24, 0.0, 1.0);
    float reach = 0.5 * across * sqrt(1.0 - foot * foot) * pow(1.0 - up, 0.75);
    float middle = 1.0 - abs(xs) / max(reach, 0.001);

    float broad = lava_fbm(vec2(xs * 1.15 + seed + 31.0, y * 0.62 - seconds * FLAME_RISE));
    float fine = lava_fbm(vec2(xs * 2.6 + seed + 57.0, y * 1.35 - seconds * FLAME_LICK));
    float tongues = 0.65 * broad + 0.35 * fine - 0.5;
    float inside = 0.62 * middle + tongues * (1.0 + 1.5 * up) - 0.42 * up + 0.08;
    float alpha = smoothstep(0.0, 0.09, inside) * smoothstep(0.0, 0.1, up);
    if (alpha < 0.004) {
        discard;
    }
    float heat = max(0.4 + 0.95 * inside - 0.16 * up + 0.25 * (fine - 0.5), 0.38);
    fragColor = linear_fog(vec4(lava_light(heat), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
