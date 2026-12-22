package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.List;

/**
 * Where someone comes down in the new world (docs/the-new-world.md, "Landfall"): on land, one to two kilometres from
 * whoever came down before them, so the first job is finding each other. Asked of the world's generator (its biomes and
 * its height), never of chunks, so nothing is generated until the chosen spot is.
 */
public final class LandingSpots {
    private LandingSpots() {}

    /** A spot to come down on in {@code world}, the ground's height at it as its y (the generator's, before trees). */
    public static BlockPos pick(ServerLevel world, List<BlockPos> taken, RandomSource random) {
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < NewWorldGeometry.TRIES; i++) {
            BlockPos at = candidate(taken, random);
            double nearest = nearest(taken, at);
            if (!taken.isEmpty() && nearest < NewWorldGeometry.NEVER_NEARER) continue;
            int y = height(world, at.getX(), at.getZ());
            boolean land = land(world, at.getX(), y, at.getZ());
            boolean apart = taken.isEmpty() || nearest >= NewWorldGeometry.APART_LEAST && nearest <= NewWorldGeometry.APART_MOST + 200;
            if (land && apart) return new BlockPos(at.getX(), y, at.getZ());
            // Otherwise the best seen: land first, then a distance near the band.
            double score = (land ? 10000 : 0) - (taken.isEmpty() ? 0 : Math.abs(nearest - (NewWorldGeometry.APART_LEAST + NewWorldGeometry.APART_MOST) / 2.0));
            if (score > bestScore) { bestScore = score; best = new BlockPos(at.getX(), y, at.getZ()); }
        }
        if (best != null) return best;
        // Nothing far enough from everyone: straight out from the farthest.
        BlockPos from = taken.isEmpty() ? BlockPos.ZERO : taken.get(taken.size() - 1);
        int x = from.getX() + NewWorldGeometry.APART_LEAST + 300, z = from.getZ();
        return new BlockPos(x, height(world, x, z), z);
    }

    private static BlockPos candidate(List<BlockPos> taken, RandomSource random) {
        if (taken.isEmpty()) {
            double a = random.nextDouble() * Math.PI * 2, d = random.nextDouble() * NewWorldGeometry.FIRST_WITHIN;
            return BlockPos.containing(Math.cos(a) * d, 0, Math.sin(a) * d);
        }
        // Out from someone already down, a kilometre or two.
        BlockPos from = taken.get(random.nextInt(taken.size()));
        double a = random.nextDouble() * Math.PI * 2;
        double d = NewWorldGeometry.APART_LEAST + random.nextDouble() * (NewWorldGeometry.APART_MOST - NewWorldGeometry.APART_LEAST);
        return BlockPos.containing(from.getX() + Math.cos(a) * d, 0, from.getZ() + Math.sin(a) * d);
    }

    private static double nearest(List<BlockPos> taken, BlockPos at) {
        double best = Double.MAX_VALUE;
        for (BlockPos p : taken) {
            double dx = p.getX() - at.getX(), dz = p.getZ() - at.getZ();
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
        }
        return best;
    }

    /** The ground's height at a column, from the generator (no chunk is made). */
    public static int height(ServerLevel world, int x, int z) {
        ChunkGenerator generator = world.getChunkSource().getGenerator();
        RandomState state = world.getChunkSource().randomState();
        return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world, state);
    }

    /** Whether a column has water standing on it, from the generator. A cave's mouth is low ground too, so its height alone doesn't say. */
    public static boolean water(ServerLevel world, int x, int z) {
        ChunkGenerator generator = world.getChunkSource().getGenerator();
        RandomState state = world.getChunkSource().randomState();
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, world, state) > generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world, state);
    }

    /** Dry land above the sea, not a river or an ocean, by the generator's own biomes. */
    static boolean land(ServerLevel world, int x, int y, int z) {
        if (y <= world.getSeaLevel() + 1) return false;
        RandomState state = world.getChunkSource().randomState();
        Holder<Biome> biome = world.getChunkSource().getGenerator().getBiomeSource()
                .getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), state.sampler());
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_BEACH);
    }
}
