#version 150

// Heroes Evolved: falling through the clouds while the new world loads (client/newworld/CloudFall), looking straight down.
// Drawn twice: first the clouds themselves, marched through at a quarter of the size or less (they are soft, and
// it is the dear part), then over the whole frame the sunlit land far below, with the town, and those clouds over it.

uniform sampler2D Sampler0; // the clouds, with how much of what is behind them they hide in alpha
uniform float Part;    // 0 the clouds, 1 the land and the clouds over it
uniform float Fallen;  // how far, in the clouds' own measure
uniform float Turn;    // the slow roll of whoever falls, radians
uniform vec2 Lens;     // half the view's width and height at one ahead
uniform vec4 Gap;      // where the gap is (as Lens), how wide it is open, and how far the land has come up (0 to 1)
uniform vec4 Town;     // where the town is on the land (as Lens), which way its street runs, and whether there is one
uniform float Glint;   // the sun caught on its dome
uniform vec4 Hands;    // where the right and the left hand are (as Lens)
uniform float Trail;   // how much of the hole's light still streams off them

in vec2 texCoord0;

out vec4 fragColor;

const vec3 SUN = vec3(0.52, 0.40, -0.755); // toward it: up behind the one who falls, to a side
const vec3 SUNLIT = vec3(1.0, 0.965, 0.90), SHADE = vec3(0.585, 0.655, 0.765), AIR = vec3(0.80, 0.87, 0.945), VIOLET = vec3(0.50, 0.30, 0.98);

float hash3(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
float noise3(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), f.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), f.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float hash2(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float noise2(vec2 x) {
    vec2 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + vec2(1, 1)), f.x), f.y);
}
mat2 turned(float a) { float c = cos(a), s = sin(a); return mat2(c, s, -s, c); }

// How thick the cloud is at `p`: heaps of it with clear air between, `fine` for their curled edges.
float cloud(vec3 p, bool fine) {
    float heaps = noise3(p * 0.62 + 3.1) * 0.60 + noise3(p * 1.4 + 11.7) * 0.40;
    float at = heaps * 1.3 - 0.60;
    if (at < -0.30) return 0.0;
    float curl = noise3(p * 3.1) * 0.5;
    if (fine) curl += noise3(p * 6.7 + 2.0) * 0.28 + noise3(p * 14.0) * 0.15;
    else curl += 0.215;
    return clamp((at + (curl - 0.46) * 0.72) * 4.6, 0.0, 1.0);
}

vec4 clouds(vec2 at) {
    vec3 way = vec3(at, 1.0);
    vec3 colour = vec3(0.0);
    float left = 1.0, deep = 0.45, along = clamp(dot(normalize(way), SUN), -1.0, 1.0);
    for (int i = 0; i < 46 && left > 0.02; i++) {
        float step = 0.095 + deep * 0.052;
        vec3 p = way * deep + vec3(0.0, 0.0, Fallen);
        // The gap: a well of clear air down to the land, its sides torn.
        float side = length((at - Gap.xy) * vec2(0.86, 1.08)) + (noise3(p * vec3(1.6, 1.6, 0.9)) - 0.5) * 0.42 + (noise3(p * 4.7) - 0.5) * 0.12;
        float clear = Gap.z <= 0.0 ? 1.0 : smoothstep(Gap.z * 0.62, Gap.z * 1.12 + 0.02, side);
        float thick = clear <= 0.0 ? 0.0 : cloud(p, deep < 5.5) * clear;
        // Close to the eye it is only a breath of white going by.
        thick *= smoothstep(0.3, 2.1, deep);
        if (thick > 0.004) {
            float over = cloud(p + SUN * 0.22, true) * 0.55 + cloud(p + SUN * 0.75, false) * 0.9;
            float sun = exp(-over * 1.7), dust = 1.0 - exp(-thick * 4.0);
            vec3 lit = SHADE * (0.80 + 0.25 * (1.0 - thick)) + SUNLIT * sun * (0.44 + 0.22 * dust);
            lit = mix(lit, AIR, 1.0 - exp(-deep * 0.035));
            float hides = 1.0 - exp(-thick * step * 4.6);
            colour += lit * hides * left;
            left *= 1.0 - hides;
        }
        deep += step;
    }
    return vec4(colour, 1.0 - left);
}

// The land a long way down in the haze: woods, fields, a river, and the town by its road.
vec3 land(vec2 at) {
    float near = 1.0 + 0.35 * Gap.w;
    vec2 p = at / near * 5.5;
    vec2 bend = vec2(noise2(p * 0.7 + 4.0), noise2(p * 0.7 + 19.0)) - 0.5;
    float woods = noise2(p * 1.3 + bend * 1.6) * 0.6 + noise2(p * 3.7) * 0.26 + noise2(p * 11.0) * 0.14;
    float leaves = noise2(p * 34.0) * 0.6 + noise2(p * 71.0) * 0.4;
    vec3 colour = mix(vec3(0.52, 0.60, 0.33) * (0.94 + 0.12 * leaves), vec3(0.22, 0.35, 0.19) * (0.62 + 0.8 * leaves), smoothstep(0.44, 0.54, woods));
    // Fields, each its own colour, on their own slant.
    vec2 plot = turned(0.4) * (p + bend * 0.35) * vec2(3.1, 2.2), id = floor(plot);
    float sown = smoothstep(0.52, 0.40, woods) * step(0.45, hash2(id + 5.0));
    vec2 rim = abs(fract(plot) - 0.5);
    colour = mix(colour, mix(vec3(0.72, 0.66, 0.36), vec3(0.42, 0.56, 0.26), hash2(id + 1.7)), sown * smoothstep(0.49, 0.45, max(rim.x, rim.y)));
    float river = abs(p.y * 0.55 + p.x * 0.25 + 1.15 * (noise2(p * 0.8 + 31.0) - 0.5) + 0.62);
    colour = mix(colour, vec3(0.30, 0.50, 0.66), smoothstep(0.055, 0.035, river));
    if (Town.w > 0.0) {
        vec2 q = turned(-Town.z) * (at / near - Town.xy) * 32.0; // a town is about eight across here
        float in_ = 1.0 - smoothstep(3.6, 4.6, length(q * vec2(0.8, 1.15)));
        // Mown grass and gardens, the main street, two lanes, and the road out.
        colour = mix(colour, vec3(0.47, 0.62, 0.34), in_ * 0.8);
        float road = min(abs(q.y), max(abs(abs(q.x + 0.4) - 1.9), abs(q.y) - 2.6));
        colour = mix(colour, vec3(0.70, 0.69, 0.66), smoothstep(0.17, 0.10, road) * max(in_, step(road, abs(q.y) + 0.001) * smoothstep(9.0, 4.0, abs(q.x)) * step(abs(q.y), 0.17)));
        vec2 lot = (q + vec2(0.0, 0.5)) * vec2(1.35, 1.35), house = floor(lot), in2 = abs(fract(lot) - 0.5);
        float roof = in_ * step(0.22, hash2(house + 8.0)) * step(0.30, road) * smoothstep(0.36, 0.30, max(in2.x * (0.9 + 0.5 * hash2(house)), in2.y));
        float pick = hash2(house + 2.6);
        vec3 tile = pick < 0.3 ? vec3(0.62, 0.30, 0.22) : pick < 0.6 ? vec3(0.42, 0.33, 0.28) : pick < 0.85 ? vec3(0.44, 0.46, 0.50) : vec3(0.78, 0.74, 0.66);
        tile *= fract(lot).y > 0.5 ? 1.14 : 0.80;
        colour = mix(colour, tile, roof);
        // The dome: white, round, lit from one side, its shadow on the grass.
        vec2 d = q - vec2(1.0, 1.35);
        colour *= 1.0 - 0.4 * smoothstep(0.80, 0.55, length(d + vec2(0.30, 0.24)));
        float ball = length(d) / 0.66;
        vec3 up = vec3(d / 0.66, -sqrt(max(0.0, 1.0 - ball * ball)));
        colour = mix(colour, vec3(0.72, 0.77, 0.84) + vec3(0.42, 0.38, 0.30) * max(0.0, dot(up, SUN)), smoothstep(1.03, 0.97, ball));
    }
    colour = mix(colour, AIR, 0.40 - 0.10 * Gap.w);
    if (Town.w > 0.0 && Glint > 0.0) {
        vec2 q = turned(-Town.z) * (at / near - Town.xy) * 32.0 - vec2(1.24, 1.52);
        float off = length(q);
        vec2 ray = abs(turned(0.5) * q);
        float star = exp(-ray.x * 8.0) * exp(-ray.y * 0.55) + exp(-ray.y * 8.0) * exp(-ray.x * 0.55);
        colour += vec3(1.0, 0.95, 0.82) * Glint * (exp(-off * off * 5.0) * 1.8 + 0.85 * star + 0.34 * exp(-off * 0.7));
    }
    return colour;
}

// Threads of light from a hand outward, blown about, torn off as they go.
float stream(vec2 at, vec2 hand, float seed) {
    vec2 way = normalize(hand + vec2(0.0, 0.0001)), off = at - hand;
    float along = dot(off, way), across = dot(off, vec2(-way.y, way.x));
    if (along < -0.06 || along > 1.3) return 0.0;
    // A breath of it round the hand and behind, and in that, bright threads torn to pieces by the wind.
    float wide = 0.035 + 0.17 * along, sum = 0.0;
    float haze = exp(-across * across / (wide * wide)) * (0.25 + 0.75 * noise2(vec2(along * 4.0 - Fallen * 9.0, across * 9.0 + seed)));
    for (int k = 0; k < 7; k++) {
        float n = float(k), run = Fallen * (7.0 + 1.3 * mod(n, 3.0));
        float blown = (noise2(vec2(along * 3.1 - run * 0.8, seed + n * 7.3)) - 0.5) * 0.40 * along + (n - 3.0) * 0.022 * (0.6 + along);
        float d = (across - blown) / (0.003 + 0.013 * along);
        sum += exp(-d * d) * smoothstep(0.42, 0.78, noise2(vec2(along * 5.0 - run * 2.4, seed + n * 3.1))) * 1.5;
    }
    sum = sum + haze * 0.62;
    return sum * smoothstep(-0.06, 0.02, along) * exp(-along * 2.1);
}

void main() {
    vec2 at = turned(Turn) * ((texCoord0 * 2.0 - 1.0) * Lens);
    if (Part < 0.5) { fragColor = clouds(at); return; }
    vec4 over = texture(Sampler0, texCoord0);
    // Its own line, never inside the product: Veil writes shaders out again without the brackets round a choice.
    vec3 below = Gap.z > 0.0 ? land(at) : mix(SHADE, SUNLIT, 0.55);
    vec3 colour = below * (1.0 - over.a) + over.rgb;
    // The far side of the clouds, where nothing hid it all: more cloud, not a hole.
    if (Gap.z > 0.0) colour = mix(colour, mix(SHADE, SUNLIT, 0.5) * (1.0 - over.a) + over.rgb, smoothstep(Gap.z * 0.9, Gap.z * 1.5 + 0.02, length(at - Gap.xy)));
    // The hole's light, streaming off their hands and up past them.
    vec2 eye = (texCoord0 * 2.0 - 1.0) * Lens;
    float light = (stream(eye, Hands.xy, 3.0) + stream(eye, Hands.zw, 17.0)) * Trail;
    colour = mix(colour, VIOLET, clamp(light * 0.8, 0.0, 0.88)) + vec3(0.42, 0.34, 0.52) * smoothstep(0.7, 2.2, light);
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(colour + dither / 255.0, 1.0);
}
