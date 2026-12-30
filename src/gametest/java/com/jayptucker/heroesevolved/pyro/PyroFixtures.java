package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.world.entity.LivingEntity;

/** What a move of Pyrokinesis's wants to find before it can be pressed. */
public final class PyroFixtures {
    private PyroFixtures() {}

    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        if (how != Press.SNEAK) return;
        foe.setRemainingFireTicks(200);
        if (move.equals(PyroMoves.Move.STORM.key)) PyroMoves.press(hero.p, PyroMoves.Move.STORM, Press.TAP);
    }
}
