#version 150

// The title screen's Earth and the aurora round it (client/TitleSky). One flat sheet over the whole screen; every pixel
// looks out into space from where the camera stands.
//
// The Earth is a cube of blocks, 128 along an edge, with columns up to nine blocks high on every side of it
// (tools/generate-title.py paints them). A ray steps from block to block until it meets one. The aurora is a curtain
// standing on a closed, folding line round the top of the world: a ray adds up the light it goes through, so a fold seen
// along its length is brighter than one seen across, as a real one is.
//
// What comes out is light over a cover: the land hides what is behind it, the aurora only adds to it.

uniform sampler2D Sampler0;   // earth_land
uniform sampler2D Sampler1;   // earth_form
uniform vec4 Eye;             // turn, tilt, how far off, how wide it sees
uniform vec4 Look;            // the place it looks at, from the middle of the Earth; how many pixels high the picture is
uniform vec4 Sun;             // where the light comes from, as the camera sees it; how much daylight there is
uniform vec4 Glow;            // how far round the aurora has caught (0 to 1), how strong it is, its clock, the clouds' clock
uniform vec4 Rim;             // the light left round the edges when the sun is covered; the lamps; how much there is of all of it; unused

in vec2 spot;                 // from the place it looks at, in screen heights, up positive

out vec4 fragColor;

const float HALF = 64.0;
const float HIGHEST = 11.0;
const int CLOUDS = 10;
const float TAU = 6.2831853;
const float ROUND = 1.27;     // how far out the curtain stands
const float HEM = 1.00;
const float TOP = 2.10;
const vec3 GREEN = vec3(0.11, 1.00, 0.40);
const vec3 TEAL = vec3(0.07, 0.74, 0.70);
const vec3 VIOLET = vec3(0.60, 0.36, 1.00);

float hash(float n) {
    return fract(sin(n * 127.1) * 43758.5453);
}

float hash2(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

/** Smooth noise along a line that comes round to where it began after `around`. */
float along(float x, float around, float seed) {
    float i = floor(x), f = x - i;
    f = f * f * (3.0 - 2.0 * f);
    return mix(hash(mod(i, around) + seed), hash(mod(i + 1.0, around) + seed), f);
}

// ---------------------------------------------------------------------------------------------- the land

/** Which column a block belongs to: x, y in the two pictures; z: how many blocks out from the cube it is. */
ivec3 column(ivec3 cell) {
    ivec3 out3;
    vec3 c = vec3(cell) + 0.5;
    vec3 a = abs(c);
    ivec2 on;
    int face, level;
    if (a.y >= max(a.x, a.z)) {
        face = 0;
        on = ivec2(cell.x + 64, cell.z + 64);
        level = cell.y - 64;
    } else if (a.z >= a.x) {
        face = 1;
        level = cell.z - 64;
        if (c.z < 0.0) { face = 3; level = -cell.z - 65; }
        on = ivec2(cell.x + 64, 63 - cell.y);
    } else {
        face = 2;
        level = cell.x - 64;
        if (c.x < 0.0) { face = 4; level = -cell.x - 65; }
        on = ivec2(cell.z + 64, 63 - cell.y);
    }
    on = clamp(on, ivec2(0), ivec2(127));
    out3 = ivec3(on.x + face * 128, on.y, level);
    return out3;
}

int tall(ivec2 at) {
    return int(texelFetch(Sampler1, at, 0).r * 255.0 + 0.5) / 16;
}

bool solid(ivec3 cell) {
    ivec3 at = column(cell);
    if (at.z < 0) return true;
    if (at.z >= 9) return false;
    return at.z < tall(at.xy);
}

/** How much of a cloud fills the square of four blocks a column is in. They gather and thin, a square at a time. */
float cloud(ivec2 at) {
    float own = hash2(vec2(at / 4) + 3.0);
    float gather = texelFetch(Sampler1, at, 0).b + 0.10 * sin(Glow.w * 0.30 + own * TAU);
    return smoothstep(0.86, 0.90, gather);
}

vec2 box(vec3 from, vec3 way, vec3 low, vec3 high) {
    vec3 a = (low - from) / way, b = (high - from) / way;
    vec3 near = min(a, b), far = max(a, b);
    return vec2(max(max(near.x, near.y), near.z), min(min(far.x, far.y), far.z));
}

/**
 * Steps from block to block. How far it went, or -1; `side` is the side of the block it met. `veil` is the first cloud on
 * the way: which side of it (x: 0 none, 1 top, 2 a side), how thick (y), and how far off (z).
 */
float walk(vec3 from, vec3 way, float start, int most, out ivec3 cell, out vec3 side, out vec3 veil) {
    vec3 at = from + way * (start + 0.001);
    cell = ivec3(floor(at));
    vec3 toward = sign(way);
    vec3 each = abs(1.0 / way);
    vec3 next = (toward * (vec3(cell) - at) + toward * 0.5 + 0.5) * each;
    side = vec3(0.0);
    veil = vec3(0.0);
    float gone = 0.0;
    // Which side it came in by, for a block met at once.
    vec3 edge = abs(at) / (HALF + HIGHEST);
    if (edge.x >= max(edge.y, edge.z)) side.x = -toward.x;
    else if (edge.y >= edge.z) side.y = -toward.y;
    else side.z = -toward.z;
    for (int i = 0; i < 320; i++) {
        if (i >= most) return -1.0;
        ivec3 here = column(cell);
        if (here.z < 0) return start + gone;
        if (here.z < 9 && here.z < tall(here.xy)) return start + gone;
        vec3 m = abs(vec3(cell) + 0.5);
        // None past the edges of a face, where the columns of both would run together into a wall.
        float wide = max(max(m.x, m.y), m.z), mid = m.x + m.y + m.z - wide - min(min(m.x, m.y), m.z);
        if (here.z == CLOUDS && here.x < 128 && mid < HALF) {
            // (None right before the eye: it goes through them on its way down.)
            float thick = cloud(here.xy) * smoothstep(5.0, 16.0, start + gone);
            if (thick > veil.y) {
                veil = vec3(2.0 - abs(side.y), thick, start + gone);
            }
        }
        if (next.x < next.y && next.x < next.z) {
            gone = next.x; next.x += each.x; cell.x += int(toward.x); side = vec3(-toward.x, 0.0, 0.0);
        } else if (next.y < next.z) {
            gone = next.y; next.y += each.y; cell.y += int(toward.y); side = vec3(0.0, -toward.y, 0.0);
        } else {
            gone = next.z; next.z += each.z; cell.z += int(toward.z); side = vec3(0.0, 0.0, -toward.z);
        }
        vec3 out3 = abs(vec3(cell) + 0.5);
        if (max(max(out3.x, out3.y), out3.z) > HALF + HIGHEST + 1.0) return -1.0;
    }
    return -1.0;
}

// ---------------------------------------------------------------------------------------------- close to
// (Every choice here has a line of its own: docs/agents/shaders.md, Veil.)

/** A block's own sixteen by sixteen spots, 0 to 1. `on` is where on its side, 0 to 1; `own` is the block's. */
float speck(vec2 on, vec2 own) {
    vec2 at = floor(on * 16.0);
    return 0.62 * hash2(at + own * 17.0) + 0.38 * hash2(floor(at * 0.5) + own * 29.0 + 5.0);
}

/** The two windows on each wall of a house, some of them dark. */
float window(vec2 on, float own) {
    vec2 at = floor(on * 16.0);
    float across = mod(at.x, 8.0);
    float glass = step(2.0, across) * step(across, 5.0) * step(5.0, at.y) * step(at.y, 10.0);
    return glass * step(0.35, hash(floor(at.x / 8.0) + own * 91.0));
}

/** How bright the lamps of the four columns beside one are, on its own side of the world. */
float lamplight(ivec2 at) {
    ivec2 low = ivec2((at.x / 128) * 128, 0), high = low + 127;
    high.y = 127;
    return texelFetch(Sampler1, clamp(at + ivec2(1, 0), low, high), 0).g + texelFetch(Sampler1, clamp(at - ivec2(1, 0), low, high), 0).g
            + texelFetch(Sampler1, clamp(at + ivec2(0, 1), low, high), 0).g + texelFetch(Sampler1, clamp(at - ivec2(0, 1), low, high), 0).g;
}

/** What a block is made of, seen from close by: spots, turf on its earth, and a house where a lamp is. */
vec3 matter(vec3 paint, vec2 on, vec2 own, bool top, bool roof, bool wet, bool home) {
    bool leaves = roof && paint.g > paint.r * 1.25 && paint.g < 0.155;
    float rough = 0.42;
    if (leaves) rough = 0.95;
    if (wet) rough = 0.18;
    if (home) {
        paint = vec3(0.34, 0.23, 0.13);
        if (top) paint = vec3(0.13, 0.065, 0.045);
        paint *= 0.75 + 0.25 * step(1.0, mod(floor(on.y * 16.0), 4.0));
    } else if (!top && roof && !leaves && !wet && paint.b < 0.6) {
        float hang = 12.0 + 2.0 * floor(2.0 * hash2(vec2(floor(on.x * 16.0), 3.0) + own));
        paint = mix(vec3(0.20, 0.115, 0.06), paint, step(hang, floor(on.y * 16.0)));
    }
    return paint * (1.0 + (speck(on, own) - 0.5) * rough);
}

// ---------------------------------------------------------------------------------------------- the aurora

/** How much of it has caught, this way round: it starts under the sun and runs both ways until the ends meet. */
float caught(vec2 way) {
    vec2 sunward = normalize(vec2(sin(Eye.x), cos(Eye.x)));
    float round1 = acos(clamp(dot(normalize(way), sunward), -1.0, 1.0)) / (TAU * 0.5);
    float reach = Glow.x * 1.25;
    float lit = 1.0 - smoothstep(reach - 0.16, reach, round1);
    float front = exp(-pow((round1 - reach + 0.10) / 0.055, 2.0)) * (1.0 - smoothstep(0.85, 1.0, Glow.x));
    return lit + 1.8 * front * step(0.001, Glow.x);
}

/** How far off the line of the curtain a place is, looking straight down (x); which way round (y). */
vec2 line(vec2 p) {
    float t = Glow.z;
    p += 0.050 * vec2(sin(5.3 * p.y + 0.31 * t), sin(4.7 * p.x - 0.27 * t + 1.3));
    p += 0.028 * vec2(sin(11.0 * p.y - 0.45 * t + 2.0), sin(12.0 * p.x + 0.38 * t));
    vec2 square = p * p;
    float r = sqrt(sqrt(dot(square, square)));
    float round1 = atan(p.y, p.x);
    float sway = 0.050 * sin(3.0 * round1 + 0.10 * t) + 0.030 * sin(7.0 * round1 - 0.21 * t + 0.7);
    return vec2(r - ROUND - sway, round1 / TAU + 0.5);
}

/** The light at a place in it, for one curtain: how far off its line, which way round, how high above its hem. */
vec3 curtain(float off, float turn, float up, float wide, float seed) {
    float t = Glow.z;
    float broad = along(turn * 9.0 + 0.05 * t, 9.0, seed);
    float folds = along(turn * 46.0 - 0.22 * t, 46.0, seed + 3.0);
    float fine = along(turn * 210.0 + 0.5 * t, 210.0, seed + 7.0);
    float rays = 0.35 + 0.65 * folds * (0.45 + 0.55 * fine) * 1.7;
    float strength = 0.38 + 1.05 * broad * broad;
    float high = (0.17 + 0.50 * broad * broad) * (0.45 + 0.75 * folds) + 0.05 * fine;
    float h = up / high;
    float body = smoothstep(0.0, 0.05, up) * exp(-2.7 * h) * (1.0 - smoothstep(1.0, 1.9, h)) * (1.0 - smoothstep(0.55, 1.0, up / (TOP - HEM)));
    float across = exp(-off * off / (wide * wide * (1.0 + 2.5 * h)));
    vec3 tint = mix(GREEN, TEAL, smoothstep(0.15, 0.75, h));
    tint = mix(tint, VIOLET, smoothstep(0.55, 1.35, h));
    tint = mix(vec3(0.62, 0.62, 0.80), tint, smoothstep(0.0, 0.035, up));
    return tint * body * across * rays * strength;
}


/** The light of the aurora along a ray, in the world's own lengths (its half width 1). */
vec3 aurora(vec3 from, vec3 way, float last, float shake, int steps, float coarse) {
    vec2 span = box(from, way, vec3(-ROUND - 0.36, HEM, -ROUND - 0.36), vec3(ROUND + 0.36, TOP, ROUND + 0.36));
    float t = max(span.x, 0.0), end = min(span.y, last);
    if (t >= end) return vec3(0.0);
    float flat1 = max(length(way.xz), 0.08);
    vec3 light = vec3(0.0);
    t += shake * 0.02 * coarse;
    for (int i = 0; i < 150; i++) {
        if (i >= steps || t >= end) break;
        vec3 p = from + way * t;
        vec2 on = line(p.xz);
        float second = on.x + 0.25 + 0.05 * sin(on.y * TAU * 2.0 + 0.13 * Glow.z);
        float near = min(abs(on.x), abs(second));
        float pace = clamp(near * 0.55, (0.0085 + 0.00011 * float(i)) * coarse, 0.09) / flat1;
        float there = caught(p.xz) * pace * flat1;
        float up = p.y - HEM;
        if (abs(on.x) < 0.10) light += curtain(on.x, on.y, up, 0.017, 1.0) * there;
        if (abs(second) < 0.10) light += 0.42 * curtain(second, fract(on.y + 0.37), up, 0.022, 20.0) * there;
        t += pace;
    }
    return light * 26.0 * Glow.y / flat1;
}

/** What the aurora lends the land and the clouds under it. */
vec3 shine(vec3 p, vec3 side) {
    vec2 on = line(p.xz);
    float strength = 0.38 + 1.05 * pow(along(on.y * 9.0 + 0.05 * Glow.z, 9.0, 1.0), 2.0);
    float drop = max(HEM - p.y, 0.0);
    float near = exp(-abs(on.x) * 5.5) + 0.25;
    float faces = 0.35 + 0.65 * clamp(side.y + 0.35 * abs(side.x + side.z), 0.0, 1.0);
    vec3 tint = mix(GREEN, TEAL, clamp(drop * 1.2 + abs(on.x), 0.0, 1.0));
    return tint * caught(p.xz) * strength * near * faces * exp(-drop * 3.0) * Glow.y;
}

// ---------------------------------------------------------------------------------------------- all of it

void main() {
    float turnC = cos(Eye.x), turnS = sin(Eye.x), tiltC = cos(Eye.y), tiltS = sin(Eye.y);
    vec3 ahead = vec3(turnS * tiltC, -tiltS, turnC * tiltC);
    vec3 right = vec3(turnC, 0.0, -turnS);
    vec3 above = cross(ahead, right);
    vec3 from = Look.xyz - ahead * Eye.z;
    vec3 way = normalize(ahead + (right * spot.x + above * spot.y) * Eye.w);
    vec3 sun = normalize(right * Sun.x + above * Sun.y + ahead * Sun.z);
    float day = Sun.w;
    float sunward = pow(max(dot(way, sun), 0.0), 7.0);
    float shake = hash2(gl_FragCoord.xy);

    vec3 color = vec3(0.0);
    float cover = 0.0;
    float met = 1e9;

    vec3 big = from * HALF;
    vec2 span = box(big, way, vec3(-HALF - HIGHEST), vec3(HALF + HIGHEST));
    ivec3 cell;
    vec3 side, veil = vec3(0.0);
    if (span.x < span.y && span.y > 0.0) {
        float gone = walk(big, way, max(span.x, 0.0), 320, cell, side, veil);
        if (gone >= 0.0) {
            met = gone / HALF;
            cover = 1.0;
            vec3 at = big + way * gone;
            vec3 p = at / HALF;
            ivec3 col = column(cell);
            vec3 paint = pow(texelFetch(Sampler0, col.xy, 0).rgb, vec3(2.2));
            vec4 form = texelFetch(Sampler1, col.xy, 0);
            int high = int(form.r * 255.0 + 0.5) / 16;
            bool wet = high == 0;
            bool roof = col.z == high - 1 || wet;
            // The side of a hill below its top block is earth and stone.
            vec3 inFace = at - (vec3(cell) + 0.5);
            vec3 outward = vec3(0.0);
            vec3 a = abs(vec3(cell) + 0.5);
            if (a.y >= max(a.x, a.z)) outward.y = 1.0;
            else if (a.z >= a.x) outward.z = sign(float(cell.z) + 0.5);
            else outward.x = sign(float(cell.x) + 0.5);
            bool onTop = dot(side, outward) > 0.5;
            if (!onTop && !roof) paint = mix(paint, vec3(0.16, 0.13, 0.11), 0.6);

            // How near it is: nothing where a block is under twenty pixels wide, all of it from sixty.
            float close = 1.0 - smoothstep(0.016, 0.055, gone * Eye.w / Look.w);
            vec2 own = vec2(col.xy) + float(col.z) * 7.0;
            bool home = roof && !wet && form.g > 0.30;
            vec2 on = inFace.xy;
            if (abs(side.x) > 0.5) on = inFace.zy;
            if (abs(side.y) > 0.5) on = inFace.xz;
            on = clamp(on + 0.5, 0.001, 0.999);
            if (close > 0.0) paint = mix(paint, matter(paint, on, own, onTop, roof, wet, home), close);

            // Corners between blocks are darker.
            float nook = 1.0;
            if (onTop) {
                ivec3 e1 = ivec3(1, 0, 0), e2 = ivec3(0, 1, 0);
                float u = inFace.x, v = inFace.y;
                if (outward.y > 0.5) { e2 = ivec3(0, 0, 1); v = inFace.z; }
                else if (abs(outward.x) > 0.5) { e1 = ivec3(0, 0, 1); u = inFace.z; }
                ivec3 over = cell + ivec3(outward);
                float shut = 0.0;
                if (solid(over + e1)) shut = max(shut, u + 0.5);
                if (solid(over - e1)) shut = max(shut, 0.5 - u);
                if (solid(over + e2)) shut = max(shut, v + 0.5);
                if (solid(over - e2)) shut = max(shut, 0.5 - v);
                nook = 1.0 - 0.55 * shut * shut;
            }

            float facing = dot(side, sun);
            float lit = 0.0;
            if (day > 0.004 && facing > 0.0) {
                ivec3 c2;
                vec3 s2, v2;
                lit = 1.0;
                if (walk(at + side * 0.02, sun, 0.0, 40, c2, s2, v2) >= 0.0) lit = 0.0;
                lit *= 1.0 - 0.55 * v2.y;
            }
            vec3 warm = mix(vec3(1.0, 0.56, 0.26), vec3(1.0, 0.95, 0.86), smoothstep(0.02, 0.45, sun.y));
            vec3 light = warm * day * 4.2 * lit * facing;
            light += vec3(0.13, 0.22, 0.42) * day * (0.16 + 0.50 * max(side.y, 0.0));
            // The covered sun still edges whatever stands toward it.
            light += vec3(0.42, 0.56, 0.78) * Rim.x * (0.008 + 0.40 * max(dot(side, normalize(sun + vec3(0.0, 0.9, 0.0))), 0.0));
            light += vec3(0.007, 0.014, 0.034);
            vec3 green = shine(p, side);
            light += green * 0.85;
            color = paint * light * nook;

            // The sea and the ice give some of it back.
            float slick = 0.0;
            if (onTop && wet) slick = 1.0;
            if (onTop && !wet && high == 1 && paint.b > paint.r * 1.05) slick = 0.35;
            if (slick > 0.0) {
                float graze = pow(1.0 - clamp(-dot(way, side), 0.0, 1.0), 4.0);
                vec3 back = reflect(way, side);
                back = normalize(back + 0.05 * (vec3(hash2(vec2(col.xy)), hash2(vec2(col.yx) + 7.0), hash2(vec2(col.xy) + 31.0)) - 0.5));
                float mirror = slick * (0.10 + 0.75 * graze);
                color += mirror * aurora(p + side * 0.002, back, 9.0, shake, 30, 3.0);
                color += mirror * warm * day * 5.0 * pow(max(dot(back, sun), 0.0), 60.0) * lit;
            }

            // Lamps in the towns.
            float flicker = 0.85 + 0.15 * sin(Glow.w * 2.0 + 40.0 * hash2(vec2(col.xy)));
            float lamps = form.g * Rim.y * flicker * (1.0 - 0.8 * lit * smoothstep(0.0, 0.3, facing) * day);
            float through = 1.0;
            if (home) {
                through = 2.6 * window(on, hash2(own));
                if (onTop) through = 0.03;
                through = mix(1.0, through, close);
            }
            if (roof) color += mix(vec3(1.0, 0.34, 0.07), vec3(1.0, 0.62, 0.26), form.g) * (lamps * lamps * 1.7 * through);
            if (close > 0.0) color += paint * vec3(1.0, 0.50, 0.18) * (lamplight(col.xy) * 0.30 * Rim.y * close);

            // The air over the far land, gold toward the sun.
            float graze = 1.0 - clamp(-dot(way, outward), 0.0, 1.0);
            vec3 air = vec3(0.05, 0.10, 0.17) * Rim.x + mix(vec3(0.16, 0.34, 0.72), vec3(1.5, 0.74, 0.30), sunward) * day;
            color = mix(color, air, (0.06 + 0.40 * day) * pow(graze, 4.0) * max(outward.y, 0.0));
        }
    }

    // The clouds, a block thick, over the land or past its edge.
    if (veil.x > 0.5) {
        vec3 at = big + way * veil.z;
        vec3 p = at / HALF;
        vec3 up = vec3(0.0, 1.0, 0.0);
        float top = 2.0 - veil.x;
        vec3 warm = mix(vec3(1.0, 0.60, 0.34), vec3(1.0, 0.97, 0.92), smoothstep(0.02, 0.45, sun.y));
        vec3 light = warm * day * 2.2 * (0.05 + 0.95 * max(dot(up, sun), 0.0)) * (0.72 + 0.28 * top);
        light += vec3(0.42, 0.56, 0.78) * Rim.x * (0.05 + 0.40 * max(up.y, 0.0)) * (0.6 + 0.4 * top);
        light += vec3(0.008, 0.016, 0.036);
        light += shine(p, up) * (0.55 + 0.35 * top);
        float thick = veil.y * mix(0.50, 0.80, day);
        color = mix(color, light * 0.8, thick);
        cover += (1.0 - cover) * thick;
    }

    // The air round its edges: how near the ray came to it.
    if (met > 1e8) {
        float a = 0.0, b = length(from) + 1.5;
        for (int i = 0; i < 18; i++) {
            float m1 = a + (b - a) * 0.382, m2 = b - (b - a) * 0.382;
            vec3 q1 = max(abs(from + way * m1) - 1.0, 0.0), q2 = max(abs(from + way * m2) - 1.0, 0.0);
            if (dot(q1, q1) < dot(q2, q2)) b = m2; else a = m1;
        }
        vec3 p = from + way * (a + b) * 0.5;
        float far = length(max(abs(p) - 1.0, 0.0));
        float air = 0.75 * exp(-far * 34.0) + 0.25 * exp(-far * 9.0);
        float toward = 0.45 + 0.55 * smoothstep(0.75, 1.0, dot(way, sun));
        // Down in it, it is thick only along the ground.
        float out1 = smoothstep(0.35, 1.6, length(max(abs(from) - 1.0, 0.0)));
        air *= mix(exp(-max(way.y, 0.0) * 9.0), 1.0, out1);
        color += air * mix(vec3(0.16, 0.38, 0.95), vec3(1.7, 0.78, 0.30), sunward) * day * 0.9 * toward * (1.0 - cover);
        color += air * vec3(0.18, 0.34, 0.52) * Rim.x * 0.55 * toward * (1.0 - cover);
        color += exp(-far * 5.0) * mix(0.7 * exp(-max(way.y, 0.0) * 5.0), 1.0, out1) * vec3(0.015, 0.075, 0.060) * Glow.y * Glow.x * (1.0 - cover) * smoothstep(-0.4, 0.6, p.y);
    }

    color += aurora(from, way, met, shake, 150, 1.0);

    // Into what a screen shows, holding the brightest back from white.
    color *= Rim.z;
    float most = max(max(color.r, color.g), max(color.b, 1e-4));
    vec3 shown = mix(1.0 - exp(-color * 1.15), color / most * (1.0 - exp(-most * 1.15)), 0.55);
    // (A little grain, or the dark slopes of light show as steps.)
    shown = pow(shown, vec3(1.0 / 2.2)) + (shake - 0.5) / 255.0;
    // (The game's own shader for a picture leaves out whatever has no cover at all, and so the whole aurora in the sky.)
    fragColor = vec4(shown, max(cover, 0.005));
}
