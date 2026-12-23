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

const float RUN = 96.0 / 15.0;
const float RUN_FINE = 160.0 / 15.0;

// Fire running over the floor from where it comes down, round what stands in its way. Red is how far it has come, alpha
// how much is left of it; of one that only glows, how brightly it does.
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
    vec2 off = at - vec2(0.0, Floor.y);
    float away = length(off);
    vec2 way = off / max(away, 1e-3);
    float aside = way.x * 7.0 + way.y * 12.7;
    float broad = lava_fbm(vec2(aside, away * 0.32 - t * RUN * 0.5));
    float fine = lava_fbm(vec2(aside * 2.3 + 41.0, away * 0.85 - t * RUN_FINE * 0.5));
    float fire = 0.55 * broad + 0.45 * fine;

    // how far outside the clear place, negative in it
    vec2 middle = vec2(0.0, -0.5 * (Clear.y + Clear.z));
    vec2 edge = abs(at - middle) - vec2(Clear.x, 0.5 * (Clear.z - Clear.y));
    float outside = length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0);
    float burns = smoothstep(-0.2, Clear.w, outside + (fire - 0.5) * 1.2);

    float reach = vertexColor.r * (Floor.x + Floor.y) * 1.1;
    float come = smoothstep(0.0, 5.0, reach - away);
    float inside = (fire - 0.42) + 0.55 * come * burns - (1.0 - vertexColor.a) * 0.9
            - 0.8 * smoothstep(Floor.x - 3.0, Floor.x, rim);
    float alpha = smoothstep(0.0, 0.2, inside) * come * burns;
    if (alpha < 0.01) {
        discard;
    }
    float heat = 0.32 + 0.5 * inside + 0.4 * (fine - 0.5);
    fragColor = linear_fog(vec4(lava_light(max(heat, 0.3)), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
