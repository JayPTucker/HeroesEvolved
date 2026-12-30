package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.entity.QuakeDebrisEntity;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Real terrain an awakening breaks, growing outward from a point over a few ticks, at most 768 positions a tick and never
 * into chunks that aren't loaded. Flight's take-off ({@link #takeoff}) is a shallow bowl blown out of the ground the flyer
 * leaves from, {@link #TAKEOFF_RADIUS} across and {@link #TAKEOFF_DEPTH} deep, its blocks dropped as items.
 *
 * <p>Spawn protection, the world border, blocks nothing can break, fluids and cancelled break events are respected, and
 * it never happens in the city or a Temporal Snapshot. Breaks go through the normal block API, so rewinds record them.</p>
 */
final class Crater {
    static final int TAKEOFF_RADIUS = 4, TAKEOFF_DEPTH = 2, TAKEOFF_TICKS = 4;
    private static final int BUDGET = 768;

    private final BlockPos center;
    private final List<BlockPos> offsets;
    private final double radius;
    private final int ticks;
    private int cursor;
    private int broken;

    private Crater(BlockPos center, List<BlockPos> offsets, double radius, int ticks) {
        this.center = center.immutable();
        this.offsets = offsets;
        this.radius = radius;
        this.ticks = ticks;
    }

    private static final List<BlockPos> BOWL = bowl();

    /** The bowl a flyer's take-off blows out under {@code feet}: its blocks drop. */
    static Crater takeoff(BlockPos feet) { return new Crater(feet, BOWL, TAKEOFF_RADIUS, TAKEOFF_TICKS); }

    int broken() { return broken; }
    boolean finished() { return cursor >= offsets.size(); }

    /** The bowl: what stands at foot level and the ground under it, an ellipsoid {@code TAKEOFF_DEPTH} blocks deep. */
    private static List<BlockPos> bowl() {
        List<BlockPos> offsets = new ArrayList<>();
        int r = TAKEOFF_RADIUS, d = TAKEOFF_DEPTH;
        for (int y = -d; y <= 0; y++) for (int z = -r; z <= r; z++)
            for (int x = -r; x <= r; x++) {
                // Foot level clears the whole width; each block down is narrower.
                double across = (x * x + z * z) / (double) (r * r), down = y * y / (double) ((d + .5) * (d + .5));
                if (across + down <= 1) offsets.add(new BlockPos(x, y, z));
            }
        offsets.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
        return List.copyOf(offsets);
    }

    /** Breaks what the crater has reached by {@code tick} (from 1); true once it is all done. */
    boolean advance(ServerPlayer player, int tick) {
        ServerLevel level = player.serverLevel();
        if (TimeIntroService.isCity(level)
                || !player.mayBuild()) {
            cursor = offsets.size();
            return true;
        }
        double reach = Math.min(radius, Math.max(0, tick) * radius / (double) ticks);
        int budget = BUDGET;
        while (cursor < offsets.size() && budget-- > 0) {
            BlockPos offset = offsets.get(cursor);
            if (offset.distSqr(BlockPos.ZERO) > reach * reach + .01) break;
            cursor++;
            BlockPos pos = center.offset(offset);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(player, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0) continue;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) continue;
            if (level.destroyBlock(pos, true, player)) {
                broken++;
                if (broken % 3 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.08);
                }
                if (broken % 4 == 0) {
                    Vec3 outward = Vec3.atCenterOf(pos).subtract(Vec3.atCenterOf(center)).normalize();
                    QuakeDebrisEntity.launch(level, state, Vec3.atCenterOf(pos),
                            outward.scale(0.3).add(0, 0.6, 0));
                }
            }
        }
        return cursor >= offsets.size();
    }
}
