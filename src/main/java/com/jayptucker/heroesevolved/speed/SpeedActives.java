package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.server.level.ServerPlayer;

/**
 * Superspeed's tree actives of December 2026, which took the slots of three passives that only enlarged one move (those
 * are Rank III rewards now: {@code skills/RankPerks}). {@link SpecialDelivery} carries a foe away, {@link DelayedReaction}
 * strikes now and lets the blows land later, {@link CloseCall} keeps watch over a friend. Each technique lives in its own
 * class; this one routes the tree's mechanics to them ({@code ExpansionSkills.canUse}, {@code AdvancedTechniques.activate},
 * the follow-up branch in {@code SkillCatalog.Node.action}).
 */
public final class SpeedActives {
    private SpeedActives() {}

    public static boolean canUse(ServerPlayer p, String mechanic) {
        return switch (mechanic) {
            case "special_delivery" -> SpecialDelivery.canUse(p);
            case "delayed_reaction" -> DelayedReaction.canUse(p);
            case "close_call" -> CloseCall.canUse(p);
            default -> false;
        };
    }

    public static boolean technique(AbilityUseContext c, String mechanic) {
        ServerPlayer p = c.player();
        boolean done = switch (mechanic) {
            case "special_delivery" -> SpecialDelivery.cast(p, c.abilityLevel());
            case "delayed_reaction" -> DelayedReaction.start(p, c.abilityLevel());
            case "close_call" -> CloseCall.cast(p);
            default -> false;
        };
        if (done) MasteryService.markPowerUse(p, ModAbilities.SUPERSPEED_ID);
        return done;
    }

    /** Second presses, checked before cooldown and stamina: Delayed Reaction's next strikes are free. */
    public static boolean followUp(AbilityUseContext c, String mechanic) {
        return mechanic.equals("delayed_reaction") && DelayedReaction.next(c.player());
    }

    public static void forget(ServerPlayer p) {
        DelayedReaction.forget(p);
        CloseCall.forget(p);
    }
}
