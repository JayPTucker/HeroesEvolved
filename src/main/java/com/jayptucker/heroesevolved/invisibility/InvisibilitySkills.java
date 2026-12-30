package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.server.level.ServerPlayer;

/**
 * Invisibility's skill tree: three branches, each open from the start. <b>Aegis</b>, things that hold; <b>Veil</b>, things nobody sees;
 * <b>Pressure</b>, things that hit. Ids are the older trees' wherever a skill is still what it was.
 */
public final class InvisibilitySkills {
    // Aegis
    public static final String WHAT_WAS_THAT = "invisibility_what_was_that", FORCE_DISC = "invisibility_pickpocket", SAFETY_NET = "invisibility_1_2",
            WIDE_LENS = "invisibility_1_0", REBOUND = "invisibility_phantom", SKIPPING_LENS = "invisibility_skipping_lens", HARD_PUSH = "invisibility_2_0",
            KINETIC_SHELL = "invisibility_cloak_field", PRESSURE_CHAIN = "invisibility_wider_cloak", HOUSE_OF_GLASS = "invisibility_house_of_glass",
            THERE_ALL_ALONG = "invisibility_there_all_along";
    // Veil
    public static final String QUIET_LIGHT = "invisibility_0_0", VANISHING_TOUCH = "invisibility_0_1", BLINDFOLD = "invisibility_blindfold",
            LONG_VANISH = "invisibility_lingering_mirage", ROOM_FOR_MORE = "invisibility_room_for_more", UNSEEN_FORCE = "invisibility_assassin",
            VANISHING_SQUAD = "invisibility_smoke_and_mirrors", DRY = "invisibility_dry", NEVER_HERE = "invisibility_never_here";
    // Pressure
    public static final String PRESSURE_MINE = "invisibility_pressure_mine", SHIN_HIGH = "invisibility_shin_high", OUTSIDE = "invisibility_2_2",
            SQUEEZE = "invisibility_squeeze", IMPLOSION = "invisibility_claudes_lesson", SHRAPNEL = "invisibility_shrapnel",
            NOT_A_SOUND = "invisibility_not_a_sound", ON_EDGE = "invisibility_on_edge";

    private InvisibilitySkills() {}

    public static boolean has(ServerPlayer p, String id) { return SkillTreeService.has(p, id); }

    /** A node's own key, by what it's called. */
    public static AbilityAction action(SkillCatalog.Node node) {
        String what = node.id().substring("invisibility_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> !c.player().isSpectator() && canUse(c.player(), what))
                .activate(c -> activate(c.player(), what))
                .followUp(c -> followUp(c, what)).build();
    }
    static boolean activate(ServerPlayer p, String what) {
        return switch (what) {
            case "0_1" -> InvisibilityService.vanishingTouch(p);
            case "2_1" -> ForceFieldService.pinpoint(p);
            case "smoke_and_mirrors" -> InvisibilityService.vanishingSquad(p);
            case "pickpocket" -> ForceFieldService.disc(p);
            case "blindfold" -> Blindfold.cast(p);
            case "pressure_mine" -> PressureMine.plant(p);
            case "squeeze" -> ForceSkills.squeeze(p);
            case "not_a_sound" -> ForceSkills.hush(p);
            case "on_edge" -> ForceSkills.onEdge(p);
            default -> false;
        };
    }
    /** Whether a technique can be cast now (asked before its stamina is taken). */
    public static boolean canUse(ServerPlayer p, String mechanic) {
        return switch (mechanic) {
            case "blindfold" -> Blindfold.canUse(p);
            case "pressure_mine" -> PressureMine.canUse(p);
            default -> ForceSkills.canUse(p, mechanic);
        };
    }
    /** Second presses, before cooldown and stamina: into the blind one's blind spot; the mine's lit; off the disc. */
    public static boolean followUp(AbilityUseContext c, String mechanic) {
        return switch (mechanic) {
            case "blindfold" -> Blindfold.step(c.player());
            case "pressure_mine" -> PressureMine.detonate(c.player());
            case "pickpocket" -> ForceFieldService.endDisc(c.player());
            default -> false;
        };
    }
}
