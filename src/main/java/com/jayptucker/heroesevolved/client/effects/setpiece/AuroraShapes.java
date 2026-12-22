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
 * Aurora's own shapes, ported from {@code tools/effect-sketches/aurora.js} (tune them there first). Everything she draws
 * is aurora: sheets of curtain with a bright green hem, rays that flicker column by column, violet fading above, and
 * waves of light running through them. No thin lines, ever.
 *
 * <p>{@link #sheet} is the one primitive: a grid of points coloured by height. {@link #curtain} hangs one between two
 * lines, {@link #streamer} runs one along a path, {@link #oval} stands one in a ring, {@link #corona} stacks four into a
 * dome and {@link #hoop} turns one across a path. The light is additive, so by day a deeper body is drawn under it in
 * the soft pass; without it the whole power vanished against a noon sky.</p>
 */
final class AuroraShapes {
    static final float[] GREEN = {.3F, 1, .6F}, TEAL = {.18F, .85F, .86F}, VIOLET = {.6F, .36F, 1}, RED = {1, .2F, .26F},
            SEAM = {.72F, 1, 1}, STEEL = {.55F, .6F, .66F}, IRON = {.66F, .67F, .7F}, HOT = {1, .96F, .86F}, DULL = {.38F, .39F, .41F};
    private static final float[] NEEDLE_RED = {.86F, .16F, .14F}, NEEDLE_WHITE = {.88F, .9F, .92F}, HUB = {.3F, .3F, .32F},
            DEEP_GREEN = {.02F, .42F, .3F}, DEEP_VIOLET = {.24F, .1F, .52F}, DEEP_RED = {.45F, .02F, .08F};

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
        int rows = 7, open;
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
            if (o.fadeTail) e *= 1 - j / (float) (n - 1);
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
    private static void vertex(Canvas c, Vec3 p, float[] tint, float alpha, float lit) {
        float k = c.soft() ? 0 : Math.min(1, lit);
        c.v(p.x, p.y, p.z, lerp(k, tint[0], SEAM[0]), lerp(k, tint[1], SEAM[1]), lerp(k, tint[2], SEAM[2]), Math.min(1, alpha));
    }

    /** A sheet with straight columns between a hem line (its bright lower edge) and a top line. */
    static void curtain(Canvas c, Vec3[] hem, Vec3[] top, float t, Look o) {
        if (c.solid() || hem.length < 2 || o.alpha <= .005F) return;
        Vec3[][] cols = new Vec3[hem.length][o.rows + 1];
        for (int j = 0; j < hem.length; j++) for (int i = 0; i <= o.rows; i++) cols[j][i] = hem[j].lerp(top[j], i / (double) o.rows);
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

    /** An auroral oval: a ring of curtain. Also pillars (tall and narrow), waves (low, growing) and gauges ({@code arc} below 1). */
    static void oval(Canvas c, Vec3 at, float radius, float height, float t, Oval v, Look o) {
        if (c.solid() || v.arc <= .002F || radius <= .01F) return;
        int n = steps(c, at, v.n);
        Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float a = v.start + i / (float) n * TWO_PI * v.arc + v.spin * t, wobble = 1 + v.wobble * sin(a * 3 + t * .07F);
            hem[i] = flat(at, radius * wobble, a, 0);
            top[i] = hem[i].add(v.up.scale(height * (.8 + .35 * sin(a * 5 - t * .09F)))).add(hem[i].subtract(at).scale(v.flare));
        }
        if (v.arc < 1) o.open = 2;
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
        int n = steps(c, at, 28);
        Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
        for (int j = 0; j <= n; j++) {
            hem[j] = on(at, b, j / (float) n * TWO_PI + t * .04F, r);
            top[j] = hem[j].subtract(ax.scale(length)).add(hem[j].subtract(at).scale(.3));
        }
        o.alpha *= .3F + .7F * lit;
        // Hot only along its hem: lit all through, a hoop seen from the side is a white slab.
        if (lit > .6F) { float hot = (lit - .6F) * 1.6F; o.boost((p, h) -> hot * (float) Math.exp(-h * 9)); }
        curtain(c, hem, top, t, o.rows(4).rayMin(.45F));
        if (flash > 0 && c.glow()) c.glow(at, r * 1.5F, SEAM, .5F * flash);
    }

    // =====================================================================================================
    // Domes
    // =====================================================================================================

    /** The dome's tiers as fractions of its radius: hem radius, hem height, curtain height. */
    private static final float[][] TIERS = {{1, 0, .56F}, {.86F, .38F, .44F}, {.63F, .66F, .32F}, {.34F, .86F, .2F}};

    static final class Dome {
        int n = 96;
        float rise = 1, hemWave = .03F, alpha = 1, red, rayScale = 1.8F, facing = Float.NaN, press;
        Boost boost;
        Dome n(int v) { n = v; return this; }
        Dome rise(float v) { rise = v; return this; }
        Dome alpha(float v) { alpha = v; return this; }
        Dome red(float v) { red = v; return this; }
        Dome rays(float v) { rayScale = v; return this; }
        Dome boost(Boost v) { boost = v; return this; }
        /** Squashed toward where a threat comes from, its far side drawn out into a tail, as the planet's own is by the sun. */
        Dome pressed(float angle, float k) { facing = angle; press = k; return this; }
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
            float way = k % 2 == 0 ? 1 : -1, rf = TIERS[k][0], yf = TIERS[k][1], hf = TIERS[k][2];
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int j = 0; j <= n; j++) {
                float a = j / (float) n * TWO_PI;
                float fold = 1 + .085F * sin(a * 5 + way * t * .05F + k * 1.7F) + .04F * sin(a * 11 - way * t * .08F + k), squash = 1;
                if (o.press > 0) {
                    float toward = cos(a - o.facing), back = Math.max(0, -toward);
                    squash = 1 - .24F * o.press * toward;
                    fold *= squash * (1 + .35F * o.press * back * back * (1 - k / 3F));
                }
                float r = size * rf * fold, y = size * yf * Math.min(1, .6F + .4F * squash) + size * o.hemWave * sin(a * 7 + way * t * .04F + k * 2.1F);
                hem[j] = flat(at, r, a, y);
                top[j] = flat(at, r * .76F, a, y + size * hf);
            }
            curtain(c, hem, top, t, look().rows(8).alpha(o.alpha * (.85F - k * .1F)).seed(k * 2.3F).rise(up).boost(o.boost).red(o.red).rayMin(.02F).rays(o.rayScale * o.n / n, 3));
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
     * One Lode: iron so charged that it shows as a spindle of light standing along the field. {@code seam} is how lit it
     * is; put out, only a grey pin is left.
     */
    static void lode(Canvas c, Vec3 at, Vec3 dir, float size, float seam, float red) {
        float near = smooth(.25F, .9F, (float) at.distanceTo(c.camera())), h = size / 2;
        if (near <= .02F) return;
        Vec3 d = norm(dir);
        if (c.solid()) { bar(c, at, d, h * .8F, .013F, seam < .4F ? DULL : STEEL); return; }
        seam *= near;
        if (seam <= .02F) return;
        float[] sheath = c.soft() ? DEEP_GREEN : mix(TEAL, RED, red);
        spindle(c, at, d, h, .034F, mix(SEAM, RED, red * .7F), sheath, seam);
        if (c.glow()) c.glow(at, size * .4F, sheath, .22F * seam);
    }

    /** A spindle of light along {@code d}: fine at both ends, widest in the middle, a bright core in a soft sheath. */
    static void spindle(Canvas c, Vec3 at, Vec3 d, float h, float w, float[] core, float[] sheath, float a) {
        if (c.solid() || a <= .01F) return;
        Vec3[] pts = new Vec3[9];
        float[] wc = new float[9], ac = new float[9], ws = new float[9], as = new float[9];
        for (int i = 0; i <= 8; i++) {
            float s = i / 8F, k = sin(PI * s);
            pts[i] = at.add(d.scale((s * 2 - 1) * h));
            wc[i] = w * (.2F + .8F * k); ac[i] = a * (float) Math.pow(k, .7);
            ws[i] = w * 3.4F * k + .002F; as[i] = a * (c.soft() ? .4F * unit((c.daylight - .3F) / .7F) : .32F) * k;
        }
        c.ribbon(pts, ws, sheath, as);
        if (c.glow()) c.ribbon(pts, wc, core, ac);
    }

    /** A compass needle lying on the ground at {@code angle}, red end forward: Aurora's telegraph. */
    static void needle(Canvas c, Vec3 at, float angle, float size, float lit, boolean grey) {
        if (size <= .02F) return;
        Vec3 d = new Vec3(Math.cos(angle), 0, Math.sin(angle)), s = new Vec3(-d.z, 0, d.x), p = at.add(0, .04, 0);
        if (c.solid()) {
            float[] red = c.lit(0, 1, 0, grey ? DULL : NEEDLE_RED, new float[3]), white = c.lit(0, 1, 0, grey ? STEEL : NEEDLE_WHITE, new float[3]);
            Vec3 tip = p.add(d.scale(size)), end = p.subtract(d.scale(size)), l = p.add(s.scale(size * .2)), r = p.subtract(s.scale(size * .2));
            c.tri(l, tip, r, red, 1, 1, 1); c.tri(r, end, l, white, 1, 1, 1);
            c.box(p.add(0, .02, 0), size * .08F, .03F, size * .08F, 0, 0, 0, HUB, 1);
        }
        if (c.glow() && !grey) c.glow(p.add(d.scale(size * .85)), size * .35F, NEEDLE_RED, .5F * lit);
    }

    /** What iron does when it is struck: a flash on the face, a short ring of aurora on its plane, chips thrown off it. */
    static void strike(Canvas c, Vec3 at, Vec3 normal, float t, float size, int seed) {
        if (t < 0 || t > 13) return;
        Vec3 n = norm(normal);
        Vec3[] b = across(n);
        if (c.glow()) {
            float f = fade(t, 7, .4F, 6);
            c.glow(at.add(n.scale(.06)), .55F * size, SEAM, .85F * f);
            c.glow(at.add(n.scale(.06)), 1.1F * size, GREEN, .3F * f);
        }
        float k = easeOut(t / 9);
        hoop(c, at.add(n.scale(.04)), n, (.15F + .75F * k) * size, 1 - k, .22F * size, 0, clock(c), look().alpha(1 - k).seed(seed));
        if (c.solid() && !minimal()) for (int i = 0; i < 7; i++) {
            float a = hash(seed + 5, i) * TWO_PI, v = (.09F + .1F * hash(seed + 9, i)) * size, s = .035F * size * (1 - t / 13);
            Vec3 way = n.scale(.7).add(b[0].scale(Math.cos(a))).add(b[1].scale(Math.sin(a)));
            c.box(at.add(way.scale(v * t)).add(0, -.012 * t * t, 0), s, s * .5F, s * 1.4F, a + t * .5F, t * .7F, 0, IRON, 1);
        }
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
}
