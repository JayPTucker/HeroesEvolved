package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key; the rest act by being learned. */
public final class PyroSkills {
    private PyroSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), ModAbilities.PYROKINESIS_ID) && PyroNodes.canUse(c.player(), node.mechanic()))
                .activate(c -> PyroNodes.activate(c.player(), node.mechanic()))
                .followUp(c -> { Press.down(c.player(), node.id()); return node.mechanic().equals("wingbeat") && Wingbeat.again(c.player()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
