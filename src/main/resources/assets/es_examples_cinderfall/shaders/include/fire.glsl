// Fire and its smoke as the dragon breathes them: drawn in small squares, their heat in steps of colour.

float fire_noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    vec4 corners = fract(sin(dot(cell, vec2(37.0, 91.0)) + vec4(0.0, 37.0, 91.0, 128.0)) * 4375.713);
    return mix(mix(corners.x, corners.y, f.x), mix(corners.z, corners.w, f.x), f.y);
}

// How much of what is at `seen` from the eyes is there: less and less of what is right before them, as nothing would be
// seen but it.
float fire_clear_of_eyes(vec3 seen) {
    return smoothstep(0.45, 1.8, length(seen));
}

// Turns `p` about `at`, the more the nearer it is.
vec2 fire_eddy(vec2 p, vec2 at, float turn, float tight) {
    vec2 arm = p - at;
    float angle = turn * exp(-dot(arm, arm) * tight);
    float c = cos(angle);
    float s = sin(angle);
    return at + mat2(c, s, -s, c) * arm;
}

// Heat, 0 cooling to 1 hottest, as light: over 1 it blooms.
vec3 fire_light(float heat) {
    vec3 light = mix(vec3(0.32, 0.026, 0.045), vec3(0.94, 0.082, 0.016), smoothstep(0.152, 0.212, heat));
    light = mix(light, vec3(1.37, 0.31, 0.019), smoothstep(0.384, 0.46, heat));
    light = mix(light, vec3(1.55, 0.64, 0.047), smoothstep(0.60, 0.68, heat));
    return mix(light, vec3(1.69, 1.18, 0.50), smoothstep(0.83, 0.91, heat));
}
