package com.jayptucker.heroesevolved.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * The nearest generated structure that also passes a test of ours (a town with an observatory, a relay station nobody has
 * turned round), which the game's own search can't ask. It works out where structures start, nearest ring of regions first,
 * and never makes the land itself.
 */
public final class Finder {
    private Finder() {}

    /** The nearest {@code which} to {@code near} that {@code wanted} accepts, within {@code rings} regions, or null. */
    public static @Nullable StructureStart nearest(ServerLevel level, ResourceKey<Structure> which, BlockPos near, int rings, Predicate<StructureStart> wanted) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(which).orElse(null);
        if (holder == null || !level.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
        var state = level.getChunkSource().getGeneratorState();
        StructureStart best = null;
        double closest = Double.MAX_VALUE;
        for (var placement : state.getPlacementsForStructure(holder)) {
            if (!(placement instanceof RandomSpreadStructurePlacement spread)) continue;
            int cx = near.getX() >> 4, cz = near.getZ() >> 4, space = spread.spacing();
            for (int ring = 0; ring <= rings; ring++) {
                // A nearer one can only be in the next ring out if this one's best isn't nearer than that ring's edge.
                if (best != null && closest < sq((ring - 1.0) * space * 16)) break;
                for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
                    ChunkPos at = spread.getPotentialStructureChunk(state.getLevelSeed(), cx + i * space, cz + j * space);
                    double d = at.getMiddleBlockPosition(near.getY()).distSqr(near);
                    if (d >= closest || !spread.isStructureChunk(state, at.x, at.z)) continue;
                    var chunk = level.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS);
                    StructureStart start = level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), holder.value(), chunk);
                    if (start != null && start.isValid() && wanted.test(start)) { best = start; closest = d; }
                }
            }
        }
        return best;
    }

    private static double sq(double v) { return v <= 0 ? 0 : v * v; }
}
