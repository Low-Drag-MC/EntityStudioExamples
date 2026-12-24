#version 330 core

#moj_import <fog.glsl>
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out float vertexDistance;
// across, and up
out vec2 texCoord0;
out float age;
flat out float each;
out float there;
out vec3 seen;
out vec3 faces;

// Not a colour: red is how much of its life has gone by, green what each is told apart by, 0 to 255 of them; alpha how
// much of it is there.
void main() {
    ParticleData data = getParticleData();
    gl_Position = ProjMat * ModelViewMat * vec4(data.Position, 1.0);
    vertexDistance = fog_distance(data.Position, FogShape);
    texCoord0 = vec2(data.UV.x, 1.0 - data.UV.y);
    age = clamp(data.Color.r, 0.0, 1.0);
    each = floor(data.Color.g * 255.0 + 0.5);
    there = data.Color.a;
    seen = data.Position;
    faces = data.Normal;
}
