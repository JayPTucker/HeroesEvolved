package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What Hydrokinesis's water is drawn with (docs/hydrokinesis.md): thick and glassy, meshes with a lit side, a dark side and a pale
 * rim, never a glow and never a spray of blue dots. Three colours that always mean the same: river blue is the water, deep is where it
 * lies and waits, foam is only the edge that hits. Everything is one {@link #skin} through rows of points: a {@link #mound}, a
 * {@link #rope}, a {@link #wave} with a lip on it, a {@link #whirl}, a {@link #wall}.
 */
final class WaterShapes {
    static final float[] DEEP = rgb(0x0B3A55), WATER = rgb(0x2F9AC0), PALE = rgb(0xA9E2EA), FOAM = rgb(0xF4FBF8), ICY = rgb(0xBFE6F5), ICE_DEEP = rgb(0x6FAFD0), BLACK = rgb(0x10131F);

    /** What one body of water is made of: its own two colours, and how much of it is there. */
    record Look(float[] deep, float[] water, float alpha) {
        static final Look PLAIN = new Look(DEEP, WATER, 1), ICE = new Look(ICE_DEEP, ICY, 1);
        Look fade(float k) { return k >= 1 ? this : new Look(deep, water, alpha * k); }
        /** With something thrown into it, or thin. */
        Look tint(float[] with, float k) { return new Look(mix(deep, with, k * .7F), mix(water, with, k), alpha); }
    }
    interface Whiter { float at(int i, int j); }

    private WaterShapes() {}

    static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    static float day(Canvas c) { return .45F + .55F * clamp(c.daylight, 0, 1); }
    static float[] dim(float[] col, float k) { return new float[] {col[0] * k, col[1] * k, col[2] * k}; }
    private static float ease(float u) { return 1 - (1 - u) * (1 - u) * (1 - u); }
    /** Water passing the eye never fills the view. */
    static float clear(Canvas c, Vec3 p, float near) { return smooth(near * .55F, near * 1.6F, (float) p.distanceTo(c.camera())); }

    /**
     * A sheet through rows of points, lit smoothly. {@code wrap}: each row closes on itself. A closed skin hides its far side; {@code
     * two} shows both. {@code out}: which way is out, 1 or -1.
     */
    static void skin(Canvas c, Vec3[][] g, boolean wrap, boolean two, float out, Look look, Whiter foam) {
        if (!c.soft() || look.alpha < .02F) return;
        int n = g.length, m = g[0].length;
        float day = day(c);
        float[][][] col = new float[n][m][];
        float[][] al = new float[n][m];
        Vec3 eye = c.camera();
        for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
            Vec3 p = g[i][j], a = g[Math.max(0, i - 1)][j], b = g[Math.min(n - 1, i + 1)][j];
            Vec3 d = wrap ? g[i][(j + m - 1) % m] : g[i][Math.max(0, j - 1)], e = wrap ? g[i][(j + 1) % m] : g[i][Math.min(m - 1, j + 1)];
            double ux = b.x - a.x, uy = b.y - a.y, uz = b.z - a.z, wx = e.x - d.x, wy = e.y - d.y, wz = e.z - d.z;
            double x = uy * wz - uz * wy, y = uz * wx - ux * wz, z = ux * wy - uy * wx, l = Math.sqrt(x * x + y * y + z * z);
            if (l < 1e-7) { x = 0; y = 1; z = 0; } else { x *= out / l; y *= out / l; z *= out / l; }
            double vx = eye.x - p.x, vy = eye.y - p.y, vz = eye.z - p.z, far = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6;
            vx /= far; vy /= far; vz /= far;
            float f = (float) (x * vx + y * vy + z * vz);
            if (two && f < 0) { x = -x; y = -y; z = -z; f = -f; }
            float lit = (float) (.5 + .5 * (x * .36 + y * .84 + z * .41)), rim = (float) Math.pow(1 - Math.min(1, Math.abs(f)), 2.5);
            double hx = .36 + vx, hy = .84 + vy, hz = .41 + vz, hl = Math.sqrt(hx * hx + hy * hy + hz * hz);
            float shine = (float) Math.pow(Math.max(0, (x * hx + y * hy + z * hz) / hl), 50), white = foam == null ? 0 : clamp(foam.at(i, j), 0, 1);
            float[] body = mix(mix(look.deep, look.water, .05F + .95F * (float) Math.pow(lit, 1.4)), PALE, .5F * rim);
            col[i][j] = dim(mix(body, FOAM, Math.max(white, .85F * shine)), day);
            al[i][j] = f < -.12F && !two ? 0 : look.alpha * (.84F + .16F * Math.max(white, rim)) * smooth(.5F, 1.5F, (float) far);
        }
        for (int i = 0; i + 1 < n; i++) for (int j = 0; j < (wrap ? m : m - 1); j++) {
            int k = (j + 1) % m;
            if (al[i][j] + al[i + 1][j] + al[i][k] + al[i + 1][k] < .02F) continue;
            v(c, g[i][j], col[i][j], al[i][j]); v(c, g[i + 1][j], col[i + 1][j], al[i + 1][j]); v(c, g[i + 1][k], col[i + 1][k], al[i + 1][k]);
            v(c, g[i][j], col[i][j], al[i][j]); v(c, g[i + 1][k], col[i + 1][k], al[i + 1][k]); v(c, g[i][k], col[i][k], al[i][k]);
        }
    }
    private static void v(Canvas c, Vec3 p, float[] col, float a) { c.v(p.x, p.y, p.z, col, a); }

    /** Foam that is a line: broad, broken and white, never light. */
    static void foam(Canvas c, Vec3[] line, float width, float alpha) {
        if (!c.soft() || alpha < .02F || line.length < 2) return;
        float[] w = new float[line.length], a = new float[line.length];
        for (int i = 0; i < line.length; i++) { w[i] = width * (.6F + .8F * hash(i, 3)); a[i] = alpha * clear(c, line[i], .7F); }
        c.ribbon(line, w, dim(FOAM, day(c)), a);
    }
    /** A flat wet patch. */
    static void wet(Canvas c, Vec3 p, float r, float alpha) { if (c.soft() && alpha > .02F) c.disc(p.add(0, .025, 0), UP, r, dim(DEEP, .6F), alpha, 0); }

    /** A smooth line through points, {@code u} 0 to 1. */
    static Vec3 curve(Vec3[] p, float u) {
        int n = p.length - 1;
        float x = clamp(u, 0, 1) * n;
        int i = Math.min(n - 1, (int) x);
        float f = x - i;
        Vec3 a = p[Math.max(0, i - 1)], b = p[i], d = p[i + 1], e = p[Math.min(n, i + 2)];
        return new Vec3(spline(a.x, b.x, d.x, e.x, f), spline(a.y, b.y, d.y, e.y, f), spline(a.z, b.z, d.z, e.z, f));
    }
    private static double spline(double a, double b, double c, double d, float f) { return .5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f); }
    static Vec3[] line(int n, Function<Float, Vec3> f) { Vec3[] out = new Vec3[n + 1]; for (int i = 0; i <= n; i++) out[i] = f.apply(i / (float) n); return out; }

    /** The wet way along a road, from {@code a} to {@code b} blocks of it, with a pale edge while it is a warning. */
    static void way(Canvas c, List<Vec3> road, double a, double b, float width, float alpha, float edge) {
        if (!c.soft() || b - a < .2 || alpha < .02F) return;
        int n = clamp((int) ((b - a) * 1.6), 4, 56);
        Vec3 l0 = null, r0 = null, m0 = null;
        float[] col = dim(DEEP, .6F), pale = dim(FOAM, day(c));
        for (int i = 0; i <= n; i++) {
            double d = a + (b - a) * i / n;
            Vec3 q = com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, d), on = com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, d + .3).subtract(com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, Math.max(0, d - .3))).multiply(1, 0, 1);
            Vec3 s = on.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : new Vec3(-on.z, 0, on.x).normalize();
            s = s.scale(width * (.85F + .3F * hash(i, 5)));
            Vec3 mid = q.add(0, .04, 0), l = mid.add(s), r = mid.subtract(s);
            if (i > 0) {
                v(c, l0, col, 0); v(c, m0, col, alpha); v(c, mid, col, alpha); v(c, l0, col, 0); v(c, mid, col, alpha); v(c, l, col, 0);
                v(c, m0, col, alpha); v(c, r0, col, 0); v(c, r, col, 0); v(c, m0, col, alpha); v(c, r, col, 0); v(c, mid, col, alpha);
                if (edge > .02F) { c.line(l0.add(0, .02, 0), l.add(0, .02, 0), .045F, pale, edge, edge); c.line(r0.add(0, .02, 0), r.add(0, .02, 0), .045F, pale, edge, edge); }
            }
            l0 = l; r0 = r; m0 = mid;
        }
    }

    /** Lying or standing: a mound {@code r} across and {@code h} high. {@code rush}: how unquiet it is, 0 to 1. */
    static void mound(Canvas c, Vec3 p, float r, float h, float t, float rush, boolean fish, Look look) {
        if (r < .04F || !c.soft()) return;
        wet(c, p, r * 1.35F, .55F * look.alpha);
        int rows = minimal() ? 6 : 9, m = minimal() ? 16 : 26;
        boolean tall = h > r * .9F;
        Vec3[][] g = new Vec3[rows + 1][m];
        for (int i = 0; i <= rows; i++) {
            float u = i / (float) rows, s = sin(u * HALF_PI), q = Math.max(0, cos(u * HALF_PI));
            float k = tall ? (float) Math.pow(s, .7) * (.78F + .22F * u) : s, lift = tall ? (float) Math.pow(q, .55) : (float) Math.pow(q, .8);
            for (int j = 0; j < m; j++) {
                float a = j / (float) m * TWO_PI, w = 1 + .07F * sin(a * 3 + t * .13F) + .05F * sin(a * 5 - t * .19F) + rush * .1F * sin(a * 4 - t * .6F);
                float y = h * lift * (1 + (.09F + rush * .1F) * sin(u * 9 - t * .28F + 2 * sin(a + t * .05F)));
                g[i][j] = p.add(cos(a) * r * k * w, .03 + Math.max(0, y), sin(a) * r * k * w);
            }
        }
        skin(c, g, true, false, -1, look, (i, j) -> (i == rows ? .75F : i == rows - 1 ? .2F : 0) + Math.max(0, sin(i * 1.9F - t * .16F + sin(j * .9F)) - .86F) * 3 * (.3F + rush));
        if (fish) for (int i = 0; i < 4; i++) {
            float a = t * .06F * (i % 2 == 0 ? -1 : 1) + i * 1.7F, away = r * .62F;
            fish(c, p.add(cos(a) * away, h * .75 + .05, sin(a) * away), a + (i % 2 == 0 ? -HALF_PI : HALF_PI), .16F, t + i * 5, look.alpha);
        }
    }

    /** A small fish made of the same water. */
    static void fish(Canvas c, Vec3 p, float yaw, float s, float t, float alpha) {
        if (!c.soft()) return;
        float turn = yaw + .25F * sin(t * .5F);
        Vec3 d = new Vec3(cos(turn), 0, sin(turn)), v = c.camera().subtract(p).normalize(), side = d.cross(v).normalize().scale(s), q = p.add(v.scale(.12));
        float[] col = dim(PALE, day(c));
        Vec3 on = d.scale(s), up = q.add(side.scale(.42)), down = q.subtract(side.scale(.42));
        c.tri(q.add(on), up, down, col, alpha, alpha, alpha);
        c.tri(q.subtract(on.scale(.9)), up, down, col, alpha, alpha, alpha);
        c.tri(q.subtract(on.scale(.7)), q.subtract(on.scale(1.45)).add(side.scale(.45)), q.subtract(on.scale(1.45)).subtract(side.scale(.45)), col, alpha, alpha * .7F, alpha * .7F);
    }

    /** A rope of water, {@code thick} at each point of its length; {@code head}: how many points of its far end are foam. */
    static void rope(Canvas c, Vec3[] pts, Function<Float, Float> thick, float t, float head, Look look) {
        if (!c.soft() || pts.length < 2 || look.alpha < .02F) return;
        int n = pts.length, m = minimal() ? 6 : 9;
        Vec3[][] g = new Vec3[n][m];
        Vec3 s0 = null;
        for (int i = 0; i < n; i++) {
            Vec3 on = pts[Math.min(n - 1, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            on = on.lengthSqr() < 1e-8 ? UP : on.normalize();
            Vec3 s = s0 != null ? s0 : on.cross(Math.abs(on.y) > .9 ? new Vec3(1, 0, 0) : UP);
            s = s.subtract(on.scale(s.dot(on)));
            s = s.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : s.normalize();
            s0 = s;
            Vec3 up = on.cross(s);
            float r0 = Math.max(.004F, thick.apply(i / (n - 1F)));
            for (int j = 0; j < m; j++) {
                float a = j / (float) m * TWO_PI, r = r0 * (1 + .16F * sin(a * 2 + i * .7F - t * .5F) + .08F * sin(i * 1.3F - t * .9F));
                g[i][j] = pts[i].add(s.scale(cos(a) * r)).add(up.scale(sin(a) * r));
            }
        }
        skin(c, g, true, false, -1, look, (i, j) -> (head > 0 ? 1.2F * Math.max(0, 1 - (n - 1 - i) / head) : 0) + (sin(j * TWO_PI / m + i * .55F - t * .35F) > .86F ? .75F : 0));
    }

    /** An arm of it from base to tip, bowed by {@code bend}. */
    static void arm(Canvas c, Vec3 a, Vec3 b, float t, float w, Vec3 bend, float hook, float tip, Look look) {
        if (a.distanceToSqr(b) < .01) return;
        Vec3[] p = {a, a.lerp(b, .33).add(bend).add(.12 * sin(t * .3F + (float) a.z), 0, .12 * cos(t * .27F + (float) a.x)), a.lerp(b, .7).add(bend.scale(hook)), b};
        rope(c, line(minimal() ? 8 : 14, u -> curve(p, u)), u -> w * (1.15F - .85F * u), t, tip, look);
    }
    /** An idle one that curls: out of {@code p} the way {@code yaw} points, {@code l} long. */
    static void curl(Canvas c, Vec3 p, float yaw, float l, float t, float seed, float w, Look look) {
        if (l < .05F) return;
        Vec3 d = new Vec3(cos(yaw), 0, sin(yaw));
        float k = .8F + .25F * sin(t * .13F + seed * 2);
        Vec3 tip = p.add(d.scale(l * .62 * k)).add(0, l * (.75 - .25 * k), 0);
        Vec3[] q = {p, p.add(d.scale(l * .42)).add(0, l * .18, 0), p.add(d.scale(l * .68)).add(0, l * .55, 0), tip.add(.1 * sin(t * .2F + seed), .15, 0), tip.add(d.scale(-l * .18)).add(0, l * .08, 0)};
        rope(c, line(minimal() ? 9 : 16, u -> curve(q, u)), u -> w * (1.1F - .85F * u), t, 0, look);
    }

    /** Drops thrown up {@code e} ticks ago: each a short stroke along its flight. Few of them, and big. */
    static void drops(Canvas c, Vec3 p, float e, int n, float v, int seed, float spread, Vec3 dir, float life, float alpha) {
        if (!c.soft() || e < 0 || e > life || alpha < .02F) return;
        float[] col = dim(mix(PALE, FOAM, .6F), day(c));
        for (int i = 0; i < (minimal() ? (n + 2) / 3 : n); i++) {
            float a = hash(seed, i) * TWO_PI, s = v * (.5F + .8F * hash(seed, i + 40));
            Vec3 go = new Vec3(cos(a) * s * .7 * spread, s * (.8 + .6 * hash(seed, i + 80)), sin(a) * s * .7 * spread).add(dir);
            Vec3 at = flight(p, go, e);
            if (at.y < p.y - 2.2) continue;
            float w = .035F + .05F * hash(seed, i + 20), k = .95F * alpha * clear(c, at, .7F) * (1 - smooth(life * .75F, life, e));
            c.ribbon(new Vec3[] {flight(p, go, Math.max(0, e - 1.6F)), flight(p, go, Math.max(0, e - .5F)), at}, new float[] {.01F, w, .012F}, col, new float[] {k * .2F, k, k});
        }
    }
    private static Vec3 flight(Vec3 p, Vec3 v, float k) { return p.add(v.x * k, v.y * k - .011 * k * k, v.z * k); }

    /** It lands: a crown that stands up, leans out and falls, and a ring along the ground. */
    static void splash(Canvas c, Vec3 p, float e, float s, int seed, Look look) {
        if (e < 0 || e > 26 || !c.soft()) return;
        float k = ease(Math.min(1, e / 12)), h = e < 14 ? s * .85F * sin(Math.min(1, (e + 1.5F) / 15) * PI) : 0, r = s * (.35F + .95F * k);
        int m = minimal() ? 20 : 40;
        if (h > .03F) {
            float[] rows = {0, .3F, .65F, 1};
            Vec3[][] g = new Vec3[4][m];
            for (int i = 0; i < 4; i++) for (int j = 0; j < m; j++) {
                float a = j / (float) m * TWO_PI, tooth = .82F + .18F * sin(a * 9 + seed) + .12F * sin(a * 5 + seed * 3), out = r * (.78F + .42F * rows[i] * rows[i]);
                g[i][j] = p.add(cos(a) * out, .03 + h * rows[i] * (rows[i] > .6F ? tooth : .85F), sin(a) * out);
            }
            float[] white = {.35F, 0, .12F, .95F};
            skin(c, g, true, true, 1, look.fade(.92F * (1 - smooth(9, 14, e))), (i, j) -> white[i] + (i == 2 ? .2F * Math.max(0, sin(j * 1.18F + seed)) : 0));
        }
        wet(c, p, r * 1.5F, .5F * look.alpha * (1 - smooth(16, 26, e)));
        c.ring(p.add(0, .06, 0), UP, s * (.5F + 1.7F * k), .13F * s * (1 - .6F * k), 0, TWO_PI, dim(FOAM, day(c)), .85F * look.alpha * (1 - smooth(6, 22, e)));
        drops(c, p.add(0, .2, 0), e, Math.round(11 * s), .2F * sqrt(s), seed, 1, Vec3.ZERO, 24, look.alpha);
    }

    /** Water breaking on something in the air: a star of short tongues thrown back the way it came, that bend and fall. */
    static void burst(Canvas c, Vec3 p, Vec3 way, float e, float s, int seed, Look look) {
        if (e < 0 || e > 13 || !c.soft()) return;
        Vec3 on = way.lengthSqr() < 1e-6 ? UP : way.normalize(), side = on.cross(Math.abs(on.y) > .9 ? new Vec3(1, 0, 0) : UP).normalize(), up = side.cross(on);
        int n = minimal() ? 6 : s > 1.6F ? 15 : 10;
        float out = ease(Math.min(1, e / 6)), let = smooth(3, 13, e);
        for (int i = 0; i < n; i++) {
            float a = (i + .7F * hash(seed, i)) / n * TWO_PI, far = s * (.8F + .9F * hash(seed, i + 30));
            Vec3 go = side.scale(cos(a)).add(up.scale(sin(a))).add(on.scale(-.35 - .5 * hash(seed, i + 60)));
            Vec3[] tongue = line(7, u -> { float q = lerp(u, let * .9F, 1) * out; return p.add(go.scale(far * q)).add(0, (-.012 * e * e * q * s - .4 * q * q * far), 0); });
            rope(c, tongue, u -> .1F * sqrt(s) * (1 - let) * (float) Math.pow(sin(PI * (.12F + .82F * u)), .8), e, 2, look);
        }
        drops(c, p, e, Math.round(9 * s), .16F * sqrt(s), seed, 1.2F, on.scale(-.05), 18, look.alpha);
    }

    private static final float[][] SWELL = {{-1.9F, 0}, {-1.25F, .1F}, {-.75F, .34F}, {-.42F, .66F}, {-.15F, .9F}, {.02F, 1}, {.13F, .97F}, {.2F, .9F}, {.22F, .8F}, {.24F, .6F}, {.3F, .36F}, {.4F, .13F}, {.55F, 0}},
            LIP = {{-1.9F, 0}, {-1.25F, .12F}, {-.75F, .42F}, {-.35F, .78F}, {.05F, .99F}, {.42F, 1.03F}, {.74F, .86F}, {.84F, .63F}, {.6F, .76F}, {.3F, .66F}, {.15F, .4F}, {.2F, .14F}, {.45F, 0}};
    private static final float[] CREST = {.4F, 0, 0, .05F, .12F, .35F, .8F, 1, .75F, .15F, 0, .3F, .95F};

    /** A wave {@code h} high and {@code w} wide with its front at {@code p}. {@code curl}: 0 a swell, 1 a lip thrown over. */
    static void wave(Canvas c, Vec3 p, Vec3 d, float h, float w, float t, float curl, boolean spray, Look look) {
        if (h < .12F || look.alpha < .02F || !c.soft()) return;
        Vec3 s = new Vec3(-d.z, 0, d.x);
        int m = minimal() ? 10 : 20;
        Vec3[][] g = new Vec3[SWELL.length][m + 1];
        for (int i = 0; i < SWELL.length; i++) for (int j = 0; j <= m; j++) {
            float z = j / (float) m * 2 - 1, e = 1 - Math.abs(z * z * z) * .72F, tall = h * e * (1 + .05F * sin(j * 1.1F + t * .2F)), k = curl * e;
            float x = lerp(k, SWELL[i][0], LIP[i][0]) * tall - z * z * .55F * h + .05F * h * sin(j * .8F - t * .25F) * SWELL[i][1], y = lerp(k, SWELL[i][1], LIP[i][1]) * tall;
            g[i][j] = p.add(d.scale(x)).add(s.scale(z * w / 2)).add(0, y + .03, 0);
        }
        for (int i = 0; i < 3; i++) wet(c, p.subtract(d.scale(h * (.5 + i * .9))), w * .5F, .3F * look.alpha);
        skin(c, g, false, true, 1, look, (i, j) -> CREST[i] + Math.max(0, sin(i * 1.3F + j * 2.1F - t * .3F) - .9F) * 3);
        if (spray) for (int i = 0; i < 5; i++) drops(c, p.add(d.scale(h * .6)).add(s.scale((hash(i, 7) - .5) * w * .7)).add(0, h * .85, 0), (t * .8F + i * 5) % 16, 3, .1F, i, 1, d.scale(.12), 16, look.alpha);
    }

    /** It on its way along a road, its front {@code far} along: a rope of it behind and a small wave at the head. */
    static void trip(Canvas c, List<Vec3> road, double far, double length, float size, float wide, boolean swell, boolean dagger, float t, Look look) {
        if (far <= .05) return;
        double tail = Math.min(far, swell ? 2.2 : 3.4 + size);
        float out = (float) smooth(0, 1.6F, (float) far);
        Vec3 head = com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, far), back = com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, Math.max(0, far - .8));
        Vec3 d = head.subtract(back).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : d.normalize();
        way(c, road, Math.max(0, far - 14), far, .55F * size, .5F * look.alpha, 0);
        rope(c, line(18, k -> com.jayptucker.heroesevolved.hydro.HydroGeometry.along(road, far - tail * (1 - k)).add(0, .2 + .22 * k, 0)),
                k -> size * (.05F + .42F * (float) Math.pow(sin(Math.min(1, k * 1.12F) * PI * .62F), 1.3)) * (.45F + .55F * out), t, 0, look);
        wave(c, head.add(d.scale(.1 * size)), d, (swell ? 1.35F : .95F) * size * out, wide, t * 1.6F, swell ? .35F : .85F, false, look);
        drops(c, head.add(0, .3, 0), (t * 1.3F) % 14, 6, .13F, (int) (t / 11), 1, d.scale(.08), 14, look.alpha);
        if (dagger) for (int i = 0; i < 5; i++) {
            Vec3 at = head.add(d.scale(.5 + .1 * i % 2)).add(new Vec3(-d.z, 0, d.x).scale((i - 2) * .32)).add(0, .55 + .12 * sin(t * .6F + i), 0);
            c.shard(at.subtract(d.scale(.2)), at.add(d.scale(.6)), .08F, 5, t * .1F + i, ICY, look.alpha);
        }
    }

    /** Turning water, {@code r} across: it dips in the middle and foam winds into it. */
    static void whirl(Canvas c, Vec3 p, float r, float t, float rim, boolean calm, Look look) {
        if (r < .1F || look.alpha < .02F || !c.soft()) return;
        // Up from the eye to a soft shoulder, and down again to an edge that is never quite round.
        int rows = 9, over = 4, m = minimal() ? 20 : 44;
        Vec3[][] g = new Vec3[rows + over + 1][m];
        for (int i = 0; i <= rows + over; i++) for (int j = 0; j < m; j++) {
            float a = j / (float) m * TWO_PI, k = Math.min(1, i / (float) rows), past = Math.max(0, i - rows) / (float) over;
            float ragged = 1 + (calm ? .012F : .02F) * (sin(a * 7 + t * .16F) + .7F * sin(a * 11 - t * .11F)) * Math.max(past, k * k);
            float out = r * ragged * (past > 0 ? 1 + .2F * past : (calm ? 0 : .04F) + (calm ? 1 : .96F) * k);
            float y = (.05F + rim * (float) Math.pow(k, 1.7) + .05F * k * sin(a * 3 + k * 7 - t * .35F) * (calm ? .4F : 1)) * (1 - past * past) + .012F;
            g[i][j] = p.add(cos(a) * out, y, sin(a) * out);
        }
        skin(c, g, true, true, 1, new Look(calm ? look.deep : dim(look.deep, .8F), look.water, look.alpha), (i, j) -> i == rows + over ? .7F : i == rows + over - 1 ? .25F : 0);
        if (!calm) for (int j = 0; j < 5; j++) {
            float turn = j / 5F * TWO_PI;
            foam(c, line(20, u -> { float k = 1 - u * .93F, a = turn + u * 4.2F + t * .22F; return p.add(cos(a) * r * k, .12 + rim * Math.pow(k, 1.7), sin(a) * r * k); }), .13F * sqrt(r / 2), .75F * look.alpha);
        }
    }

    /** A pillar of it {@code h} high, {@code r0} at the foot and {@code r1} at the top. */
    static void pillar(Canvas c, Vec3 p, float h, float r0, float r1, float t, Look look) {
        if (h < .1F || look.alpha < .02F || !c.soft()) return;
        int rows = 14, m = minimal() ? 12 : 22;
        Vec3[][] g = new Vec3[rows + 1][m];
        for (int i = 0; i <= rows; i++) {
            float k = i / (float) rows, r = r0 + (r1 - r0) * (float) Math.pow(k, 1.7);
            for (int j = 0; j < m; j++) {
                float a = j / (float) m * TWO_PI, out = r * (1 + .1F * sin(a * 2 + k * 9 - t * .6F));
                g[i][j] = p.add(.25 * k * sin(t * .09F + k * 4) + cos(a) * out, k * h, .25 * k * cos(t * .08F + k * 3) + sin(a) * out);
            }
        }
        skin(c, g, true, false, 1, look.fade(.95F), (i, j) -> Math.max(i == rows ? .5F : 0, .5F * smooth(.2F, 1, sin(j * TWO_PI / m * 2 + i * .8F - t * .75F))));
        for (int j = 0; j < 2; j++) {
            float turn = j * PI;
            foam(c, line(28, u -> { float r = (r0 + (r1 - r0) * (float) Math.pow(u, 1.7)) * 1.12F, a = turn + u * 9 + t * .4F; return p.add(.25 * u * sin(t * .09F + u * 4) + cos(a) * r, u * h, .25 * u * cos(t * .08F + u * 3) + sin(a) * r); }), .1F, .6F * look.alpha);
        }
    }

    /** A standing wall of it across {@code d}, {@code w} wide and {@code h} high. */
    static void wall(Canvas c, Vec3 p, Vec3 d, float w, float h, float t, boolean ice, Look look) {
        if (h < .05F || look.alpha < .02F || !c.soft()) return;
        Vec3 s = new Vec3(-d.z, 0, d.x);
        int m = minimal() ? 10 : 20, rows = 9;
        for (float z : new float[] {.16F, -.16F}) {
            Vec3[][] g = new Vec3[rows + 1][m + 1];
            for (int i = 0; i <= rows; i++) for (int j = 0; j <= m; j++) {
                float u = j / (float) m * 2 - 1, k = i / (float) rows, y = k * h * (1 - .18F * u * u * u * u) * (1 + .05F * sin(j * 1.2F + t * .2F) * k);
                float b = -.35F * u * u * w / 4 + (z + .25F * (1 - k) * Math.signum(z)) * (1 - (float) Math.pow(Math.abs(u), 6) * .8F) + .06F * sin(k * 8 + t * .35F + j * .5F);
                g[i][j] = p.add(d.scale(b)).add(s.scale(u * w / 2)).add(0, .02 + y, 0);
            }
            skin(c, g, false, true, 1, look.fade(z < 0 ? .6F : .82F), (i, j) -> i == rows ? .95F : i == 0 ? .6F : i == rows - 1 ? .3F : (ice ? .15F : 0) + (sin(j * 2.3F + sin(i * .7F + t * .3F) * 2) > .93F ? .45F : 0));
        }
        wet(c, p, w * .6F, .4F * look.alpha);
    }

    /** What is round a waist: {@code n} ropes of it, {@code k} how much of it is home. */
    static void belt(Canvas c, Vec3 waist, float round, float t, float k, int n, float thick, boolean fish, Look look) {
        if (k < .02F || !c.soft()) return;
        for (int i = 0; i < n; i++) {
            float tilt = n == 1 ? .1F : (i - (n - 1) / 2F) * .42F, r = round + .05F * i, ph = t * .13F * (i % 2 == 0 ? 1 : -1) + i * 2, seed = i;
            rope(c, line(minimal() ? 16 : 30, u -> {
                        float a = ph + u * TWO_PI * Math.min(1, k * 1.05F);
                        return waist.add(cos(a) * r, .03 * seed + sin(a + seed) * r * tilt + .04 * sin(a * 3 + t * .2F), sin(a) * r);
                    }), u -> thick * (.35F + .65F * sin(clamp(u * 6, 0, 1) * HALF_PI) * sin(clamp((1 - u) * 6, 0, 1) * HALF_PI)) * (.6F + .4F * k), t + i * 9, 0, look);
        }
        if (fish) for (int i = 0; i < 5; i++) { float a = t * .13F + i * 1.26F; fish(c, waist.add(cos(a) * (round + .13), .12 * sin(a * 2 + i), sin(a) * (round + .13)), a + HALF_PI, .12F, t + i * 4, look.alpha * k); }
    }
}
