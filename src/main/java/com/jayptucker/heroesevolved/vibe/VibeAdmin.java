package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** The console's Vibe row: every beat found and every door open, and what an admin can hand somebody to try it with. */
public final class VibeAdmin {
    public static final String[] STARTS = {"Selected: every band on", "Selected: Feedback ready", "Every foe within 10 blocks comes open", "Selected: back in tune"};

    private VibeAdmin() {}

    public static boolean active() { return Beats.felt() > 0 || !VibeBreaches.GATES.isEmpty(); }

    public static String status() {
        long doors = VibeBreaches.GATES.values().stream().filter(g -> g.opened >= 0).count();
        return active() ? Beats.felt() + " beat(s) found, " + Beats.opened() + " of them open now, and " + doors + " player door(s) standing." : "No beat found and no door open.";
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.VIBE_ID)) return name + " hasn't got Vibe: give it to them first.";
        switch (variant) {
            case 0 -> { Bands.BANDS.mend(target); Bands.BANDS.set(target, 99); return name + " wears every band."; }
            case 1 -> { Bands.BANDS.mend(target); Bands.BANDS.ready(target, true);
                return name + "'s Feedback is ready: they press Vibe Blast and Breach at once."; }
            case 2 -> {
                int n = 0;
                for (LivingEntity foe : StyleHits.foes(target, target.position(), 10)) { Beats.force(target, foe); if (Beats.open(foe)) n++; }
                return n == 0 ? "No foe of " + name + "'s within 10 blocks that will open." : n + " foe(s) open for " + name + ".";
            }
            default -> { Bands.BANDS.mend(target); return name + " can feel a beat again."; }
        }
    }

    /** Every player's door shut and every beat forgotten. */
    public static String reset() {
        int beats = Beats.felt(), doors = 0;
        for (var gate : List.copyOf(VibeBreaches.GATES.values())) if (VibeBreaches.close(gate.owner)) doors++;
        Beats.dropAll();
        return "Shut " + doors + " door(s) and forgot " + beats + " beat(s).";
    }
}
