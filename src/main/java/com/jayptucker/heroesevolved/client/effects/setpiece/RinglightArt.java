package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Somebody taking a ring of fire's light (events/Ringlight). What is in the sky happens to them: a ring of fire closes round their feet
 * from a few blocks out, tightens onto them, and goes up over them once, lighting the ground and whoever is near on its way.
 */
final class RinglightArt {
    private static final float[] FIRE = rgb(0xFF8A2E), PEARL = rgb(0xFFE9C4);
    /** Ticks until the ring has closed on them, and until it is over their head. */
    private static final float CLOSES = 11, OVER = 27;

    private RinglightArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial()) : a.origin();
        float tall = body != null ? body.getBbHeight() : 1.8F, wide = body != null ? body.getBbWidth() * .5F : .3F;
        float close = 1 - (1 - unit(t / CLOSES)) * (1 - unit(t / CLOSES)), up = smooth(CLOSES - 1, OVER, t);
        float r = lerp(close, 3.6F, wide + .28F) + .5F * smooth(OVER - 5, a.piece().ticks, t);
        float there = smooth(0, 4, t) * (1 - smooth(OVER - 4, a.piece().ticks, t)), seed = (a.start() % 40) * .17F;
        Vec3 at = feet.add(0, .1 + (tall + .35) * up, 0);
        Radiance.hoop(c, at, UP, r, .17F, 0, Radiance.ROUND, FIRE, there, .9F, .6F, seed);
        Radiance.hoop(c, at, UP, r, .07F, 0, Radiance.ROUND, PEARL, .9F * there * close, .3F, 1, seed + .5F);
        Radiance.lamp(c, at.add(0, .3, 0), 6, FIRE, 1.7F * there * close, false, 0, seed);
    }

    private static float unit(float k) { return clamp(k, 0, 1); }
}
