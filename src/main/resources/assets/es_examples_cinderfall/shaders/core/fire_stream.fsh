#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>
#moj_import <es_examples_cinderfall:fire.glsl>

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
const float RUSH = 192.0 / 15.0;
const float RUSH_FINE = 384.0 / 15.0;
// squares to a block
const float SQUARES = 7.0;

// The heart of a stream of fire, on a hose that is wide open at its far end. Red is how far along it the front of the
// fire has come, alpha how much is left of it.
void main() {
    float t = lava_seconds(GameTime);
    vec2 size = vec2(Stream.y, Stream.x);
    vec2 at = (floor(texCoord0 * size * SQUARES) + 0.5) / SQUARES;
    float down = at.y / Stream.x;
    // read off a circle, so there is no seam round it
    float turn = at.x / Stream.y * 6.2831853;
    // whole turns in 1200 seconds too
    float bend = 0.5 * sin(at.y * 0.9 - t * 6.2831853 * 3.34) + 0.3 * sin(at.y * 2.3 - t * 6.2831853 * 5.41);
    vec2 circle = vec2(cos(turn), sin(turn)) * Stream.y / 6.2831853;
    float around = circle.x * 1.4 + circle.y * 2.9 + bend * (0.3 + down) + Stream.z;
    float broad = lava_noise(vec2(around, at.y * 0.42 - t * RUSH), 64);
    float fine = lava_noise(vec2(around * 2.2 + 37.0, at.y * 0.95 - t * RUSH_FINE), 64);
    float finest = lava_noise(vec2(around * 4.7 + 71.0, at.y * 1.9 - t * RUSH_FINE * 2.0), 64);
    float gas = 0.5 * broad + 0.32 * fine + 0.18 * finest;

    float front = vertexColor.r * 1.15;
    float ahead = smoothstep(0.0, 0.14, front - down + (gas - 0.5) * 0.2);
    float out_of = (1.0 - gas) * (0.62 + 0.75 * down) + Stream.w * down * down + (1.0 - vertexColor.a) * 0.9;
    float parting = abs(sin(around * 2.1 + gas * 5.0));
    float gap = (1.0 - smoothstep(0.04, 0.34, parting)) * smoothstep(0.12, 0.6, down);
    float alpha = (1.0 - smoothstep(0.5, 0.74, out_of + 0.24 * gap)) * ahead * (1.0 - smoothstep(0.72, 1.0, down));
    if (alpha < 0.01) {
        discard;
    }
    float heat = clamp(1.5 - 1.25 * out_of - 0.42 * down - 0.3 * gap, 0.0, 1.0);
    fragColor = linear_fog(vec4(fire_light(heat) * 1.1, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
