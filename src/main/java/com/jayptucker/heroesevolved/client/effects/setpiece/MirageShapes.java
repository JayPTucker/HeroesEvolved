package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * Mirage's shapes. Everything it draws keeps six rules, so it reads as one power (docs/mirage.md):
 *
 * <ol>
 *   <li><b>Sand is a lie nobody believes yet, rose is belief, dawn (pale lilac) is the nothing underneath.</b> The truth has no
 *       colour of its own: only its shadow.</li>
 *   <li><b>A lie is cut in level slices</b> ({@link #cut}, {@link LieModel}), as hot air cuts up a far-off picture. They slide in to
 *       make it, stop sliding from the feet up as it is believed, and slide apart when it is found out.</li>
 *   <li><b>Every lie stands in a pool of pale sky</b> ({@link #pool}), with itself upside down in it. Only its own side sees that.</li>
 *   <li><b>A lie casts no shadow.</b> When it comes true its shadow lands first ({@link #shadow}), then the blow.</li>
 *   <li><b>The hands point the wrong way,</b> and the thing itself happens on the other side.</li>
 *   <li><b>Nobody is ever shown twice.</b> A lie is an animal, a place, a giant or a blow, never another of a person.</li>
 * </ol>
 */
final class MirageShapes {
    static final float[] SAND = {.95F, .68F, .33F}, SAND_D = {.46F, .27F, .1F}, ROSE = {.93F, .3F, .44F}, ROSE_D = {.44F, .08F, .17F}, DAWN = {.8F, .76F, .95F}, DAWN_D = {.44F, .4F, .6F},
            WHITE = {1, .97F, 1}, WARM = {1, .88F, .74F}, DARK = {.01F, .01F, .02F}, DIRT = rgb(0x7A573A);
    /** How high one slice is on something the size of a wolf or a man. */
    static final double SLICE = .155;

    private MirageShapes() {}

    // ---- Small sums

    /** Hot air: which way a slice is pushed, -1 to 1. */
    static float waver(float i, float t) { return .62F * Mth.sin(t * .21F + i * .95F) + .38F * Mth.sin(t * .13F - i * 1.7F); }
    static float bump(float t, float a, float b, float c, float d) { return smooth(a, b, t) * (1 - smooth(c, d, t)); }
    static float[] said(float b) { return mix(SAND, ROSE, unit(b)); }
    static float[] saidDark(float b) { return mix(SAND_D, ROSE_D, unit(b)); }
    /** Level, and square across the view: the way slices slide. */
    static Vec3 side(Canvas c, Vec3 at) {
        double x = c.cx - at.x, z = c.cz - at.z, l = Math.hypot(x, z);
        return l < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-z / l, 0, x / l);
    }
    /** The way a yaw looks, level. */
    static Vec3 ahead(float yaw) { return Vec3.directionFromRotation(0, yaw); }
    static Vec3 right(Vec3 ahead) { return new Vec3(-ahead.z, 0, ahead.x); }

    // ---- Boxes, so that anything made of them can be a lie

    /** One box: its middle, its half sizes, how it is turned (three rows of three, or null for square on) and its colour. */
    record Box(double x, double y, double z, double hx, double hy, double hz, double[] m, float[] col) {
        Box moved(Vec3 d) { return new Box(x + d.x, y + d.y, z + d.z, hx, hy, hz, m, col); }
    }
    /** Where a point of it is drawn, if not where it is: written over in place. */
    interface Map { void at(double[] p); }

    static double[] rotX(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{1, 0, 0, 0, c, -s, 0, s, c}; }
    static double[] rotY(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{c, 0, s, 0, 1, 0, -s, 0, c}; }
    static double[] rotZ(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{c, -s, 0, s, c, 0, 0, 0, 1}; }
    static final double[] SQUARE = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    static double[] mm(double[] a, double[] b) {
        double[] o = new double[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) o[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
        return o;
    }
    static Vec3 mv(double[] m, double x, double y, double z) { return new Vec3(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z); }
    static Vec3 mv(double[] m, Vec3 v) { return mv(m, v.x, v.y, v.z); }
    /** Turns x to lie along {@code d}. */
    static double[] along(Vec3 d) {
        Vec3 n = norm(d), z = (Math.abs(n.y) > .95 ? new Vec3(0, 0, 1) : n.cross(UP).normalize()), y = z.cross(n).normalize();
        return new double[]{n.x, y.x, z.x, n.y, y.y, z.y, n.z, y.z, z.z};
    }

    // ---- How slices stand

    /** One slice: whether it is there, how far it has slid, its colour's share of it, how solid it is, how bright its cut edges and it are. */
    static final class Cut {
        boolean there;
        double x, y, z;
        float share, alpha, cap, glow;
        float[] tint = SAND;
    }

    /** A lie's stance, for {@link #stand}. {@code made}: ticks since it was told, or -1 once it has long been there; {@code gone}: since it was found out, or -1. */
    static final class Stand {
        double high, slice = SLICE, amp = .12, climb = 7, slide = 6, spread = 1, part = 1;
        float made = -1, belief, gone = -1, back = -1, truth = -1, alpha = 1;
        boolean theirs;
        Vec3 side = new Vec3(1, 0, 0), from;
        int count() { return Math.max(1, (int) Math.round(high / slice)); }
    }

    /**
     * How each of its slices stands now (rule 2): sliding in from both sides, or out of {@code from}; still up to where it is
     * believed and wavering above that; rose running up it as it comes true; and sliding apart into the pool once found out.
     */
    static Cut[] stand(Stand o, float t) {
        int n = o.count();
        Cut[] out = new Cut[n];
        float b = o.truth >= 0 ? 1 : unit(o.belief);
        float[] base = said(b), now = o.gone >= 0 ? mix(base, SAND, smooth(0, 5, o.gone)) : base;
        for (int i = 0; i < n; i++) {
            Cut s = out[i] = new Cut();
            float u = (i + .5F) / n, open = 0;
            s.there = true; s.tint = now; s.alpha = o.alpha;
            float made = o.back >= 0 ? 15 - o.back * 1.3F : o.made;
            if (o.made >= 0 || o.back >= 0) {
                float m = unit((float) ((made - (o.theirs ? 0 : u * o.climb)) / o.slide));
                if (m <= 0) { s.there = false; continue; }
                open = 1 - easeOut(m);
                Vec3 d = o.from != null ? o.from.scale(open) : o.side.scale((i % 2 == 0 ? -1 : 1) * open * o.spread);
                s.x += d.x; s.y += d.y; s.z += d.z;
            }
            float w = b >= 1 || o.theirs ? 0 : smooth(b - .1F, b + .03F, u), shake = (float) o.amp * w;
            if (w > 0) { double d = o.amp * w * waver(i, t); s.x += o.side.x * d; s.z += o.side.z * d; }
            if (o.gone >= 0) {
                float h = hash(17, i);
                double d = Math.max(0, o.gone - 2 - u * 3), y = u * o.high, drop = Math.min(y, .014 * o.high * d * d), apart = easeOut(o.gone / 9) * (.35 + .75 * h) * o.part;
                if (drop >= y - .02 && o.gone > 5) { s.there = false; continue; }
                double k = (i % 2 == 0 ? -1 : 1) * apart;
                s.x += o.side.x * k; s.z += o.side.z * k; s.y -= drop;
                shake = 1;
            }
            s.share = o.theirs && o.gone < 0 ? .3F * open : .1F * w + .22F * open;
            if (o.gone >= 0) s.share = Math.max(s.share, .3F * smooth(0, 6, o.gone));
            s.cap = (shake > .01F || open > .02F) && (!o.theirs || o.gone >= 0) ? .5F : 0;
            // The line belief has climbed to; and, once the word is said, rose running up it and out.
            if (!o.theirs && o.truth < 0 && o.gone < 0 && b > .02F && b < 1) { float e = (u - b) / .06F; s.glow = .55F * (float) Math.exp(-e * e); }
            if (o.truth >= 0 && o.truth < 12) { float e = (u * 9 - o.truth * 1.6F + 1) / 1.6F; s.glow = .6F * (float) Math.exp(-e * e) + .14F * fade(o.truth, 12, 1, 8); }
        }
        return out;
    }

    private static final int[][] FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final double[][] K = new double[8][3];
    private static final double[] POLY = new double[36], CLIP = new double[36], SECTION = new double[36];

    private static void corners(Box b, Map map) {
        double[] m = b.m == null ? SQUARE : b.m;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) != 0 ? b.hx : -b.hx, y = (i & 2) != 0 ? b.hy : -b.hy, z = (i & 4) != 0 ? b.hz : -b.hz;
            K[i][0] = b.x + m[0] * x + m[1] * y + m[2] * z; K[i][1] = b.y + m[3] * x + m[4] * y + m[5] * z; K[i][2] = b.z + m[6] * x + m[7] * y + m[8] * z;
            if (map != null) map.at(K[i]);
        }
    }
    /** Keeps the part of a polygon above ({@code keep} 1) or below (-1) a height. */
    private static int clipY(double[] in, int n, double y, int keep, double[] out) {
        int m = 0;
        for (int i = 0; i < n; i++) {
            int a = i * 3, b = (i + 1) % n * 3;
            double da = keep * (in[a + 1] - y), db = keep * (in[b + 1] - y);
            if (da >= 0) { out[m * 3] = in[a]; out[m * 3 + 1] = in[a + 1]; out[m++ * 3 + 2] = in[a + 2]; }
            if (da >= 0 != db >= 0) { double k = da / (da - db); for (int q = 0; q < 3; q++) out[m * 3 + q] = in[a + q] + (in[b + q] - in[a + q]) * k; m++; }
        }
        return m;
    }
    private static final int[][] EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
    /** The level cross-section of the box in {@link #K} at a height: what shows where two slices have parted. */
    private static int section(double y) {
        int n = 0;
        double mx = 0, mz = 0;
        for (int[] e : EDGES) {
            double[] a = K[e[0]], b = K[e[1]];
            if (a[1] < y == b[1] < y) continue;
            double k = (y - a[1]) / (b[1] - a[1]);
            SECTION[n * 3] = a[0] + (b[0] - a[0]) * k; SECTION[n * 3 + 1] = y; SECTION[n * 3 + 2] = a[2] + (b[2] - a[2]) * k;
            mx += SECTION[n * 3]; mz += SECTION[n++ * 3 + 2];
        }
        around(SECTION, n, mx / Math.max(1, n), mz / Math.max(1, n));
        return n;
    }
    /** Puts the points of a level polygon in order round its middle. */
    static void around(double[] p, int n, double mx, double mz) {
        for (int i = 1; i < n; i++) for (int j = i; j > 0 && Math.atan2(p[j * 3 + 2] - mz, p[j * 3] - mx) < Math.atan2(p[j * 3 - 1] - mz, p[j * 3 - 3] - mx); j--)
            for (int q = 0; q < 3; q++) { double s = p[j * 3 + q]; p[j * 3 + q] = p[j * 3 - 3 + q]; p[j * 3 - 3 + q] = s; }
    }
    private static void fan(Canvas c, double[] p, int n, Cut s, float[] col, float a) {
        for (int j = 1; j + 1 < n; j++) for (int q : new int[]{0, j, j + 1}) c.v(p[q * 3] + s.x, p[q * 3 + 1] + s.y, p[q * 3 + 2] + s.z, col, a);
    }

    /**
     * Draws boxes cut into level slices {@code high} each from {@code y0} up, each as {@code how} says (the last of them for
     * everything above). Opaque in the solid pass unless {@code glass}, which is see-through and drawn in the soft one.
     * {@code light}: how light it is there.
     */
    static void cut(Canvas c, List<Box> boxes, double y0, double high, Cut[] how, float light, boolean glass, Map map) { cut(c, boxes, y0, high, how, light, glass, map, true); }
    /** Only its cut edges and what glows on it, for something whose faces are drawn some other way ({@link LieSkin}). */
    static void edges(Canvas c, List<Box> boxes, double y0, double high, Cut[] how, float light) {
        if (c.soft()) return;
        if (c.glow()) boxes = boxes.stream().map(b -> new Box(b.x, b.y, b.z, b.hx + .008, b.hy + .008, b.hz + .008, b.m, b.col)).toList();
        cut(c, boxes, y0, high, how, light, false, null, false);
    }
    private static void cut(Canvas c, List<Box> boxes, double y0, double high, Cut[] how, float light, boolean glass, Map map, boolean faces) {
        boolean solid = c.solid(), mirror = map instanceof Mirror;
        if (solid && glass) return;
        for (Box b : boxes) {
            corners(b, map);
            double lo = 1e9, hi = -1e9;
            for (double[] p : K) { lo = Math.min(lo, p[1]); hi = Math.max(hi, p[1]); }
            int i0 = Mth.floor((lo - y0) / high + 1e-4), i1 = Math.max(i0, Mth.floor((hi - y0) / high - 1e-4));
            if (i0 >= how.length || i1 < 0) { i0 = Math.min(i0, how.length - 1); i1 = Math.max(i1, 0); if (i0 < 0) i0 = 0; if (i0 > i1) i1 = i0; }
            for (int i = i0; i <= i1; i++) {
                Cut s = how[Math.clamp(i, 0, how.length - 1)];
                if (!s.there || (solid ? false : (c.soft() ? (glass ? s.alpha : 0) : Math.max(s.glow, glass ? 0 : .06F * s.share)) <= .004F && s.cap <= 0)) continue;
                double a0 = y0 + i * high, a1 = a0 + high;
                if (solid && faces || c.soft() && glass || c.glow() && (s.glow > .004F || !glass && s.share > 0)) for (int[] f : FACES) {
                    double[] p0 = K[f[0]], p1 = K[f[1]], p3 = K[f[3]];
                    double ux = p1[0] - p0[0], uy = p1[1] - p0[1], uz = p1[2] - p0[2], vx = p3[0] - p0[0], vy = p3[1] - p0[1], vz = p3[2] - p0[2];
                    double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (l < 1e-12) continue;
                    if (mirror) l = -l;
                    nx /= l; ny /= l; nz /= l;
                    // What faces away is never seen, in a body that is whole.
                    if (nx * (c.cx - p0[0] - s.x) + ny * (c.cy - p0[1] - s.y) + nz * (c.cz - p0[2] - s.z) <= 0 && (!solid || s.cap <= 0)) continue;
                    int n = 4;
                    for (int q = 0; q < 4; q++) System.arraycopy(K[f[q]], 0, POLY, q * 3, 3);
                    double[] poly = POLY;
                    if (i > i0) { n = clipY(poly, n, a0, 1, CLIP); poly = CLIP; }
                    if (i < i1) { double[] into = poly == POLY ? CLIP : OTHER; n = clipY(poly, n, a1, -1, into); poly = into; }
                    if (n < 3) continue;
                    if (solid || c.soft()) {
                        float[] lit = c.lit((float) nx, (float) ny, (float) nz, b.col, LIT);
                        for (int q = 0; q < 3; q++) lit[q] = Math.min(1, Mth.lerp(s.share, lit[q] * light, s.tint[q] * Math.max(light, .5F)));
                        fan(c, poly, n, s, lit, solid ? 1 : s.alpha);
                    } else fan(c, poly, n, s, s.glow > .004F ? ROSE : s.tint, Math.max(s.glow, .06F * s.share));
                }
                // Something see-through shows every one of its cut edges at once, so there they are colour more than light.
                if (s.cap > 0 && (glass || !c.soft())) {
                    float a = solid ? 1 : !glass ? s.cap : c.soft() ? s.cap * .62F : s.cap * .1F;
                    if (i > i0) { int n = section(a0); fan(c, SECTION, n, s, s.tint, a); }
                    if (i < i1) { int n = section(a1 - 1e-4); fan(c, SECTION, n, s, s.tint, a); }
                }
            }
        }
    }
    private static final double[] OTHER = new double[36];
    private static final float[] LIT = new float[3];
    /** A way of moving points that turns what it moves inside out. */
    interface Mirror extends Map {}

    /** One slice for everything: a thing drawn whole, as it is. */
    static final Cut[] WHOLE = whole(0);
    private static Cut[] whole(float share) { Cut s = new Cut(); s.there = true; s.alpha = 1; s.share = share; return new Cut[]{s}; }
    /** Boxes as they are: a real thing. */
    static void real(Canvas c, List<Box> boxes, float light) { if (c.solid()) cut(c, boxes, -1e4, 1e5, WHOLE, light, false, null); }

    // ---- Light, shadow and the pool

    /** Rule 4: what real things have and lies don't. */
    static void shadow(Canvas c, Vec3 at, double r, float a) {
        if (!c.soft() || a <= .01F) return;
        Vec3 p = at.add(0, .03, 0);
        c.disc(p, UP, (float) r * .72F, DARK, .5F * a, .42F * a);
        c.ring(p, (float) (r * .86), (float) (r * .28), DARK, .3F * a);
    }

    /** A soft bright place, and what it lights of the ground under it. */
    static void flash(Canvas c, Vec3 at, double r, float[] col, float a) { if (c.glow() && a > .003F) c.glow(at, (float) r, col, a); }

    private static final double[][] RIM = new double[45][2];
    /**
     * Rule 3: a patch of pale sky lying on the ground, as on a hot road. Its edge is uneven and never still, and goes from sand to
     * rose as what stands in it is believed. {@code wide} across the way {@code lay} looks, {@code deep} along it.
     */
    static void pool(Canvas c, Vec3 at, double wide, double deep, float a, float t, float b, float lay) {
        if (c.solid() || a <= .004F || wide <= .02) return;
        boolean soft = c.soft(), day = c.daylight > .7F;
        int n = at.distanceToSqr(c.camera()) > 30 * 30 ? 20 : 44;
        float[] rim = said(b), rimD = saidDark(b);
        float[] k = soft ? new float[]{0, .55F, .8F, .92F, 1.04F} : new float[]{0, .6F, .86F, 1.08F};
        float[] al = soft ? new float[]{.86F, .8F, .62F, .42F, 0} : new float[]{day ? .1F : .2F, day ? .08F : .16F, day ? .2F : .26F, 0};
        float[][] col = soft ? new float[][]{DAWN, DAWN, mix(DAWN_D, rimD, .25F), mix(rimD, rim, .45F), rimD} : new float[][]{DAWN, DAWN, rim, rim};
        Vec3 f = ahead(lay), s = right(f);
        double cos = f.x, sin = f.z;
        for (int j = 0; j <= n; j++) {
            float th = j % n / (float) n * Mth.TWO_PI;
            RIM[j][0] = th; RIM[j][1] = .05 * Mth.sin(th * 5 + t * .09F) + .04 * Mth.sin(th * 3 - t * .13F);
        }
        double y = at.y + (soft ? .028 : .03);
        for (int q = 0; q + 1 < k.length; q++) for (int j = 0; j < n; j++) {
            for (int[] v : QUAD) {
                float kk = k[q + v[1]];
                double w = 1 + RIM[j + v[0]][1] * kk, along = Math.cos(RIM[j + v[0]][0]) * deep * kk * w, over = Math.sin(RIM[j + v[0]][0]) * wide * kk * w;
                c.v(at.x + f.x * along + s.x * over, y, at.z + f.z * along + s.z * over, col[q + v[1]], al[q + v[1]] * a);
            }
        }
        // Level ripples of light lying across it, the way the eye sees water far off.
        Vec3 across = side(c, at), up = new Vec3(across.z, 0, -across.x);
        double least = Math.min(wide, deep);
        for (int i = 0; i < 4; i++) {
            double v = (i / 4.0 + t * .006) % 1 * 2 - 1, half = Math.sqrt(Math.max(0, 1 - v * v)) * .72;
            float bright = a * (soft ? .34F : .16F) * (float) (1 - v * v);
            double w = .05 * Math.min(least, 2.4);
            Vec3 m = at.add(up.scale(v * least * .8)).add(0, .034, 0), d = across.scale(half * least);
            double bend = .02 * Math.sin(t * .2 + i);
            c.ribbon(new Vec3[]{m.subtract(d).add(up.scale(-bend)), m, m.add(d).add(up.scale(bend))}, new float[]{.01F, (float) w * 2, .01F}, soft ? WHITE : DAWN, new float[]{0, bright, 0});
        }
    }
    private static final int[][] QUAD = {{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}};

    private static final double[][] LAID = new double[8][3];
    /** The lie upside down in its pool: every face laid on the ground where the eye would see it in still water, fading at the rim. */
    static void reflect(Canvas c, List<Box> boxes, Vec3 at, double wide, double deep, float lay, float a, float t, float light, Map map) {
        if (!c.soft() || a <= .01F) return;
        double g = at.y + .036, h = c.cy - g;
        if (h < .3 || at.distanceToSqr(c.camera()) > 40 * 40) return;
        Vec3 f = ahead(lay), s = right(f);
        List<Box> far = new ArrayList<>(boxes);
        far.sort((p, q) -> Double.compare(away(c, q), away(c, p)));
        float[] show = new float[8];
        for (Box b : far) {
            corners(b, map);
            for (int i = 0; i < 8; i++) {
                double up = Math.max(0, K[i][1] - at.y), k = h / (h + up);
                LAID[i][0] = c.cx + (K[i][0] - c.cx) * k + .05 * Math.sin(up * 5 + t * .22) * Math.min(1, up); LAID[i][1] = g; LAID[i][2] = c.cz + (K[i][2] - c.cz) * k;
                double x = LAID[i][0] - at.x, z = LAID[i][2] - at.z;
                show[i] = a * .74F * (1 - smooth(.55F, .98F, (float) Math.hypot((x * f.x + z * f.z) / deep, (x * s.x + z * s.z) / wide)));
            }
            for (int[] q : FACES) {
                if (Math.max(Math.max(show[q[0]], show[q[1]]), Math.max(show[q[2]], show[q[3]])) < .01F) continue;
                double[] p0 = K[q[0]], p1 = K[q[1]], p3 = K[q[3]];
                Vec3 n = new Vec3(p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]).cross(new Vec3(p3[0] - p0[0], p3[1] - p0[1], p3[2] - p0[2])).normalize();
                if (n.x * (c.cx - p0[0]) + n.y * (2 * at.y - c.cy - p0[1]) + n.z * (c.cz - p0[2]) <= 0) continue;
                float[] lit = c.lit((float) n.x, (float) Math.abs(n.y), (float) n.z, b.col, LIT);
                for (int i = 0; i < 3; i++) lit[i] = Mth.lerp(.2F, Math.min(1, lit[i] * 1.15F * light), DAWN[i]);
                for (int i : new int[]{0, 1, 2, 0, 2, 3}) c.v(LAID[q[i]][0], LAID[q[i]][1], LAID[q[i]][2], lit, show[q[i]]);
            }
        }
    }
    private static double away(Canvas c, Box b) { double x = b.x - c.cx, y = b.y - c.cy, z = b.z - c.cz; return x * x + y * y + z * z; }

    // ---- Hot air, and belief

    /** Level sheets of hot air rising off a spot: broad, faint and never still. */
    static void heat(Canvas c, Vec3 at, double wide, double high, float a, float t, float[] col, int n) {
        if (c.solid() || a <= .004F) return;
        Vec3 side = side(c, at);
        for (int i = 0; i < n; i++) {
            float u = (i / (float) n + t * .012F) % 1, al = a * Mth.sin(Mth.PI * u) * (c.soft() ? .5F : .32F), th = (float) (.05 + .05 * wide * (.6 + .4 * hash(5, i))) * 2;
            double w = wide * (1 - .35 * u);
            Vec3[] p = new Vec3[9]; float[] wd = new float[9], ap = new float[9];
            for (int j = 0; j < 9; j++) {
                double x = j / 4.0 - 1;
                p[j] = at.add(side.scale(x * w + .12 * waver(i, t))).add(0, high * u + .05 * Math.sin(x * 4 + t * .18 + i), 0);
                wd[j] = th; ap[j] = (float) (al * (1 - x * x));
            }
            c.ribbon(p, wd, c.soft() ? mix(col, WHITE, .2F) : col, ap);
        }
    }

    private static final float[] LENS = {0, .72F, 1, .72F, 0}, LENS_LIT = {0, .95F, 1, .95F, 0};
    /** A thin flat lens between {@code m - s} and {@code m + s}, sharp at both ends: a slice seen edge on. Dark enough in the soft pass to be seen at noon. */
    static void lens(Canvas c, Vec3 m, Vec3 s, double thick, float[] col, float a) {
        if (c.solid() || a <= .004F) return;
        boolean soft = c.soft();
        float[] w = new float[5], al = new float[5];
        for (int i = 0; i < 5; i++) { w[i] = (float) thick * 1.15F * LENS[i] + .004F; al[i] = (soft ? 1 : .42F) * a * LENS_LIT[i]; }
        c.ribbon(new Vec3[]{m.subtract(s), m.subtract(s.scale(.55)), m, m.add(s.scale(.55)), m.add(s)}, w, soft ? new float[]{col[0] * .86F, col[1] * .84F, col[2] * .84F} : col, al);
    }
    /** One level slit of light, always lying flat across the view: how a lie on its way, or a look, is drawn. */
    static void slit(Canvas c, Vec3 at, double wide, double thick, float[] col, float a) {
        if (c.solid() || a <= .004F) return;
        lens(c, at, side(c, at).scale(wide * 1.45), thick, col, a);
    }

    /** Belief leaving a lie as it lands: flat level plates of rose thrown out along {@code dir}, each at its own height, turning to sand. */
    static void land(Canvas c, Vec3 at, Vec3 dir, float e, float size, int seed) {
        if (e < 0 || e > 18) return;
        Vec3 d = norm(new Vec3(dir.x, 0, dir.z)), sd = right(d);
        if (d.y != 0) { d = new Vec3(1, 0, 0); sd = new Vec3(0, 0, 1); }
        flash(c, at, .75 * size * (1 + .06 * e), mix(ROSE, WARM, .35F), .85F * Math.max(0, 1 - e / 5));
        flash(c, at, 1.5 * size, ROSE, .34F * Math.max(0, 1 - e / 12));
        if (!c.solid()) for (int i = 0; i < 7; i++) {
            float u = i / 6F, go = easeOut(e / 9) * (1.1F + 1.2F * hash(seed, i + 9)) * size, gone = smooth(5, 17, e), w = (.4F + .5F * hash(seed, i + 5)) * size, th = .11F * size * (1 - gone * .6F);
            Vec3 m = at.add(d.scale(go)).add(sd.scale((hash(seed, i) - .5) * .7 * size + (i % 2 == 0 ? -1 : 1) * .25 * go)).add(0, (u - .45) * 1.5 * size - .0012 * e * e, 0);
            float[] col = c.soft() ? mix(ROSE_D, SAND_D, gone) : mix(ROSE, SAND, gone);
            float al = (c.soft() ? .75F : .62F) * (1 - gone);
            Vec3[] p = new Vec3[5];
            for (int j = 0; j < 5; j++) { double x = j / 2.0 - 1; p[j] = m.add(sd.scale(x * w)).add(d.scale(-.35 * x * x * w)); }
            c.ribbon(p, new float[]{.01F, th, th * 1.3F, th, .01F}, col, new float[]{0, al, al, al, 0});
        }
        chips(c, at, d, e, 6, size, seed + 3);
    }

    /** Belief thrown straight up: torn level plates of rose, stacked, climbing and parting, turning to sand. */
    static void rise(Canvas c, Vec3 at, double r, double h, float e, int seed) {
        if (e < 0 || e > 20) return;
        flash(c, at.add(0, .4, 0), r * 1.3, ROSE, .7F * Math.max(0, 1 - e / 8));
        if (!c.solid()) for (int i = 0; i < 7; i++) {
            float u = i / 6F, k = unit((e - i * .6F) / 10);
            if (k <= 0) continue;
            double y = .1 + h * u * easeOut(e / 11), out = r * (.35 + .65 * easeOut(k)) * (1 - .3 * u);
            float[] col = c.soft() ? mix(ROSE_D, SAND_D, k) : mix(ROSE, SAND, k);
            float al = (c.soft() ? .75F : .65F) * (1 - smooth(8, 20, e)), w = .2F * (float) Math.min(1.6, .6 + .4 * r) * (1 - .45F * k);
            for (int j = 0; j < 3; j++) {
                float a0 = hash(seed + i, j) * Mth.TWO_PI + j * 2.1F, half = (.3F + .35F * hash(seed + 1 + i, j)) * (1 - .3F * k);
                double rr = out * (.8 + .4 * hash(seed + 2 + i, j));
                Vec3[] p = new Vec3[7]; float[] wd = new float[7], ap = new float[7];
                for (int q = 0; q < 7; q++) { float x = q / 3F - 1; p[q] = flat(at, rr, a0 + x * half, y); wd[q] = w * (1 - x * x) + .01F; ap[q] = al * (1 - x * x); }
                c.ribbon(p, wd, col, ap);
            }
        }
        chips(c, at.add(0, .1, 0), UP, e, 9, 1, seed + 5);
    }

    /** Bits of the ground thrown off a blow: small, and few. */
    static void chips(Canvas c, Vec3 at, Vec3 dir, float e, int n, float size, int seed) {
        if (!c.solid() || e < 0 || e > 20) return;
        float light = EntropyShapes.light(c, at);
        double low = EntropyShapes.floor(c, at, 4);
        for (int i = 0; i < n; i++) {
            Vec3 v = dir.scale(.06 + .07 * hash(seed, i)).add((hash(seed + 1, i) - .5) * .12, .07 + .1 * hash(seed + 2, i), (hash(seed + 3, i) - .5) * .12);
            EntropyShapes.falls(c, at, v, e, .055 * size * (1 - e / 21), .018, low, i % 3 == 0 ? SAND_D : DIRT, light, seed + i);
        }
    }

    /** Where a blow that isn't there lands: level dashes that part and thin out, across the way it came. */
    static void struck(Canvas c, Vec3 at, Vec3 dir, float e, float[] col, float k) {
        if (c.solid() || e < 0 || e > 11) return;
        Vec3 d = norm(new Vec3(dir.x, 0, dir.z)), s = right(d);
        float u = easeOut(e / 11), a = 1 - smooth(3, 11, e);
        for (int i = 0; i < 4; i++) {
            double y = (i - 1.5) * .13 * k, w = (.2 + .12 * Math.sin(Math.PI * (i + .5) / 4)) * k * (.6 + .8 * u);
            Vec3 m = at.add(s.scale((i % 2 == 0 ? -1 : 1) * .3 * k * u)).add(d.scale(.14 * u * k)).add(0, y, 0);
            lens(c, m, s.scale(w * 1.35), .062 * k * (1 - .4F * u), col, a);
        }
    }

    /** The clap itself: level dashes of rose thrown forward from between the hands. */
    static void clapped(Canvas c, Vec3 at, Vec3 ahead, float e) {
        if (c.solid() || e < 0 || e > 13) return;
        flash(c, at, .5, ROSE, .8F * Math.max(0, 1 - e / 6));
        Vec3 f = norm(new Vec3(ahead.x, 0, ahead.z)), s = right(f);
        for (int i = 0; i < 5; i++) {
            float go = easeOut(e / 9) * (.5F + .5F * hash(7, i)), al = (c.soft() ? .8F : .65F) * (1 - smooth(4, 13, e));
            Vec3 m = at.add(f.scale(.1 + go)).add(0, (i - 2) * .12 * (1 + .6 * go), 0);
            double w = (.16 + .1 * hash(8, i)) * (1 + go);
            lens(c, m, s.scale(w * 1.3), .065 * (1 - .5F * e / 13), ROSE, al);
        }
    }

    /** A lie for the ears: the pool its maker put it in, with level slices hopping in it like sand on a drum. Only its own side sees that. */
    static void heard(Canvas c, Vec3 at, double r, float age, float t, float b, float k) {
        if (c.solid() || age < 0 || k <= .01F) return;
        pool(c, at, r * smooth(0, 6, age), r * smooth(0, 6, age), k, t, b, 0);
        float[] col = mix(DAWN, said(b), .75F);
        float g = smooth(0, 10, age);
        for (int i = 0; i < 13; i++) {
            double a = i * 2.4 + .3, q = r * (.2 + .95 * Math.sqrt((i + .5) / 13)) * g, hop = Math.abs(Math.sin(age * .62 - q * 2.2 + i * .4));
            slit(c, at.add(Math.cos(a) * q, .07 + .42 * hop * g, Math.sin(a) * q), .13 + .1 * hash(i, 5), .055, col, (float) ((c.soft() ? .9 : .55) * k * (.45 + .55 * hop)));
        }
    }

    /** The ground slid open between two places: level strips of it drawn out, thin in the middle, with the pale nothing showing between them. */
    static void slidOpen(Canvas c, Vec3 from, Vec3 to, double half, float k, float t, float b) {
        if (c.solid() || k <= .01F) return;
        Vec3 d = to.subtract(from);
        double far = Math.hypot(d.x, d.z);
        if (far < .1) return;
        Vec3 f = new Vec3(d.x / far, 0, d.z / far), s = right(f), mid = from.add(to).scale(.5);
        pool(c, mid.add(0, .004, 0), half * (.5 + .5 * k), far * .5 * (.6 + .4 * k), .8F * k, t, b, MirageShapes.yaw(f));
        int n = Math.max(5, (int) (far * 3.2));
        for (int i = 0; i < n; i++) {
            float u = (i + .5F) / n, al = (c.soft() ? .8F : .42F) * k * (.35F + .65F * (1 - Mth.sin(Mth.PI * u)));
            Vec3 m = from.add(f.scale(far * u)).add(s.scale(.14 * waver(i, t) * k)).add(0, .045, 0);
            double w = half * (.72 + .28 * hash(23, i));
            c.ribbon(new Vec3[]{m.subtract(s.scale(w)), m, m.add(s.scale(w))}, new float[]{.02F, .07F + .05F * hash(24, i), .02F}, c.soft() ? saidDark(b) : said(b), new float[]{0, al, 0});
        }
    }
    static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }
}
