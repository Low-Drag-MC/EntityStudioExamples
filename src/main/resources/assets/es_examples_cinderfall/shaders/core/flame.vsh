#version 330 core

#moj_import <fog.glsl>
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out float vertexDistance;
out vec2 texCoord0;
out float age;
flat out float seed;

// Not a colour: red is how much of its life has gone by, green what each is told apart by.
void main() {
    ParticleData data = getParticleData();
    gl_Position = ProjMat * ModelViewMat * vec4(data.Position, 1.0);
    vertexDistance = fog_distance(data.Position, FogShape);
    texCoord0 = vec2(data.UV.x, 1.0 - data.UV.y);
    age = data.Color.r;
    seed = floor(data.Color.g * 255.0 + 0.5) * 0.37;
}
