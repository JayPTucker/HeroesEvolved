#version 150

// Heroes Evolved: the moon going over the sun (render/EclipseSkyRenderer), worked out pixel by pixel, the way a real one
// looks. The unlit moon can't be seen in a day sky, so nothing slides up to the sun: a bite is simply missing from it, and
// it grows. The last of the sun breaks into beads in the valleys along the moon's edge, one of them blazes, and it is gone;
// then the red skin of the sun, the flames standing on it and the corona, streaming away along its field, and in the
// middle of it the moon's own face, just seen by the light of the ground below.
//
// A moon too far off to cover it leaves a ring of the sun all round, and the ring catches fire (Fire): white-hot against the
// moon, red-gold at its rim, with flames running up off it.
//
// `at` is where the pixel lies from the sun's middle, in halves of it. Output is light already multiplied by how much it
// covers: light laid on the sky covers nothing, and only the moon itself covers what is behind it.
// Sampler0 is radiance.png (red granules, green cloud, blue caustics, alpha threads), Sampler1 the game's sun, Sampler2 its
// moon; under a pack, and over the struck sun, Sampler3 and Sampler4 are the colours and depths of the sky in a ring round the
// sun (render/SkyRing).

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform vec4 ColorModulator;
uniform vec4 Moon;    // its middle (x, y) and its half-width, in halves of the sun; round (0 square, 1 round)
uniform vec4 Stage;   // how much of the sun still shows (0 to 1), how dark the day is, the corona, the last bead's blaze
uniform float Fire;   // how far the ring round a moon smaller than the sun has caught, 0 to 1
uniform vec4 Kind;    // draw the sun's own face, a shader pack is on, the new world's struck sun, how much of it is seen
uniform vec3 Behind;  // the sky's colour behind the moon
uniform float Ring;   // which of the eight colours of the sky round the sun are known, a bit each
uniform float Clock;  // seconds

in vec2 at;

out vec4 fragColor;

const float PI = 3.14159265;

float cloud(vec2 p) { return textureLod(Sampler0, p, 0.0).g; }
float swell(vec2 p) { return textureLod(Sampler0, p, 4.0).g; }
float band(float a, float b, float x) { return clamp((x - a) / (b - a), 0.0, 1.0); }
float hash(float n) { return fract(sin(n * 127.1 + 311.7) * 43758.5453); }

// How far out a point is: 1 on the edge of a thing 1 in half-width, square or round.
float outward(vec2 p) { return Moon.w > 0.5 ? length(p) : max(abs(p.x), abs(p.y)); }

// How deep the valleys are along the moon's edge there, in halves of the sun: hills all round a round one, and on a square
// one steps, as wide as half a pixel of its face.
float valley(vec2 q) {
    float turn = atan(q.y, q.x) / (2.0 * PI);
    if (Moon.w > 0.5) {
        float rough = textureLod(Sampler0, vec2(turn * 5.0, 0.31), 2.5).g * 0.65 + textureLod(Sampler0, vec2(turn * 13.0, 0.77), 2.0).g * 0.35;
        return 0.024 * smoothstep(0.40, 0.72, rough);
    }
    vec2 cell = q / Moon.z * 8.0;
    float along = abs(q.x) > abs(q.y) ? cell.y + 40.0 * sign(q.x) : cell.x + 90.0 * sign(q.y);
    return 0.036 * floor(hash(floor(along)) * 3.0) / 2.0;
}

// The sky behind the moon: what it is all round there.
vec3 behind(vec2 p) {
    vec3 sum = Behind * 0.001;
    float all = 0.001;
    int known = int(Ring + 0.5);
    for (int i = 0; i < 8; i++) {
        // (Nothing in front of the sky there, and a colour that has been taken.)
        if ((known >> i & 1) == 0 || texelFetch(Sampler4, ivec2(i, 0), 0).r < 1.0) continue;
        float a = float(i) * PI / 4.0;
        vec2 to = p - (1.3 + 0.9 * Kind.z) * vec2(cos(a), sin(a));
        float near = 1.0 / (dot(to, to) + 0.25);
        sum += min(texelFetch(Sampler3, ivec2(i, 0), 0).rgb, vec3(4.0)) * near;
        all += near;
    }
    return sum / all;
}

// How far off the sun a point outside it is, and how brightly the ring's glare lies on the moon's face inside it: neither with a
// crease running out from a square one's corners.
float past(vec2 p) { return Moon.w > 0.5 ? max(0.0, length(p) - 1.0) : length(max(abs(p) - 1.0, 0.0)); }
float shone(vec2 q, float fall) {
    if (Moon.w > 0.5) return exp(-max(0.0, Moon.z - length(q)) * fall);
    vec2 in_ = exp(-max(Moon.z - abs(q), 0.0) * fall);
    return in_.x + in_.y - in_.x * in_.y;
}

// Light laid on.
void glow(inout vec3 to, vec3 colour, float e) { to += colour * max(e, 0.0); }

void main() {
    vec2 p = at, m = Moon.xy, q = p - m;
    bool ball = Moon.w > 0.5, pack = Kind.y > 0.5;
    float ember = Kind.z, shows = Stage.x, dark = Stage.y, corona = Stage.z, blaze = Stage.w, t = Clock;
    float d = outward(p), px = fwidth(d) + 1e-5, r = length(p), angle = atan(p.y, p.x), turn = angle / (2.0 * PI);
    // Which way the last of the sun lies from the moon's middle.
    vec2 away = length(m) > 1e-4 ? -normalize(m) : vec2(0.0, 1.0);

    float over = 1.0 - smoothstep(-0.7 * px, 0.7 * px, outward(q) - Moon.z + valley(q));
    // `hot` is kept apart: under a shader pack the sun's own light is many times whiter than white, and the pack makes the
    // glare of it.
    vec3 light = vec3(0.0), hot = vec3(0.0);

    // ---- the sun itself, and the glow round it, as the game draws them: less of both as less of it is left
    if (Kind.x > 0.5 && d < 4.0) {
        vec3 own = texture(Sampler1, p / 8.0 + 0.5).rgb;
        float face = 1.0 - smoothstep(1.0 - 0.7 * px, 1.0 + 0.7 * px, d);
        light += own * (face * (1.0 - over) + (1.0 - face) * shows);
        // What little is left of it burns orange at its ends, as the sun's own edge does.
        light *= mix(vec3(1.0), vec3(1.0, 0.86, 0.62), face * smoothstep(0.35, 0.0, shows));
    }
    // A pack draws its own sun, dimmest at its edge, so the last thin arc of it would hardly show: it is lit here.
    if (pack && ember < 0.5 && shows < 0.999 && d < 1.05) {
        float arc = smoothstep(0.62, 0.97, d) * (1.0 - smoothstep(0.985, 1.015, d));
        glow(hot, vec3(1.0, 0.72, 0.42), arc * 11.0 * smoothstep(0.55, 0.12, shows) * (1.0 - over));
    }
    // Its glare in the air, round what is left of it: over the moon as over the sky.
    if (shows > 0.0 && shows < 0.999) {
        vec2 middle = away * mix(1.0, 0.0, pow(shows, 0.6));
        float near = length(p - middle), low = 1.0 - shows;
        // What is left round a small moon is a ring, and so is its glare.
        if (Moon.z < 0.98) near = mix(near, 0.16 + past(p) - log(max(shone(q, 2.6), 0.02)) / 2.6 * over, smoothstep(0.62, 0.40, shows));
        glow(light, vec3(1.0, 0.86, 0.60), low * (0.34 * exp(-near * 2.6) + 0.10 * exp(-near * 0.9)) * smoothstep(0.0, 0.12, shows + 0.02) * smoothstep(4.8, 2.5, r) * (1.0 - 0.9 * over * Fire));
    }

    // ---- the corona: it stands on the sun, not on the moon, so the moon slides over it
    if (corona > 0.0) {
        // Square near a square sun, rounding as it goes out.
        float far = ball ? r : mix(mix(d, pow(pow(abs(p.x), 4.0) + pow(abs(p.y), 4.0), 0.25), band(1.0, 1.5, d)), r * 0.93, band(1.1, 2.6, d));
        float off = max(0.0, far - 1.0);
        // Its field: long streamers out of its middle, thin plumes standing on its poles, both leaning over as they go out.
        float pole = abs(sin(angle - 0.42)), lean = 0.055 * sin(2.0 * (angle - 0.42)) * (1.0 - exp(-off * 0.9));
        float u = turn - lean + (swell(vec2(turn * 2.0, 0.21)) - 0.5) * 0.05 * off;
        float broad = textureLod(Sampler0, vec2(u * 3.0 + 0.13, 0.43 + t * 0.0008), 3.6).g;
        float mid = textureLod(Sampler0, vec2(u * 8.0 + 0.4, 0.17 + off * 0.006 - t * 0.0010), 2.6).g;
        float hair = textureLod(Sampler0, vec2(u * 21.0, 0.71 + off * 0.004 - t * 0.0014), 1.6).g;
        float stream = smoothstep(0.38, 0.70, broad * 0.72 + mid * 0.28) * mix(1.0, 0.35, pole * pole);
        // The strands blur into one another as they go out, or they read as fur.
        float strand = mix(0.55 + 0.60 * smoothstep(0.30, 0.74, mid * 0.60 + hair * 0.40), 0.50 + 0.65 * smoothstep(0.34, 0.68, mid), band(0.1, 1.4, off));
        float reach = mix(1.75, 0.60, stream);
        float e = 1.30 * exp(-off * 6.0)
                + 0.58 * exp(-off * 2.3) * mix(0.85, 1.10, strand)
                + (0.10 + 0.46 * stream) * exp(-off * reach) * strand
                + 0.09 * pole * exp(-off * 1.9) * smoothstep(0.45, 0.75, hair);
        e *= smoothstep(4.9, 2.2, r);
        vec3 pearl = mix(vec3(1.0, 0.97, 0.93), vec3(0.72, 0.84, 1.0), band(0.0, 1.5, off));
        pearl = mix(pearl, mix(vec3(1.0, 0.80, 0.52), vec3(1.0, 0.45, 0.14), band(0.0, 1.0, off)), ember);
        glow(light, pearl, e * corona * step(0.94, far) * (1.0 - over));

        // The red skin of the sun, and flames standing on it. Seen only where the moon has just left it, or stands clear.
        float skin = exp(-pow(max(0.0, d - 1.0) / 0.030, 2.0)) * step(0.97, d);
        float flame = 0.0;
        for (int i = 0; i < 6; i++) {
            float n = float(i), a = (n + 0.7 * hash(n + 2.0)) * 1.0472, tall = 0.15 + 0.15 * hash(n + 8.0), wide = 0.06 + 0.09 * hash(n + 14.0);
            vec2 out_ = vec2(cos(a), sin(a)), foot = out_, side;
            if (!ball) { foot = out_ / max(abs(out_.x), abs(out_.y)); out_ = abs(foot.x) > abs(foot.y) ? vec2(sign(foot.x), 0.0) : vec2(0.0, sign(foot.y)); }
            side = vec2(-out_.y, out_.x);
            vec2 g = p - foot, h = vec2(dot(g, side), dot(g, out_));
            if (h.y < -0.03 || h.y > tall * 1.6 || abs(h.x) > wide * 2.5) continue;
            float curl = (cloud(vec2(h.y * 0.9 + n * 0.3, t * 0.004 + n * 0.17)) - 0.5) * 0.16 * band(0.0, tall, h.y);
            float arch = length(vec2((h.x - curl) / wide, h.y / tall));
            float grain = 0.45 + 1.1 * cloud(h * 1.6 + vec2(n * 0.37, -t * 0.006));
            flame += (exp(-pow((arch - 0.82) / 0.17, 2.0)) + 0.35 * exp(-arch * arch * 1.6)) * grain * smoothstep(1.55, 0.7, arch);
        }
        flame = min(flame, 1.3) * corona;
        // Red laid over the white of it, or the two add up to white.
        light = mix(light, light * vec3(0.9, 0.34, 0.42), min(1.0, skin * corona + flame) * 0.85 * (1.0 - over));
        glow(light, mix(vec3(1.0, 0.16, 0.27), vec3(1.0, 0.34, 0.08), ember), (0.75 * skin * corona + 0.85 * flame) * (1.0 - over));
    }

    // ---- the last bead of it, and the first: one hard point on the moon's edge, and what the eye makes of it
    if (blaze > 0.0) {
        vec2 edge = ball ? away * Moon.z : away / max(abs(away.x), abs(away.y)) * Moon.z;
        vec2 g = p - m - edge * 0.995;
        float near = length(g), spin = atan(g.y, g.x);
        float rays = 0.5 + 0.5 * smoothstep(0.35, 0.80, textureLod(Sampler0, vec2(spin / (2.0 * PI) * 5.0, 0.55), 2.0).g);
        float e = 0.030 / (near * near + 0.006) + 1.05 * exp(-near * 2.1) * rays + 0.26 * exp(-near * 0.75);
        glow(light, mix(vec3(1.0, 0.93, 0.80), vec3(1.0, 0.78, 0.46), max(ember, band(0.1, 1.4, near) * 0.5)), e * blaze * smoothstep(4.9, 1.8, near));
        glow(hot, vec3(1.0, 0.80, 0.56), 0.10 / (near * near + 0.010) * blaze * smoothstep(1.6, 0.2, near));
    }

    // ---- a ring of fire: all that is left of the sun, all the way round a moon too small for it
    float ring = 0.0, flames = 0.0;
    if (Fire > 0.0) {
        ring = (1.0 - smoothstep(1.0 - 0.7 * px, 1.0 + 0.7 * px, d)) * (1.0 - over) * Fire;
        // White where it is deepest, gold and then red toward its rim, and boiling.
        float boil = textureLod(Sampler0, vec2(turn * 9.0, d * 0.55 - t * 0.012), 1.6).g;
        float edge = band(0.90, 1.0, d + (boil - 0.45) * 0.10);
        vec3 burn = mix(vec3(1.0, 0.95, 0.78), vec3(1.0, 0.56, 0.13), edge) * (1.25 + 0.75 * boil);
        light = mix(light, burn, ring);
        // (No hotter than this: the pack spreads what is over white, and it lay on the moon as brown.)
        hot = mix(hot, mix(vec3(1.0, 0.74, 0.38), vec3(1.0, 0.38, 0.07), edge) * (1.3 + 1.6 * boil), ring * float(pack));
        // Flames running up off its rim: a few long ones, many short, each torn as it goes.
        float off = max(0.0, d - 1.0);
        float broad = textureLod(Sampler0, vec2(turn * 5.0 + 0.2, 0.37 + t * 0.006), 3.0).g;
        float tall = (0.20 + 0.58 * pow(smoothstep(0.30, 0.68, broad), 1.4)) * mix(0.10, 1.0, Fire);
        float curl = (textureLod(Sampler0, vec2(turn * 4.0, off * 0.5 - t * 0.03), 2.6).g - 0.45) * 0.07 * band(0.0, 0.4, off);
        float lick = textureLod(Sampler0, vec2((turn + curl) * 14.0, off * 0.55 - t * 0.055), 1.4).g * 0.62
                + textureLod(Sampler0, vec2((turn + curl) * 31.0, off * 1.10 - t * 0.090), 1.0).g * 0.38;
        float up = off / tall;
        float flame = smoothstep(0.02, 0.42, lick * 1.55 - 0.30 - up * 0.62) * smoothstep(1.25, 0.75, up) * step(0.985, d) * smoothstep(0.0, 0.3, Fire);
        vec3 heat = mix(vec3(1.0, 0.72, 0.26), vec3(1.0, 0.26, 0.04), band(0.05, 0.70, up));
        glow(light, heat, flame * (1.25 - 0.40 * band(0.0, 1.0, up)) * (1.0 - over));
        // Fire hides some of the sky behind it, or it would be pink against the blue.
        flames = flame * 0.75 * (1.0 - over);
        glow(hot, heat, flame * (1.0 - band(0.0, 1.0, up)) * 0.7 * (1.0 - over) * float(pack));
        // Its glare, in the air outside it and, less, over the moon's own face.
        glow(light, vec3(1.0, 0.50, 0.16), (0.42 * exp(-past(p) * 3.4) + 0.20 * exp(-past(p) * 1.0)) * step(1.0, d) * smoothstep(4.8, 2.2, r) * Fire);
        glow(light, vec3(1.0, 0.36, 0.08), mix(0.30, 0.16, float(pack)) * shone(q, 9.0) * over * Fire);
    }

    // ---- the moon: it hides the sun, and the stars once there are any; and by the light of the ground its own face
    float cover = over * smoothstep(0.45, 0.8, dark);
    // Under a pack it hides that pack's sun from the first; as little of that is left, softly the glow the pack lays close round
    // it too, which was a bright rim along the moon's far side; and all that is behind it once the corona shows.
    float close = smoothstep(0.45, 0.20, shows);
    if (pack) cover = max(cover, over * max(1.0 - smoothstep(1.02 + 0.06 * close, 1.08 + 0.24 * close, d), smoothstep(0.0, 0.3, corona)));
    // The flare's wave comes out of the struck sun behind it, and shows its whole outline.
    if (ember > 0.5) cover = max(cover, over * smoothstep(1.0, 0.90, shows));
    // Against a ring of fire the eye takes it for black, and so it is all but black.
    cover = max(cover, over * Fire);
    vec3 sky = Behind;
    if (Ring > 0.5) sky = behind(p);
    // (A pack lays its own glare over it afterwards, and it was brown.)
    sky *= mix(1.0, mix(0.24, 0.03, float(pack)), Fire);
    // Its own face, by the light of the ground.
    float grey = 0.0;
    if (max(dark, ember) > 0.0 && over > 0.0) {
        vec2 f = q / Moon.z;
        if (ball) {
            float mu = sqrt(max(0.0, 1.0 - dot(f, f)));
            vec2 s = f * (1.0 + 0.30 * (1.0 - mu));
            // Its seas, and the bright rims of its craters.
            float seas = smoothstep(0.40, 0.62, swell(s * 0.23 + vec2(0.37, 0.18)) * 0.75 + cloud(s * 0.30 + 0.6) * 0.25);
            grey = (1.0 - 0.55 * seas) * (0.72 + 0.5 * (cloud(s * 0.9 + 0.2) - 0.35)) * (0.55 + 0.45 * mu);
        } else {
            // The way up it has at night, on the other side of the sky.
            vec2 tile = (clamp(-f, -0.999, 0.999) * 4.0 + 16.0) / 32.0 * vec2(0.25, 0.5);
            grey = dot(texture(Sampler2, tile).rgb, vec3(0.33));
        }
    }
    // With the wave all round it, its outline shows from the first: then its face does too, or it is a hole.
    sky *= mix(1.0, 0.74 + 0.28 * grey, ember);
    vec3 ground = sky * cover + vec3(0.105, 0.130, 0.185) * (1.0 + 0.4 * Kind.y) * mix(vec3(1.0), vec3(1.5, 0.95, 0.62), ember) * grey * over * dark * dark;

    float a = max(max(cover, ring), flames);
    vec3 sum;
    if (pack) {
        // The pack takes our colours for light itself, not for a picture of it.
        sum = sky * cover + pow(min(light + (ground - sky * cover), vec3(1.6)), vec3(1.5)) * 1.4 + hot;
        // Iris throws away what covers nothing at all.
        a = max(a, 0.004);
    } else {
        // Bright light goes to white by degrees, not all at once.
        sum = ground + light;
        sum = min(sum, 0.75) + 0.25 * (1.0 - exp(-max(sum - 0.75, 0.0) * 2.5));
        // Broken up by less than a step of colour, so the long faint fades never show rings.
        sum += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    }
    if (a < 0.002 && max(sum.r, max(sum.g, sum.b)) < 0.002) discard;
    fragColor = vec4(max(sum, 0.0) * Kind.w, a * Kind.w) * ColorModulator;
}
