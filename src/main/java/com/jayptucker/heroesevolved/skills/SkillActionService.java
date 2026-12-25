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
        if (c.abilityId().getPath().equals("matter_assembly")) return com.jayptucker.heroesevolved.assembly.MatterAssemblyService.canUse(c, "matter_assembly_" + branch + "_1");
        if (c.abilityId().getPath().equals("cryokinesis")) return com.jayptucker.heroesevolved.cryo.CryoCombatSkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("telekinesis")) return com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.canUse(c.player(), "telekinesis_" + branch + "_1");
        if (c.abilityId().getPath().equals("flight")) return com.jayptucker.heroesevolved.flight.FlightSkillService.canUse(c.player(), "flight_" + branch + "_1");
        if (c.abilityId().getPath().equals("superspeed")) return com.jayptucker.heroesevolved.speed.SpeedService.canUseSkill(c, branch);
        if (c.abilityId().getPath().equals("time_manipulation")) return com.jayptucker.heroesevolved.time.SpaceTimeService.canUse(c, branch);
        if (c.abilityId().getPath().equals("radiation")) return com.jayptucker.heroesevolved.radiation.RadiationSkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("invisibility")) return com.jayptucker.heroesevolved.invisibility.InvisibilitySkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("sonic_resonance")) return com.jayptucker.heroesevolved.sonic.SonicSkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("quake")) return com.jayptucker.heroesevolved.quake.QuakeSkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("regeneration")) return com.jayptucker.heroesevolved.regeneration.RegenSkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("telepathy")) return com.jayptucker.heroesevolved.telepathy.TelepathySkills.canUse(c, branch);
        if (c.abilityId().getPath().equals("phasing")) return com.jayptucker.heroesevolved.phasing.DensitySkills.canUse(c, branch);
        if (branch == 0 && !c.abilityId().getPath().equals("flight"))
            return aimed(c.player()) != null;
        return true;
    }
    public static boolean activate(AbilityUseContext c, int branch) {
        ServerPlayer p = c.player(); String power = c.abilityId().getPath();
        switch (power) {
            case "matter_assembly" -> { return com.jayptucker.heroesevolved.assembly.MatterAssemblyService.activate(c, "matter_assembly_" + branch + "_1"); }
            case "quake" -> { return com.jayptucker.heroesevolved.quake.QuakeSkills.skill(c, branch); }
            case "flight" -> { return com.jayptucker.heroesevolved.flight.FlightSkillService.activate(p, "flight_" + branch + "_1"); }
            case "cryokinesis" -> { return com.jayptucker.heroesevolved.cryo.CryoKitService.skill(c, branch); }
            case "telekinesis" -> {
                return com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.activate(p, "telekinesis_" + branch + "_1", c.modifierHeld());
            }
            case "telepathy" -> { return com.jayptucker.heroesevolved.telepathy.TelepathySkills.skill(c, branch); }
            case "regeneration" -> { return com.jayptucker.heroesevolved.regeneration.RegenSkills.skill(c, branch); }
            case "superspeed" -> { return com.jayptucker.heroesevolved.speed.SpeedService.skill(c, branch); }
            case "pyrokinesis" -> { return com.jayptucker.heroesevolved.pyro.PyroService.skill(c, branch); }
            case "invisibility" -> { return com.jayptucker.heroesevolved.invisibility.InvisibilitySkills.skill(c, branch); }
            case "phasing" -> { return com.jayptucker.heroesevolved.phasing.DensitySkills.skill(c, branch); }
            case "empathic_mimicry" -> { return com.jayptucker.heroesevolved.mimicry.MimicryService.skill(c, branch); }
            case "time_manipulation" -> {
                return com.jayptucker.heroesevolved.time.SpaceTimeService.activate(c, branch);
            }
            case "radiation" -> {
                return com.jayptucker.heroesevolved.radiation.RadiationSkills.skill(c, branch);
            }
            case "sonic_resonance" -> { return com.jayptucker.heroesevolved.sonic.SonicSkills.skill(c, branch); }
            default -> { return false; }
        }
    }
    public static void forget(ServerPlayer player) {
        com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.forget(player);
    }
    public static void clear() {
        com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.clear();
    }
}
