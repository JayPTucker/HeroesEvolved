package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.worldwalking.OldGround;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** To a body walking in the old land, a block is what stood there in it ({@code worldwalking/Walk}); for anyone else nothing changes. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class OldLandCollisionMixin {
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"), cancellable = true)
    private void heroes$oldLand(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        if (!OldGround.any()) return;
        VoxelShape there = OldGround.shape(pos, context);
        if (there != null) cir.setReturnValue(there);
    }
}
