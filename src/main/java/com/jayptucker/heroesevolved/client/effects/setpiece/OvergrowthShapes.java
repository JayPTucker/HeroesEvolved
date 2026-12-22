package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.UnaryOperator;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Overgrowth's own shapes, ported from {@code tools/effect-sketches/overgrowth.js} (tune them there first). Everything it
 * draws follows five rules, so it reads as one power. Green is growing, bark is holding, blossom is ready, and there are no
 * other colours. Grown, never scaled: a tip travels along a path with its end curled up, and behind it the stem thickens,
 * bark climbs and leaves unfold. A pair of seed leaves shows the plan. Leaves and bark are lit shapes, by day and by night;
 * only blossom glows, faintly. And picking takes it all the way down.
 *
 * <p>{@link Stem} is the one primitive. An <b>age</b> here is 0 to 1 a sprout, 1 to 2 grown, 2 to 3 coming into blossom
 * ({@link #age} makes one of a plant's growth).</p>
 */
final class OvergrowthShapes {
    static final float[] LEAF_L = rgb(0x86B04C), LEAF = rgb(0x2F7D3C), LEAF_D = rgb(0x1A5230), BARK_L = rgb(0xB48C5E), BARK = rgb(0x6D4830), BARK_D = rgb(0x432C1F),
            PINK_L = rgb(0xFFCAD0), PINK = rgb(0xF97F98), PINK_D = rgb(0xB03350), DEAD = rgb(0x8A6A48), SOIL = rgb(0x5E4129);

    /** How much of a plant is worth drawing from here: 1 close by, a third of its leaves past 32 blocks. */
    static float detail = 1;

    private OvergrowthShapes() {}

    static float mixN(float a, float b, float k) { return a + (b - a) * k; }
    static float[] times(float[] c, float k) { return new float[]{c[0] * k, c[1] * k, c[2] * k}; }
    /** A plant's own colour, lifted a little at night so it reads against dark ground. */
    static float[] own(Canvas c, float[] col) { return c.daylight > .97F ? col : times(col, 1 + .62F * (1 - c.daylight) / .8F); }
    static Vec3 up(Vec3 p, double y) { return new Vec3(p.x, p.y + y, p.z); }
    static Vec3 spin(Vec3 v, Vec3 axis, double angle) {
        double cs = Math.cos(angle), sn = Math.sin(angle), d = axis.dot(v) * (1 - cs);
        return new Vec3(v.x * cs + (axis.y * v.z - axis.z * v.y) * sn + axis.x * d, v.y * cs + (axis.z * v.x - axis.x * v.z) * sn + axis.y * d,
                v.z * cs + (axis.x * v.y - axis.y * v.x) * sn + axis.z * d);
    }

    /** A lit triangle whose light comes from whichever of its sides looks up, or toward {@code n}. */
    static void face(Canvas c, Vec3 a, Vec3 b, Vec3 d, float[] col, Vec3 n) {
        double ux = b.x - a.x, uy = b.y - a.y, uz = b.z - a.z, vx = d.x - a.x, vy = d.y - a.y, vz = d.z - a.z;
        double x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx, l = Math.sqrt(x * x + y * y + z * z);
        if (l < 1e-9) return;
        if ((n == null ? y : x * n.x + y * n.y + z * n.z) < 0) l = -l;
        c.lit((float) (x / l), (float) (y / l), (float) (z / l), col, LIT);
        c.tri(a, b, d, LIT, 1, 1, 1);
    }
    private static final float[] LIT = new float[3];

    static void shade(Canvas c, Vec3 at, float r, float a) { if (c.soft() && a > .005F) c.disc(up(at, .016), UP, r, BLACK, a, 0); }
    private static final float[] BLACK = {0, 0, 0};

    // ---- Paths

    /** A smooth line through points: how long it is, and where it is and which way it goes so many blocks along. */
    static final class Path {
        final Vec3[] points;
        final float[] sum;
        final float length;
        private Path(Vec3[] points) {
            this.points = points;
            sum = new float[points.length];
            for (int i = 1; i < points.length; i++) sum[i] = sum[i - 1] + (float) points[i].distanceTo(points[i - 1]);
            length = sum[points.length - 1];
        }
        static Path through(Vec3... p) {
            java.util.ArrayList<Vec3> out = new java.util.ArrayList<>();
            int n = p.length;
            for (int i = 0; i + 1 < n; i++) {
                Vec3 a = p[Math.max(0, i - 1)], b = p[i], d = p[i + 1], e = p[Math.min(n - 1, i + 2)];
                int m = Math.clamp((int) Math.ceil(b.distanceTo(d) * 3), 3, 12);
                for (int j = 0; j < m; j++) {
                    double k = j / (double) m, k2 = k * k, k3 = k2 * k;
                    out.add(new Vec3(hermite(a.x, b.x, d.x, e.x, k, k2, k3), hermite(a.y, b.y, d.y, e.y, k, k2, k3), hermite(a.z, b.z, d.z, e.z, k, k2, k3)));
                }
            }
            out.add(p[n - 1]);
            return new Path(out.toArray(Vec3[]::new));
        }
        private static double hermite(double a, double b, double d, double e, double k, double k2, double k3) { return .5 * (2 * b + (d - a) * k + (2 * a - 5 * b + 4 * d - e) * k2 + (3 * b - a - 3 * d + e) * k3); }
        static Path raw(Vec3[] p) { return new Path(p); }
        static Path of(List<Vec3> p) { return p.size() < 2 ? new Path(new Vec3[]{p.getFirst(), p.getFirst().add(0, .01, 0)}) : through(p.toArray(Vec3[]::new)); }
        /** The same, every point moved. */
        Path moved(UnaryOperator<Vec3> by) {
            if (by == null) return this;
            Vec3[] to = new Vec3[points.length];
            for (int i = 0; i < to.length; i++) to[i] = by.apply(points[i]);
            return new Path(to);
        }
        Vec3 at(float s) {
            if (s <= 0) return points[0];
            if (s >= length) return points[points.length - 1];
            int lo = 0, hi = sum.length - 1;
            while (hi - lo > 1) { int m = lo + hi >> 1; if (sum[m] <= s) lo = m; else hi = m; }
            return points[lo].lerp(points[hi], (s - sum[lo]) / Math.max(1e-6F, sum[hi] - sum[lo]));
        }
        Vec3 way(float s) { float x = Mth.clamp(s, .08F, Math.max(.08F, length - .08F)); return norm(at(x + .08F).subtract(at(x - .08F))); }
    }

    // ---- A plant's shapes

    /** A round stem through points, each with its own radius and colour. */
    static void tube(Canvas c, Vec3[] p, float[] rad, float[][] col, int n, int sides) {
        if (!c.solid() || n < 2) return;
        Vec3 u = across(p[1].subtract(p[0]))[0];
        double[] was = new double[sides * 3], now = new double[sides * 3];
        float[] a = new float[3], b = new float[3];
        for (int i = 0; i < n; i++) {
            Vec3 d = norm(p[Math.min(n - 1, i + 1)].subtract(p[Math.max(0, i - 1)]));
            u = norm(u.subtract(d.scale(u.dot(d))));
            Vec3 v = d.cross(u);
            for (int j = 0; j < sides; j++) {
                double g = j * TWO_PI / sides, cs = Math.cos(g), sn = Math.sin(g);
                now[j * 3] = u.x * cs + v.x * sn; now[j * 3 + 1] = u.y * cs + v.y * sn; now[j * 3 + 2] = u.z * cs + v.z * sn;
            }
            if (i > 0) {
                Vec3 q = p[i - 1], r = p[i];
                float r0 = rad[i - 1], r1 = rad[i];
                for (int j = 0; j < sides; j++) {
                    int k = (j + 1) % sides * 3, m = j * 3;
                    double x = now[m] + now[k], y = now[m + 1] + now[k + 1], z = now[m + 2] + now[k + 2], l = Math.max(1e-6, Math.sqrt(x * x + y * y + z * z));
                    c.lit((float) (x / l), (float) (y / l), (float) (z / l), col[i - 1], a); c.lit((float) (x / l), (float) (y / l), (float) (z / l), col[i], b);
                    double ax = q.x + was[m] * r0, ay = q.y + was[m + 1] * r0, az = q.z + was[m + 2] * r0, bx = q.x + was[k] * r0, by = q.y + was[k + 1] * r0, bz = q.z + was[k + 2] * r0;
                    double dx = r.x + now[k] * r1, dy = r.y + now[k + 1] * r1, dz = r.z + now[k + 2] * r1, ex = r.x + now[m] * r1, ey = r.y + now[m + 1] * r1, ez = r.z + now[m + 2] * r1;
                    c.v(ax, ay, az, a[0], a[1], a[2], 1); c.v(bx, by, bz, a[0], a[1], a[2], 1); c.v(dx, dy, dz, b[0], b[1], b[2], 1);
                    c.v(ax, ay, az, a[0], a[1], a[2], 1); c.v(dx, dy, dz, b[0], b[1], b[2], 1); c.v(ex, ey, ez, b[0], b[1], b[2], 1);
                }
            }
            double[] keep = was; was = now; now = keep;
        }
    }

    /** A leaf from {@code b} along {@code d}, {@code l} long and {@code w} to each side of its rib; {@code open} 0 (folded shut) to 1 (spread, and hanging a little). */
    static void leaf(Canvas c, Vec3 b, Vec3 d, float l, float w, float open, float[] col) {
        if (!c.solid() || l < .02F) return;
        Vec3 side = d.cross(UP); side = side.lengthSqr() < .0025 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 n = norm(side.cross(d));
        float f = .2F + 1.15F * open, sx = sin(f) * w, rise = cos(f) * w;
        Vec3 tip = b.add(d.scale(l)).add(0, -.2 * l * open, 0), m0 = b.add(d.scale(.3 * l)), m1 = b.add(d.scale(.68 * l)).add(0, -.05 * l * open, 0);
        for (int s = 1; s >= -1; s -= 2) {
            Vec3 out = side.scale(s * sx).add(n.scale(rise)), q0 = m0.add(out);
            float[] k = times(col, s > 0 ? 1.1F : .84F);
            if (detail < .6F) { face(c, b, q0, tip, k, null); continue; }
            Vec3 q1 = m1.add(out.scale(.74));
            face(c, b, q0, m1, k, null); face(c, q0, q1, m1, k, null); face(c, m1, q1, tip, k, null);
        }
    }

    /** A five-petalled blossom facing {@code n}; {@code open} 0 (a bud) to 1. */
    static void flower(Canvas c, Vec3 at, Vec3 n, float r, float open, float seed) {
        if (open <= .02F || r <= .01F) return;
        n = norm(n);
        if (c.solid()) {
            Vec3[] b = across(n);
            // A cup and never a plate: the petals stand up out of the middle, and only their ends turn out.
            float th = .12F + .5F * open, lip = th + .46F * open, size = r * (.45F + .55F * open);
            float[] in = own(c, PINK), out = own(c, PINK_L);
            for (int i = 0; i < 5; i++) {
                double a = i * TWO_PI / 5 + seed;
                Vec3 rad = b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a))), sd = b[0].scale(-Math.sin(a)).add(b[1].scale(Math.cos(a)));
                Vec3 d = n.scale(cos(th)).add(rad.scale(sin(th))), o = at.add(rad.scale(r * .06)), m = o.add(d.scale(size * .58)), e = m.add(n.scale(cos(lip)).add(rad.scale(sin(lip))).scale(size * .5)), w = sd.scale(size * .31);
                Vec3 l = m.add(w), q = m.subtract(w), l1 = e.add(w.scale(.62)), q1 = e.subtract(w.scale(.62)), notch = e.subtract(rad.scale(size * .09));
                face(c, o, l, q, in, n); face(c, l, l1, notch, out, n); face(c, q, notch, q1, out, n); face(c, l, notch, q, out, n);
            }
            if (detail > .6F) c.shard(at.add(n.scale(-.04 * r)), at.add(n.scale(.34 * r)), .17F * r, 5, 0, own(c, PINK_D), 1);
        }
        if (lights != null) lights.add(new Light(at.add(n.scale(.1)), r * 1.5F, .13F * open));
        else if (night(c)) c.glow(at.add(n.scale(.1)), r * 1.5F, PINK, .13F * open);
    }

    /** Nothing here shines by day: whether this is the pass, and the hour, for a blossom's faint light. */
    static boolean night(Canvas c) { return c.glow() && c.daylight < .7F; }
    /** The faint light of a blossom, kept beside a kept drawing. */
    record Light(Vec3 at, float r, float a) {}
    /** While set, blossoms leave their light here instead of drawing it. */
    static List<Light> lights;

    /** One loose petal, or a loose leaf. */
    static void petal(Canvas c, Vec3 p, float r, float turn, float[] col) {
        if (!c.solid() || r <= .004F) return;
        double cy = Math.cos(turn), sy = Math.sin(turn), cx = Math.cos(turn * 1.7), sx = Math.sin(turn * 1.7);
        Vec3 f = new Vec3(cy, sx * .5, sy).scale(r), s = new Vec3(-sy * cx, sx, cy * cx).scale(r * .62);
        Vec3 a = p.subtract(f), b = p.add(f.scale(.1)).add(s), d = p.add(f), e = p.add(f.scale(.1)).subtract(s);
        float[] k = own(c, col);
        face(c, a, b, d, k, null); face(c, a, d, e, k, null);
    }

    /** What a loose handful of petals does: how many, how far out and up, how long, how big, where the ground is. */
    static final class Puff {
        int n = 14, seed = 1; float out = 1.3F, up = .7F, life = 34, r = .085F; double floor = -1e9; float[] col;
        Puff n(int v) { n = v; return this; }
        Puff seed(int v) { seed = v; return this; }
        Puff out(float v) { out = v; return this; }
        Puff up(float v) { up = v; return this; }
        Puff life(float v) { life = v; return this; }
        Puff r(float v) { r = v; return this; }
        Puff floor(double v) { floor = v; return this; }
        Puff col(float[] v) { col = v; return this; }
    }
    static Puff petals() { return new Puff(); }
    /** Petals let go at 0: out, then down as petals come down. */
    static void puff(Canvas c, Vec3 at, float e, Puff o) {
        if (!c.solid() || e < 0 || e > o.life) return;
        int n = Math.round(o.n * (AuroraShapes.minimal() ? .5F : 1));
        for (int i = 0; i < n; i++) {
            int sd = o.seed * 31 + i;
            float a = hash(sd, 1) * TWO_PI, k = 1 - (float) Math.exp(-e * .16F), rise = o.up * hash(sd, 2), r = o.out * (.35F + .65F * hash(sd, 3)) * k;
            double y = at.y + rise * k * 1.6 - .0022 * e * e * (.6 + .8 * hash(sd, 4)) - .012 * e;
            boolean lies = y < o.floor + .04;
            Vec3 p = new Vec3(at.x + Math.cos(a) * r + (lies ? 0 : .12 * Math.sin(e * .3 + i)), Math.max(y, o.floor + .03), at.z + Math.sin(a) * r + (lies ? 0 : .12 * Math.cos(e * .26 + i)));
            petal(c, p, o.r * (1 - smooth(o.life * .75F, o.life, e)), lies ? i : e * .22F + i, o.col != null ? o.col : i % 3 == 0 ? PINK : PINK_L);
        }
    }

    /** A pair of seed leaves, {@code k} from 0 (under the soil) to 1 (open): something is about to be here. */
    static void seedling(Canvas c, Vec3 at, float k, float yaw, float s) {
        if (!c.solid() || k <= .02F) return;
        float h = .17F * s * easeOut(k), open = smooth(.35F, 1, k);
        Vec3 top = up(at, h);
        c.box(up(at, h / 2), .014F * s, h / 2, .014F * s, 0, 0, 0, own(c, LEAF_L), 1);
        for (int i = 0; i < 2; i++) {
            double g = yaw + i * Math.PI, w = .25 + .75 * open;
            leaf(c, top, norm(new Vec3(Math.cos(g) * w, 1 - .72 * open, Math.sin(g) * w)), .17F * s * (.4F + .6F * k), .075F * s, .9F, own(c, LEAF_L));
        }
    }
    static void thorn(Canvas c, Vec3 at, Vec3 d, float l, float w) { if (c.solid() && l > .01F) c.shard(at, at.add(d.scale(l)), w, 3, 0, own(c, BARK_L), 1); }

    /** Where a blossom sits on a stem (a share of its length), how far open, and how big. */
    record Bloom(float at, float open, float size) {}

    /**
     * A stem grown so many blocks along a path. Each setter returns itself, so a call reads as a sentence: thick at the
     * root and thinner at the tip, full some way behind the tip, in bark or green, its end curled, with leaves and thorns so
     * many blocks apart.
     */
    static final class Stem {
        float r = .08F, tip = .35F, fat = 1.2F, bark = 1, curl, curlLen, leaves, leaf = .34F, unfold = .9F, thorns, thorn = .17F, dead, shed, from, step = .24F;
        int seed, sides = 5;
        Vec3 roll = new Vec3(0, -1, 0);
        Bloom[] blooms;
        /** What colour its dead wood goes: brown, or black where fire had it. */
        float[] ash = DEAD, green = LEAF;
        Stem r(float v) { r = v; return this; }
        Stem tip(float v) { tip = v; return this; }
        Stem fat(float v) { fat = v; return this; }
        Stem bark(float v) { bark = v; return this; }
        Stem curl(float v) { curl = Mth.clamp(v, 0, 1); return this; }
        Stem curl(float v, float length) { curlLen = length; return curl(v); }
        Stem roll(Vec3 v) { roll = v; return this; }
        Stem leaves(float apart, float length) { leaves = apart; leaf = length; return this; }
        Stem unfold(float v) { unfold = v; return this; }
        Stem thorns(float apart, float length) { thorns = apart; thorn = length; return this; }
        Stem dead(float v) { dead = v; return this; }
        Stem shed(float v) { shed = v; return this; }
        Stem from(float v) { from = v; return this; }
        Stem step(float v) { step = v; return this; }
        Stem seed(int v) { seed = v; return this; }
        Stem sides(int v) { sides = v; return this; }
        Stem ash(float[] v) { ash = v; return this; }
        Stem green(float[] v) { green = v; return this; }
        Stem blooms(Bloom... v) { blooms = v; return this; }
        /** The same blossom at each of these shares of its length. */
        Stem blooms(float open, float size, float... at) { if (open <= .02F) return this; blooms = new Bloom[at.length]; for (int i = 0; i < at.length; i++) blooms[i] = new Bloom(at[i], open, size); return this; }

        private float thick(float g, float s, float length) { return r * mixN(1, tip, s / length) * (.16F + .84F * smooth(0, fat, g - s)); }

        void draw(Canvas c, Path p, float g) {
            g = Mth.clamp(g, 0, p.length);
            if (g < .04F) return;
            float start = Math.min(from, g * .9F);
            if (c.solid()) {
                int n = Math.max(2, (int) Math.ceil((g - start) / (detail < .6F ? step * 1.8F : step))), m = curl * (1 - dead) > .03F ? detail < .6F ? 5 : 11 : 0;
                Vec3[] at = new Vec3[n + m + 1];
                float[] rad = new float[n + m + 1];
                float[][] col = new float[n + m + 1][];
                float[] young = LEAF_L, wood = BARK, rough = mix(BARK, BARK_D, .32F);
                for (int i = 0; i <= n; i++) {
                    float s = mixN(start, g, i / (float) n), k = bark * smooth(fat * .25F, fat * 1.3F, g - s);
                    at[i] = p.at(s); rad[i] = thick(g, s, p.length);
                    col[i] = own(c, mix(mix(mix(young, green, smooth(0, .6F, g - s)), i % 2 == 0 ? wood : rough, k), ash, dead * .85F));
                }
                if (m > 0) {
                    float cu = curl * (1 - dead), l = curlLen > 0 ? curlLen : Math.max(.055F, r * .95F), more = 11F / m;
                    Vec3 h = p.way(g), ax = h.cross(roll), q = at[n];
                    ax = ax.lengthSqr() < .0025 ? new Vec3(0, 0, 1) : ax.normalize();
                    float[] end = own(c, LEAF_L);
                    for (int i = 1; i <= m; i++) {
                        h = spin(h, ax, cu * (.3 + .055 * i * more) * more);
                        q = q.add(h.scale(l * more * (1 - i / (m + 3.0))));
                        at[n + i] = q; rad[n + i] = rad[n] * (1 - .6F * i / m) + .004F; col[n + i] = end;
                    }
                }
                tube(c, at, rad, col, n + m + 1, detail < .6F ? Math.min(4, sides) : sides);
                if (thorns > 0 && detail > .6F) {
                    int i = 1;
                    for (float s = thorns * .6F; s < g - .1F; s += thorns, i++) {
                        if (s < start) continue;
                        Vec3 h = p.way(s), d = norm(round(h, i * 2.4 + seed).add(h.scale(-.25)));
                        thorn(c, p.at(s).add(d.scale(thick(g, s, p.length) * .7)), d, thorn * smooth(.2F, 1.1F, g - s) * (1 - dead * .6F), .028F * Math.max(1, thorn / .16F));
                    }
                }
                if (leaves > 0) {
                    int i = 1;
                    float apart = leaves / Math.max(.34F, detail);
                    for (float s = leaves * (.7F + .5F * hash(seed, 9)); s < g; s += apart, i++) {
                        if (s < start || shed > 0 && hash(seed + 5, i) < shed) continue;
                        float k = smooth(0, unfold, g - s), size = leaf * (detail < .6F ? 1.35F : 1);
                        Vec3 h = p.way(s), out = round(h, i * 2.4 + seed * 1.3), d = norm(h.scale(1 - .75 * k).add(out.scale(.2 + .8 * k)).add(0, .35 - .8 * dead, 0));
                        leaf(c, p.at(s).add(out.scale(thick(g, s, p.length) * .8)), d, size * k * (.75F + .5F * hash(seed, i)), size * .3F, k,
                                own(c, mix(mix(LEAF_L, hash(seed + 2, i) < .4F ? mix(green, LEAF_D, .7F) : green, smooth(.1F, 1.4F, g - s)), ash, dead)));
                    }
                }
            }
            if (blooms != null) for (int i = 0; i < blooms.length; i++) {
                float s = blooms[i].at * p.length;
                if (s > g || blooms[i].open <= .02F) continue;
                Vec3 out = norm(round(p.way(s), i * 2.2 + seed).add(0, .7, 0));
                flower(c, p.at(s).add(out.scale(thick(g, s, p.length) + .03)), out, blooms[i].size, blooms[i].open, i + seed);
            }
        }
    }
    static Stem stem() { return new Stem(); }
    /** A way out from a line that goes along {@code way}, turned round it. */
    static Vec3 round(Vec3 way, double angle) { Vec3[] b = across(way); return b[0].scale(Math.cos(angle)).add(b[1].scale(Math.sin(angle))); }

    // ---- Ages

    /** The age a plant looks: 0 to 1 a sprout, to 2 grown, to 3 in blossom; past 3 it swells. */
    static float age(double growth) {
        float g = (float) growth;
        return g < 60 ? Math.max(.02F, g / 60) : g < 160 ? 1 + (g - 60) / 100 : 2 + unit((g - 160) / 24) + unit((g - 200) / 60) * .001F;
    }
    static float pop(float a) { return .55F * easeOut(a * 6) + .45F * unit(a); }
    static float ripe(float a) { return unit(a - 2); }
    static float barked(float a) { return smooth(.7F, 1.4F, a); }

    // ---- The burr

    /** A burr at a point on something facing {@code n}: a hooked seed, then creepers with leaves, then a swollen pod in blossom. */
    static void burr(Canvas c, Vec3 at, Vec3 n, float a, float s, int seed, boolean creeps, float swollen) {
        if (a <= 0) return;
        n = norm(n);
        Vec3[] b = across(n);
        float k = pop(a), gr = smooth(1, 1.9F, a), rp = ripe(a), r = s * (.12F * k + .05F * gr + .1F * rp + .07F * swollen), beat = 1 + (.07F + .05F * swollen) * rp * sin(c.time() * .55F);
        Vec3 o = at.add(n.scale(r * .75));
        if (c.solid()) {
            c.shard(o.subtract(n.scale(r * .95 * beat)), o.add(n.scale(r * 1.35 * beat)), r * .92F * beat, 7, seed, own(c, mix(mix(LEAF_L, LEAF, k), BARK, smooth(.8F, 1.5F, a))), 1);
            if (rp > 0) for (int i = 0; i < 5; i++) {
                Vec3 d = AuroraShapes.on(Vec3.ZERO, b, i * TWO_PI / 5 + seed, 1);
                c.shard(o.add(d.scale(r * .35)), o.add(d.scale(r * .5)).add(n.scale(r * 1.4)), r * .3F * rp * beat, 4, 0, own(c, PINK_D), 1);
            }
            int m = detail < .6F ? 7 : 16;
            for (int i = 0; i < m; i++) {
                double y = 1 - 2 * (i + .5) / m, q = Math.sqrt(1 - y * y);
                Vec3 d = norm(AuroraShapes.on(Vec3.ZERO, b, i * 2.4 + seed, q).add(n.scale(y + .25)));
                thorn(c, o.add(d.scale(r * .7)), d, s * (.1F * k + .1F * gr), .02F * s);
            }
        }
        // Creepers feel their way out along whatever it is stuck to.
        if (gr > 0 && creeps && detail > .6F) for (int i = 0; i < 4; i++) {
            double g = i * Math.PI / 2 + seed * .7;
            Vec3 d = AuroraShapes.on(Vec3.ZERO, b, g, 1), e = AuroraShapes.on(Vec3.ZERO, b, g + .9, 1);
            float l = s * (.42F + .2F * hash(seed, i));
            Path p = Path.through(at, at.add(d.scale(l * .5)).add(n.scale(.05)), at.add(d.add(e.scale(.6)).scale(l * .8)).add(n.scale(-.03)), at.add(d.add(e.scale(1.3)).scale(l)).add(n.scale(-.12)));
            stem().r(.032F * s).fat(.5F).curl(1 - .6F * gr).roll(n.scale(-1)).leaves(.17F, .18F * s).seed(seed + i).step(.12F).sides(4).bark(.6F).draw(c, p, p.length * gr);
        }
        // One blossom, a little to one side of straight up, and two half-open ones under it.
        if (rp > 0) {
            Vec3 lean = AuroraShapes.on(Vec3.ZERO, b, seed * 1.7, 1);
            flower(c, o.add(n.scale(r * 1.15)), n.add(lean.scale(.35)), .3F * s, rp, seed);
            if (detail > .6F) for (int i = 0; i < 2; i++) {
                Vec3 d = AuroraShapes.on(Vec3.ZERO, b, seed * 1.7 + 2.2 + i * 1.9, 1);
                flower(c, o.add(d.scale(r * .75)).add(n.scale(r * .5)), d.add(n.scale(.55)), .15F * s, rp * .62F, seed + i);
            }
        }
    }
    /** A pod bursting: the halves curl back, thorns go out all round, and petals come down. */
    static void burst(Canvas c, Vec3 at, Vec3 n, float e, float s, float reach, int thorns, int petals, int seed, double floor) {
        if (e < 0 || e > 40) return;
        n = norm(n);
        if (c.solid()) {
            if (e < 9) for (int i = 0; i < thorns; i++) {
                double y = 1 - 1.5 * (i + .5) / thorns, q = Math.sqrt(Math.max(0, 1 - y * y)), g = i * 2.4 + seed;
                Vec3 d = norm(new Vec3(Math.cos(g) * q, y * .8 + .12, Math.sin(g) * q));
                thorn(c, at.add(d.scale(reach * (1 - Math.exp(-e * .42)))), d, .34F * s * (1 - smooth(5, 9, e)), .045F * s);
            }
            float cu = smooth(0, 4, e), off = 1 - smooth(9, 18, e);
            Vec3[] b = across(n);
            if (off > 0) for (int i = 0; i < 5; i++) {
                Vec3 d = AuroraShapes.on(Vec3.ZERO, b, i * TWO_PI / 5 + seed, 1);
                Vec3 p1 = at.add(d.scale(.22 * s * cu)).add(n.scale(.2 * s * (1 - cu * .4))), p2 = at.add(d.scale(.36 * s * cu)).add(n.scale(.3 * s * (1 - 1.5 * cu)));
                float[] bark = own(c, BARK);
                tube(c, new Vec3[]{at, p1, p2}, new float[]{.05F * s * off, .06F * s * off, .01F}, new float[][]{bark, bark, own(c, PINK_D)}, 3, 4);
            }
        }
        puff(c, at, e, petals().n(petals).out(1.5F * s).seed(seed).r(.1F * s).floor(floor));
        if (night(c)) c.glow(at, s * (.8F + .06F * e), PINK, .16F * Math.max(0, 1 - e / 6));
    }

    // ---- Lines, coils and what is wound round a body

    /** A vine from {@code a} to {@code b} with its slack turned into coils (0 straight, 1 a tight spring) and a droop. */
    static Path coil(Vec3 a, Vec3 b, float coil, float sag) {
        double l = a.distanceTo(b);
        Vec3[] ax = across(b.subtract(a));
        double turns = 1.2 * l * coil, r = .26 * coil;
        int n = Math.clamp((int) Math.ceil(l * 2 + turns * 9), 8, 220);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, g = k * turns * Math.PI * 2, e = Math.pow(Math.sin(Math.PI * k), .6);
            pts[i] = a.lerp(b, k).add(ax[0].scale(Math.cos(g) * r * e)).add(ax[1].scale(Math.sin(g) * r * e)).add(0, -sag * 4 * k * (1 - k), 0);
        }
        return Path.raw(pts);
    }
    /** A vine wound round a body standing at {@code p}, from one height to another, {@code g} of it so far. */
    static void wound(Canvas c, Vec3 p, float y0, float y1, float r, float turns, float g, float phase, float thick, float bark, float bloom, float dead, int seed) {
        if (g <= 0) return;
        int n = (int) Math.ceil(turns * 12);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { float k = i / (float) n, a = phase + k * turns * TWO_PI; pts[i] = new Vec3(p.x + Math.cos(a) * r, p.y + mixN(y0, y1, k), p.z + Math.sin(a) * r); }
        Path path = Path.raw(pts);
        stem().r(thick).tip(.6F).fat(.8F).bark(bark).curl(1 - .75F * g).roll(UP).leaves(.42F, .24F).seed(seed).step(.16F).dead(dead).shed(dead)
                .blooms(bloom, .18F, .25F, .55F, .85F).draw(c, path, path.length * g);
    }

    // ---- Trees

    /** A lumpy round of shade, lighter where it looks up: what is behind the leaves of a clump. */
    private static void mass(Canvas c, Vec3 at, float r, int seed, float[] top, float[] low) {
        if (r < .03F) return;
        int cols = detail < .6F ? 6 : 8, rows = detail < .6F ? 3 : 4;
        Vec3[][] v = new Vec3[rows + 1][cols];
        for (int j = 0; j <= rows; j++) for (int i = 0; i < cols; i++) {
            double y = Math.cos(Math.PI * j / rows), w = Math.sin(Math.PI * j / rows), g = (i + .5 * (j % 2)) * TWO_PI / cols + seed, k = r * (j == 0 || j == rows ? .95 : .82 + .34 * hash(seed + j, i));
            v[j][i] = at.add(Math.cos(g) * w * k, y * .76 * k, Math.sin(g) * w * k);
        }
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) {
            int o = (i + 1) % cols;
            Vec3 a = v[j][i], b = v[j][o], d = v[j + 1][i], e = v[j + 1][o];
            boolean even = j % 2 == 0;
            for (Vec3[] f : even ? new Vec3[][]{{a, b, d}, {b, d, e}} : new Vec3[][]{{a, b, e}, {a, d, e}}) {
                Vec3 m = f[0].add(f[1]).add(f[2]).scale(1 / 3.0).subtract(at);
                face(c, f[0], f[1], f[2], mix(low, top, unit((float) (m.y / r) * .7F + .45F)), m);
            }
        }
    }
    /** A clump of leaves round a bough's end, {@code r} wide, {@code k} from 0 (shut) to 1; {@code keep} is how many leaves are left. */
    static void clump(Canvas c, Vec3 at, float r, float k, int seed, int n, float keep, float bloom, float dead, float[] col, float[] ash) {
        if (k <= .02F) return;
        if (c.solid()) {
            // The shade inside it, never a shape of its own; then leaf over leaf, the light ones on top.
            float[] low = times(col, .56F), high = col == LEAF ? mix(LEAF, LEAF_L, .5F) : times(col, 1.2F);
            // It goes before the leaves do: a bare lump is never left hanging on a withering bough.
            mass(c, at, r * .66F * k * smooth(.1F, .9F, keep) * (1 - .85F * smooth(0, .6F, dead)), seed, own(c, mix(times(col, .86F), ash, dead)), own(c, mix(low, ash, dead)));
            n = Math.max(9, Math.round(n * 2.2F * Math.max(.34F, detail)));
            float more = detail < .6F ? 1.35F : 1;
            for (int i = 0; i < n; i++) {
                if (hash(seed + 11, i) > keep) continue;
                double y = 1 - 1.78 * (i + .5) / n, w = Math.sqrt(1 - y * y), g = i * 2.4 + seed, turn = g + (hash(seed + 7, i) - .5) * 2.2;
                Vec3 d = new Vec3(Math.cos(g) * w, y * .8, Math.sin(g) * w), over = new Vec3(Math.cos(turn), -.22 + .5 * y, Math.sin(turn));
                float kk = smooth(0, 1, k * 1.5F - .5F * hash(seed, i)), lit = unit((float) y * .55F + .42F + .3F * (hash(seed + 3, i) - .5F));
                leaf(c, at.add(d.scale(r * .52 * kk)), norm(d.scale(.75).add(over.scale(.7))), r * (.5F + .2F * hash(seed + 5, i)) * kk * more, r * .19F * more, kk * .8F,
                        own(c, mix(lit < .5F ? mix(low, col, lit * 2) : mix(col, high, lit * 2 - 1), ash, dead)));
            }
        }
        if (bloom > .02F) for (int i = 0; i < (detail < .6F ? 2 : 4); i++) {
            double g = i * 1.9 + seed;
            Vec3 d = norm(new Vec3(Math.cos(g), .35 + .5 * hash(seed, i + 30), Math.sin(g)));
            flower(c, at.add(d.scale(r * .86)), d, .25F * Math.max(1, r / 1.1F), bloom * smooth(0, 1, 1.6F - .5F * hash(seed, i)), i + seed);
        }
    }

    /** What a tree is like besides its age: how tall it would be and how tall it is, how thick, how wide its crown. */
    static final class Wood {
        float full = 7.6F, high = 4.8F, thick = .5F, wide = 2.2F, bark = 1, bloom, keep = 1, dead; int seed = 2, boughs = 8, leafy = 15;
        boolean roots = true, bare; float[] col = LEAF, ash = DEAD;
        UnaryOperator<Vec3> by;
        Wood size(double full, double high, double thick, double wide) { this.full = (float) full; this.high = (float) high; this.thick = (float) thick; this.wide = (float) wide; return this; }
        Wood bark(float v) { bark = v; return this; }
        Wood bloom(float v) { bloom = v; return this; }
        Wood keep(float v) { keep = v; return this; }
        Wood dead(float v) { dead = v; return this; }
        Wood seed(int v) { seed = v; return this; }
        Wood boughs(int v, int leafy) { boughs = v; this.leafy = leafy; return this; }
        Wood col(float[] v) { col = v; return this; }
        Wood ash(float[] v) { ash = v; return this; }
        Wood bare() { bare = true; return this; }
        Wood rootless() { roots = false; return this; }
        /** Every point of it moved: bent, tipped over, walking. */
        Wood by(UnaryOperator<Vec3> v) { by = v; return this; }
        /** Where along its trunk each bough leaves it. */
        private float fork(int i) { return .3F + .66F * i / Math.max(1, boughs - 1); }

        void draw(Canvas c, Vec3 root) {
            if (high < .1F) return;
            double bend = (hash(seed, 1) - .5) * .11 * full, lean = .03 * full;
            Path trunk = Path.through(root, root.add(bend * .5, full * .33, lean), root.add(bend, full * .68, -lean), root.add(bend * .7, full, 0));
            float g = trunk.length * Math.min(1, high / full);
            Path p = trunk.moved(by);
            stem().r(thick).tip(.42F).fat(1.6F).bark(bark).curl(1 - bark, .1F).sides(detail < .6F ? 5 : 8).step(.35F).dead(dead).ash(ash).leaves(bark < .6F ? .45F : 0, .4F).seed(seed).draw(c, p, g * p.length / trunk.length);
            // Roots grip the ground, and never crack it.
            if (roots && detail > .6F) for (int i = 0; i < 5; i++) {
                double q = i * TWO_PI / 5 + seed, l = (.75 + .5 * hash(seed, i + 7)) * thick * 2.6;
                Vec3 d = new Vec3(Math.cos(q), 0, Math.sin(q)), e = new Vec3(Math.cos(q + .5), 0, Math.sin(q + .5));
                Path r = Path.through(up(root, thick * 1.5), root.add(d.scale(thick * 1.25)).add(0, thick * .55, 0), root.add(d.scale(l * .7)).add(0, .05, 0), root.add(d.add(e.scale(.35)).scale(l)).add(0, -.03, 0)).moved(by);
                stem().r(thick * .5F).tip(.2F).fat(.6F).bark(bark).seed(seed + i).dead(dead).ash(ash).step(.2F).draw(c, r, r.length);
            }
            for (int i = 0; i < boughs; i++) {
                float s = trunk.length * fork(i), k = smooth(0, 1, (g - s) / Math.max(.8F, full * .16F));
                if (k <= 0) continue;
                double q = i * 2.4 + seed, l = wide * (1.02 - .5 * i / boughs) * (.82 + .36 * hash(seed, i + 50));
                double rise = .3 + .55 * i / boughs;
                Vec3 at = trunk.at(s), d = new Vec3(Math.cos(q), 0, Math.sin(q));
                Path b = Path.through(at, at.add(d.scale(l * .45)).add(0, rise * .4 * l, 0), at.add(d.scale(l)).add(0, rise * .62 * l, 0)).moved(by);
                stem().r(thick * .4F).tip(.3F).fat(.7F).bark(bark).curl(1 - k).seed(seed + i + 20).dead(dead).ash(ash).step(.3F).draw(c, b, b.length * k);
                if (bare) continue;
                float size = Mth.clamp(wide * .34F, .45F, 1.5F) * (.85F + .3F * hash(seed, i + 40));
                clump(c, b.at(b.length * k), size, smooth(.35F, 1, k), seed + i * 3, leafy, keep, bloom, dead, col, ash);
                // A second one halfway out, so a wide crown is not a ring of balls.
                if (wide > 2.4F) clump(c, b.at(b.length * k * .56F).add(0, size * .45, 0), size * .8F, smooth(.5F, 1, k) * smooth(2.4F, 3.4F, wide), seed + i * 3 + 100, leafy - 5, keep, bloom * .7F, dead, col, ash);
            }
            if (!bare && high > full * .3F) clump(c, p.at(g * p.length / trunk.length).add(0, .2, 0), Mth.clamp(wide * .4F, .5F, 1.7F), smooth(full * .3F, full * .5F, high), seed + 77, leafy + 4, keep, bloom, dead, col, ash);
        }
    }
    static Wood wood() { return new Wood(); }

    /** A ripe fruit, or a nut. */
    static void fruit(Canvas c, Vec3 p, float r, float spin) {
        if (!c.solid() || r < .01F) return;
        c.shard(up(p, -r), up(p, r * 1.1), r * .95F, 7, spin, own(c, PINK), 1);
        c.shard(up(p, r * .7), up(p, r * 1.5), r * .25F, 4, spin, own(c, BARK_D), 1);
    }

    /** Staves of living wood that come up in a ring and close over what they stand round: {@code g} how tall, {@code k} 0 (lying open like petals) to 1 (shut). */
    static void staves(Canvas c, Vec3 p, float g, float k, int n, float r0, float h, float fat, float bark, float dead, float bloom, int seed) {
        // An old trunk: wide at the foot, straight, twisted as it goes up, no two staves alike, and wood right to its broken top.
        for (int i = 0; i < n; i++) {
            float f = (1 - k) * 1.15F, h1 = hash(seed + 41, i), h2 = hash(seed + 42, i);
            double a = i * TWO_PI / n + .2 + seed, w = .62 * k, r1 = r0 * (.95 + .1 * h1);
            Path path = Path.through(stave(p, a, r1 * 1.32, -.05), stave(p, a + w * .1, r1 * 1.05 + f * .18, h * .16), stave(p, a + w * .42, r1 * .96 + f * .55, h * .45 * (1 - .15 * f)),
                    stave(p, a + w * .75, r1 * .86 + f * 1.3, h * .75 * (1 - .36 * f)), stave(p, a + w, r1 * .52 + f * 1.75, h * (.92 + .16 * h2) * (1 - .66 * f)));
            stem().r(fat * (.84F + .34F * h2)).tip(.6F).fat(mixN(.22F, .8F, Math.max(1 - unit(g), 1 - k))).bark(bark).curl((1 - g) * .8F * (1 - dead)).leaves(.8F, .3F).seed(i + seed).step(.2F).dead(dead).blooms(bloom, .18F, .35F + .12F * (i % 3), .7F).draw(c, path, path.length * unit(g));
            if (i % 2 == 0 && detail > .6F) {
                Path root = Path.through(stave(p, a, r1 * 1.05, .5), stave(p, a - .1, r1 * 1.5, .16), stave(p, a - .28, r1 * (1.9 + .5 * h1), -.05));
                stem().r(fat * .62F).tip(.22F).fat(.35F).bark(bark).seed(i).step(.2F).dead(dead).draw(c, root, root.length * smooth(.3F, 1, g));
            }
        }
    }

    private static Vec3 stave(Vec3 p, double a, double r, double y) { return p.add(Math.cos(a) * r, y, Math.sin(a) * r); }

    // ---- The ground answering

    interface Grass { float at(float d, int i); }
    /** Young grass, with a small flower here and there, between two distances round a place. */
    static void meadow(Canvas c, Vec3 o, float r0, float r1, int seed, float thick, boolean flowers, Grass k) {
        if (!c.solid()) return;
        int n = (int) Math.ceil((r1 * r1 - r0 * r0) * thick * (AuroraShapes.minimal() ? .5F : 1));
        for (int i = 0; i < n; i++) {
            float d = (float) Math.sqrt(mixN(r0 * r0, r1 * r1, hash(seed, i))), a = hash(seed + 1, i) * TWO_PI, q = k.at(d, i);
            if (q <= .03F) continue;
            Vec3 p = o.add(Math.cos(a) * d, 0, Math.sin(a) * d);
            float h = (.16F + .2F * hash(seed + 2, i)) * q;
            if (flowers && i % 9 == 4) { c.box(up(p, h * .5), .012F, h * .5F, .012F, 0, 0, 0, own(c, LEAF), 1); flower(c, up(p, h), new Vec3(.2, 1, .1), .1F, q, i); }
            else for (int j = 0; j < 3; j++) {
                double g = a * 3 + j * 2.1;
                Vec3 sd = new Vec3(-Math.sin(g) * .03, 0, Math.cos(g) * .03);
                face(c, p.add(sd), p.subtract(sd), p.add(norm(new Vec3(Math.cos(g) * .4, 1, Math.sin(g) * .4)).scale(h * (1 + .25 * j))), own(c, j == 0 ? LEAF_L : LEAF), UP);
            }
        }
    }
    /** Clods thrown up where something came through. */
    static void soil(Canvas c, Vec3 at, float e, int n, int seed, float size) {
        if (!c.solid() || e < 0 || e > 16) return;
        float[] col = own(c, SOIL);
        for (int i = 0; i < n; i++) {
            float a = hash(seed, i) * TWO_PI, out = (.3F + .7F * hash(seed + 1, i)) * size, rise = .13F + .12F * hash(seed + 2, i), s = (.035F + .045F * hash(seed + 3, i)) * size * (1 - smooth(11, 16, e));
            double y = Math.max(.02, rise * e - .014 * e * e);
            float k = 1 - (float) Math.exp(-e * .2F);
            c.box(at.add(Math.cos(a) * out * k, y, Math.sin(a) * out * k), s, s * .8F, s, a + e * .2F, e * .3F, i, col, 1);
        }
    }
    /** Chips and torn leaves flying off a place that was hit. */
    static void chips(Canvas c, Vec3 at, Vec3 way, float e, int n, int seed, float size, float[]... cols) {
        if (!c.solid() || e < 0 || e > 14) return;
        for (int i = 0; i < n; i++) {
            Vec3 d = norm(way.add(new Vec3(hash(seed, i) - .5, hash(seed + 1, i) - .3, hash(seed + 2, i) - .5).scale(1.5)));
            float k = 1 - (float) Math.exp(-e * .28F);
            Vec3 p = at.add(d.scale(k * (.5 + .8 * hash(seed + 3, i)) * size)).add(0, -.006 * e * e, 0);
            petal(c, p, (.06F + .05F * hash(seed + 4, i)) * size * (1 - smooth(9, 14, e)), e * .5F + i, cols[i % cols.length]);
        }
    }

    /** Mending: petals drift from a blossom into a friend. {@code k} runs 0 to 1 over the whole of it. */
    static void mend(Canvas c, Vec3 from, Vec3 to, float t, float last, int n, int seed) {
        float life = last * .62F, every = (last - life) / Math.max(1, n - 1);
        if (c.solid()) for (int i = 0; i < n; i++) {
            float e = t - i * every;
            if (e < 0 || e > life) continue;
            float k = e / life;
            Vec3 p = from.lerp(to, k * k * (3 - 2 * k)).add(.25 * Math.sin(k * 5 + i + seed), .5 * Math.sin(Math.PI * k) * (.5 + hash(seed, i)), .25 * Math.cos(k * 4 + i * 2));
            petal(c, p, .085F * smooth(0, .15F, k) * (1 - smooth(.88F, 1, k)), e * .18F + i, i % 3 == 0 ? PINK : PINK_L);
        }
        if (night(c)) c.glow(to, .6F, PINK, .1F * smooth(life * .6F, life, t) * (1 - smooth(last * .8F, last, t)));
    }

    /** Falling over toward {@code way} about a root, {@code k} of the way to the ground. */
    static UnaryOperator<Vec3> tipped(Vec3 root, Vec3 way, double angle) {
        Vec3 axis = norm(UP.cross(way));
        return p -> root.add(spin(p.subtract(root), axis, angle));
    }
    /** Sunk back into the ground it stands on: what withering does to everything. */
    static UnaryOperator<Vec3> sunk(double floor, float k) { double left = 1 - .95 * easeIn(k); return p -> new Vec3(p.x, floor + (p.y - floor) * left, p.z); }
}
