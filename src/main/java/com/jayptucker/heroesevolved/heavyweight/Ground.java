package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.time.FixedInTime;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What comes out of the world, and how it goes back. Blocks taken up leave a {@link Hole}: held open while they are
 * carried, filled in {@link HeavyweightGeometry#GROUND_BACK} ticks after they are thrown, and never filled in when what
 * was taken has been set down for good. {@link TemporaryBlocks} keeps the record, so a crash fills them in too. In a
 * story's place or a boss's arena nothing comes up at all: whoever lifts there gets a copy.
 */
final class Ground {
    /** Blocks taken up together. {@code copy}: they never really came up. */
    static final class Hole {
        final ServerLevel level;
        final List<BlockPos> cells;
        long backAt = Long.MAX_VALUE;
        Hole(ServerLevel level, List<BlockPos> cells) { this.level = level; this.cells = new ArrayList<>(cells); }
        /** Whatever came out of it has been let go: it fills in from now. */
        void close(int ticks) { if (backAt == Long.MAX_VALUE) backAt = level.getGameTime() + ticks; }
        /** What came out of it stands somewhere else now. */
        void keep() { for (BlockPos at : cells) TemporaryBlocks.keep(level, at); cells.clear(); }
    }
    private static final List<Hole> HOLES = new ArrayList<>();
    /** How long past its time a hole waits for whoever stands in it. */
    private static final int WAITS = 600;

    private Ground() {}

    /** A place that belongs to a fight or a scene: what is lifted here is a copy. */
    static boolean copied(ServerLevel level, BlockPos at) { return FixedInTime.scene(level.dimension()) || FixedInTime.ground(level, at); }

    /** A whole, solid, natural block that hands could get out; {@code own} lets a player's blocks and what is stored in one come too. */
    static boolean comesUp(ServerPlayer p, ServerLevel level, BlockPos at, boolean own) {
        if (!level.hasChunkAt(at) || level.isOutsideBuildHeight(at)) return false;
        BlockState state = level.getBlockState(at);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, at) < 0 || state.is(Weighing.NEVER_BLOCK)
                || state.getCollisionShape(level, at).isEmpty() || TemporaryBlocks.isTemporary(level, at)) return false;
        if (level.getBlockEntity(at) != null && !(own && state.is(Weighing.STORE))) return false;
        return (own || !PlayerBuilt.is(level, at)) && (copied(level, at) || WorldMutationPolicy.mayAffect(p, level, at));
    }

    /** Takes {@code cells} up. Null if none of them came; in a story's place the hole is empty and nothing has changed. */
    static Hole take(ServerPlayer p, ServerLevel level, List<BlockPos> cells) {
        if (cells.isEmpty()) return null;
        Hole hole = new Hole(level, List.of());
        if (copied(level, cells.get(0))) return hole;
        boolean wall = !level.getBlockState(cells.get(0)).is(BlockTags.LOGS) && !level.canSeeSky(cells.get(0).above(2));
        for (BlockPos at : cells) {
            // A flower on a block that goes would hang there: it goes first, and comes back last.
            BlockPos over = at.above();
            BlockState plant = level.getBlockState(over);
            if (!cells.contains(over) && !plant.isAir() && plant.getCollisionShape(level, over).isEmpty() && plant.getFluidState().isEmpty()
                    && !PlayerBuilt.is(level, over)) {
                BlockPos top = over.above();
                if (level.getBlockState(top).is(plant.getBlock()) && lift(p, level, top)) hole.cells.add(top);
                if (lift(p, level, over)) hole.cells.add(over);
            }
            if (lift(p, level, at)) hole.cells.add(0, at);
        }
        if (hole.cells.isEmpty()) return null;
        HOLES.add(hole);
        if (wall) remembered(p, level, cells.get(0));
        return hole;
    }
    private static boolean lift(ServerPlayer p, ServerLevel level, BlockPos at) {
        return TemporaryBlocks.lift(level, at, HeavyweightGeometry.GROUND_BACK + WAITS, p);
    }

    /** People in a town see who pulled a piece of it out, and don't forget it at once. */
    private static void remembered(ServerPlayer p, ServerLevel level, BlockPos at) {
        if (!Villages.inVillage(level, at)) return;
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(at).inflate(16), v -> !v.isSleeping()))
            v.getGossips().add(p.getUUID(), GossipType.MINOR_NEGATIVE, 4);
    }

    /** The solid cells of a slab {@code half} each way round {@code at}, on the ground's own top. */
    static List<BlockPos> slab(ServerPlayer p, ServerLevel level, BlockPos at, int half) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            for (int y = 1; y >= -1; y--) {
                BlockPos cell = at.offset(x, y, z);
                if (!level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty()) continue;
                if (comesUp(p, level, cell, false) && level.getBlockState(cell).isCollisionShapeFullBlock(level, cell)) { out.add(cell); break; }
            }
        }
        out.sort(Comparator.comparingDouble(c -> c.distSqr(at)));
        return out;
    }

    /** The highest solid top at or under {@code at}, within {@code down} blocks: where a thing would rest. */
    static Vec3 floor(ServerLevel level, Vec3 at, int down) {
        BlockPos.MutableBlockPos cell = BlockPos.containing(at.x, at.y + .5, at.z).mutable();
        for (int i = 0; i <= down + 1; i++, cell.move(Direction.DOWN)) {
            if (!level.hasChunkAt(cell)) return at;
            var shape = level.getBlockState(cell).getCollisionShape(level, cell);
            if (!shape.isEmpty()) return new Vec3(at.x, cell.getY() + shape.max(Direction.Axis.Y), at.z);
        }
        return at;
    }

    /** The tree whose trunk {@code at} is part of: its logs, then its leaves, nearest first; empty if it isn't one that grew. */
    static List<BlockPos> tree(ServerPlayer p, ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at).is(BlockTags.LOGS)) return List.of();
        Set<BlockPos> logs = new LinkedHashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(at));
        logs.add(at);
        while (!next.isEmpty()) {
            BlockPos log = next.poll();
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                if (logs.contains(near) || Math.abs(near.getX() - at.getX()) > 7 || Math.abs(near.getZ() - at.getZ()) > 7
                        || !level.getBlockState(near).is(BlockTags.LOGS)) continue;
                if (PlayerBuilt.is(level, near)) return List.of();
                logs.add(near.immutable()); next.add(near.immutable());
                if (logs.size() > 90) return List.of();
            }
        }
        Set<BlockPos> crown = new LinkedHashSet<>(), seen = new HashSet<>(logs);
        List<BlockPos> edge = new ArrayList<>(logs);
        for (int out = 0; out < 4 && crown.size() < 170; out++) {
            List<BlockPos> further = new ArrayList<>();
            for (BlockPos from : edge) for (Direction way : Direction.values()) {
                BlockPos near = from.relative(way);
                if (!seen.add(near) || crown.size() >= 170 || !leaf(level.getBlockState(near))) continue;
                crown.add(near); further.add(near);
            }
            edge = further;
        }
        // A cabin's posts are logs too: something that grew has a crown.
        if (logs.size() < 3 || crown.size() < 5) return List.of();
        List<BlockPos> all = new ArrayList<>(logs);
        all.sort(Comparator.comparingInt(BlockPos::getY));
        all.addAll(crown);
        for (BlockPos cell : all.subList(0, logs.size())) if (!comesUp(p, level, cell, false)) return List.of();
        return all;
    }
    private static boolean leaf(BlockState state) {
        return state.is(BlockTags.LEAVES) && !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT))
                || state.is(BlockTags.WART_BLOCKS) || state.is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT);
    }

    /** What {@code cells} look like held, from the one it was taken by; a big crown is thinned to what can be drawn. */
    static HeftShape shape(ServerLevel level, List<BlockPos> cells, BlockPos by, boolean laid) {
        List<HeftShape.Cell> out = new ArrayList<>();
        int logs = 0;
        for (BlockPos at : cells) if (level.getBlockState(at).is(BlockTags.LOGS)) logs++;
        int rest = cells.size() - logs, room = Math.max(0, HeftShape.MOST - logs), i = 0;
        for (BlockPos at : cells) {
            BlockState state = level.getBlockState(at);
            boolean trunk = state.is(BlockTags.LOGS);
            if (!trunk && rest > room && laid && (long) i++ * room / rest == (long) i * room / rest) continue;
            if (out.size() >= HeftShape.MOST) break;
            out.add(new HeftShape.Cell(at.subtract(by), state));
        }
        return new HeftShape(List.copyOf(out), laid);
    }

    static void tick() {
        if (HOLES.isEmpty()) return;
        for (Hole hole : List.copyOf(HOLES)) {
            long now = hole.level.getGameTime();
            if (hole.cells.isEmpty()) { HOLES.remove(hole); continue; }
            if (hole.backAt == Long.MAX_VALUE) {
                if (now % 100 == 0) for (BlockPos at : hole.cells) TemporaryBlocks.refresh(hole.level, at, HeavyweightGeometry.GROUND_BACK + WAITS, null);
                continue;
            }
            if (now < hole.backAt) continue;
            boolean late = now > hole.backAt + WAITS - 40;
            // From the bottom up, a few at a time, and never round somebody's legs.
            int filled = 0;
            for (var it = hole.cells.iterator(); it.hasNext() && filled < 6; ) {
                BlockPos at = it.next();
                if (!late && !hole.level.getEntitiesOfClass(LivingEntity.class, new AABB(at), LivingEntity::isAlive).isEmpty()) continue;
                TemporaryBlocks.restoreBlock(hole.level, at);
                it.remove(); filled++;
            }
            if (filled > 0 && !hole.cells.isEmpty() && now % 3 == 0) {
                BlockPos at = hole.cells.get(0);
                hole.level.playSound(null, at, net.minecraft.sounds.SoundEvents.ROOTED_DIRT_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, .5F, .8F);
            }
        }
    }
    static void clear() {
        for (Hole hole : HOLES) for (BlockPos at : hole.cells) TemporaryBlocks.restoreBlock(hole.level, at);
        HOLES.clear();
    }
}
