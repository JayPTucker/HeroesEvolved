package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The admin console's Superspeed row: who's being pulled along, Can't Stop, and everybody put down. */
public final class SpeedAdmin {
    public static final String[] STARTS = {"Selected: they can't stop (Can't Stop)", "Selected: every foe within 8 blocks falls into their wake", "Selected: they stop, and it all goes on"};
    private SpeedAdmin() {}
    public static boolean active() { return Wake.out() > 0 || !Stops.HANGING.isEmpty(); }
    public static String status() {
        int n = Wake.out(), h = Stops.HANGING.size();
        return n == 0 && h == 0 ? "Nobody's in anybody's wake." : n + (n == 1 ? " thing being pulled along, " : " things being pulled along, ") + h + " hanging in Perception.";
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.SUPERSPEED_ID)) return name + " hasn't got Superspeed: give it to them first.";
        return switch (variant) {
            case 0 -> Sparks.SPARKS.surge(target, true) ? name + " can't stop, for 8 seconds. Then they fall over it." : name + " already can't stop, or is still flat on their back.";
            case 1 -> {
                int n = 0;
                Wake w = Wake.of(target);
                for (LivingEntity t : SpeedMoves.foes(target, target.position(), 8)) if (w.seize(t, true)) n++;
                yield name + " has " + n + " more behind them.";
            }
            default -> {
                Wake w = Wake.has(target);
                if (w == null || w.in.isEmpty()) yield "There's nothing in " + name + "'s wake.";
                yield name + " stopped, and " + Stops.go(target, w, SpeedMoves.forward(target), Math.max(1, w.pace), 1, 12, false) + " went on without them.";
            }
        };
    }
    public static String reset() {
        int n = Wake.clearAll();
        Stops.clear();
        return "Put down " + n + ".";
    }
}
