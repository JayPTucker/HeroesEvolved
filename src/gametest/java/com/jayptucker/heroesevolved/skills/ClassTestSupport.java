package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * A class must be chosen before any skill can be learned ({@link SkillCatalog#classChosen}). Tests that buy skills
 * choose Support first: its perk acts only on and near allies, so a lone test player's numbers don't change.
 */
public final class ClassTestSupport {
    private ClassTestSupport() {}

    /** Chooses the player's Support class, unless a class is already chosen. */
    public static void chooseClass(GameTestHelper h, ServerPlayer player) {
        String power = PlayerAbilityService.getData(player).assignedPower().orElseThrow().getKey().getPath();
        var build = SkillTreeService.build(player, PlayerAbilityService.getData(player).assignedPower().orElseThrow().getKey());
        if (SkillCatalog.chosenStyle(power, build).isPresent()) return;
        var support = SkillCatalog.styles(power).stream().filter(n -> n.role().equals("support")).findFirst().orElseThrow();
        h.assertTrue(SkillTreeService.purchase(player, support.id()), "A class is chosen before any skill: " + support.id());
    }
}
