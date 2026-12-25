package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The active nodes of Mirage's tree as actions ({@link MirageNodes} does them). */
public final class MirageSkills {
    private MirageSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring("mirage_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> NewPowers.wields(c.player(), NewPowers.MIRAGE) && MirageNodes.canUse(c.player(), id))
                .activate(c -> MirageNodes.activate(c.player(), id))
                .followUp(c -> { Press.down(c.player(), node.id()); return MirageNodes.again(c.player(), id); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
