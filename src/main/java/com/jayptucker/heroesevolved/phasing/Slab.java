package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.entity.BlockDebris;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The ground that came out of a hole, in one piece: the very blocks that were there, held together, so it is exactly the shape of
 * what it left. It moves and turns as one. A stone, a boulder and the disc of a Rising Mountain are all one of these.
 */
final class Slab {
    final ServerLevel level;
    /** What most of it is, for its dust and what it does to whoever it hits. */
    final BlockState block;
    /** From its middle to its top, and to its side. */
    final double half, wide;
    private final List<BlockDebris> parts = new ArrayList<>();
    private final List<Vec3> offsets = new ArrayList<>();
    Vec3 at;
    float yaw, pitch;

    private Slab(ServerLevel level, BlockState block, Vec3 at, double half, double wide) { this.level = level; this.block = block; this.at = at; this.half = half; this.wide = wide; }

    /** The ground of these cells, {@code depth} deep, where it lies. */
    static Slab of(ServerLevel level, List<BlockPos> cells, int depth) {
        double x = 0, y = 0, z = 0, far = 0;
        for (BlockPos c : cells) { x += c.getX() + .5; y += c.getY() + 1; z += c.getZ() + .5; }
        int n = cells.size();
        Vec3 mid = new Vec3(x / n, y / n - depth / 2.0, z / n);
        for (BlockPos c : cells) far = Math.max(far, Math.max(Math.abs(c.getX() + .5 - mid.x), Math.abs(c.getZ() + .5 - mid.z)) + .5);
        Slab slab = new Slab(level, level.getBlockState(cells.get(0)), mid, depth / 2.0, far);
        for (BlockPos c : cells) for (int d = 0; d < depth; d++) {
            BlockPos at = c.below(d);
            BlockState state = level.getBlockState(at);
            if (state.getCollisionShape(level, at).isEmpty() || state.hasBlockEntity()) state = EarthGeometry.construct(slab.block);
            slab.part(state, Vec3.atCenterOf(at).subtract(mid), 1);
        }
        return slab;
    }
    /** One loose piece: a pebble, a disc, a kicked stone. */
    static Slab one(ServerLevel level, BlockState block, Vec3 at, float size, float squash) {
        Slab slab = new Slab(level, block, at, size * squash / 2, size / 2);
        slab.part(block, Vec3.ZERO, size, squash);
        return slab;
    }

    /** A hand of it, open and palm forward, about as tall as {@code size}. */
    static Slab hand(ServerLevel level, BlockState block, Vec3 at, float size) {
        Slab slab = new Slab(level, block, at, size / 2, size / 3);
        slab.part(block, new Vec3(0, -size * .2, 0), size * .56F, 1);
        double[] tall = {.36, .46, .42, .3};
        for (int i = 0; i < 4; i++) slab.part(block, new Vec3((i - 1.5) * size * .155, size * (.08 + tall[i] / 2), 0), size * .125F, (float) (tall[i] / .125));
        slab.part(block, new Vec3(size * .39, -size * .1, 0), size * .16F, 1.7F);
        return slab;
    }

    private void part(BlockState state, Vec3 offset, float size) { part(state, offset, size, 1); }
    private void part(BlockState state, Vec3 offset, float size, float squash) {
        BlockDebris d = new BlockDebris(level, state.isAir() ? Blocks.STONE.defaultBlockState() : state, size, squash);
        d.setPos(at.add(offset));
        d.setCustomName(Component.translatable("entity.heroesevolved.earth_rock"));
        level.addFreshEntity(d);
        parts.add(d);
        offsets.add(offset);
    }

    /** Where a point {@code offset} from its middle is, the way it is turned now. */
    Vec3 point(Vec3 offset) {
        Vector3f v = new Quaternionf().rotationYXZ((float) -Math.toRadians(yaw), (float) Math.toRadians(pitch), 0).transform(offset.toVector3f());
        return at.add(v.x, v.y, v.z);
    }
    void place(Vec3 to, float yaw, float pitch) {
        at = to; this.yaw = yaw; this.pitch = pitch;
        for (int i = 0; i < parts.size(); i++) {
            BlockDebris d = parts.get(i);
            d.setPos(point(offsets.get(i)));
            d.setYRot(yaw); d.setXRot(pitch);
        }
    }
    void place(Vec3 to) { place(to, yaw, pitch); }
    boolean gone() { return parts.isEmpty() || parts.get(0).isRemoved(); }
    BlockDebris body() { return parts.get(0); }
    int size() { return parts.size(); }
    void discard() { parts.forEach(BlockDebris::discard); parts.clear(); offsets.clear(); }
}
