package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * One far hand: a palm, four fingers with two joints each, a thumb, and as much of an arm as there is to see. Glass, the colour of an
 * orchid, with a pale line down every edge that's turned to you; plum on the inside, once it has hold of something. It bends what's
 * behind it. Everything Telekinesis draws is one or two of these, and nothing else.
 *
 * <p>A hand's own way round is {@code x} the way its palm faces, {@code y} the way its fingers point, {@code z} across it.</p>
 */
public final class FarHandShape {
    static final float[] ORCHID = rgb(0xD294E2), PALE = rgb(0xF6DCFC), PLUM = rgb(0x5A2560), DEEP = rgb(0x8E4AA8), BONE = rgb(0xF6ECD8);
    private static final double[] LONG = {.2, .235, .225, .17};
    private FarHandShape() {}

    /** Where one is: the middle of its palm, the way that faces, the way its fingers point, how shut it is (0 open, 1 a fist) and how big. */
    public record Pose(Vec3 at, Vec3 face, Vec3 along, float curl, float size) {
        Pose to(Pose o, float k) { return k <= 0 ? this : k >= 1 ? o : new Pose(at.lerp(o.at, k), turn(face, o.face, k), turn(along, o.along, k), Mth.lerp(k, curl, o.curl), Mth.lerp(k, size, o.size)); }
        Pose at(Vec3 there) { return new Pose(there, face, along, curl, size); }
        Pose by(Vec3 on) { return at(at.add(on)); }
        Pose curl(float shut) { return new Pose(at, face, along, shut, size); }
        Pose size(float big) { return new Pose(at, face, along, curl, big); }
    }
    private static Vec3 turn(Vec3 a, Vec3 b, float k) { Vec3 v = a.normalize().lerp(b.normalize(), k); return v.lengthSqr() < .003 ? b : v.normalize(); }

    /** Where a hand's to be by a tick, and how many it takes to get there from where it was before. */
    record Key(float t, float in, Pose pose) {}
    static Key key(float t, float in, Vec3 at, Vec3 face, Vec3 along, double curl, double size) { return new Key(t, in, new Pose(at, face, along, (float) curl, (float) size)); }
    static Pose track(float t, Key... keys) {
        Pose now = keys[0].pose;
        for (int i = 1; i < keys.length && t > keys[i].t - keys[i].in; i++) now = now.to(keys[i].pose, smooth(keys[i].t - keys[i].in, keys[i].t, t));
        return now;
    }

    // ---- What it's made of
    private record Frame(Vec3 o, Vec3 x, Vec3 y, Vec3 z) {
        Vec3 on(double a, double b, double c) { return new Vec3(o.x + x.x * a + y.x * b + z.x * c, o.y + x.y * a + y.y * b + z.y * c, o.z + x.z * a + y.z * b + z.z * c); }
        /** Moved along itself, bent that far towards the palm, and fanned that far out. */
        Frame then(double a, double b, double c, double bend, double fan) {
            double cf = Math.cos(fan), sf = Math.sin(fan), cb = Math.cos(bend), sb = Math.sin(bend);
            Vec3 y1 = y.scale(cf).add(z.scale(sf)), z1 = z.scale(cf).subtract(y.scale(sf));
            return new Frame(on(a, b, c), x.scale(cb).subtract(y1.scale(sb)), y1.scale(cb).add(x.scale(sb)), z1);
        }
    }
    private static final int[][] FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final float[] SHADE = new float[3];

    /** A block of it. Only the sides that are turned to you are drawn, and each is lit by the way it faces. */
    private static void part(Canvas c, Frame f, double x, double y, double z, double hx, double hy, double hz, float[] tint, float alpha, boolean bends) {
        if (alpha < .01F) return;
        Vec3[] at = new Vec3[8];
        for (int i = 0; i < 8; i++) at[i] = f.on(x + ((i & 1) == 0 ? -hx : hx), y + ((i & 2) == 0 ? -hy : hy), z + ((i & 4) == 0 ? -hz : hz));
        for (int s = 0; s < 6; s++) {
            int[] q = FACES[s];
            Vec3 n = (s < 2 ? f.z.scale(s == 0 ? -1 : 1) : s < 4 ? f.y.scale(s == 2 ? -1 : 1) : f.x.scale(s == 4 ? -1 : 1));
            Vec3 view = c.camera().subtract(at[q[0]]);
            double facing = n.dot(view);
            if (facing <= 0) continue;
            // Glass is thickest where you see it edge on.
            float rim = 1 - (float) (facing / Math.max(1e-6, view.length()));
            if (c.soft()) {
                float light = (.72F + .28F * (float) n.y + .12F * (float) n.x) * (.55F + .45F * c.daylight);
                for (int k = 0; k < 3; k++) SHADE[k] = Math.min(1, tint[k] * light);
                float a = alpha * (.42F + .3F * rim);
                c.tri(at[q[0]], at[q[1]], at[q[2]], SHADE, a, a, a);
                c.tri(at[q[0]], at[q[2]], at[q[3]], SHADE, a, a, a);
                if (bends) Radiance.facet(c, at[q[0]], at[q[1]], at[q[2]], at[q[3]], n, 0, 0, 0, 0, .8F, .5F, ORCHID, alpha * .5F);
            } else {
                float a = alpha * (.05F + .22F * rim * rim);
                c.tri(at[q[0]], at[q[1]], at[q[2]], ORCHID, a, a, a);
                c.tri(at[q[0]], at[q[2]], at[q[3]], ORCHID, a, a, a);
            }
        }
    }
    private static void edge(Canvas c, float size, float alpha, Vec3... line) {
        float w = .036F * size;
        c.ribbon(line, w, PALE, (c.soft() ? .85F : .3F) * alpha, (c.soft() ? .85F : .3F) * alpha);
    }

    static void draw(Canvas c, Pose h, int side, float alpha, float grip, float arm) { draw(c, h, side, alpha, grip, arm, null, -1); }
    /**
     * {@code side} is 1 for a right hand and -1 for a left one; {@code grip} is how hard it's holding, {@code arm} how much there is behind the
     * hand (0 as far as the knuckles, 1 the wrist, 2 the elbow). {@code fingers} shuts each by itself, from the thumb's side; {@code thumb} the same, or -1.
     */
    static void draw(Canvas c, Pose h, int side, float alpha, float grip, float arm, float[] fingers, float thumb) {
        if (alpha < .02F || h.size < .03F || c.solid()) return;
        double s = h.size;
        Vec3 x = h.face.normalize(), z = x.cross(h.along);
        z = z.lengthSqr() < 1e-5 ? x.cross(Math.abs(x.y) > .9 ? new Vec3(1, 0, 0) : UP).normalize() : z.normalize();
        Frame f = new Frame(h.at, x, z.cross(x), z);
        float[] tint = mix(ORCHID, PLUM, .06F + .4F * grip);
        boolean bends = s > .3 && alpha > .4F;
        float palm = alpha * (arm < .5F ? .55F + .9F * arm : 1);
        part(c, f, 0, 0, 0, .085 * s, .3 * s, .33 * s, tint, palm, bends);
        double e = .092 * s;
        edge(c, h.size, palm, f.on(-e, -.3 * s, -.32 * s), f.on(-e, .28 * s, -.335 * s), f.on(-e, .315 * s, 0), f.on(-e, .28 * s, .335 * s), f.on(-e, -.3 * s, .32 * s), f.on(-e, -.3 * s, -.32 * s));
        if (grip > .02F && c.soft()) part(c, f, .1 * s, 0, 0, .02 * s, .27 * s, .3 * s, PLUM, alpha * grip * 1.4F, false);
        for (int i = 0; i < 4; i++) {
            // The one nearest the thumb is the first, on either hand.
            double shut = fingers != null ? fingers[i] : h.curl, across = (-.255 + i * .17) * side, len = LONG[i];
            Frame a = f.then(0, .3 * s, across * s, .08 + 1.35 * shut, across * .35 * (1 - shut)), b = a.then(0, 2 * len * s, 0, .05 + 1.5 * shut, 0);
            part(c, a, 0, len * s, 0, .066 * s, len * s, .07 * s, tint, alpha, bends);
            part(c, b, 0, len * .8 * s, 0, .058 * s, len * .8 * s, .062 * s, tint, alpha, false);
            edge(c, h.size, alpha, a.on(-.066 * s, 0, 0), a.on(-.066 * s, len * 1.9 * s, 0), b.on(-.06 * s, len * .2 * s, 0), b.on(-.055 * s, len * 1.6 * s, 0));
            if (grip > .02F && c.soft()) {
                part(c, a, .07 * s, len * s, 0, .012 * s, len * s, .06 * s, PLUM, alpha * grip * 1.3F, false);
                part(c, b, .062 * s, len * .8 * s, 0, .012 * s, len * .8 * s, .055 * s, PLUM, alpha * grip * 1.3F, false);
            }
        }
        double t = thumb >= 0 ? thumb : h.curl;
        Frame a = f.then(.02 * s, -.12 * s, -.33 * s * side, .15 + t, -side * Mth.lerp(t, .95, .25)), b = a.then(0, .34 * s, 0, .05 + .75 * t, side * .3);
        part(c, a, 0, .17 * s, 0, .075 * s, .18 * s, .08 * s, tint, alpha, bends);
        part(c, b, 0, .13 * s, 0, .066 * s, .14 * s, .07 * s, tint, alpha, false);
        edge(c, h.size, alpha, a.on(-.075 * s, 0, 0), a.on(-.075 * s, .33 * s, 0), b.on(-.066 * s, .26 * s, 0));
        // However much of an arm there is goes back into nothing.
        int n = arm < .5F ? 0 : Math.round(1 + 3 * Math.min(1, arm) + 5 * Math.max(0, arm - 1));
        for (int i = 0; i < n; i++) part(c, f, 0, (-.385 - i * .17) * s, 0, (.085 + .008 * i) * s, .078 * s, (.23 + .008 * i) * s, tint, alpha * .8F * (1 - (i + .4F) / n), false);
        if (c.glow()) c.glow(h.at, (float) (.85 * s), ORCHID, .16F * alpha);
    }

    // ---- What it leaves
    /**
     * The print of one, pressed into whatever it landed on: {@code normal} is out of that, {@code along} the way its fingers point across it, {@code size}
     * a hand's size, {@code side} 1 for a right hand. Dark where it's pushed in, and lit along its edges.
     */
    static void print(Canvas c, Vec3 at, Vec3 normal, Vec3 along, int side, double size, float alpha) {
        // Not across their own eyes.
        alpha *= smooth(.5F, 1.2F + (float) size, (float) c.camera().distanceTo(at));
        if (alpha < .02F || size < .03 || c.solid()) return;
        Vec3 n = normal.normalize(), up = along.subtract(n.scale(along.dot(n)));
        up = up.lengthSqr() < 1e-5 ? n.cross(Math.abs(n.x) > .9 ? UP : new Vec3(1, 0, 0)).normalize() : up.normalize();
        Vec3 across = up.cross(n).scale(side);
        pad(c, at, up, across, 0, -.02, 0, .3, .32, size, alpha);
        for (int i = 0; i < 4; i++) {
            double x = -.255 + i * .17, fan = x * .5, len = LONG[i];
            pad(c, at, up, across, x * 1.03 + fan * len, .36 + len, fan, len * .94, .068, size, alpha);
            pad(c, at, up, across, x * 1.06 + fan * len * 2.9, .4 + 2.86 * len, fan, len * .78, .062, size, alpha);
        }
        pad(c, at, up, across, -.47, -.02, -.95, .16, .078, size, alpha);
        pad(c, at, up, across, -.68, .16, -.75, .13, .07, size, alpha);
    }
    /** One part of a print: {@code x} across and {@code y} along the hand, leaning {@code fan} out, half {@code tall} by half {@code wide}, with round corners. */
    private static void pad(Canvas c, Vec3 at, Vec3 up, Vec3 across, double x, double y, double fan, double tall, double wide, double s, float alpha) {
        double sf = Math.sin(fan), cf = Math.cos(fan);
        Vec3 l = up.scale(cf).add(across.scale(sf)), w = across.scale(cf).subtract(up.scale(sf)), mid = at.add(across.scale(x * s)).add(up.scale(y * s));
        double round = Math.min(tall, wide) * .7;
        Vec3[] edge = new Vec3[13];
        for (int i = 0; i < 12; i++) {
            // Three points to a corner.
            double g = Math.PI / 4 * (i % 3) + Math.PI / 2 * (i / 3), sx = i < 3 || i >= 9 ? 1 : -1, sy = i < 6 ? 1 : -1;
            edge[i] = mid.add(w.scale((sx * (wide - round) + Math.cos(g) * round) * s)).add(l.scale((sy * (tall - round) + Math.sin(g) * round) * s));
        }
        edge[12] = edge[0];
        boolean soft = c.soft();
        for (int i = 0; i < 12; i++) c.tri(mid, edge[i], edge[i + 1], soft ? PLUM : ORCHID, alpha * (soft ? .5F : .1F), alpha * (soft ? .62F : .3F), alpha * (soft ? .62F : .3F));
        c.ribbon(edge, (float) (.03 * s), PALE, alpha * (soft ? .75F : .5F), alpha * (soft ? .75F : .5F));
    }

    // ---- Where a hand goes
    /** Round somebody, from {@code out}'s side of them, with its fingers across the far side of them from whoever's holding on. */
    static Pose round(Vec3 middle, Vec3 out, Vec3 ahead, double wide, double tall, double shut) {
        float size = .74F * com.jayptucker.heroesevolved.telekinesis.KineticGeometry.handScale(wide, tall);
        return new Pose(middle.add(out.scale(wide * .5 + .06 * size)).subtract(ahead.scale(.12 * size)), out.reverse(), ahead, (float) shut, size);
    }
    /** Its fist round a handle, which points {@code up} the way the thing in it does, with the edge of it {@code edge} on. */
    static Pose wields(Vec3 fist, Vec3 up, Vec3 edge, double size) { return new Pose(fist, edge, up.cross(edge).reverse(), .95F, (float) size); }
    /** Flat, and square to the way it's going, with its fingers up. */
    static Pose flat(Vec3 at, Vec3 way, double size) {
        Vec3 w = way.normalize(), up = Math.abs(w.y) > .9 ? new Vec3(1, 0, 0) : UP;
        return new Pose(at, w, up.subtract(w.scale(up.dot(w))).normalize(), .02F, (float) size);
    }
}
