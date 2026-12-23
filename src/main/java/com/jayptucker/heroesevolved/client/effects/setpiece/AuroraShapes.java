package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Aurora's own shapes. Everything she draws is one of three things. <b>Curtains</b>: sheets of real aurora, each with
 * others hanging behind it, a pink edge under a bright green hem, rays that ripple along their length and stand to
 * heights of their own, violet and red where the air is thin. <b>Iron</b>: polished, dark, the curtains showing in its
 * face, always lying the way the field runs. <b>The field on the ground</b> ({@link #mark}): a patch of night with an oval
 * of aurora round it, whose rays reach in as something is about to land there. No thin lines, no needles, ever.
 *
 * <p>{@link #sheet} is the one primitive: a grid of points hung with {@link Radiance#veil}. {@link #curtain} hangs one
 * between two lines, {@link #streamer} runs one along a path, {@link #oval} stands one in a ring, {@link #corona} stacks
 * four into a dome and {@link #hoop} turns one across a path. If the light shader never loads, a plain-coloured sheet
 * stands in.</p>
 */
final class AuroraShapes {
    static final float[] GREEN = {.2F, 1, .46F}, TEAL = {.12F, .78F, .72F}, VIOLET = {.6F, .36F, 1}, RED = {1, .2F, .26F},
            SEAM = {.60F, 1, .84F}, STEEL = {.55F, .6F, .66F}, IRON = {.66F, .67F, .7F}, CAST = {.26F, 1, .60F}, DULL = {.38F, .39F, .41F};
    private static final float[] DEEP_GREEN = {.02F, .42F, .3F}, DEEP_VIOLET = {.24F, .1F, .52F}, DEEP_RED = {.45F, .02F, .08F};

    private AuroraShapes() {}

    // =====================================================================================================
    // Small sums
    // =====================================================================================================

    static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    /** The clock every shimmer runs on: the world's, held back with a piece in stopped time. */
    static float clock(Canvas c) { return c.tick() % 24000 + c.tickPartial(); }
    static float unit(float v) { return Math.clamp(v, 0, 1); }
    static float easeOut(float k) { k = unit(k); return 1 - (1 - k) * (1 - k) * (1 - k); }
    static float easeIn(float k) { k = unit(k); return k * k; }
    static float wrap(float a) { return Mth.wrapDegrees(a * RAD_TO_DEG) * DEG_TO_RAD; }
    static float turn(float a, float b, float k) { return a + wrap(b - a) * k; }
    static Vec3 flat(Vec3 at, double r, double a, double y) { return new Vec3(at.x + Math.cos(a) * r, at.y + y, at.z + Math.sin(a) * r); }
    static Vec3 norm(Vec3 v) { return v.lengthSqr() < 1e-8 ? UP : v.normalize(); }
    static Vec3[] across(Vec3 axis) {
        Vec3 n = norm(axis), u = (Math.abs(n.y) > .93 ? new Vec3(1, 0, 0) : UP).cross(n).normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }
    static Vec3 on(Vec3 at, Vec3[] b, double angle, double r) { return at.add(b[0].scale(Math.cos(angle) * r)).add(b[1].scale(Math.sin(angle) * r)); }
    static Vec3[] line(Vec3 a, Vec3 b, int n) {
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) p[i] = a.lerp(b, i / (double) n);
        return p;
    }
    /** Fewer columns far off or on Minimal particles. */
    static int steps(Canvas c, Vec3 at, int n) {
        double d = at.distanceTo(c.camera());
        return Math.max(6, (int) (n * (minimal() ? .55 : 1) * (d > 90 ? .4 : d > 45 ? .65 : 1)));
    }

    /** The visible hand: read off the body as drawn, or low at the side of your own view. */
    static Vec3 hand(Canvas c, LivingEntity body, boolean main) {
        if (!ConjureArt.self(body)) {
            BodyTrace.Limbs l = BodyTrace.of(body);
            if (l != null) return l.hand[(body.getMainArm() == HumanoidArm.RIGHT) == main ? 0 : 1];
        }
        return ConjureArt.hand(c, body, main);
    }

    // =====================================================================================================
    // Aurora
    // =====================================================================================================

    interface Boost { float at(Vec3 p, float h); }
    interface Reach { float at(float k); }

    /** How a sheet behaves. Each setter returns itself, so a call site reads as a sentence. */
    static final class Look {
        float alpha = 1, red, seed, rayMin = .3F, rise = 1, rayScale = 1, sharp, reveal = -1, flow, bands = 3, lift, liftBands = 2, hue = 1, foot;
        int rows = 7, open, lap;
        boolean fadeTail;
        Boost boost;
        Look alpha(float v) { alpha = v; return this; }
        Look red(float v) { red = v; return this; }
        Look seed(float v) { seed = v; return this; }
        Look rayMin(float v) { rayMin = v; return this; }
        /** How high it has climbed, 0 to 1. */
        Look rise(float v) { rise = v; return this; }
        Look rays(float scale, float power) { rayScale = scale; sharp = power; return this; }
        /** How much of it has reached out along its columns, 0 to 1. */
        Look reveal(float v) { reveal = v; return this; }
        /** Bands of light running along it. */
        Look flow(float speed, float count) { flow = speed; bands = count; return this; }
        /** Waves of light running up it (down, when negative). */
        Look lift(float speed) { lift = speed; return this; }
        /** Soften its hem over this much of its height, for one hanging in the open rather than on a line. */
        Look foot(float v) { foot = v; return this; }
        Look hue(float v) { hue = v; return this; }
        Look rows(int v) { rows = v; return this; }
        /** Soften its two ends over this many columns. */
        Look open(int v) { open = v; return this; }
        /** A ring's columns run past where they began by this many, one end fading in as the other goes: no seam. */
        Look lap(int v) { lap = v; return this; }
        Look tail() { fadeTail = true; return this; }
        Look boost(Boost v) { boost = v; return this; }
        Look boost(float v) { boost = v <= 0 ? null : (p, h) -> v * (1 - h); return this; }
    }
    static Look look() { return new Look(); }

    static float[] colour(float h, float red) {
        float[] base = h < .35F ? mix(GREEN, TEAL, h / .35F) : mix(TEAL, VIOLET, unit((h - .35F) / .65F));
        return red > 0 ? mix(base, RED, unit(red * (.35F + .9F * h))) : base;
    }
    /** How bright a curtain is up its height: a sharp bright hem, fading to nothing at the top, as real aurora does. */
    private static float profile(float h) { return h < .07F ? .75F + .25F * (h / .07F) : (float) Math.pow((1 - h) / .93F, 1.4); }

    /** One aurora sheet. {@code cols[j]} runs from the hem (0, the bright lower edge) to the top. */
    static void sheet(Canvas c, Vec3[][] cols, float t, Look o) {
        if (c.solid() || cols.length < 2 || o.alpha <= .005F || o.rise <= 0) return;
        if (Radiance.weaves()) { if (c.soft()) woven(c, cols, t, o); return; }
        // By day the light alone is lost against the sky: a deeper body goes under it.
        float body = 1;
        if (c.soft()) { body = .55F * unit((c.daylight - .3F) / .7F); if (body < .04F) return; }
        int n = cols.length, rows = cols[0].length - 1;
        float[] ray = new float[n], end = new float[n];
        for (int j = 0; j < n; j++) {
            float s = j * o.rayScale + o.seed * 13.1F;
            float k = sin(s * .93F + t * .06F) * sin(s * .41F - t * .033F + o.seed) * .5F + .5F;
            if (o.sharp > 0) k = (float) Math.pow(k, o.sharp) * (.65F + .35F * sin(s * 2.7F + t * .11F + o.seed));
            float r = o.rayMin + (1 - o.rayMin) * k, e = 1;
            // Its ends fade whatever lights it, or a bright strip ends in a hard cut.
            if (o.reveal >= 0) e *= unit((o.reveal * (n + 6) - j) / 6);
            if (o.open > 0) e *= unit(Math.min(j, n - 1 - j) / (float) o.open);
            if (o.fadeTail) e *= (1 - j / (float) (n - 1)) * smooth(0, .16F * n, j);
            if (o.flow != 0) { float w = Math.max(0, cos((j / (float) (n - 1) * o.bands - t * o.flow) * TWO_PI)); r *= .4F + .6F * w * w; }
            ray[j] = r * e; end[j] = e;
        }
        float[] light = new float[rows + 1];
        float[][] tint = new float[rows + 1][];
        for (int i = 0; i <= rows; i++) {
            float h = i / (float) rows;
            light[i] = profile(h) * (o.lift == 0 ? 1 : .55F + .45F * cos((h * o.liftBands - t * o.lift) * TWO_PI));
            float at = Math.min(1, h * o.hue);
            tint[i] = c.soft() ? mix(mix(DEEP_GREEN, DEEP_VIOLET, at), DEEP_RED, o.red) : colour(at, o.red);
        }
        float[][] a = new float[n][rows + 1], g = new float[n][rows + 1];
        for (int j = 0; j < n; j++) for (int i = 0; i <= rows; i++) {
            float h = i / (float) rows, climbed = unit((o.rise * 1.2F - h) * 5);
            float lit = o.boost == null || climbed <= 0 ? 0 : o.boost.at(cols[j][i], h);
            // Nothing hangs right in front of the eye.
            float near = (float) cols[j][i].distanceToSqr(c.cx, c.cy, c.cz);
            near = near > 1.7F ? 1 : smooth(.06F, 1.7F, near);
            a[j][i] = o.alpha * body * near * climbed * (o.foot <= 0 ? 1 : smooth(0, o.foot, h)) * (light[i] * ray[j] + end[j] * lit * (.35F + .65F * profile(h)));
            g[j][i] = lit;
        }
        for (int j = 0; j + 1 < n; j++) for (int i = 0; i < rows; i++) {
            if (a[j][i] + a[j + 1][i] + a[j][i + 1] + a[j + 1][i + 1] < .012F) continue;
            vertex(c, cols[j][i], tint[i], a[j][i], g[j][i]); vertex(c, cols[j + 1][i], tint[i], a[j + 1][i], g[j + 1][i]);
            vertex(c, cols[j + 1][i + 1], tint[i + 1], a[j + 1][i + 1], g[j + 1][i + 1]);
            vertex(c, cols[j][i], tint[i], a[j][i], g[j][i]); vertex(c, cols[j + 1][i + 1], tint[i + 1], a[j + 1][i + 1], g[j + 1][i + 1]);
            vertex(c, cols[j][i + 1], tint[i + 1], a[j][i + 1], g[j][i + 1]);
        }
    }
    /** The same sheet drawn by {@link Radiance#veil}: only how much of it is there, and how lit, is worked out here. */
    private static void woven(Canvas c, Vec3[][] cols, float t, Look o) {
        int n = cols.length, rows = cols[0].length - 1;
        float[][] a = new float[n][rows + 1], lit = new float[n][rows + 1];
        double tall = 0;
        for (int j = 0; j < n; j++) {
            double long_ = 0;
            for (int i = 0; i < rows; i++) long_ += cols[j][i].distanceTo(cols[j][i + 1]);
            tall = Math.max(tall, long_);
            float e = 1;
            if (o.reveal >= 0) e *= unit((o.reveal * (n + 6) - j) / 6);
            if (o.open > 0) e *= smooth(0, o.open, Math.min(j, n - 1 - j));
            if (o.lap > 0) e *= unit(Math.min(j, n - 1 - j) / (float) o.lap);
            if (o.fadeTail) e *= (1 - j / (float) (n - 1)) * smooth(0, .16F * n, j);
            if (o.flow != 0) { float w = Math.max(0, cos((j / (float) (n - 1) * o.bands - t * o.flow) * TWO_PI)); e *= .55F + .45F * w * w; }
            for (int i = 0; i <= rows; i++) {
                float h = i / (float) rows, climbed = unit((o.rise * 1.2F - h) * 5);
                a[j][i] = o.alpha * e * climbed * (o.foot <= 0 ? 1 : smooth(0, o.foot, h));
                lit[j][i] = o.boost == null || climbed <= 0 ? 0 : o.boost.at(cols[j][i], h);
            }
        }
        Radiance.veil(c, cols, a, lit, (float) tall, o.red, unit(o.rayMin * .85F), o.hue, o.lift, Mth.positiveModulo(o.seed * .37F, 4));
    }
    private static void vertex(Canvas c, Vec3 p, float[] tint, float alpha, float lit) {
        float k = c.soft() ? 0 : Math.min(1, lit);
        c.v(p.x, p.y, p.z, lerp(k, tint[0], SEAM[0]), lerp(k, tint[1], SEAM[1]), lerp(k, tint[2], SEAM[2]), Math.min(1, alpha));
    }

    /** A sheet with straight columns between a hem line (its bright lower edge) and a top line. */
    static void curtain(Canvas c, Vec3[] hem, Vec3[] top, float t, Look o) {
        if (c.solid() || hem.length < 2 || o.alpha <= .005F) return;
        // Woven pixel by pixel, a straight sheet needs its rows only where light runs through it or it is still climbing.
        int rows = Radiance.weaves() && o.rise >= 1 ? Math.min(o.rows, o.boost == null && o.foot <= 0 ? 3 : 5) : o.rows;
        Vec3[][] cols = new Vec3[hem.length][rows + 1];
        for (int j = 0; j < hem.length; j++) for (int i = 0; i <= rows; i++) cols[j][i] = hem[j].lerp(top[j], i / (double) rows);
        sheet(c, cols, t, o);
    }

    /** A narrow band of aurora along a path: its hem on the path, its rays leaning toward {@code up}. */
    static void streamer(Canvas c, Vec3[] path, Vec3 up, Reach height, float t, Look o) {
        if (c.solid() || path.length < 2) return;
        Vec3[] top = new Vec3[path.length];
        for (int j = 0; j < path.length; j++) top[j] = path[j].add(up.scale(height.at(j / (float) (path.length - 1))));
        curtain(c, path, top, t, o);
    }
    static void streamer(Canvas c, Vec3[] path, Vec3 up, float height, float t, Look o) { streamer(c, path, up, k -> height, t, o); }
    static Look band() { return look().rows(4).open(2); }

    /** A current run down a field line: strands of bright gas braided along {@code path}, the strong heart of a ribbon. */
    static void cord(Canvas c, Vec3[] path, float w, float a, float reveal, float heat, float seed) {
        if (a <= .01F) return;
        int n = path.length;
        float[] wide = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) {
            float k = i / (n - 1F);
            wide[i] = w * (.55F + .45F * sin(PI * Math.min(1, k * 1.2F)));
            al[i] = a * unit((reveal * (n + 4) - i) / 4) * smooth(0, .05F, k) * (1 - .5F * smooth(.9F, 1, k));
        }
        Radiance.plasma(c, path, wide, al, CAST, .55F, heat, seed);
    }

    /** An auroral oval: a ring of curtain. Also pillars (tall and narrow), waves (low, growing) and gauges ({@code arc} below 1). */
    static void oval(Canvas c, Vec3 at, float radius, float height, float t, Oval v, Look o) {
        if (c.solid() || v.arc <= .002F || radius <= .01F) return;
        int n = steps(c, at, v.n), lap = v.arc < 1 ? 0 : Math.max(2, n / 6);
        Vec3[] hem = new Vec3[n + lap + 1], top = new Vec3[n + lap + 1];
        for (int i = 0; i <= n + lap; i++) {
            float a = v.start + i / (float) n * TWO_PI * v.arc + v.spin * t, wobble = 1 + v.wobble * sin(a * 3 + t * .07F);
            hem[i] = flat(at, radius * wobble, a, 0);
            top[i] = hem[i].add(v.up.scale(height * (.8 + .35 * sin(a * 5 - t * .09F)))).add(hem[i].subtract(at).scale(v.flare));
        }
        if (v.arc < 1) o.open = Math.max(2, n / 5); else o.lap = lap;
        curtain(c, hem, top, t, o);
    }
    static final class Oval {
        int n = 40;
        float arc = 1, start, spin, wobble = .08F, flare = .15F;
        Vec3 up = UP;
        Oval n(int v) { n = v; return this; }
        Oval arc(float share, float from) { arc = share; start = from; return this; }
        Oval spin(float v) { spin = v; return this; }
        Oval wobble(float v) { wobble = v; return this; }
        Oval flare(float v) { flare = v; return this; }
        Oval up(Vec3 v) { up = v; return this; }
    }
    static Oval ring() { return new Oval(); }

    /** A hoop of aurora across a path: a short ring of curtain, its hem facing the way things go. */
    static void hoop(Canvas c, Vec3 at, Vec3 axis, float r, float lit, float length, float flash, float t, Look o) {
        if (c.solid() || r <= .01F) return;
        Vec3[] b = across(axis);
        Vec3 ax = norm(axis);
        int n = steps(c, at, 28), lap = Math.max(2, n / 6);
        Vec3[] hem = new Vec3[n + lap + 1], top = new Vec3[n + lap + 1];
        for (int j = 0; j <= n + lap; j++) {
            hem[j] = on(at, b, j / (float) n * TWO_PI + t * .04F, r);
            top[j] = hem[j].subtract(ax.scale(length)).add(hem[j].subtract(at).scale(.3));
        }
        o.alpha *= .3F + .7F * lit;
        // Hot only along its hem: lit all through, a hoop seen from the side is a white slab.
        if (lit > .6F) { float hot = (lit - .6F) * 1.6F; o.boost((p, h) -> hot * (float) Math.exp(-h * 9)); }
        curtain(c, hem, top, t, o.rows(4).rayMin(.45F).lap(lap));
        if (flash > 0) shine(c, at, r * 1.5F, SEAM, .5F * flash);
    }

    // =====================================================================================================
    // Domes
    // =====================================================================================================

    /** The dome's tiers: how high up the ball each one's hem and top lie, in degrees. */
    private static final float[][] TIERS = {{0, 54}, {25, 70}, {47, 83}, {67, 91}};

    static final class Dome {
        int n = 96;
        float rise = 1, hemWave = .03F, alpha = 1, red, rayScale = 1.8F, facing = Float.NaN, press, front = 1;
        Boost boost;
        Dome n(int v) { n = v; return this; }
        Dome rise(float v) { rise = v; return this; }
        Dome alpha(float v) { alpha = v; return this; }
        Dome red(float v) { red = v; return this; }
        Dome rays(float v) { rayScale = v; return this; }
        Dome boost(Boost v) { boost = v; return this; }
        /** Squashed toward where a threat comes from, its far side drawn out into a tail, as the planet's own is by the sun. */
        Dome pressed(float angle, float k) { facing = angle; press = k; return this; }
        /** Pushed in on the side {@code angle}, to {@code front} of how far out it stood, and nowhere else. */
        Dome dented(float angle, float front) { facing = angle; this.front = front; return this; }
    }
    static Dome dome() { return new Dome(); }

    /**
     * A dome of aurora: stacked waves of curtain, each tier's folds travelling round the opposite way to the one below,
     * waves of light climbing them. Sharp rays, a dark floor between them and a wavy hem keep it from reading as fog.
     */
    static void corona(Canvas c, Vec3 at, float size, float t, Dome o) {
        if (c.solid()) return;
        int n = steps(c, at, o.n);
        for (int k = 0; k < TIERS.length; k++) {
            float up = unit(o.rise * TIERS.length - k);
            if (up <= 0) continue;
            float way = k % 2 == 0 ? 1 : -1, low = TIERS[k][0] * DEG_TO_RAD, high = TIERS[k][1] * DEG_TO_RAD;
            int lap = n / 8, rows = 7;
            Vec3[][] cols = new Vec3[n + lap + 1][rows + 1];
            for (int j = 0; j <= n + lap; j++) {
                float a = j / (float) n * TWO_PI;
                float fold = 1 + .055F * sin(a * 5 + way * t * .05F + k * 1.7F) + .028F * sin(a * 11 - way * t * .08F + k), squash = 1;
                if (o.press > 0) {
                    float toward = cos(a - o.facing), back = Math.max(0, -toward);
                    squash = 1 - .24F * o.press * toward;
                    fold *= squash * (1 + .35F * o.press * back * back * (1 - k / 3F));
                }
                if (o.front < 1) { float toward = Math.max(0, cos(a - o.facing)); fold *= 1 - (1 - o.front) * toward * toward; }
                // Every ray lies on the ball and runs to the same point overhead, as the real one's do.
                float wave = o.hemWave * 1.4F * sin(a * 7 + way * t * .04F + k * 2.1F);
                for (int i = 0; i <= rows; i++) {
                    float e = low + (high - low) * i / rows, y = size * (sin(e) * Math.min(1, .6F + .4F * squash) + wave * (1 - i / (float) rows) * (k == 0 ? .35F : 1));
                    cols[j][i] = flat(at, size * (1 - .012F * k) * Mth.lerp(i / (float) rows, fold, 1) * cos(e), a, Math.max(.02F, y));
                }
            }
            sheet(c, cols, t, look().rows(rows).alpha(o.alpha * (.85F - k * .1F)).seed(k * 2.3F).rise(up).boost(o.boost).red(o.red).rayMin(.02F).rays(o.rayScale * o.n / n, 3).lap(lap));
        }
    }

    // =====================================================================================================
    // Iron
    // =====================================================================================================

    /** A bar of iron along {@code d}. */
    static void bar(Canvas c, Vec3 at, Vec3 d, float half, float thick, float[] col) {
        Vec3 n = norm(d);
        c.box(at, thick, half, thick, (float) Mth.atan2(-n.x, n.z), (float) Math.acos(Math.clamp(n.y, -1, 1)), 0, col, 1);
    }

    /**
     * One Lode: a spindle of polished iron lying the way the field runs, the aurora in its face and a tuft of light at
     * each pole. {@code seam} is how charged it is; put out, only the dull iron is left.
     */
    static void lode(Canvas c, Vec3 at, Vec3 dir, float size, float seam, float red) {
        float near = smooth(.25F, .9F, (float) at.distanceTo(c.camera()));
        if (near <= .02F) return;
        Vec3 d = norm(dir);
        float half = size * .62F * near, thick = size * .085F + .010F;
        double far = at.distanceTo(c.camera());
        Radiance.iron(c, at.subtract(d.scale(half)), at.add(d.scale(half)), far > 24 ? new float[] {0, thick, 0} : new float[] {.002F, thick * .62F, thick, thick * .62F, .002F}, far > 24 ? 4 : 6, .25F + .95F * seam, .10F * seam, red, (float) (size * 7 % 1));
        seam *= near;
        if (seam <= .02F) return;
        float[] sheath = mix(GREEN, RED, red);
        shine(c, at, size * .62F, sheath, .42F * seam);
        if (far < 30) for (int side = -1; side <= 1; side += 2) shine(c, at.add(d.scale(half * .96 * side)), size * .24F, mix(SEAM, RED, red * .6F), .75F * seam);
    }

    /** Iron worn long and thin along {@code d}, burning in its own field: a slug, a dart. */
    static void dart(Canvas c, Vec3 at, Vec3 d, float half, float thick, float hot, float a) {
        if (a <= .02F) return;
        Vec3 n = norm(d);
        Radiance.iron(c, at.subtract(n.scale(half)), at.add(n.scale(half)), new float[] {thick * .3F, thick * .8F, thick, thick * .7F, .002F}, 8, 1, hot, 0, .4F);
        shine(c, at.add(n.scale(half * .7)), half * .9F, SEAM, .8F * a);
        shine(c, at, half * 1.8F, GREEN, .4F * a);
    }

    /**
     * Iron dust standing up in a field: spikes crowded on the plane across {@code normal}, tallest in the middle, each
     * leaning out along the lines it stands on. {@code up} (0 to 1) is how far they have risen.
     */
    static void bristle(Canvas c, Vec3 at, Vec3 normal, float r, float high, float up, int count, float charge, float red, int seed) {
        if (up <= .02F || at.distanceToSqr(c.camera()) > 60 * 60) return;
        Vec3 n = norm(normal);
        Vec3[] b = across(n);
        if (minimal()) count = Math.max(3, count / 2);
        for (int i = 0; i < count; i++) {
            // A sunflower's packing: even, and nowhere in rows.
            float k = (float) Math.sqrt((i + .4F) / count), a = i * 2.39996F + seed, quiver = 1 + .10F * sin(clock(c) * 1.7F + i * 2.1F);
            Vec3 out = b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a))), foot = at.add(out.scale(r * k)).subtract(n.scale(.02));
            float tall = high * up * (1.05F - .75F * k * k) * (.75F + .5F * hash(seed, i)) * quiver, w = tall * .13F + .012F;
            Radiance.iron(c, foot, foot.add(n.scale(tall)).add(out.scale(tall * (.15 + .75 * k))), new float[] {w, w * .52F, w * .2F, .001F}, 5, charge, .05F, red, hash(seed, i));
        }
    }

    /** A soft light of aurora: green, or whatever {@code tint} it is given, burning pale at its heart when it is a flash. */
    static void shine(Canvas c, Vec3 at, float r, float[] tint, float a) { Radiance.glow(c, at, r * 1.45F, tint, a, tint == SEAM ? .5F : .06F, .55F, (float) (Math.abs(at.x + at.z) % 1)); }

    /**
     * Where something is about to land: night on the ground, an oval of aurora standing low round its edge, and rays that
     * reach in from it as {@code full} runs from 0 to 1. They meet in the middle on the tick it lands.
     */
    static void mark(Canvas c, Vec3 at, float r, float full, float a, float red, float seed) {
        if (a <= .01F || r <= .05F) return;
        Radiance.field(c, at, r, 2.4F, unit(full), a, 1, .52F, red, seed);
        oval(c, at.add(0, .02, 0), r * .985F, Math.min(.75F, .18F + r * .07F) * (.6F + .4F * unit(full)), clock(c), ring().n((int) (24 + r * 5)).flare(-.03F).wobble(.008F), look().alpha(.75F * a).seed(seed * 3 + 1).rayMin(.35F).red(red));
    }
    /** The same down a lane. */
    static void lane(Canvas c, Vec3 from, Vec3 to, float half, float full, float a, float seed) {
        if (a <= .01F) return;
        Radiance.lane(c, from, to, half, 2.6F, unit(full), a, 1, .5F, 0, seed);
        Vec3 side = norm(to.subtract(from).multiply(1, 0, 1)).cross(UP).scale(half * .985);
        int n = steps(c, from, 30);
        for (int s = -1; s <= 1; s += 2) streamer(c, line(from.add(side.scale(s)).add(0, .02, 0), to.add(side.scale(s)).add(0, .02, 0), n), UP, .6F, clock(c), look().open(3).reveal(unit(full * 3)).alpha(.75F * a).seed(seed + s).rayMin(.35F));
    }

    /** What iron does when it is struck: a flash, a hoop of aurora on its plane, shards thrown off that the field catches and turns, and a crown of iron dust standing up where it landed. */
    static void strike(Canvas c, Vec3 at, Vec3 normal, float t, float size, int seed) {
        if (t < 0 || t > 14) return;
        Vec3 n = norm(normal), face = at.add(n.scale(.06));
        Vec3[] b = across(n);
        float f = fade(t, 7, .4F, 6), k = easeOut(t / 10);
        shine(c, face, .6F * size, SEAM, .9F * f);
        shine(c, face, 1.5F * size, GREEN, .5F * f);
        Radiance.lamp(c, face.add(n.scale(.3)), 3.2F * size + 1, CAST, 1.0F * f, false, 0, 0);
        hoop(c, at.add(n.scale(.04)), n, (.18F + .95F * k) * size, 1 - k, .30F * size, 0, clock(c), look().alpha(1 - k * k).seed(seed));
        bristle(c, at, n, .34F * size, .42F * size, easeOut(t / 1.5F) * (1 - smooth(2.5F, 6, t)), 9, 1, 0, seed);
        if (!minimal()) for (int i = 0; i < 6; i++) {
            float a = hash(seed + 5, i) * TWO_PI, v = (.13F + .12F * hash(seed + 9, i)) * size, gone = 1 - smooth(9, 14, t);
            Vec3 way = n.scale(.75).add(b[0].scale(Math.cos(a))).add(b[1].scale(Math.sin(a)));
            // Out, slowing, and round onto the lines: never tumbling like stones.
            double run = v * t / (1 + t * .09);
            Vec3 p = at.add(way.scale(run)).add(n.scale(.35 * size * Math.sin(Math.min(1, t / 12) * PI))).add(0, -.006 * t * t, 0), turn = way.scale(1 - k).add(n.cross(way).scale(.9 * k)).add(n.scale(.5 * k));
            Radiance.iron(c, p.subtract(norm(turn).scale(.11 * size * gone)), p.add(norm(turn).scale(.11 * size * gone)), new float[] {.001F, .022F * size * gone, .001F}, 4, .9F, .35F * (1 - k), 0, hash(seed, i));
        }
    }

    // ---- Borrowed iron: whatever stood about, in its own shape

    private static final net.minecraft.world.level.block.state.BlockState[] SCRAP = {net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), net.minecraft.world.level.block.Blocks.CAULDRON.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState(), net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR.defaultBlockState(), net.minecraft.world.level.block.Blocks.CHAIN.defaultBlockState(), net.minecraft.world.level.block.Blocks.RAW_IRON_BLOCK.defaultBlockState(), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState()};
    private static final net.minecraft.world.item.ItemStack[] TOOLS = {new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE),
            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUCKET), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE),
            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHEARS)};
    /** The i-th piece of it, turned {@code spin}: a Lode, a tool, or a block of something iron. */
    static void junk(Canvas c, int i, Vec3 at, float spin, float size) {
        if (i % 3 == 0) { lode(c, at, new Vec3(Math.cos(spin), Math.sin(spin * .7), Math.sin(spin)), .55F * size, 1, 0); return; }
        if (!c.solid()) return;
        if (i % 3 == 1) { float s = (.2F + .12F * hash(i, 77)) * size; c.block(SCRAP[(i / 3) % SCRAP.length], at, s, s, s, spin, spin * .4F, spin * .23F); }
        else c.item(TOOLS[(i / 3) % TOOLS.length], at, new org.joml.Quaternionf().rotationYXZ(spin, spin * .6F, spin * .35F), .95F * size, new org.joml.Vector3f(), net.minecraft.world.item.ItemDisplayContext.FIXED, false);
    }

    // =====================================================================================================
    // The body's field
    // =====================================================================================================

    /** A magnet's loop from the crown (s 0) to the feet (1), {@code out} blocks out at the waist. */
    static Vec3 loop(Vec3 feet, double angle, double s, double out, double crown) {
        double a = s * Math.PI, rho = .12 + out * Math.pow(Math.max(0, Math.sin(a)), 1.6);
        return new Vec3(feet.x + Math.cos(angle) * rho, feet.y + crown / 2 + crown / 2 * Math.cos(a), feet.z + Math.sin(angle) * rho);
    }

    /** Three petals of aurora round a body from the feet (their bright hem) to the crown, waves pouring down them. */
    static void petals(Canvas c, Vec3 feet, double out, double crown, float t, float alpha, float red, int count) {
        if (c.solid() || alpha <= .01F) return;
        int n = steps(c, feet, 12);
        for (int k = 0; k < count; k++) {
            Vec3[][] cols = new Vec3[n + 1][13];
            for (int j = 0; j <= n; j++) {
                double az = k / (double) count * Math.PI * 2 + t * .02 + j / (double) n * 1.3;
                for (int i = 0; i <= 12; i++) cols[j][i] = loop(feet, az, .97 - .94 * i / 12, out, crown);
            }
            sheet(c, cols, t, look().alpha(alpha).open(3).lift(-.05F).seed(k).rayMin(.35F).red(red));
        }
    }

    /** The lines themselves: thin currents from the crown out round the body to the feet, as iron dust would draw them. */
    static void lines(Canvas c, Vec3 feet, double out, double crown, float t, float alpha, float red, int count) {
        if (!c.soft() || alpha <= .01F || feet.distanceToSqr(c.camera()) > 48 * 48) return;
        float[] tint = mix(CAST, RED, red);
        for (int k = 0; k < count; k++) {
            int n = 30;
            Vec3[] path = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            // Shells of them, one inside another, and never evenly round: a field, not a cage.
            double wide = out * (k % 3 == 0 ? 1 : k % 3 == 1 ? .74 : .5), az = (k + .55 * hash(61, k)) * TWO_PI / count + t * (k % 3 == 1 ? -.013 : .02);
            for (int i = 0; i <= n; i++) {
                float s = i / (float) n;
                path[i] = loop(feet, az, .02 + .95 * s, wide, crown);
                // Seen only where the current runs: a bright bead with a long tail, never the whole line, or it reads as bars.
                float run = Mth.positiveModulo(s * 1.15F - t * .030F + hash(62, k), 1);
                w[i] = .032F + .030F * run * run;
                a[i] = alpha * smooth(0, .18F, s) * (1 - smooth(.82F, 1, s)) * (.05F + .95F * run * run * run * (1 - smooth(.93F, 1, run)));
            }
            Radiance.plasma(c, path, w, a, tint, .15F, .7F, k * .23F);
        }
    }
}
