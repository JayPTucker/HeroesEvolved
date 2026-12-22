package com.jayptucker.heroesevolved.heavyweight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * What a thing made of blocks looks like while a Heavyweight has it: a block, a tree with its crown, a slab of the ground.
 * Read by both sides. {@code laid}: it stood upright and is carried lying along the body, its foot ahead and its top behind.
 */
public record HeftShape(List<Cell> cells, boolean laid) {
    public record Cell(BlockPos at, BlockState state) {}
    public static final HeftShape NONE = new HeftShape(List.of(), false);
    /** What one shape can be made of. */
    public static final int MOST = 72;

    public static HeftShape one(BlockState state) { return new HeftShape(List.of(new Cell(BlockPos.ZERO, state)), false); }

    public boolean empty() { return cells.isEmpty(); }
    public BlockState first() { return cells.isEmpty() ? Blocks.DIRT.defaultBlockState() : cells.get(0).state(); }

    /** The middle of it, from the lowest corner of the cell it was taken by. */
    public Vec3 middle() {
        if (cells.isEmpty()) return new Vec3(.5, .5, .5);
        // A tree balances on its trunk, not on its crown.
        List<Cell> weigh = laid ? cells.stream().filter(c -> c.state().is(net.minecraft.tags.BlockTags.LOGS)).toList() : cells;
        if (weigh.isEmpty()) weigh = cells;
        int x0 = 999, y0 = 999, z0 = 999, x1 = -999, y1 = -999, z1 = -999;
        for (Cell c : weigh) {
            x0 = Math.min(x0, c.at().getX()); y0 = Math.min(y0, c.at().getY()); z0 = Math.min(z0, c.at().getZ());
            x1 = Math.max(x1, c.at().getX() + 1); y1 = Math.max(y1, c.at().getY() + 1); z1 = Math.max(z1, c.at().getZ() + 1);
        }
        return new Vec3((x0 + x1) / 2.0, (y0 + y1) / 2.0, (z0 + z1) / 2.0);
    }
    public int size(Direction.Axis axis) {
        int low = 999, high = -999;
        for (Cell c : cells) { int v = c.at().get(axis); low = Math.min(low, v); high = Math.max(high, v + 1); }
        return cells.isEmpty() ? 1 : high - low;
    }
    /** Half its height as it is held. */
    public double half() { return laid ? .5 : size(Direction.Axis.Y) / 2.0; }
    /** Half its width at the widest, for a hit and for the frame it is seen in. */
    public double reach() { return Math.max(size(Direction.Axis.X), Math.max(size(Direction.Axis.Y), size(Direction.Axis.Z))) / 2.0; }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        int[] out = new int[cells.size() * 2];
        for (int i = 0; i < cells.size(); i++) {
            BlockPos at = cells.get(i).at();
            out[i * 2] = (at.getX() + 128 & 255) << 16 | (at.getY() + 128 & 255) << 8 | at.getZ() + 128 & 255;
            out[i * 2 + 1] = Block.getId(cells.get(i).state());
        }
        tag.putIntArray("cells", out);
        tag.putBoolean("laid", laid);
        return tag;
    }
    public static HeftShape load(CompoundTag tag) {
        int[] in = tag.getIntArray("cells");
        if (in.length < 2) return NONE;
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i + 1 < in.length && cells.size() < MOST; i += 2)
            cells.add(new Cell(new BlockPos((in[i] >> 16 & 255) - 128, (in[i] >> 8 & 255) - 128, (in[i] & 255) - 128), Block.stateById(in[i + 1])));
        return new HeftShape(List.copyOf(cells), tag.getBoolean("laid"));
    }
}
