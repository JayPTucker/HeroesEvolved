#version 150

// Heroes Evolved: holes torn in vanilla's clouds (client/sky/VanillaCloudHoles).
// The cloud texture is a 256 x 256 grid of 12-block cells that wraps round; the texture coordinate says which cell a
// fragment belongs to (a wall carries its own cell's), so a cell inside a hole is dropped whole, walls and all, and the
// walls of the cells round it stay. Each hole is a capsule in cell units: a.xyz, radius, b.xyz, unused.

#moj_import <fog.glsl>

#define MAX_HOLES 32

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float HeroesHoles[256];
uniform int HeroesHoleCount;
uniform float HeroesLayer;

in vec2 texCoord0;
in float vertexDistance;
in vec4 vertexColor;

out vec4 fragColor;

bool inHole(vec2 cell) {
    vec3 p = vec3(cell.x, HeroesLayer, cell.y);
    for (int i = 0; i < MAX_HOLES; i++) {
        if (i >= HeroesHoleCount) break;
        int o = i * 8;
        vec3 a = vec3(HeroesHoles[o], HeroesHoles[o + 1], HeroesHoles[o + 2]);
        vec3 b = vec3(HeroesHoles[o + 4], HeroesHoles[o + 5], HeroesHoles[o + 6]);
        vec3 d = p - a;
        d.xz -= 256.0 * floor(d.xz / 256.0 + 0.5);
        vec3 ab = b - a;
        float t = clamp(dot(d, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
        if (length(d - ab * t) < HeroesHoles[o + 3] + 0.35) return true;
    }
    return false;
}

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    if (HeroesHoleCount > 0 && inHole(floor(mod(texCoord0 * 256.0, 256.0)) + 0.5)) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
