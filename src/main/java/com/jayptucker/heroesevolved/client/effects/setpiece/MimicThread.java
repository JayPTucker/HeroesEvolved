package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static net.minecraft.util.Mth.*;

/**
 * What ties people together: gold thread, two strands of it laid round each other. A line of it from one to another ({@link #cord}), wound round an
 * arm ({@link #wound}), woven into something that'll stop an arrow ({@link #weave}), and the two other marks an empath leaves: a hand laid flat
 * ({@link #print}), and where something struck ({@link #struck}). Every colour a thread can be is somebody's.
 */
final class MimicThread {
    static final float[] GOLD = rgb(0xE8C27A), IVORY = rgb(0xFFF6E0), HALO = rgb(0x6B4422), GREY = rgb(0x9A968C);

    private MimicThread() {}

    static float[] tint(int power) { return rgb(com.jayptucker.heroesevolved.mimicry.MimicColors.color(power)); }

    /** Dimmer close to the camera, so nothing ending at your own chest is across your whole view. */
    static float near(Canvas c, Vec3 at) { return (float) Math.clamp((at.distanceTo(c.camera()) - .55) / 1.3, 0, 1); }

    /** From one to another, hanging as slack as {@code sag}; {@code shake} is a pluck that hasn't died away yet. */
    static Vec3[] hang(Vec3 from, Vec3 to, double sag, double shake, double clock) {
        Vec3 d = to.subtract(from), side = d.cross(UP);
        side = side.lengthSqr() < 1e-5 ? new Vec3(1, 0, 0) : side.normalize();
        int n = Math.clamp((int) (d.length() * 2.2), 8, 26);
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, belly = 4 * u * (1 - u);
            p[i] = from.add(d.scale(u)).add(side.scale(shake * belly * Math.sin(u * Math.PI * 5) * Math.cos(clock * 2.1))).subtract(0, sag * belly, 0);
        }
        return p;
    }
    /** How slack one is that far apart: it's only so long. */
    static double slack(Vec3 a, Vec3 b, double length) { return Math.max(.03, (length - a.distanceTo(b)) * .42); }

    /** Two strands laid round each other, {@code w} thick. {@code from}, {@code to}: how strong each end is. */
    static void cord(Canvas c, Vec3[] p, double w, float[] col, float from, float to) { cord(c, p, w, col, from, to, 1); }
    /** One that's only thread, with no light in it: what's worn. */
    static void yarn(Canvas c, Vec3[] p, double w, float[] col, float alpha) { cord(c, p, w, col, alpha, alpha, 0); }
    private static void cord(Canvas c, Vec3[] p, double w, float[] col, float from, float to, float light) {
        int n = p.length;
        if (n < 2 || c.solid() || Math.max(from, to) < .012F) return;
        double far = Math.min(p[0].distanceTo(c.camera()), Math.min(p[n - 1].distanceTo(c.camera()), p[n / 2].distanceTo(c.camera())));
        w *= Math.max(1, Math.min(2.6, far / 9));
        float[] a = new float[n];
        for (int i = 0; i < n; i++) a[i] = lerp(i / (n - 1F), from, to) * near(c, p[i]);
        if (c.soft()) c.ribbon(p, all(n, w * 2.7), HALO, times(a, .32F));
        // Far enough off, you can't see that it's two.
        if (far > 16) {
            if (c.soft()) c.ribbon(p, all(n, w), col, times(a, .95F)); else if (light > 0) c.ribbon(p, all(n, w * 1.8), col, times(a, .2F * light));
            return;
        }
        if (!c.soft() && light <= 0) return;
        double[] along = new double[n];
        for (int i = 1; i < n; i++) along[i] = along[i - 1] + p[i].distanceTo(p[i - 1]);
        int fine = Math.clamp((int) (along[n - 1] / Math.max(.02, w * 2.2)), n, 90);
        for (int s = 0; s < 2; s++) {
            Vec3[] q = new Vec3[fine + 1];
            float[] qa = new float[fine + 1];
            for (int i = 0, k = 0; i <= fine; i++) {
                double at = along[n - 1] * i / fine;
                while (k < n - 2 && along[k + 1] < at) k++;
                double u = along[k + 1] - along[k] < 1e-6 ? 0 : (at - along[k]) / (along[k + 1] - along[k]);
                Vec3 dir = p[k + 1].subtract(p[k]), one = dir.cross(UP);
                one = one.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : one.normalize();
                Vec3 two = one.cross(dir.lengthSqr() < 1e-8 ? UP : dir.normalize());
                double turn = at / (w * 7) * Math.PI + s * Math.PI;
                q[i] = p[k].lerp(p[k + 1], u).add(one.scale(Math.cos(turn) * w * .42)).add(two.scale(Math.sin(turn) * w * .42));
                qa[i] = lerp((float) u, a[k], a[k + 1]);
            }
            if (c.soft()) c.ribbon(q, all(fine + 1, w * .74), s == 0 ? mix(col, HALO, .14F) : mix(col, IVORY, .34F), times(qa, .95F));
            else if (s == 1) c.ribbon(q, all(fine + 1, w * .3), IVORY, times(qa, lerp(c.daylight, .3F, .1F) * light));
        }
        if (c.glow()) c.ribbon(p, all(n, w * 2), col, times(a, lerp(c.daylight, .16F, .07F) * light));
    }
    static void cord(Canvas c, Vec3[] p, double w, float[] col, float alpha) { cord(c, p, w, col, alpha, alpha); }
    static void cord(Canvas c, Vec3 a, Vec3 b, double sag, double w, float[] col, float alpha) { cord(c, hang(a, b, sag, 0, 0), w, col, alpha, alpha); }

    /** Something going along one: a knot in it, {@code u} of the way. */
    static void knot(Canvas c, Vec3[] p, double u, double size, float[] col, float alpha) {
        if (u < 0 || u > 1 || alpha < .02F) return;
        Vec3 at = at(p, u), dir = at(p, Math.min(1, u + .04)).subtract(at(p, Math.max(0, u - .04)));
        if (dir.lengthSqr() < 1e-8) return;
        dir = dir.normalize();
        alpha *= near(c, at);
        for (int i = 0; i < 3; i++) {
            Vec3 axis = turn(dir, i * 1.05).add(dir.scale(.9 - i * .9)).normalize();
            if (c.soft()) { c.ring(at, axis, (float) size, (float) size * .7F, 0, TWO_PI, HALO, alpha * .3F); c.ring(at, axis, (float) size, (float) size * .42F, 0, TWO_PI, i == 1 ? IVORY : col, alpha * .95F); }
            else if (c.glow() && i == 1) c.ring(at, axis, (float) size, (float) size * .8F, 0, TWO_PI, col, alpha * .35F);
        }
        if (c.glow()) c.glow(at, (float) size * 2.6F, col, alpha * lerp(c.daylight, .3F, .14F));
    }
    static Vec3 at(Vec3[] p, double u) {
        double k = Math.clamp(u, 0, 1) * (p.length - 1);
        int i = Math.min(p.length - 2, (int) k);
        return p[i].lerp(p[i + 1], k - i);
    }
    /** A way across {@code dir}, {@code a} radians round it. */
    static Vec3 turn(Vec3 dir, double a) {
        Vec3 one = dir.cross(Math.abs(dir.y) > .95 ? new Vec3(1, 0, 0) : UP).normalize(), two = one.cross(dir);
        return one.scale(Math.cos(a)).add(two.scale(Math.sin(a)));
    }

    /** Round and round something from {@code from} to {@code to}, that's {@code r0} thick at one end and {@code r1} at the other; {@code much} of the way along. */
    static Vec3[] wound(Vec3 from, Vec3 to, double r0, double r1, double turns, double phase, double much) {
        Vec3 d = to.subtract(from), dir = d.lengthSqr() < 1e-8 ? UP : d.normalize();
        int n = Math.max(6, (int) (turns * 10 * much) + 2);
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n * much;
            p[i] = from.add(d.scale(u)).add(turn(dir, phase + u * turns * Math.PI * 2).scale(r0 + (r1 - r0) * u));
        }
        return p;
    }

    /** Round and round something square, {@code half} from its middle to each side: an arm. {@code a} and {@code b}: the ways its sides face. */
    static Vec3[] wrapped(Vec3 from, Vec3 to, Vec3 a, Vec3 b, double half, double turns, double phase) {
        int n = (int) (turns * 16) + 2;
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, ang = phase + u * turns * Math.PI * 2, x = Math.cos(ang), y = Math.sin(ang);
            // Square, with its corners taken off.
            double r = half * Math.min(1.24, 1 / Math.max(Math.abs(x), Math.abs(y)));
            p[i] = from.lerp(to, u).add(a.scale(x * r)).add(b.scale(y * r));
        }
        return p;
    }

    /** Where in the world each part of something woven is: across it and up it, 0 to 1 each. */
    interface Cloth { Vec3 at(double u, double v); }
    /** Woven: gold one way and {@code col} the other, over and under. {@code made}: how much of it there is, from the bottom up. */
    static void weave(Canvas c, Cloth cloth, int across, int high, double w, float[] col, float alpha, double made) {
        if (c.solid() || alpha < .012F || made <= .02) return;
        int step = 2;
        // What's between the threads: not nothing.
        if (c.soft()) for (int i = 0; i < across; i++) for (int k = 0; k < high; k++) {
            double u0 = i / (double) across, u1 = (i + 1.0) / across, v0 = k / (double) high, v1 = (k + 1.0) / high;
            if (v0 > made) break;
            Vec3 a = cloth.at(u0, v0), b = cloth.at(u1, v0), d = cloth.at(u1, v1), e = cloth.at(u0, v1);
            float f = alpha * ((i + k) % 2 == 0 ? .17F : .1F) * near(c, a) * (float) Math.clamp((made * 1.1 - v1) * 8, 0, 1);
            float[] tone = (i + k) % 2 == 0 ? GOLD : col;
            c.tri(a, b, d, tone, f, f, f); c.tri(a, d, e, tone, f, f, f);
        }
        for (int way = 0; way < 2; way++) {
            int lines = way == 0 ? across : high, over = way == 0 ? high : across;
            for (int i = 0; i <= lines; i++) {
                double fixed = i / (double) lines;
                if (way == 1 && fixed > made) break;
                int n = over * step;
                Vec3[] p = new Vec3[n + 1];
                float[] a = new float[n + 1];
                for (int k = 0; k <= n; k++) {
                    double run = k / (double) n * (way == 0 ? Math.min(1, made * 1.15) : 1);
                    double u = way == 0 ? fixed : run, v = way == 0 ? run : fixed;
                    Vec3 at = cloth.at(u, v);
                    // Over one, and under the next.
                    Vec3 du = cloth.at(Math.min(1, u + .02), v).subtract(cloth.at(Math.max(0, u - .02), v)), dv = cloth.at(u, Math.min(1, v + .02)).subtract(cloth.at(u, Math.max(0, v - .02)));
                    Vec3 out = du.cross(dv);
                    if (out.lengthSqr() > 1e-12) at = at.add(out.normalize().scale(w * .8 * Math.cos(Math.PI * k / step + (way == 0 ? 0 : Math.PI) + i * Math.PI)));
                    p[k] = at;
                    a[k] = alpha * near(c, at) * (float) Math.clamp((made * 1.1 - v) * 8, 0, 1);
                }
                float[] tone = way == 0 ? GOLD : col;
                if (c.soft()) { c.ribbon(p, all(n + 1, w * 2.2), HALO, times(a, .28F)); c.ribbon(p, all(n + 1, w), tone, times(a, .92F)); }
                else c.ribbon(p, all(n + 1, w * 1.9), tone, times(a, lerp(c.daylight, .22F, .09F)));
            }
        }
    }

    // ---- Marks

    /** A thumb and four fingers: where each begins and which way it goes, from the middle of the palm, and how long it is. */
    private static final double[][] FINGERS = {{.36, -.1, 1.05, .46}, {.27, .34, .24, .62}, {.09, .4, .06, .72}, {-.1, .38, -.09, .66}, {-.28, .3, -.27, .5}};
    /** A hand laid flat on something: {@code out} the way it faces, {@code up} the way its fingers go. {@code left}: the other hand. */
    static void print(Canvas c, Vec3 at, Vec3 out, Vec3 up, double size, boolean left, float[] col, float alpha) {
        if (c.solid() || alpha < .012F) return;
        Vec3 n = out.normalize(), side = up.cross(n);
        side = side.lengthSqr() < 1e-6 ? turn(n, 0) : side.normalize();
        Vec3 along = n.cross(side).normalize();
        if (left) side = side.scale(-1);
        alpha *= near(c, at);
        float body = c.soft() ? alpha * .92F : alpha * .3F;
        for (int layer = c.soft() ? 0 : 1; layer < 2; layer++) {
            double big = layer == 0 ? 1.18 : 1;
            float[] tone = layer == 0 ? HALO : col;
            float a = layer == 0 ? alpha * .34F : body;
            // The palm: six sides, narrower at the wrist.
            double[][] palm = {{-.3, -.36}, {.28, -.36}, {.39, 0}, {.33, .36}, {-.32, .34}, {-.38, 0}};
            Vec3 mid = at.add(n.scale(layer * .004));
            for (int i = 0; i < palm.length; i++) {
                double[] p = palm[i], q = palm[(i + 1) % palm.length];
                c.tri(mid, mid.add(side.scale(p[0] * size * big)).add(along.scale(p[1] * size * big)), mid.add(side.scale(q[0] * size * big)).add(along.scale(q[1] * size * big)), tone, a, a, a);
            }
            for (double[] f : FINGERS) {
                Vec3 way = side.scale(Math.sin(f[2])).add(along.scale(Math.cos(f[2]))), over = way.cross(n);
                Vec3 from = mid.add(side.scale(f[0] * size)).add(along.scale(f[1] * size)), to = from.add(way.scale(f[3] * size * (layer == 0 ? 1.08 : 1)));
                double w0 = .088 * size * (layer == 0 ? 1.7 : 1), w1 = w0 * .76;
                Vec3 a0 = from.add(over.scale(w0)), b0 = from.subtract(over.scale(w0)), a1 = to.add(over.scale(w1)), b1 = to.subtract(over.scale(w1)), tip = to.add(way.scale(w1 * .9));
                c.tri(a0, b0, b1, tone, a, a, a); c.tri(a0, b1, a1, tone, a, a, a); c.tri(a1, b1, tip, tone, a, a, a);
            }
        }
    }

    /** Where something struck: short strokes, off the face of it and away, no two the same. {@code u} 0 to 1 is how far through it is. */
    static void struck(Canvas c, Vec3 at, Vec3 out, double size, float[] col, float[] other, double u, int many, int seed) {
        if (c.solid() || u <= 0 || u >= 1) return;
        Vec3 n = out.normalize();
        double go = 1 - Math.pow(1 - u, 2.6);
        float a = (float) Math.min(1, (1 - u) * 1.7);
        for (int i = 0; i < many; i++) {
            double h = hash(seed, i), g = hash(seed + 7, i);
            Vec3 way = turn(n, Math.PI * 2 * (i + h * .5) / many).add(n.scale(.16 + .34 * g)).normalize();
            double from = size * (.24 + go * (.62 + .4 * h)), len = size * (.34 + .3 * g) * (1 - u) * (1 + go);
            Vec3 p = at.add(way.scale(from)), q = p.add(way.scale(len)), over = way.cross(p.subtract(c.camera()));
            if (over.lengthSqr() < 1e-8) continue;
            over = over.normalize().scale(size * .055 * (1 - u * .6));
            float[] tone = i % 2 == 0 ? col : other;
            if (c.soft()) { shard(c, p, q, over.scale(1.9), HALO, a * .3F); shard(c, p, q, over, tone, a * .95F); }
            else shard(c, p, q, over.scale(1.5), tone, a * .3F);
        }
    }
    private static void shard(Canvas c, Vec3 p, Vec3 q, Vec3 over, float[] col, float a) {
        Vec3 m = p.lerp(q, .3);
        c.tri(p, m.add(over), q, col, a, a, a * .4F); c.tri(p, q, m.subtract(over), col, a, a * .4F, a);
    }

    static float[] all(int n, double w) { float[] a = new float[n]; java.util.Arrays.fill(a, (float) w); return a; }
    static float[] times(float[] a, float k) { float[] out = new float[a.length]; for (int i = 0; i < a.length; i++) out[i] = a[i] * k; return out; }
}
