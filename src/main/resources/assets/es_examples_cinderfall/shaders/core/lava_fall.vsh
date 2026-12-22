#version 330 core

#moj_import <fog.glsl>
#moj_import <photon:particle.glsl>
#moj_import <es_examples_cinderfall:lava.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform float GameTime;
uniform vec4 Fall;
uniform vec4 Sheet;

out float vertexDistance;
out vec2 texCoord0;

// The mesh runs the way of the fall; the lava heaves off it in lumps that run down with the flow.
void main() {
    ParticleData data = getParticleData();
    float x = (data.UV.x - 0.5) * Fall.y;
    float run = data.UV.y * Fall.x - lava_seconds(GameTime);
    float middle = 1.0 - pow(abs(data.UV.x * 2.0 - 1.0), 3.0);
    float lump = lava_noise(vec2(x * 0.8 + Fall.z, run * LAVA_FLOW), 64);
    vec3 at = data.Position + data.Normal * (lump - 0.35) * Sheet.x * middle;

    gl_Position = ProjMat * ModelViewMat * vec4(at, 1.0);
    vertexDistance = fog_distance(at, FogShape);
    texCoord0 = data.UV;
}
