#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>
#moj_import <es_examples_cinderfall:fire.glsl>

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

// how often a second the fire running outwards is drawn afresh, and how far it goes in that time
const float AGAIN = 1.3;
const float RUNS = 7.0;
// squares to a block
const float SQUARES = 6.0;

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
    at = (floor(at * SQUARES) + 0.5) / SQUARES;
    vec2 off = at - vec2(0.0, Floor.y);
    float away = length(off);
    vec2 way = off / max(away, 1e-3);
    float reach = vertexColor.r * (Floor.x + Floor.y) * 1.1;
    // how far outside the clear place, negative in it
    vec2 middle = vec2(0.0, -0.5 * (Clear.y + Clear.z));
    vec2 edge = abs(at - middle) - vec2(Clear.x, 0.5 * (Clear.z - Clear.y));
    float outside = length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0);
    // where no noise brings it: most of the floor at either end of the fire, and always the clear place
    if (rim > Floor.x || vertexColor.a < 0.01 || away - reach > 3.5 || outside < -1.4) {
        discard;
    }

    // two runs of noise going outwards, each started afresh while only the other is seen
    float gas = 0.0;
    float strands = 0.0;
    for (int i = 0; i < 2; i++) {
        float run = t * AGAIN + 0.5 * float(i);
        float gone = fract(run);
        float seen = 1.0 - abs(2.0 * gone - 1.0);
        // a whole number of 60 in the 1200 seconds lava_seconds starts over after
        vec2 from = at - way * RUNS * (gone - 0.5) + 7.3 * mod(floor(run), 60.0) + 31.0 * float(i);
        from += 5.0 * (vec2(fire_noise(from * 0.21 + 5.0), fire_noise(from * 0.21 + 47.0)) - 0.5);
        // drawn out along its way
        float broad = 0.0;
        float fine = 0.0;
        for (int k = 0; k < 3; k++) {
            broad += fire_noise((from + way * 0.9 * float(k)) * 0.4) / 3.0;
        }
        for (int k = 0; k < 3; k++) {
            fine += fire_noise((from + way * 0.9 * float(k)) * 1.25 + 2.0 * broad) / 3.0;
        }
        broad = 0.5 + 1.25 * (broad - 0.5);
        fine = 0.5 + 1.5 * (fine - 0.5);
        gas += seen * (0.5 * broad + 0.33 * fine + 0.17 * fire_noise(from * 3.1 + 2.6 * fine));
        strands += seen * abs(2.0 * fire_noise(from * 0.62 + 2.4 * fine + way * broad) - 1.0);
    }

    float burns = smoothstep(-0.2, Clear.w, outside + (gas - 0.5) * 1.6);
    float come = smoothstep(0.0, 5.0, reach - away + (gas - 0.5) * 5.0);
    float left = come * burns * vertexColor.a * (1.0 - smoothstep(Floor.x - 3.0, Floor.x, rim));
    float gap = 1.0 - smoothstep(0.05, 0.4, strands);
    float heat = clamp((gas - 0.34) * 2.5 - 0.26 * gap + 0.3 * exp(-away * 0.12) - 0.9 * (1.0 - left), 0.0, 1.0);
    // what does not burn is burnt
    float alpha = left * mix(0.72, 1.0, smoothstep(0.1, 0.25, heat));
    if (alpha < 0.01) {
        discard;
    }
    vec3 light = mix(vec3(0.055, 0.022, 0.024), fire_light(heat), smoothstep(0.06, 0.2, heat));
    fragColor = linear_fog(vec4(light, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
