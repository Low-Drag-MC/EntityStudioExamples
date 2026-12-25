#version 330 core

#moj_import <fog.glsl>
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out float vertexDistance;
// the box the flame burns in, and the eye, both as the flame has them: nozzle at 0, its tip at z 1, 1 out to its sides
out vec3 at;
flat out vec3 eye;
// from the eye, blocks
out vec3 seen;
out float strength;

void main() {
    ParticleData data = getParticleData();
    gl_Position = ProjMat * ModelViewMat * vec4(data.Position, 1.0);
    vertexDistance = fog_distance(data.Position, FogShape);
    at = data.ObjectPosition;
#ifdef PARTICLE_MODEL_INSTANCE
    eye = -(transpose(quatToMat(iRot)) * iPos) / iScale;
#else
    eye = at + data.ObjectNormal;
#endif
    seen = data.Position;
    strength = data.Color.a;
}
