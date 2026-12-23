package com.jayptucker.heroesevolved.worldwalking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * What the ground is to a body walking in the old land. Its steps ask {@link #collide} ({@code mixin/OldLandStepMixin});
 * whatever else asks what a block is to it (does a body fit here, is it at an edge) asks {@link #shape}
 * ({@code mixin/OldLandCollisionMixin}), as every block any body meets does: so {@link #any} is one field read, and stays
 * false until somebody walks. Both sides answer from the same snapshot: the server through {@link Walk}, a client through
 * {@code client/ClientExiles} for its own player.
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

    /**
     * How far {@code body}, walking in the old land, can go of {@code way}: the game's own rules for what stops a body and
     * what it steps up on, asked of that land alone; null for anyone else. It isn't left to the world's own look for blocks,
     * because that is about this world's: with Lithium in the game it passes over every stretch that is all air here, which
     * is just where a walker may be standing, and they would fall.
     */
    public static @Nullable Vec3 collide(Entity body, Vec3 way) {
        Walkers of = body.level().isClientSide ? client : server;
        if (of == null || !of.walks(body)) return null;
        if (way.lengthSqr() == 0) return way;
        AABB box = body.getBoundingBox();
        List<VoxelShape> bodies = body.level().getEntityCollisions(body, box.expandTowards(way));
        Vec3 gone = slide(way, box, around(of, body, box.expandTowards(way), bodies));
        boolean lands = way.y < 0 && gone.y != way.y;
        double step = body.maxUpStep();
        if (step <= 0 || !lands && !body.onGround() || gone.x == way.x && gone.z == way.z) return gone;
        // Something is in the way: over the lowest edge of it that gets them any further.
        AABB from = lands ? box.move(0, gone.y, 0) : box;
        List<VoxelShape> near = around(of, body, from.expandTowards(way.x, step, way.z).expandTowards(0, -1e-5, 0), bodies);
        TreeSet<Double> edges = new TreeSet<>();
        for (VoxelShape shape : near) for (double y : shape.getCoords(Direction.Axis.Y)) if (y >= from.minY && y - from.minY <= step) edges.add(y - from.minY);
        for (double up : edges) {
            Vec3 over = slide(new Vec3(way.x, up, way.z), from, near);
            if (over.horizontalDistanceSqr() > gone.horizontalDistanceSqr()) return over.add(0, from.minY - box.minY, 0);
        }
        return gone;
    }
    /** Every shape a body moving inside {@code within} can meet: the old land's, whatever {@code bodies} are solid, and the border. */
    private static List<VoxelShape> around(Walkers of, Entity body, AABB within, List<VoxelShape> bodies) {
        List<VoxelShape> out = new ArrayList<>(bodies);
        var border = body.level().getWorldBorder();
        if (border.isInsideCloseToBorder(body, within)) out.add(border.getCollisionShape());
        // One lower as well: a fence stands half a block over its own.
        for (BlockPos at : BlockPos.betweenClosed(Mth.floor(within.minX - 1e-7), Mth.floor(within.minY - 1e-7) - 1, Mth.floor(within.minZ - 1e-7),
                Mth.floor(within.maxX + 1e-7), Mth.floor(within.maxY + 1e-7), Mth.floor(within.maxZ + 1e-7))) {
            BlockState state = of.state(body, at);
            VoxelShape shape = state == null ? Shapes.block() : shape(state, at);
            if (!shape.isEmpty()) out.add(shape.move(at.getX(), at.getY(), at.getZ()));
        }
        return out;
    }
    /** Down (or up) first, then along whichever way is the longer. */
    private static Vec3 slide(Vec3 way, AABB box, List<VoxelShape> shapes) {
        double y = way.y == 0 ? 0 : Shapes.collide(Direction.Axis.Y, box, shapes, way.y), x = way.x, z = way.z;
        box = box.move(0, y, 0);
        boolean zFirst = Math.abs(x) < Math.abs(z);
        if (zFirst) { z = Shapes.collide(Direction.Axis.Z, box, shapes, z); box = box.move(0, 0, z); }
        if (x != 0) { x = Shapes.collide(Direction.Axis.X, box, shapes, x); box = box.move(x, 0, 0); }
        if (!zFirst && z != 0) z = Shapes.collide(Direction.Axis.Z, box, shapes, z);
        return new Vec3(x, y, z);
    }

    static VoxelShape shape(BlockState state, BlockPos pos) {
        VoxelShape own = state.getCollisionShape(EmptyBlockGetter.INSTANCE, pos);
        return own.isEmpty() && !state.getFluidState().isEmpty() ? SEA : own;
    }

    /** Whether {@code at} is inside that block of the old land. */
    public static boolean solid(BlockState state, BlockPos pos, Vec3 at) {
        VoxelShape own = shape(state, pos);
        if (own.isEmpty()) return false;
        for (var box : own.toAabbs()) if (box.move(pos).contains(at)) return true;
        return false;
    }
}
