package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The active nodes of Shade's tree as actions ({@link ShadeNodes} does them). */
public final class ShadeSkills {
    private ShadeSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring("shade_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), NewPowers.SHADE) && ShadeNodes.canUse(c.player(), id))
                .activate(c -> ShadeNodes.activate(c.player(), id))
                .followUp(c -> { Press.down(c.player(), node.id()); return ShadeNodes.again(c.player(), id); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
