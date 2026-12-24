package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What everything of Space-Time's is drawn with ({@link SecondArt}, {@link TimeArt}), so it reads as one power:
 * <ul>
 *   <li><b>Gold</b> is time that is running, and yours. <b>Violet</b> is time that has stopped. <b>Steel</b> is Hiro's sword. There are
 *   no other colours.</li>
 *   <li>A clock's shapes only: marks, hands, and arcs that draw themselves round. No panes, no bolts, no drifting dust.</li>
 *   <li>Every line has a dark one under it ({@link #BRONZE}, {@link #DUSK}), stronger by day, or the light washes out against a sky.</li>
 *   <li>One exact movement, stopped dead: things snap to where they are going and stay there.</li>
 * </ul>
 */
final class TimeShapes {
    static final float[] GOLD = rgb(0xFFC04D), AMBER = rgb(0xE08A24), BRONZE = rgb(0x5A340A), PALE = rgb(0xFFF0D0);
    static final float[] VIOLET = rgb(0x9A7CFF), DEEP = rgb(0x5B3FD1), DUSK = rgb(0x24185C), ICE = rgb(0xD2CAFF);
    static final float[] STEEL = rgb(0xBFCBD8), EDGE = rgb(0xF1F8FF);
    /** Ten past ten, as every clock in a shop window is: hour and minute as turns of the dial. */
    static final float HOUR = 10 / 12F + 1 / 72F, MINUTE = 10 / 60F;

    private TimeShapes() {}

    /** How much stronger the dark under a line is drawn here: more by day. */
    static float day(Canvas c) { return 1 + .9F * smooth(.35F, .8F, c.daylight); }
    static boolean minimal() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.options.particles().get() == ParticleStatus.MINIMAL;
    }
    static float out(float k) { k = clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    static float in(float k) { k = clamp(k, 0, 1); return k * k; }
    static float unit(float k) { return clamp(k, 0, 1); }
    /** 0 right at the camera, 1 from {@code far} blocks: what happens in your own face must not fill it. */
    static float clear(Canvas c, Vec3 at, float near, float far) {
        return clamp(((float) Math.sqrt(at.distanceToSqr(c.camera())) - near) / (far - near), 0, 1);
    }
    static Vec3 norm(Vec3 v, Vec3 or) { return v.lengthSqr() < 1e-8 ? or : v.normalize(); }
    static Vec3 side(Vec3 axis) { return norm(axis.cross(UP), new Vec3(1, 0, 0)); }
    /** Level, toward the camera. */
    static Vec3 toward(Canvas c, Vec3 from) { return norm(c.camera().subtract(from).multiply(1, 0, 1), new Vec3(0, 0, 1)); }

    // ---- Clocks

    /** A clock across {@code axis}: a rim, twelve marks (every third longer) and two hands. {@code hot}: gold, or violet. */
    static void face(Canvas c, Vec3 at, Vec3 axis, float r, float hour, float minute, boolean hot, float alpha) {
        if (alpha <= .004F || r <= .02F || c.solid()) return;
        float k = Math.min(1, r / 1.5F) * .6F + .4F, h = -hour * TWO_PI, m = -minute * TWO_PI, day = day(c);
        float[] body = hot ? GOLD : VIOLET, bright = hot ? PALE : ICE, halo = hot ? AMBER : DEEP, dark = hot ? BRONZE : DUSK;
        if (c.soft()) {
            c.ring(at, axis, r, .12F * k, 0, TWO_PI, dark, unit(.4F * alpha * day));
            c.ring(at, axis, r * .86F, .05F * k, 0, TWO_PI, dark, unit(.26F * alpha * day));
            c.spoke(at, axis, h, 0, r * .5F, .11F * k, dark, unit(.4F * alpha * day));
            c.spoke(at, axis, m, 0, r * .78F, .09F * k, dark, unit(.4F * alpha * day));
            if (day > 1.4F) for (int i = 0; i < 12; i += minimal() ? 3 : 1) c.spoke(at, axis, i * TWO_PI / 12, r * .66F, r * .85F, .06F * k, dark, .5F * alpha);
            return;
        }
        c.ring(at, axis, r, .2F * k, 0, TWO_PI, halo, .3F * alpha);
        c.ring(at, axis, r, .055F * k, 0, TWO_PI, body, .85F * alpha);
        c.ring(at, axis, r, .018F * k, 0, TWO_PI, bright, .75F * alpha);
        c.ring(at, axis, r * .86F, .03F * k, 0, TWO_PI, body, .5F * alpha);
        for (int i = 0; i < 12; i++) {
            boolean big = i % 3 == 0;
            if (!big && minimal()) continue;
            c.spoke(at, axis, i * TWO_PI / 12, r * (big ? .66F : .74F), r * .84F, (big ? .05F : .03F) * k, big ? bright : body, .9F * alpha);
        }
        hand(c, at, axis, h, r * .5F, .07F * k, body, bright, alpha);
        hand(c, at, axis, m, r * .78F, .05F * k, body, bright, alpha);
    }
    private static void hand(Canvas c, Vec3 at, Vec3 axis, float angle, float long_, float w, float[] body, float[] bright, float alpha) {
        c.spoke(at, axis, angle, 0, long_, w, body, .9F * alpha);
        c.spoke(at, axis, angle, 0, long_, w * .33F, bright, alpha);
    }

    /** What a touch answers with: a clock's twelve marks flung out from the spot, once, and gone. */
    static void tick(Canvas c, Vec3 at, Vec3 axis, float age, boolean hot, float size, float alpha) {
        if (c.solid() || age < 0 || age > 12 || alpha <= .01F) return;
        float k = out(age / 8), a = (1 - smooth(3, 12, age)) * alpha, r = (.14F + .62F * k) * size;
        if (c.glow() && age < 5) c.glow(at, .5F * size, hot ? PALE : ICE, .8F * alpha * (1 - age / 5));
        for (int i = 0; i < 12; i++) {
            float len = (i % 3 == 0 ? .19F : .1F) * size;
            if (c.soft()) c.spoke(at, axis, i * TWO_PI / 12, r - .01F, r + len + .01F, .075F * size, hot ? BRONZE : DUSK, unit(.5F * a * day(c)));
            else {
                c.spoke(at, axis, i * TWO_PI / 12, r, r + len, .07F * size, hot ? AMBER : DEEP, .45F * a);
                c.spoke(at, axis, i * TWO_PI / 12, r, r + len, .032F * size, i % 3 == 0 ? (hot ? PALE : ICE) : hot ? GOLD : VIOLET, a);
            }
        }
    }

    /** An arc drawn round {@code axis} from twelve o'clock, {@code share} of the way round clockwise. */
    static void arc(Canvas c, Vec3 at, Vec3 axis, float r, float w, float share, boolean hot, float alpha) {
        if (c.solid() || share <= .003F || alpha <= .01F) return;
        float sweep = TWO_PI * Math.min(1, share);
        if (c.soft()) { c.ring(at, axis, r, w * 1.5F, 0, sweep, hot ? BRONZE : DUSK, unit(.5F * alpha * day(c))); return; }
        c.ring(at, axis, r, w, 0, sweep, hot ? AMBER : DEEP, .6F * alpha);
        c.ring(at, axis, r, w * .5F, 0, sweep, hot ? GOLD : VIOLET, .85F * alpha);
        c.ring(at, axis, r, w * .2F, 0, sweep, hot ? PALE : ICE, alpha);
    }

    /** Twelve marks standing out round {@code axis} from {@code r}, every third longer; {@code turn} in turns. A clock with no rim. */
    static void marks(Canvas c, Vec3 at, Vec3 axis, float r, float len, float w, float turn, boolean hot, float alpha) {
        if (c.solid() || alpha <= .01F || r <= .01F) return;
        for (int i = 0; i < 12; i++) {
            boolean big = i % 3 == 0;
            if (!big && minimal()) continue;
            float g = (i / 12F - turn) * TWO_PI, l = big ? len * 1.6F : len;
            if (c.soft()) c.spoke(at, axis, g, r - w * .3F, r + l + w * .3F, w * 2.1F, hot ? BRONZE : DUSK, unit(.45F * alpha * day(c)));
            else {
                c.spoke(at, axis, g, r, r + l, w * 1.9F, hot ? AMBER : DEEP, .4F * alpha);
                c.spoke(at, axis, g, r, r + l, w * .8F, big ? (hot ? PALE : ICE) : hot ? GOLD : VIOLET, .95F * alpha);
            }
        }
    }

    /** A plain ring, its dark under it. */
    static void loop(Canvas c, Vec3 at, Vec3 axis, float r, float w, boolean hot, float alpha) {
        if (c.solid() || alpha <= .01F || r <= .01F) return;
        if (c.soft()) { c.ring(at, axis, r, w * 1.9F, 0, TWO_PI, hot ? BRONZE : DUSK, unit(.42F * alpha * day(c))); return; }
        c.ring(at, axis, r, w * 1.6F, 0, TWO_PI, hot ? AMBER : DEEP, .4F * alpha);
        c.ring(at, axis, r, w * .7F, 0, TWO_PI, hot ? GOLD : VIOLET, .85F * alpha);
        c.ring(at, axis, r, w * .22F, 0, TWO_PI, hot ? PALE : ICE, .9F * alpha);
    }

    /** A line of folded space. */
    static void seam(Canvas c, Vec3 a, Vec3 b, float w, boolean hot, float alpha) {
        if (alpha <= .004F || c.solid()) return;
        if (c.soft()) { float d = unit(.45F * alpha * day(c)); c.line(a, b, w * 2, hot ? BRONZE : DUSK, d, d); return; }
        c.line(a, b, w * 3.4F, hot ? AMBER : DEEP, .35F * alpha, .35F * alpha);
        c.line(a, b, w, hot ? GOLD : VIOLET, .85F * alpha, .85F * alpha);
        c.line(a, b, w * .35F, hot ? PALE : ICE, alpha, alpha);
    }

    /**
     * The hole somebody went through: it pinches shut where they were (violet), the way they went is wound in after them
     * ({@link #track}, gold), and a clock opens under where they are, its hands still moving. Sixteen ticks. {@code size}: 1 for a body.
     */
    static void hole(Canvas c, Vec3 from, Vec3 to, float age, float size, float alpha) {
        if (c.solid() || age < 0 || age > 16) return;
        Vec3 a = from.add(0, size, 0), b = to.add(0, size, 0), way = norm(b.subtract(a), UP);
        float near = clear(c, b, .5F, 2.5F) * alpha;
        if (age < 9) {
            float r = .85F * size * (1 - out(age / 8)), f = alpha * clear(c, a, .3F, 1.8F);
            c.ring(a, way, r, .09F * size, 0, TWO_PI, c.soft() ? DUSK : VIOLET, (c.soft() ? .65F : .9F) * f);
            if (c.soft()) c.disc(a, way, r * .95F, DUSK, .75F * f, .2F * f);
            else {
                c.ring(a, way, r, .22F * size, 0, TWO_PI, DEEP, .35F * f);
                c.ring(a, way, r * .62F, .045F * size, 0, TWO_PI, ICE, .7F * f);
                if (age > 5) c.glow(a, .42F * size * (1 - (age - 5) / 4), ICE, .8F * f);
            }
        }
        track(c, from.add(0, .06, 0), to.add(0, .06, 0), age, size, alpha);
        if (age < 13) {
            float r = (.25F + .75F * out(age / 6)) * size;
            face(c, to.add(0, .05, 0), UP, r, HOUR + age * .03F, MINUTE + age * .09F, true, alpha * (1 - smooth(6, 13, age)));
            if (age < 7) {
                c.ring(b, way, r, .08F * size, 0, TWO_PI, c.soft() ? BRONZE : GOLD, .9F * near * (1 - age / 7));
                if (c.glow()) c.glow(b, .9F * size, PALE, .5F * near * (1 - age / 7));
            }
        }
    }

    /**
     * The way somebody went without going: the minute track off the edge of a clock, pulled out straight along the ground from
     * where they were to where they are, and wound back in round the clock at their feet, faster and faster. Nine ticks.
     */
    private static void track(Canvas c, Vec3 from, Vec3 to, float age, float size, float alpha) {
        if (age > 9 || c.solid()) return;
        double far = from.distanceTo(to);
        if (far < 1) return;
        Vec3 way = to.subtract(from).scale(1 / far), over = side(way);
        float gone = in(age / 9), wide = .24F * size, f = alpha * (1 - smooth(6, 9, age)) * smooth(-1, .6F, age), dark = unit(.5F * f * day(c));
        // Its marks bunch up as it is wound: the track gets shorter, and there is as much of it as ever.
        Vec3 tail = from.lerp(to, gone);
        double left = far * (1 - gone);
        for (int e = -1; e <= 1; e += 2) {
            Vec3 l = over.scale(e * wide);
            if (c.soft()) c.line(tail.add(l), to.add(l), .09F, BRONZE, dark, dark);
            else { c.line(tail.add(l), to.add(l), .11F, AMBER, .1F * f, .45F * f); c.line(tail.add(l), to.add(l), .034F, GOLD, .5F * f, f); }
        }
        int n = Math.clamp((int) Math.round(far / .5), 4, minimal() ? 24 : 72);
        for (int i = 0; i <= n; i++) {
            boolean big = i % 5 == 0;
            float u = i / (float) n, k = f * (.45F + .55F * u) * clear(c, tail.lerp(to, u), .4F, 1.6F);
            Vec3 at = tail.add(way.scale(left * u)), l = over.scale(big ? wide * 1.7F : wide);
            if (c.soft()) c.line(at.subtract(l), at.add(l), big ? .1F : .07F, BRONZE, dark * k, dark * k);
            else { c.line(at.subtract(l), at.add(l), big ? .055F : .032F, big ? PALE : GOLD, k, k); }
        }
        if (c.glow()) c.glow(tail.add(0, .1, 0), .45F * size, PALE, .6F * f * clear(c, tail, .5F, 2.5F), tail.y - .05);
    }

    /**
     * The edge of a clock lying along {@code road}, minute by minute: two rails and the marks between them, every fifth a long one.
     * {@code lit}: how bright at each point; {@code first}: how many minutes came before, so its long ones stay where they are.
     */
    static void rails(Canvas c, Vec3[] road, float[] lit, boolean hot, int first) {
        int n = road.length;
        if (n < 2 || c.solid()) return;
        float day = day(c);
        float[] col = hot ? GOLD : VIOLET, bright = hot ? PALE : ICE, halo = hot ? AMBER : DEEP, dark = hot ? BRONZE : DUSK;
        Vec3[] over = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 way = road[Math.min(n - 1, i + 1)].subtract(road[Math.max(0, i - 1)]).multiply(1, 0, 1);
            over[i] = way.lengthSqr() < 1e-4 ? i > 0 ? over[i - 1] : new Vec3(.24, 0, 0) : side(way.normalize()).scale(.24);
        }
        float[] under = new float[n], wide = new float[n], core = new float[n];
        for (int i = 0; i < n; i++) { under[i] = c.soft() ? unit(.5F * lit[i] * day) : .4F * lit[i]; wide[i] = c.soft() ? .09F : .12F; core[i] = .035F; }
        for (int e = -1; e <= 1; e += 2) {
            Vec3[] rail = new Vec3[n];
            for (int i = 0; i < n; i++) rail[i] = road[i].add(over[i].scale(e));
            c.ribbon(rail, wide, c.soft() ? dark : halo, under);
            if (c.glow()) c.ribbon(rail, core, col, lit);
        }
        int each = 3;
        for (int i = 0; i < n - 1; i++) for (int k = 0; k < each; k++) {
            float u = k / (float) each, f = lerp(u, lit[i], lit[i + 1]);
            boolean big = ((first + i) * each + k) % 5 == 0;
            if (f <= .01F || !big && minimal()) continue;
            Vec3 at = road[i].lerp(road[i + 1], u), l = over[i].lerp(over[i + 1], u).scale(big ? 1.7 : 1);
            if (c.soft()) c.line(at.subtract(l), at.add(l), big ? .1F : .07F, dark, unit(.5F * f * day), unit(.5F * f * day));
            else c.line(at.subtract(l), at.add(l), big ? .055F : .032F, big ? bright : col, f, f);
        }
    }

    // ---- Seconds

    /** One second: a small baton of solid gold, as marks the hours on a good watch, standing out along {@code out}. {@code k}: how much of it is there. */
    static void bar(Canvas c, Vec3 at, Vec3 out, float k, boolean big, float size, boolean bright) {
        bar(c, at, out, k, big, size, bright, mix(GOLD, PALE, bright ? .75F : .2F));
    }
    /** As above, solid in a colour of its own: a second that is slowing down. */
    static void bar(Canvas c, Vec3 at, Vec3 out, float k, boolean big, float size, boolean bright, float[] col) {
        if (k <= .02F) return;
        float len = (big ? .125F : .085F) * (.45F + .55F * k) * size, half = (big ? .026F : .02F) * size;
        if (c.solid()) { baton(c, at, out, len, half, col); return; }
        // By day a dark breath behind it, so gold still shows against grass and sky; then its own light.
        if (c.soft()) { c.glow(at, len * 1.7F, BRONZE, unit(.34F * k * (day(c) - 1))); return; }
        c.glow(at, len * 2.1F, AMBER, .42F * k);
        c.glow(at, len * 1.1F, bright ? PALE : GOLD, .5F * k);
    }

    /** An hour nobody has filled: the same baton, thin and dark. You can count what isn't there. */
    static void empty(Canvas c, Vec3 at, Vec3 out, float size, float[] col) { if (c.solid()) baton(c, at, out, .055F * size, .0085F * size, col); }

    private static final float[] SHADE = new float[3];
    /** Four long faces and a bevelled end each way, lit from over the camera's shoulder: it is its own light, so night leaves it be. */
    private static void baton(Canvas c, Vec3 at, Vec3 out, float len, float half, float[] col) {
        Vec3 u = side(out), v = norm(out.cross(u), UP), see = norm(c.camera().subtract(at), UP).add(UP.scale(.5)).normalize();
        Vec3 a = out.scale(-len + half), b = out.scale(len - half);
        for (int i = 0; i < 4; i++) {
            float g0 = i * HALF_PI + QUARTER, g1 = g0 + HALF_PI;
            Vec3 r0 = u.scale(cos(g0) * half * 1.414F).add(v.scale(sin(g0) * half * 1.414F)), r1 = u.scale(cos(g1) * half * 1.414F).add(v.scale(sin(g1) * half * 1.414F));
            Vec3 n = r0.add(r1).normalize();
            float[] face = shade(col, n, see);
            quad(c, at.add(a).add(r0), at.add(b).add(r0), at.add(b).add(r1), at.add(a).add(r1), face, 1, 1, 1, 1);
            for (int e = -1; e <= 1; e += 2) {
                Vec3 from = at.add(e < 0 ? a : b), tip = at.add(out.scale(e * len));
                face = shade(col, n.add(out.scale(e)).normalize(), see);
                quad(c, from.add(r0), tip.add(r0.scale(.45)), tip.add(r1.scale(.45)), from.add(r1), face, 1, 1, 1, 1);
                c.tri(tip, tip.add(r0.scale(.45)), tip.add(r1.scale(.45)), shade(col, out.scale(e), see), 1, 1, 1);
            }
        }
    }
    private static final float QUARTER = HALF_PI / 2;
    private static float[] shade(float[] col, Vec3 n, Vec3 see) {
        float k = .5F + .62F * (float) Math.max(0, n.dot(see));
        for (int i = 0; i < 3; i++) SHADE[i] = Math.min(1, col[i] * k);
        return SHADE;
    }

    /** A second on its way from {@code a} to {@code b}: thrown up a little and over, end over end, trailing the way it came. */
    static void second(Canvas c, Vec3 a, Vec3 b, float age, float ticks, int seed) {
        if (age < 0 || age > ticks) return;
        double far = a.distanceTo(b);
        Vec3 bend = a.lerp(b, .45).add(side(norm(b.subtract(a), UP)).scale((hash(seed, 3) - .5) * .8)).add(0, .4 + .15 * far, 0);
        float k = age / ticks, x = k * k * (1.6F - .6F * k);
        Vec3 at = bow(a, bend, b, x), way = norm(bow(a, bend, b, Math.min(1, x + .03F)).subtract(bow(a, bend, b, Math.max(0, x - .03F))), UP);
        if (c.solid()) {
            Vec3 up = way.cross(side(way)), out = way.scale(cos(age * 1.9F)).add(up.scale(sin(age * 1.9F)));
            bar(c, at, out, 1, true, 1, true);
            return;
        }
        int n = 11;
        Vec3[] pts = new Vec3[n];
        float[] w = new float[n], thin = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F);
            pts[i] = bow(a, bend, b, Math.max(0, x - .34F * (1 - u)));
            w[i] = .08F * u + .004F; thin[i] = w[i] * .4F; al[i] = .85F * (float) Math.pow(u, 1.4);
        }
        c.ribbon(pts, w, c.soft() ? BRONZE : AMBER, al);
        if (c.glow()) { c.ribbon(pts, thin, PALE, al); c.glow(at, .3F, GOLD, .7F); }
    }
    private static Vec3 bow(Vec3 a, Vec3 m, Vec3 b, double k) { return a.lerp(m, k).lerp(m.lerp(b, k), k); }

    // ---- Things that have stopped

    /**
     * Somebody whose second is somebody else's: a stopped clock at their feet, and round their chest an arc of what is left of it.
     * {@code left}: 1 the moment it was taken, 0 when it is up; below 0 there is no telling.
     */
    static void cage(Canvas c, Vec3 feet, float tall, float wide, float age, float left, float alpha) {
        if (c.solid() || alpha <= .01F) return;
        float r = Math.max(.62F, wide * .85F + .25F), grown = .7F + .3F * out(age / 4);
        face(c, feet.add(0, .05, 0), UP, r * grown, HOUR, MINUTE, false, alpha);
        Vec3 chest = feet.add(0, tall * .56, 0);
        if (left >= 0) arc(c, chest, UP, wide * .62F + .22F, .075F, left, false, alpha);
        else for (int i = 0; i < 4; i++) {
            float at = i * HALF_PI;
            if (c.soft()) c.ring(chest, wide * .62F + .22F, .02F, DUSK, 0);
            c.ring(chest, UP, wide * .62F + .22F, c.soft() ? .1F : .06F, at - .3F, at + .3F, c.soft() ? DUSK : VIOLET, (c.soft() ? .45F : .7F) * alpha);
        }
    }

    /** What a stopped speck shines: by day, against a bright sky, pale would only be white. */
    static float[] speck(Canvas c) { return mix(ICE, DEEP, .8F * smooth(.35F, .8F, c.daylight)); }

    /** Specks caught where they were. They hang there; in slowed time ({@code fall}) they sink like sand. */
    static void motes(Canvas c, Vec3 at, float r, float tall, int n, int seed, float fall, float time, boolean hot, float alpha) {
        if (!c.glow() || alpha <= .01F) return;
        if (minimal()) n /= 3;
        float[] col = hot ? GOLD : speck(c);
        for (int i = 0; i < n; i++) {
            float g = hash(seed, i) * TWO_PI, far = r * sqrt(hash(seed, i + 300)), y = hash(seed, i + 600) * tall;
            if (fall != 0) y = ((y - fall * time) % tall + tall) % tall;
            c.glow(at.add(cos(g) * far, .1 + y, sin(g) * far), .045F + .05F * hash(seed, i + 900), col, alpha * (.4F + .6F * hash(seed, i + 1200)));
        }
    }

    /** The marks of a clock that has just let go, thrown off its rim, turning over and falling. */
    static void letGo(Canvas c, Vec3 at, float r, float age, boolean hot, int seed, float alpha) {
        float a = alpha * (1 - smooth(6, 20, age));
        if (age < 0 || a <= .01F) return;
        for (int i = 0; i < 12; i++) {
            float g = i * TWO_PI / 12;
            Vec3 out = new Vec3(cos(g), .35 + .3 * hash(seed, i), sin(g));
            Vec3 p = at.add(cos(g) * r, .06, sin(g) * r).add(out.scale(age * .17)).add(0, -.012 * age * age, 0);
            float turn = age * (.35F + .3F * hash(seed, i + 20));
            Vec3 along = new Vec3(cos(g) * cos(turn), sin(turn), sin(g) * cos(turn)).scale(i % 3 == 0 ? .16 : .1);
            if (c.solid()) continue;
            seam(c, p.subtract(along), p.add(along), i % 3 == 0 ? .045F : .032F, hot, a);
        }
    }

    /** Across somebody, once, and it is done: what a cut looks like from the wrong end. */
    static void slash(Canvas c, Vec3 at, Vec3 dir, float age, float size, float alpha) {
        if (c.solid() || age < 0 || age > 10) return;
        float len = .95F * size * out((age + 1.5F) / 4), a = alpha * Math.max(0, 1 - age / 8);
        Vec3 p = at.subtract(dir.scale(len)), q = at.add(dir.scale(len));
        Vec3[] pts = {p, p.lerp(q, .25), at, p.lerp(q, .75), q};
        float w = size * (.4F + a);
        float[] wide = {.01F * w, .1F * w, .15F * w, .1F * w, .01F * w}, thin = {.004F * w, .05F * w, .075F * w, .05F * w, .004F * w}, al = {a, a, a, a, a};
        float[] under = {.6F * a, .6F * a, .6F * a, .6F * a, .6F * a};
        c.ribbon(pts, wide, c.soft() ? DUSK : VIOLET, under);
        c.ribbon(pts, thin, EDGE, al);
        if (c.glow() && age < 5) c.glow(at, .8F * size, EDGE, .6F * alpha * (1 - age / 5));
    }

    static void quad(Canvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, float[] col, float aa, float ab, float ad, float ae) {
        c.tri(a, b, d, col, aa, ab, ad);
        c.tri(a, d, e, col, aa, ad, ae);
    }
}
