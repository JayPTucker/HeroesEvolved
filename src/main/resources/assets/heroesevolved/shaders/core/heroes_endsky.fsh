#version 150

// Heroes Evolved: the End's sky while its two fights last (client/effects/EndSky). A lit horizon that anything dark reads
// against, thinning into the void overhead, and torn sheets of cloud drawn across it by the fight's own wind.

uniform vec3 Low;    // the light along the horizon
uniform vec3 High;   // straight up
uniform vec3 Veil;   // what the cloud's edges catch
uniform vec3 Cloth;  // how much cloud, how hard it winds round the middle, how much it darkens the light behind it
uniform vec4 Flash;  // where a far flash is (a direction), and how bright
uniform float There;
uniform float Drift;

in vec3 way;

out vec4 fragColor;

float hash(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float noise(vec2 x) {
    vec2 i = floor(x), f = fract(x);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float cloth(vec2 p) {
    float sum = 0.0, part = 0.5;
    for (int i = 0; i < 5; i++) { sum += part * noise(p); p = mat2(1.62, 1.18, -1.18, 1.62) * p + 7.3; part *= 0.5; }
    return sum;
}

void main() {
    vec3 dir = normalize(way);
    float up = dir.y;
    vec3 sky = mix(Low, High, pow(smoothstep(-0.06, 0.95, up), 0.62));
    // Under the island there is only the void, with a little of the horizon's light on its lip.
    sky = mix(sky, High * 0.45, smoothstep(0.0, -0.42, up));

    // The cloud lies on a plane far over the island, so it streams and narrows toward the horizon.
    vec2 p = dir.xz / (max(up, 0.0) + 0.20);
    float far = length(p), wind = Cloth.y * 2.6 / (0.55 + far);
    p = mat2(cos(wind), sin(wind), -sin(wind), cos(wind)) * p;
    vec2 fold = vec2(cloth(p * 0.9 + vec2(Drift, 0.0)), cloth(p * 0.9 + vec2(4.7, 2.1 - Drift * 0.7)));
    float n = cloth(p * 1.25 + fold * 2.1 + vec2(Drift * 1.6, Drift * 0.4));
    float cover = smoothstep(0.66 - 0.34 * Cloth.x, 0.92 - 0.24 * Cloth.x, n + fold.x * 0.22);
    float seen = smoothstep(-0.02, 0.16, up);
    float edge = pow(clamp(1.0 - abs(cover - 0.42) * 2.4, 0.0, 1.0), 2.2);
    sky *= 1.0 - cover * Cloth.z * seen;
    sky += Veil * (cover * 0.10 + edge * 0.24 * (0.35 + 0.65 * fold.y)) * seen;

    // A flash somewhere inside the cloud, never on it.
    float near = max(0.0, dot(dir, normalize(Flash.xyz)));
    sky += mix(Veil, vec3(1.0), 0.35) * Flash.w * pow(near, 14.0) * (0.25 + cover);

    // Stars, only where nothing covers them and high enough to be out of the light.
    vec2 cell = dir.xz / (abs(up) + 0.35) * 46.0, id = floor(cell);
    float chance = hash(id + 3.7), size = 0.045 + 0.09 * hash(id + 9.1);
    vec2 at = fract(cell) - 0.2 - 0.6 * vec2(hash(id + 1.3), hash(id + 5.9));
    float star = step(0.90, chance) * smoothstep(size, size * 0.25, length(at));
    sky += vec3(0.75, 0.72, 0.9) * star * smoothstep(0.12, 0.5, up) * (1.0 - cover) * 0.7;

    // Broken up under a bit's worth of grain, or a dark sky shows its steps.
    sky += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(sky, There);
}
