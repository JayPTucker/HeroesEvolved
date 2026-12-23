package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Sunborn's shapes, one palette: what it is to hold a star. Everything they draw is one of the sun's own things or one
 * of the things light does, drawn per pixel by {@link Radiance}, so it reads as one power and as nobody else's
 * (docs/sunborn.md):
 *
 * <ol>
 *   <li><b>The star itself.</b> Any light they gather is a little sun ({@link #sunlet}): a boiling face, a corona that
 *       streams, {@link #loops} that arch off it and fall back.</li>
 *   <li><b>Real optics.</b> They shape light with glass ({@link #lens}, {@link #prism}) that bends the world behind it,
 *       and an area is told by the net of caustics glass throws on the ground, drawing together to a point
 *       ({@link #focalRing}).</li>
 *   <li><b>Light falls on things.</b> Every bright thing lights the ground and the bodies near it and throws their
 *       shadows ({@code Radiance.lamp}).</li>
 *   <li><b>What light strikes answers</b> ({@link #answer}): a blister of sun on the face that boils and cools, a ring of
 *       plasma, small loops thrown up. Never flames, never flat rays, never dots.</li>
 * </ol>
 */
final class SunbornShapes {
    static final float[] WHITE = {1, .98F, .93F}, CORE = {1, .93F, .72F}, GOLD = {1, .78F, .34F}, AMBER = {1, .58F, .2F}, ROSE = {1, .55F, .48F},
            DEEP = {.93F, .47F, .06F}, ASH = {.16F, .16F, .18F};
    /** For {@link Radiance}, where a tint says how the light burns up to white: the sun's gold, its cooler edge, dawn's. */
    static final float[] SUN = {1, .71F, .31F}, EMBER = {1, .58F, .24F}, DAWN = {1, .61F, .42F}, PALE = {1, .87F, .62F}, DUSK = {0, 0, 0};

    private SunbornShapes() {}

    /** How much body light needs to be seen against the sky: most at noon, none by night. */
    static float under(Canvas c) { return smooth(.35F, .9F, c.daylight); }
    private static boolean lit(Canvas c, float alpha) { return alpha > .004F && (c.glow() || c.soft() && under(c) > .05F); }

    /** Light at a point, white at its heart. */
    static void bloom(Canvas c, Vec3 at, float r, float a) { Radiance.glow(c, at, r * 1.7F, SUN, a, .5F, .35F, 0); }
    static Vec3 toCamera(Canvas c, Vec3 at) { return norm(c.camera().subtract(at)); }

    // ---- The star

    /** A little sun: its boiling face, its corona, and {@code loops} prominences standing off it. {@code heat} is 1 at work, 0 an ember. */
    static void sunlet(Canvas c, Vec3 at, float r, float a, float heat, int loops, int seed) {
        if (!c.soft() || a <= .004F || r <= .004F) return;
        float breath = 1 + .03F * sin(clock(c) * .23F + seed);
        Radiance.star(c, at, r * breath, a, heat, .5F, seed * .37F);
        Radiance.corona(c, at, null, r * .97F * breath, r * 3.4F, mix(EMBER, SUN, heat), a * (.35F + .65F * heat), 1, 1, seed * .173F);
        Radiance.glow(c, at, r * 7, SUN, a * .55F * heat, .06F, .4F, seed);
        if (loops > 0) loops(c, at, r, loops, 1, a, 44, seed);
    }

    /** Prominences: plasma that springs from a ball's face, arches along its field and falls back, each in its own time. */
    static void loops(Canvas c, Vec3 at, float r, int n, float high, float a, float life, int seed) {
        if (!c.soft() || a <= .004F) return;
        if (minimal()) n = (n + 1) / 2;
        float t = clock(c);
        for (int i = 0; i < n; i++) {
            float turn = t / life * (.8F + .4F * hash(seed, i)) + hash(seed, i + 9);
            int era = Mth.floor(turn), s = seed * 31 + i * 7 + (era & 1023) * 13;
            float k = turn - era, up = 2 * hash(s, 2) - 1, round = hash(s, 1) * TWO_PI, flat = Mth.sqrt(1 - up * up);
            Vec3 out = new Vec3(flat * cos(round), up, flat * sin(round));
            arch(c, at, r * .98F, out, hash(s, 3) * TWO_PI, .34F + .34F * hash(s, 4), r * high * (.45F + .8F * hash(s, 5)) * sin(PI * Math.min(1, k * 1.1F)), Math.min(r * .2F, .035F + r * .055F), a * smooth(0, .12F, k) * (1 - smooth(.82F, 1, k)), SUN, s & 63);
        }
    }
    /**
     * One loop on a ball of radius {@code r}: feet {@code foot} radians either side of {@code out}, {@code high} off its
     * face and never taller than an arch of that span can be (any taller is a petal, not a loop). Two strands on one field.
     */
    static void arch(Canvas c, Vec3 at, float r, Vec3 out, float turn, float foot, float high, float w, float a, float[] tint, int seed) {
        if (a <= .004F || high <= .01F || !c.soft()) return;
        Vec3[] b = across(out);
        Vec3 lean = b[0].scale(cos(turn)).add(b[1].scale(sin(turn))), tilt = out.cross(lean);
        int n = 14;
        float tall = Math.min(high, 1.7F * foot * r);
        for (int s = 0; s < 2; s++) {
            Vec3[] line = new Vec3[n + 1];
            float[] wide = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, ang = (2 * k - 1) * foot * (s == 0 ? 1 : .72F), arc = sin(PI * k);
                line[i] = at.add(out.scale(cos(ang)).add(lean.scale(sin(ang))).add(tilt.scale((s == 0 ? .3 : -.2) * foot * arc)).scale(r + tall * arc * (s == 0 ? 1 : .6F)));
                wide[i] = w * (1.1F + .7F * arc) * (s == 0 ? 1 : .8F); al[i] = a * (s == 0 ? 1 : .7F) * (.55F + .45F * arc);
            }
            Radiance.plasma(c, line, wide, al, tint, .9F, .55F, seed * .31F + s * .4F);
        }
    }

    // ---- Glass

    /**
     * A lens across {@code axis}: real glass, bulged both ways, that magnifies what is behind it. With {@code charge} the
     * light it gathers narrows to a little sun {@code focal} blocks along.
     */
    static void lens(Canvas c, Vec3 at, Vec3 axis, float r, float a, float charge, float focal) {
        if (r <= .01F || a <= .004F || !c.soft()) return;
        Vec3 way = norm(axis);
        Radiance.lens(c, at, way, r, r * .2F, a, .75F, SUN);
        // Light catches in the rim and slides round it.
        Radiance.halo(c, at, way, r, r * .3F, SUN, .75F * a, .8F, 1, clock(c) * .004F);
        if (charge <= .003F || focal <= 0) return;
        Vec3 focus = at.add(way.scale(focal));
        gather(c, at, focus, r * .92F, a * charge);
        sunlet(c, focus, (.05F + .13F * charge) * Math.min(1.6F, .5F + r), a * charge, .5F + .5F * charge, charge > .5F ? 3 : 0, 3);
    }
    /** Light narrowing from a lens to its focus: shafts from the side, a glow through the glass when looked along. */
    static void gather(Canvas c, Vec3 from, Vec3 focus, float r, float a) {
        if (!c.soft() || a <= .004F) return;
        double reach = from.distanceTo(focus);
        float side = 1 - along(c, from, focus.subtract(from), reach);
        Radiance.shaft(c, from, focus, r * 1.25F, r * .1F, SUN, .85F * a * side, 5, .12F, clock(c) * .002F);
        Radiance.shaft(c, from, focus, r * .8F, r * .06F, PALE, .7F * a * side, 2.4F, .1F, .4F - clock(c) * .001F);
    }

    /** 1 when the eye looks down {@code axis} at a light {@code reach} long, 0 from the side of it. */
    static float along(Canvas c, Vec3 at, Vec3 axis, double reach) {
        Vec3 way = norm(axis);
        return smooth(.82F, .97F, (float) Math.abs(way.dot(norm(at.add(way.scale(reach * .4)).subtract(c.camera())))));
    }

    /**
     * A beam: a white core in a gold sheath in an amber haze, narrow where it leaves the focus, halos sliding along it.
     * {@code w} is half its width; {@code reveal} how far it has reached.
     */
    static void shaft(Canvas c, Vec3 from, Vec3 to, float w, float a, float reveal, float slide, float[] col) {
        Vec3 d = to.subtract(from);
        float length = (float) d.length();
        if (reveal <= 0 || length < .05F) return;
        bloom(c, from, w * 3, .8F * a * smooth(.3F, 1, (float) from.distanceTo(c.camera())));
        if (reveal >= .999F) bloom(c, to, w * 4, .9F * a);
        if (!lit(c, a)) return;
        float t = clock(c);
        int n = 12;
        Vec3[] pts = new Vec3[n + 1];
        float[] core = new float[n + 1], sheath = new float[n + 1], haze = new float[n + 1], ca = new float[n + 1], sa = new float[n + 1], ha = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n * reveal, pulse = 1 + .08F * sin(t * 1.3F - k * length * 2), flare = .45F + .55F * smooth(0, Math.min(.3F, 1.2F / length), k);
            pts[i] = from.add(d.scale(k));
            core[i] = w * .64F * pulse * flare; sheath[i] = w * 2 * pulse * flare; haze[i] = w * 4.8F * flare;
            ca[i] = a; sa[i] = .65F * a; ha[i] = .22F * a;
        }
        if (c.soft()) {
            float k = under(c);
            for (int i = 0; i <= n; i++) { sa[i] = .75F * a * k; ha[i] = .22F * a * k; }
            c.ribbon(pts, haze, AMBER, ha); c.ribbon(pts, sheath, DEEP, sa);
            return;
        }
        c.ribbon(pts, haze, AMBER, ha); c.ribbon(pts, sheath, col, sa); c.ribbon(pts, core, WHITE, ca);
        int halos = Math.clamp(Math.round(length / 1.4F), 2, 18);
        for (int k = 0; k < halos; k++) {
            float f = Mth.positiveModulo(k / (float) halos + t * slide / length, 1);
            if (f <= reveal) c.ring(from.add(d.scale(f)), d, w * 1.5F, w * .4F, 0, TWO_PI, CORE, .6F * a * sin(PI * f));
        }
    }
    static void shaft(Canvas c, Vec3 from, Vec3 to, float w, float a, float reveal) { shaft(c, from, to, w, a, reveal, .7F, GOLD); }


    /** A slug of light: a sun the size of a fist, its corona swept back, plasma trailing no longer than it has flown. */
    static void slug(Canvas c, Vec3 at, Vec3 dir, float s, float a, float flown) {
        if (!c.soft() || a <= .004F) return;
        Vec3 f = norm(dir);
        float tail = Math.min(3.4F * s, flown), t = clock(c);
        if (tail > .1F) {
            Vec3[] b = across(f);
            int n = 10;
            for (int strand = 0; strand < 2; strand++) {
                Vec3[] line = new Vec3[n + 1];
                float[] w = new float[n + 1], al = new float[n + 1];
                for (int i = 0; i <= n; i++) {
                    float k = i / (float) n;
                    // It winds as it flies, tightest at the head.
                    line[i] = on(at.subtract(f.scale((1 - k) * tail * (strand == 0 ? 1 : .8))), b, strand * PI + t * 1.1F + (1 - k) * 5, .13F * s * (1 - k) * k * 4);
                    w[i] = s * (.06F + .26F * k); al[i] = a * k * k;
                }
                Radiance.plasma(c, line, w, al, SUN, .5F, .8F, strand * .4F);
            }
            Radiance.column(c, at.subtract(f.scale(tail)), at, .08F * s, .34F * s, 0, .8F * a, SUN, .6F, 0);
        }
        sunlet(c, at, .15F * s, a, 1, 0, 5);
        Radiance.lamp(c, at, 3 + 3 * s, SUN, 1.5F * a, true, 0, 0);
    }

    /** Plasma thrown off a face: short strands along the arcs they fly, sinking and cooling. */
    static void spray(Canvas c, Vec3 at, Vec3 normal, int n, float age, float life, float speed, float size, int seed) {
        if (!c.soft() || age < 0 || age > life) return;
        float k = age / life;
        if (minimal()) n /= 2;
        for (int i = 0; i < n; i++) {
            Vec3 way = new Vec3(hash(seed, i) - .5, hash(seed, i + 30) * .8, hash(seed, i + 60) - .5);
            if (normal != null) way = normal.scale(.8).add(way.scale(1.5));
            way = norm(way).scale(speed * (.55F + .9F * hash(seed, i + 90)));
            int m = 6;
            Vec3[] line = new Vec3[m + 1];
            float[] w = new float[m + 1], al = new float[m + 1];
            for (int j = 0; j <= m; j++) {
                float u = j / (float) m, then = Math.max(0, age - 4.5F * (1 - u));
                // Thrown hard, slowed by the air, then only falling.
                line[j] = at.add(way.scale(9 * (1 - Math.exp(-then / 9)))).add(0, -.011 * then * then, 0);
                w[j] = size * (.25F + .75F * u) * (1 - .6F * k); al[j] = u * (1 - k) * (1 - k);
            }
            Radiance.plasma(c, line, w, al, mix(SUN, EMBER, k), .3F, 1 - k, i * .21F);
        }
    }

    /** What light strikes. {@code normal} is the face it struck; {@code size} 1 for an ordinary shot. */
    static void answer(Canvas c, Vec3 at, Vec3 normal, float age, float size, int seed) {
        if (age < 0 || age > 34 || !c.soft() || size <= .01F) return;
        Vec3 n = norm(normal), heart = at.add(n.scale(.08 * size));
        float flash = Math.max(0, 1 - age / 8), cool = unit(age / 26), wide = Math.min(size, 3);
        // Struck off a foe who has been knocked away, it must be gone before it is seen hanging in the air.
        boolean onGround = n.y > .9;
        Radiance.glow(c, heart, 2.6F * size, SUN, flash, .8F, .7F, seed);
        Radiance.lamp(c, at.add(n.scale(.4 * wide)), 3 + 3.4F * size, SUN, 2.6F * flash * flash + .7F * (1 - cool), true, .5F, seed * .13F);
        // A blister of the sun itself is left on the face; it boils, sinks and goes out.
        Radiance.star(c, at, .24F * wide * easeOut(age / 2.5F) * (1 - smooth(4, onGround ? 32 : 13, age)), 1, 1 - .7F * cool, .7F, seed);
        Radiance.corona(c, at, null, .2F * wide, 1.15F * size, SUN, (1 - unit(age / 12)), 1, unit(age / 3), seed * .31F);
        if (age < 13) Radiance.hoop(c, heart, n, (.18F + .95F * easeOut(age / 11)) * size, .17F * size * (1 - age / 15), 0, TWO_PI, mix(SUN, DAWN, age / 13), 1 - age / 13, .7F, .8F, seed * .1F);
        if (onGround) Radiance.caustic(c, at, 3 * size, 1.2F, 1 - .8F * easeOut(age / 9), SUN, 1.3F * (1 - unit(age / 24)), .2F, seed * .07F);
        Vec3[] b = across(n);
        for (int i = 0; i < (!onGround || size < 1.4F ? 0 : minimal() ? 2 : 4); i++) {
            float life = 13 + 9 * hash(seed, i), k = age / life;
            if (k >= 1) continue;
            Vec3 out = norm(n.add(b[0].scale(1.3 * (hash(seed, i + 5) - .5))).add(b[1].scale(1.3 * (hash(seed, i + 6) - .5))));
            arch(c, at.subtract(n.scale(.3 * wide)), .5F * wide, out, hash(seed, i + 7) * TWO_PI, .8F, wide * (.45F + .45F * hash(seed, i + 8)) * sin(PI * k), .075F * wide, 1 - k * k, mix(SUN, EMBER, k), i);
        }
        spray(c, heart, n, onGround ? 7 : 11, age, 18, .17F * wide, .08F * wide, seed);
    }
    /** Where a beam rests on something: the face boils under it for as long as it is held. */
    static void burning(Canvas c, Vec3 at, Vec3 normal, float size, float a) {
        if (!c.soft() || a <= .01F) return;
        Vec3 n = norm(normal);
        float t = clock(c), s = size * (.94F + .06F * sin(t * 1.7F));
        Radiance.star(c, at, .3F * s, a, 1, .3F, 2);
        Radiance.corona(c, at, null, .28F * s, 1.6F * s, SUN, a, 1, 1, .2F);
        Radiance.glow(c, at.add(n.scale(.1)), 2.4F * s, SUN, .8F * a, .35F, .6F, 1);
        Radiance.lamp(c, at.add(n.scale(.5)), 5 + 3 * size, SUN, 1.9F * a, true, .6F, .3F);
        loops(c, at, .34F * s, 5, 1.2F, a, 16, 11);
        for (int i = 0; i < 2; i++) { float age = Mth.positiveModulo(t + i * 5, 10); Radiance.hoop(c, at.add(n.scale(.06)), n, (.2F + .9F * easeOut(age / 10)) * s, .13F * s, 0, TWO_PI, SUN, .8F * a * (1 - age / 10), .7F, .7F, i); }
    }

    /**
     * Where light is about to come down: the net of caustics it throws, {@code r} wide now and {@code k} of the way to
     * its point, brighter as it draws in. Its bright rim is exactly {@code r}.
     */
    static void focalRing(Canvas c, Vec3 at, float r, float k, float a) {
        if (!c.soft() || a <= .004F) return;
        Radiance.caustic(c, at, r / .9F, 2.2F, k * k, SUN, a * (.75F + 1.1F * k), .8F + .6F * k, .31F);
        Radiance.lamp(c, at.add(0, .5 + .35 * r, 0), r * 1.6F + 2, SUN, a * (.25F + 1.3F * k * k), false, .5F, .1F);
        if (k > .7F) Radiance.glow(c, at.add(0, .12, 0), 1.2F + 1.4F * r, SUN, a * (k - .7F) * 3, .8F, .5F, 0);
    }

    /**
     * A column of sunlight {@code h} tall: down onto {@code at} ({@code reach}: how far it has come), or with {@code up},
     * rising from it. A white core in a streaming sheath, strands of plasma winding round it, halos sliding with the light.
     */
    static void column(Canvas c, Vec3 at, float r, float h, float a, float reach, boolean up) {
        if (reach <= .003F || a <= .004F || !c.soft()) return;
        float t = clock(c), top = up ? h * reach : h, bottom = up ? 0 : h * (1 - reach), tall = top - bottom;
        Vec3 lo = at.add(0, bottom, 0), hi = at.add(0, top, 0);
        Radiance.column(c, lo, hi, r * 2.6F, r * (up ? 4 : 3), a, up ? 0 : .7F * a, SUN, 1, .3F);
        int strands = minimal() ? 2 : 6, n = 16;
        float span = Math.min(tall, r * 9);
        for (int s = 0; s < strands && span > .5F; s++) {
            // Lines of its field: each leaves the column, swells out and goes back in higher up, on its own time.
            float turn = t / 26 + s / (float) strands, k0 = turn - Mth.floor(turn);
            int era = (Mth.floor(turn) & 255) * 7 + s;
            float from = span * (up ? .05F + .5F * hash(81, era) : .75F * hash(81, era)), size = r * (2.2F + 2.4F * hash(82, era)), round = hash(83, era) * TWO_PI, out = r * (.5F + .9F * hash(84, era)) * sin(PI * k0);
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, arc = sin(PI * k);
                line[i] = flat(at, r * .5F + out * 1.5F * arc, round + .5F * k, bottom + from + size * k);
                w[i] = r * (.08F + .07F * arc); al[i] = a * sin(PI * k0) * (.5F + .5F * arc);
            }
            Radiance.plasma(c, line, w, al, SUN, .9F, .55F, s * .3F);
        }
        for (int k = 0; k < 4; k++) {
            float f = Mth.positiveModulo(k / 4F + t * .035F, 1), y = up ? bottom + span * 1.6F * f : bottom + span * 1.6F * (1 - f);
            if (y < top) Radiance.hoop(c, at.add(0, y, 0), UP, r * (1.35F + (up ? .5F * f : 0)), r * .2F, 0, TWO_PI, PALE, .8F * a * sin(PI * f), .3F, .7F, k * .2F);
        }
        if (up || reach > .97F) {
            Radiance.glow(c, at.add(0, .3 * r, 0), r * 5, SUN, .9F * a, .6F, .6F, 0);
            Radiance.lamp(c, at.add(0, 1.1 + .8 * r, 0), 6 + r * 6, SUN, 3 * a, true, .35F, .2F);
        }
    }

    /**
     * A prism: a turning bar of cut glass whose faces each show the world bent a different way, white light going in on
     * the side the sun is and coming out the other side in its colours.
     */
    static void prism(Canvas c, Vec3 at, float size, float a) {
        if (size <= .01F || a <= .004F || !c.soft()) return;
        float r = .46F * size, h = .62F * size, spin = clock(c) * .03F;
        Vec3[] low = new Vec3[3], high = new Vec3[3];
        for (int i = 0; i < 3; i++) { low[i] = flat(at, r, spin + i * TWO_PI / 3, -h); high[i] = flat(at, r, spin + i * TWO_PI / 3, h); }
        for (int i = 0; i < 3; i++) {
            int j = (i + 1) % 3;
            Vec3 n = norm(low[i].add(low[j]).scale(.5).subtract(at.subtract(0, h, 0))), ml = low[i].lerp(low[j], .5), mh = high[i].lerp(high[j], .5);
            // Two halves, so the lit edges fade toward the middle of each face.
            Radiance.facet(c, low[i], ml, mh, high[i], n, 1, .2F, .2F, 1, 1, 1, SUN, a);
            Radiance.facet(c, ml, low[j], high[j], mh, n, .2F, 1, 1, .2F, 1, 1, SUN, a);
            Radiance.column(c, low[i], high[i], .07F * size, .07F * size, .9F * a, .9F * a, PALE, .3F, i);
            Radiance.column(c, high[i], high[j], .05F * size, .05F * size, .8F * a, .8F * a, PALE, .3F, i);
            Radiance.column(c, low[i], low[j], .05F * size, .05F * size, .8F * a, .8F * a, PALE, .3F, i);
        }
        Radiance.facet(c, high[0], high[1], high[2], high[2], UP, .9F, .9F, .9F, .9F, .4F, 1, SUN, a);
        Radiance.facet(c, low[0], low[1], low[2], low[2], UP.scale(-1), .9F, .9F, .9F, .9F, .4F, 1, SUN, a);
        Radiance.glow(c, at, 1.6F * size, SUN, .4F * a, .25F, .5F, 0);
        // The colours it throws.
        Vec3 in = sun(c), out = norm(new Vec3(-in.x, -.42, -in.z - .15));
        Vec3 red = norm(out.cross(toCamera(c, at)));
        Radiance.spectrum(c, at.add(out.scale(.25 * size)), out, red, 4.4F * size, .34F, a, .2F);
        Radiance.shaft(c, at, at.add(in.scale(5 * size)), .26F * size, .16F * size, PALE, .6F * a, 1.5F, 1, .3F);
    }

    /** The way to the sun from here: over the eastern edge at dawn, overhead at noon. */
    static Vec3 sun(Canvas c) { float a = c.level.getSunAngle(c.partial); return new Vec3(-sin(a), Math.max(.15, cos(a)), 0).normalize(); }

    /** Sunlight being drunk: {@code n} soft shafts out of the sun, one inside another, narrowing into a point. */
    static void drink(Canvas c, Vec3 into, float a, int n, int seed) {
        if (!c.soft() || a <= .004F) return;
        Vec3 d = sun(c);
        float t = clock(c);
        for (int i = 0; i < n; i++) {
            float k = i / (float) Math.max(1, n), beat = .75F + .25F * sin(t * .13F + i * 2.1F);
            Radiance.shaft(c, into, into.add(d.scale(7 + 3 * k)), .10F + .06F * i, .55F + .45F * i, i == 0 ? PALE : SUN, (.7F - .2F * k) * a * beat, 1.6F + i, 1, seed * .3F + i * .37F + t * .0008F);
        }
        Radiance.glow(c, into, .9F, SUN, .7F * a, .5F, .5F, seed);
    }

    // ---- Sunflight

    /**
     * The beam behind a flyer, along the way really flown ({@code path[0]} at the body, newest first): full at the back,
     * swelling just behind it, then thinning and cooling to nothing, with swells of light running back along it.
     * {@code power} (0 to 1) is how fast they go. No halos: seen from the side a ring across it turns to a hairline.
     */
    static void sunBeam(Canvas c, Vec3[] path, float width, float power, float a) {
        int n = path.length;
        if (n < 2 || a <= .004F || c.solid()) return;
        float t = clock(c), wide = 2 * width * (.55F + .45F * power);
        float[] w = new float[n], big = new float[n], al = new float[n], soft = new float[n];
        for (int i = 0; i < n; i++) {
            float x = i / (n - 1F);
            w[i] = wide * (.55F + .75F * smooth(0, .18F, x)) * (1 - .62F * x) * (1 + .24F * power * sin(x * 19 - t * .85F));
            al[i] = a * (float) Math.pow(1 - x, 1.25);
        }
        if (c.soft()) {
            for (int i = 0; i < n; i++) { big[i] = w[i] * 1.55F; soft[i] = .6F * al[i]; }
            c.ribbon(path, big, mix(AMBER, GOLD, .6F), soft);
            for (int i = 0; i < n; i++) soft[i] = .85F * al[i];
            c.ribbon(path, w, GOLD, soft);
            return;
        }
        for (int i = 0; i < n; i++) { big[i] = w[i] * 1.5F; soft[i] = .22F * al[i]; }
        c.ribbon(path, big, AMBER, soft);
        for (int i = 0; i < n; i++) { big[i] = w[i] * .42F; soft[i] = .95F * al[i] * (1 - smooth(.4F, .9F, i / (n - 1F))); }
        c.ribbon(path, big, CORE, soft);
    }

    /** The aura round a lit body: soft gold sheets along {@code spine} (feet to crown), feathered to nothing. */
    static void aura(Canvas c, Vec3 feet, Vec3 crown, float stand, float k, float[] warm) {
        if (k <= .004F || c.solid()) return;
        float t = clock(c), breath = .92F + .08F * sin(t * .17F);
        Vec3 along = crown.subtract(feet);
        int n = 12;
        Vec3[] spine = new Vec3[n + 1];
        float[] w = new float[n + 1], big = new float[n + 1], fade = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, dome = (float) Math.sqrt(Math.max(0, 1 - (2 * u - 1) * (2 * u - 1)));
            spine[i] = feet.add(along.scale(-.22 + 1.46 * u));
            w[i] = 2 * (.5F + 1.5F * stand) * (.35F + .65F * dome) * (.94F + .06F * sin(t * .23F - u * 7));
            fade[i] = dome * dome;
        }
        if (c.soft()) {
            for (int i = 0; i <= n; i++) { big[i] = w[i] * 1.35F; al[i] = .36F * k * breath * fade[i]; }
            c.ribbon(spine, big, AMBER, al);
            for (int i = 0; i <= n; i++) al[i] = .5F * k * breath * fade[i];
            c.ribbon(spine, w, warm, al);
            return;
        }
        for (int i = 0; i <= n; i++) { big[i] = w[i] * 1.1F; al[i] = .3F * k * breath * fade[i]; }
        c.ribbon(spine, big, AMBER, al);
        for (int i = 0; i <= n; i++) { big[i] = w[i] * .45F; al[i] = .2F * k * fade[i]; }
        c.ribbon(spine, big, CORE, al);
    }

    /**
     * Currents of sun round a lit body: from under the feet they swing out, wind up round it and close over the crown, on
     * its own axis, so they lie down when it does. Each is seen only where its light runs, or they'd read as a cage.
     */
    static void currents(Canvas c, Vec3 feet, Vec3 crown, float out, float[] tint, float alpha, int count) {
        if (!c.soft() || alpha <= .01F || feet.distanceToSqr(c.camera()) > 64 * 64) return;
        Vec3 along = crown.subtract(feet);
        Vec3[] b = across(along);
        float t = clock(c);
        int n = 26;
        for (int k = 0; k < count; k++) {
            Vec3[] path = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            float wide = out * (k % 3 == 0 ? 1 : k % 3 == 1 ? .8F : .62F), az = (k + .55F * hash(83, k)) * TWO_PI / count + t * .025F, speed = .036F + .012F * hash(84, k);
            for (int i = 0; i <= n; i++) {
                float s = i / (float) n, turn = s * PI, off = .1F + wide * (float) Math.pow(Math.max(0, sin(turn)), 1.4);
                path[i] = AuroraShapes.on(feet.add(along.scale(-.06 + 1.18 * (.5 - .5 * cos(turn)))), b, az + s * 2.2F, off);
                // A bright bead climbing with a long tail under it.
                float run = Mth.positiveModulo(t * speed + hash(85, k) - s * .9F, 1), light = (1 - run) * (1 - run) * smooth(0, .06F, run);
                w[i] = .05F + .055F * light;
                a[i] = alpha * smooth(0, .14F, s) * (1 - smooth(.86F, 1, s)) * (.06F + .94F * light);
            }
            Radiance.plasma(c, path, w, a, tint, .35F, .55F, k * .29F);
        }
    }
}
