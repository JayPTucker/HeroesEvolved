package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.EffectDepth;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.*;

/**
 * What a shadow has once it gets up: a body (December 2026, after Jay said the flat ones still looked like cut-outs). On the
 * ground a shadow is flat and {@link ShadeFilm} paints it. Standing, a flat one is a card, however soft its edge.
 *
 * <p>So everything of Shade's that stands is made of {@link Bones}: round, thicker or thinner at their two ends, run together
 * into one dark thing. It is painted from where the eye is, texel by texel, as thick dark in the air would look: nothing gets
 * through the middle, a little through the edge, and at the root it comes apart into the ground it got up from
 * ({@link Look#ground}). The light it stands in lies on it as on anything else, faintly, and that is what tells a palm from the
 * back of a hand. Then it is laid on a net bent to its front, so whoever stands in a pair of jaws is behind the near teeth
 * and before the far ones. {@link #seated} is what makes it stand there: the dark it comes out of, and the shadow it throws.
 *
 * <p>All of it is worked out here and not in a shader, for the reason {@link ShadeFilm} gives. The work is shared among the
 * machine's threads, and a frame with a great deal of it is painted a little coarser ({@link #strain}).
 */
final class ShadeFlesh {
    private ShadeFlesh() {}

    // ---- Bones

    /** Round bones: from one end to the other, how thick at each, and how soft (as a part of that). */
    static final class Bones {
        /** Two ends (x, y, z, thick, soft), then how much of it there is, whether it is lit (an eye), whose it is, and how far along that one it starts. */
        private static final int EACH = 14;
        double[] b = new double[EACH * 48];
        int n;

        Bones add(double ax, double ay, double az, double r, double s, double bx, double by, double bz, double q, double e, double much, double lit, double whose, double from) {
            if ((n + 1) * EACH > b.length) b = Arrays.copyOf(b, b.length * 2);
            int i = n++ * EACH;
            b[i] = ax; b[i + 1] = ay; b[i + 2] = az; b[i + 3] = r; b[i + 4] = s; b[i + 5] = bx; b[i + 6] = by; b[i + 7] = bz; b[i + 8] = q; b[i + 9] = e; b[i + 10] = much; b[i + 11] = lit; b[i + 12] = whose; b[i + 13] = from;
            return this;
        }
        /** A run of them through points ({@code x, y, z, ...}): one limb, whose own joints don't show. {@code s} may be one for all. */
        Bones chain(double whose, double much, double[] p, double[] r, double... s) {
            double from = 0;
            for (int i = 0; i + 1 < r.length; i++) {
                int a = i * 3, d = a + 3;
                add(p[a], p[a + 1], p[a + 2], r[i], s[Math.min(i, s.length - 1)], p[d], p[d + 1], p[d + 2], r[i + 1], s[Math.min(i + 1, s.length - 1)], much, 0, whose, from);
                from += Math.sqrt((p[d] - p[a]) * (p[d] - p[a]) + (p[d + 1] - p[a + 1]) * (p[d + 1] - p[a + 1]) + (p[d + 2] - p[a + 2]) * (p[d + 2] - p[a + 2]));
            }
            return this;
        }
        /** Two eyes, {@code w} either side of the middle. */
        private Bones eyes(double u, double v, double w, double r) { for (int s = -1; s <= 1; s += 2) add(u, v, w * s, r, .25, u + r * .4, v, w * s, r, .25, 1, 1, 0, 0); return this; }
        /** Everything from the {@code from}-th on, turned about a point in (u, v). */
        private Bones turn(int from, double u, double v, double by) {
            double cs = Math.cos(by), sn = Math.sin(by);
            for (int i = from * EACH; i < n * EACH; i += EACH) for (int k = 0; k < 10; k += 5) { double x = b[i + k] - u, y = b[i + k + 1] - v; b[i + k] = u + x * cs - y * sn; b[i + k + 1] = v + x * sn + y * cs; }
            return this;
        }
        /** Laid over a map: the third number is how far off it they stand. */
        Bones over(Lay m) {
            double[] p = new double[3], q = new double[3], x = new double[3], y = new double[3], z = new double[3];
            for (int i = 0; i < n * EACH; i += EACH) for (int k = i; k < i + 10; k += 5) {
                double u = b[k], v = b[k + 1], w = b[k + 2];
                m.at(u, v, p);
                if (w != 0) {
                    m.at(u + .03, v, q); m.at(u - .03, v, x); m.at(u, v + .03, y); m.at(u, v - .03, z);
                    double ax = q[0] - x[0], ay = q[1] - x[1], az = q[2] - x[2], bx = y[0] - z[0], by = y[1] - z[1], bz = y[2] - z[2], nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = w / Math.max(1e-7, Math.sqrt(nx * nx + ny * ny + nz * nz));
                    p[0] += nx * l; p[1] += ny * l; p[2] += nz * l;
                }
                b[k] = p[0]; b[k + 1] = p[1]; b[k + 2] = p[2];
            }
            return this;
        }
        Bones thick(double k) { for (int i = 0; i < n * EACH; i += EACH) { b[i + 3] *= k; b[i + 8] *= k; } return this; }
        Bones all(Bones o) { if ((n + o.n) * EACH > b.length) b = Arrays.copyOf(b, (n + o.n) * EACH * 2); System.arraycopy(o.b, 0, b, n * EACH, o.n * EACH); n += o.n; return this; }
    }

    /** One great finger along v: thick at the joints, and a point at the end of it. */
    static Bones digit(double length, double from, double to) {
        int n = 10;
        double[] p = new double[(n + 1) * 3], r = new double[n + 1], s = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double x = i / (double) n;
            p[i * 3 + 1] = length * x; s[i] = mixN(.8, .12, smooth(0, .5, x));
            r[i] = mixN(from, to, x) * (1 + .2 * bell(x, .42, .09) + .18 * bell(x, .72, .07)) * (i == n ? .25 : i == n - 1 ? .8 : 1);
        }
        return new Bones().chain(0, 1, p, r, s);
    }

    private static final double[] KNUCKLE_X = {-.15, -.052, .055, .15}, KNUCKLE_Y = {.45, .49, .485, .42}, CUT = {.44, .31, .25};
    /**
     * An open hand with bones in it, from the wrist at {@code at}: {@code way} along the fingers, the thumb toward the other side
     * than {@code out}, closing toward {@code face}. {@code open}: how far it spreads; {@code shut}: how far each finger has turned in
     * all, in radians, every joint its own share; {@code length}: how long they are.
     */
    static Bones grasp(Bones to, Vec3 at, Vec3 out, Vec3 way, Vec3 face, double size, double open, double shut, double length) {
        Grasp g = new Grasp(to, at, out.scale(size), way.scale(size), face.scale(size), size, shut, .58 + .45 * length);
        for (int i = 0; i < 4; i++) { double q = KNUCKLE_X[i], y = KNUCKLE_Y[i]; to.chain(i + 3, 1, g.on(q * .42, 0, 0, q * .85, y * .55, -.012, q, y, 0), g.thick(.085, .082, .068), .16, .12, .12); }
        g.finger(KNUCKLE_X[0], KNUCKLE_Y[0], 0, -.26 * open - .03, .43, .056, 11, 0, .3, .42, .28); g.finger(KNUCKLE_X[1], KNUCKLE_Y[1], 0, -.085 * open, .53, .058, 12, 0, .3, .42, .28);
        g.finger(KNUCKLE_X[2], KNUCKLE_Y[2], 0, .1 * open + .01, .49, .056, 13, 0, .32, .42, .26); g.finger(KNUCKLE_X[3], KNUCKLE_Y[3], 0, .32 * open + .03, .37, .049, 14, 0, .34, .42, .24);
        to.chain(8, 1, g.on(-.05, .06, .01, -.13, .17, .04), g.thick(.08, .075), .14);
        g.finger(-.13, .17, .04, -.72 - .36 * open, .45, .064, 15, .25, .16, .24, .2);
        return to;
    }
    private record Grasp(Bones to, Vec3 at, Vec3 out, Vec3 way, Vec3 face, double size, double shut, double fingers) {
        double[] on(double... p) {
            double[] q = new double[p.length];
            for (int i = 0; i < p.length; i += 3) { q[i] = at.x + out.x * p[i] + way.x * p[i + 1] + face.x * p[i + 2]; q[i + 1] = at.y + out.y * p[i] + way.y * p[i + 1] + face.y * p[i + 2]; q[i + 2] = at.z + out.z * p[i] + way.z * p[i + 1] + face.z * p[i + 2]; }
            return q;
        }
        double[] thick(double... r) { for (int i = 0; i < r.length; i++) r[i] *= size; return r; }
        void finger(double x, double y, double z, double side, double length, double w, int whose, double first, double... share) {
            double[] p = new double[15];
            double g = first;
            p[0] = x; p[1] = y; p[2] = z;
            for (int i = 0, n = 1; i < 3; i++) {
                g += shut * share[i];
                for (int j = i == 2 ? 0 : 1; j < 2; j++, n++) {
                    double h = length * fingers * CUT[i] * (i == 2 ? .5 : 1);
                    x += Math.sin(side) * Math.cos(g) * h; y += Math.cos(side) * Math.cos(g) * h; z += Math.sin(g) * h;
                    p[n * 3] = x; p[n * 3 + 1] = y; p[n * 3 + 2] = z;
                }
            }
            to.chain(whose, 1, on(p), thick(w, w * .92, w * .76, w * .56, w * .16), .12);
        }
    }
    private static final Vec3 U = new Vec3(1, 0, 0), V = new Vec3(0, 1, 0), W = new Vec3(0, 0, 1);
    /** A hand and the arm it is on in (u, v), its wrist at v = 0, for a map that does the bending. {@code arm}: how far down that goes; {@code thick}, {@code root}: how thick it is in the middle and at its other end. */
    static Bones hand(double open, double length, int side, double arm, double size, double shut, double thick, double root, double soft) {
        int n = Math.max(3, (int) Math.ceil(arm / size * 6));
        double[] p = new double[(n + 1) * 3], r = new double[n + 1], s = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double x = i / (double) n;
            p[i * 3 + 1] = -arm * (1 - x); s[i] = mixN(soft, .16, smooth(0, .8, x));
            r[i] = size * mixN(.075, thick, Math.sin(Math.PI * Math.clamp(1.15 - x * .95, 0, 1))) + (root - .075 * size) * Math.pow(1 - x, 3);
        }
        return grasp(new Bones().chain(0, 1, p, r, s), Vec3.ZERO, U.scale(side), V, W, size, open, shut, length);
    }

    // ---- Beasts, along u, standing on v = 0. Whatever comes in pairs is on both sides of them.

    /** Jaws hinged low on the left, looking along +u. {@code open}: 0 shut to 1. */
    static Bones crocodile(double open) {
        Bones b = new Bones();
        b.chain(0, 1, new double[]{-.35, .74, 0, .2, .8, 0, .75, .74, 0, 1.6, .6, 0, 2.3, .57, 0, 2.66, .6, 0}, new double[]{.32, .33, .24, .16, .14, .13}, .12);
        for (int s = -1; s <= 1; s += 2) {
            b.chain(2 + s, 1, new double[]{-.1, .62, .26 * s, .7, .6, .23 * s, 1.6, .55, .16 * s, 2.5, .54, .09 * s}, new double[]{.22, .17, .12, .12}, .12);
            b.chain(5 + s, 1, new double[]{.2, 1, .2 * s, .42, 1.08, .21 * s, .66, .98, .19 * s}, new double[]{.08, .12, .07}, .12);
            b.chain(7 + s, 1, new double[]{2.45, .7, .06 * s, 2.62, .72, .06 * s}, new double[]{.06, .055}, .12);
            for (int i = 0; i < 7; i++) { double u = i == 6 ? 2.56 : .78 + .3 * i; fang(b, u, .46, jaw(u) * s, -.22 - .09 * (i % 2), 40 + i); }
        }
        b.eyes(.5, 1.07, .29, .05).turn(0, 0, .42, .02 + .95 * open);
        int low = b.n;
        b.chain(20, 1, new double[]{-.4, .3, 0, .6, .24, 0, 1.7, .2, 0, 2.5, .27, 0}, new double[]{.26, .2, .13, .1}, .14);
        for (int s = -1; s <= 1; s += 2) {
            b.chain(22 + s, 1, new double[]{-.2, .3, .22 * s, .8, .27, .2 * s, 1.7, .24, .14 * s, 2.52, .3, .07 * s}, new double[]{.18, .13, .1, .09}, .13);
            for (int i = 0; i < 6; i++) { double u = .93 + .3 * i; fang(b, u, .33, (jaw(u) - .03) * s, .2 + .08 * (i % 2), 50 + i); }
        }
        b.turn(low, 0, .42, -.03 * open);
        // The rest of it is still in the ground.
        b.chain(30, 1, new double[]{-.1, .66, 0, -.7, .58, 0, -1.4, .34, 0, -2.1, .06, 0, -2.7, -.12, 0}, new double[]{.4, .45, .4, .28, .14}, .14, .2, .45, .8, .95);
        for (int i = 0; i < 5; i++) for (int s = -1; s <= 1; s += 2)
            b.chain(33 + i, 1, new double[]{-.25 - .3 * i, 1 - .1 * i - .02 * i * i, .12 * s, -.38 - .3 * i, 1.17 - .12 * i - .025 * i * i, .13 * s}, new double[]{.08, .012}, .14 + .08 * i);
        return b;
    }
    private static double jaw(double u) { return mixN(.27, .12, smooth(.6, 2.6, u)); }
    private static void fang(Bones b, double u, double v, double w, double high, int whose) { b.chain(whose, 1, new double[]{u, v, w, u + .02, v + high * .6, w * 1.02, u + .05, v + high, w}, new double[]{.06, .035, .006}, .1); }

    /** A running stag. {@code gait}: where in its stride; {@code toss}: how far the head is down (-) or thrown up (+). */
    static Bones stag(double gait, double toss) {
        Bones b = new Bones();
        curl(b, 2, .3, .145, .55, 1.4, 0, .86, 1.76, 0, 1.08, 2.14, 0);
        b.chain(3, 1, new double[]{.72, 1.36, 0, .98, 1.72, 0, 1.14, 1.98, 0}, new double[]{.19, .13, .08}, .3);
        b.chain(4, 1, new double[]{1.06, 2.2, 0, 1.26, 2.16, 0, 1.5, 2.03, 0, 1.66, 1.95, 0}, new double[]{.16, .145, .095, .075}, .12);
        for (int s = -1; s <= 1; s += 2) {
            b.chain(6, 1, new double[]{1.02, 2.27, .1 * s, .9, 2.34, .26 * s, .8, 2.35, .38 * s}, new double[]{.045, .065, .01}, .12);
            curl(b, 7, .06, .018, 1.1, 2.3, .07 * s, .84, 2.62, .3 * s, .88, 3.04, .52 * s, 1.22, 3.36, .5 * s);
            curl(b, 8, .045, .01, .93, 2.47, .2 * s, 1.26, 2.6, .3 * s, 1.42, 2.86, .28 * s);
            curl(b, 9, .04, .01, .83, 2.78, .42 * s, 1.14, 2.9, .52 * s, 1.26, 3.12, .5 * s);
            curl(b, 10, .036, .009, .88, 3.04, .52 * s, .66, 3.2, .62 * s, .62, 3.44, .64 * s);
        }
        b.eyes(1.26, 2.19, .135, .036).turn(0, .55, 1.35, toss);
        b.chain(1, 1, new double[]{-.86, 1.36, 0, -.45, 1.36, 0, .05, 1.33, 0, .5, 1.38, 0, .7, 1.42, 0}, new double[]{.25, .3, .29, .34, .27}, .14);
        b.chain(5, 1, new double[]{-1.04, 1.5, 0, -1.2, 1.5, 0, -1.26, 1.38, 0}, new double[]{.07, .07, .02}, .3);
        leg(b, .55, gait, .18, 13); leg(b, .42, gait + .9, -.18, 11); leg(b, -.72, gait + 2.6, .18, 16); leg(b, -.6, gait + 3.5, -.18, 14);
        return b;
    }
    private static void leg(Bones b, double x, double ph, double w, int whose) {
        double a = .75 * Math.sin(ph), kx = x + .55 * Math.sin(a), ky = 1.15 - .55 * Math.cos(a), g = a - (.35 + .45 * Math.max(0, Math.cos(ph))), fx = kx + .6 * Math.sin(g), fy = ky - .6 * Math.cos(g);
        b.chain(whose, 1, new double[]{x, 1.28, w * .8, (x + kx) / 2, (1.28 + ky) / 2, w, kx, ky, w, mixN(kx, fx, .45), mixN(ky, fy, .45), w, fx, fy, w, fx + .05, fy - .07, w}, new double[]{.19, .125, .075, .048, .05, .06}, .14, .14, .2, .3, .5, .6);
    }
    /** A smooth line through a few points, thinning as it goes. */
    private static void curl(Bones b, int whose, double from, double to, double... p) {
        int m = p.length / 3, each = 5, n = (m - 1) * each;
        double[] q = new double[(n + 1) * 3], r = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            int a = Math.min(m - 2, i / each);
            double k = i / (double) each - a;
            for (int x = 0; x < 3; x++) {
                double w = p[Math.max(0, a - 1) * 3 + x], y = p[a * 3 + x], z = p[(a + 1) * 3 + x], v = p[Math.min(m - 1, a + 2) * 3 + x];
                q[i * 3 + x] = .5 * (2 * y + (z - w) * k + (2 * w - 5 * y + 4 * z - v) * k * k + (3 * y - w - 3 * z + v) * k * k * k);
            }
            r[i] = mixN(from, to, i / (double) n);
        }
        b.chain(whose, 1, q, r, .1);
    }
    /** A heron on its legs; {@code jab}: 0 drawn back, 1 beak out as far as it goes. */
    static Bones heron(double jab) {
        Bones b = new Bones();
        double[] neck = curve(6, mixN(.18, .3, jab), mixN(1.72, 1.75, jab), mixN(.62, .85, jab), mixN(2.1, 1.85, jab), mixN(.22, 1.35, jab), mixN(2.55, 1.72, jab), mixN(.5, 1.95, jab), mixN(2.98, 1.5, jab));
        int n = neck.length / 2;
        double x = neck[n * 2 - 2], y = neck[n * 2 - 1];
        b.chain(3, 1, new double[]{x, y, 0, x + .14, y, 0, x + .62, y - .02, 0, x + 1.18, y - .04, 0}, new double[]{.15, .1, .05, .008}, .1);
        for (int s = -1; s <= 1; s += 2) b.chain(4, 1, new double[]{x - .05, y + .12, .03 * s, x - .4, y + .14, .06 * s, x - .78, y + .04 + .03 * s, .09 * s}, new double[]{.05, .035, .008}, .2);
        b.eyes(x + .09, y + .05, .115, .032).turn(0, x, y, mixN(-.12, -.3, jab));
        b.chain(1, 1, new double[]{-1.2, 1.2, 0, -.75, 1.42, 0, -.3, 1.58, 0, .12, 1.68, 0, .34, 1.74, 0}, new double[]{.06, .18, .27, .25, .15}, .3, .16, .14, .14, .14);
        for (int s = -1; s <= 1; s += 2) b.chain(6 + s, 1, new double[]{.12, 1.78, .17 * s, -.45, 1.58, .21 * s, -1.15, 1.22, .1 * s}, new double[]{.14, .15, .03}, .18);
        double[] p = new double[n * 3], r = new double[n];
        for (int i = 0; i < n; i++) { p[i * 3] = neck[i * 2]; p[i * 3 + 1] = neck[i * 2 + 1]; r[i] = .15 - .075 * Math.sin(Math.PI * i / n); }
        b.chain(2, 1, p, r, .12);
        b.chain(10, 1, new double[]{-.12, 1.45, .1, -.02, .75, .1, -.12, .04, .1, .2, .02, .12}, new double[]{.07, .045, .036, .02}, .14, .2, .4, .5);
        return b.chain(11, 1, new double[]{-.35, 1.42, -.1, .1, 1, -.1, -.12, .66, -.1}, new double[]{.07, .045, .026}, .14);
    }
    private static final double[] WING = {.12, .5, .6, .78, 1.3, .82, 2, .6, 2.55, .22};
    /** An owl seen from above, its head along v and its back up. {@code k}: how far its wings are out. */
    static Bones owl(double k) {
        Bones b = new Bones();
        double fold = .22 + .78 * k;
        for (int s = -1; s <= 1; s += 2) {
            // Its feathers, longest at the tip; then a second row half as long over the roots of them.
            for (int row = 0; row < 2; row++) for (int i = 0, n = row == 0 ? 14 : 11; i < n; i++) {
                double x = 1 - i / (n - .3) * .97, at = x * 4;
                int j = Math.min(3, (int) at);
                double u = mixN(WING[j * 2], WING[j * 2 + 2], at - j), v = mixN(WING[j * 2 + 1], WING[j * 2 + 3], at - j), turn = mixN(.02, 1.25, smooth(.35, 1, x));
                double l = (x > .55 ? 1.15 - .25 * Math.abs(x - .85) : .98 + .12 * Math.sin(x * 5)) * (row == 0 ? 1 : .52), up = row * .05, wide = row == 0 ? 1.05 : 1;
                double[] p = new double[12];
                for (int m = 0; m < 4; m++) { double q = FEATHER[m]; p[m * 3] = (u + Math.sin(turn) * l * q) * s * fold; p[m * 3 + 1] = v - Math.cos(turn) * l * q - .05 * q * q; p[m * 3 + 2] = up - .05 * q * q; }
                b.chain(i * 2 + (row == 0 ? 60 : 100), 1, p, new double[]{.05 * wide, .085 * wide, .08 * wide, .03 * wide}, .14, .14, .2, .42);
            }
            double[] p = new double[15];
            for (int m = 0; m < 5; m++) { p[m * 3] = WING[m * 2] * s * fold; p[m * 3 + 1] = WING[m * 2 + 1]; p[m * 3 + 2] = .03; }
            b.chain(50, 1, p, new double[]{.13, .11, .09, .07, .035}, .14);
            b.chain(54, 1, new double[]{.2 * s, 1.06, .12, .3 * s, 1.1, .24, .36 * s, 1.08, .42}, new double[]{.12, .08, .01}, .14);
            b.add(.15 * s, 1.22, .14, .055, .25, .15 * s, 1.27, .13, .055, .25, 1, 1, 0, 0);
        }
        for (int i = -2; i <= 2; i++) b.chain(44 + i, 1, new double[]{.09 * i, -.4, 0, .13 * i, -.95, -.02, .17 * i, -1.42 + .05 * Math.abs(i), -.04}, new double[]{.1, .12, .05}, .14, .2, .45);
        return b.chain(40, 1, new double[]{0, .95, .08, 0, .45, .02, 0, -.1, 0, 0, -.6, 0}, new double[]{.34, .33, .29, .16}, .14);
    }
    private static final double[] FEATHER = {0, .35, .75, 1};

    /** One of those, standing on the ground along {@code dir}, coming up out of it as {@code k} goes 0 to 1. */
    static void beast(Canvas c, Bones b, Vec3 at, Vec3 dir, double size, double k, double a) {
        if (!c.soft() || k <= .01) return;
        double g = smooth(0, 1, k), wide = size * mixN(.7, 1, g);
        for (int i = 0; i < b.n * Bones.EACH; i += Bones.EACH) {
            for (int j = i; j < i + 10; j += 5) { double u = b.b[j], v = b.b[j + 1], w = b.b[j + 2]; b.b[j] = at.x + (dir.x * u - dir.z * w) * wide; b.b[j + 1] = at.y + v * size * g - .12 * size * (1 - g); b.b[j + 2] = at.z + (dir.z * u + dir.x * w) * wide; }
            b.b[i + 3] *= size; b.b[i + 8] *= size;
        }
        a *= smooth(0, .3, k);
        seated(c, b, at, .5 * size, a, 1);
        dark(c, b, new Look().a(a).ground(at.y).melt(.3 * size).most(380));
    }

    // ---- People

    /** A box of a body: its middle, half its sizes from the longest, and which way each runs. */
    private record Box(Vec3 at, double l, double w, double t, Vec3 along, Vec3 across, Vec3 through) {
        Vec3 up() { Vec3 d = along; if (l / t < 1.3) { if (Math.abs(across.y) > Math.abs(d.y)) d = across; if (Math.abs(through.y) > Math.abs(d.y)) d = through; } return d.y < 0 ? d.scale(-1) : d; }
        Vec3 end(int s) { return at.add(along.scale(l * s)); }
    }
    private static Vec3 corner(double[] p, int i) { return new Vec3(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]); }
    private static Box box(double[] p) {
        if (p.length != 24) return null;
        Vec3 o = corner(p, 0), middle = Vec3.ZERO;
        Vec3[] e = new Vec3[7];
        for (int i = 0; i < 8; i++) { middle = middle.add(corner(p, i).scale(.125)); if (i > 0) e[i - 1] = corner(p, i).subtract(o); }
        Arrays.sort(e, java.util.Comparator.comparingDouble(Vec3::lengthSqr));
        // The three edges from one corner: the shortest, and then the shortest that are square to those before.
        Vec3[] edge = new Vec3[3];
        int n = 0;
        for (int i = 0; i < 7 && n < 3; i++) {
            boolean square = e[i].lengthSqr() > 1e-8;
            for (int j = 0; j < n && square; j++) square = Math.abs(e[i].dot(edge[j])) < .02 * e[i].length() * edge[j].length();
            if (square) edge[n++] = e[i];
        }
        if (n < 3) return null;
        return new Box(middle, edge[2].length() / 2, edge[1].length() / 2, edge[0].length() / 2, edge[2].normalize(), edge[1].normalize(), edge[0].normalize());
    }
    /** What a limb's boxes run through, from the joint it hangs from to its end. */
    private static Vec3[] limb(List<Box> boxes, Vec3 joint, double near) {
        List<Vec3> out = new ArrayList<>();
        Vec3 at = joint;
        for (int part = 0; part < 3; part++) {
            Box best = null;
            int from = 1;
            double least = near;
            for (Box b : boxes) for (int s = -1; s <= 1; s += 2) { double d = b.end(s).distanceTo(at); if (d < least) { least = d; best = b; from = s; } }
            if (best == null) break;
            if (part == 0) out.add(best.end(from));
            out.add(at = best.end(-from));
            boxes.remove(best);
            Box used = best;
            // Sleeves and trouser legs lie over the same limb.
            boxes.removeIf(b -> b.at.distanceTo(used.at) < used.t * .8);
            near = used.t * 1.6;
        }
        return out.isEmpty() ? null : out.toArray(Vec3[]::new);
    }
    private static Vec3 on(Vec3[] limb, double k) {
        double all = 0;
        for (int i = 1; i < limb.length; i++) all += limb[i].distanceTo(limb[i - 1]);
        k *= all;
        for (int i = 1; i < limb.length; i++) { double l = limb[i].distanceTo(limb[i - 1]); if (k <= l || i == limb.length - 1) return limb[i - 1].lerp(limb[i], l < 1e-6 ? 0 : k / l); k -= l; }
        return limb[0];
    }

    /**
     * What stands where somebody's shadow lay, with nobody in it: a body in their own pose, longer in the leg, on a long neck, with
     * hands that are too big and an end that never gets as far as the ground. {@code lie}: which way it lay; {@code front}: which way it looks; {@code angle}: how far
     * up from there it has stood; {@code k}: its size; {@code wild}: it has stopped listening, and won't keep still.
     */
    static void figure(Canvas c, ShadeOutline.Cast cast, Vec3 at, Vec3 lie, Vec3 front, double angle, double k, double a, double wild, boolean hands) {
        if (!c.soft() || a <= .01) return;
        double sn = Math.sin(Math.min(angle, Math.PI / 2)), cs = Math.cos(angle), t = c.time();
        Person p = new Person(at, lie, sn, cs, k, t, wild, new Bones());
        List<Box> boxes = new ArrayList<>();
        int bits = 0;
        for (double[] q : cast.pieces()) {
            Box b = box(q);
            if (b != null) { if (b.t > .04 && b.l > .06) boxes.add(b); }
            // Something thin in its hand, picture by picture.
            else if (q.length == 12 && bits < 60 && corner(q, 0).distanceTo(corner(q, 2)) < 1.4) {
                Vec3 o = corner(q, 0), x = corner(q, 1).subtract(o), y = corner(q, 3).subtract(o);
                boolean along = x.lengthSqr() > y.lengthSqr();
                Vec3 far = along ? x : y, wide = along ? y : x, from = o.add(wide.scale(.5));
                p.run(90, 1, new Vec3[]{from, from.add(far)}, Math.max(.03, wide.length() * .55), Math.max(.03, wide.length() * .55)); bits++;
            }
        }
        if (boxes.isEmpty()) return;
        if (!human(p, boxes, front, hands)) for (int i = 0; i < boxes.size(); i++) creature(p, boxes.get(i), i, boxes);
        seated(c, p.to, at, .42 * k, a * sn, 1);
        dark(c, p.to, new Look().a(a).ground(at.y).melt(.5 * k).most(340));
    }
    private record Person(Vec3 at, Vec3 lie, double sn, double cs, double k, double time, double wild, Bones to) {
        private void put(Vec3 p, double[] o, int i) {
            double y = p.y < .75 ? p.y * 1.35 : p.y + .26, off = .03 * Math.sin(time * .08) * y + wild * .05 * y * Math.sin(time * .9 + y * 2), up = y * k * sn, out = y * k * cs;
            o[i] = at.x + (p.x - lie.z * off) * k + lie.x * out; o[i + 1] = at.y + up; o[i + 2] = at.z + (p.z + lie.x * off) * k + lie.z * out;
        }
        void run(int whose, double much, Vec3[] p, double... r) {
            double[] q = new double[p.length * 3], s = new double[p.length], w = new double[p.length];
            for (int i = 0; i < p.length; i++) { put(p[i], q, i * 3); s[i] = .16 + .75 * Math.clamp(1 - (q[i * 3 + 1] - at.y) / (.6 * k), 0, 1); w[i] = r[i] * k; }
            to.chain(whose, much, q, w, s);
        }
        Vec3 put(Vec3 p) { double[] o = new double[3]; put(p, o, 0); return new Vec3(o[0], o[1], o[2]); }
    }
    /** A person, whoever or whatever walks as one: false when there is none to be found in these boxes. */
    private static boolean human(Person p, List<Box> all, Vec3 front, boolean hands) {
        Box head = null, chest = null;
        for (Box b : all) if (b.w / b.t > 1.35 && b.w / b.t < 2.6 && b.l / b.w > 1.15 && b.l / b.w < 2 && b.l > .1 && Math.abs(b.at.y) > .2 && (chest == null || b.l * b.w > chest.l * chest.w * 1.3)) chest = b;
        if (chest == null) return false;
        double g = chest.l / .375;
        for (Box b : all) if (b.l / b.t < 1.35 && b.l > .16 * g && b.l < .42 * g && b.at.subtract(chest.at).dot(chest.up()) > .3 * g && (head == null || b.l < head.l)) head = b;
        if (head == null) return false;
        Vec3 up = chest.up(), across = chest.across, m = chest.at;
        List<Box> rest = new ArrayList<>();
        for (Box b : all) if (b != head && b != chest && b.w / b.t < 1.6 && b.l / b.t > 1.1 && b.t > .05 * g && b.at.distanceTo(m) > .12 * g && b.at.distanceTo(head.at) > .2 * g) rest.add(b);
        Vec3[][] arm = new Vec3[2][], leg = new Vec3[2][];
        for (int i = 0; i < 2; i++) { int s = i * 2 - 1; arm[i] = limb(rest, m.add(up.scale(.33 * g)).add(across.scale(.37 * g * s)), .34 * g); leg[i] = limb(rest, m.subtract(up.scale(.39 * g)).add(across.scale(.12 * g * s)), .3 * g); }
        if (arm[0] == null && arm[1] == null || leg[0] == null || leg[1] == null) return false;
        Vec3 f = across.cross(up);
        if (f.dot(front) < 0) f = f.scale(-1);
        // A long narrow head on a neck, shoulders that slope, a waist, and legs that run out before they get to the ground.
        Vec3 top = head.up(), h = head.at, neck = m.add(up.scale(.4 * g));
        p.run(1, 1, new Vec3[]{h.add(top.scale(.12 * g)), h.subtract(top.scale(.02 * g)), h.subtract(top.scale(.16 * g)), h.subtract(top.scale(.25 * g)), neck, m.add(up.scale(.27 * g))}, .145 * g, .168 * g, .125 * g, .085 * g, .09 * g, .16 * g);
        for (int i = 0; i < 2; i++) {
            int s = i * 2 - 1;
            p.run(2 + 30 * i, 1, new Vec3[]{m.add(up.scale(.24 * g)).add(across.scale(.105 * g * s)), m.add(up.scale(.08 * g)).add(across.scale(.1 * g * s)), m.subtract(up.scale(.16 * g)).add(across.scale(.065 * g * s)), m.subtract(up.scale(.36 * g)).add(across.scale(.09 * g * s))}, .15 * g, .155 * g, .115 * g, .125 * g);
            if (arm[i] != null) {
                Vec3 near = arm[i][0], end = arm[i][arm[i].length - 1];
                p.run(3 + 30 * i, 1, new Vec3[]{neck, neck.lerp(near, .72), on(arm[i], .1), on(arm[i], .45), on(arm[i], .75), end}, .1 * g, .115 * g, .108 * g, .082 * g, .07 * g, .052 * g);
                if (hands) {
                    Vec3 a = p.put(on(arm[i], .6)), b = p.put(end), way = b.subtract(a);
                    way = way.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : way.normalize();
                    // Palms in, and the thumb to the front.
                    Vec3 out = f.subtract(way.scale(f.dot(way)));
                    out = out.lengthSqr() < 1e-4 ? across : out.normalize();
                    Vec3 in = across.scale(-s), face = in.subtract(way.scale(in.dot(way)));
                    face = face.subtract(out.scale(face.dot(out)));
                    face = face.lengthSqr() < 1e-4 ? way.cross(out) : face.normalize();
                    grasp(p.to, b.subtract(way.scale(.1 * p.k)), out.scale(-1), way, face, .56 * p.k * g, .55, .7, 1.25);
                }
            }
            p.run(4 + 30 * i, 1, new Vec3[]{m.subtract(up.scale(.28 * g)).add(across.scale(.1 * g * s)), on(leg[i], .12), on(leg[i], .42), on(leg[i], .7), on(leg[i], 1)}, .13 * g, .128 * g, .095 * g, .075 * g, .035 * g);
        }
        // And what hangs off it: torn edges with nothing holding them, that swing after it.
        for (int i = 0; i < 9; i++) {
            double th = i * TAU / 9 + .3, sw = .05 * Math.sin(p.time * .11 + i * 1.7), low = -.2 - .06 * (i % 3), length = .42 + .3 * hash(17, i);
            Vec3 out = across.scale(Math.cos(th) * .15 * g).add(f.scale(Math.sin(th) * .09 * g));
            Vec3[] q = new Vec3[4];
            for (int j = 0; j < 4; j++) { double y = FEATHER[j]; q[j] = m.add(up.scale(low * g)).add(out.scale(1 + .75 * y)).add(sw * y * y, -length * y * g, sw * y * y); }
            p.run(20 + i, 1, q, .075 * g, .07 * g, .045 * g, .01 * g);
        }
        return true;
    }
    /** Anything else, box by box, and round. */
    private static void creature(Person p, Box b, int whose, List<Box> all) {
        for (int i = 0; i < whose; i++) if (all.get(i).at.distanceTo(b.at) < .03) return;
        if (b.t < .055) return;
        if (b.w / b.t > 1.35) {
            int n = Math.min(9, (int) Math.round(b.w / b.t) + 1);
            for (int i = 0; i < n; i++) { Vec3 m = b.at.add(b.across.scale(mixN(-1, 1, i / (n - 1.0)) * (b.w - b.t * .8))); p.run(whose, 1, new Vec3[]{m.subtract(b.along.scale(b.l - b.t * .7)), m.add(b.along.scale(b.l - b.t * .7))}, b.t, b.t); }
            return;
        }
        double e = b.l - b.t * .6, q = Math.sqrt(b.w * b.t);
        Vec3 one = b.at.subtract(b.along.scale(e)), two = b.at.add(b.along.scale(e));
        boolean down = one.y > two.y;
        p.run(whose, 1, new Vec3[]{down ? one : two, down ? two : one}, q * .98, q * (b.l > b.t * 1.6 ? .58 : .95));
    }

    // ---- Standing there

    private record Lit(long at, Shadows.Light light) {}
    private static final Map<Long, Lit> LIGHTS = new HashMap<>();
    private static Level lightsOf;
    /** The light something at {@code at} stands in, kept for a few ticks. */
    private static Shadows.Light light(Canvas c, Vec3 at) {
        if (c.level == null) return new Shadows.Light(Shadows.Kind.SUN, new Vec3(-.45, .7, -.55), null, 1);
        if (lightsOf != c.level || LIGHTS.size() > 256) { LIGHTS.clear(); lightsOf = c.level; }
        long now = c.level.getGameTime(), key = BlockPos.containing(at.add(0, .05, 0)).asLong();
        Lit known = LIGHTS.get(key);
        if (known == null || Math.abs(now - known.at) > 6) LIGHTS.put(key, known = new Lit(now, Shadows.light(c.level, at, 1.6)));
        return known.light;
    }

    /** Which way the light is from {@code at}. */
    static Vec3 toLight(Canvas c, Vec3 at) { Shadows.Light l = light(c, at); Vec3 to = l.lamp() == null ? l.to() : l.lamp().subtract(at); return to.lengthSqr() < 1e-4 ? Canvas.UP : to.normalize(); }

    /** What darkens the ground where a body comes out of it, {@code r} round {@code at}, and the shadow it throws in its turn. */
    static void seated(Canvas c, Bones b, Vec3 at, double r, double a, double throws_) {
        if (a <= .02) return;
        double[] q = new double[48];
        for (int i = 0; i < 24; i++) { double g = i * TAU / 24, w = r * (1 + .1 * Math.sin(g * 3 + 1)); q[i * 2] = w * Math.cos(g); q[i * 2 + 1] = w * Math.sin(g); }
        ink(c, rows(List.of(q), r / 6), ground(c, at), new Ink().a(a).soft(r * .8).body(.85).rim(0).deep(.1).fine(.02));
        Shadows.Light light = light(c, at);
        if (throws_ <= 0 || light.strong() <= .05) return;
        Vec3 along = light.away(at), across = new Vec3(-along.z, 0, along.x);
        double cot = Math.min(3, light.length(at, 1.6) / 1.6);
        List<double[]> polys = new ArrayList<>(b.n);
        double[] ring = new double[32];
        for (int i = 0; i < b.n * Bones.EACH; i += Bones.EACH) {
            if (b.b[i + 10] < .6 || b.b[i + 11] > 0 || Math.max(b.b[i + 3], b.b[i + 8]) < .02) continue;
            for (int e = 0; e < 2; e++) {
                int k = i + e * 5;
                double x = b.b[k] - at.x, y = Math.max(0, b.b[k + 1] - at.y), z = b.b[k + 2] - at.z, u = x * across.x + z * across.z, v = x * along.x + z * along.z + y * cot, far = Math.hypot(u, v), m = far > 9 ? 9 / far : 1, w = b.b[k + 3];
                for (int j = 0; j < 8; j++) { ring[e * 16 + j * 2] = u * m + w * OCT[j * 2]; ring[e * 16 + j * 2 + 1] = v * m + w * OCT[j * 2 + 1]; }
            }
            polys.add(hull(ring, 16));
        }
        if (polys.isEmpty()) return;
        double much = light.lamp() != null ? .5 : mixN(.3, .42, c.daylight);
        ink(c, rows(polys, .1), ground(c, at, across, along), new Ink().ink(PLAIN).a(a * throws_ * Math.min(1, light.strong() * 1.6)).body(much).soft(softer(.05, .07, .3)).rim(0).blue(.5).deep(0).fine(.022));
    }
    private static final double[] OCT = new double[16];
    static { for (int i = 0; i < 8; i++) { OCT[i * 2] = Math.cos(i * TAU / 8); OCT[i * 2 + 1] = Math.sin(i * TAU / 8); } }

    // ---- Painting it

    /** How a body is painted. */
    static final class Look {
        /** How much of it there is; the height it comes up out of (none, unless it is given) and how far up from there it is still coming apart; how much light is on its edge; the finest a texel may be. */
        double a = 1, ground = Double.NaN, melt = .3, rim = 1, fine = .008;
        int most = 300;
        Look a(double v) { a = v; return this; }
        Look ground(double v) { ground = v; return this; }
        Look melt(double v) { melt = v; return this; }
        Look rim(double v) { rim = v; return this; }
        Look fine(double v) { fine = v; return this; }
        Look most(int v) { most = v; return this; }
    }

    private static final int MOST = ShadeFilm.KEPT, SIZE = MOST * MOST, WRAP = 64;
    private static final float[] MUCH = new float[SIZE], DEEPS = new float[SIZE], NX = new float[SIZE], NY = new float[SIZE], NZ = new float[SIZE], FLOW = new float[SIZE], GLOW = new float[SIZE], WHOSE = new float[SIZE];
    private static final int[] OUT = new int[SIZE];
    /** Three octaves of soft noise that repeats, 0 to 1: what frays it and lies unevenly in it. */
    private static final float[] NOISE = new float[WRAP * WRAP];
    static {
        for (int y = 0; y < WRAP; y++) for (int x = 0; x < WRAP; x++) NOISE[y * WRAP + x] = octave(x, y, 8, 3) * .6F + octave(x, y, 16, 7) * .28F + octave(x, y, 32, 11) * .12F;
    }
    private static float octave(int x, int y, int m, int seed) {
        float g = x * m / (float) WRAP, k = y * m / (float) WRAP;
        int i = (int) g, j = (int) k;
        float e = ease(g - i), f = ease(k - j);
        return Mth.lerp(f, Mth.lerp(e, lattice(i, j, m, seed), lattice(i + 1, j, m, seed)), Mth.lerp(e, lattice(i, j + 1, m, seed), lattice(i + 1, j + 1, m, seed)));
    }
    private static float lattice(int i, int j, int m, int seed) { return hash(i % m + 57 * (j % m), seed); }
    private static float ease(float x) { return x * x * (3 - 2 * x); }
    /** {@code x} and {@code y} in times round it, and not below -64. */
    private static float noise(float x, float y) {
        x = x * WRAP + 4096; y = y * WRAP + 4096;
        int i = (int) x, j = (int) y;
        float a = x - i, b = y - j;
        int p = i & WRAP - 1, q = p + 1 & WRAP - 1, r = (j & WRAP - 1) * WRAP, s = (j + 1 & WRAP - 1) * WRAP;
        return (NOISE[r + p] * (1 - a) + NOISE[r + q] * a) * (1 - b) + (NOISE[s + p] * (1 - a) + NOISE[s + q] * a) * b;
    }

    /** What painting them has cost a frame lately, in milliseconds: past a few, texels get bigger. */
    private static double strain, spent;
    private static float spentIn = Float.NaN;

    /** Paints bodies from where the eye is and puts them there. */
    static void dark(Canvas c, Bones b, Look o) {
        if (!c.soft() || b.n == 0 || o.a <= .01) return;
        long from = System.nanoTime();
        if (c.partial != spentIn) { strain += (spent - strain) * .1; spent = 0; spentIn = c.partial; }
        paint(c, b, o, 0);
        spent += (System.nanoTime() - from) / 1e6;
    }

    private static void paint(Canvas c, Bones bones, Look o, int cuts) {
        double[] b = bones.b;
        int n = bones.n;
        double x0 = 1e9, y0 = 1e9, z0 = 1e9, x1 = -1e9, y1 = -1e9, z1 = -1e9;
        for (int i = 0; i < n * Bones.EACH; i += Bones.EACH) for (int k = i; k < i + 10; k += 5) {
            double r = b[k + 3];
            x0 = Math.min(x0, b[k] - r); y0 = Math.min(y0, b[k + 1] - r); z0 = Math.min(z0, b[k + 2] - r); x1 = Math.max(x1, b[k] + r); y1 = Math.max(y1, b[k + 1] + r); z1 = Math.max(z1, b[k + 2] + r);
        }
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 look = new Vec3(cam.getLookVector()), mid = new Vec3((x0 + x1) / 2 - c.cx, (y0 + y1) / 2 - c.cy, (z0 + z1) / 2 - c.cz);
        double reach = .5 * Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0)), far = mid.length();
        // Nothing of it in view.
        if (far > reach && Math.acos(Math.clamp(mid.dot(look) / far, -1, 1)) - Math.asin(reach / far) > Math.toRadians(68)) return;
        Vec3 f = far < .3 ? look : mid.scale(1 / far), r = f.cross(Canvas.UP);
        r = r.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : r.normalize();
        Vec3 u = r.cross(f);
        double Z = Math.max(.3, far);
        // One that goes far round the eye can't be painted flat in one piece.
        double wide = 0, high = 0, least = 1;
        for (int i = 0; i < n * Bones.EACH; i += Bones.EACH) {
            double x = (b[i] + b[i + 5]) / 2 - c.cx, y = (b[i + 1] + b[i + 6]) / 2 - c.cy, z = (b[i + 2] + b[i + 7]) / 2 - c.cz, l = Math.max(1e-6, Math.sqrt(x * x + y * y + z * z));
            least = Math.min(least, (x * f.x + y * f.y + z * f.z) / l);
            wide = Math.max(wide, Math.abs(x * r.x + y * r.y + z * r.z) / l); high = Math.max(high, Math.abs(x * u.x + y * u.y + z * u.z) / l);
        }
        if (least < .5 && cuts < 3 && n > 1) {
            Vec3 by = wide >= high ? r : u;
            Bones one = new Bones(), two = new Bones();
            for (int i = 0; i < n * Bones.EACH; i += Bones.EACH) {
                double on = ((b[i] + b[i + 5]) / 2 - c.cx) * by.x + ((b[i + 1] + b[i + 6]) / 2 - c.cy) * by.y + ((b[i + 2] + b[i + 7]) / 2 - c.cz) * by.z;
                (on < 0 ? one : two).add(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5], b[i + 6], b[i + 7], b[i + 8], b[i + 9], b[i + 10], b[i + 11], b[i + 12], b[i + 13]);
            }
            if (one.n > 0 && two.n > 0) { paint(c, one, o, cuts + 1); paint(c, two, o, cuts + 1); return; }
        }
        // Every bone as the eye has it: where its ends are on the plane, how far, how thick.
        float[] p = new float[n * 15];
        int m = 0;
        double left = 1e9, right = -1e9, low = 1e9, top = -1e9;
        for (int i = 0; i < n * Bones.EACH; i += Bones.EACH) {
            double ax = b[i] - c.cx, ay = b[i + 1] - c.cy, az = b[i + 2] - c.cz, bx = b[i + 5] - c.cx, by = b[i + 6] - c.cy, bz = b[i + 7] - c.cz, da = ax * f.x + ay * f.y + az * f.z, db = bx * f.x + by * f.y + bz * f.z, ra = b[i + 3], rb = b[i + 8], sa = b[i + 4], sb = b[i + 9];
            if (da < NEAR && db < NEAR) continue;
            if (da < NEAR) { double k = (NEAR - da) / (db - da); ax += (bx - ax) * k; ay += (by - ay) * k; az += (bz - az) * k; ra += (rb - ra) * k; sa += (sb - sa) * k; da = NEAR; }
            if (db < NEAR) { double k = (NEAR - db) / (da - db); bx += (ax - bx) * k; by += (ay - by) * k; bz += (az - bz) * k; rb += (ra - rb) * k; sb += (sa - sb) * k; db = NEAR; }
            double ka = Z / da, kb = Z / db, wa = ra * ka, wb = rb * kb, xa = (ax * r.x + ay * r.y + az * r.z) * ka, ya = (ax * u.x + ay * u.y + az * u.z) * ka, xb = (bx * r.x + by * r.y + bz * r.z) * kb, yb = (bx * u.x + by * u.y + bz * u.z) * kb;
            int q = m++ * 15;
            p[q] = (float) xa; p[q + 1] = (float) ya; p[q + 2] = (float) da; p[q + 3] = (float) wa; p[q + 4] = (float) sa; p[q + 5] = (float) xb; p[q + 6] = (float) yb; p[q + 7] = (float) db; p[q + 8] = (float) wb; p[q + 9] = (float) sb;
            p[q + 10] = (float) b[i + 10]; p[q + 11] = (float) b[i + 11]; p[q + 12] = (float) b[i + 12]; p[q + 13] = (float) b[i + 13]; p[q + 14] = (float) (Z / Math.min(da, db));
            double ea = wa * (1 + sa) + .02, eb = wb * (1 + sb) + .02;
            left = Math.min(left, Math.min(xa - ea, xb - eb)); right = Math.max(right, Math.max(xa + ea, xb + eb)); low = Math.min(low, Math.min(ya - ea, yb - eb)); top = Math.max(top, Math.max(ya + ea, yb + eb));
        }
        if (m == 0 || right <= left || top <= low) return;
        // Only what the screen could show of it: one that is close by is mostly outside it.
        double half = Z * 2.4, cx = look.dot(f) > .35 ? look.dot(r) / look.dot(f) * Z : 0, cy = look.dot(f) > .35 ? look.dot(u) / look.dot(f) * Z : 0;
        left = Math.max(left, cx - half); right = Math.min(right, cx + half); low = Math.max(low, cy - half); top = Math.min(top, cy + half);
        if (right <= left || top <= low) return;
        int most = Math.min(MOST, o.most);
        double coarse = Math.clamp(strain / 3, 1, 2.2), px = Math.max(Math.max(o.fine * Math.max(1, coarse * .8), Z * .0021 * coarse), Math.max(right - left, top - low) / most);
        int w = Math.clamp((int) Math.ceil((right - left) / px), 2, most), h = Math.clamp((int) Math.ceil((top - low) / px), 2, most);

        Shadows.Light light = light(c, new Vec3((x0 + x1) / 2, Double.isNaN(o.ground) ? (y0 + y1) / 2 : o.ground, (z0 + z1) / 2));
        Vec3 to = light.lamp() != null ? light.lamp().subtract(mid.x + c.cx, mid.y + c.cy, mid.z + c.cz) : light.to();
        to = to.lengthSqr() < 1e-4 ? Canvas.UP : to.normalize();
        Paint paint = new Paint(p, m, w, h, (float) left, (float) low, (float) px, (c.time() * .0035F) % 1, o, (float) (c.cy - o.ground), (float) Z,
                new float[]{(float) to.dot(r), (float) to.dot(u), (float) -to.dot(f)}, new float[]{(float) (f.y * Z), (float) r.y, (float) u.y, (float) -f.y},
                light.lamp() != null, (float) smooth(.2, .8, c.daylight), light.kind() == Shadows.Kind.NONE ? .45F : Math.clamp(.45F + light.strong(), .5F, 1));
        int bands = w * h < 6000 ? 1 : Math.clamp(h / 24, 1, 12);
        if (bands == 1) paint.band(0, h); else IntStream.range(0, bands).parallel().forEach(i -> paint.band(h * i / bands, h * (i + 1) / bands));
        net(c, paint, f, r, u, o.a);
    }
    private static final double NEAR = .1;

    private static float step(float a, float b, float x) { float k = (x - a) / (b - a); return k <= 0 ? 0 : k >= 1 ? 1 : k * k * (3 - 2 * k); }

    /** One picture: each band of its lines is painted on its own. */
    private record Paint(float[] p, int n, int w, int h, float x0, float y0, float px, float time, Look look, float over, float z, float[] sun, float[] rise, boolean lamp, float day, float strong) {
        void band(int from, int to) {
            Arrays.fill(MUCH, from * w, to * w, 0);
            for (int i = 0; i < n; i++) bone(i, i * 15, from, to);
            shade(from, to);
        }
        private void bone(int id, int o, int from, int to) {
            float ax = p[o], ay = p[o + 1], az = p[o + 2], ra = p[o + 3], sa = p[o + 4], bx = p[o + 5], by = p[o + 6], bz = p[o + 7], rb = p[o + 8], sb = p[o + 9], much = p[o + 10], lit = p[o + 11], whose = p[o + 12], along = p[o + 13], near = p[o + 14];
            float dx = bx - ax, dy = by - ay, dz = (bz - az) * near, l2 = Math.max(1e-9F, dx * dx + dy * dy), flat = (float) Math.sqrt(l2), length = (float) Math.sqrt(l2 + dz * dz), lean = dz / length, sn = Math.max(.05F, flat / length);
            float wa = ra * (1 + sa) + px, wb = rb * (1 + sb) + px;
            int i0 = Math.max(0, (int) ((Math.min(ax - wa, bx - wb) - x0) / px)), i1 = Math.min(w - 1, (int) ((Math.max(ax + wa, bx + wb) - x0) / px) + 1), j0 = Math.max(from, (int) ((Math.min(ay - wa, by - wb) - y0) / px)), j1 = Math.min(to - 1, (int) ((Math.max(ay + wa, by + wb) - y0) / px) + 1);
            float seed = whose * .37F % 1, second = seed * 1.7F - time;
            for (int j = j0; j <= j1; j++) for (int i = i0; i <= i1; i++) {
                float x = x0 + (i + .5F) * px - ax, y = y0 + (j + .5F) * px - ay, k = Math.clamp((x * dx + y * dy) / l2, 0, 1), r = ra + (rb - ra) * k, soft = sa + (sb - sa) * k, ex = x - dx * k, ey = y - dy * k, m = ex * ex + ey * ey, far = r * (1 + soft) + px;
                if (m > far * far) continue;
                float q = (float) Math.sqrt(m) / r;
                // It frays where it is soft, and the fraying runs along it.
                float g = noise((x * dy - y * dx) / flat / r * .3F + seed, (along + k * length / near) * .32F + second), edge = Math.max(soft, px / r * .9F), a = much * (1 - step(1 - edge, 1 + edge * .9F, q + (g - .5F) * 2.2F * soft));
                if (a <= .003F) continue;
                // Where the eye meets it: on its side, or on the round of one of its ends.
                float nx, ny, nz, z, hh = (float) Math.sqrt(Math.max(0, 1 - q * q)) * r, back = k - hh / sn * lean / length;
                if (back >= 0 && back <= 1) {
                    nx = (x - dx * back) / r; ny = (y - dy * back) / r; nz = (float) Math.sqrt(Math.max(0, 1 - Math.min(1, nx * nx + ny * ny)));
                    z = az + (bz - az) * back - nz * r / near;
                } else {
                    float e = back > 1 ? 1 : 0, cx = x - dx * e, cy = y - dy * e, big = e > 0 ? rb : ra, l = Math.max(1e-6F, (float) Math.sqrt(cx * cx + cy * cy)), t = Math.min(1, l / big);
                    nx = cx / l * t; ny = cy / l * t; nz = (float) Math.sqrt(1 - t * t); z = az + (bz - az) * e - nz * big / near;
                }
                int at = j * w + i;
                float a0 = MUCH[at];
                if (a0 <= .003F) { MUCH[at] = a; DEEPS[at] = z; NX[at] = nx; NY[at] = ny; NZ[at] = nz; FLOW[at] = g; GLOW[at] = lit; WHOSE[at] = whose; continue; }
                // Run together: near a seam two are one, further off the nearer hides the other as far as there is any of it. One limb's own joints meet cleanly.
                boolean own = WHOSE[at] == whose;
                float run = (own ? .14F : .75F) * Math.min(r / near, .3F), front = Math.clamp(.5F + (DEEPS[at] - z) / (2 * run), 0, 1), w2 = a * (front + (1 - front) * (1 - a0)), w1 = a0 * (1 - front + front * (1 - a)), s = w2 / Math.max(1e-5F, w1 + w2), v = 1 - s;
                DEEPS[at] = DEEPS[at] * v + z * s; NX[at] = NX[at] * v + nx * s; NY[at] = NY[at] * v + ny * s; NZ[at] = NZ[at] * v + nz * s; FLOW[at] = FLOW[at] * v + g * s; GLOW[at] = GLOW[at] * v + lit * s;
                MUCH[at] = own ? Math.max(a0, a) : 1 - (1 - a0) * (1 - a);
                if (s > .5F) WHOSE[at] = whose;
            }
        }
        /** The light on it: from where the sun is, a breath of sky from above, and a thin line where it turns away. */
        private void shade(int from, int to) {
            boolean ground = !Double.isNaN(look.ground);
            float melt = (float) look.melt, rim = Mth.lerp(day, .5F, .3F) * (float) look.rim, much = strong;
            float r1 = (lamp ? Mth.lerp(day, .15F, .12F) : Mth.lerp(day, .06F, .125F)) * much, g1 = (lamp ? Mth.lerp(day, .105F, .12F) : Mth.lerp(day, .07F, .13F)) * much, b1 = (lamp ? Mth.lerp(day, .07F, .13F) : Mth.lerp(day, .115F, .16F)) * much, r2 = Mth.lerp(day, .013F, .03F), g2 = Mth.lerp(day, .02F, .042F), b2 = Mth.lerp(day, .05F, .088F);
            for (int j = from; j < to; j++) for (int i = 0, m = j * w; i < w; i++, m++) {
                float a = MUCH[m];
                if (a <= .003F) { OUT[m] = 0; continue; }
                float flow = FLOW[m], up = 1;
                if (ground) {
                    float high = over + (rise[0] + rise[2] * (y0 + (j + .5F) * px) + rise[1] * (x0 + (i + .5F) * px)) * DEEPS[m] / z, x = high + (flow - .5F) * melt * 1.3F;
                    a *= step(-.03F, melt, x); up = step(0, melt * 2.2F, x);
                    if (a <= .003F) { OUT[m] = 0; MUCH[m] = 0; continue; }
                }
                float nx = NX[m] + (flow - .5F) * .5F, ny = NY[m], nz = NZ[m], l = 1 / Math.max(1e-4F, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
                nx *= l; ny *= l; nz *= l;
                float face = Math.max(0, nx * sun[0] + ny * sun[1] + nz * sun[2]), on = face * (float) Math.sqrt(Math.sqrt(face)) * (.4F + 1.2F * flow) * up, over = .5F + .5F * (ny * rise[2] + nz * rise[3]), sky = over * over * (.5F + flow) * up, turn = 1 - nz, edge = turn * turn * turn * turn * step(-.15F, .6F, nx * sun[0] + ny * sun[1]) * (1 - .7F * step(.8F, 1, MUCH[m])) * rim * up, eye = GLOW[m];
                float r = MOON[0] * eye + INK[0] * .7F + r1 * on + r2 * sky + MOON[0] * edge, g = MOON[1] * eye + INK[1] * .7F + g1 * on + g2 * sky + MOON[1] * edge, b = MOON[2] * eye + INK[2] * .7F + b1 * on + b2 * sky + MOON[2] * edge;
                MUCH[m] = a;
                OUT[m] = (int) (Math.min(1, a) * 255 + .5F) << 24 | (int) (Math.min(1, b) * 255 + .5F) << 16 | (int) (Math.min(1, g) * 255 + .5F) << 8 | (int) (Math.min(1, r) * 255 + .5F);
            }
        }
    }

    // ---- Putting it there

    private static final int CELL = 5;
    private static float[] deep = new float[64 * 64], cover = new float[64 * 64], at = new float[3 * 64 * 64];
    private static final float[] X = new float[3], Y = new float[3], Z3 = new float[3], A = new float[3];

    /** Laid on a net that bends to its front, so whatever is nearer or further is before or behind it. */
    private static void net(Canvas c, Paint p, Vec3 f, Vec3 r, Vec3 u, double a) {
        int nu = Math.clamp((p.w + CELL - 1) / CELL, 1, 58), nv = Math.clamp((p.h + CELL - 1) / CELL, 1, 58), wide = nu + 1, size = wide * (nv + 1);
        boolean any = false;
        for (int j = 0, k = 0; j <= nv; j++) for (int i = 0; i <= nu; i++, k++) {
            int x = Math.min(p.w - 1, i * p.w / nu), y = Math.min(p.h - 1, j * p.h / nv);
            float w = 0, z = 0;
            for (int m = -3; m <= 3; m += 3) for (int l = -3; l <= 3; l += 3) { int s = x + l, t = y + m; if (s < 0 || t < 0 || s >= p.w || t >= p.h) continue; float q = MUCH[t * p.w + s]; if (q <= 0) continue; w += q; z += q * DEEPS[t * p.w + s]; }
            deep[k] = w > .05F ? z / w : 0; any |= w > .05F;
            cover[k] = MUCH[y * p.w + x];
        }
        if (!any) return;
        // Where there is none of it, as far off as the nearest there is.
        for (boolean left = true; left; ) {
            left = false;
            for (int k = 0; k < size; k++) {
                if (deep[k] != 0) continue;
                int i = k % wide;
                float w = 0, z = 0;
                if (i > 0 && deep[k - 1] > 0) { w++; z += deep[k - 1]; } if (i < nu && deep[k + 1] > 0) { w++; z += deep[k + 1]; }
                if (k >= wide && deep[k - wide] > 0) { w++; z += deep[k - wide]; } if (k + wide < size && deep[k + wide] > 0) { w++; z += deep[k + wide]; }
                if (w > 0) deep[k] = -z / w; else left = true;
            }
            for (int k = 0; k < size; k++) if (deep[k] < 0) deep[k] = -deep[k];
        }
        for (int j = 0, k = 0; j <= nv; j++) for (int i = 0; i <= nu; i++, k++) {
            float x = p.x0 + p.w * p.px * i / nu, y = p.y0 + p.h * p.px * j / nv, d = deep[k] / p.z;
            at[k * 3] = (float) (f.x * p.z + r.x * x + u.x * y) * d; at[k * 3 + 1] = (float) (f.y * p.z + r.y * x + u.y * y) * d; at[k * 3 + 2] = (float) (f.z * p.z + r.z * x + u.z * y) * d;
        }
        ShadeFilm.show(c, OUT, p.w, p.h, (float) Math.min(1, a), out -> {
            for (int j = 0; j < nv; j++) for (int i = 0; i < nu; i++) {
                int k = j * wide + i;
                for (int q = 0; q < 4; q++) { int s = q == 1 || q == 2 ? 1 : 0, t = q > 1 ? 1 : 0, l = (k + s + t * wide) * 3; out.addVertex(at[l], at[l + 1], at[l + 2]).setUv((i + s) * ShadeFilm.span / nu, (j + t) / (float) nv); }
            }
        });
        // Where it is thick it hides a cloud behind it (EffectDepth); its soft edge leaves no depth, or a pack's haze draws a pale line round it.
        for (int j = 0; j < nv; j++) for (int i = 0; i < nu; i++) { int k = j * wide + i; if (cover[k] + cover[k + 1] + cover[k + wide] + cover[k + wide + 1] < EffectDepth.SOLID / .62) continue; three(a, k, k + 1, k + wide + 1); three(a, k, k + wide + 1, k + wide); }
    }
    private static void three(double a, int i, int j, int k) { one(a, 0, i); one(a, 1, j); one(a, 2, k); EffectDepth.clip(X, Y, Z3, A); }
    private static void one(double a, int i, int k) { X[i] = at[k * 3]; Y[i] = at[k * 3 + 1]; Z3[i] = at[k * 3 + 2]; A[i] = .62F * cover[k] * (float) a; }
}
