package com.jayptucker.heroesevolved.styles;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.skills.SkillCatalog;

/**
 * The castable action behind a class node: its Ultimate ({@link Ultimates}), the player's Super. It is pressed on the
 * Super key only, costs no stamina and has no cooldown: it waits on a full {@link SuperMeter}, and casting it spends
 * the whole meter.
 */
public final class StyleSkills {
    private StyleSkills() {}

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> SuperMeter.ready(c) && Ultimates.canUse(c, node.mechanic()))
                .activate(c -> {
                    if (!Ultimates.cast(c, node.mechanic())) return false;
                    SuperMeter.spend(c.player());
                    return true;
                })
                .build();
    }
}
