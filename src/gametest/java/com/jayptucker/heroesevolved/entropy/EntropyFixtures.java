package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What some of Entropy's presses need in front of them before the sweep can press them: an old foe, a wall, a pillar. */
public final class EntropyFixtures {
    private EntropyFixtures() {}

    public static void rested(NewHero hero) { Grey.GREY.fill(hero.p); }
    /** Old there now, by {@code hero}'s hand, without waiting for it to run. */
    public static void old(NewHero hero, LivingEntity t, Place at) { Places.ripen(hero.p, t, at); }
    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        Grey.GREY.fill(hero.p);
        if (how != Press.SNEAK) return;
        switch (move) {
            case "entropy_give_way", "entropy_hand_it_on" -> { foe.setPos(hero.p.position().add(0, 0, 2)); for (Place at : Place.ALL) Places.ripen(hero.p, foe, at); }
            case "entropy_old_ground" -> { foe.setPos(hero.p.position().add(3, 0, 3)); post(hero, false); }
            default -> {}
        }
    }
    /** The foe is in reach and looked at, as it would be. */
    public static void aim(NewHero hero, LivingEntity foe, String move, Press how) {
        if (move.equals("entropy_old_ground") && how == Press.SNEAK) return;
        if (how != Press.SPRINT) { Vec3 at = hero.p.position(); foe.setPos(at.x, foe.getY(), at.z + 2); }
        hero.look(Casts.centre(foe));
    }
    /** A wall three wide and high, or one pillar, and a look at it. */
    public static void post(NewHero hero, boolean pillar) {
        BlockPos foot = BlockPos.containing(hero.p.position().add(0, .1, 2));
        for (int x = pillar ? 0 : -1; x <= (pillar ? 0 : 1); x++) for (int y = 0; y < (pillar ? 6 : 3); y++) hero.h.getLevel().setBlockAndUpdate(foot.offset(x, y, 0), Blocks.STONE_BRICKS.defaultBlockState());
        hero.look(Vec3.atCenterOf(foot.above()));
    }
}
