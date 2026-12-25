package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Who has been set on whom. A creature is only told who to go for: how it fights is its own business, and it stops when it has forgotten why. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Quarrel {
    private record With(ServerPlayer p, Mob mob, LivingEntity foe, long until, int hops) {}
    private static final Map<UUID, With> ALL = new HashMap<>();

    private Quarrel() {}

    static void start(Lie l, LivingEntity t, LivingEntity foe, int ticks) { start(l.p, t, foe, ticks, 0); }
    static void start(ServerPlayer p, LivingEntity t, LivingEntity foe, int ticks, int hops) {
        if (!(t instanceof Mob mob) || t == foe || Casts.boss(t) || !Casts.foe(p, t) || !Casts.foe(p, foe) || foe instanceof ServerPlayer) return;
        With old = ALL.get(t.getUUID());
        if (old != null && old.foe == foe && old.until > t.level().getGameTime() + ticks) return;
        ALL.put(t.getUUID(), new With(p, mob, foe, t.level().getGameTime() + ticks, hops));
        mob.setTarget(foe);
    }
    /** Whom it has been set on, or null. */
    static LivingEntity foe(LivingEntity t) { With w = ALL.get(t.getUUID()); return w != null && w.mob == t && t.level().getGameTime() < w.until && w.foe.isAlive() ? w.foe : null; }

    /** It Spreads: whoever strikes the one blamed is seen turning on the next, up to six. */
    static void struck(LivingEntity by, LivingEntity t) {
        With w = ALL.get(by.getUUID());
        if (w == null || w.foe != t || w.hops >= 6 || !MirageService.has(w.p, "it_spreads") || Casts.running(w.p, Spread.class) != null) return;
        LivingEntity next = StyleHits.foes(w.p, by.position(), 9).stream().filter(o -> o != by && o != t && foe(o) != by).findFirst().orElse(null);
        if (next == null) return;
        Casts.start(new Spread(w.p));
        Turncoat.blame(w.p, by, next, 1, true);
        start(w.p, next, by, 120, w.hops + 1);
    }
    /** One turning at a time, or it would be everybody at once. */
    private static final class Spread extends Casts.Cast {
        Spread(ServerPlayer p) { super(p, com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() { return age < 14; }
    }

    static void tick(MinecraftServer server) {
        for (Iterator<With> it = ALL.values().iterator(); it.hasNext(); ) {
            With w = it.next();
            if (!w.mob.isAlive() || w.mob.isRemoved() || !w.foe.isAlive() || w.foe.level() != w.mob.level() || w.mob.level().getGameTime() >= w.until) {
                it.remove();
                if (w.mob.isAlive() && w.mob.getTarget() == w.foe) w.mob.setTarget(null);
                continue;
            }
            if (w.mob.getTarget() != w.foe) w.mob.setTarget(w.foe);
            // One with a mind of its own (a piglin) is told the same thing its own way.
            if (w.mob.tickCount % 10 == 0 && w.mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) w.mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, w.foe);
        }
    }

    @SubscribeEvent public static void change(LivingChangeTargetEvent event) {
        if (ALL.isEmpty() || event.getEntity().level().isClientSide) return;
        LivingEntity foe = foe(event.getEntity());
        if (foe != null && event.getNewAboutToBeSetTarget() != foe) event.setNewAboutToBeSetTarget(foe);
    }
    static void clear() { ALL.clear(); }
}
