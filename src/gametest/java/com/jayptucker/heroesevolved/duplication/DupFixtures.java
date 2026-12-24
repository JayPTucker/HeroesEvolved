package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.world.entity.LivingEntity;

/** What some of Duplication's moves want to be there first, for the sweeps of every power's moves. */
public final class DupFixtures {
    private DupFixtures() {}

    /** Only the one they look at folds in, and only one that is out can have its arms folded. */
    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        if (move.equals("duplication_fold_in") && how == Press.SNEAK) out(hero, 1);
        hero.look(Casts.centre(foe));
    }
    public static void node(NewHero hero, LivingEntity foe, String node) {
        if (node.equals("duplication_even_shares")) out(hero, 2);
        if (node.equals("duplication_errand")) {
            var chest = hero.p.blockPosition().offset(3, 0, 2);
            hero.h.getLevel().setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            DuplicationNodes.opened(hero.p, chest);
        }
        hero.look(Casts.centre(foe));
    }
    static void out(NewHero hero, int n) {
        Selves s = Selves.of(hero.p);
        for (int i = 0; i < n; i++) hero.ok(s.stepOut(null, One.Job.FOLLOW, true) != null, "Fixture: another steps out: " + hero.told);
    }
}
