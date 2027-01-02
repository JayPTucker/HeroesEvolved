package com.jayptucker.heroesevolved.village;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Somewhere for someone to stand: where travellers, newcomers and those who answer a call set their feet. */
public final class Ground {
    private Ground() {}

    /**
     * Somewhere to stand near {@code (x, z)}, close to height {@code nearY}: down from a little above it to the first
     * floor with headroom, or up out of the ground if that is solid. Unloaded ground answers {@code nearY}.
     */
    public static Vec3 at(ServerLevel level, double x, double z, double nearY) {
        BlockPos column = BlockPos.containing(x, nearY, z);
        if (!level.hasChunkAt(column)) return new Vec3(x, nearY, z);
        int y0 = (int) Math.floor(nearY) + 2;
        if (open(level, column.atY(y0)) && open(level, column.atY(y0 + 1))) {
            for (int y = y0; y > y0 - 32; y--) if (stand(level, column.atY(y))) return new Vec3(column.getX() + .5, y, column.getZ() + .5);
        } else {
            for (int y = y0; y < y0 + 32; y++) if (stand(level, column.atY(y))) return new Vec3(column.getX() + .5, y, column.getZ() + .5);
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        return new Vec3(column.getX() + .5, top, column.getZ() + .5);
    }

    private static boolean open(ServerLevel level, BlockPos p) {
        var s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }

    private static boolean stand(ServerLevel level, BlockPos p) {
        return open(level, p) && open(level, p.above()) && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty();
    }

    /** Whether {@code e} only unloaded: it is still alive in its saved chunk, and this reference to it is stale. */
    public static boolean unloaded(Entity e) {
        return e != null && e.isRemoved() && (e.getRemovalReason() == null || !e.getRemovalReason().shouldDestroy());
    }
}
