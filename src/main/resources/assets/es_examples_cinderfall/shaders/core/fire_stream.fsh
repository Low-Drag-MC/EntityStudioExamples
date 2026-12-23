#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// blocks along the stream, blocks round it, which stretch of noise, how torn it is
uniform vec4 Stream;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// Cells of noise it rushes by a second: a whole number of 64 cells in 1200 seconds (lava.glsl).
const float RUSH = 256.0 / 15.0;
const float RUSH_FINE = 448.0 / 15.0;

// Fire blown down a hose: noise that rushes along it, tearing it at its front and its far end. Red is how far the front
// has come, alpha how much is left of it.
void main() {
    float t = lava_seconds(GameTime);
    float along = texCoord0.y * Stream.x;
    // read off a circle, so there is no seam round it
    float turn = texCoord0.x * 6.2831853;
    vec2 circle = vec2(cos(turn), sin(turn)) * Stream.y / 6.2831853;
    float around = circle.x + circle.y * 2.3 + Stream.z;
    float broad = lava_fbm(vec2(around * 0.55, along * 0.32 - t * RUSH * 0.5));
    float fine = lava_fbm(vec2(around * 1.3 + 37.0, along * 0.7 - t * RUSH_FINE * 0.5));
    float fire = 0.6 * broad + 0.4 * fine;

    float front = vertexColor.r * 1.15;
    float ahead = smoothstep(0.0, 0.14, front - texCoord0.y);
    float tail = 1.0 - smoothstep(0.62, 1.0, texCoord0.y);
    float solid = ahead * (0.35 + 0.65 * tail);
    float inside = fire - 0.5 + solid * 0.62 - Stream.w * 0.3 - (1.0 - vertexColor.a) * 0.8;
    float alpha = smoothstep(0.0, 0.14, inside) * ahead;
    if (alpha < 0.01) {
        discard;
    }
    float heat = 0.42 + 0.75 * inside + 0.3 * (fine - 0.5) - 0.22 * texCoord0.y;
    fragColor = linear_fog(vec4(lava_light(max(heat, 0.36)), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
