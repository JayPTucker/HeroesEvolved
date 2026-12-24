package com.jayptucker.heroesevolved.time;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Who keeps their own clock: Sylar and his copies, whom slowed and stopped time barely hold (the user, December 24, 2026: "He has
 * the ability and can enter the time slow as he did in Wayback").
 */
public final class OwnClock {
    private OwnClock() {}

    public static boolean keeps(Entity entity) { return false; }

    /** How long a hold of {@code ticks} may last on this body: 0 is refused. Ask it once, as the hold begins. */
    public static int hold(LivingEntity body, int ticks) { return ticks; }

    /** The same for a Super, which gets all the time it asks for. */
    public static int superHold(LivingEntity body, int ticks) { return ticks; }
}
