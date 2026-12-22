package com.jayptucker.heroesevolved.time.intro.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the city is drawn: every write is clipped to one rectangle of columns, so the same plan can
 * build a chunk at a time or put back any patch of street exactly as it was. Panes, bars, fences,
 * walls and stairs are joined to their neighbours once a patch is done; signs get their words then. The level may be one
 * still being generated: the new world's towns (town/) draw their streets with it.
 */
public final class CityCanvas {
    /** No neighbour updates while drawing: nothing falls, flows or breaks halfway through a building. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    final WorldGenLevel level;
    final int x0, z0, x1, z1;
    private final List<BlockPos> shaped = new ArrayList<>();
    /** Everything written in the canvas's outermost columns: a pane or stair across the edge may need to join it. */
    private final List<BlockPos> edge = new ArrayList<>();
    private final Map<BlockPos, SignText> signs = new LinkedHashMap<>();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    /** On a canvas that only plans, what would have been written, and nothing touches the level. */
    private final Map<BlockPos, BlockState> plan;

    public CityCanvas(WorldGenLevel level, int x0, int z0, int x1, int z1) { this(level, x0, z0, x1, z1, null); }

    private CityCanvas(WorldGenLevel level, int x0, int z0, int x1, int z1, Map<BlockPos, BlockState> plan) {
        this.level = level;
        this.x0 = Math.min(x0, x1); this.z0 = Math.min(z0, z1);
        this.x1 = Math.max(x0, x1); this.z1 = Math.max(z0, z1);
        this.plan = plan;
    }

    /** A canvas that writes nothing and remembers every block drawn on it, for drawing a piece of the city somewhere else. */
    public static CityCanvas plan(WorldGenLevel level, int x0, int z0, int x1, int z1) {
        return new CityCanvas(level, x0, z0, x1, z1, new LinkedHashMap<>());
    }
    /** What a {@link #plan} canvas was given, last write per cell (air included). */
    public Map<BlockPos, BlockState> planned() { return plan; }
    /** The words of the signs drawn on a {@link #plan} canvas. */
    public Map<BlockPos, SignText> plannedSigns() { return signs; }

    public int x0() { return x0; }
    public int z0() { return z0; }
    public int x1() { return x1; }
    public int z1() { return z1; }
    public boolean in(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }
    /** Whether any of the rectangle lies on this canvas. */
    public boolean touches(int ax, int az, int bx, int bz) {
        return Math.max(ax, bx) >= x0 && Math.min(ax, bx) <= x1 && Math.max(az, bz) >= z0 && Math.min(az, bz) <= z1;
    }

    public void set(int x, int y, int z, BlockState state) {
        if (!in(x, z) || level.isOutsideBuildHeight(y)) return;
        if (plan != null) { plan.put(new BlockPos(x, y, z), state); return; }
        cursor.set(x, y, z);
        level.setBlock(cursor, state, FLAGS);
        if (x == x0 || x == x1 || z == z0 || z == z1) edge.add(cursor.immutable());
        Block block = state.getBlock();
        if (block instanceof IronBarsBlock || block instanceof FenceBlock || block instanceof WallBlock || block instanceof StairBlock)
            shaped.add(cursor.immutable());
    }
    public void set(int x, int y, int z, Block block) { set(x, y, z, block.defaultBlockState()); }

    public void fill(int ax, int ay, int az, int bx, int by, int bz, BlockState state) {
        for (int x = Math.max(Math.min(ax, bx), x0); x <= Math.min(Math.max(ax, bx), x1); x++)
            for (int z = Math.max(Math.min(az, bz), z0); z <= Math.min(Math.max(az, bz), z1); z++)
                for (int y = Math.min(ay, by); y <= Math.max(ay, by); y++) set(x, y, z, state);
    }
    public void fill(int ax, int ay, int az, int bx, int by, int bz, Block block) { fill(ax, ay, az, bx, by, bz, block.defaultBlockState()); }

    /** Empties a column from {@code from} up to whatever stands there now. */
    public void clearColumn(int x, int z, int from) {
        if (plan != null || !in(x, z)) return;
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
        for (int y = from; y < top; y++) {
            cursor.set(x, y, z);
            if (!level.getBlockState(cursor).isAir()) level.setBlock(cursor, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    /** Takes away anything growing at a cell; a block that isn't a plant stays. */
    public void cut(int x, int y, int z) {
        if (plan != null || !in(x, z)) return;
        BlockState s = level.getBlockState(cursor.set(x, y, z));
        if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES) || !s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty()) set(x, y, z, Blocks.AIR);
    }

    /** A wall sign on the face of the block behind it, facing out, with up to four lines. */
    public void sign(int x, int y, int z, Direction facing, Block wallSign, DyeColor color, boolean glow, String... lines) {
        if (!in(x, z)) return;
        set(x, y, z, wallSign.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        SignText text = new SignText().setColor(color).setHasGlowingText(glow);
        int first = lines.length >= 3 ? 0 : 1;
        for (int i = 0; i < lines.length && first + i < 4; i++) text = text.setMessage(first + i, Component.literal(lines[i]));
        signs.put(new BlockPos(x, y, z), text);
    }

    /**
     * Joins panes, bars, fences, walls and stairs to what now stands around them, and writes the signs. A patch is drawn
     * a chunk at a time, so a window pane on the last row of one chunk was joined before the wall beside it, in the next
     * chunk, was built: every block on this patch's edge also asks its neighbour across the edge to join it again.
     */
    public void finish() {
        if (plan != null) return;
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (BlockPos pos : edge)
            for (Direction side : Direction.Plane.HORIZONTAL) {
                near.setWithOffset(pos, side);
                if (!in(near.getX(), near.getZ())) reshape(near.immutable());
            }
        edge.clear();
        for (BlockPos pos : shaped) {
            reshape(pos);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                near.setWithOffset(pos, side);
                // A neighbour across the edge of this patch was drawn earlier: join it back to us.
                if (!in(near.getX(), near.getZ())) reshape(near.immutable());
            }
        }
        signs.forEach((pos, text) -> {
            if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) return;
            if (sign.getLevel() == null) {
                // Still being generated: a sign with no level can't be told its words, only loaded with them.
                net.minecraft.nbt.CompoundTag tag = sign.saveWithoutMetadata(level.registryAccess());
                SignText.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), text)
                        .ifSuccess(t -> tag.put("front_text", t));
                tag.putBoolean("is_waxed", true);
                sign.loadWithComponents(tag, level.registryAccess());
                return;
            }
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.setChanged();
        });
        shaped.clear();
        signs.clear();
    }

    private void reshape(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block instanceof IronBarsBlock || block instanceof FenceBlock || block instanceof WallBlock || block instanceof StairBlock)) return;
        BlockState joined = Block.updateFromNeighbourShapes(state, level, pos);
        if (joined != state) level.setBlock(pos, joined, FLAGS);
    }

    // ------------------------------------------------------------------
    // Block states
    // ------------------------------------------------------------------

    public static BlockState stairs(Block block, Direction facing, boolean upsideDown) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }
    public static BlockState slab(Block block, boolean top) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }
    public static BlockState trapdoor(Block block, Direction facing, boolean top, boolean open) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, facing)
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, top ? Half.TOP : Half.BOTTOM)
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, open);
    }
    public static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
    }
    public static BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, axis);
    }
    public static BlockState hangingLantern(Block lantern) {
        return lantern.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
    }

    /** A closed door, both halves, opening outward along {@code facing}. */
    public void door(int x, int y, int z, Block door, Direction facing) {
        door(x, y, z, door, facing, net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT, false);
    }

    /**
     * Double doors: one at ({@code x}, {@code z}) and its partner a step {@code along}, both facing {@code facing}, hinged
     * on their outer sides (the leaf on the facing's counter-clockwise side has its hinge on the left).
     */
    public void doubleDoor(int x, int y, int z, Block door, Direction facing, Direction along, boolean open) {
        var left = net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT;
        var right = net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT;
        boolean firstOnLeft = along == facing.getClockWise();
        door(x, y, z, door, facing, firstOnLeft ? left : right, open);
        door(x + along.getStepX(), y, z + along.getStepZ(), door, facing, firstOnLeft ? right : left, open);
    }

    public void door(int x, int y, int z, Block door, Direction facing, net.minecraft.world.level.block.state.properties.DoorHingeSide hinge,
                     boolean open) {
        BlockState lower = door.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, facing)
                .setValue(net.minecraft.world.level.block.DoorBlock.HINGE, hinge)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, open)
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
        set(x, y, z, lower);
        set(x, y + 1, z, lower.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
    }
}
