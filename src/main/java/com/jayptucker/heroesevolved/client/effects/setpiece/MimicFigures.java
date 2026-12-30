package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeOutline.Cast;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.village.Statues;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static net.minecraft.util.Mth.lerp;

/**
 * People as a line: the one thing Empathic Mimicry is drawn with. Somebody's real body ({@link ShadeOutline}: their own renderer, armour, what they're
 * holding and how they're stood) is seen from wherever the camera is, and only the edge of all of it together is drawn. So a glimpse of somebody
 * throwing something is exactly them throwing it, and it still is when you walk round it.
 *
 * <p>Whoever draws one asks for it ({@link #live}, {@link #as}) and is given the one taken before this frame's passes began: nothing on the first
 * frame, and never a frame out of date after it. {@link #keep} puts one away as it was, for a glimpse.
 */
final class MimicFigures {
    /** Somebody as they were: their outline, and where their feet were. */
    record Stood(Cast cast, Vec3 feet) {}
    private static final class Want {
        LivingEntity body;
        ArmPose pose;
        float age;
        boolean posed;
        Cast got;
        long asked;
    }
    private static final Map<Long, Want> WANTS = new HashMap<>();
    private static final Map<Integer, Stood> KEPT = new HashMap<>();
    private static final Map<Integer, Long> USED = new HashMap<>();
    private static long frame;

    private MimicFigures() {}

    /** Takes whatever was asked for last frame, before anything is drawn. */
    static void prepare(Canvas c) {
        frame++;
        for (Iterator<Want> i = WANTS.values().iterator(); i.hasNext(); ) {
            Want w = i.next();
            if (frame - w.asked > 2 || w.body.level() != c.level) { i.remove(); continue; }
            w.got = w.posed ? ShadeOutline.as(w.body, c.partial, w.pose, w.age) : ShadeOutline.take(w.body, c.partial);
        }
        if (!USED.isEmpty()) USED.entrySet().removeIf(e -> { if (frame - e.getValue() < 400) return false; KEPT.remove(e.getKey()); return true; });
    }

    /** Somebody's outline as they are now, or null until there is one. */
    static Cast live(LivingEntity body) { return want(body, 0, false, null, 0); }
    /** The same body doing something else: {@code slot} tells apart the ones there are of it. */
    static Cast as(LivingEntity body, int slot, ArmPose pose, float age) { return want(body, slot + 1, true, pose, age); }
    /** Whoever has this power, as {@code body}'s own shape: {@code t} ticks after they've begun the thing it's known for, and then stopped at the height of it. */
    static Cast of(LivingEntity body, int slot, int power, float t) {
        ArmPose pose = Statues.gesture(MimicColors.power(power));
        float peak = pose == null ? 0 : Statues.peak(pose);
        return as(body, slot, pose, Math.clamp(t, 0, peak));
    }
    private static Cast want(LivingEntity body, int slot, boolean posed, ArmPose pose, float age) {
        Want w = WANTS.computeIfAbsent((long) body.getId() << 8 | slot & 255, k -> new Want());
        w.body = body; w.posed = posed; w.pose = pose; w.age = age; w.asked = frame;
        return w.got == null || w.got.empty() ? null : w.got;
    }

    static void keep(int seed, Cast cast, Vec3 feet) { KEPT.put(seed, new Stood(cast, feet)); USED.put(seed, frame); }
    static Stood kept(int seed) {
        Stood s = KEPT.get(seed);
        if (s != null) USED.put(seed, frame);
        return s;
    }

    // ---- Drawing

    /** How one is drawn: its colour, how strongly, how much of it is filled in, how far out from the body its edge is, and how wide the line. */
    record Line(float[] colour, float alpha, float fill, double out, float width) {
        Line(float[] colour, float alpha) { this(colour, alpha, .1F, 0, 1); }
        Line out(double by) { return new Line(colour, alpha, fill, by, width); }
        Line fill(double by) { return new Line(colour, alpha, (float) by, out, width); }
        Line wide(double by) { return new Line(colour, alpha, fill, out, (float) by); }
    }
    private static final float LINE = .021F;
    /** More pieces than this (a dragon) and only the biggest of them are drawn round. */
    private static final int MOST = 44;

    /** {@code cast} with its feet at {@code feet}, turned {@code turn} degrees from how it was taken, {@code size} times as big. */
    static void draw(Canvas c, Cast cast, Vec3 feet, double turn, double size, Line line) {
        if (cast == null || c.solid() || line.alpha < .012F || size < .02) return;
        double high = cast.top * size;
        Vec3 middle = feet.add(0, high * .5, 0), eye = c.camera(), n = middle.subtract(eye);
        double far = n.length();
        // Never right in anybody's eyes.
        float alpha = line.alpha * (float) Math.clamp((far - .8) / 1.6, 0, 1);
        if (alpha < .012F || far > 90) return;
        n = n.scale(1 / far);
        Vec3 right = n.cross(UP);
        right = right.lengthSqr() < 1e-5 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(n);
        List<double[]> seen = seen(cast, feet, turn, size, eye, middle, n, right, up, far);
        double w = LINE * line.width * Math.max(.8, Math.min(3, far / 7)) * (size < .5 ? .6 : 1);
        if (c.soft() && line.fill > 0) for (double[] p : seen) fan(c, p, middle, right, up, line.colour, alpha * line.fill);
        for (int i = 0; i < seen.size(); i++) {
            double[] p = seen.get(i);
            int m = p.length / 2;
            for (int k = 0; k < m; k++) {
                int q = (k + 1) % m;
                double ax = p[k * 2], ay = p[k * 2 + 1], bx = p[q * 2], by = p[q * 2 + 1], dx = bx - ax, dy = by - ay, len = Math.hypot(dx, dy);
                if (len < 1e-4) continue;
                // A hull goes round against the clock, so out is to the right of the way it's going.
                double ox = dy / len, oy = -dx / len;
                List<double[]> left = new ArrayList<>(List.of(new double[]{0, 1}));
                for (int j = 0; j < seen.size() && !left.isEmpty(); j++) if (j != i) cut(left, seen.get(j), ax, ay, dx, dy, j < i ? .005 : -.004);
                for (double[] s : left) {
                    double u0 = ax + dx * s[0] + ox * line.out, v0 = ay + dy * s[0] + oy * line.out, u1 = ax + dx * s[1] + ox * line.out, v1 = ay + dy * s[1] + oy * line.out;
                    // Each a little too long, so corners shut.
                    double ex = dx / len * w * .45, ey = dy / len * w * .45;
                    if (c.soft()) {
                        bar(c, middle, right, up, u0 - ex, v0 - ey, u1 + ex, v1 + ey, ox * w * 1.5, oy * w * 1.5, MimicThread.HALO, alpha * .3F);
                        bar(c, middle, right, up, u0 - ex, v0 - ey, u1 + ex, v1 + ey, ox * w * .55, oy * w * .55, line.colour, alpha * .95F);
                    } else {
                        bar(c, middle, right, up, u0, v0, u1, v1, ox * w * 1.7, oy * w * 1.7, line.colour, alpha * lerp(c.daylight, .2F, .12F));
                        bar(c, middle, right, up, u0, v0, u1, v1, ox * w * .3, oy * w * .3, mix(line.colour, MimicThread.IVORY, .6F), alpha * lerp(c.daylight, .42F, .14F));
                    }
                }
            }
        }
    }
    /** Round a body that's there, as it is: gold just off its edge. Not your own, from inside it. */
    static void round(Canvas c, LivingEntity body, Line line) {
        if (c.solid() || own(body)) return;
        draw(c, live(body), body.getPosition(c.partial), 0, 1, line);
    }
    static boolean own(LivingEntity body) { Minecraft mc = Minecraft.getInstance(); return body == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson(); }

    /** The body's pieces as they're seen from {@code eye}, flat on a pane through the middle of it. */
    private static List<double[]> seen(Cast cast, Vec3 feet, double turn, double size, Vec3 eye, Vec3 middle, Vec3 n, Vec3 right, Vec3 up, double far) {
        double cos = Math.cos(Math.toRadians(turn)) * size, sin = Math.sin(Math.toRadians(turn)) * size;
        List<double[]> all = new ArrayList<>();
        for (double[] p : cast.pieces()) {
            int m = p.length / 3;
            double[] flat = new double[m * 2];
            boolean whole = true;
            for (int i = 0; i < m && whole; i++) {
                double x = feet.x + p[i * 3] * cos - p[i * 3 + 2] * sin - eye.x, y = feet.y + p[i * 3 + 1] * size - eye.y, z = feet.z + p[i * 3] * sin + p[i * 3 + 2] * cos - eye.z;
                double deep = x * n.x + y * n.y + z * n.z;
                if (deep < .15) { whole = false; break; }
                double k = far / deep;
                x = x * k - n.x * far; y = y * k - n.y * far; z = z * k - n.z * far;
                flat[i * 2] = x * right.x + y * right.y + z * right.z; flat[i * 2 + 1] = x * up.x + y * up.y + z * up.z;
            }
            if (!whole) continue;
            double[] hull = ShadeShapes.hull(flat, m);
            if (hull.length >= 6 && area(hull) > 1e-4 * size) all.add(hull);
        }
        // The biggest first, and nothing that's inside another: a sleeve's arm, a coat's body.
        all.sort((a, b) -> Double.compare(area(b), area(a)));
        List<double[]> out = new ArrayList<>();
        for (double[] h : all) {
            boolean inside = false;
            for (int j = 0; j < out.size() && !inside; j++) inside = within(h, out.get(j));
            if (!inside) out.add(h);
            if (out.size() >= MOST) break;
        }
        return out;
    }
    private static double area(double[] p) {
        double a = 0;
        for (int i = 0, m = p.length / 2; i < m; i++) { int q = (i + 1) % m; a += p[i * 2] * p[q * 2 + 1] - p[q * 2] * p[i * 2 + 1]; }
        return Math.abs(a) * .5;
    }
    private static boolean within(double[] in, double[] of) {
        for (int i = 0; i < in.length; i += 2) if (depth(of, in[i], in[i + 1]) < -.004) return false;
        return true;
    }
    /** How far inside a hull a point is (less than nothing: outside it). */
    private static double depth(double[] h, double x, double y) {
        double least = 1e9;
        for (int i = 0, m = h.length / 2; i < m; i++) {
            int q = (i + 1) % m;
            double dx = h[q * 2] - h[i * 2], dy = h[q * 2 + 1] - h[i * 2 + 1], len = Math.hypot(dx, dy);
            if (len > 1e-6) least = Math.min(least, (dx * (y - h[i * 2 + 1]) - dy * (x - h[i * 2])) / len);
        }
        return least;
    }
    /** Takes what of a line is inside {@code h} out of what's left of it. {@code grown}: how much bigger the hull counts as. */
    private static void cut(List<double[]> left, double[] h, double ax, double ay, double dx, double dy, double grown) {
        double t0 = 0, t1 = 1;
        for (int i = 0, m = h.length / 2; i < m; i++) {
            int q = (i + 1) % m;
            double ex = h[q * 2] - h[i * 2], ey = h[q * 2 + 1] - h[i * 2 + 1], len = Math.hypot(ex, ey);
            if (len < 1e-6) continue;
            double at = (ex * (ay - h[i * 2 + 1]) - ey * (ax - h[i * 2])) / len + grown, by = (ex * dy - ey * dx) / len;
            if (Math.abs(by) < 1e-9) { if (at < 0) return; continue; }
            double t = -at / by;
            if (by > 0) t0 = Math.max(t0, t); else t1 = Math.min(t1, t);
            if (t0 >= t1) return;
        }
        for (int i = left.size() - 1; i >= 0; i--) {
            double[] s = left.get(i);
            if (t1 <= s[0] || t0 >= s[1]) continue;
            left.remove(i);
            if (t1 < s[1] - 1e-3) left.add(i, new double[]{t1, s[1]});
            if (t0 > s[0] + 1e-3) left.add(i, new double[]{s[0], t0});
        }
    }

    private static Vec3 on(Vec3 middle, Vec3 right, Vec3 up, double u, double v) {
        return new Vec3(middle.x + right.x * u + up.x * v, middle.y + right.y * u + up.y * v, middle.z + right.z * u + up.z * v);
    }
    private static void bar(Canvas c, Vec3 m, Vec3 r, Vec3 up, double u0, double v0, double u1, double v1, double ox, double oy, float[] col, float a) {
        Vec3 p = on(m, r, up, u0 + ox, v0 + oy), q = on(m, r, up, u1 + ox, v1 + oy), s = on(m, r, up, u1 - ox, v1 - oy), t = on(m, r, up, u0 - ox, v0 - oy);
        c.tri(p, q, s, col, a, a, a); c.tri(p, s, t, col, a, a, a);
    }
    private static void fan(Canvas c, double[] h, Vec3 m, Vec3 r, Vec3 up, float[] col, float a) {
        Vec3 first = on(m, r, up, h[0], h[1]), was = on(m, r, up, h[2], h[3]);
        for (int i = 2; i < h.length / 2; i++) { Vec3 next = on(m, r, up, h[i * 2], h[i * 2 + 1]); c.tri(first, was, next, col, a, a, a); was = next; }
    }

    /** How far a cast of {@code body} has to turn to face the way {@code way} goes. */
    static double facing(LivingEntity body, float partial, Vec3 way) {
        if (way.horizontalDistanceSqr() < 1e-6) return 0;
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(-way.x, way.z)) - Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
    }
}
