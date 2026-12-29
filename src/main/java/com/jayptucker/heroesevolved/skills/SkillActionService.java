package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.Targeting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Optional skills for every registered power. Searches have a fixed target cap; no skill scans or destroys terrain. */
public final class SkillActionService {
    private SkillActionService() {}
    private static boolean hostile(ServerPlayer source, LivingEntity target) {
        return com.jayptucker.heroesevolved.team.Allies.foe(source, target);
    }
    private static LivingEntity aimed(ServerPlayer player) {
        return Targeting.livingEntityInSight(player, 20, target -> hostile(player, target));
    }
    public static boolean canUse(AbilityUseContext c, int branch) {
        if (c.abilityId().getPath().equals("flight")) return com.jayptucker.heroesevolved.flight.FlightSkillService.canUse(c.player(), "flight_" + branch + "_1");
        if (branch == 0 && !c.abilityId().getPath().equals("flight"))
            return aimed(c.player()) != null;
        return true;
    }
    public static boolean activate(AbilityUseContext c, int branch) {
        ServerPlayer p = c.player(); String power = c.abilityId().getPath();
        switch (power) {
            case "flight" -> { return com.jayptucker.heroesevolved.flight.FlightSkillService.activate(p, "flight_" + branch + "_1"); }
            case "empathic_mimicry" -> { return com.jayptucker.heroesevolved.mimicry.MimicryService.skill(c, branch); }
            default -> { return false; }
        }
    }
}
