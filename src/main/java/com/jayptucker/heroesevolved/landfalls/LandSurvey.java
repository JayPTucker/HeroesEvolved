package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.landfalls.Chart.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;

/**
 * What the country is, square by square, for the Navigator's sheet: asked of the world's generator by its biomes alone (as
 * {@code newworld/LandingSpots} does), so no chunk is made for it. Biomes a terrain mod adds are known by the tags they carry.
 */
public final class LandSurvey {
    private LandSurvey() {}

    /** The country at a column, asked high up, where no cave has a biome of its own. */
    public static Land at(ServerLevel world, int x, int z) {
        Holder<Biome> biome = world.getChunkSource().getGenerator().getBiomeSource()
                .getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(world.getMaxBuildHeight() - 1), QuartPos.fromBlock(z), world.getChunkSource().randomState().sampler());
        if (biome.is(BiomeTags.IS_DEEP_OCEAN)) return Land.DEEP;
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) return Land.SEA;
        if (biome.is(BiomeTags.IS_BEACH)) return Land.SHORE;
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) return Land.HIGH;
        if (biome.is(Tags.Biomes.IS_SWAMP)) return Land.MARSH;
        if (biome.value().coldEnoughToSnow(new BlockPos(x, world.getSeaLevel(), z))) return Land.SNOW;
        if (biome.is(Tags.Biomes.IS_DESERT) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA)) return Land.DRY;
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE)) return Land.WOOD;
        return Land.PLAIN;
    }

    /** The fewest squares of water in a wood, or of land in the sea, that are worth drawing. */
    private static final int POND = 14, ISLET = 5;

    /** Leaves out what is smaller than the pencil: a pond, a bead of a stream, an islet takes after whatever is beside it. */
    static byte[] drawn(byte[] land) {
        byte[] out = land.clone();
        boolean[] seen = new boolean[land.length];
        int[] patch = new int[land.length];
        for (int first = 0; first < land.length; first++) {
            if (seen[first]) continue;
            boolean wet = wet(land[first]);
            int n = 0, beside = -1;
            patch[n++] = first;
            seen[first] = true;
            for (int k = 0; k < n; k++) for (int side = 0; side < 4; side++) {
                int col = patch[k] % ChartLayout.COLS + (side == 0 ? 1 : side == 1 ? -1 : 0), row = patch[k] / ChartLayout.COLS + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (col < 0 || row < 0 || col >= ChartLayout.COLS || row >= ChartLayout.ROWS) continue;
                int next = row * ChartLayout.COLS + col;
                if (wet(land[next]) != wet) beside = next;
                else if (!seen[next]) { seen[next] = true; patch[n++] = next; }
            }
            if (beside >= 0 && n < (wet ? POND : ISLET)) for (int k = 0; k < n; k++) out[patch[k]] = land[beside];
        }
        return out;
    }
    private static boolean wet(byte land) { return land <= Land.SEA.ordinal(); }
}
