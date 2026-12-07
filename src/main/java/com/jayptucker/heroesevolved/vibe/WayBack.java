package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Way Back: from Power Level {@link #LEVEL}, Breach's wheel holds one more destination, where the viber last died
 * (vanilla's own {@code LastDeathLocation}, so a grave mod's grave or corpse is there to be reached; nothing here
 * touches it). Picking it and holding Breach opens a breach there like any frequency, in any world a breach can reach
 * and without World Frequency, and it stays open {@link #LIFETIME} ticks so there is time to get back through.
 *
 * <p>The spot itself is often why the viber died: lava, the void, a cave-in. The exit opens at the nearest place a body
 * can stand within {@link #NEAR} blocks across and {@link #VERTICAL} up or down, else on the surface within {@link #FAR}
 * (not under a ceiling like the Nether's), else nowhere. A world border and ground the viber may not build on refuse it
 * (probed with {@link WorldMutationPolicy#mayAffect}, which posts no event), and the mod's own story and boss worlds are
 * sealed to it as they are to every breach.</p>
 */
public final class WayBack {
    /** The Power Level that adds Where You Fell to the wheel. Below it the wheel doesn't show it at all. */
    public static final int LEVEL = 10;
    /** Ticks the way back stays open once it has: twice an ordinary frequency's, time to reach a grave and return. */
    public static final int LIFETIME = 600;
    /** How far the exit may move from the death spot to find ground: across, up or down, and across on the surface. */
    public static final int NEAR = 16, VERTICAL = 12, FAR = 24;

    private WayBack() {}

    /** A native viber at Power Level {@link #LEVEL} or more. */
    public static boolean unlocked(ServerPlayer player) {
        return VibeService.nativePower(player) && PlayerProgressionService.getPowerLevel(player) >= LEVEL;
    }

    /** Where the player last died, as a destination (its feet the middle of the block they died in), or null. */
    public static @Nullable VibeFrequencies.Frequency frequency(ServerPlayer player) {
        GlobalPos death = player.getLastDeathLocation().orElse(null);
        if (death == null) return null;
        return new VibeFrequencies.Frequency("", "", death.dimension().location(), Vec3.atBottomCenterOf(death.pos()), 0);
    }

    /** The world the player died in, if it still exists (sealed or not). */
    static @Nullable ServerLevel world(ServerPlayer player, VibeFrequencies.Frequency death) {
        return player.server.getLevel(ResourceKey.create(Registries.DIMENSION, death.dimension()));
    }

    /**
     * Why the way back can't open from here, as a {@code vibe.heroesevolved.*} key, or null if it can try. The ground
     * itself (and whether it is protected) is only known once the place has loaded: {@link #exit} and
     * {@link #protectedAt} answer that.
     */
    public static @Nullable String refusal(ServerPlayer player) {
        if (!VibeService.nativePower(player)) return "no_frequency";
        if (PlayerProgressionService.getPowerLevel(player) < LEVEL) return "slot_locked";
        VibeFrequencies.Frequency death = frequency(player);
        if (death == null) return "way_back.none";
        ServerLevel world = world(player, death);
        if (world == null) return "way_back.lost";
        if (!VibeBreaches.travelWorld(world)) return "way_back.sealed";
        if (!world.getWorldBorder().isWithinBounds(death.feet().x, death.feet().z)) return "way_back.border";
        if (world == player.serverLevel() && death.feet().distanceToSqr(player.position()) < 25) return "way_back.here";
        return null;
    }

    /** Every chunk the search may look in is ready. */
    static boolean loaded(ServerLevel level, VibeFrequencies.Frequency death) {
        BlockPos base = BlockPos.containing(death.feet());
        return level.hasChunksAt(base.offset(-FAR, 0, -FAR), base.offset(FAR, 0, FAR));
    }

    /**
     * The exit nearest the death spot: an upright mouth on ground a body can stand on, with room round it and a safe
     * landing beyond it (the same test every breach exit passes). Null if nothing within reach will hold one.
     */
    static @Nullable VibeBreaches.Mouth exit(ServerPlayer player, ServerLevel level, VibeFrequencies.Frequency death) {
        BlockPos died = BlockPos.containing(death.feet());
        int top = level.getMaxBuildHeight() - 3, bottom = level.getMinBuildHeight() + 1;
        // Died in the void (or above the world): look from the nearest height there is.
        Vec3 from = new Vec3(death.feet().x, Mth.clamp(death.feet().y, bottom, top), death.feet().z);
        int cy = Mth.floor(from.y);
        List<Vec3> spots = new ArrayList<>();
        for (int dx = -NEAR; dx <= NEAR; dx++) {
            for (int dz = -NEAR; dz <= NEAR; dz++) {
                if (dx * dx + dz * dz > NEAR * NEAR) continue;
                for (int dy = -VERTICAL; dy <= VERTICAL; dy++) {
                    int y = cy + dy;
                    if (y < bottom || y > top) continue;
                    BlockPos feet = new BlockPos(died.getX() + dx, y, died.getZ() + dz);
                    if (standable(level, feet)) spots.add(Vec3.atBottomCenterOf(feet));
                }
            }
        }
        VibeBreaches.Mouth mouth = first(player, level, spots, from);
        if (mouth != null || level.dimensionType().hasCeiling()) return mouth;
        // Nothing near: the open surface of the columns round it (a void death off an island's edge, a deep pit).
        spots.clear();
        for (int dx = -FAR; dx <= FAR; dx++) {
            for (int dz = -FAR; dz <= FAR; dz++) {
                if (dx * dx + dz * dz > FAR * FAR) continue;
                int x = died.getX() + dx, z = died.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, cy, z))) continue;
                BlockPos feet = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (feet.getY() > bottom && feet.getY() <= top && standable(level, feet)) spots.add(Vec3.atBottomCenterOf(feet));
            }
        }
        return first(player, level, spots, new Vec3(from.x, 0, from.z));
    }

    /** The nearest of {@code spots} to {@code from} (flat when {@code from.y} is 0) where a breach exit fits. */
    private static @Nullable VibeBreaches.Mouth first(ServerPlayer player, ServerLevel level, List<Vec3> spots, Vec3 from) {
        boolean flat = from.y == 0;
        spots.sort(Comparator.comparingDouble(spot -> flat ? spot.subtract(from).horizontalDistanceSqr() : spot.distanceToSqr(from)));
        for (Vec3 spot : spots) {
            if (level == player.serverLevel() && spot.distanceToSqr(player.position()) < 16) continue;
            for (int turn : new int[]{0, 90, 180, -90}) {
                VibeBreaches.Mouth mouth = VibeBreaches.Mouth.upright(level, spot, Vec3.directionFromRotation(0, player.getYRot() + turn));
                if (VibeBreaches.exitFits(player, mouth)) return mouth;
            }
        }
        return null;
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

    /** Whether the ground at this exit is the kind the viber may not change (a protected area, adventure play, the border). */
    static boolean protectedAt(ServerPlayer player, VibeBreaches.Mouth exit) {
        Vec3 arrival = exit.arrival(player, 1);
        return !WorldMutationPolicy.mayAffect(player, exit.level(), BlockPos.containing(exit.feet()))
                || !WorldMutationPolicy.mayAffect(player, exit.level(), BlockPos.containing(arrival));
    }
}
