#version 150

// Heroes Evolved: light worked out pixel by pixel (client/effects/setpiece/Radiance), for what triangles of plain
// colour cannot be: a star's boiling face, its corona, plasma on field loops, glass that bends the world behind it,
// caustics crawling over real ground, light that falls on what is near it.
//
// One program, one cloth to a draw (Cloth says which). Every cloth works out how much light leaves it (energy) and how
// much it covers (body). Light is exposed the way film is: faint is the tint, stronger is gold, strongest burns white.
// Output is premultiplied (blend ONE, ONE_MINUS_SRC_ALPHA), so light adds by night and still has a body at noon.
//
// Sampler0 is radiance.png (red granules, green cloud, blue caustics, alpha threads), Sampler1 the frame so far,
// Sampler2 its depth.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 Unproject;
uniform mat4 Bodies0;
uniform mat4 Bodies1;
uniform mat4 Bodies2;
uniform mat4 Bodies3;
uniform vec4 ColorModulator;
uniform vec2 ScreenSize;
uniform vec3 SunWay;
uniform float Clock;
uniform float Day;
uniform int Cloth;
uniform int Flat;
uniform int Half;
// A force field's wall (skin): its core and how far out from it, half the size of that core, how many skins, how strong, how
// far off it is gone, whether the eye is inside; where the beam is on it and how far across the hole is; how far each skin has
// torn; the opening in all of it; what has touched it, how long ago and how hard.
uniform vec4 Core;
uniform vec3 Span;
uniform vec4 Wall;
uniform vec4 Struck;
uniform vec4 Torn;
uniform vec4 Gap;
uniform mat4 Rings;
uniform vec4 Rung;

in vec2 uv;
in vec4 how;
in vec4 tint;
in vec3 face;
in vec3 here;
flat in vec3 heart;

out vec4 fragColor;

const float PI = 3.14159265;

vec4 tex(vec2 p) { return texture(Sampler0, p); }
float cloud(vec2 p) { return texture(Sampler0, p).g; }
// The cloud without its fine grain: for anything that should sway or swell, never jag.
float swell(vec2 p) {
    vec2 q = p * 32.0 - 0.5, i = floor(q), f = q - i;
    return textureLod(Sampler0, (i + f * f * (3.0 - 2.0 * f) + 0.5) / 32.0, 4.0).g;
}
// Patterns laid round a circle: `a` is the angle in turns, which jumps from one end to the other on one side, so the
// blur is worked out from whichever way of counting it does not.
float turnBlur(float a) { return min(fwidth(a), fwidth(fract(a + 1.0))); }
vec4 round_(vec2 p, float blur, float often) { return textureLod(Sampler0, p, max(0.0, log2(max(1e-6, blur * often * 512.0)))); }
float band(float a, float b, float x) { return clamp((x - a) / (b - a), 0.0, 1.0); }

// Film's answer to light: the weaker channels catch up as it grows, so amber turns gold, cream, white by itself.
// Green is held back until blue has caught up, or gold passes through lemon on its way to white.
vec3 expose(vec3 colour, float energy) {
    vec3 lit = 1.0 - exp(-colour * energy);
    lit.g *= mix(1.0, 0.84 + 0.16 * lit.b, step(colour.b, colour.r) * smoothstep(0.55, 1.0, lit.r));
    return lit;
}

// The colours of the spectrum, x from 0 (red) to 1 (violet).
vec3 rainbow(float x) {
    vec3 c = clamp(vec3(1.5) - abs(4.0 * vec3(x) - vec3(0.75, 1.9, 3.05)), 0.0, 1.0);
    c = c * c * (3.0 - 2.0 * c);
    c.r += 0.35 * band(0.86, 1.0, x);
    return c * band(0.0, 0.08, x) * band(1.0, 0.9, x);
}

// Lays energy of a colour down with its daylight body.
vec4 lay(vec3 colour, float energy, float alpha) {
    vec3 lit = expose(colour, energy) * alpha;
    // Its body thins faster than its light, or a faint glow over a bright sky is fog.
    float body = max(lit.r, max(lit.g, lit.b));
    return vec4(lit, body * (0.26 + 0.70 * Day * smoothstep(-0.12, 0.34, body)));
}

// How far what was already drawn lies behind this pixel, in blocks, faded over `soft`: no light is cut by a wall.
float clear_of(float soft) {
    if (soft <= 0.0 || Flat == 1) return 1.0;
    vec2 at = gl_FragCoord.xy / ScreenSize;
    float depth = texture(Sampler2, at).r;
    if (depth >= 1.0) return 1.0;
    vec4 p = Unproject * vec4(vec3(at, depth) * 2.0 - 1.0, 1.0);
    return clamp((length(p.xyz / p.w) - length(here)) / soft, 0.0, 1.0);
}

// ---- the sun's surface

// Cells that boil: two copies of the pattern, each swelling out from its cells and fading before it tears, half a turn
// apart. x: brightness, y: lanes.
vec2 granules(vec2 p, float t) {
    float a = fract(t), b = fract(t + 0.5);
    vec2 drift = (vec2(cloud(p * 0.31 + 0.13), cloud(p * 0.31 + 0.61)) - 0.5) * 0.09;
    float one = tex(p + drift * a + floor(t) * vec2(0.37, 0.71)).r;
    float two = tex(p + drift * b + floor(t + 0.5) * vec2(0.37, 0.71) + 0.5).r;
    float k = abs(a * 2.0 - 1.0);
    return vec2(mix(one, two, k), cloud(p * 0.7 + t * 0.03));
}

// how: seed, heat (0 ember, 1 a working star), spots, how fast it turns
vec4 star() {
    float r = length(uv);
    if (r > 1.0) discard;
    float mu = sqrt(max(0.0, 1.0 - r * r)), t = Clock * 0.011;
    // The face of a ball, turning on a tilted axis.
    float lean = 0.35, turn = Clock * 0.004 * how.w + how.x;
    vec3 n = vec3(uv.x * cos(lean) - uv.y * sin(lean), uv.x * sin(lean) + uv.y * cos(lean), mu);
    n = vec3(n.x * cos(turn) + n.z * sin(turn), n.y, n.z * cos(turn) - n.x * sin(turn));
    vec3 w = pow(abs(n), vec3(5.0));
    w /= w.x + w.y + w.z;
    float size = 0.86;
    vec2 g = granules(n.yz * size + how.x, t) * w.x + granules(n.zx * size + how.x + 0.3, t) * w.y + granules(n.xy * size + how.x + 0.7, t) * w.z;
    float large = cloud(n.xy * 0.13 + how.x * 0.7) * w.z + cloud(n.yz * 0.13 + how.x) * w.x + cloud(n.zx * 0.13) * w.y;
    float spot = band(0.30, 0.20, large) * how.z;
    // Limb darkening: the edge is seen through cooler gas.
    float limb = 0.14 + 0.86 * pow(mu, 0.72);
    float cell = smoothstep(0.02, 0.9, g.x);
    float hot = (0.52 + 0.78 * cell) * limb * (0.72 + 0.56 * large) * (1.0 - 0.86 * spot);
    // Faculae: bright threads that show near the edge, where the glare is less.
    hot += tex(n.xy * 0.4 + how.x).a * 0.35 * band(0.75, 0.2, mu);
    hot *= mix(0.35, 1.0, how.y);
    vec3 colour = mix(vec3(1.0, 0.30, 0.05), vec3(1.0, 0.64, 0.25), how.y) * mix(vec3(1.0), tint.rgb * vec3(1.0, 1.28, 2.9), 0.35);
    vec3 lit = expose(colour, hot * mix(1.5, 4.3, how.y));
    // The chromosphere: a thin rose-gold line right on the edge.
    lit += vec3(1.0, 0.45, 0.25) * band(0.9, 0.985, r) * 0.55 * how.y;
    float edge = 1.0 - smoothstep(1.0 - 1.5 * fwidth(r), 1.0, r);
    return vec4(lit, 1.0) * edge * tint.a;
}

// The light that streams off a star. how: seed, limb (share of the card), how much it streams, reveal
vec4 corona() {
    float r = length(uv);
    if (r > 1.0) discard;
    float a = atan(uv.y, uv.x) / (2.0 * PI), blur = turnBlur(a), limb = how.y, out_ = max(0.0, (r - limb) / (1.0 - limb)), t = Clock * 0.0035;
    // Helmet streamers bend as they leave, so nothing here is a straight spoke.
    float bend = (round_(vec2(a * 2.0 + how.x, r * 0.35 - t), blur, 2.0).g - 0.5) * 0.10 * out_;
    float big = round_(vec2((a + bend) * 2.0 + how.x, 0.17 * r - t * 0.7), blur, 2.0).g;
    float mid = round_(vec2((a + bend * 1.6) * 5.0 + how.x * 1.7, 0.10 * r - t * 1.6 + 0.4), blur, 5.0).g;
    float fine = round_(vec2((a + bend * 2.0) * 6.0 + how.x, 0.05 * r - t * 1.2), blur, 6.0).a;
    float stream = big * 0.75 + mid * 0.45;
    float reach = mix(0.55, smoothstep(0.32, 0.95, stream), how.z);
    float fall = exp(-out_ * mix(3.4, 9.0, 1.0 - reach)) * (0.35 + 0.65 * reach);
    float energy = fall * (0.72 + 0.75 * fine * how.z) * 1.9;
    // Bright and close round the limb, whatever the streamers do.
    energy += 1.5 * exp(-out_ * 16.0);
    energy *= smoothstep(limb * 0.72, limb, r + 1e-4) * smoothstep(1.0, 0.62, r) * smoothstep(0.0, 0.22, how.w * 1.25 - out_);
    // The corona is pearl, not flame: far paler than the face it streams from.
    return lay(mix(tint.rgb, vec3(1.0, 0.90, 0.70), 0.6), energy * 1.1, tint.a) * clear_of(0.9);
}

// A soft light. how: heart (how much of it burns white), unevenness, seed, softness in blocks against walls
vec4 glow() {
    float r = length(uv);
    if (r > 1.0) discard;
    float a = atan(uv.y, uv.x) / (2.0 * PI);
    float uneven = 1.0 + how.y * (round_(vec2(a * 2.0 + how.z, r * 0.2 - Clock * 0.004), turnBlur(a), 4.0).g - 0.5) * 1.6;
    // With no colour at all it is a patch of dusk: it only takes light away.
    if (tint.r + tint.g + tint.b < 0.01) return vec4(0.0, 0.0, 0.0, tint.a * smoothstep(1.0, 0.0, r) * smoothstep(1.05, 0.35, r));
    float x = r / uneven, energy = 0.62 * exp(-x * 4.2) + how.x * 5.0 * exp(-x * x * 90.0) + how.x * 0.9 * exp(-x * 11.0);
    return lay(tint.rgb, energy * 1.7 * smoothstep(1.0, 0.55, r), tint.a) * clear_of(how.w);
}

// Hot gas held on a field line: braided strands with bright knots running along them.
// uv: blocks along, -1 to 1 across. how: how far along (0 to 1), how ragged, seed, heat
vec4 plasma() {
    float v = uv.y, s = uv.x, t = Clock * 0.02, seed = how.z;
    if (abs(v) > 1.0) discard;
    float sway = (swell(vec2(s * 0.045 + seed, 0.3 + t * 0.09)) - 0.5) * 1.5 * how.y, energy = 0.0;
    for (int i = 0; i < 5; i++) {
        float k = float(i), at = sway + (swell(vec2(s * 0.06 - t * 0.04 + k * 0.37 + seed, k * 0.23 + t * 0.06)) - 0.5) * (1.3 + how.y) * (0.3 + 0.24 * k);
        float thin = 0.05 + 0.03 * k, near = (v - at) / thin;
        // Bright knots run down the strand, as the rain does on the sun's own loops.
        float knots = 0.5 + 1.5 * smoothstep(0.35, 0.95, swell(vec2(s * 0.11 - t * (0.30 + 0.07 * k) + seed * 3.0, 0.6 + k * 0.11)));
        energy += (1.5 - 0.24 * k) * knots / (1.0 + near * near);
    }
    // Everything between them is combed the same way.
    float threads = textureLod(Sampler0, vec2(s * 0.012 - t * 0.03 + seed, (v - sway) * 0.20 + seed), 1.0).a;
    energy = energy * (0.6 + 0.6 * threads) + 1.1 * exp(-pow((v - sway * 0.8) * 1.7, 2.0)) * (0.18 + threads);
    energy *= smoothstep(1.0, 0.55, abs(v));
    return lay(tint.rgb, energy * mix(0.6, 1.7, how.w), tint.a);
}

// Shafts of light through dusty air. uv: -1 to 1 across the fan, 0 to 1 away from the source.
// how: how many shafts, how fast it falls off, seed, softness against walls
vec4 rays() {
    float x = uv.x, y = uv.y, t = Clock * 0.0025;
    float shafts = swell(vec2(x * 0.045 * how.x + how.z, 0.2 + t + y * 0.015)) * 0.65 + swell(vec2(x * 0.14 * how.x - how.z, 0.7 - t * 1.7 + y * 0.02)) * 0.5;
    shafts = 0.16 + 1.25 * smoothstep(0.34, 0.86, shafts);
    float dust = 0.82 + 0.36 * cloud(vec2(x * 0.5 + how.z, y * 0.6 - t * 5.0));
    float side = 1.0 - x * x;
    float energy = shafts * dust * side * side * pow(max(0.0, 1.0 - y), how.y) * 1.5;
    return lay(tint.rgb, energy, tint.a) * clear_of(how.w);
}

// A pillar of light seen from the side. uv: -1 to 1 across, blocks along. how: 0 to 1 along, streaming, seed, softness
vec4 column() {
    float v = uv.x, s = uv.y, t = Clock * 0.03;
    if (abs(v) > 1.0) discard;
    float fibre = cloud(vec2(v * 0.35 + how.z, s * 0.006 + t * 0.12)) * 0.7 + tex(vec2(v * 0.30 + how.z, s * 0.008 + t * 0.2)).a * 0.6;
    float core = exp(-pow(v * 4.0, 2.0)) * 7.5, sheath = exp(-pow(v * 2.0, 2.0)) * (0.75 + 0.85 * fibre * how.y), haze = 0.22 * exp(-abs(v) * 2.4);
    float energy = (core * (0.8 + 0.3 * fibre) + sheath + haze) * smoothstep(1.0, 0.7, abs(v));
    return lay(tint.rgb, energy * 1.15, tint.a) * clear_of(how.w);
}

// A ring of ice-light, like the halo that stands round the sun in cold air: sharp and red inside, melting out through
// gold and green to blue. uv: 0 to 1 round, -1 (inside) to 1 (outside). how: colour (0 gold, 1 all of it), evenness, seed, 0
vec4 halo() {
    float v = uv.y;
    float inner = smoothstep(-1.0, -0.72, v), fall = exp(-(v + 0.72) * 2.9) * inner * smoothstep(1.0, 0.4, v);
    float uneven = mix(1.0, 0.35 + 1.3 * cloud(vec2(uv.x * 3.0 + how.z, 0.3 + Clock * 0.0015)), how.y);
    vec3 spread = rainbow(clamp(0.04 + (v + 0.86) * 0.62, 0.0, 1.0)) * 1.25 + 0.12;
    vec3 colour = mix(tint.rgb, spread, how.x * smoothstep(-0.70, 0.0, v) * 0.6);
    float energy = (fall * 1.25 + 1.5 * exp(-pow((v + 0.70) * 9.0, 2.0))) * uneven;
    return lay(colour, energy * 1.3, tint.a) * clear_of(0.35);
}

// Totality: the moon's black face, the thread of light that gets past its valleys, and the last bead of the sun.
// how: seed, share of the card the black face fills, bead's angle (turns), bead's strength
vec4 eclipse() {
    float r = length(uv), a = atan(uv.y, uv.x) / (2.0 * PI), moon = how.y;
    if (r > 1.0) discard;
    float px = fwidth(r);
    float dark = 1.0 - smoothstep(moon - px, moon + px, r);
    float out_ = max(0.0, r - moon) / (1.0 - moon);
    float valley = pow(round_(vec2(a * 3.0 + how.x, 0.31), turnBlur(a), 3.0).g, 2.0);
    float thread = exp(-out_ * 26.0) * (1.2 + 5.0 * valley) + exp(-out_ * 6.0) * 0.32;
    float off = abs(fract(a - how.z + 0.5) - 0.5) * 2.0 * PI;
    vec2 bead = vec2(cos(how.z * 2.0 * PI), sin(how.z * 2.0 * PI)) * moon;
    float d = length(uv - bead);
    float diamond = how.w * (6.0 * exp(-d * d * 260.0) + 1.5 * exp(-d * 13.0) + 2.2 * exp(-out_ * 22.0) * exp(-off * 2.6));
    float energy = (thread + diamond) * smoothstep(1.0, 0.6, r) * (1.0 - dark * (1.0 - min(1.0, how.w * exp(-d * d * 300.0))));
    float open = clear_of(0.5);
    vec4 light = lay(tint.rgb, energy, tint.a) * open;
    float shade = dark * tint.a * open;
    return vec4(light.rgb, 1.0 - (1.0 - light.a) * (1.0 - shade));
}

// Light split by glass: uv.x 0 (red) to 1 (violet) across, uv.y 0 to 1 away. how: seed, evenness, 0, softness
vec4 spectrum() {
    float x = uv.x, y = uv.y;
    float wave = (cloud(vec2(x * 0.25 + how.x, y * 0.35 - Clock * 0.004)) - 0.5) * 0.10 * y;
    vec3 colour = rainbow(clamp(x + wave, 0.0, 1.0));
    float web = 0.55 + 1.1 * tex(vec2(x * 0.35 + how.x, y * 0.5 - Clock * 0.003)).b + 0.4 * cloud(vec2(x * 1.3, y * 0.1 + how.x));
    float energy = mix(1.0, web, how.y) * smoothstep(0.0, 0.05, y) * pow(max(0.0, 1.0 - y), 1.2) * band(0.0, 0.06, x) * band(1.0, 0.94, x);
    // Next to the glass the colours have not parted yet: it is still white.
    colour = mix(vec3(1.0, 0.96, 0.86), colour * 1.5, smoothstep(0.02, 0.32, y));
    vec3 lit = expose(colour, energy * 1.8) * tint.a;
    return vec4(lit, max(lit.r, max(lit.g, lit.b)) * (0.1 + 0.62 * Day)) * clear_of(how.w);
}

// ---- matter

// A billow of dust or smoke: a ragged edge that churns, lit from above, with whatever burns under it showing on its
// underside. Its colour comes with the day already in it. how: seed, how lit from below, how ragged, softness against walls
vec4 dust() {
    float r = length(uv);
    if (r > 1.0) discard;
    float t = Clock * 0.0011;
    vec2 p = uv * 0.17 + vec2(how.x * 0.37, how.x * 0.71);
    vec2 roll = (vec2(swell(p * 0.8 + t), swell(p * 0.8 + 0.5 - t)) - 0.5) * 0.12;
    float big = swell(p + roll), fine = cloud(p * 2.3 - roll + vec2(0.0, -t));
    // The same field a little higher up: the difference is the slope the light falls on.
    float over = swell(p + roll + vec2(0.012, 0.03));
    float n = big * 0.68 + fine * 0.32;
    float body = smoothstep(0.0, 0.62, 1.0 - r + (n - 0.5) * 1.5 * how.z) * smoothstep(1.0, 0.72, r);
    float lit = clamp(0.66 + 0.26 * uv.y + (big - over) * 1.9 + (fine - 0.5) * 0.24, 0.2, 1.25);
    vec3 colour = tint.rgb * lit + vec3(0.18, 0.74, 0.65) * how.y * smoothstep(0.5, -0.9, uv.y) * (0.4 + 0.8 * fine);
    return vec4(min(colour, vec3(1.0)), 1.0) * body * tint.a * clear_of(how.w);
}

// ---- things that use what is behind them

// Glass. Normal is the surface's; how: strength of the bend, colour at the rim, how lit it is, frost
vec4 glass() {
    vec3 n = normalize(face), v = normalize(-here);
    float facing = dot(n, v);
    if (facing < 0.0) { n = -n; facing = -facing; }
    // uv.x runs to 1 at an edge of the glass, where light always gathers however it is seen.
    float rim = max(pow(1.0 - facing, 2.6), 0.95 * pow(clamp(uv.x, 0.0, 1.0), 12.0));
    vec2 across = (mat3(ModelViewMat) * n).xy;
    vec2 at = gl_FragCoord.xy / ScreenSize, aspect = vec2(ScreenSize.y / ScreenSize.x, 1.0);
    // Never further than a sixth of the screen however near it stands, and less as it recedes.
    float push = how.x * 0.32 / (0.6 + 0.14 * length(here));
    vec3 behind;
    behind.r = texture(Sampler1, clamp(at - across * aspect * push * 0.95, 0.0, 1.0)).r;
    behind.g = texture(Sampler1, clamp(at - across * aspect * push, 0.0, 1.0)).g;
    behind.b = texture(Sampler1, clamp(at - across * aspect * push * 1.06, 0.0, 1.0)).b;
    // Its edge gathers the light: white and gold, breaking into colours just inside.
    vec3 split = rainbow(clamp((rim - 0.12) * 2.2, 0.0, 1.0)) * smoothstep(0.1, 0.3, rim) * smoothstep(0.85, 0.4, rim);
    vec3 lit = split * how.y * 0.55 + expose(tint.rgb, rim * 3.4 * how.z);
    // The sun, and the window of sky, seen in its face.
    vec3 mirror = reflect(-v, n);
    lit += vec3(1.0, 0.97, 0.88) * (pow(max(0.0, dot(mirror, SunWay)), 90.0) * 1.6 + pow(max(0.0, dot(mirror, SunWay)), 8.0) * 0.16) * how.z;
    lit += tint.rgb * 0.10 * how.z * (0.5 + 0.5 * mirror.y);
    return vec4(behind * (1.0 - 0.25 * rim) + lit, 1.0) * tint.a;
}

// A volume's half width, half height and centre (from its corners; see the vertex shader).
float wide() { return Flat == 1 ? 4.0 : uv.x; }
float tall() { return Flat == 1 ? 1.0 : uv.y; }
vec3 middle() { return Flat == 1 ? vec3(0.0) : heart; }

// Where the thing behind this pixel is, for light and marks laid over real ground.
bool ground(out vec3 p, out vec3 n) {
    // Baked for a shader pack, which gives us no depth: a flat floor, uv from -1 to 1 across it.
    if (Flat == 1) { p = vec3(uv.x, 0.0, uv.y) * 4.0; n = vec3(0.0, 1.0, 0.0); return true; }
    vec2 at = gl_FragCoord.xy / ScreenSize;
    float depth = texture(Sampler2, at).r;
    if (depth >= 1.0) return false;
    vec4 q = Unproject * vec4(vec3(at, depth) * 2.0 - 1.0, 1.0);
    p = q.xyz / q.w;
    vec2 px = 1.0 / ScreenSize;
    // The nearer neighbour each way, so an edge never lends a face the slope of what is behind it.
    float l = texture(Sampler2, at - vec2(px.x, 0.0)).r, r = texture(Sampler2, at + vec2(px.x, 0.0)).r;
    float d = texture(Sampler2, at - vec2(0.0, px.y)).r, u = texture(Sampler2, at + vec2(0.0, px.y)).r;
    vec2 ax = abs(l - depth) < abs(r - depth) ? vec2(at.x - px.x, l) : vec2(at.x + px.x, r);
    vec2 ay = abs(d - depth) < abs(u - depth) ? vec2(at.y - px.y, d) : vec2(at.y + px.y, u);
    vec4 qx = Unproject * vec4(vec3(ax.x, at.y, ax.y) * 2.0 - 1.0, 1.0), qy = Unproject * vec4(vec3(at.x, ay.x, ay.y) * 2.0 - 1.0, 1.0);
    // Each choice on its own line, never inside a product: Veil, which other mods bring, writes shaders out again without the
    // brackets round one, and this one stopped compiling.
    float ex = ax.x < at.x ? -1.0 : 1.0, ey = ay.x < at.y ? -1.0 : 1.0;
    vec3 dx = (qx.xyz / qx.w - p) * ex, dy = (qy.xyz / qy.w - p) * ey;
    n = normalize(cross(dx, dy));
    if (dot(n, p) > 0.0) n = -n;
    return true;
}

// The colour a surface would have in plain light: what is on screen, with the dark of night taken back out of it.
vec3 bare(vec2 at) {
    if (Flat == 1) return vec3(0.55);
    vec3 c = texture(Sampler1, at).rgb;
    float l = dot(c, vec3(0.3, 0.55, 0.15));
    // Half its colour is let go: strong gold light on green grass is gold, not lime.
    return min(mix(vec3(l * 1.08, l * 0.98, l * 0.80), c, 0.30) * (0.52 / (l + 0.085)), vec3(1.5)) * smoothstep(0.0, 0.02, l + 0.012);
}

// How much of the light at `from` reaches p past one body (its box: lower corner in lo, upper in hi).
float past(vec4 lo, vec4 hi, vec3 p, vec3 from) {
    if (lo.w < 0.5) return 1.0;
    vec3 way = from - p;
    // Rounded at the corners: a body, not a crate.
    vec3 a = (lo.xyz - p) / way, b = (hi.xyz - p) / way, s = min(a, b), e = max(a, b);
    float t0 = max(max(s.x, s.y), s.z), t1 = min(min(e.x, e.y), e.z);
    if (t1 < 0.02 || t0 > 0.98 || t0 < 0.0) return 1.0;
    // Softer the further the shadow falls from what throws it.
    float thick = (t1 - t0) * length(way);
    return 1.0 - smoothstep(0.0, 0.10 + 0.5 * t0, thick);
}
float shadow(vec3 p, vec3 from) {
    return past(Bodies0[0], Bodies0[1], p, from) * past(Bodies0[2], Bodies0[3], p, from) * past(Bodies1[0], Bodies1[1], p, from) * past(Bodies1[2], Bodies1[3], p, from)
            * past(Bodies2[0], Bodies2[1], p, from) * past(Bodies2[2], Bodies2[3], p, from) * past(Bodies3[0], Bodies3[1], p, from) * past(Bodies3[2], Bodies3[3], p, from);
}

// A light: it falls on every surface round it, brightest on the ones that face it, and bodies throw shadows.
// how: strength, whether shadows are thrown, caustics in it, seed
vec4 lamp() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 to = middle() - p;
    float d = length(to), k = d / wide();
    if (k >= 1.0) discard;
    float facing = max(0.0, dot(n, to / d)), fall = (1.0 - k * k) * (1.0 - k * k) / (0.35 + 7.0 * k * k);
    float energy = how.x * fall * (0.12 + 0.88 * facing);
    if (how.y > 0.5 && energy > 0.004) energy *= 0.12 + 0.88 * shadow(p + n * 0.03, middle());
    if (how.z > 0.0) {
        vec3 w = to / d;
        // Laid flat over the way the light goes, so the net has no centre where its lines run together.
        vec2 q = w.xz / (abs(w.y) + 0.45) * 0.42;
        energy *= mix(1.0, 0.45 + 2.6 * textureLod(Sampler0, q + vec2(Clock * 0.0009, Clock * 0.0013) + how.w, 1.0).b, how.z);
    }
    vec3 lit = expose(tint.rgb * vec3(1.0, 0.92, 0.9), energy * 1.35) * bare(gl_FragCoord.xy / ScreenSize) + tint.rgb * 0.05 * energy * facing;
    // It takes the place of some of the day's own light, or gold on green grass adds up to lime.
    return vec4(lit, 0.62 * max(lit.r, lit.g)) * tint.a;
}

float web(vec2 p, float t) {
    float a = tex(p + vec2(t, t * 0.7)).b, b = tex(p * 0.83 + vec2(-t * 0.8, t * 0.9) + 0.37).b;
    return min(a, b) * 1.7 + 0.35 * a * b;
}

// Sunlight thrown on the ground through moving glass. uv: half width, half height of its volume.
// how: how far it is gathered (0 to 1), brightness, seed, sharpness of its edge
vec4 caustic() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    float r = length(q.xz) / wide(), high = abs(q.y) / tall();
    if (r >= 1.0 || high >= 1.0) discard;
    float t = Clock * 0.0016, gathered = how.x;
    // The net keeps its size in blocks until the light is drawn together; then it is squeezed with it and burns brighter.
    vec2 at = q.xz * mix(0.13, 0.34, gathered) + how.z + (cloud(q.xz * 0.05 + t) - 0.5) * 0.08;
    vec2 part = vec2(0.0045, 0.003);
    vec3 net = vec3(web(at - part, t), web(at, t), web(at + part, t));
    float edge = smoothstep(1.0, 0.86, r), rim = exp(-pow((r - 0.90) * 22.0, 2.0)) * how.w;
    float wob = 0.6 + 0.8 * swell(vec2(atan(q.z, q.x) / PI + how.z, t * 3.0));
    float up = 0.25 + 0.75 * max(0.0, n.y);
    vec3 energy = (net * (1.0 + 2.2 * gathered) + 0.16 + 1.6 * gathered * gathered * exp(-r * r * 3.5) + rim * wob * 1.5) * edge * up * how.y * smoothstep(1.0, 0.5, high);
    vec3 lit = (1.0 - exp(-tint.rgb * energy * 1.4)) * mix(bare(gl_FragCoord.xy / ScreenSize), vec3(1.0), clamp(energy * 0.32, 0.0, 0.85)) * tint.a;
    return vec4(lit, clamp(max(lit.r, lit.g) * 0.75, 0.0, 1.0) * Day);
}

// A sunspot burned into the ground: black heart, fringe of combed threads, cells cooling round it.
// how: heat (1 fresh, 0 cold), how dark, seed, 0
vec4 scar() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    float high = abs(q.y) / tall(), a = atan(q.z, q.x) / (2.0 * PI), r = length(q.xz) / wide();
    if (r >= 1.0 || high >= 1.0) discard;
    float ragged = r * (1.0 + 0.42 * (cloud(q.xz * 0.16 + how.z) - 0.5) + 0.10 * (textureLod(Sampler0, vec2(a * 5.0 + how.z, 0.2), 1.0).a - 0.5));
    float comb = textureLod(Sampler0, vec2(a * 9.0 + how.z + 0.05 * sin(r * 7.0), r * 0.10 - Clock * 0.0006), 1.0).a * 0.7 + textureLod(Sampler0, vec2(a * 14.0, r * 0.06 + how.z), 1.0).g * 0.5;
    float umbra = smoothstep(0.36, 0.26, ragged), fringe = smoothstep(0.24, 0.36, ragged) * smoothstep(0.70, 0.54, ragged + 0.10 * comb);
    float cells = granules(q.xz * 0.075 + how.z, Clock * 0.006).x, ring = smoothstep(0.52, 0.66, ragged) * smoothstep(1.0, 0.72, ragged);
    float up = max(0.0, n.y), heat = how.x;
    float energy = (fringe * (0.25 + 1.5 * comb) * heat * 1.5 + ring * cells * cells * heat * heat * 2.6 + umbra * heat * heat * heat * 1.4) * up;
    vec3 colour = mix(vec3(1.0, 0.30, 0.05), tint.rgb, heat);
    float dark = (umbra * 0.92 + fringe * (0.72 - 0.4 * comb) + ring * (0.30 * (1.0 - cells))) * how.y * up;
    float fade = tint.a * smoothstep(1.0, 0.6, high);
    return vec4(expose(colour, energy) * fade, clamp(dark, 0.0, 1.0) * fade);
}

// The air round a hungry star: everything near it dims, and its light is dragged in along curved streaks.
// how: how hard it pulls, how dark, seed, 0
vec4 drain() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    float r = length(q.xz) / wide(), high = abs(q.y) / tall();
    if (r >= 1.0 || high >= 1.0) discard;
    // The net of light that lies on the ground, wound up and running in like water to a drain: a log spiral, so its
    // meshes keep their shape however small they get.
    float a = atan(q.z, q.x) / (2.0 * PI), l = log(max(r, 0.004)) / (2.0 * PI), t = Clock * 0.0055, twist = a + l * 1.1;
    vec2 at = vec2(twist * 3.0 + how.z, l * 3.0 + t * 3.0), too = vec2(twist * 2.0 - how.z, l * 2.0 + t * 4.1);
    float lod = clamp(1.6 - r * 1.6, 0.0, 2.0), net = min(textureLod(Sampler0, at, lod).b, textureLod(Sampler0, too, lod).b) * 1.9;
    float arms = smoothstep(0.40, 0.85, swell(vec2(twist * 0.1875 * 5.0 + how.z, 0.3 + l * 0.2 + t * 0.6)));
    float energy = (net * (0.55 + 1.3 * arms) + 0.35 * arms * smoothstep(0.7, 0.05, r)) * smoothstep(1.0, 0.45, r) * (0.55 + 1.3 * smoothstep(0.7, 0.05, r)) * how.x * (0.3 + 0.7 * max(0.0, n.y));
    float dark = pow(smoothstep(1.0, 0.0, r), 0.6) * how.y * smoothstep(1.0, 0.4, high);
    vec3 lit = expose(tint.rgb, energy) * mix(bare(gl_FragCoord.xy / ScreenSize), vec3(1.0), 0.35);
    return vec4(lit, max(dark, lit.r * 0.5)) * tint.a;
}

// One size of crescents: what is left of the sun, through every gap there is, all lying the same way. `gone` is how much of it is
// covered, px how wide a pixel is here.
float crescents(vec2 q, float size, float gone, float px, float seed) {
    vec2 at = q / size + seed, cell = floor(at), f = fract(at) - 0.5;
    vec4 h = fract(sin(vec4(dot(cell, vec2(127.1, 311.7)), dot(cell, vec2(269.5, 183.3)), dot(cell, vec2(113.5, 271.9)), dot(cell, vec2(246.1, 124.6)))) * 43758.5453);
    f -= (h.xy - 0.5) * 0.44;
    float r = 0.17 + 0.11 * h.z, soft = max(0.16 * r, px / size), sun = smoothstep(r + soft, r - soft, length(f));
    vec2 way = vec2(0.83, 0.56) * r * 2.1 * (1.0 - gone);
    // Wider than the sun by its own soft edge, so that what is left thins to nothing and never to a hoop.
    float cover = r * 1.05 + soft * 2.0 * gone, moon = smoothstep(cover + soft, cover - soft, length(f - way));
    return sun * (1.0 - moon) * step(0.38, h.w) * (0.55 + 0.45 * sin(Clock * 0.045 + h.w * 40.0));
}

// The moon's shadow round somebody whose feet are at the middle: twilight on everything near them. In the middle the sun is all gone;
// toward the rim what is left of it falls as crescents, thinner the further in; and past the rim it is day, so the rim is a sunset, all
// the way round. how: how dark, how bright the rim, seed, 0
vec4 dusk() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    // (Baked, its floor is 4 across, and it is laid 16 across: what is so many blocks wide has to be worked out at that size.)
    float broad = wide() * (Flat == 1 ? 4.0 : 1.0);
    if (Flat == 1) q *= 4.0;
    float r = length(q) / broad, px = Flat == 1 ? 0.07 : length(p) * 1.6 / ScreenSize.y;
    if (r >= 1.0) discard;
    float gone = smoothstep(1.0, 0.66, r), up = max(0.0, n.y);
    float dark = how.x * (0.10 + 0.90 * gone) * smoothstep(1.0, 0.97, r);
    // Whoever carries it stands in their own light.
    if (Flat == 0) dark *= 1.0 - 0.85 * smoothstep(0.95, 0.6, length(q.xz)) * smoothstep(0.02, 0.2, q.y) * smoothstep(2.6, 2.2, q.y);
    float left = band(0.50, 0.68, r) * smoothstep(1.0, 0.95, r) * up * up;
    float light = (crescents(q.xz, 1.25, gone, px, how.z) + crescents(q.zx + 7.3, 0.72, gone, px, how.z + 3.1) * 0.7) * left;
    // Shadow bands: thin ripples that run over the ground just before the sun goes.
    float ripple = sin((q.x * 0.83 + q.z * 0.56) * 3.4 + (swell(q.xz * 0.02 + how.z) - 0.5) * 16.0 - Clock * 0.11);
    dark *= 1.0 + 0.16 * ripple * band(0.05, 0.3, r) * up;
    float edge = (1.0 - r) * broad, thread = exp(-pow((edge - 0.10) / max(0.055, px), 2.0)), haze = exp(-edge * 0.85) * smoothstep(0.0, 0.10, edge);
    float uneven = 0.55 + 0.9 * swell(vec2(atan(q.z, q.x) / PI + how.z, Clock * 0.0011));
    vec3 sunset = mix(vec3(0.78, 0.20, 0.34), tint.rgb, exp(-edge * 0.55));
    vec3 lit = expose(sunset, how.y * (haze * 0.75 * uneven + thread * 2.6)) + expose(tint.rgb, light * 1.7 * min(1.0, how.x * 2.0));
    // The dark is blue, as twilight is.
    lit += vec3(0.035, 0.050, 0.120) * dark * bare(gl_FragCoord.xy / ScreenSize);
    float most = max(lit.r, max(lit.g, lit.b));
    return vec4(lit, clamp(max(dark, most * (0.35 + 0.45 * Day)), 0.0, 1.0)) * tint.a;
}

// ---- aurora

const vec3 GREEN = vec3(0.13, 1.0, 0.36), TEAL = vec3(0.06, 0.70, 0.58), VIOLET = vec3(0.42, 0.20, 1.0), CRIMSON = vec3(1.0, 0.10, 0.22), PINK = vec3(1.0, 0.24, 0.58);
// The colours up a curtain, as the air gives them: green low down, blue, violet, and a red tip where it is thinnest.
vec3 lights(float h, float red) {
    vec3 c = mix(GREEN, TEAL, smoothstep(0.16, 0.48, h));
    c = mix(c, VIOLET, smoothstep(0.40, 0.78, h));
    c = mix(c, CRIMSON, smoothstep(0.80, 1.10, h) * 0.7);
    return mix(c, mix(vec3(1.0, 0.16, 0.14), vec3(0.80, 0.05, 0.42), h), red);
}

// A curtain of aurora with others hanging behind it. uv: blocks along its hem, height (0 its hem, 1 its top).
// how: seed, how lit (struck, or the light running through it), its height in blocks, how fast light climbs it
// tint: how red a storm has turned it, how even its rays are, how far up the colours run (halved), alpha
vec4 veil() {
    float h = uv.y, size = max(0.12, how.z), seed = how.x, t = Clock * 0.0045, lit = how.y, slip = 0.0, fold = 1.0;
    if (h < 0.0 || h > 1.0) discard;
    if (Flat == 0) {
        vec3 v = normalize(here), n = normalize(face), px = dFdx(here), py = dFdy(here);
        float across = abs(dot(v, n));
        // Seen along itself a sheet of light is deep, and brighter for it: that is what draws its folds.
        fold = mix(1.0, min(2.7, 0.80 / (across + 0.20)), 0.75);
        // Which way the eye slides along it, so what hangs behind moves as it should.
        vec3 along = cross(py, n) * dFdx(uv.x) + cross(n, px) * dFdy(uv.x);
        float l = length(along);
        if (l > 1e-6) slip = clamp(dot(v, along / l) / max(0.30, across), -2.5, 2.5) * 0.20;
    }
    // Its rays widen with it, but only half as fast: a great curtain has many, not vast ones.
    float x = uv.x / sqrt(size) * 0.95 + seed * 3.7, blur = Flat == 1 ? 0.004 : fwidth(uv.x) / sqrt(size), energy = 0.0, tips = 0.0, stood = 0.0;
    // The hem is never a ruled line, and its waves run along it.
    float hem = h - 0.02 - 0.075 * (swell(vec2(x * 0.045 - t * 0.55, seed)) - 0.22);
    for (int i = 0; i < 3; i++) {
        float k = float(i), at = x + slip * k + k * 5.3;
        at += (swell(vec2(at * 0.028 + t * 0.5, 0.2 + h * 0.035 + k * 0.31 - t * 0.35)) - 0.5) * 1.7;
        float broad = swell(vec2(at * 0.070 - t * (0.55 - 0.24 * k), seed + k * 0.37 + t * 0.21));
        // Threads of light packed side by side: each is a line of the field.
        float fine = round_(vec2(at * 0.150 + t * 0.10 * (k - 1.0), seed + h * 0.008 + k * 0.3), blur, 0.150).a * 0.80 + round_(vec2(at * 0.37 - t * 0.2, seed * 2.0 + h * 0.012), blur, 0.37).g * 0.60;
        fine = smoothstep(0.26, 0.92, fine);
        float ray = smoothstep(0.32, 0.74, broad) * (0.04 + 1.65 * fine);
        ray = mix(ray, 0.34 + 0.85 * fine, tint.g);
        // Every ray stands to a height of its own.
        float up = max(0.0, hem) / mix(0.16, 0.70, clamp(ray * 0.85, 0.0, 1.0));
        float light = exp(-up * 1.35) * ray;
        energy += light * (1.0 - 0.27 * k);
        tips += light * k;
        stood += ray * (0.5 - 0.12 * k);
    }
    float under = smoothstep(-0.004, 0.030, hem), line = exp(-max(0.0, hem) * 17.0);
    energy = energy * 1.35 + line * (0.10 + 0.72 * stood);
    if (how.w != 0.0) energy *= 0.62 + 0.62 * pow(0.5 + 0.5 * cos((h * 1.6 - Clock * how.w + swell(vec2(x * 0.05, seed)) * 1.4) * 2.0 * PI), 2.0);
    // On a bright sky only what stands apart from it reads, so the gaps between the rays open.
    energy = mix(energy, energy * energy * 1.25 / (energy + 0.42), Day);
    energy *= under * fold * smoothstep(1.0, 0.66, h);
    float high = clamp(max(0.0, hem) * tint.b * 2.0 + 0.04 * tips / max(0.2, energy), 0.0, 1.0);
    vec3 colour = lights(high, tint.r);
    // The thin pink edge the strongest curtains have, under the green and never mixed with it.
    float fringe = smoothstep(-0.050, -0.022, hem) * (1.0 - smoothstep(-0.010, 0.016, hem)) * smoothstep(0.05, 1.10, stood) * smoothstep(0.6, 1.5, size) * (1.0 - 0.55 * Day);
    colour = mix(colour, mix(PINK, CRIMSON, tint.r), fringe / (fringe + energy + 0.05));
    energy += fringe * 0.34 * min(1.6, fold);
    // Struck, it burns pale from the hem up.
    energy += lit * (0.30 + 1.9 * exp(-max(0.0, hem) * 4.5)) * (0.55 + 0.45 * clamp(energy, 0.0, 1.0));
    colour = mix(colour, mix(vec3(0.56, 1.0, 0.80), vec3(1.0, 0.62, 0.55), tint.r), clamp(lit * 0.55, 0.0, 0.8) * exp(-max(0.0, hem) * 3.0));
    // Nothing hangs right before the eye, and a great curtain keeps further off.
    float near = Flat == 1 ? 1.0 : smoothstep(0.22, 1.0 + 0.30 * size, length(here));
    vec4 light = lay(colour, energy * 1.4, tint.a * near);
    // By day it holds back the sky behind it, more than it shines: light on a bright sky is only pastel.
    light.a = mix(light.a, 1.0 - pow(1.0 - min(0.96, light.a), 1.45), Day);
    return light * (1.0 - 0.14 * Day) * clear_of(min(0.35, 0.02 + size * 0.10));
}

// Aurora lying on the ground, as an oval of it is seen from above: under it night has fallen, a bright wavy hem runs
// round its edge, and its rays reach further in the nearer it is to coming down.
// uv: half width, half height of its volume. how: how far in the rays reach (0 to 1), half width of a lane in blocks (0: a
// circle), seed, which way a lane runs (sixteen to a turn). tint: how red, how dark, how bright, alpha
vec4 field() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    float high = abs(q.y) / tall(), t = Clock * 0.0045, size = wide(), full = how.x, seed = how.z;
    if (high >= 1.0) discard;
    float along, inward, half_, blur;
    if (how.y > 0.0) {
        float a = how.w / 16.0 * 2.0 * PI;
        vec2 d = vec2(cos(a), sin(a)), w = vec2(dot(q.xz, d), dot(q.xz, vec2(-d.y, d.x)));
        // Its long sides and its two ends are one hem.
        half_ = how.y;
        float round = half_ * 0.45;
        vec2 o = abs(w) - vec2(size, half_) + round;
        inward = round - length(max(o, 0.0)) - min(max(o.x, o.y), 0.0);
        along = w.y > 0.0 ? w.x : w.x + 31.7;
        blur = fwidth(w.x);
        // It runs down its lane as it fills.
        inward -= smoothstep(0.0, 1.5, w.x + size - 2.0 * size * min(1.0, full * 3.0)) * 1.2;
    } else {
        float r = length(q.xz), a = atan(q.z, q.x) / (2.0 * PI);
        half_ = size;
        inward = size - r;
        // Whole turns of the pattern, so it meets itself.
        float turns = max(1.0, floor(size * 0.42 + 0.5));
        along = a * turns / 0.062;
        blur = turnBlur(a) * turns / 0.062;
    }
    float broad = round_(vec2(along * 0.062 - t * 0.8, seed + t * 0.3), blur, 0.062).g;
    float wave = round_(vec2(along * 0.062 + t * 0.5, seed + 0.4), max(blur, 1.2), 0.062).g;
    float hem = inward - 0.10 - (wave - 0.35) * min(0.55, half_ * 0.09);
    if (hem < -0.5) discard;
    float fine = round_(vec2(along * 0.124 + t * 0.2, seed + inward * 0.012), blur, 0.124).a;
    float ray = smoothstep(0.26, 0.74, broad) * (0.35 + 1.1 * fine);
    float reach = mix(0.35, half_ * 0.85, full * full * 0.7 + full * 0.3) * (0.35 + 0.95 * ray) + 0.12;
    float inside = smoothstep(-0.05, 0.03, hem), e = max(0.0, hem);
    // Close to a circle's middle its rays have all run together: an even light instead.
    float middle_ = how.y > 0.0 ? 1.0 : smoothstep(0.02, 0.30, 1.0 - inward / size);
    float energy = exp(-e / reach * 1.7) * mix(0.5 * full, ray, middle_) * (0.55 + 0.75 * full) + exp(-e * 9.0) * (0.7 + 0.9 * broad) + 0.05 + 0.10 * full;
    energy *= inside;
    float fringe = smoothstep(-0.16, -0.02, hem) * (1.0 - smoothstep(-0.02, 0.07, hem));
    vec3 colour = mix(lights(clamp(e / max(reach * 2.6, 0.5), 0.0, 0.72), tint.r), mix(PINK, CRIMSON, tint.r), fringe * 0.55 * smoothstep(0.3, 0.8, broad));
    energy = (energy + fringe * 0.30) * tint.b * 2.0 * (0.45 + 0.55 * max(0.0, n.y)) * smoothstep(1.0, 0.5, high);
    vec3 lit = expose(colour, energy * 1.5) * mix(bare(gl_FragCoord.xy / ScreenSize), vec3(1.0), 0.42);
    // Night under it, deepest inside the hem: at noon that is what makes the light show.
    float dark = tint.g * inside * (0.55 + 0.45 * exp(-e * 0.8)) * smoothstep(1.0, 0.5, high) * mix(0.35, 1.0, Day);
    return vec4(lit, clamp(dark + max(lit.g, lit.r) * 0.45, 0.0, 1.0)) * tint.a;
}

// The ground split open, with light in the dark below it: where something is about to come down. The floor is broken into
// plates; at first only their seams glow at the edge of the place, and as it fills the seams run inward, open, and the
// broken ground between them goes dark, so that a full one is a pit of light with plates over it. Once struck it cools:
// the seams close to embers.
// uv: half width, half height of its volume. how: how full (0 to 1; past 1 cooling, 2 cold), its shape (0 a circle; above,
// half a lane's width in blocks; below, half a wedge's angle), whole part its inner edge in quarters of a block and the
// rest its seed, which way it points (sixteen to a turn)
vec4 rift() {
    vec3 p, n;
    if (!ground(p, n)) discard;
    vec3 q = p - middle();
    float high = abs(q.y) / tall(), size = wide() - 0.4;
    if (high >= 1.0) discard;
    float full = min(how.x, 1.0), cold = clamp(how.x - 1.0, 0.0, 1.0), hollow = floor(how.z) * 0.25, seed = fract(how.z) * 7.0, t = Clock * 0.004;
    float a = how.w / 16.0 * 2.0 * PI;
    vec2 d = vec2(cos(a), sin(a)), w = vec2(dot(q.xz, d), dot(q.xz, vec2(-d.y, d.x)));
    // How far inside its edge this is, and how far along the way it opens (0 where it starts, 1 where it ends).
    float inward, run, r = length(w);
    if (how.y > 0.0) {
        vec2 o = abs(w) - vec2(size, how.y) + 0.3;
        inward = 0.3 - length(max(o, 0.0)) - min(max(o.x, o.y), 0.0);
        run = clamp(w.x / size * 0.5 + 0.5, 0.0, 1.0);
    } else {
        inward = size - r;
        if (hollow > 0.0) inward = min(inward, r - hollow);
        if (how.y < 0.0) {
            float off = abs(atan(w.y, w.x)) + how.y;
            // Distance to its nearer straight side.
            float side = off > 0.0 ? -r * sin(min(off, PI * 0.5)) : r * sin(min(-off, PI * 0.5));
            inward = -how.y > 3.0 ? inward : min(inward, side);
        }
        run = clamp(r / size, 0.0, 1.0);
        if (how.y == 0.0) run = 1.0 - run;
    }
    // Its edge is broken ground, not a drawn line.
    float jag = (cloud(q.xz * 0.21 + seed) - 0.5) * 0.7;
    float edge = inward + jag * min(0.6, size * 0.12);
    if (edge < -0.35) discard;
    // Plates the size of a stride: the lanes between granules are where it splits.
    vec2 at = q.xz * 0.034 + seed + (vec2(cloud(q.xz * 0.09 + seed), cloud(q.xz * 0.09 + seed + 0.5)) - 0.5) * 0.05;
    float cell = tex(at).r, small = tex(at * 2.3 + 0.31).r;
    // It opens from its edge and along its way as it fills; the last fifth of it opens everywhere at once.
    float open = smoothstep(run - 0.25, run + 0.10, full * 1.25) * 0.75 + 0.25 * smoothstep(0.75, 1.0, full);
    float wide_ = mix(0.10, 0.52, open * open) * (1.0 - 0.75 * cold);
    float seam = 1.0 - smoothstep(wide_ * 0.45, wide_, cell);
    float hair = (1.0 - smoothstep(0.05, 0.22, small)) * open * (1.0 - cold);
    float rim = exp(-abs(edge) * mix(5.5, 3.0, full)) * (0.55 + 0.9 * swell(q.xz * 0.05 + vec2(t * 3.0, seed)));
    float inside = smoothstep(-0.10, 0.12, edge);
    // The light is below: it comes up through the seams, brightest in their middles, and moves.
    float depth_ = 1.0 - smoothstep(0.0, wide_ * 0.6 + 0.02, cell);
    float stir = 0.55 + 0.9 * swell(q.xz * 0.07 + vec2(-t * 2.0, t * 5.0) + seed);
    float beat = 1.0 + 0.30 * full * sin(Clock * mix(0.25, 0.95, full * full));
    float energy = (seam * (0.35 + 1.5 * depth_) * stir * (0.30 + 1.6 * open) + hair * 0.30) * inside;
    energy += rim * (0.55 + 0.85 * full) * (1.0 - cold) + inside * 0.05 * full;
    // A wide one is mostly dark plates: the same light over a whole arena would only be white.
    energy *= beat * mix(1.0, 0.45, cold) * (1.0 - cold * cold) * mix(0.88, 0.34, smoothstep(2.4, 9.0, size));
    float up = 0.35 + 0.65 * max(0.0, n.y), fade = tint.a * smoothstep(1.0, 0.55, high);
    vec3 colour = mix(tint.rgb, tint.rgb * vec3(1.05, 0.45, 0.55), cold);
    // The plates themselves go dark as their light is let out: that, not the light, is what shows at noon and on pale end stone.
    float dark = inside * (0.30 + 0.42 * open) * (0.55 + 0.45 * (1.0 - seam)) * (1.0 - 0.7 * cold) + exp(-abs(edge) * 2.2) * 0.30 * (1.0 - cold);
    vec3 lit = expose(colour, energy * up * 1.45);
    return vec4(lit * fade, clamp(max(dark * up, max(lit.r, max(lit.g, lit.b)) * 0.55), 0.0, 1.0) * fade);
}

// Polished iron in a field, with the aurora round it seen in its face. uv: along (0 to 1), round (turns).
// how: how charged it is, how much daylight falls on it, seed, how hot
vec4 iron() {
    vec3 n = normalize(face), v = normalize(-here);
    if (Flat == 1) n = normalize(vec3(uv.x - 0.5, 0.6, uv.y - 0.5));
    if (dot(n, v) < 0.0) n = -n;
    vec3 m = reflect(-v, n);
    float grain = textureLod(Sampler0, vec2(uv.y * 0.8 + how.z, uv.x * 0.10 + how.z), 1.0).a, day = how.y, t = Clock * 0.004;
    float rim = pow(1.0 - max(0.0, dot(n, v)), 3.0);
    vec3 sky = mix(vec3(0.012, 0.016, 0.03), vec3(0.42, 0.56, 0.78), day) * smoothstep(-0.25, 0.55, m.y) + vec3(0.05, 0.06, 0.05) * (0.3 + day);
    vec3 lit = (sky * (0.42 + 0.55 * rim) + vec3(0.10, 0.105, 0.12) * (0.25 + day * max(0.0, dot(n, SunWay)) * 2.2)) * (0.72 + 0.5 * grain);
    lit += vec3(1.0, 0.96, 0.88) * pow(max(0.0, dot(m, SunWay)), 60.0) * 1.3 * day;
    // Curtains stand all round it.
    float a = atan(m.z, m.x) / (2.0 * PI), way = m.y * 1.1 + 0.35;
    float hung = smoothstep(0.35, 0.75, round_(vec2(a * 2.0 + how.z - t, 0.3 + t), turnBlur(a), 2.0).g) * (0.5 + round_(vec2(a * 3.0, how.z), turnBlur(a), 3.0).a);
    float there = smoothstep(-0.1, 0.12, way) * exp(-max(0.0, way) * 1.6) * (0.35 + hung) + rim * 0.55;
    lit += expose(lights(clamp(way, 0.0, 0.9), tint.r), there * how.x * 1.5);
    lit += expose(mix(vec3(0.45, 1.0, 0.74), vec3(1.0, 0.55, 0.40), tint.r), how.w * (0.8 + 1.4 * grain));
    return vec4(lit, 1.0) * tint.a;
}

// ---- a force field

// The still lines of a plate that rings: where the wave in it (two of them, one swelling as the other dies) stands at nought.
// x: how far from the nearest, in the wave's own measure; y: the wave there; z: how steep it is. `n` is the way out of the wall.
vec3 still(vec3 q, vec3 n, float t) {
    vec3 s = sin(q), c = cos(q);
    float a = cos(t), b = sin(t);
    float gyre = s.x * c.y + s.y * c.z + s.z * c.x, box = c.x + c.y + c.z;
    vec3 way = a * vec3(c.x * c.y - s.z * s.x, c.y * c.z - s.x * s.y, c.z * c.x - s.y * s.z) - 0.8 * b * s;
    float f = a * gyre + 0.8 * b * box;
    way -= n * dot(way, n);
    float steep = max(0.42, length(way));
    return vec3(abs(f) / steep, f, steep);
}
// The fainter lines that run beside them, where the wave stands a little way from nought, as ripples do: how far off, in blocks.
vec2 beside(vec3 s, float size) { return vec2(abs(abs(s.y) - 0.42), abs(abs(s.y) - 0.84)) / (s.z * size); }
vec3 leaned(vec3 q, float by) { float c = cos(by), s = sin(by); q = vec3(q.x * c - q.z * s, q.y, q.x * s + q.z * c); return vec3(q.x, q.y * c - q.z * s, q.y * s + q.z * c); }
// A line `d` blocks off, `w` wide, never thinner than a pixel and only as bright as is left of it then.
float line(float d, float w, float px) { float k = max(w, px * 0.75); return exp(-d * d / (k * k)) * w / k; }

// One tile of it for a shader pack (FieldTiles): it repeats every way, so each skin's wave runs a whole number of times across it.
// uv: -1 to 1 across it. how.x: skins.
vec4 skinFlat() {
    float energy = 0.0, t = Clock * 0.012;
    int skins = int(how.x + 0.5);
    for (int i = 0; i < 5; i++) {
        if (i >= skins) break;
        vec2 a = vec2(3.0, 1.0);
        if (i == 1) a = vec2(-1.0, 3.0);
        if (i == 2) a = vec2(2.0, 3.0);
        if (i == 3) a = vec2(4.0, -1.0);
        if (i == 4) a = vec2(1.0, 4.0);
        float k = float(i), size = length(a);
        vec3 q = vec3(dot(uv, a), dot(uv, vec2(-a.y, a.x)), 0.0) * PI + vec3(0.7, 0.2, 0.0) * k;
        q.z = 1.3 * k + t * 0.6;
        vec3 s = still(q, vec3(0.0, 0.0, 1.0), t * (0.8 + 0.11 * k) + k * 1.3);
        float off = s.x / size;
        vec2 by = beside(s, size);
        // (Thin, and next to nothing between them: a pack's bloom adds all the glow it needs, and turns more than this white.)
        energy += (exp(-off * off * 9000.0) * 1.5 + 0.10 * exp(-off * off * 300.0) + 0.36 * exp(-by.x * by.x * 20000.0) + 0.20 * exp(-by.y * by.y * 20000.0) + 0.012 + 0.008 * s.y * s.y) / (1.0 + 0.6 * k);
    }
    return vec4(expose(tint.rgb, energy * 1.25), clamp(energy * 0.55, 0.0, 1.0));
}

// The wall of a force field: a pane of still air that rings, its skins one behind another, light gathered where it turns away
// from the eye and where anything meets it.
vec4 skin() {
    vec3 p, n, v;
    float px, t = Clock * 0.012;
    if (Flat == 1) return skinFlat();
    // Back on to its true shape, which the mesh only comes near.
    vec3 from = here - Core.xyz, core = clamp(from, -Span, Span);
    n = normalize(from - core);
    p = core + n * Core.w;
    vec3 at = p + Core.xyz;
    float d = length(at);
    v = at / max(d, 1e-3);
    px = length(fwidth(here));
    float facing = abs(dot(v, n)), wave = 6.2832 / clamp(2.6 + Core.w * 0.17, 3.6, 7.2);

    // Rings going out from what touched it.
    float ring = 0.0;
    for (int i = 0; i < 4; i++) {
        if (Rung[i] <= 0.0) continue;
        float off = distance(at, Rings[i].xyz), age = Rings[i].w, reach = 0.4 + age * 0.42;
        float fade = Rung[i] * band(34.0, 6.0, age) * band(9.0 + 9.0 * Rung[i], 0.0, off);
        ring += fade * (exp(-pow((off - reach) * 3.2, 2.0)) + 0.5 * exp(-pow((off - reach * 0.66) * 4.0, 2.0)) + 0.25 * exp(-pow((off - reach * 0.4) * 5.0, 2.0)) + 1.2 * exp(-off * off * 5.0) * band(9.0, 0.0, age));
    }
    float ragged = (swell(p.xy * 0.05 + 0.1) + swell(p.zy * 0.05 + 0.4) - 1.0);

    float hot = distance(at, Struck.xyz), energy = 0.0, white = 0.0, there = 0.0;
    int skins = int(Wall.x + 0.5);
    for (int i = 0; i < 5; i++) {
        if (i >= skins) break;
        float k = float(i), torn = -1.0;
        if (i < 4) torn = Torn[i];
        // The first one that hasn't torn is the one the beam is in.
        float hole = -1.0, past = 9.0;
        if (torn >= 0.0) hole = torn * (1.0 + 0.5 * ragged) + 0.01;
        bool burns = torn < 0.0 && Struck.w > 0.0;
        for (int j = 0; j < i; j++) if (Torn[j] < 0.0) burns = false;
        if (burns) hole = Struck.w;
        if (hole >= 0.0) past = hot - hole;
        if (past < 0.0) continue;
        // Further in, so the eye sees it through the one before: it slides as you walk.
        vec3 q = p + v * min(0.4 * k / max(facing, 0.22), 1.6);
        vec3 s = still(leaned(q * wave * (1.0 + 0.13 * k), 0.4 + k * 1.1) + k * 2.3, leaned(n, 0.4 + k * 1.1), t * (0.8 + 0.11 * k) + k * 1.3 + 0.4 * ring);
        float size = wave * (1.0 + 0.13 * k), off = s.x / size, lit = line(off, 0.026, px) * 1.6 + 0.26 * line(off, 0.15, px);
        vec2 by = beside(s, size);
        lit += 0.42 * line(by.x, 0.013, px) + 0.26 * line(by.y, 0.011, px);
        lit *= 0.72 + 0.28 * sin(p.y * 0.35 - Clock * 0.05 + k * 2.0);
        // Where it is still whole the wave leaves a breath of light between the lines.
        lit += 0.030 + 0.020 * s.y * s.y;
        // (The nets behind are for whoever stands near it: from far off they would only be a scribble over the first.)
        float share = 1.0 / (1.0 + (0.6 + 1.1 * smoothstep(10.0, 60.0, d)) * k);
        energy += lit * share;
        there += share;
        if (hole > 0.0) {
            // The edge of what the beam has burnt, and of a skin as it tears.
            float edge = exp(-past * past * 5.0) + 0.35 * exp(-past * 0.9);
            if (burns) energy += edge * 2.4;
            else energy += edge * 1.7;
            white += edge;
        }
    }
    if (there <= 0.0) discard;

    // Light gathers where the wall turns away, and where anything stands against it or in it.
    float rim = pow(1.0 - facing, 3.0), meets = 1.0 - clear_of(0.7);
    energy += (0.55 * rim + 0.10 * pow(1.0 - facing, 1.2)) * min(1.0, 0.7 + 0.12 * there) + meets * meets * 1.15;
    energy += ring * (0.55 + 0.9 * min(1.0, energy));
    white += ring * 0.4 + meets * meets * 0.25;
    // Round where the beam is, all of it glows.
    if (Struck.w > 0.0) { float heat = exp(-hot * 0.34); energy += heat * (0.35 + 1.3 * heat); white += heat * 0.7; }
    // Close to, its lines are bright; from inside it never stands between you and what you look at.
    energy *= 0.80 + 0.75 * exp(-d * 0.11);
    energy *= 1.0 - 0.58 * Wall.w;

    // The opening in it: as it shuts, as it draws aside, as it goes.
    if (Gap.w >= 0.0) {
        float past = distance(at, Gap.xyz) - Gap.w * (1.0 + 0.22 * ragged);
        if (past < 0.0) discard;
        float edge = exp(-past * past * 1.8) + 0.45 * exp(-past * 0.42);
        energy += edge * 1.9;
        white += edge * 0.6;
    }
    float fade = Wall.y * smoothstep(Wall.z, Wall.z * 0.72, d) * smoothstep(0.12, 0.9, d);
    vec3 colour = mix(tint.rgb, vec3(0.92, 0.98, 1.0), clamp(white * 0.6, 0.0, 0.85));
    vec4 lit = lay(colour, energy * 1.25, fade);
    // By day it has to hold back some of what is behind it, or a line of light on a bright sky is nothing.
    lit.a = mix(lit.a, 1.0 - pow(1.0 - min(0.96, lit.a), 1.5), Day * fade * (1.0 - 0.7 * Wall.w));
    // (And give as much back, of its own colour: gold that only half covers a blue sky is brown.)
    vec3 own = mix(colour, vec3(1.0), 0.22) * lit.a;
    lit.rgb = mix(lit.rgb, max(lit.rgb, own), Day);
    return lit;
}

void main() {
    vec4 c;
    if (Cloth == 0) c = glow();
    else if (Cloth == 1) c = star();
    else if (Cloth == 2) c = corona();
    else if (Cloth == 3) c = plasma();
    else if (Cloth == 4) c = rays();
    else if (Cloth == 5) c = column();
    else if (Cloth == 6) c = halo();
    else if (Cloth == 7) c = eclipse();
    else if (Cloth == 8) c = spectrum();
    else if (Cloth == 9) c = glass();
    else if (Cloth == 10) c = lamp();
    else if (Cloth == 11) c = caustic();
    else if (Cloth == 12) c = scar();
    else if (Cloth == 13) c = drain();
    else if (Cloth == 14) c = veil();
    else if (Cloth == 15) c = field();
    else if (Cloth == 16) c = iron();
    else if (Cloth == 17) c = rift();
    else if (Cloth == 18) c = skin();
    else if (Cloth == 20) c = dust();
    else c = dusk();
    if (Flat == 0 && max(max(c.r, c.g), max(c.b, c.a)) < 0.002) discard;
    // Baked: light in the lower half, how much it covers in the upper (Radiance.bake).
    // (Dust keeps its colour and its cover together in the lower half: see RadianceTiles.draw.)
    // (A field's light has its strength in its alpha: a pack lays its fog over the whole of a tile, and would add that between the lines.)
    if (Flat == 1) {
        float most = max(max(c.r, c.g), max(c.b, 1e-3));
        c = Half == 1 ? vec4(0.0, 0.0, 0.0, c.a) : Cloth == 18 ? vec4(c.rgb / most, min(most, 1.0))
                : Cloth == 20 ? vec4(c.rgb / max(c.a, 1e-3), c.a) : vec4(c.rgb, 1.0);
    }
    fragColor = c * ColorModulator;
}
