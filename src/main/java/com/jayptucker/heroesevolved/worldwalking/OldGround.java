package com.jayptucker.heroesevolved.worldwalking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * What the ground is to a body walking in the old land, asked by {@code mixin/OldLandCollisionMixin} for every block any
 * body meets: so {@link #any} is one field read, and stays false until somebody walks. Both sides answer from the same
 * snapshot: the server through {@link Walk}, a client through {@code client/ClientExiles} for its own player.
 */
public final class OldGround {
    /** One side's answer: the old land's block at a place, for a body that is walking in it. */
    public interface Walkers {
        boolean walks(Entity body);
        /** Null where the land isn't known. */
        @Nullable BlockState state(Entity body, BlockPos pos);
    }

    /** A sea holds a walker up: nobody has to swim in a memory of water. */
    private static final VoxelShape SEA = Block.box(0, 0, 0, 16, 14, 16);

    private static volatile @Nullable Walkers server, client;

    private OldGround() {}

    static void server(@Nullable Walkers walkers) { server = walkers; }
    public static void client(@Nullable Walkers walkers) { client = walkers; }

    public static boolean any() { return server != null || client != null; }

    /** The old land's shape there, or null for a body that isn't walking in it. */
    public static @Nullable VoxelShape shape(BlockPos pos, CollisionContext context) {
        if (!(context instanceof EntityCollisionContext c) || c.getEntity() == null) return null;
        Entity body = c.getEntity();
        Walkers of = body.level().isClientSide ? client : server;
        if (of == null || !of.walks(body)) return null;
        BlockState state = of.state(body, pos);
        // Past what is known there is nowhere to go.
        return state == null ? Shapes.block() : shape(state, pos);
    }

    static VoxelShape shape(BlockState state, BlockPos pos) {
        VoxelShape own = state.getCollisionShape(EmptyBlockGetter.INSTANCE, pos);
        return own.isEmpty() && !state.getFluidState().isEmpty() ? SEA : own;
    }

    /** Whether {@code at} is inside that block of the old land. */
    public static boolean solid(BlockState state, BlockPos pos, net.minecraft.world.phys.Vec3 at) {
        VoxelShape own = shape(state, pos);
        if (own.isEmpty()) return false;
        for (var box : own.toAabbs()) if (box.move(pos).contains(at)) return true;
        return false;
    }
}
