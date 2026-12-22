package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientAgedBlocks;
import com.jayptucker.heroesevolved.client.ClientAgedBlocks.Look;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.entropy.EntropyGeometry;
import com.jayptucker.heroesevolved.entropy.EntropyUltimates;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.EntropyShapes.*;
import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Entropy's great ones (docs/entropy.md) and what lies on the ground after them: Handful, the three Supers, Good Soil and
 * Ashfall. Each lays its own stretch of old ground here ({@link ClientAgedBlocks#lay}) from the numbers the server strikes
 * by, so the edge on the ground is exactly where it hits; this adds what it throws up.
 */
final class EntropyGreatArt {
    /** Pieces whose ground has been laid. */
    private static final Set<Active> LAID = Collections.newSetFromMap(new WeakHashMap<>());
    private static final BlockState[] SHOOTS = {Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OAK_SAPLING.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.BIRCH_SAPLING.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState()};

    private EntropyGreatArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case ENT_SOIL -> soil(c, a, t);
            case ENT_ASHFALL -> ashfall(c, a, t);
            case ENT_HANDFUL -> handful(c, a, t);
            case ENT_ULT_EVERYTHING -> everything(c, a, t);
            case ENT_ULT_NOTHING -> nothing(c, a, t);
            case ENT_ULT_GOOD -> good(c, a, t);
            default -> {}
        }
    }
    private static int seed(Active a) { return (int) (a.start() * 31 + (int) (a.origin().x * 13)) & 0xFFFF; }
    /** Once for each piece, however late it is seen (a player walking up to it halfway through gets the rest of it). */
    private static boolean first(Active a, float t) { return t < a.piece().ticks - 20 && LAID.add(a); }

    /** Good Soil: a hundred years of leaves in a second. It goes black and rich, and things come up in it. */
    private static void soil(Canvas c, Active a, float t) {
        double r = a.scale();
        if (first(a, t)) ClientAgedBlocks.lay(Look.SOIL, a.origin(), r + .5, 2, 3, (int) (a.piece().ticks - t), new Vec3(0, 0, 1), p -> new float[]{0, a.piece().ticks - 24 - t});
        if (!c.solid()) return;
        int seed = seed(a);
        float k = light(c, a.origin()), end = 1 - smooth(a.piece().ticks - 26, a.piece().ticks - 4, t);
        for (int i = 0; i < 22; i++) {
            int q = seed + i;
            double turn = hash(q, 1) * 6.28, d = r * .95 * Math.sqrt(hash(q, 2)), x = a.origin().x + Math.cos(turn) * d, z = a.origin().z + Math.sin(turn) * d;
            float up = easeOut((t - 14 - (float) d * 4 - 40 * hash(q, 3)) / 26) * end;
            if (up <= .02F) continue;
            var at = EntropyGeometry.surface(c.level, floor(x), a.origin().y + .5, floor(z), 2, 3);
            if (at == null) continue;
            float s = .3F * up;
            c.block(SHOOTS[(int) (hash(q, 4) * SHOOTS.length) % SHOOTS.length], new Vec3(x, at.getY() + 1 + s, z), s, s, s, hash(q, 5) * 6.28F, 0, .06F * sin(t * .07F + i));
        }
        for (int i = 0; i < 40; i++) {
            int q = seed + 100 + i;
            double turn = hash(q, 1) * 6.28, d = r * Math.sqrt(hash(q, 2));
            falls(c, a.origin().add(Math.cos(turn) * d, .05, Math.sin(turn) * d), new Vec3(0, .05 + .05 * hash(q, 3), 0), t - (float) d * 2.2F, .035 * (1 - smooth(18, 30, t - (float) d * 2.2F)), FALLS, a.origin().y, pick(i % 3 == 0 ? LEAVES : EARTHS, q, 4), k, q);
        }
    }

    /** Ashfall: a fistful thrown up, and it comes down over all of it for as long as it comes. */
    private static void ashfall(Canvas c, Active a, float t) {
        double r = a.scale();
        int life = a.piece().ticks;
        if (first(a, t)) ClientAgedBlocks.lay(Look.ASH, a.origin(), r + .5, 2, 3, (int) (life - t), new Vec3(0, 0, 1), p -> new float[]{0, life - 24 - t});
        if (!c.solid()) return;
        int seed = seed(a);
        float k = light(c, a.origin());
        Vec3 top = a.origin().add(0, 5.2, 0);
        // The throw.
        for (int i = 0; i < 40; i++) {
            float e = unit((t - 4 * hash(seed, i)) / 11);
            if (e <= 0 || e >= 1) continue;
            Vec3 to = flat(top, r * Math.sqrt(hash(seed + 1, i)), hash(seed + 2, i) * 6.28, 0);
            flake(c, a.target().lerp(to, e).add(0, .8 * Math.sin(Math.PI * e), 0), .05, t, false, pick(GREYS, seed, i), k, seed + i);
        }
        float on = smooth(8, 20, t) * (1 - smooth(life - 40, life - 12, t));
        for (int i = 0, m = steps(c, a.origin(), 260); i < m; i++) {
            int q = seed + 300 + i;
            if (hash(q, 9) > on) continue;
            float fall = 46 + 26 * hash(q, 1), at = (t + fall * hash(q, 2)) % fall / fall;
            int round = (int) ((t + fall * hash(q, 2)) / fall);
            double turn = hash(q, 3 + round * 11) * 6.28, d = r * Math.sqrt(hash(q, 4 + round * 11)), sway = .16 * Math.sin(t * .09 + i);
            flake(c, a.origin().add(Math.cos(turn) * d + sway, 5.2 * (1 - at) + .03, Math.sin(turn) * d + .1 * Math.cos(t * .07 + i * 2)), .045 * Math.min(1, at * 6), t * .35F + i, false, pick(GREYS, q, 5), k, q);
        }
    }

    // ---- Handful

    /** A point of the hand's outline: across and along it, in shares of its size. */
    private static Vec3 spot(Vec3 at, Vec3 way, double size, int finger, double angle, double grow) {
        double[] f = HAND[finger];
        double u = Math.cos(angle) * (f[2] + grow), v = Math.sin(angle) * (f[3] + grow), cs = Math.cos(f[4]), sn = Math.sin(f[4]), across = f[0] + u * cs - v * sn, along = f[1] + u * sn + v * cs;
        Vec3 side = new Vec3(-way.z, 0, way.x);
        return at.add(side.scale(across * size)).add(way.scale(along * size));
    }
    private static void handful(Canvas c, Active a, float t) {
        double s = a.scale();
        Vec3 at = a.origin(), way = a.facing();
        int seed = seed(a), life = HANDFUL_SINK + HANDFUL_HOLD + 30;
        if (first(a, t)) ClientAgedBlocks.lay(Look.HAND, at, s * 1.35, 4, 5, (int) (life + 40 - t), way, p -> {
            double dx = p.getX() + .5 - at.x, dz = p.getZ() + .5 - at.z, along = (dx * way.x + dz * way.z) / s, across = (-dx * way.z + dz * way.x) / s;
            return EntropyGeometry.hand(across, along, .2) < 0 ? null : new float[]{0, life + 20 - t};
        });
        if (!c.solid()) return;
        float k = light(c, at);
        // As it fills, and as it goes down: grit off the edge of it.
        for (int i = 0, m = steps(c, at, 190); i < m; i++) {
            int q = seed + i, f = i % HAND.length;
            double angle = hash(q, 1) * 6.28;
            Vec3 p = spot(at, way, s, f, angle, .02);
            boolean inside = false;
            for (int g = 0; g < HAND.length && !inside; g++) inside = g != f && within(p, at, way, s, g);
            if (inside) continue;
            Vec3 out = p.subtract(spot(at, way, s, f, angle, -.1)).normalize();
            float e = t - HANDFUL_SINK - 3 * hash(q, 2);
            if (e >= 0 && e < 34) falls(c, p, out.scale(.04 + .08 * hash(q, 3)).add(0, .08 + .12 * hash(q, 4), 0), e, .075 * (1 - smooth(20, 34, e)), FALLS * 1.3, p.y, pick(i % 3 == 0 ? GREYS : EARTHS, q, 5), k, q);
            float g = t - (float) (HANDFUL_FILL * handFills(p.subtract(at).dot(way) / s)) - 2 * hash(q, 6);
            if (g >= 0 && g < 16 && t < HANDFUL_SINK) falls(c, p, new Vec3(0, .035, 0), g, .045 * (1 - g / 17), FALLS, p.y, pick(GREENS, q, 7), k, q);
        }
        // The fist: everything in it jumps toward the palm and comes apart.
        float e = t - HANDFUL_SINK - HANDFUL_HOLD - HANDFUL_FIST;
        if (closed(a) >= 0) e = closed(a) >= 1000 ? e : t - closed(a);
        if (e >= 0 && e < 30) {
            for (int i = 0, m = steps(c, at, 110); i < m; i++) {
                int q = seed + 900 + i;
                Vec3 p = spot(at, way, s, i % HAND.length, hash(q, 1) * 6.28, -.12 * hash(q, 2));
                Vec3 v = at.subtract(p).scale(.028).add(0, .16 + .16 * hash(q, 3), 0);
                float w = .1F * (.5F + hash(q, 4)) * (1 - smooth(20, 30, e));
                lump(c, p, v, e, w, w * .7F, w, at.y, pick(EARTHS, q, 5), k, q);
            }
            skirt(c, at, e, s * .8, 90, GREYS, seed + 77);
        }
    }
    /** The tick the fist came down, if it was closed early: 1000 for not known. */
    private static float closed(Active a) { return 1000; }
    private static boolean within(Vec3 p, Vec3 at, Vec3 way, double s, int finger) {
        double dx = p.x - at.x, dz = p.z - at.z, along = (dx * way.x + dz * way.z) / s, across = (-dx * way.z + dz * way.x) / s;
        double[] f = HAND[finger];
        double x = across - f[0], z = along - f[1], cs = Math.cos(f[4]), sn = Math.sin(f[4]), u = (x * cs + z * sn) / f[2], v = (-x * sn + z * cs) / f[3];
        return u * u + v * v < .96;
    }

    // ---- The Supers

    /** The age the edge first gets as far as {@code d}, or on its way back leaves it. */
    private static float reaches(double d, boolean back) {
        double most = 0;
        if (back) { for (float t = EntropyUltimates.EverythingGoes.TICKS; t > 0; t -= .5F) if (EntropyUltimates.EverythingGoes.edge(t) >= d) return t; return EntropyUltimates.EverythingGoes.TICKS; }
        for (float t = 0; t < EntropyUltimates.EverythingGoes.TICKS; t += .5F) { most = EntropyUltimates.EverythingGoes.edge(t); if (most >= d) return t; }
        return -1;
    }
    /** Everything Goes: out over all of it from two hands on the ground, a held breath, and home, and it takes it all with it. */
    private static void everything(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        double r = a.scale();
        int seed = seed(a);
        if (first(a, t)) ClientAgedBlocks.lay(Look.OLD, at, r, 6, 7, (int) (a.piece().ticks - t), a.facing(), true, p -> {
            double d = Vec3.atCenterOf(p).subtract(at).horizontalDistance();
            float in = reaches(d, false);
            return in < 0 ? null : new float[]{in - t, reaches(d, true) - t + 2};
        });
        if (!c.solid()) return;
        double edge = EntropyUltimates.EverythingGoes.edge(t);
        float k = light(c, at), home = reaches(r * .98, true);
        // Out: grit jumping along the front of it.
        for (int i = 0, m = steps(c, at, 220); i < m; i++) {
            int q = seed + i;
            double turn = hash(q, 1) * 6.28, d = r * Math.sqrt(hash(q, 2)) * .98;
            Vec3 p = flat(at, d, turn, 0);
            float e = t - reaches(d, false);
            if (e >= 0 && e < 18) { double low = floorAt(c, p, at.y); falls(c, new Vec3(p.x, low, p.z), new Vec3(Math.cos(turn) * .05, .06 + .05 * hash(q, 3), Math.sin(turn) * .05), e, .06 * (1 - e / 19), FALLS * 1.3, low, pick(i % 3 == 0 ? GREENS : EARTHS, q, 4), k, q); }
        }
        // Home: all of it along the ground, faster the nearer, and up into the hands.
        if (t > home - 4) for (int i = 0, m = steps(c, at, 420); i < m; i++) {
            int q = seed + 1000 + i;
            double turn = hash(q, 1) * 6.28, d = r * (.12 + .86 * Math.sqrt(hash(q, 2)));
            float leaves = reaches(d, true), e = (t - leaves + 3 * hash(q, 3)) / (float) (5 + d * .55);
            if (e < 0 || e > 1) continue;
            Vec3 p = flat(at, d, turn, 0);
            double low = floorAt(c, p, at.y), z = e * e;
            Vec3 on = new Vec3(p.x, low + .1, p.z).lerp(at.add(0, .75, 0), z).add(0, (.25 + .6 * hash(q, 4)) * Math.sin(Math.PI * e), 0);
            flake(c, on, .075 * (1 - .4 * e), t * 1.3F + i, false, pick(i % 4 == 0 ? RUSTS : GREYS, q, 5), k, q);
        }
        if (edge > 0 && t < 26) skirt(c, at, t - 12, 3.4, 60, EARTHS, seed + 5);
    }
    private static double floorAt(Canvas c, Vec3 at, double from) {
        if (c.level == null) return from;
        var p = EntropyGeometry.surface(c.level, floor(at.x), from + .5, floor(at.z), 5, 6);
        return p == null ? from : p.getY() + 1;
    }

    /** How high up the sand starts. */
    private static final double SAND = 5.6;
    /** One run of falling grains: narrow, upright and longer the faster it goes. */
    private static void grain(Canvas c, Vec3 p, Vec3 side, double wide, double tall, float[] col, float k) {
        float[] lit = new float[3];
        c.lit(0, 1, 0, col, lit);
        // Never thinner than can be seen from where it is looked at.
        wide = Math.max(wide, wide > .004 ? .0011 * p.distanceTo(c.camera()) : 0);
        for (int i = 0; i < 3; i++) lit[i] = Math.min(1, lit[i] * k);
        Vec3 l = p.subtract(side.scale(wide)), r = p.add(side.scale(wide)), up = new Vec3(0, tall, 0);
        c.tri(l, r, r.add(up), lit, 1, 1, 1); c.tri(l, r.add(up), l.add(up), lit, 1, 1, 1);
    }

    /** Nothing Lands: old air. It runs down out of the sky as sand all round the whole side of them, thin enough to see through, and nothing gets past it new. */
    private static void nothing(Canvas c, Active a, float t) {
        Vec3 at = a.bound(c) instanceof LivingEntity body ? body.getPosition(c.partial) : a.origin();
        int seed = seed(a), life = a.piece().ticks;
        float on = smooth(2, 16, t) * (1 - smooth(life - 20, life, t));
        double r = a.scale() * easeOut(t / 14);
        if (c.solid()) {
            float k = light(c, at);
            // Sand running down out of the air all the way round, as it runs through an hourglass: thin streams that start, run and give out.
            double high = SAND * easeOut(t / 20);
            for (int s = 0, m = steps(c, at, (int) (a.scale() * 17)); s < m; s++) {
                int q = seed + s * 31;
                float turnOf = (t / (60 + 50 * hash(q, 1)) + hash(q, 2)) % 1, run = smooth(0, .12F, turnOf) * (1 - smooth(.72F, .86F, turnOf)) * on;
                if (run < .02) continue;
                double turn = (s + .8 * hash(q, 3)) / m * 6.2832, top = high * (.72 + .28 * hash(q, 4)), out = r * (.975 + .05 * hash(q, 5));
                Vec3 side = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
                float[] of = pick(hash(q, 6) < .16F ? RUSTS : GREYS, q, 7);
                for (int g = 0; g < 30; g++) {
                    int w = q + 53 * g;
                    double u = (t * (.03 + .006 * hash(w, 7)) + hash(w, 8)) % 1, h = top * (1 - u * u), spread = .03 + .2 * u;
                    // The first of it to come down is the first there is, and the last of it runs out from the top.
                    if (turnOf < .2F && u > turnOf * 5 || turnOf > .72F && u < (turnOf - .72F) * 7) continue;
                    double d = out * Math.sqrt(Math.max(.05, 1 - Math.pow(h / (a.scale() * 1.15), 2))) + spread * (hash(w, 14) + hash(w, 15) - 1);
                    Vec3 p = flat(at, d, turn, 0).add(side.scale(spread * (hash(w, 9) + hash(w, 16) - 1)));
                    grain(c, new Vec3(p.x, at.y + h, p.z), side, (.02 + .028 * hash(w, 10)) * run, (.05 + (.06 + .16 * hash(w, 17)) * u) * run, u < .1 ? VERD_L : g % 3 == 0 ? ASH_L : g % 7 == 0 ? RUST_L : of, k);
                }
                // It hits the ground and hops.
                for (int g = 0; g < 3; g++) {
                    int w = q + 97 * g;
                    float e = (t * .09F + hash(w, 11)) % 1;
                    Vec3 p = flat(at, out + (hash(w, 12) - .5) * .9 * e, turn + (hash(w, 13) - .5) * .06 * e, 0);
                    flake(c, new Vec3(p.x, at.y + .03 + .22 * Math.sin(Math.PI * e), p.z), .035 * run * (1 - .5 * e), t + w, false, of, k, w);
                }
            }
            // And where it comes down: it lies where it fell, block by block, so the line of it is seen from far off and stays put as the bearer walks.
            int far = ceil(r + 1);
            for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
                double cx = floor(at.x) + x + .5, cz = floor(at.z) + z + .5, d = Math.sqrt((cx - at.x) * (cx - at.x) + (cz - at.z) * (cz - at.z));
                if (Math.abs(d - r) > 1.5) continue;
                double low = Double.NaN;
                for (int i = 0; i < 30; i++) {
                    int q = (floor(cx) * 73 + floor(cz) * 179) * 11 + i;
                    double px = cx + hash(q, 1) - .5, pz = cz + hash(q, 2) - .5, off = Math.abs(Math.sqrt((px - at.x) * (px - at.x) + (pz - at.z) * (pz - at.z)) - r);
                    double s = (.035 + .055 * hash(q, 3)) * on * (1 - smooth(.25F, .95F, (float) (off + .5 * hash(q, 4))));
                    if (s < .01) continue;
                    if (Double.isNaN(low)) low = floorAt(c, new Vec3(cx, at.y, cz), at.y);
                    // Heaped along the middle of the line, as sand heaps.
                    double heap = .16 * Math.max(0, 1 - off / .55) * hash(q, 6);
                    flake(c, new Vec3(px, low + .012 + heap, pz), s, i, heap < .03, pick(GREYS, q, 5), k, q);
                }
            }
            skirt(c, at, t, a.scale() * .5, 90, GREYS, seed + 3);
        }
    }

    /** Good as New: the wear comes out of every friend ({@code ENT_DRAW}) and heaps up on the bearer; then it all goes at once. */
    private static void good(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        Vec3 at = body.getPosition(c.partial);
        int seed = seed(a);
        if (!c.solid()) return;
        float k = light(c, at), held = smooth(4, GOOD_TAKES, t) * (1 - smooth(GOOD_GIVES, GOOD_GIVES + 5, t));
        Vec3 r = hand(c, body, true), l = hand(c, body, false);
        for (int i = 0; i < 150; i++) {
            int q = seed + i;
            if (hash(q, 9) > held) continue;
            // It crawls up both arms to the shoulders and turns there, waiting.
            Vec3 palm = i % 2 == 0 ? r : l, top = at.add(0, body.getBbHeight() * .78, 0);
            double u = (hash(q, 1) + t * .012) % 1, turn = t * .22 + hash(q, 2) * 6.28;
            Vec3 p = palm.lerp(top, u);
            Vec3[] b = across(top.subtract(palm));
            flake(c, on(p, b, turn, .19 + .16 * hash(q, 3)), .035 + .03 * hash(q, 5), t + i, false, pick(i % 4 == 0 ? RUSTS : GREYS, q, 4), k, q);
        }
        clump(c, r, .1F * held, t, k, seed); clump(c, l, .1F * held, t, k, seed + 9);
        skirt(c, at, t - GOOD_GIVES - 1, 2.6, 70, GREYS, seed + 3);
    }
    private static void clump(Canvas c, Vec3 at, float s, float t, float k, int seed) { EntropyArt.clump(c, at, s, t, k, GREYS, seed); }
}
