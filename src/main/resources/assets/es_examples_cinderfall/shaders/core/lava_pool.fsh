#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// 0, blocks across the fall, which stretch of noise, blocks from the middle to the rim
uniform vec4 Fall;

in float vertexDistance;
in vec2 texCoord0;

out vec4 fragColor;

// The lake where a fall goes in: white-hot under it, waves going out from it that break up as they go.
void main() {
    vec2 at = (texCoord0 - 0.5) * 2.0 * Fall.w;
    float t = lava_seconds(GameTime);
    float away = length(vec2(max(abs(at.x) - Fall.y * 0.4, 0.0), at.y));
    // read off a circle, the noise has no seam where an angle has one
    vec2 circle = at / max(length(at), 1e-4) * 2.2;
    float uneven = lava_fbm(vec2(circle.x + circle.y * 3.7 + Fall.z, away * 0.7 - t * LAVA_SLOW));
    float grain = lava_fbm(vec2(at.x * 1.6 + at.y * 0.9 + Fall.z, away * 1.6 - t * LAVA_FLOW));

    float wave = fract(away * 0.42 - t * 8.0 / 15.0 + (uneven - 0.5) * 1.1);
    float crest = smoothstep(0.55, 0.93, wave) * (1.0 - smoothstep(0.95, 1.0, wave));
    float reach = 1.0 - smoothstep(0.15, 1.0, away / (Fall.w * (0.72 + 0.4 * uneven)));
    float under = 1.0 - smoothstep(0.2, 1.5, away + (grain - 0.5) * 1.6);

    float heat = 0.34 + 0.5 * crest * reach + 0.75 * under + 0.3 * (grain - 0.5);
    float alpha = clamp(max(under, reach * (0.25 + 0.95 * crest) * (0.45 + 1.1 * grain)), 0.0, 1.0);
    if (alpha < 0.01) {
        discard;
    }
    fragColor = linear_fog(vec4(lava_light(heat), alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
