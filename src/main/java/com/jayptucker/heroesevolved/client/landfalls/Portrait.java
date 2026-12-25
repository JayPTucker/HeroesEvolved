package com.jayptucker.heroesevolved.client.landfalls;

import com.jayptucker.heroesevolved.landfalls.Chart;
import org.jetbrains.annotations.Nullable;

/**
 * Somebody photographed from the trees: their own skin on a body of boxes, looked at along a ray for each pixel, with the country they
 * came down in out of focus behind them. No picture of anybody is kept anywhere: it is worked out from the skin they wear.
 */
final class Portrait {
    private Portrait() {}

    /** A skin's pixels: ARGB, {@code k} to each of the 64 across. {@code slim}: arms three wide. */
    record Skin(int w, int h, int[] px, boolean slim) {
        int at(int u, int v) {
            int k = w / 64;
            return px[Math.clamp(v * (long) k + k / 2, 0, h - 1) * w + Math.clamp(u * (long) k + k / 2, 0, w - 1)];
        }
        boolean old() { return h * 2 == w; }
    }

    /** A box of the body: where it hangs from, its corner from there, its size, its place on the skin, and how much larger it is drawn. */
    private record Box(float px, float py, float x, float y, float z, int w, int h, int d, int u, int v, float grow, boolean mirror, int part) {}
    private static final int BODY = 0, HEAD = 1, RIGHT = 2, LEFT = 3;

    /**
     * Into {@code on}, over all of it. {@code seed} chooses how they stand; {@code land} what is behind them. {@code skin} null: nobody
     * can be made out ({@link #falling}).
     */
    static void take(Ink on, Skin skin, Chart.Land land, int seed) {
        float a = Ink.hash(seed, 1, 1), b = Ink.hash(seed, 2, 1), c = Ink.hash(seed, 3, 1), side = a < .5F ? -1 : 1;
        float body = side * (.25F + .6F * b), head = body - side * (.1F + .95F * c), nod = -.2F + .42F * Ink.hash(seed, 4, 1), near = 43 + 9 * Ink.hash(seed, 5, 1);
        boolean night = Ink.hash(seed, 6, 1) < .42F;
        backdrop(on, land, night, seed);
        int arm = skin.slim ? 3 : 4;
        boolean old = skin.old();
        Box[] boxes = {
                new Box(0, 24, -4, -12, -2, 8, 12, 4, 16, 16, 0, false, BODY), old ? null : new Box(0, 24, -4, -12, -2, 8, 12, 4, 16, 32, .28F, false, BODY),
                new Box(-5, 22, 1 - arm, -10, -2, arm, 12, 4, 40, 16, 0, false, RIGHT), old ? null : new Box(-5, 22, 1 - arm, -10, -2, arm, 12, 4, 40, 32, .28F, false, RIGHT),
                old ? new Box(5, 22, -1, -10, -2, arm, 12, 4, 40, 16, 0, true, LEFT) : new Box(5, 22, -1, -10, -2, arm, 12, 4, 32, 48, 0, false, LEFT), old ? null : new Box(5, 22, -1, -10, -2, arm, 12, 4, 48, 48, .28F, false, LEFT),
                new Box(0, 24, -4, 0, -4, 8, 8, 8, 0, 0, 0, false, HEAD), new Box(0, 24, -4, 0, -4, 8, 8, 8, 32, 0, .52F, false, HEAD)};
        float[][] turns = new float[4][];
        turns[BODY] = turn(body, 0);
        turns[HEAD] = turn(head, nod);
        // One in three has a hand up: against the light, or against whoever is taking this.
        float up = Ink.hash(seed, 7, 1), other = .5F * (Ink.hash(seed, 8, 1) - .5F);
        turns[RIGHT] = turn(body, up < .18F ? -1.15F - 2 * up : other);
        turns[LEFT] = turn(body, up > .82F ? -1.15F - 2 * (up - .82F) : -other);
        float aimX = side * -1.2F, aimY = 24.2F + 1.4F * Ink.hash(seed, 9, 1), lens = on.h * 2.05F;
        float cosB = (float) Math.cos(body), sinB = (float) Math.sin(body);
        for (int y = 0; y < on.h; y++) for (int x = 0; x < on.w; x++) {
            // The camera is in front of them (+z), a little below the eyes, looking back along -z.
            float dx = (x + .5F - on.w / 2F) / lens, dy = -(y + .5F - on.h / 2F) / lens;
            float best = Float.MAX_VALUE;
            int found = 0;
            for (Box box : boxes) {
                if (box == null) continue;
                float[] m = turns[box.part];
                // Where it hangs, turned with the body; then the ray in the box's own frame.
                float hx = box.px * cosB, hz = -box.px * sinB;
                float ox = aimX - hx, oy = aimY - box.py, oz = near - hz;
                float lx = m[0] * ox + m[3] * oy + m[6] * oz, ly = m[1] * ox + m[4] * oy + m[7] * oz, lz = m[2] * ox + m[5] * oy + m[8] * oz;
                float rx = m[0] * dx + m[3] * dy - m[6], ry = m[1] * dx + m[4] * dy - m[7], rz = m[2] * dx + m[5] * dy - m[8];
                float x0 = box.x - box.grow, x1 = box.x + box.w + box.grow, y0 = box.y - box.grow, y1 = box.y + box.h + box.grow, z0 = box.z - box.grow, z1 = box.z + box.d + box.grow;
                float tx0 = (x0 - lx) / rx, tx1 = (x1 - lx) / rx, ty0 = (y0 - ly) / ry, ty1 = (y1 - ly) / ry, tz0 = (z0 - lz) / rz, tz1 = (z1 - lz) / rz;
                float in = Math.max(Math.max(Math.min(tx0, tx1), Math.min(ty0, ty1)), Math.min(tz0, tz1)), out = Math.min(Math.min(Math.max(tx0, tx1), Math.max(ty0, ty1)), Math.max(tz0, tz1));
                if (in > out) continue;
                // An outer layer has holes: through one of them the far side of it is seen.
                for (int pass = 0; pass < (box.grow > 0 ? 2 : 1); pass++) {
                    float t = pass == 0 ? in : out;
                    if (t <= 0 || t >= best) continue;
                    float bx = (lx + rx * t - x0) / (x1 - x0), by = (y1 - ly - ry * t) / (y1 - y0), bz = (lz + rz * t - z0) / (z1 - z0);
                    int face;
                    float ex = Math.min(bx, 1 - bx), ey = Math.min(by, 1 - by), ez = Math.min(bz, 1 - bz);
                    if (ex * box.w <= ey * box.h && ex * box.w <= ez * box.d) face = bx < .5F ? 0 : 1; else if (ez * box.d <= ey * box.h) face = bz < .5F ? 2 : 3; else face = by < .5F ? 4 : 5;
                    if (box.mirror) bx = 1 - bx;
                    if (box.mirror && face < 2) face = 1 - face;
                    int u = 0, v = 0;
                    int iw = Math.clamp((int) (bx * box.w), 0, box.w - 1), ih = Math.clamp((int) (by * box.h), 0, box.h - 1), id = Math.clamp((int) (bz * box.d), 0, box.d - 1);
                    switch (face) {
                        case 0 -> { u = id; v = box.d + ih; }
                        case 1 -> { u = box.d + box.w + (box.d - 1 - id); v = box.d + ih; }
                        case 2 -> { u = 2 * box.d + box.w + (box.w - 1 - iw); v = box.d + ih; }
                        case 3 -> { u = box.d + iw; v = box.d + ih; }
                        case 4 -> { u = box.d + iw; v = id; }
                        default -> { u = box.d + box.w + iw; v = id; }
                    }
                    int color = skin.at(box.u + u, box.v + v);
                    if (box.grow > 0 && (color >>> 24) < 128) continue;
                    float nx = face == 0 ? -1 : face == 1 ? 1 : 0, ny = face == 4 ? 1 : face == 5 ? -1 : 0, nz = face == 2 ? -1 : face == 3 ? 1 : 0;
                    float wx = m[0] * nx + m[1] * ny + m[2] * nz, wy = m[3] * nx + m[4] * ny + m[5] * nz, wz = m[6] * nx + m[7] * ny + m[8] * nz;
                    if (pass == 1) { wx = -wx; wy = -wy; wz = -wz; }
                    // By day the sky and a low sun off to one side; by night only the flash.
                    float lit = night ? .34F + .78F * Math.max(0, wz) : .56F + .34F * Math.max(0, wy) + .3F * Math.max(0, wx * -side * .75F + wz * .62F);
                    best = t;
                    found = Ink.times(color | 0xFF000000, lit);
                    break;
                }
            }
            if (found != 0) on.px[y * on.w + x] = found;
        }
        develop(on, night, seed);
    }

    /** Somebody a very long way up, too far off and too fast for the camera: only that there is somebody. */
    static void falling(Ink on, int seed) {
        for (int y = 0; y < on.h; y++) for (int x = 0; x < on.w; x++) {
            float k = Ink.cloud(x * .7F + y * .35F, y, on.h * .5F, 71);
            on.px[y * on.w + x] = Ink.mix(0xFF8F9AA6, 0xFFD9D6CB, Math.clamp(k * 1.5F - .3F, 0F, 1F));
        }
        // Head first, arms back, and dragged across the picture along the way they are going.
        float[][] bones = {{0, -13, 0, 9, 9}, {0, 6, -7, 25, 5}, {0, 6, 5, 27, 5}, {-1, -8, -15, 6, 4}, {1, -8, 14, 9, 4}, {0, -21, 0, -20, 10}};
        float cx = on.w * .52F, cy = on.h * .5F, s = on.h / 118F, cos = (float) Math.cos(2.5), sin = (float) Math.sin(2.5);
        int smear = 26;
        for (int i = smear; i >= 0; i--) {
            float back = i * 1.9F * s, k = i == 0 ? .5F : .12F * (1 - i / (float) smear);
            for (float[] b : bones)
                on.line(cx + (b[0] * cos - b[1] * sin) * s - back * .55F, cy + (b[0] * sin + b[1] * cos) * s - back, cx + (b[2] * cos - b[3] * sin) * s - back * .55F, cy + (b[2] * sin + b[3] * cos) * s - back,
                        b[4] * s * (1 + i * .02F), 0xFF2B2830, k);
        }
        develop(on, false, seed);
    }

    /** The turn of a part: round (yaw), then a nod. Columns are the part's own axes in the picture's. */
    private static float[] turn(float yaw, float nod) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cx = (float) Math.cos(nod), sx = (float) Math.sin(nod);
        return new float[]{cy, sy * sx, sy * cx, 0, cx, -sx, -sy, cy * sx, cy * cx};
    }

    /** The country behind them, soft: sky, a line of what grows there, ground. */
    private static void backdrop(Ink on, Chart.Land land, boolean night, int seed) {
        int sky = 0xFF9DB1B8, low = 0xFFD8CFB4, ground, wood;
        switch (land) {
            case WOOD, MARSH -> { ground = 0xFF5E6B3C; wood = 0xFF37462B; }
            case DRY -> { ground = 0xFFC19A5B; wood = 0xFF9A6C3C; low = 0xFFE8CFA0; }
            case SNOW -> { ground = 0xFFDDE2E4; wood = 0xFF5C6B6C; low = 0xFFE6E6E0; }
            case HIGH -> { ground = 0xFF7B7A6D; wood = 0xFF5B5C5C; }
            case DEEP, SEA, SHORE -> { ground = 0xFFB7A578; wood = 0xFF55707A; }
            default -> { ground = 0xFF8C9550; wood = 0xFF56663A; }
        }
        float line = on.h * (.5F + .1F * Ink.hash(seed, 21, 1));
        for (int x = 0; x < on.w; x++) {
            float trees = line - on.h * (land == Chart.Land.DRY || land == Chart.Land.SEA || land == Chart.Land.SHORE ? .05F : land == Chart.Land.HIGH ? .34F : .2F)
                    * (.35F + Ink.cloud(x + seed % 997, 0, on.w * .3F, 9));
            for (int y = 0; y < on.h; y++) {
                int c = y < trees ? Ink.mix(sky, low, Math.clamp(y / trees, 0F, 1F)) : y < line ? Ink.mix(wood, low, .18F) : Ink.mix(ground, wood, .35F * Ink.cloud(x, y * 2, on.w * .25F, 13));
                // Nothing behind them is sharp.
                if (Math.abs(y - trees) < 5) c = Ink.mix(Ink.mix(sky, low, 1), Ink.mix(wood, low, .18F), Math.clamp((y - trees + 5) / 10, 0F, 1F));
                if (Math.abs(y - line) < 4) c = Ink.mix(Ink.mix(wood, low, .18F), ground, Math.clamp((y - line + 4) / 8, 0F, 1F));
                if (night) c = Ink.mix(Ink.times(c, .2F), 0xFF141B28, .55F);
                on.px[y * on.w + x] = c;
            }
        }
    }

    /** What the camera and the years did to it: warm, faded in the dark parts, darker at the corners, and with a grain. */
    private static void develop(Ink on, boolean night, int seed) {
        for (int y = 0; y < on.h; y++) for (int x = 0; x < on.w; x++) {
            int c = on.px[y * on.w + x];
            float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, b = (c & 255) / 255F, grey = r * .3F + g * .59F + b * .11F;
            float dx = x / (float) on.w - .5F, dy = y / (float) on.h - .5F, edge = 1 - (night ? 1.25F : .85F) * (dx * dx + dy * dy), grain = (Ink.hash(x / 2, y / 2, seed & 63) - .5F) * .07F;
            r = (.07F + .93F * (r * .8F + grey * .2F) * 1.04F) * edge + grain;
            g = (.06F + .92F * (g * .8F + grey * .2F)) * edge + grain;
            b = (.065F + .84F * (b * .8F + grey * .2F)) * edge + grain;
            on.px[y * on.w + x] = Ink.rgb((int) (r * 255), (int) (g * 255), (int) (b * 255));
        }
    }

    /** A plain figure for whoever's skin can't be read yet. */
    static Skin plain() {
        int[] px = new int[64 * 64];
        for (int i = 0; i < px.length; i++) px[i] = (i & 63) < 32 || i / 64 >= 16 ? 0xFF6C6A72 : 0;
        return new Skin(64, 64, px, false);
    }
    static @Nullable Skin of(int w, int h, int[] px, boolean slim) { return w < 64 || w % 64 != 0 || h != w && h * 2 != w || px.length != w * h ? null : new Skin(w, h, px, slim); }
}
