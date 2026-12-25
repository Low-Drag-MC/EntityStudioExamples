#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>
#moj_import <es_examples_cinderfall:ink.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// The ink the crescent leaves behind: x from tip to tip, y back along the way it came. It thins out into strands, a few
// of them still alight.
void main() {
    float t = lava_seconds(GameTime);
    float along = texCoord0.x * 2.0 - 1.0;
    float back = texCoord0.y;
    float middle = 1.0 - along * along;

    float warp = ink_noise(vec2(along * 1.7 + 5.0, back * 2.0 - t * 2.2));
    float strand = ink_noise(vec2(along * 11.0 + warp * 2.2, back * 1.1 - t * 3.3));
    float fine = ink_noise(vec2(along * 31.0 + warp * 4.0, back * 2.6 - t * 6.0));
    float body = 0.62 * strand + 0.38 * fine + 0.35 * warp;

    float thins = mix(0.40, -0.42, pow(back, 0.7)) - 0.5 * (1.0 - smoothstep(0.0, 0.5, middle));
    float ink = smoothstep(0.0, 0.10, body + thins);
    float lit = ink_line(body + thins - 0.05, 0.035) * (1.0 - smoothstep(0.35, 0.9, back));
    float thread = ink_line(strand - 0.10 + 0.2 * warp, 0.018) * smoothstep(0.0, 0.25, fine + 0.12) * (1.0 - smoothstep(0.5, 1.0, back));

    vec3 color = mix(INK_DARK, INK_LIT, clamp(0.2 + fine * 1.2, 0.0, 1.0));
    color += INK_CRIMSON * (lit * 0.8 + 0.25 * exp(-back * 6.0));
    color += INK_THREAD * thread * 0.8;

    float alpha = max(ink * 0.85 * (1.0 - 0.6 * back), max(lit * 0.75, thread * 0.8));
    alpha *= smoothstep(0.0, 0.12, back) * (1.0 - smoothstep(0.75, 1.0, back)) * smoothstep(0.0, 0.25, 1.0 - abs(along));
    alpha *= vertexColor.a;
    if (alpha < 0.008) {
        discard;
    }
    fragColor = linear_fog(vec4(color, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
