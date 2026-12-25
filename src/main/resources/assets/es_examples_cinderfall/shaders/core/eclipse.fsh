#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:ink.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const float RADIUS = 0.36;

// Noise round a circle: the same where it closes.
float round_noise(vec2 way, float turns, float out_) {
    return ink_noise(way * turns + vec2(out_, -out_ * 0.7) + 40.0);
}

// Where the two crescents meet: the light goes out in a black disc with fire round its rim, the two cuts across it, and
// it falls in on itself. Red is how far along it is.
void main() {
    float age = vertexColor.r;
    vec2 p = (texCoord0 - 0.5) * 2.0;
    float r = length(p);
    vec2 way = p / max(r, 1e-4);

    float opens = 1.0 - pow(1.0 - clamp(age / 0.22, 0.0, 1.0), 3.0);
    float falls = smoothstep(0.48, 0.92, age);
    float radius = RADIUS * opens * (1.0 - falls * falls);
    float wobble = 0.018 * round_noise(way, 2.3, age * 9.0) + 0.05 * falls * round_noise(way, 4.0, age * 14.0);
    float off = r - radius - wobble;

    // rays of it, drawn out and thinning
    float ray = round_noise(way, 5.0, age * 2.2 - r * 0.5);
    float spike = round_noise(way, 17.0, age * 1.1 - r * 0.7);
    float reach = (0.10 + 0.34 * opens) * (0.45 + 1.2 * max(ray + 0.25, 0.0) + 0.7 * max(spike, 0.0)) * (1.0 - 0.8 * falls);
    float corona = exp(-max(off, 0.0) / max(reach * 0.30, 1e-3)) * step(0.0, off);
    float streaks = smoothstep(0.02, 0.42, spike + 0.5 * ray) * exp(-max(off, 0.0) / max(reach * 0.62, 1e-3)) * step(0.0, off);
    float rim = ink_line(off, 0.011 * (1.0 - falls) + 0.003);
    float inner = exp(-max(-off, 0.0) * 26.0) * step(off, 0.0);

    // ink thrown off the rim
    float ink = smoothstep(0.10, 0.26, round_noise(way, 8.0, age * 3.0 - r * 1.8) + 0.5 * round_noise(way, 21.0, r * 2.0))
        * smoothstep(0.0, 0.05, off) * (1.0 - smoothstep(0.22, 0.52, off - 0.25 * age)) * smoothstep(0.10, 0.3, age);

    float light = (1.0 - smoothstep(0.55, 0.95, age));
    float dark = (1.0 - smoothstep(-0.012, 0.012, off)) * step(0.004, radius);
    vec3 color = INK_DARK * 0.6;
    color += INK_CRIMSON * inner * 0.75 * light;
    color += INK_CRIMSON * corona * 1.25 * light + INK_THREAD * streaks * light;
    color = mix(color, INK_WHITE, rim * light);
    color = mix(color, INK_WHITE, corona * corona * corona * 0.8 * light);
    float alpha = max(dark, max(rim, max(corona * 0.95, streaks * 0.9)) * light);
    alpha = max(alpha, ink * 0.85 * (1.0 - smoothstep(0.6, 1.0, age)));

    // the two cuts, opened from where they start and shut after it
    for (int i = 0; i < 2; i++) {
        float at = age - 0.03 * float(i);
        vec2 dir = normalize(i == 0 ? vec2(-0.82, 0.57) : vec2(0.82, 0.57));
        float along = dot(p, dir);
        float aside = dot(p, vec2(-dir.y, dir.x)) + 0.10 * (along * along - 0.35) * (i == 0 ? 1.0 : -1.0);
        float head = mix(-1.0, 1.05, smoothstep(0.0, 0.12, at));
        float tail = mix(-1.0, 1.05, smoothstep(0.16, 0.62, at));
        float shown = (1.0 - smoothstep(head - 0.12, head, along)) * smoothstep(tail - 0.05, tail + 0.25, along);
        float width = 0.030 * (1.0 - along * along * 0.95) * (1.0 - smoothstep(0.1, 0.65, at) * 0.75);
        float edge = ink_line(aside, max(width, 1e-4)) * shown * step(abs(along), 1.0);
        float glow = exp(-abs(aside) / max(width * 1.6, 1e-3)) * shown * (1.0 - smoothstep(0.6, 1.0, abs(along)));
        color = mix(color, INK_CRIMSON * 1.3, glow * 0.8);
        color = mix(color, INK_WHITE * 1.1, edge);
        alpha = max(alpha, max(edge, glow * 0.8));
    }

    alpha *= (1.0 - smoothstep(0.9, 1.0, r)) * vertexColor.a;
    if (alpha < 0.008) {
        discard;
    }
    fragColor = linear_fog(vec4(color, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
