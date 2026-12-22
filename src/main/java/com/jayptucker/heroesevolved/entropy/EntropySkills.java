package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key; the rest act by being learned. */
public final class EntropySkills {
    private EntropySkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring("entropy_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), NewPowers.ENTROPY) && EntropyNodes.canUse(c.player(), id))
                .activate(c -> EntropyNodes.activate(c.player(), id))
                .followUp(c -> { Press.down(c.player(), node.id()); return false; })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
