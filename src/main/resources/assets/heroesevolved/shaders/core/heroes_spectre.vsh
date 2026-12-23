#version 150

// Heroes Evolved: a body made of dark and light rather than flesh (entity/client/GhostDragon).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 uv;
out vec4 how;
out vec3 face;
out vec3 here;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    how = Color;
    face = Normal;
    here = Position;
}
