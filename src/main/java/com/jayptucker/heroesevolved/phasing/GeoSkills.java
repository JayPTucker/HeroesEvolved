package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key ({@link GeoNodes}); the rest act by being learned. */
public final class GeoSkills {
    private GeoSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> GeoNodes.canUse(c.player(), node.id()))
                .activate(c -> GeoNodes.activate(c.player(), node.id()))
                .followUp(c -> { Press.down(c.player(), node.id()); return GeoNodes.followUp(c.player(), node.id()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
