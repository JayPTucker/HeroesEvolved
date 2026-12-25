package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.duplication.DupGeometry;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.out;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.snap;

/**
 * Duplication's shapes. Everything it draws keeps five rules, so it reads as one power (docs/duplication.md):
 *
 * <ol>
 *   <li><b>Every one of them is them:</b> their own skin, armour and held item, never tinted ({@code client/PaperFigure}). The
 *       colour is only in the joins.</li>
 *   <li><b>Citron goes out to them, coral comes home,</b> and cream is the join. No other colours.</li>
 *   <li><b>Splitting unfolds and folding shuts</b> ({@link DupCrowd#chain}): nothing fades away.</li>
 *   <li><b>Footprints first</b> ({@link #feet}), wherever one of them is about to stand or land.</li>
 *   <li><b>A blow is a paper fan</b> ({@link #fan}), a share of it for each of them that landed: a full circle is everyone.</li>
 * </ol>
 */
final class DupShapes {
    static final float[] CITRON = rgb(0xE4F23A), CITRON_D = rgb(0x8A9410), CORAL = rgb(0xFF7A5C), CORAL_D = rgb(0xA8301C), CREAM = rgb(0xFFF1D6), CREAM_D = rgb(0xC9B48E);
    /** A colour and its shaded side. */
    record Ink(float[] c, float[] d) {}
    static final Ink OUT = new Ink(CITRON, CITRON_D), HOME = new Ink(CORAL, CORAL_D), JOIN = new Ink(CREAM, CREAM_D);
    static final double TAU = Math.PI * 2;

    private DupShapes() {}

    static double unit(double k) { return Math.clamp(k, 0, 1); }
    static double smooth(double a, double b, double x) { return DupGeometry.ease((x - a) / (b - a)); }
    static double mixN(double a, double b, double k) { return a + (b - a) * k; }
    /** In over {@code in} ticks, out over the last {@code out} of {@code life}. */
    static double shows(double e, double life, double in, double out) { return e < 0 || e > life ? 0 : unit(e / Math.max(.01, in)) * unit((life - e) / Math.max(.01, out)); }
    static Vec3 flat(Vec3 v) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }
    /** To the right of someone facing {@code way}. */
    static Vec3 right(Vec3 way) { return new Vec3(-way.z, 0, way.x); }

    static void quad(Canvas c, Vec3 p, Vec3 q, Vec3 r, Vec3 s, float[] col, double a, double b, double d, double e) {
        c.tri(p, q, r, col, (float) a, (float) b, (float) d);
        c.tri(p, r, s, col, (float) a, (float) d, (float) e);
    }

    // ---- Paper

    private static final float[] LIT = new float[3];
    /** One face of a pleat: lit like the thing it is, with a little light of its own so that it is still there at night. */
    static void facet(Canvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, Ink ink, double dark, double shine) {
        if (c.solid()) {
            Vec3 n = b.subtract(a).cross(e.subtract(a));
            n = n.lengthSqr() < 1e-9 ? UP : n.normalize();
            if (n.y < 0) n = n.scale(-1);
            float[] own = mix(ink.c, ink.d, (float) dark);
            quad(c, a, b, d, e, mix(c.lit((float) n.x, (float) n.y, (float) n.z, own, LIT), own, .45F), 1, 1, 1, 1);
        } else if (c.glow()) {
            double k = .16 * shine * (1 - dark * .7);
            quad(c, a, b, d, e, ink.c, k, k, k, k);
        }
    }

    /** Little bits of cut paper, flung from {@code at} along {@code dir}, turning over as they come down. */
    static void bits(Canvas c, Vec3 at, Vec3 dir, double e, int n, Ink ink, int seed, double throwing) {
        if (e < 0 || e > 16 || !c.solid()) return;
        Vec3 way = dir.lengthSqr() < 1e-6 ? UP : dir.normalize();
        for (int i = 0; i < n; i++) {
            double life = 9 + 6 * hash(seed, i * 5);
            if (e > life) continue;
            Vec3 v = way.scale(throwing * (.5 + hash(seed, i * 5 + 1))).add((hash(seed, i * 5 + 2) - .5) * throwing * 1.6, throwing * (.3 + .7 * hash(seed, i * 5 + 3)), (hash(seed, i * 5 + 4) - .5) * throwing * 1.6);
            Vec3 p = at.add(v.scale(e)).add(0, -.011 * e * e, 0);
            double turn = e * (.5 + .5 * hash(seed, i + 91)) + i * 2, s = (.045 + .04 * hash(seed, i + 57)) * unit((life - e) / 4);
            Vec3 u = new Vec3(Math.cos(turn), .4 * Math.sin(turn * 1.3), Math.sin(turn)).scale(s), w = new Vec3(-Math.sin(turn) * .3, Math.cos(turn * 1.3), Math.cos(turn) * .3).scale(s);
            float[] col = i % 3 == 0 ? CREAM : i % 3 == 1 ? ink.c : mix(ink.c, ink.d, .5F);
            quad(c, p.subtract(u), p.subtract(w), p.add(u), p.add(w), mix(col, c.lit(0, .7F, .3F, col, LIT), .5F), 1, 1, 1, 1);
        }
    }

    // ---- Footprints

    /** One foot's print: a block of colour on the ground with a soft edge. */
    private static void pad(Canvas c, Vec3 at, Vec3 way, double hu, double hv, float[] col, double a) {
        if (a <= .003) return;
        Vec3 u = way.scale(hu), v = right(way).scale(hv), fu = way.scale(.05), fv = right(way).scale(.05);
        Vec3 p = at.subtract(u).subtract(v), q = at.add(u).subtract(v), r = at.add(u).add(v), s = at.subtract(u).add(v);
        Vec3 p2 = p.subtract(fu).subtract(fv), q2 = q.add(fu).subtract(fv), r2 = r.add(fu).add(fv), s2 = s.subtract(fu).add(fv);
        quad(c, p, q, r, s, col, a, a, a, a);
        quad(c, p, q, q2, p2, col, a, a, 0, 0);
        quad(c, q, r, r2, q2, col, a, a, 0, 0);
        quad(c, r, s, s2, r2, col, a, a, 0, 0);
        quad(c, s, p, p2, s2, col, a, a, 0, 0);
    }
    /** A pair of footprints where one of them will stand; {@code k} steps them down, one and then the other. */
    static void feet(Canvas c, Vec3 at, Vec3 way, double k, Ink ink, double a) {
        if (c.solid() || k <= 0 || a <= .01) return;
        for (int side = 1; side >= -1; side -= 2) {
            double kk = unit(k * 2 - (side > 0 ? 0 : 1));
            if (kk > 0) print(c, at.add(right(way).scale(side * .15)).add(way.scale(.09 * side)), way, kk, ink, a);
        }
    }
    /** One of them. */
    static void print(Canvas c, Vec3 at, Vec3 way, double k, Ink ink, double a) {
        double big = 1.35 - .35 * out(k);
        Vec3 on = at.add(0, .03 + .0016 * at.distanceTo(c.camera()), 0);
        if (c.soft()) pad(c, on, way, .19 * big, .115 * big, mix(ink.c, ink.d, .3F * c.daylight), .85 * a * k);
        else pad(c, on, way, .16 * big, .085 * big, ink.c, .4 * a * k);
    }
    /** Prints walking from {@code a} to {@code b}, stepped down as {@code k} goes to 1 and lifted again as {@code gone} does. */
    static void trail(Canvas c, Vec3 a, Vec3 b, double k, double gone, Ink ink, double alpha) {
        if (c.solid()) return;
        double far = a.distanceTo(b);
        int n = Math.clamp((int) Math.round(far / .62), 1, 60);
        Vec3 way = flat(b.subtract(a));
        for (int i = 0; i < n; i++) {
            double u = (i + .5) / n, kk = unit((k - u * .85) / .15) * (1 - unit((gone - u * .85) / .15));
            if (kk > 0) print(c, a.lerp(b, u).add(right(way).scale(i % 2 == 0 ? -.13 : .13)), way, kk, ink, alpha);
        }
    }

    // ---- The fan

    private static Vec3[] across(Vec3 axis) {
        Vec3 n = axis.lengthSqr() < 1e-6 ? UP : axis.normalize(), side = Math.abs(n.y) > .95 ? new Vec3(1, 0, 0) : n.cross(UP).normalize();
        return new Vec3[]{n, side, side.cross(n).normalize()};
    }
    private static Vec3 on(Vec3 at, Vec3[] b, double angle, double r) { return at.add(b[1].scale(Math.cos(angle) * r)).add(b[2].scale(Math.sin(angle) * r)); }

    /** What a fan is like: how deep its cup, how wide the hole in the middle, how many pleats in a whole circle, and where it starts. */
    record Fold(double cup, double hub, int pleats, double spin) {}
    static final Fold BLOW = new Fold(.18, .12, 18, -Math.PI / 2), LYING = new Fold(.05, .12, 18, 0), RUFF = new Fold(.42, .24, 24, 0);

    /**
     * Pleated paper snapping open round a struck place, across {@code axis}. {@code parts} are the shares of it that are
     * there, each from and to in turns; {@code k} opens it and {@code shut} folds it away.
     */
    static void fan(Canvas c, Vec3 at, Vec3 axis, double r, double k, double shut, Ink ink, double[][] parts, Fold f) {
        // Gone through while it stands, it is folded out of the way: from inside, a leaf of it is all there would be to see.
        shut = 1 - (1 - shut) * Math.clamp((at.distanceTo(c.camera()) - .8) / 1.1, 0, 1);
        if (k <= 0 || shut >= 1) return;
        Vec3[] b = across(axis);
        double kk = Math.clamp(snap(k), 0, 1.12), far = r * (.35 + .65 * kk) * (1 - .25 * shut), hub = far * f.hub;
        for (double[] part : parts) {
            double turns = part[1] - part[0], span = turns * TAU, live = span * kk * (1 - shut), from = part[0] * TAU + (span - live) / 2 + f.spin;
            int m = Math.max(3, (int) Math.round(turns * f.pleats)) * 2;
            double flat = far * span / m * 1.12, chord = far * live / m, deep = .55 * Math.sqrt(Math.max(0, flat * flat - chord * chord));
            Vec3[] in = new Vec3[m + 1], edge = new Vec3[m + 1];
            for (int j = 0; j <= m; j++) {
                double s = j % 2 == 0 ? -1 : 1, a = from + live * j / m;
                in[j] = on(at, b, a, hub).add(b[0].scale(s * deep * .2));
                edge[j] = on(at, b, a, far).add(b[0].scale(s * deep + f.cup * far));
            }
            for (int i = 0; i < m; i++) {
                boolean dark = i % 2 == 1;
                if (c.solid()) {
                    // One colour, its folds lit and shaded, and cream only where it was cut: striped with white it would be a flag.
                    float[] col = mix(ink.c, ink.d, (float) ((dark ? .62 : .06) + .12 * (1 - c.daylight)));
                    Vec3 p = in[i].lerp(edge[i], .91), q = in[i + 1].lerp(edge[i + 1], .91);
                    quad(c, in[i], p, q, in[i + 1], col, 1, 1, 1, 1);
                    quad(c, p, edge[i], edge[i + 1], q, mix(CREAM, CREAM_D, dark ? .75F : .1F), 1, 1, 1, 1);
                } else if (c.glow()) {
                    double g = .16 * (dark ? .4 : 1);
                    quad(c, in[i], edge[i], edge[i + 1], in[i + 1], ink.c, g * 1.6, g * .4, g * .4, g * 1.6);
                } else {
                    // Outside it, a soft dark edge: the shape is still there against a bright sky.
                    Vec3 p = at.lerp(edge[i], 1.12), q = at.lerp(edge[i + 1], 1.12);
                    quad(c, edge[i], p, q, edge[i + 1], ink.d, .5, 0, 0, .5);
                }
            }
        }
    }
    /** The shares {@code n} of {@code all} of them open, from {@code first} on. */
    static double[][] shares(int first, int n, int all) {
        if (all <= 1) return new double[][]{{0, 1}};
        double[][] parts = new double[n][];
        for (int i = 0; i < n; i++) parts[i] = new double[]{(first + i) / (double) all + .012, (first + i + 1) / (double) all - .012};
        return parts;
    }
    /** A blow's answer from start to finish: open in three ticks, and folded shut by the fourteenth. */
    static void struck(Canvas c, Vec3 at, Vec3 dir, double r, double e, Ink ink, double[][] parts, Fold f, int bits, int seed) {
        if (e < 0 || e > 16) return;
        fan(c, at, dir, r, unit((e + .6) / 3), smooth(7, 14, e), ink, parts, f);
        if (c.glow() && e < 5) c.glow(at, (float) (r * 1.1), ink.c, (float) (.5 * (1 - e / 5)));
        bits(c, at, dir, e, bits, ink, seed, .16);
    }

    // ---- What runs along the ground between them

    /**
     * A pleated strip from {@code a} to {@code b}: how what they do goes out to the others, and how a hurt comes home.
     * {@code k} is how far along its head is, {@code tail} where it ends. It stands up a little round its head.
     */
    static void strip(Canvas c, Vec3 a, Vec3 b, double k, double tail, Ink ink, double wide) {
        if (k <= tail || c.soft()) return;
        double far = a.distanceTo(b);
        int n = Math.clamp((int) (far / .24), 1, 260);
        Vec3 side = right(flat(b.subtract(a))).scale(wide);
        for (int i = 0; i < n; i++) {
            double u0 = i / (double) n, u1 = (i + 1) / (double) n;
            if (u0 > k || u1 < tail) continue;
            double near = Math.max(0, 1 - Math.abs(k - u0) * far / 1.4), high = .05 + .2 * near;
            Vec3 p = a.lerp(b, u0).add(0, .05 + (i % 2 == 0 ? 0 : high), 0), q = a.lerp(b, u1).add(0, .05 + (i % 2 == 0 ? high : 0), 0);
            facet(c, p.subtract(side), p.add(side), q.add(side), q.subtract(side), ink, i % 2 == 0 ? .05 : .62, 1 + near);
            if (c.solid()) for (int s = -1; s <= 1; s += 2) quad(c, p.add(side.scale(s)), p.add(side.scale(s * 1.18)), q.add(side.scale(s * 1.18)), q.add(side.scale(s)), mix(CREAM, CREAM_D, i % 2 == 0 ? .05F : .7F), 1, 1, 1, 1);
        }
    }

    // ---- Hearts

    private static final String[] HEART = {".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};
    private static final float[] HOLLOW = rgb(0x3A2622);
    /** One heart, cut out square by square, turned to the eye. {@code full} is how much of it is there. */
    static void heart(Canvas c, Vec3 at, double s, double full) {
        if (!c.solid() || s <= 0) return;
        Vec3 f = c.camera().subtract(at).normalize(), r = UP.cross(f).normalize(), u = f.cross(r);
        for (int y = 0; y < 6; y++) for (int x = 0; x < 7; x++) {
            if (HEART[y].charAt(x) != 'X') continue;
            float[] col = x >= 7 * full ? HOLLOW : x == 1 && y == 1 ? CREAM : y > 2 && x > 3 ? mix(CORAL, CORAL_D, .35F) : CORAL;
            Vec3 m = at.add(r.scale((x - 3) * s)).add(u.scale((2.5 - y) * s)), i = r.scale(s * .51), j = u.scale(s * .51);
            quad(c, m.subtract(i).subtract(j), m.add(i).subtract(j), m.add(i).add(j), m.subtract(i).add(j), col, 1, 1, 1, 1);
        }
    }

    // ---- The join

    /** Two of them who will not go back together: a little cream bellows from one to the other, working. */
    static void bellows(Canvas c, Vec3 a, Vec3 b, double k) {
        if (!c.solid() || k < .05) return;
        Vec3 side = right(flat(b.subtract(a)));
        int n = 6;
        for (int face = -1; face <= 1; face += 2) for (int i = 0; i < n; i++) {
            Vec3 p = a.lerp(b, i / (double) n).add(side.scale(face * (i % 2 == 0 ? .06 : .2))), q = a.lerp(b, (i + 1) / (double) n).add(side.scale(face * (i % 2 == 0 ? .2 : .06)));
            float[] col = i % 2 == 0 ? CREAM : CREAM_D;
            col = mix(col, c.lit((float) side.x * face, .4F, (float) side.z * face, col, LIT), .7F);
            quad(c, p.add(0, .12, 0), q.add(0, .12, 0), q.add(0, 1.5, 0), p.add(0, 1.5, 0), col, 1, 1, 1, 1);
        }
    }
    /** A cord of folded paper from one waist to another, sagging between them, {@code k} of it paid out. */
    static void cord(Canvas c, Vec3 a, Vec3 b, double k, Ink ink) {
        if (k <= 0 || c.soft()) return;
        double far = a.distanceTo(b), sag = Math.min(.8, far * .08);
        int n = Math.clamp((int) (far / .13), 3, 120);
        Vec3 side = right(flat(b.subtract(a))).scale(.055);
        for (int i = 0; i < n * k; i++) {
            double u0 = i / (double) n, u1 = (i + 1) / (double) n;
            Vec3 p = a.lerp(b, u0).add(0, -4 * sag * u0 * (1 - u0) + (i % 2 == 0 ? -.035 : .035), 0), q = a.lerp(b, u1).add(0, -4 * sag * u1 * (1 - u1) + (i % 2 == 0 ? .035 : -.035), 0);
            facet(c, p.subtract(side), p.add(side), q.add(side), q.subtract(side), i % 6 < 4 ? JOIN : ink, i % 2 == 0 ? .05 : .5, 1);
        }
    }
    /** The same cord wound round somebody, {@code n} times. */
    static void wound(Canvas c, Vec3 at, double r, double tall, int n, double k, Ink ink) {
        if (c.soft()) return;
        int m = n * 28;
        for (int i = 0; i < m * k; i++) {
            Vec3 p = loop(at, r, tall, n, i, m), q = loop(at, r, tall, n, i + 1, m), up = new Vec3(0, .05, 0);
            facet(c, p.subtract(up), p.add(up), q.add(up), q.subtract(up), i % 6 < 4 ? JOIN : ink, i % 2 == 0 ? .05 : .5, 1);
        }
    }
    private static Vec3 loop(Vec3 at, double r, double tall, int n, int i, int m) {
        double a = i * TAU * n / m, far = r + (i % 2 == 0 ? 0 : .045);
        return at.add(Math.cos(a) * far, tall * i / m, Math.sin(a) * far);
    }
}
