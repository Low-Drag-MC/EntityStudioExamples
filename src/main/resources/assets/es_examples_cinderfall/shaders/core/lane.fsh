#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// blocks long and wide, 0, 0
uniform vec4 Lane;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const float RUN = 48.0 / 15.0;

// A way burnt into the ground: its two edges, arrows of heat running down it, and the heat that fills it from its start
// as the time runs out. Red is how much of that has gone by, alpha how much of it all shows.
void main() {
    float t = lava_seconds(GameTime);
    float along = texCoord0.y * Lane.x;
    float aside = abs(texCoord0.x - 0.5) * Lane.y;
    float half_width = Lane.y * 0.5;
    float grain = lava_fbm(vec2(aside * 1.7 + 13.0, along * 0.9 - t * 16.0 / 15.0));

    float edge = 1.0 - smoothstep(0.05, 0.42, abs(half_width - 0.45 - aside) + (grain - 0.5) * 0.35);
    // the head of each arrow is ahead of its sides
    float arrow = fract((along + aside * 0.9 - t * RUN * 2.5) / 5.0);
    float runs = smoothstep(0.55, 0.9, arrow) * (1.0 - smoothstep(0.93, 1.0, arrow)) * step(aside, half_width - 0.6);
    float filled = smoothstep(0.0, 0.05, vertexColor.r - texCoord0.y);
    float line = 1.0 - smoothstep(0.0, 0.035, abs(vertexColor.r - texCoord0.y));

    float inner = 1.0 - smoothstep(half_width - 0.7, half_width - 0.3, aside);
    float alpha = max(edge, max(runs * 0.75, inner * (0.13 + 0.42 * filled * (0.5 + grain)) + inner * line * 0.7));
    alpha *= vertexColor.a * smoothstep(0.0, 0.04, texCoord0.y) * (1.0 - smoothstep(0.96, 1.0, texCoord0.y));
    if (alpha < 0.01) {
        discard;
    }
    float heat = 0.42 + 0.3 * edge + 0.28 * runs + 0.18 * filled + 0.3 * line + 0.2 * (grain - 0.5);
    fragColor = linear_fog(vec4(lava_light(heat), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
