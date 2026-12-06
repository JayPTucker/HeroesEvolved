#version 150

// Heroes Evolved: vanilla's clouds, drawn as vanilla draws them; the fragment shader cuts the holes.

#moj_import <fog.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out vec2 texCoord0;
out float vertexDistance;
out vec4 vertexColor;

void main() {
    vec4 eye = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eye;
    texCoord0 = UV0;
    vertexDistance = fog_distance(eye.xyz, FogShape);
    vertexColor = Color;
}
