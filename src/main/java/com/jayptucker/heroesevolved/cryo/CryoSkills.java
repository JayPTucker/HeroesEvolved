package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/** The tree's nodes that go on a key ({@link CryoNodes}); the rest act by being learned. */
public final class CryoSkills {
    private CryoSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> CryoNodes.canUse(c.player(), node.id()))
                .activate(c -> CryoNodes.activate(c.player(), node.id(), c.abilityLevel(), c.modifierHeld() || c.player().isShiftKeyDown()))
                .followUp(c -> { Press.down(c.player(), node.id()); return CryoNodes.followUp(c.player(), node.id()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
}
