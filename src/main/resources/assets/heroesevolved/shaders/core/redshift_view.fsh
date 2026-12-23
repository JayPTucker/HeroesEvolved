#version 150

// Heroes Evolved: Redshift's view (client/effects/RedshiftView), in two parts.
//
// Speed, for the runner alone: everything seen crowds toward where they are going, and the edges stretch, as they would
// for an eye really moving that fast. Warp: where that is on the screen (0 to 1), how many times smaller things there
// look (under 1: running away from what is seen, it spreads), and how strong the colour is: teal round where they are
// going, ember red all round the edges. The screen's own border always stays put, so nothing is ever read off it.
//
// Slow Light, for everyone: up to sixteen round places (x, z, radius, from the eye) in which all light has gone ember
// red. Whoever keeps their own time there (Own: feet and height, from the eye) keeps their own colours, and so does light
// pressed teal.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform mat4 Unproject;
uniform vec4 Warp;
uniform vec3 Way;
uniform float SlowBy;
uniform vec4 Rim;
uniform mat4 Slow0;
uniform mat4 Slow1;
uniform mat4 Slow2;
uniform mat4 Slow3;
uniform mat4 Own0;
uniform mat4 Own1;

in vec2 texCoord0;

out vec4 fragColor;

const vec3 LIGHT = vec3(0.3, 0.55, 0.15);

float within(vec4 c, vec2 p) { return c.z <= 0.05 ? 0.0 : 1.0 - smoothstep(max(0.0, c.z - 1.6), c.z, length(p - c.xy)); }
float place(mat4 m, vec2 p) { return max(max(within(m[0], p), within(m[1], p)), max(within(m[2], p), within(m[3], p))); }
float body(vec4 o, vec3 p) {
    vec3 d = p - o.xyz;
    return o.w > 0.0 && d.y > 0.03 && d.y < o.w && length(d.xz) < 0.85 ? 1.0 : 0.0;
}
float own(mat4 m, vec3 p) { return max(max(body(m[0], p), body(m[1], p)), max(body(m[2], p), body(m[3], p))); }

void main() {
    vec2 src = texCoord0;
    if (abs(Warp.z - 1.0) > 0.001) {
        vec2 v = texCoord0 - Warp.xy, side = mix(Warp.xy, 1.0 - Warp.xy, step(0.0, v)), q = abs(v) / side;
        q *= q; q = q * q * q;
        float x = pow(q.x + q.y + 1e-12, 1.0 / 6.0);
        src = clamp(Warp.xy + v * Warp.z / (1.0 + (Warp.z - 1.0) * x), 0.0, 1.0);
    }
    vec3 c = texture(Sampler0, src).rgb;
    float l = dot(c, LIGHT);

    if (SlowBy > 0.0) {
        float deep = texture(Sampler1, src).r;
        bool sky = deep >= 0.999999;
        vec3 p = vec3(0.0);
        if (!sky) { vec4 at = Unproject * vec4(vec3(src, deep) * 2.0 - 1.0, 1.0); p = at.xyz / at.w; }
        float k = max(max(place(Slow0, p.xz), place(Slow1, p.xz)), max(place(Slow2, p.xz), place(Slow3, p.xz)));
        if (k > 0.0) {
            float mine = sky ? 0.0 : max(own(Own0, p), own(Own1, p)), teal = smoothstep(0.28, 0.5, min(c.g, c.b) - c.r);
            float by = k * SlowBy * (1.0 - max(mine, 0.9 * teal));
            vec3 red = sky ? vec3(0.03, 0.0, 0.006) + l * vec3(0.6, 0.05, 0.05)
                    : vec3(0.02, 0.0, 0.004) + vec3(0.62, 0.05, 0.05) * l + vec3(0.85, 0.36, 0.26) * l * l;
            float edge = sky ? 0.0 : k * (1.0 - k) * 4.0;
            c = mix(c, red, by) + Rim.rgb * Rim.a * edge * (0.25 + l);
            l = dot(c, LIGHT);
        }
    }
    if (Warp.w > 0.0) {
        vec4 far = Unproject * vec4(texCoord0 * 2.0 - 1.0, 1.0, 1.0);
        float to = dot(normalize(far.xyz / far.w), Way);
        // Teal within some thirty degrees of the way ahead, red growing out to the edge of sight. Side on it stays a tinge, so
        // that a runner looking about still sees what colour things are.
        // (Its own line, never inside the product: Veil writes shaders out again without the brackets round a choice.)
        float lean = to > 0.82 ? (to - 0.82) / 0.18 : -min(1.0, (0.82 - to) / 0.42) * mix(0.55, 1.0, smoothstep(-0.2, 0.55, to));
        float s = Warp.w * lean;
        c = s > 0.0 ? mix(c, l * vec3(0.3, 1.45, 1.4), s) : mix(c, l * vec3(1.75, 0.55, 0.36), -s);
    }
    fragColor = vec4(c, 1.0);
}
