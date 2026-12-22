package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Worldwalking's shapes, one palette: blade silver, the violet of cracked time at every edge, and the old world's own light
 * through every seam. Everything it draws keeps five rules, so it reads as one power (docs/worldwalking.md):
 *
 * <ol>
 *   <li><b>No thin lines.</b> A shard is a wedge of steel ({@link #sliver}); a seam is an eye-shaped opening with a bright
 *       rim ({@link #seam}); a crack is a pane of broken glass.</li>
 *   <li><b>The plan, then the cut:</b> a soft silver glow where a seam will open ({@link #plan}), then a shard cuts it.</li>
 *   <li><b>Areas are told by seams on the ground,</b> lying flat and opening where the move will land.</li>
 *   <li><b>What a cut strikes answers</b> ({@link #shatter}): a silver flash, a pane of broken glass on the struck face that
 *       falls away, a violet glint.</li>
 *   <li><b>One place behind every seam</b> ({@link OldLandView}).</li>
 * </ol>
 */
final class WorldwalkingShapes {
    static final float[] STEEL = {.84F, .88F, .95F}, STEEL_D = {.5F, .55F, .65F}, WHITE = {.96F, .98F, 1}, PALE = {.8F, .85F, 1},
            VIOLET = {.66F, .42F, 1}, VIOLET_D = {.4F, .2F, .75F}, OLD_TOP = {.98F, .66F, .46F}, OLD_HAZE = {1, .9F, .72F}, OLD_LAND = {.33F, .48F, .26F};
    /** Segments along a seam's edge. */
    private static final int S = 22;

    private WorldwalkingShapes() {}

    /** A seam's opening as it stands to one eye: its two edges tip to tip, and the way it faces. */
    record Eye(Vec3 at, Vec3 along, Vec3 across, Vec3 normal, float length, float half, Vec3[] up, Vec3[] down) {}

    /**
     * The opening of a seam {@code length} long, {@code open} from 0 to 1. It turns its face to {@code camera} round its own
     * long axis unless {@code normal} says which way it faces.
     */
    static Eye eye(Vec3 camera, Vec3 at, Vec3 along, @Nullable Vec3 normal, float length, float width, float open, int seed) {
        Vec3 u = norm(along), n = normal;
        if (n == null) {
            Vec3 w = camera.subtract(at);
            n = w.subtract(u.scale(w.dot(u)));
            n = n.lengthSqr() < 1e-6 ? AuroraShapes.across(u)[0] : n.normalize();
        }
        Vec3 v = n.cross(u).normalize();
        Vec3[] up = new Vec3[S + 1], down = new Vec3[S + 1];
        for (int i = 0; i <= S; i++) {
            double s = -1 + 2.0 * i / S, h = WorldwalkingGeometry.half(width * open, s) * (1 + .2 * (hash(seed, i) - .5));
            Vec3 m = at.add(u.scale(s * length / 2));
            up[i] = m.add(v.scale(h)); down[i] = m.subtract(v.scale(h));
        }
        return new Eye(at, u, v, n, length, width * open, up, down);
    }

    /** A quad with its own alpha at each corner. */
    static void quad(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] col, float a0, float a1, float a2, float a3) {
        c.tri(p0, p1, p2, col, a0, a1, a2); c.tri(p0, p2, p3, col, a0, a2, a3);
    }
    /** A face lit by the sun, in the solid pass. */
    static void face(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] col) {
        Vec3 n = p1.subtract(p0).cross(p3.subtract(p0));
        n = n.lengthSqr() < 1e-12 ? UP : n.normalize();
        float[] lit = c.lit((float) n.x, (float) n.y, (float) n.z, col, new float[3]);
        quad(c, p0, p1, p2, p3, lit, 1, 1, 1, 1);
    }
    /** {@code p} turned by {@code angle} about the line through {@code o} along {@code axis}. */
    static Vec3 turn(Vec3 p, Vec3 o, Vec3 axis, double angle) {
        Vec3 k = norm(axis), v = p.subtract(o);
        double cs = Math.cos(angle), sn = Math.sin(angle);
        return o.add(v.scale(cs)).add(k.cross(v).scale(sn)).add(k.scale(k.dot(v) * (1 - cs)));
    }
    static Vec3 bez(Vec3 p0, Vec3 p1, Vec3 p2, double k) { return p0.scale((1 - k) * (1 - k)).add(p1.scale(2 * k * (1 - k))).add(p2.scale(k * k)); }
    /** An arc from {@code a} to {@code b}, its middle lifted. */
    static Vec3 arc(Vec3 a, Vec3 b, double lift, double k) { return bez(a, a.lerp(b, .5).add(0, lift, 0), b, k); }

    /**
     * The rim of a seam (the land through it is {@link OldLandView}'s): in the soft pass a violet shade round its inside edge,
     * so it reads by day; in the glow a white core in violet haze and bright points at its tips. {@code pulse} brightens it.
     */
    static void seam(Canvas c, Eye e, float open, float t, float a, float pulse, int seed) {
        if (c.solid() || open <= .003F || a <= .003F || e.length <= .02F) return;
        // A hair in front of the opening, so its light never flickers against it.
        Vec3 front = e.normal.scale(e.normal.dot(c.camera().subtract(e.at)) < 0 ? -.02 : .02);
        Vec3 mid = e.at.add(front);
        Vec3[][] edges = {new Vec3[S + 1], new Vec3[S + 1]};
        float[] prof = new float[S + 1];
        for (int i = 0; i <= S; i++) { edges[0][i] = e.up[i].add(front); edges[1][i] = e.down[i].add(front); prof[i] = (float) Math.sqrt(Math.max(0, Math.sin(Math.PI * i / S))); }
        if (c.soft()) {
            float[] w = new float[S + 1], al = new float[S + 1];
            for (int i = 0; i <= S; i++) { w[i] = .022F + .03F * prof[i]; al[i] = a * (.5F + .45F * prof[i]); }
            for (Vec3[] E : edges) {
                for (int i = 0; i < S; i++) {
                    Vec3 q0 = E[i].lerp(mid.add(e.along.scale(E[i].subtract(e.at).dot(e.along))), .3), q1 = E[i + 1].lerp(mid.add(e.along.scale(E[i + 1].subtract(e.at).dot(e.along))), .3);
                    quad(c, E[i], q0, q1, E[i + 1], VIOLET_D, .6F * a, 0, 0, .6F * a);
                }
                c.ribbon(E, w, VIOLET_D, al);
            }
            return;
        }
        float flick = (.85F + .15F * sin(t * .37F + seed * 1.7F)) * (1 + pulse);
        float[] hz = new float[S + 1], cr = new float[S + 1], ah = new float[S + 1], ac = new float[S + 1];
        for (int i = 0; i <= S; i++) {
            hz[i] = (.05F + .07F * open) * (.5F + .5F * prof[i]); cr[i] = .014F + .014F * prof[i];
            ah[i] = Math.min(1, a * .75F * flick * (.4F + .6F * prof[i])); ac[i] = Math.min(1, a * flick * (.5F + .5F * prof[i]));
        }
        for (Vec3[] E : edges) { c.ribbon(E, hz, VIOLET, ah); c.ribbon(E, cr, WHITE, ac); }
        for (int i = 0; i <= S; i += S) { c.glow(edges[0][i], .2F, VIOLET, .8F * a); c.glow(edges[0][i], .08F, WHITE, a); }
        c.glow(e.at, .7F * Math.max(.3F, e.length / 2), OLD_HAZE, .07F * a * open);
    }

    /** A seam seen from inside the old land: this world's cool light through it, and its rim. */
    static void back(Canvas c, Eye e, float open) {
        if (c.soft()) for (int i = 0; i < S; i++) quad(c, e.up[i], e.down[i], e.down[i + 1], e.up[i + 1], COOL, .4F, .4F, .4F, .4F);
        if (c.glow()) for (Vec3[] E : new Vec3[][]{e.up, e.down}) { c.ribbon(E, .12F, VIOLET, .7F * open, .7F * open); c.ribbon(E, .028F, WHITE, .9F * open, .9F * open); }
    }
    private static final float[] COOL = {.6F, .72F, .95F};

    /** Rule 2's plan: a soft silver glow where a seam will open, growing along it. */
    static void plan(Canvas c, Vec3 at, Vec3 along, double length, float k, float t) {
        if (!c.glow() || k <= .003F) return;
        Vec3 u = norm(along);
        Vec3[] pts = new Vec3[11];
        float[] w = new float[11], al = new float[11];
        for (int i = 0; i <= 10; i++) {
            float s = -1 + 2 * i / 10F, p = sin(PI * i / 10F);
            pts[i] = at.add(u.scale(s * length / 2 * (.4 + .6 * k))); w[i] = .13F * p + .02F; al[i] = .4F * k * p;
        }
        c.ribbon(pts, w, PALE, al);
        c.glow(at, .35F + .3F * k, PALE, .22F * k * (.8F + .2F * sin(t * .6F)));
    }

    /** How a pane of broken glass is drawn. */
    record Pane(int pieces, float life, boolean flash, float still, float alpha) {}
    static final Pane STRUCK = new Pane(7, 22, true, 2, 1), EDGES = new Pane(6, 20, false, -3, .72F), BREAKING = new Pane(9, 18, false, 2, 1);

    /**
     * Rule 4: a pane of broken glass on a struck face (across {@code normal}) that holds for two ticks, then falls away in
     * pieces that turn as they fall, with a silver flash and a violet glint.
     */
    static void shatter(Canvas c, Vec3 at, Vec3 normal, float size, float age, int seed, Pane o) {
        if (c.solid() || age < 0 || age > o.life) return;
        Vec3[] b = AuroraShapes.across(normal);
        Vec3 nn = norm(normal), centre = on(at, b, hash(seed, 99) * TWO_PI, size * .12);
        int k = o.pieces;
        float brk = Math.max(0, age - o.still), fa = o.alpha * (1 - smooth(o.life * .45F, o.life, age));
        for (int i = 0; i < k; i++) {
            Vec3 p1 = corner(at, b, i, k, seed, size), p2 = corner(at, b, (i + 1) % k, k, seed, size), cen = centre.add(p1).add(p2).scale(1 / 3.0);
            Vec3 out = norm(cen.subtract(at).add(nn.scale(size * (.6 + hash(seed, i + 40)))));
            Vec3 off = out.scale((.05 + .07 * hash(seed, i + 60)) * brk).add(0, -.005 * brk * brk, 0);
            Vec3 axis = new Vec3(hash(seed, i + 70) - .5, hash(seed, i + 80) - .5, hash(seed, i + 90) - .5);
            double spin = brk * .22 * (.5 + hash(seed, i + 95));
            Vec3 q0 = turn(centre, cen, axis, spin).add(off), q1 = turn(p1, cen, axis, spin).add(off), q2 = turn(p2, cen, axis, spin).add(off);
            if (c.soft()) c.tri(q0, q1, q2, PALE, .5F * fa, .32F * fa, .32F * fa);
            else {
                c.tri(q0, q1, q2, PALE, .14F * fa, .05F * fa, .05F * fa);
                c.glow(cen.add(off), .06F + .1F * size, WHITE, .6F * fa * (.6F + .4F * sin(age * .9F + i * 2.1F)));
            }
        }
        if (c.glow() && o.flash) {
            c.glow(at, size * 1.5F * (1 + age * .04F), WHITE, .7F * o.alpha * (1 - age / 6));
            c.glow(at, size * 1.9F, VIOLET, .6F * o.alpha * (1 - age / 13));
        }
    }
    private static Vec3 corner(Vec3 at, Vec3[] b, int i, int k, int seed, float size) { return on(at, b, (i + .6 * (hash(seed, i) - .5)) / k * TWO_PI, size * (.7 + .5 * hash(seed, i + 20))); }

    /** A seam closing: a flash where it was and the small panes of its edges falling. */
    static void snap(Canvas c, Vec3 at, float length, float age, int seed, float a) {
        if (c.solid() || age < 0 || age > 24) return;
        if (c.glow()) {
            c.glow(at, Math.min(.95F, .25F + .2F * length) * (1 + age * .05F), WHITE, .2F * a * (1 - age / 5));
            c.glow(at, Math.min(1.5F, .4F + .3F * length), VIOLET, .45F * a * (1 - age / 12));
        }
        shatter(c, at, c.camera().subtract(at), .16F + .08F * length, age, seed, EDGES);
    }

    /** A sliver of Hiro's blade: a flat kite of steel from {@code base} to {@code tip}, {@code w} wide, lit by the sun, violet at its edges. */
    static void sliver(Canvas c, Vec3 base, Vec3 tip, double w, @Nullable Vec3 across, float a, float[] col) {
        Vec3 d = tip.subtract(base);
        double L = d.length();
        if (L < 1e-3 || a <= .003F) return;
        Vec3 f = d.scale(1 / L), x = across == null ? AuroraShapes.across(f)[0] : across.subtract(f.scale(across.dot(f)));
        x = x.lengthSqr() < 1e-6 ? AuroraShapes.across(f)[0] : x.normalize();
        Vec3 m = base.add(d.scale(.34)), s1 = m.add(x.scale(w)), s2 = m.subtract(x.scale(w));
        if (c.solid()) {
            Vec3 th = f.cross(x).scale(.014);
            face(c, base.add(th), s1.add(th), tip.add(th), s2.add(th), col); face(c, base.subtract(th), s2.subtract(th), tip.subtract(th), s1.subtract(th), col);
            face(c, s1.add(th), s1.subtract(th), tip.subtract(th), tip.add(th), STEEL_D); face(c, s2.subtract(th), s2.add(th), tip.add(th), tip.subtract(th), STEEL_D);
        } else if (c.soft()) c.ribbon(new Vec3[]{base, m, tip}, new float[]{.003F, (float) w * .7F, .003F}, mix(col, WHITE, .25F), new float[]{.95F, .95F, .95F});
        else {
            c.glow(base.lerp(tip, .45), (float) (.09 + .25 * L), VIOLET, .32F * a);
            c.glow(tip, .07F, WHITE, .6F * a);
            c.tri(s1, tip, s2, PALE, .12F * a, .3F * a, .12F * a);
        }
    }

    interface Path { Vec3 at(double k); }

    /** A shard in flight along {@code path}, now at {@code k} from 0 to 1: the sliver, and a violet tail behind it. */
    static void fly(Canvas c, Path path, double k, float s) {
        if (k <= 0 || k >= 1) return;
        Vec3 p = path.at(k), f = norm(p.subtract(path.at(Math.max(0, k - .03))));
        sliver(c, p.subtract(f.scale(.17 * s)), p.add(f.scale(.17 * s)), .055 * s, null, 1, STEEL);
        if (!c.glow()) return;
        Vec3[] pts = new Vec3[9];
        float[] w = new float[9], wc = new float[9], al = new float[9], ac = new float[9];
        for (int i = 0; i <= 8; i++) { pts[i] = path.at(Math.max(0, k - .3 * (1 - i / 8.0))); w[i] = .154F * s * i / 8; wc[i] = .0455F * s * i / 8; al[i] = .6F * i / 8; ac[i] = .8F * i / 8; }
        c.ribbon(pts, w, VIOLET, al); c.ribbon(pts, wc, WHITE, ac);
        c.glow(p, .28F * s, VIOLET, .5F);
    }

    /** The shard that pins a seam open, at its end, in line with it. */
    static void pin(Canvas c, Vec3 end, Vec3 along, float t) {
        double b = .02 * sin(t * .25F);
        sliver(c, end.add(along.scale(-.24 + b)), end.add(along.scale(.16 + b)), .055, null, 1, STEEL);
        if (c.glow()) c.glow(end, .3F, VIOLET, .5F);
    }
}
