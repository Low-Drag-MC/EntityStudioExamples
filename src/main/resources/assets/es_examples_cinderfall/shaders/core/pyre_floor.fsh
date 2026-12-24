#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// blocks from the middle of the floor to its rim, how far off the middle the fire comes down (+z), 1 for a floor that
// only glows in its cracks before the fire comes, 0
uniform vec4 Floor;
// what stands clear of it: half as wide, from here to there behind the middle (-z), how soft its edge is
uniform vec4 Clear;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// squares to a block
const float SQUARES = 10.0;

// The floor scorched from where the fire comes down on it, round what stands in its way: burnt black and split, what is
// under it glowing. Red is how far the fire has come, alpha how much of its heat is left; of one that only glows, how
// brightly it does.
void main() {
    vec2 at = (texCoord0 - 0.5) * 2.0 * Floor.x;
    float rim = length(at);
    float t = lava_seconds(GameTime);
    if (Floor.z > 0.5) {
        float swell = lava_fbm(at * 0.16 + vec2(9.0, t * LAVA_SLOW * 0.5));
        float vein = 1.0 - abs(2.0 * lava_fbm(at * 0.42 + 0.9 * swell) - 1.0);
        vec2 to = abs(at + vec2(0.0, 0.5 * (Clear.y + Clear.z))) - vec2(Clear.x, 0.5 * (Clear.z - Clear.y));
        float off = length(max(to, 0.0)) + min(max(to.x, to.y), 0.0);
        float in_it = smoothstep(0.0, Clear.w, off) * (1.0 - smoothstep(Floor.x - 3.0, Floor.x, rim));
        float lit = vertexColor.a * in_it;
        // the edge of what will burn is a line of its own
        float line = exp(-3.0 * abs(off - 0.35)) * vertexColor.a * step(rim, Floor.x - 2.0);
        float hot = max(smoothstep(0.86 - 0.12 * vertexColor.a, 1.0, vein) * lit, 0.8 * line);
        float haze = 0.28 * lit * (0.5 + swell);
        float glow = max(hot, haze);
        if (glow < 0.01) {
            discard;
        }
        fragColor = linear_fog(vec4(lava_light(0.3 + 0.42 * hot), glow), vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    at = (floor(at * SQUARES) + 0.5) / SQUARES;
    vec2 off = at - vec2(0.0, Floor.y);
    float away = length(off);
    float reach = vertexColor.r * (Floor.x + Floor.y) * 1.1;
    // how far outside the clear place, negative in it
    vec2 middle = vec2(0.0, -0.5 * (Clear.y + Clear.z));
    vec2 edge = abs(at - middle) - vec2(Clear.x, 0.5 * (Clear.z - Clear.y));
    float outside = length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0);
    // where no noise brings it: most of the floor at either end of the fire, and always the clear place
    if (rim > Floor.x || vertexColor.a < 0.01 || away - reach > 3.5 || outside < -1.4) {
        discard;
    }

    float swell = lava_fbm(at * 0.16 + vec2(9.0, t * LAVA_SLOW * 0.5));
    float grain = lava_fbm(at * 0.9 + 31.0);
    float vein = 1.0 - abs(2.0 * lava_fbm(at * 0.42 + 0.9 * swell) - 1.0);
    float finer = 1.0 - abs(2.0 * lava_fbm(at * 1.1 + 1.4 * swell + 17.0) - 1.0);
    float burns = smoothstep(-0.2, Clear.w, outside + (grain - 0.5) * 1.6);
    float come = smoothstep(0.0, 5.0, reach - away + (grain - 0.5) * 5.0);
    float left = come * burns * (1.0 - smoothstep(Floor.x - 3.0, Floor.x, rim));
    // hottest under the fire's front and where it comes down
    float fresh = exp(-0.12 * max(reach - away, 0.0)) + 0.8 * exp(-0.16 * away);
    float hot = max(smoothstep(0.8, 1.0, vein), 0.7 * smoothstep(0.86, 1.0, finer));
    hot = clamp(hot * (0.7 + 0.5 * swell) + 0.3 * fresh * grain, 0.0, 1.0) * vertexColor.a;
    vec3 light = vec3(0.045, 0.026, 0.026) * (0.6 + 0.8 * grain) + vec3(0.42, 0.075, 0.012) * vertexColor.a * (0.3 + swell);
    light = mix(light, lava_light(0.22 + 0.42 * hot), smoothstep(0.12, 0.6, hot));
    float alpha = left * mix(0.82, 1.0, hot) * smoothstep(0.0, 0.35, vertexColor.a);
    if (alpha < 0.01) {
        discard;
    }
    fragColor = linear_fog(vec4(light, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
