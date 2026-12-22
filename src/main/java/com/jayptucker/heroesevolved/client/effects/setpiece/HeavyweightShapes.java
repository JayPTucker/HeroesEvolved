package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.on;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.face;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.quad;
import static net.minecraft.util.Mth.*;

/**
 * What Heavyweight is drawn with, and nothing else. Slate is weight, pressing down: one square slab for each weight,
 * stacked up behind a blow and landing one after another. Chalk is the hands and the plan: broad rough strokes, and a palm
 * print on whatever is held. Bruise is what gives way: the gaps between tiles of ground tipped in round a dent. Nothing
 * glows at rest, nothing is a ring of air, and no stone moves that a hand, a shoulder or a foot didn't move.
 */
final class HeavyweightShapes {
    static final float[] SLATE = {.3F, .345F, .42F}, SLATE_D = {.13F, .155F, .2F}, SLATE_L = {.46F, .51F, .59F};
    static final float[] CHALK = {.96F, .95F, .91F}, CHALK_D = {.72F, .71F, .68F};
    static final float[] BRUISE = {.33F, .05F, .3F}, BRUISE_L = {.62F, .13F, .56F}, EARTH = {.42F, .31F, .22F}, HOT = {1, .82F, .55F};

    private HeavyweightShapes() {}

    // ---- Small helpers

    /** How light the chalk and the dust are: they are lit by the day like anything else, and never glow at night. */
    static float day(Canvas c) { return .5F + .5F * smooth(.2F, .9F, c.daylight); }
    static float[] dim(Canvas c, float[] col) { return mul(col, day(c)); }
    /** Dust in the air has nothing of its own to show at night: darker than the chalk that marks a place. */
    static float[] dusk(Canvas c, float[] col) { return mul(col, .3F + .7F * smooth(.2F, .9F, c.daylight)); }
    static float[] mul(float[] col, float k) { return new float[]{Math.min(1, col[0] * k), Math.min(1, col[1] * k), Math.min(1, col[2] * k)}; }
    static float unit(float v) { return Math.clamp(v, 0, 1); }
    /** Smooth noise along x, 0 to 1. */
    static float noise(int seed, float x) { int i = floor(x); float f = x - i, k = f * f * (3 - 2 * f); return hash(seed, i) * (1 - k) + hash(seed, i + 1) * k; }
    /** Three ways at right angles: y along {@code y}, x as near {@code x} as it can be. */
    static Vec3[] frame(Vec3 y, @Nullable Vec3 x) {
        y = norm(y);
        Vec3 f = x == null ? Vec3.ZERO : x.subtract(y.scale(x.dot(y)));
        if (f.lengthSqr() < 1e-6) f = Math.abs(y.y) < .9 ? y.cross(UP) : new Vec3(1, 0, 0).subtract(y.scale(y.x));
        f = f.normalize();
        return new Vec3[]{f, y, f.cross(y)};
    }
    static Vec3 put(Vec3 at, Vec3[] m, double x, double y, double z) { return new Vec3(at.x + m[0].x * x + m[1].x * y + m[2].x * z, at.y + m[0].y * x + m[1].y * y + m[2].y * z, at.z + m[0].z * x + m[1].z * y + m[2].z * z); }
    static BlockState state(int id) { BlockState s = Block.stateById(id); return s.isAir() ? Blocks.STONE.defaultBlockState() : s; }

    /** The top of the ground at this spot, near {@code y}; {@code y} itself if there is none within a block and a half. */
    static double groundY(Canvas c, double x, double y, double z) {
        BlockPos.MutableBlockPos at = BlockPos.containing(x, y + 1.05, z).mutable();
        for (int i = 0; i < 4; i++, at.move(Direction.DOWN)) {
            var shape = c.level.getBlockState(at).getCollisionShape(c.level, at);
            if (!shape.isEmpty()) { double top = at.getY() + shape.max(Direction.Axis.Y); return Math.abs(top - y) <= 1.6 ? top : y; }
        }
        return y;
    }
    static Vec3 laid(Canvas c, double x, double y, double z) { return new Vec3(x, groundY(c, x, y, z), z); }

    // ---- Slate: weight made visible

    /** One slab: a square of slate lying across {@code axis}, chalk rubbed off along its edges. {@code s} half its width, {@code th} half its thickness, {@code k} how much of it is there. */
    static void slab(Canvas c, Vec3 at, Vec3 axis, @Nullable Vec3 x, double s, double th, float k) {
        // One that is right in front of the eyes is not drawn across all of them.
        k *= smooth((float) s * .85F, (float) s * .85F + .55F, (float) at.distanceTo(c.camera()));
        if (k <= .03F || c.glow()) return;
        s *= .55 + .45 * k; th *= k;
        Vec3[] m = frame(axis, x);
        if (c.solid()) {
            Vec3[] p = new Vec3[8];
            for (int i = 0; i < 8; i++) p[i] = put(at, m, (i & 1) == 0 ? -s : s, (i & 2) == 0 ? -th : th, (i & 4) == 0 ? -s : s);
            float[] top = mul(SLATE, 1.08F), low = mul(SLATE, .8F);
            face(c, p[2], p[6], p[7], p[3], top); face(c, p[0], p[1], p[5], p[4], low);
            face(c, p[1], p[3], p[7], p[5], SLATE); face(c, p[0], p[4], p[6], p[2], SLATE);
            face(c, p[4], p[5], p[7], p[6], mul(SLATE, .92F)); face(c, p[0], p[2], p[3], p[1], mul(SLATE, .92F));
            return;
        }
        // Rubbed chalk along the edge of the face that is seen, and scuffs across it.
        double y = m[1].dot(c.camera().subtract(at)) > 0 ? th + .006 : -th - .006, w = Math.min(.09, s * .17);
        float[] chalk = dim(c, CHALK);
        int seed = (int) Math.round(s * 100);
        for (int i = 0; i < 4; i++) {
            int rx = i == 0 ? 1 : i == 2 ? -1 : 0, rz = i == 1 ? 1 : i == 3 ? -1 : 0, n = 5;
            for (int j = 0; j < n; j++) {
                double v0 = -s + 2 * s * j / n, v1 = -s + 2 * s * (j + 1) / n, in = w * (.6 + .8 * hash(seed + i * 7, j));
                float a0 = .9F * k * (.35F + .65F * hash(seed + i * 9, j)), a1 = .9F * k * (.35F + .65F * hash(seed + i * 9, j + 1));
                quad(c, put(at, m, rx * s - rz * v0, y, rz * s + rx * v0), put(at, m, rx * s - rz * v1, y, rz * s + rx * v1),
                        put(at, m, rx * (s - in) - rz * v1 * .97, y, rz * (s - in) + rx * v1 * .97), put(at, m, rx * (s - in) - rz * v0 * .97, y, rz * (s - in) + rx * v0 * .97), chalk, a0, a1, .06F * k, .06F * k);
            }
        }
        for (int i = 0; i < 4; i++) {
            double sx = (hash(seed + 31, i) - .5) * 1.3 * s, sz = (hash(seed + 32, i) - .5) * 1.3 * s, l = s * (.16 + .24 * hash(seed + 33, i)), q = s * .04;
            quad(c, put(at, m, sx - l, y, sz - l * .5 - q), put(at, m, sx + l, y, sz + l * .5 - q), put(at, m, sx + l, y, sz + l * .5 + q), put(at, m, sx - l, y, sz - l * .5 + q), chalk, 0, .24F * k, .24F * k, 0);
        }
    }
    /** A stack's numbers: half width, half thickness, from how far off each comes, ticks between two, how long they stay. */
    record Pile(double s, double th, double from, float every, float hold) {}
    /**
     * {@code n} slabs run up behind a blow at {@code at} along {@code dir}, and land one after another from {@code t0}, each
     * pressing what is under it a step further. Then they break up into chalk.
     */
    static void stack(Canvas c, Vec3 at, Vec3 dir, int n, float t0, float t, Pile o) {
        if (n <= 0) return;
        n = Math.min(n, 9);
        dir = norm(dir);
        double gap = o.th * (Math.abs(dir.y) > .8 ? 2.05 : 2.35);
        float run = 4.5F, end = t0 + (n - 1) * o.every;
        for (int i = 0; i < n; i++) {
            float e = t - t0 - i * o.every;
            if (e < -run) continue;
            double off = e < 0 ? o.from * (1 + .16 * i) * (1 - Math.pow(1 + e / run, 2.2)) : 0, push = 0;
            for (int j = i + 1; j < n; j++) push = Math.max(push, fade(e - (j - i) * o.every, 3, .2F, 2.6F) * .05);
            float br = smooth(end + o.hold, end + o.hold + 5, t), k = smooth(-run, -run * .35F, e) * (1 - br);
            slab(c, at.add(dir.scale(-(o.th + gap * i + off) + push)), dir, null, o.s * (1 + .05 * i) * (1 + .1 * fade(e, 3, .2F, 2.6F)), o.th, k);
        }
        if (!c.soft()) return;
        // The chalk each one shakes off as it lands, thrown out flat across the blow.
        Vec3[] b = across(dir);
        float[] col = dim(c, CHALK);
        for (int i = 0; i < n; i++) {
            float e = t - t0 - i * o.every;
            if (e < 0 || e > 9) continue;
            double r0 = o.s * .95, r1 = o.s * (1.05 + 1.5 * easeOut(e / 9));
            float al = .5F * (1 - e / 9);
            Vec3 ctr = at.add(dir.scale(-o.th - gap * i));
            for (int j = 0; j < 12; j++) {
                double g = (j + .5 * hash(81 + i, j)) / 12 * TWO_PI, w = .12 + .16 * hash(82 + i, j), far = r0 + (r1 - r0) * (.6 + .6 * hash(83 + i, j));
                quad(c, on(ctr, b, g - w, r0), on(ctr, b, g + w, r0), on(ctr, b, g + w * .6, far), on(ctr, b, g - w * .6, far), col, al, al, 0, 0);
            }
        }
    }
    /** Slabs that ride behind something on its way: {@code n} of them, one behind another. */
    static void riders(Canvas c, Vec3 at, Vec3 dir, int n, float k, double s) {
        dir = norm(dir);
        for (int i = 0; i < Math.min(n, 6); i++) slab(c, at.add(dir.scale(-.62 - .3 * i)), dir, null, s * (1 + .04 * i), .065, k * (1 - .06F * i));
    }
    /** What a struck body shows: a bruise spreading on the side it was hit, and chalk knocked off it. */
    static void smack(Canvas c, Vec3 at, Vec3 dir, float e, float size, int seed) {
        if (e < 0 || e > 14 || !c.soft()) return;
        dir = norm(dir);
        c.disc(at.subtract(dir.scale(.24 * size)), dir, .58F * size * (.6F + .4F * easeOut(e / 4)), dim(c, BRUISE), .85F * (1 - e / 14), 0);
        puff(c, at.subtract(dir.scale(.12 - .05 * e)), .5F * size + .05F * e, .5F * (1 - e / 14), seed, CHALK_D);
    }

    // ---- Dust: chalk and earth in the air

    /** A soft puff (a few overlapping, so it has a shape). */
    static void puff(Canvas c, Vec3 at, float r, float a, int seed, float[] col) {
        if (!c.soft() || a <= .003F) return;
        col = dusk(c, col);
        // The bigger it is the more small ones it is made of, thick here and thin there: one big soft ball is a light, not dust.
        int n = 5 + Math.clamp(Math.round((r - .25F) * 16), 0, 15);
        float each = n > 7 ? .5F : 1;
        for (int i = 0; i < n; i++) {
            double g = hash(seed, i) * TWO_PI, q = (n > 7 ? 1 : .5) * r * Math.sqrt(hash(seed, i + 29));
            c.glow(at.add(Math.cos(g) * q, (hash(seed, i + 60) - .4) * r * (n > 7 ? 1.1 : .6), Math.sin(g) * q), r * each * (.45F + .55F * hash(seed, i + 90)), col, a * (.3F + .5F * hash(seed, i + 120)));
        }
    }
    /** Knocked into the air round a spot: a low ragged crown that opens out, and hangs. {@code dir}: thrown mostly that way. */
    static void crown(Canvas c, Vec3 at, float r, float h, float e, float life, float a, float earth, int seed, @Nullable Vec3 dir) {
        if (!c.soft() || e < 0 || e > life) return;
        int n = Math.clamp(Math.round(r * 12), 16, 60);
        float[] col = mix(CHALK_D, EARTH, earth);
        float day = .3F + .7F * smooth(.2F, .9F, c.daylight);
        for (int sh = 0; sh < 3; sh++) {
            float d = e - sh * 1.4F;
            if (d < 0) continue;
            float big = r * (.35F + (1 - .2F * sh) * easeOut(d / (life * .55F))), hh = h * (1 - .16F * sh) * Math.min(1, d / 3.2F) * (1 - .55F * smooth(5, life, d));
            float al = a * (sh == 0 ? 1 : sh == 1 ? .7F : .5F) * smooth(0, 1.2F, d) * (1 - smooth(life * .3F, life, d));
            for (int i = 0; i < n; i++) {
                float[] k = new float[2], w = new float[2];
                Vec3[] low = new Vec3[2], mid = new Vec3[2], top = new Vec3[2];
                for (int s = 0; s < 2; s++) {
                    int j = (i + s) % n;
                    float th = (float) j / n * TWO_PI, cx = cos(th), cz = sin(th);
                    w[s] = .45F + .55F * noise(seed + sh, j * .9F) + .35F * noise(seed + 9 + sh, j * 2.3F);
                    k[s] = dir == null ? 1 : Math.clamp(.6F + .75F * (float) (cx * dir.x + cz * dir.z), 0, 1.2F);
                    double q = big * (dir == null ? 1 : .5 + .5 * k[s]) * (.72 + .5 * noise(seed + 31 + sh, j * .55F)), tall = hh * w[s] * Math.min(1.1, k[s]);
                    // Nothing goes up evenly: here a lot of it, there none, or it is a ring drawn on the ground.
                    k[s] *= smooth(.3F, .62F, noise(seed + 41 + sh, j * .42F) + .12F * hash(seed + 51 + sh, j));
                    low[s] = at.add(cx * q * .9, .02, cz * q * .9); mid[s] = at.add(cx * q * 1.1, .02 + tall * .45, cz * q * 1.1); top[s] = at.add(cx * q * 1.22, .02 + tall, cz * q * 1.22);
                }
                quad(c, low[0], low[1], mid[1], mid[0], mul(col, .86F * day), al * .1F * k[0], al * .1F * k[1], al * k[1], al * k[0]);
                quad(c, mid[0], mid[1], top[1], top[0], mul(col, 1.04F * day), al * k[0], al * k[1], 0, 0);
            }
        }
    }
    static void crown(Canvas c, Vec3 at, float r, float h, float e, float life, float a, int seed) { crown(c, at, r, h, e, life, a, .25F, seed, null); }

    /** Pieces of {@code of} thrown off a struck spot: they fly, come down on the ground and lie there. */
    static void clods(Canvas c, Vec3 at, int n, float e, BlockState of, double out, double up, float size, int seed, @Nullable Vec3 dir) {
        if (!c.solid() || e < 0 || e > 34) return;
        if (AuroraShapes.minimal()) n = n / 2;
        for (int i = 0; i < n; i++) {
            double g = hash(seed, i) * TWO_PI, sp = out * (.35 + hash(seed, i + 40)), vy = up * (.5 + .7 * hash(seed, i + 80));
            float s = size * (.5F + hash(seed, i + 120)) * (1 - smooth(24, 34, e));
            Vec3 v = new Vec3(Math.cos(g) * sp, 0, Math.sin(g) * sp).add(dir == null ? Vec3.ZERO : dir.scale(sp * 1.6));
            double T = 2 * vy / .06, q = Math.min(e, T);
            Vec3 p = at.add(v.x * q, vy * q - .03 * q * q, v.z * q);
            if (e >= T) p = laid(c, p.x, at.y, p.z).add(0, s * .9, 0);
            c.block(of, p, s, s, s, (float) (i + q * .3), (float) (q * .24) * (i % 2 == 0 ? 1 : -1), 0);
        }
    }
    /** What a heavy foot leaves: a square of slate pressed flat, and dust squeezed out from under it. */
    static void footfall(Canvas c, Vec3 at, float w, float e) {
        if (e < 0 || e > 16 || w <= 0) return;
        slab(c, at.add(0, .035, 0), UP, null, .2 + .05 * w, .022, 1 - smooth(7, 14, e));
        crown(c, at, .3F + .13F * w, .12F + .05F * w, e, 13, .34F + .05F * w, 3);
    }

    // ---- Chalk: the plan, and what is held

    /** A stroke along these points on the plane whose normal is {@code n}: broad, rough, broken by the grain under it. */
    static void stroke(Canvas c, List<Vec3> pts, double w, float a, Vec3 n, int seed) {
        if (!c.soft() || a <= .003F || pts.size() < 2) return;
        float[] col = dim(c, CHALK);
        int size = pts.size(), strands = 4;
        Vec3[] at = new Vec3[size], side = new Vec3[size];
        float[] run = new float[size];
        for (int i = 0; i < size; i++) {
            Vec3 d = pts.get(Math.min(size - 1, i + 1)).subtract(pts.get(Math.max(0, i - 1)));
            side[i] = norm(d.cross(n)); at[i] = pts.get(i).add(n.scale(.035));
            run[i] = i == 0 ? 0 : run[i - 1] + (float) pts.get(i).distanceTo(pts.get(i - 1));
        }
        float whole = run[size - 1];
        for (int s = 0; s < strands; s++) {
            double u0 = ((double) s / strands * 2 - 1) * w, u1 = ((s + 1.0) / strands * 2 - 1) * w;
            float edge = 1 - .45F * Math.abs((s + .5F) / strands * 2 - 1), was = 0;
            for (int i = 0; i < size; i++) {
                float grain = noise(seed + s * 7, run[i] * 7) * .7F + noise(seed + s * 13, run[i] * 19) * .5F;
                float f = a * edge * unit(grain * 1.45F - .08F) * smooth(0, .18F, run[i] + .02F) * smooth(0, .18F, whole - run[i] + .02F);
                if (i > 0) quad(c, at[i - 1].add(side[i - 1].scale(u0)), at[i].add(side[i].scale(u0)), at[i].add(side[i].scale(u1)), at[i - 1].add(side[i - 1].scale(u1)), col, was, f, f, was);
                was = f;
            }
        }
    }
    /** From {@code a} to {@code b} along the ground. */
    static void line(Canvas c, Vec3 a, Vec3 b, double w, float alpha, int seed) {
        if (!c.soft() || alpha <= .003F) return;
        int n = Math.clamp((int) Math.ceil(a.distanceTo(b) * 4), 2, 90);
        List<Vec3> pts = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) { Vec3 p = a.lerp(b, (double) i / n); pts.add(laid(c, p.x, p.y, p.z)); }
        stroke(c, pts, w, alpha, UP, seed);
    }
    /**
     * Round a spot, {@code k} of the way: chalked by hand in short pulls, the way a floor is marked out, with gaps between
     * them, no two on quite the same line and each bent its own way. Never a clean circle.
     */
    static void ring(Canvas c, Vec3 at, double r, float k, double w, float a, float from, int seed) {
        if (!c.soft() || k <= .02F || a <= .003F) return;
        int pulls = Math.clamp((int) Math.round(r * 1.7) + 4, 5, 13);
        for (int p = 0; p < pulls; p++) {
            float a0 = (p + .16F * hash(seed + 61, p)) / pulls, a1 = Math.min(k, (p + .6F + .3F * hash(seed + 62, p)) / pulls);
            if (a1 - a0 < .01F) continue;
            double r0 = r * (.975 + .06 * hash(seed + 63, p)), r1 = r * (.975 + .06 * hash(seed + 64, p));
            int n = Math.clamp((int) Math.ceil(r * 20 * (a1 - a0)), 4, 40);
            List<Vec3> pts = new ArrayList<>(n + 1);
            for (int i = 0; i <= n; i++) {
                float q = (float) i / n, th = from + (a0 + (a1 - a0) * q) * TWO_PI;
                double rr = r0 + (r1 - r0) * q;
                pts.add(laid(c, at.x + cos(th) * rr, at.y, at.z + sin(th) * rr));
            }
            stroke(c, pts, w * (.75 + .5 * hash(seed + 65, p)), a * (.8F + .2F * hash(seed + 66, p)), UP, seed + p * 11);
        }
    }
    /** Six short strokes round a spot, all pointing in: {@code r} how far out they are. They close on it as the time runs out. */
    static void ticks(Canvas c, Vec3 at, double r, double len, double w, float a, float from, int seed) {
        if (!c.soft() || a <= .003F) return;
        for (int i = 0; i < 6; i++) {
            double th = from + (i + .16 * hash(seed, i)) / 6 * TWO_PI, in = Math.max(.12, r), out = in + len * (.8 + .4 * hash(seed + 1, i));
            line(c, at.add(Math.cos(th) * in, 0, Math.sin(th) * in), at.add(Math.cos(th + .04) * out, 0, Math.sin(th + .04) * out), w, a, seed + i * 5);
        }
    }
    /** Two strokes crossed on the spot where something is going to land. */
    static void cross(Canvas c, Vec3 at, double s, float k, float a) {
        if (!c.soft() || k <= 0) return;
        Vec3 p = at.add(-s, 0, -s), q = at.add(s, 0, -s);
        line(c, p, p.lerp(at.add(s, 0, s), unit(k * 2)), .13, a, 3);
        if (k > .5F) line(c, q, q.lerp(at.add(-s, 0, s), unit(k * 2 - 1)), .13, a, 9);
    }
    /** A palm print on a surface: where, its normal, which way the fingers point. What has it on is held. */
    static void palm(Canvas c, Vec3 at, Vec3 n, Vec3 up, double s, float a) {
        if (!c.soft() || a <= .003F) return;
        Vec3[] m = frame(n, up);
        float[] col = dim(c, CHALK);
        finger(c, at, m, s, 0, -.5, 0, .12, .34, .4, a * .92F, col);
        double[][] f = {{-.31, .62, -.1}, {-.11, .78, -.03}, {.1, .76, .04}, {.31, .58, .12}};
        for (double[] q : f) finger(c, at, m, s, q[0], .17, q[0] + q[2], .17 + q[1], .085, .075, a, col);
        finger(c, at, m, s, .36, -.28, .72, .12, .1, .08, a, col);
    }
    private static void finger(Canvas c, Vec3 at, Vec3[] m, double s, double x0, double y0, double x1, double y1, double w0, double w1, float a, float[] col) {
        double l = Math.hypot(x1 - x0, y1 - y0), dx = (y1 - y0) / l, dy = (x0 - x1) / l;
        // m[0] is the way the fingers point, m[2] across the hand.
        quad(c, put(at, m, (y0 - dy * w0) * s, .03, (x0 - dx * w0) * s), put(at, m, (y1 - dy * w1) * s, .03, (x1 - dx * w1) * s), put(at, m, (y1 + dy * w1) * s, .03, (x1 + dx * w1) * s), put(at, m, (y0 + dy * w0) * s, .03, (x0 + dx * w0) * s), col, a, a * .85F, a * .85F, a);
    }

    // ---- The ground: pressed in, never dug

    /** One block of the real ground near a dent: where its top is, what it is, and how far from the middle. */
    private record Tile(double x, double top, double z, BlockState state, float rr, int id) {}
    private static final Map<Object, List<Tile>> TILES = new WeakHashMap<>();
    private static List<Tile> tiles(Canvas c, Object key, Vec3 at, double r) {
        return TILES.computeIfAbsent(key, k -> {
            List<Tile> out = new ArrayList<>();
            int far = (int) Math.ceil(r * 1.6), cx = floor(at.x), cz = floor(at.z);
            for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
                double px = cx + x + .5, pz = cz + z + .5, rr = Math.hypot(px - at.x, pz - at.z) / r;
                int id = (cx + x) * 31 + (cz + z) * 17;
                if (rr > 1.55 || r > 5 && rr < .72 && hash(id, 5) > 3.2 / r) continue;
                BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos(cx + x, floor(at.y + .55), cz + z);
                for (int i = 0; i < 3; i++, cell.move(Direction.DOWN)) {
                    BlockState s = c.level.getBlockState(cell);
                    if (!s.isCollisionShapeFullBlock(c.level, cell)) continue;
                    if (!s.hasBlockEntity() && c.level.getBlockState(cell.above()).getCollisionShape(c.level, cell.above()).isEmpty()) out.add(new Tile(px, cell.getY() + 1, pz, s, (float) rr, id));
                    break;
                }
            }
            return out;
        });
    }
    /** How far {@code n} landings, {@code every} ticks apart, have pressed it, 0 to 1: each step bites and settles. */
    static float pressed(float t, int n, float every, float rr) {
        float k = 0;
        for (int i = 0; i < n; i++) { float e = t - i * every - rr * 1.6F; if (e > 0) k += (1 - (float) Math.exp(-e * 1.5)) * (1 + .35F * (float) Math.exp(-e * .55) * cos(e * 1.5F)) / n; }
        return k;
    }
    /**
     * A dent, over the real ground and never in it: its middle stays where it was and everything round it stands up and tips
     * in, block by block, with bruise in the gaps. {@code k} how far it is pressed, {@code gone} how far it has filled in.
     */
    static void dent(Canvas c, Object key, Vec3 at, double r, float t, int n, float every, float gone, boolean hot, boolean jumps) { dent(c, key, at, r, t, n, every, gone, hot, jumps, (float) Math.min(.62, .15 + .07 * r)); }
    /** The same, its lip standing {@code lip} high. */
    static void dent(Canvas c, Object key, Vec3 at, double r, float t, int n, float every, float gone, boolean hot, boolean jumps, float lip) {
        float out = 1 - gone;
        if (out <= .01F) return;
        if (c.solid()) {
            for (Tile q : tiles(c, key, at, r)) {
                float k = pressed(t, n, every, q.rr) * smooth(0, .45F, out * 1.45F - q.rr * .28F);
                if (jumps) k += .9F * fade(t - 2 - q.rr * 5, 9, 3, 6);
                if (k <= .02F) continue;
                // Up to the lip and a short way down behind it.
                float y = q.rr < 1 ? lip * q.rr * q.rr : lip * cos((q.rr - 1) / .55F * HALF_PI), slope = q.rr < 1 ? 2 * lip * q.rr / (float) r * 1.9F : -lip * 1.3F / (float) r;
                double dx = (q.x - at.x) / Math.max(.3, q.rr * r), dz = (q.z - at.z) / Math.max(.3, q.rr * r);
                float nx = (float) (-slope * dx * k) + (hash(q.id, 1) - .5F) * .3F * k, nz = (float) (-slope * dz * k) + (hash(q.id, 2) - .5F) * .3F * k;
                float up = y * k + (hash(q.id, 3) - .4F) * .1F * k + .012F, s = .5F - .045F * Math.min(1, k * 1.4F), len = length(nx, nz);
                c.block(q.state, new Vec3(q.x, q.top + up - s, q.z), s, s, s, 0, (float) Math.atan2(nz, 1), (float) Math.asin(-nx / len));
            }
            return;
        }
        float k = pressed(t, n, every, .3F) * out;
        if (c.soft()) {
            Vec3 mid = laid(c, at.x, at.y, at.z).add(0, .035, 0);
            float cool = 1 - .55F * smooth(12, 40, t);
            c.disc(mid, UP, (float) r * 1.02F, hot ? mul(HOT, .8F) : dim(c, BRUISE), .92F * unit(k * 1.2F) * cool, .5F * unit(k) * cool);
        } else if (hot && c.glow()) c.glow(at.add(0, .3, 0), (float) r, HOT, .7F * unit(k) * (1 - smooth(4, 26, t)));
    }
    private static float length(float nx, float nz) { return net.minecraft.util.Mth.sqrt(nx * nx + nz * nz + 1); }
    /** A piece of the ground out of its place: what it is, drawn as a block that has come loose. */
    static void lump(Canvas c, BlockState of, Vec3 at, float s, float yaw, float pitch, float roll) { c.block(of, at, s, s, s, yaw, pitch, roll); }

    /** The block under {@code at}, for what flies off it. */
    static BlockState under(Canvas c, Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, at.y - .3, at.z);
        BlockState s = c.level.getBlockState(p);
        return s.isCollisionShapeFullBlock(c.level, p) ? s : Blocks.DIRT.defaultBlockState();
    }
    /** A shadow under something heavy that is coming down: it darkens and closes as it nears. */
    static void shade(Canvas c, Vec3 at, float r, float a) { if (c.soft()) c.disc(at.add(0, .05, 0), UP, r, new float[]{.02F, .02F, .035F}, .7F * a, 0); }
    static int salt(Active a) { return (int) (a.start() * 7 + a.seed() * 31) & 1023; }
}
