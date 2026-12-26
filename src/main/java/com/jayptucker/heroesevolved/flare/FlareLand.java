package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.hazard.Scorch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.ore.OreItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static com.jayptucker.heroesevolved.flare.FlareGeometry.*;

/**
 * What the flare's heat does to the land under open sky by day, round every player under its sun ({@link FlareSky}), from its last day
 * on (the user, December 19, 2026: "the ground will scorch over time, and at some point, water will boil ... grass will
 * die"). Each second {@link FlareGeometry#LAND_SAMPLES} columns round each player are looked at:
 * <ul>
 *   <li>grass, podzol, mycelium and moss die back to dirt, and plants burn away (some left as dead bushes), more as the
 *   heat builds; after the hit, crops too;</li>
 *   <li>snow melts and ice thaws;</li>
 *   <li>a desert's sand fuses here and there into Dayglass;</li>
 *   <li>after the hit, bare dirt parches to coarse dirt, more each day ({@link FlareGeometry#afterHit});</li>
 *   <li>now and then a flammable top (leaves, a wooden roof, dry grass) catches fire, and fire spreads as it always
 *   does: builds can burn ({@link FlareGeometry#kindle});</li>
 *   <li>about a day after the hit, open water boils by day ({@link FlareGeometry#boiling}): each client draws its
 *   bubbles and steam round itself ({@code client/FlareBoiling}), and {@link SolarFlare} scalds what is in it.</li>
 * </ul>
 * Nothing under a Sky Shield that is running ({@code helix/MeteorDeflector}), under a roof or a tree (the sky must be in full view, {@code canSeeSky}), in rain, past the world border or
 * where a chunk isn't loaded. The land changes only where {@code mobGriefing} allows (as Starfall's craters and an
 * overload's scorch do), fires only where {@code doFireTick} does. Nothing posts a break event: no player breaks these.
 */
public final class FlareLand {
    private FlareLand() {}

    /** One second of the flare on the land round {@code p}; {@code fire}: how much of its fire there is. */
    static void second(ServerLevel level, ServerPlayer p, float heat, float swelter, float fire) {
        if (heat <= 0 || !level.isDay() || !FlareSky.sunlit(level.dimension())) return;
        RandomSource random = level.getRandom();
        boolean griefing = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        boolean fires = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK) && (fire >= 1 || random.nextFloat() < fire);
        for (int i = 0; i < LAND_SAMPLES; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * LAND_REACH;
            column(level, BlockPos.containing(p.getX() + Math.cos(a) * d, 0, p.getZ() + Math.sin(a) * d), random, heat, swelter, griefing, fires);
        }
    }

    /** One column's top, at {@code column}'s x and z: what the heat does there, if anything. Returns what it did. */
    public static Change column(ServerLevel level, BlockPos column, RandomSource random, float heat, float swelter, boolean griefing, boolean fires) {
        if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) return Change.NONE;
        // The top: the first block that stops movement or holds water (leaves, a roof, the ground, the sea), and above it.
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below(), above = surface.above();
        if (!level.canSeeSky(above) || level.isRainingAt(above) || com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(level, surface)) return Change.NONE;
        BlockState plant = level.getBlockState(above), ground = level.getBlockState(surface);
        float after = afterHit(swelter);
        // Open water: boiling once the land has gone far enough (drawn by each client; nothing to change here).
        if (level.getFluidState(surface).is(FluidTags.WATER)) return boiling(swelter) ? Change.BOILED : Change.NONE;
        // Snow melts, ice thaws.
        if (griefing && plant.is(Blocks.SNOW) && random.nextFloat() < MELT * heat) {
            level.removeBlock(above, false);
            return Change.MELTED;
        }
        if (griefing && (ground.is(Blocks.ICE) || ground.is(Blocks.FROSTED_ICE)) && random.nextFloat() < MELT * heat) {
            level.setBlockAndUpdate(surface, IceBlock.meltsInto());
            level.neighborChanged(surface, IceBlock.meltsInto().getBlock(), surface);
            return Change.MELTED;
        }
        // Now and then something in the open catches fire.
        if (fires && random.nextFloat() < kindle(heat, swelter)) {
            if (plant.isAir() && ground.isFlammable(level, surface, Direction.UP) || Scorch.burnable(plant) && plant.isFlammable(level, above, Direction.UP)) {
                BlockState fire = BaseFireBlock.getState(level, above);
                if (fire.canSurvive(level, above)) {
                    level.setBlockAndUpdate(above, fire);
                    return Change.KINDLED;
                }
            }
        }
        if (!griefing) return Change.NONE;
        // Desert sand fuses, now and then, into Dayglass (docs/new-ores.md): never two close together.
        if (ground.is(Blocks.SAND) && random.nextFloat() < FUSE * heat && NewWorld.is(level) && level.getBiome(surface).is(OreItems.HAS_DAYGLASS) && !fusedNear(level, surface)) {
            level.setBlockAndUpdate(surface, OreItems.DAYGLASS_ORE.get().defaultBlockState());
            level.playSound(null, surface, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, .6F);
            return Change.FUSED;
        }
        // Grass and plants die.
        if (random.nextFloat() < WITHER * heat) {
            boolean died = false;
            if (Scorch.burnable(plant) && !plant.is(Blocks.DEAD_BUSH)) {
                // A tall plant's upper half goes with its lower one (its shape update).
                BlockState bush = Blocks.DEAD_BUSH.defaultBlockState();
                level.setBlockAndUpdate(above, random.nextInt(3) == 0 && bush.canSurvive(level, above) ? bush : Blocks.AIR.defaultBlockState());
                died = true;
            } else if (after > 0 && plant.is(BlockTags.CROPS) && random.nextFloat() < after) {
                level.setBlockAndUpdate(above, Blocks.AIR.defaultBlockState());
                died = true;
            }
            if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.MOSS_BLOCK)) {
                level.setBlockAndUpdate(surface, Blocks.DIRT.defaultBlockState());
                return Change.WITHERED;
            }
            if (died) return Change.WITHERED;
        }
        // After the hit, bare dirt parches.
        if (after > 0 && ground.is(Blocks.DIRT) && (plant.isAir() || plant.is(Blocks.DEAD_BUSH)) && random.nextFloat() < PARCH * after) {
            level.setBlockAndUpdate(surface, Blocks.COARSE_DIRT.defaultBlockState());
            return Change.PARCHED;
        }
        return Change.NONE;
    }

    /** What the heat did to one column (for tests). */
    public enum Change { NONE, MELTED, KINDLED, WITHERED, PARCHED, BOILED, FUSED }

    /** How often a sampled column of desert sand fuses at full heat, and how far apart it does (blocks). */
    static final float FUSE = .0006F;
    static final int FUSED_APART = 6;

    private static boolean fusedNear(ServerLevel level, BlockPos at) {
        for (BlockPos near : BlockPos.betweenClosed(at.offset(-FUSED_APART, -3, -FUSED_APART), at.offset(FUSED_APART, 3, FUSED_APART)))
            if (level.isLoaded(near) && level.getBlockState(near).is(OreItems.DAYGLASS_ORE.get())) return true;
        return false;
    }

    /**
     * Whether {@code at} is in open water by day: water from there up to a surface the sky sees in full, within
     * {@link #DEEP} blocks (deeper down it stays cool).
     */
    public static boolean openWater(Level level, BlockPos at) {
        if (!level.getFluidState(at).is(FluidTags.WATER)) return false;
        BlockPos.MutableBlockPos m = at.mutable();
        for (int i = 0; i < DEEP && level.getFluidState(m).is(FluidTags.WATER); i++) m.move(Direction.UP);
        return !level.getFluidState(m).is(FluidTags.WATER) && level.canSeeSky(m);
    }

    /** How deep boiling water reaches. */
    static final int DEEP = 12;
}
