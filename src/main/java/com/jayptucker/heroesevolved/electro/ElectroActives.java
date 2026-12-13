package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where the tree actives of December 2026 are routed: Opposites Attract (Conductor), Circuit Breaker (Groundkeeper) and
 * Blue Jet (Storm Geometry), each in its own class. {@code ExpansionSkills} asks {@link #canUse} and {@link #activate}
 * for their mechanics, and {@code SkillCatalog}'s follow-up asks {@link #followUp} (a second press, free, before the
 * cooldown is looked at).
 */
public final class ElectroActives {
    private ElectroActives() {}

    public static boolean handles(String mechanic) {
        return switch (mechanic) {
            case "opposites_attract", "circuit_breaker", "blue_jet" -> true;
            default -> false;
        };
    }

    public static boolean canUse(ServerPlayer p, String mechanic) {
        return switch (mechanic) {
            case "opposites_attract" -> OppositesAttract.canUse(p);
            case "circuit_breaker" -> CircuitBreaker.canUse(p);
            case "blue_jet" -> BlueJet.canUse(p);
            default -> false;
        };
    }

    public static boolean activate(AbilityUseContext c, String mechanic) {
        ServerPlayer p = c.player();
        boolean done = switch (mechanic) {
            case "opposites_attract" -> OppositesAttract.start(p, c.abilityLevel());
            case "circuit_breaker" -> CircuitBreaker.close(p, c.abilityLevel());
            case "blue_jet" -> BlueJet.launch(p, c.abilityLevel());
            default -> false;
        };
        if (done) MasteryService.markPowerUse(p, ModAbilities.ELECTROKINESIS_ID);
        return done;
    }

    /** The second press: the opposite charge, or the dive. False when nothing waits for one (the key casts anew). */
    public static boolean followUp(AbilityUseContext c, String mechanic) {
        return switch (mechanic) {
            case "opposites_attract" -> OppositesAttract.second(c.player());
            case "blue_jet" -> BlueJet.dive(c.player());
            default -> false;
        };
    }
}
