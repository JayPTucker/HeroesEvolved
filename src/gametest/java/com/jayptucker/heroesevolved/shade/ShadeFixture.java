package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/** What a test of another power's needs of Shade: their shadows home, and an hour with the sky over the plot clear. */
public final class ShadeFixture {
    private ShadeFixture() {}

    /** Somebody has been put somewhere else: where the dark is has to be asked again. */
    public static void moved() { Shadows.clear(); }
    public static void rested(NewHero hero) { Umbra.UMBRA.fill(hero.p); }
    /** In the full suite another test's blocks can be standing over the plot, and then there truly is no sun on it. The lid stays: a barrier throws no shadow. */
    public static void hour(GameTestHelper h, int time) {
        h.getLevel().setDayTime(time);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-3, 2, -3), at.offset(15, 58, 15))) if (!h.getLevel().getBlockState(b).isAir() && !h.getLevel().getBlockState(b).is(Blocks.BARRIER)) h.getLevel().setBlock(b, Blocks.AIR.defaultBlockState(), 18);
        Shadows.clear();
    }
}
