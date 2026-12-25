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

// The blade's crescent as it flies: x from tip to tip, y from the edge that cuts back to where the ink is torn off.
// Alpha is how much of it is left, going from the tips and the torn side.
void main() {
    float t = lava_seconds(GameTime);
    float left = vertexColor.a;
    float along = texCoord0.x * 2.0 - 1.0;
    float back = texCoord0.y;
    float middle = 1.0 - along * along;

    float warp = ink_noise(vec2(along * 2.1, back * 1.3 - t * 2.3));
    float fray = ink_noise(vec2(along * 9.0 + warp * 2.0, back * 1.9 - t * 7.0));
    float grain = ink_noise(vec2(along * 27.0 + warp * 3.0, back * 4.0 - t * 11.0));
    float torn = 0.72 * fray + 0.28 * grain;

    // the ink, in tongues torn off backwards
    float ends = 0.10 + 0.72 * pow(max(middle, 0.0), 0.6) + torn * (0.55 + 0.35 * back);
    ends *= mix(0.25, 1.0, left);
    float ink = smoothstep(-0.02, 0.05, ends - back);
    float slit = smoothstep(0.20, 0.34, ink_noise(vec2(along * 13.0 - 3.0 + warp * 2.0, back * 1.2 - t * 5.0)) + 0.25 * grain)
        * smoothstep(0.30, 0.62, back);
    ink *= 1.0 - 0.95 * slit;

    // the edge: thin, white-hot in the middle, crimson out to the tips
    float cut = back - 0.055 - 0.012 * warp;
    float heat = smoothstep(0.0, 0.75, middle) * left;
    float rim = ink_line(cut, 0.020 + 0.030 * middle);
    float core = ink_line(cut - 0.004, 0.010 + 0.018 * middle) * smoothstep(0.12, 0.7, middle);
    float bleed = exp(-max(cut, 0.0) * 13.0) * step(0.0, cut) + exp(-max(-cut, 0.0) * 60.0) * step(cut, 0.0);

    // threads of it pulled along the ink
    float thread = ink_line(back - 0.30 - 0.16 * sin(along * 2.6 + 0.7) - 0.18 * warp, 0.010);
    thread = max(thread, ink_line(back - 0.52 + 0.20 * along * along - 0.22 * fray, 0.008) * 0.8);
    thread *= smoothstep(-0.22, 0.12, fray + warp) * smoothstep(0.05, 0.4, middle);
    float lip = ink_line(ends - back - 0.03, 0.03) * smoothstep(0.12, 0.3, back);

    vec3 color = mix(INK_DARK, INK_LIT, clamp(0.25 + torn * 1.1, 0.0, 1.0));
    color += INK_CRIMSON * (bleed * 0.85 + lip * 0.55);
    color += INK_THREAD * thread;
    color = mix(color, INK_RIM, rim * (0.45 + 0.55 * heat));
    color = mix(color, INK_WHITE, core * heat);

    float alpha = max(ink * (0.97 - 0.25 * back), max(rim, max(thread * 0.9, lip * 0.75)));
    alpha = max(alpha, bleed * 0.55);
    alpha *= smoothstep(0.0, 0.10, 1.0 - abs(along)) * smoothstep(0.0, 0.03, back) * (1.0 - smoothstep(0.88, 1.0, back));
    alpha *= smoothstep(0.0, 0.25, left);
    if (alpha < 0.008) {
        discard;
    }
    fragColor = linear_fog(vec4(color, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
