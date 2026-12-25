// ZuiJin's ink: near black, torn, crimson where it is cut and white-hot at the edge that cuts.

float ink_hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// -0.5 to 0.5
float ink_noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(ink_hash(cell), ink_hash(cell + vec2(1.0, 0.0)), f.x),
        mix(ink_hash(cell + vec2(0.0, 1.0)), ink_hash(cell + 1.0), f.x),
        f.y) - 0.5;
}

// A line `width` wide where `off` is 0, never thinner than a pixel.
float ink_line(float off, float width) {
    return 1.0 - smoothstep(width * 0.3, width + 0.7 * fwidth(off), abs(off));
}

const vec3 INK_DARK = vec3(0.011, 0.006, 0.025);
const vec3 INK_LIT = vec3(0.14, 0.035, 0.092);
const vec3 INK_CRIMSON = vec3(1.0, 0.012, 0.05);
const vec3 INK_THREAD = vec3(1.6, 0.05, 0.10);
const vec3 INK_RIM = vec3(1.9, 0.22, 0.30);
const vec3 INK_WHITE = vec3(2.1, 1.75, 1.5);
