package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The admin console's Induced Radioactivity row: how much somebody has got in them, Red Line, and everyone who's sick. */
public final class RadiationAdmin {
    public static final String[] STARTS = {"Selected: ninety-five Core", "Selected: Red Line now", "Selected: everyone near has a dose"};
    private RadiationAdmin() {}
    private static long hot() { return Core.CORE.pools().stream().filter(pool -> pool.player.isAlive() && pool.amount >= Core.HOT).count(); }
    public static boolean active() { return hot() > 0 || RadiationSickness.strains() > 0; }
    public static String status() {
        long n = hot(); int sick = RadiationSickness.strains();
        return (n == 0 ? "Nobody is hot" : n + (n == 1 ? " person is" : " people are") + " over " + Core.HOT) + (sick == 0 ? "." : ", and " + sick + (sick == 1 ? " has" : " have") + " a dose.");
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.RADIATION_ID)) return name + " hasn't got Induced Radioactivity: give it to them first.";
        switch (variant) {
            case 0 -> { Core.set(target, 95); return name + " has 95. Out of a fight it goes back down by itself."; }
            case 1 -> { Core.set(target, Core.MOST); return Core.CORE.surge(target, true) ? name + " is on Red Line for 8 seconds. Then they've 5 to get under half." : name + " already has it, or is still on their knees."; }
            default -> {
                int n = 0;
                for (LivingEntity t : target.serverLevel().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(12), t -> t != target && RadiationService.hostile(target, t))) if (RadiationSickness.give(t, target, RadiationSickness.DEEPEST)) n++;
                return n + (n == 1 ? " foe has" : " foes have") + " a dose of " + RadiationSickness.DEEPEST + ".";
            }
        }
    }
    public static String reset() {
        int n = 0;
        for (var pool : Core.CORE.pools()) { Core.relieve(pool.player); if (pool.amount > Core.WARM) { Core.set(pool.player, Core.WARM); n++; } if (RadiationService.isDetonating(pool.player)) RadiationService.defuse(pool.player, Core.WARM); }
        int sick = RadiationSickness.cureAll();
        return "Cooled " + n + (n == 1 ? " person" : " people") + ", and took a dose off " + sick + ".";
    }
}
