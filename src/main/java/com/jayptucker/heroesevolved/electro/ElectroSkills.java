package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key; the rest act by being learned. */
public final class ElectroSkills {
    private ElectroSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring("electrokinesis_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), ModAbilities.ELECTROKINESIS_ID) && ElectroNodes.canUse(c.player(), id))
                .activate(c -> ElectroNodes.activate(c.player(), id))
                .followUp(c -> { Press.down(c.player(), node.id()); return id.equals("opposites_attract") && OppositesAttract.second(c.player()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
