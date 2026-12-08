package com.jayptucker.heroesevolved.vibe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Where near a place a breach's far mouth can open: the nearest ground a body can stand on within {@link #NEAR} blocks
 * across and {@link #VERTICAL} up or down, else (under an open sky) on the surface within {@link #FAR}, each spot then
 * passing the exit test every breach passes ({@link VibeBreaches#exitFits}). One question in one place: the way back
 * asks it round where the viber fell ({@link WayBack#exit}), and a vision round what it showed
 * ({@link VibeVisions#exit}). A vision used to try only three blocks round one spot beside what it showed, so a friend
 * in a cave or a crowded room was out of reach, though the vision had just said to breach to them (Trello #232).
 */
final class BreachGround {
    /** How far the exit may move to find ground: across, up or down, and across on the surface. */
    static final int NEAR = 16, VERTICAL = 12, FAR = 24;
    /** A far mouth never opens this close to the viber (Breach refuses a destination within five blocks). */
    static final double CLEAR_OF_VIBER = 4;
    /** Eye height of someone standing at a spot, for whether they could see what they came for. */
    private static final double EYE = 1.62;
    /** Each spot faces the way it was asked to first, then turns a quarter at a time. */
    private static final int[] TURNS = {0, 90, 180, -90};

    private BreachGround() {}

    /** Every column the search may look in round {@code around} is ready. */
    static boolean loaded(ServerLevel level, Vec3 around) {
        BlockPos base = BlockPos.containing(around);
        return level.hasChunksAt(base.offset(-FAR, 0, -FAR), base.offset(FAR, 0, FAR));
    }

    /**
     * The far mouth nearest {@code from}: an upright mouth on ground a body can stand on, with room round it and a safe
     * landing beyond it. Each spot first faces {@code facing} (a yaw, worked out for that spot), then turns. With
     * {@code sees}, spots with a clear view of it come first, so a breach to a friend in a cave opens in the cave with
     * them, not on the hill over it. Null if nothing within reach holds one.
     */
    static @Nullable VibeBreaches.Mouth nearest(ServerPlayer player, ServerLevel level, Vec3 from,
                                                ToDoubleFunction<Vec3> facing, @Nullable Vec3 sees) {
        int top = level.getMaxBuildHeight() - 3, bottom = level.getMinBuildHeight() + 1;
        // From the void (or above the world): look from the nearest height there is.
        Vec3 start = new Vec3(from.x, Mth.clamp(from.y, bottom, top), from.z);
        BlockPos base = BlockPos.containing(start);
        List<Vec3> spots = new ArrayList<>();
        for (int dx = -NEAR; dx <= NEAR; dx++) {
            for (int dz = -NEAR; dz <= NEAR; dz++) {
                if (dx * dx + dz * dz > NEAR * NEAR) continue;
                for (int dy = -VERTICAL; dy <= VERTICAL; dy++) {
                    int y = base.getY() + dy;
                    if (y < bottom || y > top) continue;
                    BlockPos feet = new BlockPos(base.getX() + dx, y, base.getZ() + dz);
                    if (standable(level, feet)) spots.add(Vec3.atBottomCenterOf(feet));
                }
            }
        }
        VibeBreaches.Mouth mouth = first(player, level, spots, start, false, facing, sees);
        if (mouth != null || level.dimensionType().hasCeiling()) return mouth;
        // Nothing near: the open surface of the columns round it (a fall off an island's edge, a deep pit, a flyer).
        spots.clear();
        for (int dx = -FAR; dx <= FAR; dx++) {
            for (int dz = -FAR; dz <= FAR; dz++) {
                if (dx * dx + dz * dz > FAR * FAR) continue;
                int x = base.getX() + dx, z = base.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, base.getY(), z))) continue;
                BlockPos feet = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (feet.getY() > bottom && feet.getY() <= top && standable(level, feet)) spots.add(Vec3.atBottomCenterOf(feet));
            }
        }
        return first(player, level, spots, start, true, facing, sees);
    }

    /** The nearest of {@code spots} to {@code from} (across only, when {@code flat}) where a breach exit fits. */
    private static @Nullable VibeBreaches.Mouth first(ServerPlayer player, ServerLevel level, List<Vec3> spots, Vec3 from,
                                                      boolean flat, ToDoubleFunction<Vec3> facing, @Nullable Vec3 sees) {
        spots.sort(Comparator.comparingDouble(spot -> flat ? spot.subtract(from).horizontalDistanceSqr() : spot.distanceToSqr(from)));
        boolean here = level == player.serverLevel();
        double clear = CLEAR_OF_VIBER * CLEAR_OF_VIBER;
        if (sees != null) {
            for (Vec3 spot : spots) {
                if (here && spot.distanceToSqr(player.position()) < clear || !sees(level, spot, sees)) continue;
                VibeBreaches.Mouth mouth = fit(player, level, spot, facing);
                if (mouth != null) return mouth;
            }
        }
        for (Vec3 spot : spots) {
            if (here && spot.distanceToSqr(player.position()) < clear) continue;
            VibeBreaches.Mouth mouth = fit(player, level, spot, facing);
            if (mouth != null) return mouth;
        }
        return null;
    }

    private static @Nullable VibeBreaches.Mouth fit(ServerPlayer player, ServerLevel level, Vec3 spot, ToDoubleFunction<Vec3> facing) {
        float yaw = (float) facing.applyAsDouble(spot);
        for (int turn : TURNS) {
            VibeBreaches.Mouth mouth = VibeBreaches.Mouth.upright(level, spot, Vec3.directionFromRotation(0, yaw + turn));
            if (VibeBreaches.exitFits(player, mouth)) return mouth;
        }
        return null;
    }

    /** Whether someone standing at {@code spot} could see {@code target}. */
    private static boolean sees(ServerLevel level, Vec3 spot, Vec3 target) {
        return level.clip(new ClipContext(spot.add(0, EYE, 0), target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /**
     * A cheap first test, on block states alone: a solid, harmless floor and two blocks of dry, open air above it. The
     * exit test that follows checks the body, the mouth's room and the landing properly.
     */
    static boolean standable(ServerLevel level, BlockPos feet) {
        if (!level.hasChunkAt(feet)) return false;
        BlockPos floor = feet.below();
        var below = level.getBlockState(floor);
        if (below.getCollisionShape(level, floor).isEmpty() || below.is(BlockTags.FIRE) || below.is(Blocks.MAGMA_BLOCK)
                || below.is(Blocks.CACTUS) || below.is(Blocks.POWDER_SNOW) || !below.getFluidState().isEmpty()) return false;
        for (BlockPos body : new BlockPos[]{feet, feet.above()}) {
            var state = level.getBlockState(body);
            if (!state.getCollisionShape(level, body).isEmpty() || !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE)
                    || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE)) return false;
        }
        return true;
    }
}
