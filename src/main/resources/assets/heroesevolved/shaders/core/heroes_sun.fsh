#version 150

// Heroes Evolved: the new world's struck sun (render/StruckSun), worked out pixel by pixel. Its face is a crust of plates
// over something hotter; where Sylar's light went in, the plates are gone, and the rest are parting round the hole.
//
// `at` is where the pixel lies from the sun's middle, in halves of it. Output is plain colour and how much it covers.
// Sampler0 is radiance.png (red granules, green cloud, blue caustics, alpha threads).

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec4 Wound;   // where it was struck (x, y), how far the hole reaches, how far the damage is open (0 healed, 1)
uniform vec4 Look;    // heat (0 gold, 1 white), how far the cracks have run (0 to 1), round (0 square, 1 round), glare
uniform vec2 Whitest; // the green and blue its hottest may reach: less under a shader pack, whose haze turns white grey
uniform float Deepen;  // the power its colours are raised to (a shader pack takes them for light itself)
uniform float Clock;  // seconds
uniform float Seen;
uniform vec4 Moon;    // the Eclipse's moon over it: its middle (x, y), its half-width, and how surely it is there (0, 1)

in vec2 at;

out vec4 fragColor;

const float PI = 3.14159265;

float cloud(vec2 p) { return textureLod(Sampler0, p, 0.0).g; }
float swell(vec2 p) { return textureLod(Sampler0, p, 4.0).g; }
float threads(vec2 p, float lod) { return textureLod(Sampler0, p, lod).a; }
float band(float a, float b, float x) { return clamp((x - a) / (b - a), 0.0, 1.0); }
float hash(float n) { return fract(sin(n * 127.1 + 311.7) * 43758.5453); }
vec2 hash2(vec2 p) { return fract(sin(vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3)))) * 43758.5453); }

// How hot a thing glows, from a dead crust (0) through ember, orange and gold to white (1).
vec3 fire(float t) {
    vec3 c = mix(vec3(0.085, 0.022, 0.014), vec3(0.42, 0.060, 0.012), band(0.0, 0.22, t));
    c = mix(c, vec3(0.93, 0.27, 0.03), band(0.18, 0.44, t));
    c = mix(c, vec3(1.0, 0.63, 0.15), band(0.42, 0.66, t));
    c = mix(c, vec3(1.0, 0.86, 0.46), band(0.64, 0.84, t));
    return mix(c, vec3(1.0, Whitest), band(0.82, 1.0, t));
}

// How far out a point is: 1 on the sun's own edge, square or round.
float outward(vec2 p) { return Look.z > 0.5 ? length(p) : max(abs(p.x), abs(p.y)); }

// Where a plate's middle lies in its own square, and whether the blow took that plate.
vec2 middle(vec2 cell) { return 0.12 + 0.76 * hash2(cell); }
bool taken(vec2 cell, float size) { return Wound.w > 0.0 && distance((cell + middle(cell)) * size, Wound.xy) + 0.16 * (hash2(cell + 17.0).x - 0.5) < Wound.z * Wound.w; }

// The crust's plates. x: how far the nearest crack is; y: the plate's own number; z: whether it is gone (0 or 1); w: how
// far the nearest plate of the other kind is, which is the hole's broken rim from either side.
vec4 plates(vec2 p, float size) {
    vec2 q = p / size, cell = floor(q), f = q - cell, best = vec2(0.0), way = vec2(0.0);
    float near = 9.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        vec2 g = vec2(i, j), r = g + middle(cell + g) - f;
        float d = dot(r, r);
        if (d < near) { near = d; way = r; best = g; }
    }
    float edge = 9.0, rim = 9.0;
    bool gone = taken(cell + best, size);
    for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) {
        vec2 g = best + vec2(i, j), r = g + middle(cell + g) - f;
        if (dot(way - r, way - r) < 1e-5) continue;
        float d = dot(0.5 * (way + r), normalize(r - way));
        edge = min(edge, d);
        if (taken(cell + g, size) != gone) rim = min(rim, d);
    }
    return vec4(edge * size, hash2(cell + best + 17.0).y, gone ? 1.0 : 0.0, rim * size);
}

// Lays a colour over what is there (both already multiplied by how much they cover).
void over(inout vec4 to, vec3 colour, float a) { to = vec4(colour * a, a) + to * (1.0 - a); }
// Light laid on: it covers as much as it is bright, or gold over a blue sky comes out green.
void glow(inout vec4 to, vec3 colour, float e) {
    vec3 lit = 1.0 - exp(-colour * e);
    float a = max(lit.r, max(lit.g, lit.b));
    to = vec4(lit, a) + to * (1.0 - a);
}

void main() {
    vec2 p = at, w = Wound.xy;
    float heat = Look.x, ran = Look.y, glare = Look.w, open = Wound.w, hole = Wound.z * open, t = Clock;
    bool ball = Look.z > 0.5;
    float d = outward(p), px = fwidth(d) + 1e-5, angle = atan(p.y, p.x);
    vec4 sum = vec4(0.0);
    vec3 gold = mix(vec3(1.0, 0.56, 0.16), vec3(1.0, 0.84, 0.50), heat), deep = mix(vec3(1.0, 0.44, 0.12), vec3(1.0, 0.72, 0.36), heat);

    // ---- its light: close and bright at the edge, then streaming away, square near a square sun and rounding as it goes
    // (A choice is never put straight into a sum here: Veil, which other mods bring, writes shaders out again without the
    // brackets round one, and they stop compiling.)
    float narrow = ball ? 1.0 : 0.88;
    float far = ball ? d : mix(d, pow(pow(abs(p.x), 4.0) + pow(abs(p.y), 4.0), 0.25), band(1.0, 1.7, d));
    far = mix(far, length(p) * narrow, band(1.2, 3.4, d));
    // Where the hole runs out over the sun's edge, that much of the sun is missing, and its light starts from there.
    vec2 away_ = normalize(w);
    float beyond = dot(p - w, away_), aside = dot(p - w, vec2(-away_.y, away_.x)) / max(hole, 1e-3);
    float bitten = open * exp(-pow(aside, 4.0)) * min((d - 0.84) * 1.6, beyond - hole * (0.70 + 0.55 * (cloud(vec2(p.x - p.y, 0.3) * 0.45) - 0.5)));
    float off = max(0.0, max(far - 1.0, open > 0.0 ? min(bitten, 0.5) : 0.0)), turn = angle / (2.0 * PI);
    if (d > 0.97 || bitten > 0.0) {
        // Rays: the cloud read round the sun (it repeats, so there is no seam), hardly changing outward, leaning as they go.
        float lean = (swell(vec2(turn * 2.0, 0.37 + t * 0.003)) - 0.5) * 0.10 * off;
        float broad = swell(vec2((turn + lean) * 4.0 + 0.2, off * 0.012 - t * 0.005));
        float mid = textureLod(Sampler0, vec2((turn + lean) * 7.0 + 0.6, off * 0.010 - t * 0.007), 2.5).g;
        float hair = textureLod(Sampler0, vec2((turn + lean * 1.4) * 13.0, off * 0.008 - t * 0.009), 1.5).g;
        float ray = smoothstep(0.34, 0.80, broad * 0.50 + mid * 0.36 + hair * 0.20);
        float gone_ = smoothstep(3.6, 1.3, far);
        float e = 1.5 * exp(-off * 10.0) + 0.55 * exp(-off * 2.6) + (0.10 + 0.62 * ray) * exp(-off * mix(2.8, 1.25, ray)) * gone_ + 0.07 * gone_ * gone_;
        glow(sum, mix(gold, deep, 0.45 * band(0.0, 1.6, off)), e * glare * (1.0 + 0.5 * heat));
    }

    // ---- loops of fire standing on its edge: each a handful of threads on one arch, bright knots running over it
    if (d > 0.9 && d < 1.75) for (int k = 0; k < 7; k++) {
        float n = float(k), a = -2.35 + (n + 0.6 * hash(n + 3.0)) * 0.80;
        vec2 out_ = vec2(cos(a), sin(a)), foot = out_;
        if (!ball) { foot = out_ / max(abs(out_.x), abs(out_.y)); out_ = abs(foot.x) > abs(foot.y) ? vec2(sign(foot.x), 0.0) : vec2(0.0, sign(foot.y)); foot -= vec2(-out_.y, out_.x) * dot(foot, vec2(-out_.y, out_.x)) * 0.2; }
        vec2 side = vec2(-out_.y, out_.x), q = p - foot * 0.97;
        float life = 0.5 + 0.5 * sin(t * (0.05 + 0.03 * hash(n)) + n * 2.1), tall = (0.13 + 0.26 * hash(n + 9.0)) * (0.55 + 0.45 * life) * (1.0 + 0.4 * heat), wide = 0.09 + 0.10 * hash(n + 21.0);
        vec2 u = vec2(dot(q, side) + 0.25 * dot(q, out_) * (hash(n + 5.0) - 0.5), dot(q, out_));
        if (abs(u.x) > wide * 1.7 || u.y > tall * 1.6 || u.y < -0.05) continue;
        float along = atan(u.y / tall, u.x / wide) / PI, r = length(vec2(u.x / wide, u.y / tall)), e = 0.0;
        for (int s = 0; s < 5; s++) {
            float m = float(s), line = 0.60 + 0.085 * m + 0.52 * (swell(vec2(along * 0.30 + m * 0.37 + n * 0.17, t * 0.010 + m * 0.23)) - 0.5) + 0.05 * (cloud(vec2(along * 0.4 + m * 0.3, n * 0.2 + t * 0.006)) - 0.5);
            float thin = 0.014 + 0.012 * hash(m + n * 7.0) + 0.5 * px / wide, run = cloud(vec2(along * 0.34 - t * 0.016 * (1.0 + 0.4 * m) + n * 0.3, m * 0.21 + n * 0.13));
            e += exp(-pow((r - line) / thin, 2.0)) * (0.10 + 2.2 * run * run * run) * min(1.0, 0.03 / thin);
        }
        // Brightest where it stands on the sun.
        e = (e + 0.10 * exp(-pow((r - 0.82) / 0.22, 2.0))) * (0.55 + 0.9 * exp(-u.y / tall * 2.2));
        glow(sum, mix(vec3(1.0, 0.40, 0.08), gold, 0.5), e * 2.2 * (0.35 + 0.65 * life) * smoothstep(-0.05, 0.03, u.y));
    }

    // ---- its face
    vec2 warp = vec2(cloud(p * 0.16 + 0.13), cloud(p * 0.16 + 0.61)) - 0.5;
    vec2 fine = vec2(textureLod(Sampler0, p * 0.55 + 0.37, 1.0).g, textureLod(Sampler0, p * 0.55 + 0.79, 1.0).g) - 0.5;
    float away = distance(p, w);
    vec4 crust = plates(p + warp * 0.22 + fine * 0.055, 0.27);
    // How broken it is here: wholly at the hole's edge, less with distance, farther as the cracks run on.
    float broken = open * smoothstep(hole + 0.30 + 1.45 * ran, hole - 0.05, away + 0.34 * (cloud(p * 0.21 + 0.4) - 0.5));
    float gone = crust.z;
    float rough = ball ? 0.006 * (cloud(vec2(turn * 6.0, t * 0.01)) - 0.5) : 0.0;
    float edge = 1.0 - smoothstep(1.0 - 1.4 * px, 1.0 + 0.2 * px, d + rough);

    edge *= 1.0 - gone * smoothstep(0.0, 0.03, crust.w) * smoothstep(-0.5, 0.5, bitten / (0.035 + px));

    if (edge > 0.0) {
        float mu = ball ? sqrt(max(0.0, 1.0 - d * d)) : 1.0;
        // The ball's face is read as a ball's: closer together toward its edge.
        vec2 f = ball ? p * (1.0 + 0.32 * (1.0 - mu)) : p;
        // Cells that boil: two copies, each swelling out and fading before it tears.
        float beat = t * 0.10, a = fract(beat), b = fract(beat + 0.5), k = abs(a * 2.0 - 1.0);
        vec2 drift = (vec2(swell(f * 0.4 + 0.13), swell(f * 0.4 + 0.61)) - 0.5) * 0.10;
        float lod = max(0.0, log2(px * 0.62 * 512.0));
        float grain = mix(textureLod(Sampler0, f * 0.62 + drift * a + floor(beat) * vec2(0.37, 0.71), lod).r, textureLod(Sampler0, f * 0.62 + drift * b + floor(beat + 0.5) * vec2(0.37, 0.71) + 0.5, lod).r, k);
        float large = cloud(f * 0.17 + vec2(t * 0.0016, -t * 0.0011) + 0.3), mid = cloud(f * 0.42 - vec2(t * 0.003, t * 0.002) + 0.7);
        float hair = threads(f * 0.27 + (vec2(mid, large) - 0.5) * 0.16 + t * 0.0012, max(1.0, lod));
        // Pale at its heart, deep gold at its edge.
        float base = mix(0.90, 0.66, ball ? pow(d, 2.4) : pow(d, 2.6));
        float glowing = base + 0.20 * (large - 0.5) + 0.12 * (mid - 0.5) + 0.075 * (grain - 0.62) + 0.13 * hair * hair;
        // Cooler rivers winding over it.
        glowing -= 0.17 * smoothstep(0.70, 0.96, 1.0 - abs(2.0 * cloud(f * 0.12 + 0.55 + warp * 0.10 + t * 0.0008) - 1.0));
        // Each plate of its own warmth, a little more so as it breaks away.
        glowing += (crust.y - 0.5) * 0.16 * broken;
        // Scorched round the wound, embers still in it.
        float scorch = open * smoothstep(hole + 0.46, hole - 0.02, away + 0.22 * (mid - 0.5)) ;
        glowing = mix(glowing, 0.16 + 0.26 * hair + 0.20 * (grain - 0.4), scorch * 0.88);
        glowing = mix(glowing, 1.0 - 0.10 * (1.0 - grain) - 0.12 * pow(d, 3.0) + 0.05 * (large - 0.5), heat * (1.0 - 0.55 * scorch));

        // The cracks: what is under the crust, showing. They come and go along their length and close up far from the wound.
        float some = band(0.36, 0.62, cloud(p * 0.33 + 0.15) + 0.62 * broken - 0.10);
        float wide = (0.004 + 0.036 * broken * broken) * some * step(0.001, broken), c = crust.x;
        // The plate's lip: dark where it broke, and lit from below beyond that.
        float lip = smoothstep(wide + 0.050, wide + 0.004, c) * band(0.0, 0.35, broken) * some;
        glowing -= lip * 0.30 * (1.0 - 0.6 * heat);
        vec3 face = fire(clamp(glowing, 0.0, 1.0));
        float spill = exp(-max(0.0, c - wide) * 26.0) * broken * some;
        face += vec3(0.55, 0.15, 0.02) * spill * 0.55;
        float flicker = 0.88 + 0.12 * sin(t * 1.3 + 9.0 * cloud(p * 0.2));
        float cut = 1.0 - smoothstep(wide * 0.55, wide + 0.5 * px + 0.002, c);
        cut *= band(0.02, 0.16, broken) * some;
        face = mix(face, fire(clamp((0.66 + 0.32 * broken - 0.34 * band(0.0, wide + 1e-4, c) + 0.22 * (mid - 0.5)) * flicker, 0.0, 1.0)), cut);

        // The hole: down past the crust's broken wall to what burns inside it, churning.
        if (gone > 0.0) {
            vec2 q = (p - w) / max(hole, 1e-3);
            float r = length(q), round_ = atan(q.y, q.x) / (2.0 * PI);
            float churn = cloud(q * 0.17 + vec2(t * 0.010, -t * 0.007)), streak = cloud(vec2(round_ * 3.0 + 0.1 * r, r * 0.16 - t * 0.022));
            float web = threads(q * 0.21 + vec2(-t * 0.006, t * 0.005) + (churn - 0.5) * 0.2, 1.0);
            // The wall is in its own shadow under the lip; the heart is white.
            float in_ = 1.42 - 1.28 * r + 0.50 * (churn - 0.5) + 0.42 * (streak - 0.5) + 0.22 * web * web;
            in_ = max(in_, 0.06 + 0.30 * web * web);
            in_ *= 0.95 + 0.05 * sin(t * 0.9);
            in_ = mix(in_, 0.80 + 0.2 * in_, heat * 0.8);
            face = mix(face, fire(clamp(in_, 0.0, 1.0)), smoothstep(0.0, 1.6 * px + 0.004, crust.w));
        }
        // Seen through cooler gas toward its edge.
        face *= ball ? mix(vec3(0.88, 0.60, 0.40), vec3(1.0), pow(mu, 0.5)) * (1.0 - heat) + heat : mix(vec3(1.0), vec3(0.93, 0.74, 0.58), pow(d, 9.0) * (1.0 - heat));
        over(sum, clamp(face, 0.0, 1.0), edge);
    }

    // ---- what comes out of the wound: fire torn away along the beam's own line, and pieces of the crust going with it
    if (open > 0.0) {
        vec2 dir = normalize(w), q = p - w * 0.96;
        float along = dot(q, dir), cross_ = dot(q, vec2(-dir.y, dir.x)), reach = 1.25 + 0.35 * ran;
        if (along > -0.45 && along < reach) {
            float u = max(0.0, along) / reach, curl = 0.30 * u * u + 0.16 * (swell(vec2(along * 0.16 - t * 0.012, 0.3)) - 0.5) * u;
            float girth = hole * (0.55 + 0.75 * u), v = (cross_ - curl) / girth;
            float flow = cloud(vec2(v * 0.11 + 0.5, along * 0.13 - t * 0.030)), strand = threads(vec2(v * 0.16 + 0.2 * flow, along * 0.10 - t * 0.022), 1.0), wisp = threads(vec2(v * 0.09 + 0.6, along * 0.07 - t * 0.016), 2.0);
            float shape = exp(-v * v * 2.0) * smoothstep(-0.10, 0.34, along) * pow(1.0 - u, 1.4);
            float e = shape * (0.30 + 2.6 * strand * strand + 1.5 * wisp * flow) * (0.5 + 1.0 * flow) * open;
            glow(sum, mix(mix(vec3(1.0, 0.72, 0.30), vec3(1.0, 0.42, 0.09), band(0.05, 0.9, u)), gold, heat * 0.7), e * 1.9);
        }
        for (int i = 0; i < 26; i++) {
            float n = float(i), big = hash(n + 31.0), size = 0.016 + 0.070 * big * big * big;
            float a = atan(dir.y, dir.x) + (hash(n + 1.0) - 0.5) * 2.5, out_ = hole * 0.72 + (0.10 + (1.0 - 0.62 * big) * hash(n + 7.0)) * (0.75 + 0.35 * ran) + 0.020 * sin(t * 0.11 + n * 2.0);
            vec2 q = p - (w + vec2(cos(a), sin(a)) * out_);
            float near = length(q);
            if (near > size * 5.0) continue;
            float way = hash(n + 17.0) > 0.5 ? 1.0 : -1.0, s = t * (0.05 + 0.10 * hash(n + 13.0)) * way + n * 1.7;
            vec2 r = vec2(q.x * cos(s) + q.y * sin(s), q.y * cos(s) - q.x * sin(s)) / size;
            // A square sun sheds blocks, a round one splinters.
            float shape = ball ? max(max(abs(r.x) * 1.15 + 0.35 * r.y, -r.y * 1.1), abs(r.x * 0.6 + r.y) * 0.95) : max(abs(r.x), abs(r.y));
            float soft = px * 1.3 / size;
            glow(sum, vec3(1.0, 0.36, 0.05), 0.55 * exp(-near / size * 1.1) * open);
            // Lit from the wound, dark on its far side.
            float lit = dot(normalize(w - p + 1e-4), normalize(q + 1e-5)) * min(1.0, near / size);
            float warm = 0.20 + 0.42 * smoothstep(-0.2, 1.0, lit) + 0.42 * smoothstep(0.62, 0.98, shape) + 0.20 * (cloud(r * 0.05 + n * 0.3) - 0.5);
            over(sum, fire(clamp(mix(warm, 0.9, heat * 0.6), 0.0, 1.0)), (1.0 - smoothstep(1.0 - soft, 1.0 + soft, shape)) * open);
        }
        // Its light on everything round it.
        glow(sum, vec3(1.0, 0.74, 0.36), 0.42 * open * exp(-pow(away / max(hole, 0.05) * 1.25, 2.0)));
    }

    // The moon in front of it: nothing of it is seen there, only the sky.
    if (Moon.w > 0.0) sum *= 1.0 - Moon.w * (1.0 - smoothstep(-0.7 * px, 0.7 * px, outward(p - Moon.xy) - Moon.z));

    // Broken up by less than a step of colour, so the long faint fades never show rings.
    float dither = (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    float a = clamp(sum.a, 0.0, 1.0);
    if (a < 0.002) discard;
    fragColor = vec4(clamp(pow(clamp(sum.rgb / a, 0.0, 1.0), vec3(Deepen)) + dither, 0.0, 1.0), clamp(a * Seen + dither, 0.0, 1.0)) * ColorModulator;
}
