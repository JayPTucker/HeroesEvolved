package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Sunborn's shapes, one palette. Everything they draw keeps four rules, so it reads as one power (docs/sunborn.md):
 *
 * <ol>
 *   <li><b>No thin lines.</b> A ray is a tapered wedge ({@link #burst}); a beam is a wide shaft with halos sliding along
 *       it ({@link #shaft}). Discs, halos, lenses and columns only.</li>
 *   <li><b>Gather, then give.</b> A {@link #lens} forms and gathers to a white focus (the plan), then gives the light.</li>
 *   <li><b>Areas are told by a {@link #focalRing}</b> tightening to a point, like sunlight through a magnifying glass.</li>
 *   <li><b>What light strikes answers</b> ({@link #answer}): a white flash, a halo on the face, motes, a gold glow that
 *       cools. Never flames.</li>
 * </ol>
 *
 * <p>The light is additive, which a noon sky swallows: by day each shape also lays a deeper amber body under itself in
 * the soft pass ({@link #under}).</p>
 */
final class SunbornShapes {
    static final float[] WHITE = {1, .98F, .93F}, CORE = {1, .93F, .72F}, GOLD = {1, .78F, .34F}, AMBER = {1, .58F, .2F}, ROSE = {1, .55F, .48F},
            DEEP = {.93F, .47F, .06F}, ASH = {.16F, .16F, .18F};

    private SunbornShapes() {}

    /** How much deeper colour the soft pass lays under the light: most at noon, none by night. */
    static float under(Canvas c) { return smooth(.35F, .9F, c.daylight); }
    private static boolean lit(Canvas c, float alpha) { return alpha > .004F && (c.glow() || c.soft() && under(c) > .05F); }

    /** Light at a point: amber haze, gold, a white heart. */
    static void bloom(Canvas c, Vec3 at, float r, float a) { bloom(c, at, r, a, GOLD); }
    static void bloom(Canvas c, Vec3 at, float r, float a, float[] col) {
        if (a <= .004F || r <= .003F) return;
        if (c.soft()) { if (under(c) > .05F) c.glow(at, r * .7F, DEEP, .34F * a * under(c)); return; }
        if (!c.glow()) return;
        c.glow(at, r, AMBER, .3F * a); c.glow(at, r * .55F, col, .6F * a); c.glow(at, r * .22F, WHITE, a);
    }
    /** As {@link #bloom}, on the ground: it stands on {@code at} instead of being sliced by it. */
    static void dome(Canvas c, Vec3 at, float r, float a) {
        if (a <= .004F || r <= .003F) return;
        Vec3 up = at.add(0, r * .3, 0);
        double floor = at.y + .03;
        if (c.soft()) { if (under(c) > .05F) c.glow(up, r * .7F, DEEP, .34F * a * under(c), floor); return; }
        if (!c.glow()) return;
        c.glow(up, r, AMBER, .3F * a, floor); c.glow(up, r * .55F, GOLD, .6F * a, floor); c.glow(up, r * .22F, WHITE, a, floor);
    }
    /** As {@link #bloom}, but never filling the view of whoever stands in it. */
    static void clear(Canvas c, Vec3 at, float r, float a) { bloom(c, at, r, a * smooth(r * .35F, r * 1.1F, (float) at.distanceTo(c.camera()))); }

    static Vec3 toCamera(Canvas c, Vec3 at) { return norm(c.camera().subtract(at)); }

    /**
     * A sunburst: {@code n} tapered wedges round {@code at} in the plane across {@code axis} (null: facing the camera),
     * from {@code r0} out to {@code r1}, every other one shorter. {@code r1} below {@code r0} points them inward.
     */
    static void burst(Canvas c, Vec3 at, Vec3 axis, float r0, float r1, int n, float spin, float a, float width, float shorter, float[] col) {
        if (!lit(c, a)) return;
        Vec3[] b = across(axis == null ? toCamera(c, at) : axis);
        float t = clock(c);
        if (minimal()) n = Math.max(5, n / 2);
        for (int i = 0; i < n; i++) {
            float ang = spin + i / (float) n * TWO_PI, len = (i % 2 == 1 ? shorter : 1) * (.82F + .18F * sin(t * .31F + i * 2.13F));
            float reach = r0 + (r1 - r0) * len, half = TWO_PI / n * width;
            Vec3 l = on(at, b, ang - half, r0), r = on(at, b, ang + half, r0), tip = on(at, b, ang, reach);
            if (c.soft()) { c.tri(l, r, tip, DEEP, .5F * a * under(c), .5F * a * under(c), 0); continue; }
            c.tri(l, r, tip, col, .55F * a, .55F * a, 0);
            c.tri(on(at, b, ang - half * .4, r0), on(at, b, ang + half * .4, r0), on(at, b, ang, r0 + (reach - r0) * .7), WHITE, a, a, 0);
        }
    }
    static void burst(Canvas c, Vec3 at, Vec3 axis, float r0, float r1, int n, float spin, float a) { burst(c, at, axis, r0, r1, n, spin, a, .45F, .6F, GOLD); }

    /**
     * A lens of light across {@code axis}: a disc brighter at its rim, rings drawing inward as it gathers, a sheen
     * turning round it and, with {@code charge}, a cone of gathered light to a white focus {@code focal} blocks along.
     */
    static void lens(Canvas c, Vec3 at, Vec3 axis, float r, float a, float charge, float focal) {
        if (r <= .01F || !lit(c, a)) return;
        if (c.soft()) { float k = under(c) * a; c.ring(at, axis, r, Math.max(.04F, r * .16F), 0, TWO_PI, DEEP, .6F * k); c.disc(at, axis, r, GOLD, .06F * k, .2F * k); return; }
        float t = clock(c);
        c.disc(at, axis, r, GOLD, .1F * a, .3F * a);
        c.ring(at, axis, r, Math.max(.03F, r * .11F), 0, TWO_PI, GOLD, .75F * a);
        c.ring(at, axis, r * .97F, Math.max(.015F, r * .045F), 0, TWO_PI, WHITE, .85F * a);
        for (int k = 0; k < (minimal() ? 1 : 3); k++) {
            float f = Mth.positiveModulo(k / 3F - t * .045F, 1);
            c.ring(at, axis, r * (.12F + .82F * f), Math.max(.02F, r * .06F), 0, TWO_PI, CORE, .5F * a * sin(PI * f));
        }
        Vec3[] b = across(axis);
        c.glow(on(at, b, t * .05, r * .45), r * .6F, WHITE, .18F * a);
        if (charge <= .003F || focal <= 0) return;
        Vec3 focus = at.add(norm(axis).scale(focal));
        int n = steps(c, at, 24);
        // From the side a band narrowing to the focus, its edges soft; looked along, three cones one in another. A cone
        // from the side shows its own hard outline, however many are nested.
        float along = along(c, at, axis, focal), side0 = 1 - along;
        for (int k = 0; k < 3 && side0 > .01F; k++) {
            Vec3[] line = new Vec3[7];
            float[] wide = new float[7], lit = new float[7];
            for (int i = 0; i < 7; i++) {
                float u = i / 6F;
                line[i] = at.lerp(focus, u); wide[i] = .03F * r + r * (1 - u) * (1.15F - .32F * k); lit[i] = (.2F + .4F * u) * a * charge * side0;
            }
            c.ribbon(line, wide, k == 0 ? GOLD : k == 1 ? CORE : WHITE, lit);
        }
        for (int k = 1; k <= 3 && along > .01F; k++) {
            float side = (k == 3 ? .04F : .07F) * a * charge * along, tip = .2F * a * charge * along;
            double wide = r * k / 3.0;
            for (int i = 0; i < n; i++) c.tri(on(at, b, i / (double) n * TWO_PI, wide), on(at, b, (i + 1.0) / n * TWO_PI, wide), focus, k == 1 ? CORE : GOLD, side, side, tip);
        }
        bloom(c, focus, (.2F + .45F * charge) * Math.min(1, .4F + r), a * charge);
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
        if (!lit(c, a) || reveal <= 0 || length < .05F) return;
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
        bloom(c, from, w * 3, .8F * a * smooth(.3F, 1, (float) from.distanceTo(c.camera())));
        if (reveal >= .999F) bloom(c, to, w * 4, .9F * a);
    }
    static void shaft(Canvas c, Vec3 from, Vec3 to, float w, float a, float reveal) { shaft(c, from, to, w, a, reveal, .7F, GOLD); }

    /** A slug of light: a bright head, a tapered tail no longer than it has flown, a little sunburst turning round it. */
    static void slug(Canvas c, Vec3 at, Vec3 dir, float s, float a, float flown) {
        if (!lit(c, a)) return;
        Vec3 f = norm(dir);
        float tail = Math.min(2.6F * s, flown);
        Vec3[] pts = new Vec3[7];
        float[] w = new float[7], core = new float[7], al = new float[7];
        for (int i = 0; i <= 6; i++) { float k = i / 6F; pts[i] = at.subtract(f.scale((1 - k) * tail)); w[i] = .36F * s * k; core[i] = .13F * s * k; al[i] = a * k; }
        if (c.soft()) { for (int i = 0; i <= 6; i++) al[i] *= .85F * under(c); c.ribbon(pts, w, DEEP, al); bloom(c, at, .6F * s, a); return; }
        c.ribbon(pts, w, GOLD, al); c.ribbon(pts, core, WHITE, al);
        bloom(c, at, .62F * s, a);
        burst(c, at, f, .12F * s, .42F * s, 6, clock(c) * .5F, .85F * a, .35F, .6F, GOLD);
        c.ring(at, f, .22F * s, .05F * s, 0, TWO_PI, CORE, .6F * a);
    }

    /** Light's chips: specks thrown off a face, sinking and cooling. */
    static void motes(Canvas c, Vec3 at, Vec3 normal, int n, float age, float life, float speed, int seed) {
        if (!c.glow() || age < 0 || age > life) return;
        float k = age / life;
        if (minimal()) n /= 2;
        for (int i = 0; i < n; i++) {
            Vec3 way = new Vec3(hash(seed, i) - .5, hash(seed, i + 30) * .8, hash(seed, i + 60) - .5);
            if (normal != null) way = normal.scale(.9).add(way.scale(1.2));
            c.glow(at.add(norm(way).scale(speed * (.5F + hash(seed, i + 90)) * age)).add(0, -.004 * age * age, 0), .15F * (1 - .5F * k), mix(CORE, AMBER, k), .9F * (1 - k));
        }
    }

    static void answer(Canvas c, Vec3 at, Vec3 normal, float age, float size, int seed) {
        if (age < 0 || age > 34 || c.solid()) return;
        Vec3 n = norm(normal);
        // On the ground the light stands on it; on a face or in the air it is a whole disc.
        boolean ground = n.y > .9;
        double floor = ground ? at.y - .1 : -1e9;
        Vec3 heart = ground ? at.add(0, .3 * size, 0) : at;
        if (c.soft()) { if (under(c) > .05F) c.glow(heart, .6F * size, DEEP, .55F * under(c) * (1 - age / 34), floor); return; }
        c.glow(heart, 1.1F * size * (1 + age * .05F), WHITE, .95F * Math.max(0, 1 - age / 8) * smooth(.4F * size, 1.4F * size, (float) at.distanceTo(c.camera())), floor);
        if (age < 14) c.ring(at, n, .15F * size + age * .1F * size, .09F * size, 0, TWO_PI, GOLD, .8F * (1 - age / 14));
        if (age < 7) burst(c, at, n, .1F * size, .85F * size, 8, seed, 1 - age / 7);
        c.glow(heart, .5F * size, mix(GOLD, ROSE, age / 34), .75F * (1 - age / 34), floor);
        motes(c, at, n, 7, age, 20, .14F * size, seed);
    }

    /** A ring of light on the ground, {@code r} wide now, {@code k} of the way to its point. */
    static void focalRing(Canvas c, Vec3 at, float r, float k, float a) {
        if (!lit(c, a)) return;
        Vec3 p = at.add(0, .05, 0);
        if (c.soft()) {
            float u = under(c) * a;
            c.ring(p, r, .2F + .1F * k, DEEP, .75F * u);
            c.disc(p, UP, r, AMBER, u * Math.min(.55F, .05F + .5F * k * k), u * .06F);
        } else {
            c.ring(p, r, .1F + .1F * k, GOLD, a * (.5F + .5F * k));
            c.ring(p, r * .97F, .04F + .03F * k, WHITE, a * (.35F + .65F * k));
            c.disc(p, UP, r, CORE, a * Math.min(.85F, .06F / Math.max(.07F, (1 - k) * (1 - k))), a * .05F);
            if (k > .8F) bloom(c, p.add(0, .08, 0), .3F + 6 * (k - .8F), a * (k - .8F) * 5);
        }
        burst(c, p, UP, r + .3F + .4F * (1 - k), r + .04F, 12, -clock(c) * .02F, a * .8F * (.35F + .65F * k), .3F, .75F, GOLD);
    }

    /**
     * A column of sunlight {@code h} tall: down onto {@code at} ({@code reach}: how far it has come), or with
     * {@code up}, rising from it. A lit cylinder with rays down its sides, a white core and halos sliding with the light.
     */
    static void column(Canvas c, Vec3 at, float r, float h, float a, float reach, boolean up) {
        if (reach <= .003F || !lit(c, a)) return;
        float t = clock(c), top = up ? h * reach : h, bottom = up ? 0 : h * (1 - reach), tall = top - bottom;
        int n = steps(c, at, 28), rows = 5;
        // Still coming down, its tip is a point fading to nothing, not a sawn-off end.
        float tip = up ? 0 : 1 - smooth(.8F, 1, reach);
        if (tip > .01F) rows = 10;
        for (int j = 0; j < n; j++) {
            double a0 = j / (double) n * TWO_PI, a1 = (j + 1.0) / n * TWO_PI;
            float ray = .45F + .55F * (.5F + .5F * sin(j * 1.9F + t * .21F)) * (.5F + .5F * sin(j * .7F - t * .13F + 1));
            for (int i = 0; i < rows; i++) {
                float h0 = i / (float) rows, h1 = (i + 1) / (float) rows, r0 = r * (up ? 1 + .35F * h0 : Mth.lerp(tip, 1, .2F + .8F * smooth(0, .5F, h0))), r1 = r * (up ? 1 + .35F * h1 : Mth.lerp(tip, 1, .2F + .8F * smooth(0, .5F, h1)));
                float p0 = up ? .04F + .62F * (float) Math.pow(1 - h0, 1.3) : .18F + .5F * (float) Math.pow(1 - h0, 1.5) * Mth.lerp(tip, 1, smooth(0, .4F, h0)), p1 = up ? .04F + .62F * (float) Math.pow(1 - h1, 1.3) : .18F + .5F * (float) Math.pow(1 - h1, 1.5) * Mth.lerp(tip, 1, smooth(0, .4F, h1));
                float k = a * ray * (c.soft() ? .8F * under(c) : .6F);
                float[] col = c.soft() ? DEEP : mix(GOLD, AMBER, h0 * .8F);
                Vec3 q0 = flat(at, r0, a0, bottom + tall * h0), q1 = flat(at, r0, a1, bottom + tall * h0), q2 = flat(at, r1, a1, bottom + tall * h1), q3 = flat(at, r1, a0, bottom + tall * h1);
                c.tri(q0, q1, q2, col, k * p0, k * p0, k * p1); c.tri(q0, q2, q3, col, k * p0, k * p1, k * p1);
            }
        }
        Vec3[] middle = {at.add(0, bottom, 0), at.add(0, top, 0)};
        if (tip > .01F) {
            Vec3[] fall = {middle[0], middle[0].lerp(middle[1], .25), middle[0].lerp(middle[1], .5), middle[1]};
            float w = c.soft() ? .8F * under(c) * a : a, thin = 1 - .8F * tip;
            c.ribbon(fall, new float[] {r * 2 * thin, r * 1.6F, r * 2.2F, r * 2.2F}, c.soft() ? AMBER : GOLD, new float[] {.4F * w * (1 - tip), .4F * w, .3F * w, .15F * w});
            if (!c.soft()) c.ribbon(fall, new float[] {r * .5F * thin, r * .35F, r * .55F, r * .55F}, WHITE, new float[] {.8F * w * (1 - tip), .8F * w, .6F * w, .3F * w});
            return;
        }
        if (c.soft()) { c.ribbon(middle, r * 1.6F, AMBER, .5F * a * under(c), up ? 0 : .15F * a * under(c)); return; }
        c.ribbon(middle, r * 2.2F, GOLD, .4F * a, up ? 0 : .15F * a);
        c.ribbon(middle, r * 1.2F, CORE, .4F * a, up ? 0 : .2F * a);
        c.ribbon(middle, r * .55F, WHITE, .8F * a, up ? 0 : .3F * a);
        for (int k = 0; k < 5; k++) {
            float f = Mth.positiveModulo(k / 5F + t * .04F, 1), y = up ? bottom + tall * f : top - tall * f;
            c.ring(at.add(0, y, 0), r * (up ? 1 + .35F * f : 1) * 1.14F, r * .2F, CORE, .6F * a * sin(PI * f) * (up ? 1 - f : 1));
        }
        if (up || reach > .97F) { c.disc(at.add(0, .05, 0), UP, r * 2.2F, CORE, .6F * a, 0); dome(c, at, r * 2.4F, .7F * a * smooth(1, 3, (float) at.distanceTo(c.camera()))); }
    }

    /** A prism: a turning three-sided glass with bright edges and a band of light round its waist. */
    static void prism(Canvas c, Vec3 at, float size, float a) {
        if (size <= .01F || !lit(c, a)) return;
        float r = .42F * size, h = .5F * size, spin = clock(c) * .04F, k = c.soft() ? under(c) * a : a;
        float[] face = c.soft() ? DEEP : CORE;
        Vec3[] low = new Vec3[3], high = new Vec3[3];
        for (int i = 0; i < 3; i++) { low[i] = flat(at, r, spin + i * TWO_PI / 3, -h); high[i] = flat(at, r, spin + i * TWO_PI / 3, h); }
        for (int i = 0; i < 3; i++) {
            int j = (i + 1) % 3;
            Vec3 bottom = low[i].lerp(low[j], .5), top = high[i].lerp(high[j], .5);
            c.tri(low[i], bottom, top, face, .5F * k, .1F * k, .1F * k); c.tri(low[i], top, high[i], face, .5F * k, .1F * k, .5F * k);
            c.tri(bottom, low[j], high[j], face, .1F * k, .5F * k, .5F * k); c.tri(bottom, high[j], top, face, .1F * k, .5F * k, .1F * k);
            c.ribbon(new Vec3[] {low[i], high[i]}, .1F * size, c.soft() ? AMBER : WHITE, .8F * k, .8F * k);
        }
        c.tri(high[0], high[1], high[2], c.soft() ? DEEP : GOLD, .25F * k, .25F * k, .25F * k);
        c.tri(low[0], low[1], low[2], c.soft() ? DEEP : GOLD, .25F * k, .25F * k, .25F * k);
        if (c.glow()) c.ring(at, r * 1.35F, .06F * size, GOLD, .5F * a);
        bloom(c, at, .55F * size, .5F * a);
    }

    /** The way to the sun from here: over the eastern edge at dawn, overhead at noon. */
    static Vec3 sun(Canvas c) { float a = c.level.getSunAngle(c.partial); return new Vec3(-sin(a), Math.max(.15, cos(a)), 0).normalize(); }

    /** Sunlight being drunk: motes drifting down out of the sun into a point, along a soft shaft. */
    static void drink(Canvas c, Vec3 into, float a, int n, int seed) {
        if (!c.glow() || a <= .004F) return;
        Vec3 d = sun(c);
        float t = clock(c);
        c.ribbon(new Vec3[] {into.add(d.scale(9)), into}, 1.1F, CORE, 0, .14F * a);
        for (int i = 0; i < (minimal() ? n / 3 : n); i++) {
            float k = Mth.positiveModulo(t / 30 + hash(seed, i), 1), f = a * sin(PI * k);
            Vec3 p = into.add(d.scale(6 * (1 - k))).add(new Vec3(hash(seed, i + 40) - .5, hash(seed, i + 80) - .5, hash(seed, i + 120) - .5).scale(1.6 * (1 - k)));
            c.glow(p, .12F, GOLD, f); c.glow(p, .05F, WHITE, f);
        }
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
            c.ribbon(path, big, AMBER, soft);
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
}
