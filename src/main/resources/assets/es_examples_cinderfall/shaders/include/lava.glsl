// The arena's running lava: noise that runs down with it, and heat to colour.

// Seconds. GameTime starts over every 1200 of them.
float lava_seconds(float gameTime) {
    return gameTime * 1200.0;
}

// How many cells of noise go by a second. What goes round in 1200 seconds is a whole number of the noise's 64 cells, so
// nothing jumps when the time starts over: the noise goes by at one of these.
const float LAVA_SLOW = 16.0 / 15.0;
const float LAVA_FLOW = 24.0 / 15.0;
const float LAVA_FAST = 48.0 / 15.0;

float lava_hash(ivec2 p) {
    uint n = uint(p.x) * 1597334677u ^ uint(p.y) * 3812015801u;
    n = (n ^ (n >> 15)) * 2246822519u;
    n ^= n >> 13;
    return float(n & 0xffffu) / 65535.0;
}

// Repeats every `period` along y, a power of two.
float lava_noise(vec2 p, int period) {
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    ivec2 a = ivec2(cell);
    int y0 = a.y & (period - 1);
    int y1 = (y0 + 1) & (period - 1);
    return mix(
        mix(lava_hash(ivec2(a.x, y0)), lava_hash(ivec2(a.x + 1, y0)), f.x),
        mix(lava_hash(ivec2(a.x, y1)), lava_hash(ivec2(a.x + 1, y1)), f.x),
        f.y);
}

float lava_fbm(vec2 p) {
    float sum = 0.0;
    float share = 0.5;
    int period = 64;
    for (int i = 0; i < 4; i++) {
        sum += share * lava_noise(p + float(i) * vec2(17.3, 0.0), period);
        p *= 2.0;
        period *= 2;
        share *= 0.5;
    }
    return sum / 0.9375;
}

// Heat, 0 crust to 1 white-hot, as light: over 1 it blooms.
vec3 lava_light(float heat) {
    vec3 light = mix(vec3(0.035, 0.012, 0.014), vec3(0.32, 0.03, 0.012), smoothstep(0.05, 0.28, heat));
    light = mix(light, vec3(1.05, 0.17, 0.02), smoothstep(0.25, 0.5, heat));
    light = mix(light, vec3(1.7, 0.55, 0.07), smoothstep(0.48, 0.72, heat));
    light = mix(light, vec3(2.3, 1.25, 0.33), smoothstep(0.7, 0.9, heat));
    return mix(light, vec3(2.8, 2.1, 1.05), smoothstep(0.9, 1.1, heat));
}
