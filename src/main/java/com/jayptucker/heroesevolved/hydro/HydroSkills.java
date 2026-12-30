package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key ({@link HydroNodes}); the rest act by being learned. */
public final class HydroSkills {
    private HydroSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> HydroNodes.canUse(c.player(), node.id()))
                .activate(c -> HydroNodes.activate(c.player(), node.id()))
                .followUp(c -> { Press.down(c.player(), node.id()); return node.id().equals("hydro_water_spout") && HydroNodes.drop(c.player()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
