package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No water or lava runs through a force field ({@link Fields#dams}). */
@Mixin(FlowingFluid.class)
public abstract class ForceFieldFluidMixin {
    @ModifyReturnValue(method = "canSpreadTo", at = @At("RETURN"))
    private boolean heroesevolved$throughAField(boolean may, BlockGetter level, BlockPos from, BlockState fromState, Direction way, BlockPos to, BlockState toState, FluidState toFluid, Fluid fluid) {
        return may && !(level instanceof Level world && Fields.dams(world, from, to));
    }
}
