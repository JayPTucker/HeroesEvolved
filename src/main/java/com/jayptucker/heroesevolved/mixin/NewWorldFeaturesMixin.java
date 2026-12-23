package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Decorating a new-world chunk skips the features its config file leaves out (a left-out mod's ores, trees, plants and
 * rocks; {@link NewWorldGen#keepsFeature}), and the lava pools that would open in a town ({@link NewWorldGen#clearOfTowns}).
 * Each feature seeds its own random, so skipping one moves nothing else.
 */
@Mixin(ChunkGenerator.class)
public abstract class NewWorldFeaturesMixin {
    @WrapOperation(method = "applyBiomeDecoration", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;placeWithBiomeCheck(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean heroesEvolved$leaveOutFeature(PlacedFeature feature, WorldGenLevel level, ChunkGenerator generator, RandomSource random,
                                                  BlockPos pos, Operation<Boolean> original) {
        return NewWorldGen.keepsFeature(level, feature) && NewWorldGen.clearOfTowns(level, generator, feature, pos) && original.call(feature, level, generator, random, pos);
    }
}
