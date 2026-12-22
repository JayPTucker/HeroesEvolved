package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key. The signatures and the Supers have their own runners; the rest act by being learned. */
public final class AuroraSkills {
    private AuroraSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring("aurora_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), NewPowers.AURORA) && AuroraNodes.canUse(c.player(), id))
                .activate(c -> AuroraNodes.activate(c.player(), id))
                // Marks the key as down (Hang is held), and takes the free second press of what is toggled.
                .followUp(c -> { Press.down(c.player(), node.id()); return AuroraNodes.again(c.player(), id); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
