package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.TreeMap;

/**
 * What a test that asks for the open sky ({@code skyAccess = true}) gets on top of having no lid: nothing hanging over it. Test plots
 * stand a few blocks apart, and the game clears only twenty blocks over the one it is about to use, so a ship or a tower another test
 * left hung over a plot now and then, and Flight wouldn't wake there ({@code Danger.openSky}).
 */
final class OpenSky {
    private OpenSky() {
    }

    /** The same test, that begins by clearing the sky over its plot. */
    static TestFunction over(TestFunction f) {
        if (!f.skyAccess())
            return f;
        return new TestFunction(f.batchName(), f.testName(), f.structureName(), f.rotation(), f.maxTicks(), f.setupTicks(), f.required(), f.manualOnly(),
                f.maxAttempts(), f.requiredSuccesses(), true, helper -> {
            clear(helper, f.testName());
            f.function().accept(helper);
        });
    }

    private static void clear(GameTestHelper h, String test) {
        ServerLevel level = h.getLevel();
        AABB plot = h.getBounds();
        int roof = Mth.ceil(plot.maxY);
        Map<String, Integer> found = new TreeMap<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(plot.minX); x < plot.maxX; x++)
            for (int z = Mth.floor(plot.minZ); z < plot.maxZ; z++)
                for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; y > roof; y--) {
                    BlockState there = level.getBlockState(at.set(x, y, z));
                    if (there.isAir())
                        continue;
                    found.merge(there.getBlock().getDescriptionId() + " " + (y - roof) + " up", 1, Integer::sum);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
        if (found.isEmpty())
            return;
        HeroesEvolved.LOGGER.warn("Left by another test over {}, at {}: {}", test, BlockPos.containing(plot.getCenter()).toShortString(), found);
        LoadedGround.lit(h, BlockPos.containing(plot.getCenter()));
    }
}
