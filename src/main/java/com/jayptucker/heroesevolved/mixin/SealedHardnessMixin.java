package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A sealed block is as hard as bedrock while it stands in a dungeon ({@link Sealed}). */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class SealedHardnessMixin {
    @Shadow protected abstract BlockState asState();

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float heroesevolved$sealed(float hardness, BlockGetter getter, BlockPos pos) {
        return hardness >= 0 && Sealed.hard(getter, pos, asState()) ? -1 : hardness;
    }
}
