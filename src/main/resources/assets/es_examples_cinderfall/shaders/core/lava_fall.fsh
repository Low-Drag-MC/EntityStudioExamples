#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// seconds from spring to lake, blocks across, which stretch of noise, 0
uniform vec4 Fall;
// how far it heaves, how torn it is, how much of it is crust, 1 to fade its edges out rather than cut them
uniform vec4 Sheet;

in float vertexDistance;
in vec2 texCoord0;

out vec4 fragColor;

// texCoord0.y is how much of the way down's time the lava has taken to get here, so a pattern that goes by the time is
// drawn out as the lava speeds up.
void main() {
    float x = (texCoord0.x - 0.5) * Fall.y;
    float down = texCoord0.y;
    float run = down * Fall.x - lava_seconds(GameTime);
    float seed = Fall.z;

    float bend = lava_fbm(vec2(x * 0.7 + seed, run * LAVA_SLOW)) - 0.5;
    float xs = x + bend * 1.5;

    // the sides are torn, more the further it has fallen
    float side = (0.5 - abs(texCoord0.x - 0.5)) * Fall.y;
    float torn = lava_fbm(vec2(sign(x) * 11.0 + x * 0.6 + seed, run * LAVA_FLOW));
    float inside = side - torn * torn * (0.5 + 1.5 * down) * Sheet.y;
    // and it comes apart into strands
    float strand = lava_fbm(vec2(xs * 1.7 + seed + 7.0, run * LAVA_SLOW));
    float whole = strand - (0.2 + 0.2 * smoothstep(0.25, 1.0, down)) * Sheet.y;
    inside = min(inside, whole * 2.5);
    if (inside < 0.0) {
        discard;
    }

    float broad = lava_fbm(vec2(xs * 0.95 + seed + 31.0, run * LAVA_SLOW));
    float thread = lava_fbm(vec2(xs * 3.1 + seed + 57.0, run * LAVA_FLOW));
    float grain = lava_fbm(vec2(xs * 6.5 + seed + 83.0, run * LAVA_FAST));
    thread = 1.0 - abs(thread * 2.0 - 1.0) * 2.2;
    float heat = 0.42 + 0.3 * thread + 0.55 * (grain - 0.5);
    // crust rides on it in rafts, their rims glowing
    float raft = broad + 0.3 * (grain - 0.5) - (0.68 - 0.22 * Sheet.z);
    float crusted = smoothstep(0.0, 0.07, raft);
    heat = mix(heat, 0.02 + 0.4 * grain, crusted);
    heat += 0.2 * (1.0 - smoothstep(0.0, 0.06, abs(raft)));
    heat += 0.18 * exp(-inside * 12.0) + 0.15 * (1.0 - smoothstep(0.0, 0.15, down)) + 0.25 * smoothstep(0.9, 1.0, down);

    float alpha = Sheet.w > 0.5 ? smoothstep(0.0, 0.3, inside) * (1.0 - 0.55 * crusted) * smoothstep(0.0, 0.08, down) : 1.0;
    fragColor = linear_fog(vec4(lava_light(heat), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
