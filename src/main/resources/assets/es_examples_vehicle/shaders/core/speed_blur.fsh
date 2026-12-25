#version 150

// The picture drawn out along the lines that run from Focus, the point the car goes to; the car itself stays sharp.

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform float Strength;
uniform vec2 Focus;
// the rows of the matrix from clip space to the box the car is in, which goes from -1 to 1
uniform vec4 CarX;
uniform vec4 CarY;
uniform vec4 CarZ;
uniform vec4 CarW;

in vec2 texCoord;
out vec4 fragColor;

const int TAPS = 24;
// how much of its way back to the focus a pixel at the edge is drawn out over
const float LONGEST = 0.36;

float outsideCar(vec2 uv) {
    vec4 clip = vec4(vec3(uv, texture(DepthSampler, uv).r) * 2.0 - 1.0, 1.0);
    vec3 at = abs(vec3(dot(CarX, clip), dot(CarY, clip), dot(CarZ, clip)) / dot(CarW, clip));
    return smoothstep(0.98, 1.03, max(at.x, max(at.y, at.z)));
}

void main() {
    vec2 size = vec2(textureSize(DiffuseSampler, 0));
    vec4 here = texture(DiffuseSampler, texCoord);
    vec2 away = texCoord - Focus;
    float far = length(away * vec2(size.x / size.y, 1.0));
    float edge = smoothstep(0.04, 0.62, far);
    float drawn = Strength * (0.25 + 0.75 * edge) * outsideCar(texCoord);
    fragColor = here;
    if (drawn * far < 0.001) {
        return;
    }
    // each pixel's taps begin a little further on than its neighbour's, or the taps show as copies of what is bright
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 sum = vec3(0.0);
    vec3 all = vec3(0.0);
    for (int i = 0; i < TAPS; i++) {
        float q = (float(i) + jitter) / float(TAPS);
        vec2 uv = clamp(texCoord - away * drawn * LONGEST * q, 0.5 / size, 1.0 - 0.5 / size);
        vec3 light = texture(DiffuseSampler, uv).rgb;
        // red from the near end, blue from the far one; what is bright leaves more of itself on the way
        vec3 weight = vec3(1.25 - q, 1.0, 0.5 + q);
        weight *= 1.0 + 1.5 * smoothstep(0.65, 1.0, dot(light, vec3(0.299, 0.587, 0.114)));
        // the car is not drawn out over what is behind it
        weight *= outsideCar(uv);
        sum += weight * light;
        all += weight;
    }
    fragColor.rgb = all.g > 0.0 ? sum / all : here.rgb;
}
