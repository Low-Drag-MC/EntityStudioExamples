#version 330 core

#moj_import <fog.glsl>
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out float vertexDistance;
out vec2 texCoord0;
flat out float seed;

void main() {
    ParticleData data = getParticleData();
    gl_Position = ProjMat * ModelViewMat * vec4(data.Position, 1.0);
    vertexDistance = fog_distance(data.Position, FogShape);
    texCoord0 = vec2(data.UV.x, 1.0 - data.UV.y);
    // each flame is started with a shade of its own, which is only read here
    seed = floor(data.Color.r * 255.0 + 0.5) * 7.0;
}
