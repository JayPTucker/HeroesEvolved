package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;

/** Lava sets fire to what is near it: that is its turn too ({@link Act}), so not through a force field. */
@Mixin(FluidState.class)
public abstract class ForceFieldLavaMixin {
    @WrapMethod(method = "randomTick")
    private void heroesevolved$itsTurn(Level level, BlockPos at, RandomSource random, Operation<Void> original) {
        Act.machine(level, at, () -> original.call(level, at, random));
    }
}
