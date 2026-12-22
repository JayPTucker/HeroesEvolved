#version 150

// Heroes Evolved: light worked out pixel by pixel (client/effects/setpiece/Radiance).

in vec3 Position;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 uv;
out vec4 how;
out vec4 tint;
out vec3 face;
out vec3 here;
flat out vec3 heart;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    how = vec4(vec2(UV1), vec2(UV2)) / 256.0;
    tint = Color;
    face = Normal;
    here = Position;
    // A volume's corners carry which corner they are in Normal and its size in UV0 (half width, half height).
    heart = Position - sign(Normal) * vec3(UV0.x, UV0.y, UV0.x);
}
