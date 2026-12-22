package com.jayptucker.heroesevolved.meteor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The crater someone struck out of the new world's ground, for a showing of it (cutscene/Cutscenes; newworld/Landfall):
 * the same bowl, scorched floor and heaped rim an {@link Impact} leaves, dug at once and quietly (no block beside it is
 * told, nothing drops, falls, grows or is remembered), and {@link #fill} puts every block back as it was.
 */
public final class ShownCrater {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final ServerLevel level;
    /** What stood where it changed anything, in the order it did. */
    private final Map<BlockPos, BlockState> was = new LinkedHashMap<>();

    private ShownCrater(ServerLevel level) { this.level = level; }

    /** Digs what {@link Meteors#landing} would at {@code at}: nothing, in water or where the ground is not to be broken. */
    public static ShownCrater dig(ServerLevel level, Vec3 at, float strike) {
        ShownCrater crater = new ShownCrater(level);
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || Meteors.wet(level, at)) return crater;
        BlockPos center = BlockPos.containing(at);
        int r = Math.round(MeteorGeometry.crater(false) * strike), round = r + Impact.GONE;
        // The trees over it and beside it.
        for (int dx = -round; dx <= round; dx++) for (int dz = -round; dz <= round; dz++) {
            if (dx * dx + dz * dz > round * round) continue;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(center.getX() + dx, 0, center.getZ() + dz);
            for (int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) - 1; y >= center.getY() - r; y--) {
                p.setY(y);
                BlockState s = level.getBlockState(p);
                if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)) crater.put(p.immutable(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        }
        for (BlockPos p : Impact.bowl(center, r)) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && s.getFluidState().isEmpty() && s.getDestroySpeed(level, p) >= 0) crater.put(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        Impact.dress(level, center, r, false, false, false, level.random, crater::put);
        return crater;
    }

    private void put(BlockPos p, BlockState s) {
        BlockState before = level.getBlockState(p);
        if (before == s || level.getBlockEntity(p) != null) return;
        was.putIfAbsent(p.immutable(), before);
        level.setBlock(p, s, QUIET);
    }

    /** The ground as it was, from the bottom up (sand put back over a hole would fall into it). */
    public void fill() {
        List<BlockPos> all = new ArrayList<>(was.keySet());
        all.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        for (BlockPos p : all) level.setBlock(p, was.get(p), QUIET);
        was.clear();
    }

    /** How many blocks it changed (tests). */
    public int size() { return was.size(); }
}
