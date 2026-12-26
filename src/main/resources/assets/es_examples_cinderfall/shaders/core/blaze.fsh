#version 330 core

#moj_import <fog.glsl>
#moj_import <es_examples_cinderfall:fire.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;
// a burning gas, page by page (tools/cinderfall/build_fire.py): red its heat, green how much of it is smoke
uniform sampler2D Book;
// pages across it and down, pages to each fire in it, how many fires
uniform vec4 Pages;
// pages a second, 0 for one read through once in a life; how bright; how many pages wide it is, for one that goes on
// from its right edge at its left; over how much of a page it sinks to nothing at either end
uniform vec4 Burn;
// for a wall one can get behind, blocks from an eye there: up to the first hardly there, from the second on whole. The
// same, it is as much there from either side
uniform vec2 Near;

in float vertexDistance;
in vec2 texCoord0;
in float age;
flat in float each;
in float there;
in vec3 seen;
in vec3 faces;

out vec4 fragColor;

void main() {
    float page = min(age * Pages.z, Pages.z - 1.0);
    float left = 1.0;
    if (Burn.x > 0.0) {
        page = mod(GameTime * 1200.0 * Burn.x + each * 7.0, Pages.z);
        left = smoothstep(0.0, 0.14, age) * (1.0 - smoothstep(0.66, 1.0, age));
    }
    if (Burn.w > 0.0) {
        left *= smoothstep(0.0, Burn.w, min(texCoord0.x, 1.0 - texCoord0.x) * Burn.z);
    }
    float across = texCoord0.x * Burn.z;
    if (Burn.z != 1.0 || Burn.w > 0.0) {
        across = fract(across + each * 0.381);
    }
    if (mod(each, 2.0) > 0.5) {
        across = 1.0 - across;
    }
    ivec2 pages = ivec2(Pages.xy);
    ivec2 size = textureSize(Book, 0) / pages;
    int at = int(page) + int(mod(floor(each * 0.5), Pages.w)) * int(Pages.z);
    ivec2 square = clamp(ivec2(vec2(across, 1.0 - texCoord0.y) * vec2(size)), ivec2(0), size - 1);
    vec4 gas = texelFetch(Book, ivec2(at % pages.x, at / pages.x) * size + square, 0);

    // going out it goes from its cool tips down
    float alpha = gas.a * (1.0 - smoothstep(gas.r, gas.r + 0.15, (1.0 - left) * 1.15)) * smoothstep(0.0, 0.3, left);
    alpha *= there * fire_clear_of_eyes(seen);
    // a wall of it looked at along itself is a line
    alpha *= smoothstep(0.04, 0.24, abs(dot(normalize(seen), normalize(faces))));
    if (Near.y > Near.x && dot(seen, faces) > 0.0) {
        alpha *= mix(0.07, 1.0, smoothstep(Near.x, Near.y, length(seen)));
    }
    // its smoke is thinner than its fire
    alpha *= 1.0 - 0.45 * gas.g;
    if (Burn.x > 0.0) {
        // no line where it meets the ground
        alpha *= smoothstep(0.0, 0.07, texCoord0.y + 0.03 * fire_noise(vec2(across * 24.0, page * 0.5)));
    }
    if (alpha < 0.01) {
        discard;
    }
    vec3 light = mix(fire_light(gas.r) * Burn.y, vec3(0.17, 0.125, 0.13), gas.g);
    fragColor = linear_fog(vec4(light, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
