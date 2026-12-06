package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.events.BlackoutGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * The blackout ({@code events/Blackout}), in one palette: the dark is ink and slate with a bruised violet under it, the
 * light that ends it is the eclipse's own white-gold diamond.
 * <ul>
 *   <li>BLACKOUT_RISE: a crack in the ground opening over {@link BlackoutGeometry#RISE_TICKS} (the telegraph): a pool of
 *       ink spreading, slate shards levering up round its rim, violet light down the cracks; then, as something climbs
 *       out, the shards are thrown off and the pool closes behind it.</li>
 *   <li>BLACKOUT_SINK: one of the dark's things taken back as the light returns: the pool opens under it and its shards
 *       fold down into it.</li>
 *   <li>BLACKOUT_SURGE: a power coming back with the sun, all at once: the diamond flares at the chest, a four-point star,
 *       and a ring of light thrown out along the ground.</li>
 * </ul>
 */
final class BlackoutArt {
    private static final float[] INK = rgb(0x0A0710), SLATE = rgb(0x231A30), BRUISE = rgb(0x6B2FD6), VIOLET = rgb(0xA56BFF),
            SUN = rgb(0xFFF6D8), GOLD = rgb(0xFFC861);

    private BlackoutArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case BLACKOUT_RISE -> rise(c, a, t);
            case BLACKOUT_SINK -> sink(c, a, t);
            case BLACKOUT_SURGE -> surge(c, a, t);
            default -> {}
        }
    }

    private static void rise(Canvas c, Active a, float t) {
        if (!c.soft() && !c.glow()) return;
        float life = a.piece().ticks, out = t - BlackoutGeometry.RISE_TICKS;
        float k = BlackoutGeometry.opened(t);
        // After it opens, it closes again behind what climbed out.
        float close = out <= 0 ? 1 : Mth.clamp(1 - out / (life - BlackoutGeometry.RISE_TICKS), 0, 1);
        float f = Mth.clamp(t / 3, 0, 1) * close;
        if (f <= 0) return;
        int seed = a.seed();
        Vec3 ground = a.origin().add(0, .06, 0);
        float r = BlackoutGeometry.RISE_RADIUS * k * (out <= 0 ? 1 : .4F + .6F * close);
        float throb = .8F + .2F * sin(t * (.3F + .5F * k));
        int shards = 7, cracks = 6;
        if (c.soft()) {
            c.disc(ground, UP, r, INK, .9F * f, .55F * f);
            c.disc(ground.add(0, -.01, 0), UP, r * 1.6F + .2F, INK, .35F * f * k, 0);
            for (int i = 0; i < cracks; i++) {
                float ang = hash(seed, i) * TWO_PI;
                float len = r * (1.3F + .7F * hash(seed, i + 10)) + .2F * k;
                Vec3 tip = ground.add(cos(ang) * len, 0, sin(ang) * len);
                c.bolt(ground, tip, seed + i, .18F, .05F + .03F * k, INK, .85F * f);
            }
            for (int i = 0; i < shards; i++) {
                float ang = (i + hash(seed, i + 20) * .6F) * TWO_PI / shards;
                Vec3 base = ground.add(cos(ang) * r * .9, -.05, sin(ang) * r * .9);
                float lean = .35F + .25F * hash(seed, i + 30), up = .25F + .7F * k * (.6F + .4F * hash(seed, i + 40));
                Vec3 tip = base.add(cos(ang) * lean * k, up, sin(ang) * lean * k);
                if (out > 0) {
                    // Thrown off as it climbs out: out and up, then falling, turning.
                    float e = Mth.clamp(out / 10, 0, 1);
                    Vec3 thrown = new Vec3(cos(ang) * 1.6 * e, 1.2 * e - 1.4 * e * e, sin(ang) * 1.6 * e);
                    base = base.add(thrown);
                    tip = base.add(cos(ang + e * 3) * .3, .35 * (1 - e) + .1, sin(ang + e * 3) * .3);
                }
                c.shard(base, tip, .07F + .05F * k, 4, hash(seed, i + 50) * TWO_PI, SLATE, .95F * f);
            }
            return;
        }
        // Violet light down the cracks and round the rim, brighter as it opens: you see it coming from the side.
        c.ring(ground.add(0, .02, 0), UP, r, .06F, 0, TWO_PI, BRUISE, .55F * f * k * throb);
        c.ring(ground.add(0, .02, 0), UP, r * .55F, .03F, 0, TWO_PI, VIOLET, .35F * f * k * throb);
        for (int i = 0; i < cracks; i++) {
            float ang = hash(seed, i) * TWO_PI;
            float len = r * (1.3F + .7F * hash(seed, i + 10)) + .2F * k;
            Vec3 tip = ground.add(cos(ang) * len, .02, sin(ang) * len);
            c.bolt(ground.add(0, .02, 0), tip, seed + i, .18F, .018F, VIOLET, .5F * f * k * throb);
        }
        c.glow(ground.add(0, .15, 0), .5F + r * .8F, BRUISE, .22F * f * k);
        if (out > 0 && out < 6) c.glow(ground.add(0, .6, 0), 1.4F * (1 - out / 6), VIOLET, .4F * (1 - out / 6));
    }

    private static void sink(Canvas c, Active a, float t) {
        if (!c.soft() && !c.glow()) return;
        float life = a.piece().ticks, e = Mth.clamp(t / life, 0, 1);
        float f = Mth.clamp((life - t) / 4, 0, 1);
        if (f <= 0) return;
        int seed = a.seed();
        float width = Math.max(.6F, a.scale());
        Vec3 ground = a.origin().add(0, .06, 0);
        float open = e < .3F ? e / .3F : 1 - (e - .3F) / .7F;
        float r = width * (.6F + .8F * open);
        int shards = 6;
        if (c.soft()) {
            c.disc(ground, UP, r, INK, .9F * f, .5F * f);
            // The shape's shards fold in and down, swallowed.
            for (int i = 0; i < shards; i++) {
                float ang = (i + hash(seed, i) * .5F) * TWO_PI / shards;
                float rr = width * .5F * (1 - e), h = (.4F + 1.2F * hash(seed, i + 5)) * (1 - e);
                Vec3 top = ground.add(cos(ang) * rr, h + .15, sin(ang) * rr);
                Vec3 into = ground.add(cos(ang) * rr * .3, -.1, sin(ang) * rr * .3);
                c.shard(top, into, .09F * (1 - .5F * e), 4, ang, SLATE, .95F * f);
            }
            return;
        }
        c.ring(ground.add(0, .02, 0), UP, r, .05F, 0, TWO_PI, BRUISE, .5F * f * open);
        c.glow(ground.add(0, .3, 0), width * (1 - e) + .2F, VIOLET, .25F * f * (1 - e));
    }

    private static void surge(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, e = Mth.clamp(t / life, 0, 1);
        Entity e0 = a.bound(c);
        Vec3 feet = e0 != null ? e0.getPosition(c.partial) : a.origin();
        Vec3 chest = feet.add(0, e0 != null ? e0.getBbHeight() * .62 : 1.2, 0);
        // The diamond: a hard white point that flares and fades.
        float flash = t < 3 ? t / 3 : Mth.clamp(1 - (t - 3) / 14, 0, 1);
        c.glow(chest, .3F + 2.2F * flash, GOLD, .55F * flash);
        c.glow(chest, .15F + .9F * flash, SUN, .95F * flash);
        // A four-point star across it, turned to the eye.
        if (flash > 0) {
            Vec3 toEye = c.camera().subtract(chest);
            Vec3 n = toEye.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toEye.normalize();
            Vec3 side = n.cross(UP);
            side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 up = side.cross(n).normalize();
            float len = .6F + 2.4F * flash;
            for (Vec3 arm : new Vec3[]{side.scale(len), side.scale(-len), up.scale(len * 1.2), up.scale(-len * 1.2)})
                c.line(chest, chest.add(arm), .05F * flash + .01F, SUN, .9F * flash, 0);
        }
        // A ring of light thrown out along the ground, and a second, slower one at the chest.
        float out = 1 - (1 - e) * (1 - e);
        c.ring(feet.add(0, .08, 0), UP, .4F + 7.5F * out, .25F * (1 - e) + .03F, 0, TWO_PI, GOLD, .7F * (1 - e));
        c.ring(feet.add(0, .08, 0), UP, .4F + 7.5F * out, .06F, 0, TWO_PI, SUN, .9F * (1 - e));
        float slow = Mth.clamp(t / (life * .7F), 0, 1);
        c.ring(chest, UP, .5F + 2.5F * slow, .05F, 0, TWO_PI, SUN, .6F * (1 - slow));
    }
}
