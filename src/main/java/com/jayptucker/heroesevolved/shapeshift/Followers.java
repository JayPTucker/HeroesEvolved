package com.jayptucker.heroesevolved.shapeshift;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * Creatures who've come because a shapeshifter asked, or because they think they're one of theirs: they keep by them, they never turn on
 * them, and they go for whoever the shapeshifter's fighting. For a while.
 */
final class Followers {
    private static final class Follower { final ServerPlayer p; final Mob mob; long until; @Nullable LivingEntity foe; Follower(ServerPlayer p, Mob mob) { this.p = p; this.mob = mob; } }
    private static final Map<UUID, Follower> ALL = new HashMap<>();
    private Followers() {}

    private static Follower of(ServerPlayer p, Mob mob, int ticks) {
        Follower f = ALL.get(mob.getUUID());
        if (f == null || f.p != p || f.mob != mob) ALL.put(mob.getUUID(), f = new Follower(p, mob));
        f.until = Math.max(f.until, mob.level().getGameTime() + ticks);
        if (mob.getTarget() == p) mob.setTarget(null);
        return f;
    }
    /** Over here. */
    static void call(ServerPlayer p, Mob mob, int ticks) { of(p, mob, ticks); }
    /** That one. */
    static void set(ServerPlayer p, Mob mob, LivingEntity foe) { of(p, mob, 100).foe = foe; ShapeshiftTricks.setUpon(mob, foe, 100); }
    /** Whoever's with them turns on this one. */
    static void all(ServerPlayer p, LivingEntity foe) { for (Follower f : List.copyOf(ALL.values())) if (f.p == p && f.mob != foe && f.foe != foe && !ShapeshiftTricks.cowed(f.mob)) set(p, f.mob, foe); }
    static boolean with(ServerPlayer p, LivingEntity mob) { Follower f = ALL.get(mob.getUUID()); return f != null && f.p == p; }
    static int count(ServerPlayer p) { return (int) ALL.values().stream().filter(f -> f.p == p).count(); }

    static void tick() {
        for (Follower f : List.copyOf(ALL.values())) {
            long now = f.mob.level().getGameTime();
            if (f.mob.isRemoved() || !f.mob.isAlive() || f.p.isRemoved() || f.p.level() != f.mob.level() || now >= f.until) { ALL.remove(f.mob.getUUID(), f); continue; }
            if (f.foe != null && !f.foe.isAlive()) f.foe = null;
            if (f.foe == null && now % 10 == 0) {
                if (f.mob.distanceToSqr(f.p) > 9) f.mob.getNavigation().moveTo(f.p, 1.25); else f.mob.getNavigation().stop();
            }
        }
    }
    static void forget(ServerPlayer p) { ALL.values().removeIf(f -> f.p == p); }
    static void clear() { ALL.clear(); }
}
