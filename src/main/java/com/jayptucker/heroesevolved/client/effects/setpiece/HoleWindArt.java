package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.clamp;
import static net.minecraft.util.Mth.sin;

/**
 * The wind the black hole makes as Sylar dies (docs/the-living-seal.md, "His death and the black hole"; the user, December
 * 21, 2026: "Particles of the end flowing into the black hole around all of us as if it's creating wind"). The End's own
 * dust: grains of end stone and its violet, low sheets of dust off the ground, thin lines of the wind itself and chips of
 * the island, all blown one way: along the ground from everywhere round it, in under the hole, and up into its heart. And
 * round everyone it is pulling at, close enough to see on them, the same dust tearing past.
 *
 * <p>Everything here is worked out from the film's clock, less what its slow motion has held back
 * ({@link LastCutClient#lag}): nothing is kept from one frame to the next, and it slows with the rest. How hard it blows
 * is {@link LastCutClient#wind}.</p>
 */
final class HoleWindArt {
    private static final float[][] GRAINS = {rgb(0xDDDFA5), rgb(0xF1F3C2), rgb(0xC3C58B), rgb(0xE6E8B0), rgb(0xB18AFF), rgb(0x8A5FD0)};
    private static final float[] DUST = rgb(0xE9EBC0), LINE = rgb(0xFBFBE6), VIOLET = rgb(0xC09BFF);
    /** How far round it the dust comes from, and how near under it none starts. */
    private static final float FAR = 32, NEAR = 5;
    /** At full strength: grains, sheets, wind lines, sparks and chips over the island, and grains and lines round each body. */
    private static final int OPEN = 460, SHEETS = 34, LINES = 46, SPARKS = 90, CHIPS = 26, ROUND = 20, PAST = 8;
    private static final int BODIES = 10;

    private HoleWindArt() {}

    static void draw(Canvas c, Vec3 core) {
        LastCutPayload cut = LastCutClient.cut();
        float wind = LastCutClient.wind(c.partial);
        if (cut == null || wind <= .02F) return;
        var particles = Minecraft.getInstance().options.particles().get();
        float many = wind * (particles == ParticleStatus.ALL ? 1 : particles == ParticleStatus.DECREASED ? .55F : .25F);
        float now = LastCutClient.t(c.partial) - LastCutClient.lag(c.partial);
        Vec3 under = new Vec3(core.x, cut.ground().y, core.z);
        if (c.solid()) grains(c, core, under, now, many);
        if (c.soft()) sheets(c, core, under, now, many, wind);
        if (c.glow()) lines(c, core, under, now, many, wind);
        int n = 0;
        for (Entity body : LastCutClient.pulled()) if (n++ < BODIES) past(c, core, body, now, many, wind);
    }

    /** Where something that lifted off at {@code from} is, {@code k} of the way in: low along the ground, then round and up. */
    private static Vec3 blown(Vec3 from, Vec3 core, float k, float wave) {
        double way = Math.pow(k, 1.6), up = k * k * k, turn = 1.15 * k * k, cos = Math.cos(turn), sin = Math.sin(turn);
        double x = from.x - core.x, z = from.z - core.z;
        double lift = .22 * Math.sin(k * 17 + wave) * (1 - k);
        return new Vec3(core.x + (x * cos - z * sin) * (1 - way), from.y + (core.y - from.y) * up + lift, core.z + (x * sin + z * cos) * (1 - way));
    }

    /** Nothing of it in the lens: 0 right at the camera to 1 a few blocks off (a chip an arm's length away filled the shot). */
    private static float clear(Canvas c, Vec3 p) { return clamp(((float) p.distanceTo(c.camera()) - 1.3F) / 2.2F, 0, 1); }

    /** Where the {@code i}th of a kind lifts off this time round. */
    private static Vec3 from(Vec3 under, int seed, float high) {
        float r = NEAR + (FAR - NEAR) * (float) Math.sqrt(hash(seed, 1)), a = hash(seed, 2) * TWO_PI, y = hash(seed, 3);
        return under.add(Math.cos(a) * r, .08 + high * y * y, Math.sin(a) * r);
    }

    private static void grains(Canvas c, Vec3 core, Vec3 under, float now, float many) {
        int n = Math.round(OPEN * many);
        for (int i = 0; i < n; i++) {
            float at = now / (34 + 34 * hash(7001, i)) + hash(7003, i), k = at - (float) Math.floor(at);
            int seed = 7100 + i * 613 + (int) Math.floor(at) * 7919;
            float size = (.022F + .045F * hash(seed, 4) * hash(seed, 5)) * clamp(k / .08F, 0, 1) * (1 - .6F * k);
            Vec3 p = blown(from(under, seed, 5.5F), core, k, hash(seed, 6) * 6);
            size *= clear(c, p);
            if (size > .004F) c.box(p, size, size, size, now * .21F + i, now * .17F + i * 2, i, GRAINS[Math.min(GRAINS.length - 1, (int) (hash(seed, 7) * GRAINS.length))], 1);
        }
        n = Math.round(CHIPS * many);
        for (int i = 0; i < n; i++) {
            float at = now / (48 + 30 * hash(7201, i)) + hash(7203, i), k = at - (float) Math.floor(at);
            int seed = 7300 + i * 613 + (int) Math.floor(at) * 7919;
            float size = (.07F + .09F * hash(seed, 4)) * clamp(k / .06F, 0, 1) * (1 - .7F * k);
            Vec3 p = blown(from(under, seed, 1.2F), core, k, i);
            size *= clear(c, p);
            if (size > .01F) c.block(Blocks.END_STONE.defaultBlockState(), p, size, size * .8F, size, now * .16F + i, now * .13F + i, i);
        }
    }

    /** Dust off the ground in long low sheets, running in under it. */
    private static void sheets(Canvas c, Vec3 core, Vec3 under, float now, float many, float wind) {
        int n = Math.round(SHEETS * many);
        for (int i = 0; i < n; i++) {
            float at = now / (40 + 26 * hash(7401, i)) + hash(7403, i), k = at - (float) Math.floor(at);
            int seed = 7500 + i * 613 + (int) Math.floor(at) * 7919;
            Vec3 from = from(under, seed, .5F);
            float alpha = .15F * wind * sin(clamp(k * 1.25F, 0, 1) * (float) Math.PI);
            if (alpha > .01F) strip(c, from, core, k * .8F, .13F, .3F + .45F * hash(seed, 8), DUST, alpha, i);
        }
    }

    /** The wind itself, in thin bright lines, and sparks of the End's violet on it. */
    private static void lines(Canvas c, Vec3 core, Vec3 under, float now, float many, float wind) {
        int n = Math.round(LINES * many);
        for (int i = 0; i < n; i++) {
            float at = now / (30 + 22 * hash(7601, i)) + hash(7603, i), k = at - (float) Math.floor(at);
            int seed = 7700 + i * 613 + (int) Math.floor(at) * 7919;
            float alpha = .3F * wind * sin(k * (float) Math.PI);
            if (alpha > .01F) strip(c, from(under, seed, 6), core, k, .09F, .016F + .02F * hash(seed, 8), LINE, alpha, i);
        }
        n = Math.round(SPARKS * many);
        for (int i = 0; i < n; i++) {
            float at = now / (40 + 30 * hash(7801, i)) + hash(7803, i), k = at - (float) Math.floor(at);
            int seed = 7900 + i * 613 + (int) Math.floor(at) * 7919;
            c.glow(blown(from(under, seed, 6), core, k, i), .07F + .07F * hash(seed, 4), VIOLET, .8F * clamp(k / .1F, 0, 1) * (1 - k));
        }
    }

    /** A length of the way in, {@code long_} of it, ending {@code k} of the way along. */
    private static void strip(Canvas c, Vec3 from, Vec3 core, float k, float length, float width, float[] color, float alpha, int wave) {
        Vec3[] points = new Vec3[7];
        float[] widths = new float[7], alphas = new float[7];
        for (int j = 0; j < 7; j++) {
            float q = j / 6F;
            points[j] = blown(from, core, clamp(k - length * (1 - q), 0, 1), wave);
            widths[j] = width;
            alphas[j] = alpha * sin(q * (float) Math.PI * .85F + .1F) * clear(c, points[j]);
        }
        c.ribbon(points, widths, color, alphas);
    }

    /** Tearing past one body toward it: straight, fast and close, from upwind of them to well past. */
    private static void past(Canvas c, Vec3 core, Entity body, float now, float many, float wind) {
        Vec3 at = body.getPosition(c.partial), to = core.subtract(at.add(0, body.getBbHeight() / 2, 0));
        Vec3 flat = new Vec3(to.x, 0, to.z);
        // Along the ground for someone standing on it; straight for the heart in the air.
        Vec3 way = flat.lengthSqr() < 1 ? to.normalize() : flat.normalize().scale(.95).add(0, clamp((float) (to.y / 60), 0, .35F), 0).normalize();
        Vec3 side = way.cross(Canvas.UP).normalize();
        int grains = c.solid() ? Math.round(ROUND * many) : 0, lines = c.glow() ? Math.round(PAST * many) : 0;
        for (int i = 0; i < grains + lines; i++) {
            float turn = now / (13 + 9 * hash(8001, i)) + hash(8003 + body.getId(), i), k = turn - (float) Math.floor(turn);
            int seed = 8100 + i * 613 + body.getId() * 31 + (int) Math.floor(turn) * 7919;
            // Never through the middle of them: past one side or the other.
            float off = (hash(seed, 1) < .5F ? -1 : 1) * (.45F + 1.9F * hash(seed, 2)), high = 2.3F * hash(seed, 3);
            Vec3 start = at.add(way.scale(-3.4)).add(side.scale(off)).add(0, high + .1, 0);
            double gone = 7.5 * k + 4 * k * k;
            Vec3 p = start.add(way.scale(gone)).add(0, .1 * Math.sin(k * 14 + i), 0);
            float show = clamp(k / .15F, 0, 1) * clamp((1 - k) / .25F, 0, 1);
            if (i < grains) {
                float size = (.018F + .03F * hash(seed, 4)) * show * clear(c, p);
                if (size > .004F) c.box(p, size, size, size, now * .3F + i, now * .2F + i, i, GRAINS[Math.min(GRAINS.length - 1, (int) (hash(seed, 7) * GRAINS.length))], 1);
            } else {
                Vec3 tail = p.subtract(way.scale(1.1 + 1.2 * k));
                float seen = Math.min(clear(c, p), Math.min(clear(c, tail), clear(c, p.lerp(tail, .5))));
                if (seen > .02F) c.line(tail, p, .012F + .012F * hash(seed, 4), LINE, 0, .42F * show * wind * seen);
            }
        }
    }
}
