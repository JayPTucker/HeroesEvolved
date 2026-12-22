package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.aged.Ageing;
import com.jayptucker.heroesevolved.entropy.EntropyGeometry;
import com.jayptucker.heroesevolved.entropy.Stuff;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Entropy's shapes: what comes off things as they go old. Everything it draws keeps five rules, so it reads as one power
 * (docs/entropy.md):
 *
 * <ol>
 *   <li><b>Green is going, brown is gone old, grey is done.</b> Verdigris is only ever the creeping edge.</li>
 *   <li><b>The thing itself changes</b> ({@code client/aged}): nothing is laid over it. No clouds, no beams, and nothing shines.</li>
 *   <li><b>It starts at a handprint,</b> and it is always where a hand was.</li>
 *   <li><b>It sags before it falls,</b> and lets go from the struck place outward.</li>
 *   <li><b>What falls is matter:</b> flakes and grit ({@link #flake}) that land, lie there and settle, and go home to the hand
 *       ({@link #home}). Ash is not smoke.</li>
 * </ol>
 */
final class EntropyShapes {
    static final float[] VERD_L = rgb(Ageing.VERD_L), VERD = rgb(Ageing.VERD), VERD_D = rgb(Ageing.VERD_D), RUST_L = rgb(Ageing.RUST_L), RUST = rgb(Ageing.RUST), RUST_D = rgb(Ageing.RUST_D),
            ASH_L = rgb(Ageing.ASH_L), ASH = rgb(Ageing.ASH), ASH_D = rgb(Ageing.ASH_D), EARTH = rgb(Ageing.EARTH), EARTH_L = rgb(Ageing.EARTH_L), EARTH_D = rgb(Ageing.EARTH_D),
            LEAF = rgb(Ageing.LEAF), LEAF_L = rgb(Ageing.LEAF_L), LEAF_D = rgb(Ageing.LEAF_D), WOOD_D = rgb(0x6D5130), PAPER = rgb(0xD9C8A0), PAPER_D = rgb(0xB79A68), IRON = rgb(0xC9CCD2);
    static final float[][] GREYS = {ASH, ASH_L, ASH, ASH_D}, RUSTS = {RUST, RUST_L, RUST_D, RUST}, LEAVES = {LEAF, LEAF_L, LEAF_D, LEAF}, EARTHS = {EARTH, EARTH_L, EARTH_D, EARTH},
            WOODS = {WOOD_D, LEAF, LEAF_D, WOOD_D}, GREENS = {VERD, VERD_D, VERD_L, VERD_D}, PAPERS = {PAPER, PAPER_D, PAPER, LEAF};
    /** How fast a flake falls, in blocks a tick a tick. */
    static final double FALLS = .011;

    private EntropyShapes() {}

    /** What this stuff leaves when it goes. */
    static float[][] left(int stuff) {
        if (stuff < 0 || stuff >= Stuff.values().length) return GREYS;
        return switch (Stuff.values()[stuff]) { case IRON -> RUSTS; case COPPER -> GREENS; case WOOD -> WOODS; case LEATHER, BONE -> LEAVES; case STONE -> EARTHS; default -> GREYS; };
    }

    /** How light it is here, .2 to 1: grit in a cave is dark, and nothing of this shines. */
    static float light(Canvas c, Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, at.y + .3, at.z);
        if (c.level == null || !c.level.hasChunkAt(p)) return 1;
        // On a wall's face as often as not that place is inside the wall, where it is always dark.
        return c.level.getBlockState(p).canOcclude() ? light(c, p) : here(c, p);
    }
    private static float here(Canvas c, BlockPos p) {
        float lamp = c.level.getBrightness(LightLayer.BLOCK, p) / 15F, sky = c.level.getBrightness(LightLayer.SKY, p) / 15F, day = .28F + .72F * c.daylight;
        // lit() already dims by the hour: only what the sky here doesn't reach, and what a lamp gives back, is said here.
        return clamp(Math.max(.12F + .88F * sky, lamp * .95F / day), .12F, 1.6F);
    }

    /** The same for what comes out of a block: the best its own place or any beside it has, since there is no light inside one that hasn't gone yet. */
    static float light(Canvas c, BlockPos in) {
        if (c.level == null || !c.level.hasChunkAt(in)) return 1;
        float best = here(c, in);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) best = Math.max(best, here(c, in.relative(d)));
        return best;
    }

    /** One loose bit of something: {@code s} across, turning by {@code spin}, or lying flat once it is {@code down}. Solid pass. */
    static void flake(Canvas c, Vec3 p, double s, float spin, boolean down, float[] col, float k, int seed) {
        // Never a slab across the view, however close to the eye it passes.
        s = Math.min(s, .035 * Math.sqrt(p.distanceToSqr(c.cx, c.cy, c.cz)));
        if (s < .002) return;
        double yaw = hash(seed, 1) * 6.28 + (down ? 0 : spin * .5), tip = down ? 0 : spin * (.2 + .3 * hash(seed, 2)) + hash(seed, 3) * 6;
        double cy = Math.cos(yaw), sy = Math.sin(yaw), ct = Math.cos(tip), st = Math.sin(tip);
        // Across it, along it, and out of it.
        double ax = cy * s, az = sy * s, bx = -sy * ct * s, by = st * s, bz = cy * ct * s;
        float[] lit = LIT, back = BACK;
        float nx = (float) (sy * st), ny = (float) ct, nz = (float) (-cy * st);
        c.lit(nx, ny, nz, col, lit); c.lit(-nx, -ny, -nz, col, back);
        float[] use = back[1] > lit[1] ? back : lit;
        use[0] = Math.min(1, use[0] * k); use[1] = Math.min(1, use[1] * k); use[2] = Math.min(1, use[2] * k);
        Vec3 a = new Vec3(p.x - ax - bx, p.y - by, p.z - az - bz), b = new Vec3(p.x + ax - bx, p.y - by, p.z + az - bz), d = new Vec3(p.x + ax + bx, p.y + by, p.z + az + bz), e = new Vec3(p.x - ax + bx, p.y + by, p.z - az + bz);
        c.tri(a, b, d, use, 1, 1, 1); c.tri(a, d, e, use, 1, 1, 1);
    }
    private static final float[] LIT = new float[3], BACK = new float[3];

    /** A loose bit {@code e} ticks after it let go of {@code p}: thrown by {@code v}, falling to {@code floor}, and lying where it lands. */
    static void falls(Canvas c, Vec3 p, Vec3 v, float e, double s, double g, double floor, float[] col, float k, int seed) {
        if (e < 0 || s < .002) return;
        double lie = floor + .012 + .02 * hash(seed, 4), y = p.y + v.y * e - g * e * e;
        boolean down = y <= lie;
        double u = down ? Math.min(e, (v.y + Math.sqrt(v.y * v.y + 4 * g * Math.max(0, p.y - floor))) / (2 * g)) : e;
        flake(c, new Vec3(p.x + v.x * u, down ? lie : y, p.z + v.z * u), s, (float) u, down, col, k, seed);
    }

    /** The floor under a spot, looked for within {@code deep} blocks. */
    static double floor(Canvas c, Vec3 at, int deep) {
        if (c.level == null) return at.y - deep;
        BlockPos p = EntropyGeometry.surface(c.level, net.minecraft.util.Mth.floor(at.x), at.y, net.minecraft.util.Mth.floor(at.z), 1, deep);
        return p == null ? at.y - deep : p.getY() + c.level.getBlockState(p).getCollisionShape(c.level, p).max(net.minecraft.core.Direction.Axis.Y);
    }

    static float[] pick(float[][] of, int seed, int i) { return of[Math.min(of.length - 1, (int) (hash(seed, i * 7 + 5) * of.length))]; }

    /** A knock: dust pressed out flat along the struck face, slowing as it goes, and grit off it. No flash and no ring. */
    static void knock(Canvas c, Vec3 at, Vec3 n, float t, double size, float[][] of, int seed) {
        if (t < 0 || t > 26) return;
        Vec3[] b = across(n);
        if (!c.solid()) return;
        float k = light(c, at);
        for (int i = 0, m = steps(c, at, (int) Math.min(44, 22 * size)); i < m && t < 13; i++) {
            float life = 6 + 7 * hash(seed + 51, i), u = t / life;
            if (u >= 1) continue;
            double a = hash(seed + 50, i) * 6.28, r = size * (.06 + (.3 + .55 * hash(seed + 52, i)) * easeOut(u));
            flake(c, on(at.add(n.scale(.05 + .1 * hash(seed + 53, i) * u)), b, a, r), .05 * Math.sqrt(size) * (.5 + hash(seed + 54, i)) * (1 - u * u), t * .5F, false, pick(GREYS, seed + 55, i), k, seed + i);
        }
        double low = floor(c, at, 4);
        int many = steps(c, at, (int) Math.min(40, 16 * size));
        for (int i = 0; i < many; i++) {
            double a = hash(seed, i) * 6.28, out = .05 + .08 * hash(seed + 2, i);
            Vec3 v = n.scale(.02 + .05 * hash(seed + 1, i)).add(on(Vec3.ZERO, b, a, out)).add(0, .03, 0).scale(.6 + .4 * size);
            falls(c, at, v, t, .036 * Math.sqrt(size) * (1 - t / 27), FALLS, low, pick(of, seed, i), k, seed + i);
        }
    }
    static float[] dim(float[] col, float k) { k = clamp(.25F + .75F * k, 0, 1); return new float[]{col[0] * k, col[1] * k, col[2] * k}; }

    /** Dust thrown out low along the ground from something coming down there. */
    static void skirt(Canvas c, Vec3 at, float t, double r, int n, float[][] of, int seed) {
        if (t < 0 || t > 34 || !c.solid()) return;
        float light = light(c, at);
        n = steps(c, at, n);
        for (int i = 0; i < n; i++) {
            double a = hash(seed, i) * 6.28, d = r * (.35 + .75 * hash(seed + 2, i)) * easeOut(t / (14 + 10 * hash(seed + 1, i)));
            double up = .02 + .3 * Math.min(2, r / 1.4) * hash(seed + 1, i) * Math.sin(Math.PI * Math.min(1, t / 13)) * (.4 + hash(seed + 2, i));
            flake(c, flat(at, d, a, up), .045 * Math.min(1.8, Math.sqrt(r)) * (1 - smooth(20, 34, t)), Math.min(t, 13), t > 13, pick(of, seed, i), light, seed + i);
        }
    }

    /** What gave way going back into a hand: the grey coming home. */
    static void home(Canvas c, Vec3 from, Vec3 to, float t, int n, double spread, float[][] of, int seed) {
        if (!c.solid() || t < 0) return;
        float light = light(c, to);
        for (int i = 0; i < n; i++) {
            float q = hash(seed, i), w = hash(seed + 1, i), z = hash(seed + 2, i), e = (t - q * 8) / (9 + 5 * w);
            if (e < 0 || e > 1) continue;
            double k = e * e * (3 - 2 * e);
            Vec3 p = from.add((q - .5) * 2 * spread, (w - .5) * spread, (z - .5) * 2 * spread).lerp(to, k).add(0, .35 * Math.sin(Math.PI * k) * (.4 + w), 0);
            // It greys on the way: whatever it was, by the time it is home it is only dust.
            flake(c, p, .04 * (1 - .5 * k), e * 14, false, mix(pick(of, seed, i), pick(GREYS, seed, i), smooth(.2F, .8F, e)), light, seed + i);
        }
    }

    /** A low heap of ash, {@code r} across, that has settled {@code k} of the way; {@code h} high in the middle. */
    static void heap(Canvas c, Vec3 at, double r, double h, float k, int seed) {
        if (!c.solid() || k <= .01F) return;
        float light = light(c, at);
        int n = clamp(ceil(r / .1), 2, 12);
        double s = r / n;
        for (int i = -n; i < n; i++) for (int j = -n; j < n; j++) {
            double d = Math.hypot(i + .5, j + .5) / n;
            if (d > .98 - .25 * hash(seed, i * 31 + j) || hash(seed + 2, i * 17 + j) > k * 1.4) continue;
            double y = high(at, h * k, n, i, j, seed), dx = high(at, h * k, n, i + 1, j, seed) - y, dz = high(at, h * k, n, i, j + 1, seed) - y;
            Vec3 a = new Vec3(at.x + i * s, y, at.z + j * s);
            float[] col = c.lit((float) (-dx / s / 2), 1, (float) (-dz / s / 2), pick(GREYS, seed + 1, i * 13 + j), new float[3]);
            for (int q = 0; q < 3; q++) col[q] = Math.min(1, col[q] * light);
            Vec3 b = a.add(0, 0, s), d2 = a.add(s, 0, s), e = a.add(s, 0, 0);
            c.tri(a, b, d2, col, 1, 1, 1); c.tri(a, d2, e, col, 1, 1, 1);
        }
    }
    private static double high(Vec3 at, double h, int n, int i, int j, int seed) {
        double d = Math.min(1, Math.hypot(i + .5, j + .5) / n);
        return at.y + .012 + h * Math.pow(1 - d, 1.4) * (.7 + .6 * Ageing.noise(seed & 1023, i * .4, 0, j * .4));
    }

    /** A broken green line round ground about to be hit, filling as it comes ({@code k} 0 to 1). */
    static void outline(Canvas c, Vec3[] loop, float k, float a) {
        if (!c.soft()) return;
        int n = (int) (loop.length * unit(k));
        for (int i = 0; i < n; i++) if (hash(83, i) > .14F) c.ribbon(new Vec3[]{loop[i], loop[(i + 1) % loop.length]}, .1F, mix(VERD_D, VERD, .5F + .5F * c.daylight), a, a);
    }

    /** An arrow part of the way through its life ({@code age} 0 to 1): the feathers go, the shaft browns from the middle, sags and breaks. */
    static void arrow(Canvas c, Vec3 tip, Vec3 dir, float age, int seed) {
        if (!c.solid()) return;
        float light = light(c, tip), yaw = (float) Math.atan2(-dir.x, dir.z), pitch = (float) -Math.asin(clamp(dir.y, -1, 1));
        int n = 9;
        double length = .92;
        for (int i = 0; i < n; i++) {
            double u = (i + .5) / n, bend = -.55 * age * age * Math.pow(Math.abs(u - .5) * 2, 2);
            if (age > .9F && hash(seed + 5, i) < (age - .9F) * 8) continue;
            float b = (float) (age * 1.5 - Math.abs(u - .45) * 1.2 + .15 * (hash(seed, i) - .5));
            float[] col = b < 0 ? WOOD_D : b < .2F ? pick(GREENS, seed, i) : pick(LEAVES, seed, i);
            c.box(tip.add(dir.scale(-length * u)).add(0, bend, 0), .026F, .026F, (float) (length / n / 2 * .98), yaw, pitch, 0, scale(col, light), 1);
        }
        c.box(tip.add(0, -.55 * age * age, 0), .05F, .05F, .06F, yaw, pitch, 0, scale(mix(IRON, RUST, smooth(.2F, .7F, age)), light), 1);
    }
    static float[] scale(float[] col, float k) { return new float[]{Math.min(1, col[0] * k), Math.min(1, col[1] * k), Math.min(1, col[2] * k)}; }

    /** A lump of what a thing was made of, off it and down: heavier than a flake, and it lies where it falls. */
    static void lump(Canvas c, Vec3 p, Vec3 v, float e, float sx, float sy, float sz, double floor, float[] col, float k, int seed) {
        if (e < 0 || sx <= .003F) return;
        double g = .035, y = p.y + v.y * e - g * e * e, lie = floor + sy;
        boolean down = y <= lie;
        double u = down ? Math.min(e, (v.y + Math.sqrt(v.y * v.y + 4 * g * Math.max(0, p.y - lie))) / (2 * g)) : e;
        float turn = (float) u * (.1F + .2F * hash(seed, 3));
        c.box(new Vec3(p.x + v.x * u, down ? lie : y, p.z + v.z * u), sx, sy, sz, hash(seed, 1) * 6.28F, down ? 0 : turn, down ? 0 : turn * .7F, scale(col, k), 1);
    }
}
