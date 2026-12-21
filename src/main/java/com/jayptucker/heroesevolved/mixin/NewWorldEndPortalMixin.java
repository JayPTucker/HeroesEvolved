package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An End portal in the new world leads to its own End, and its End's way out back to the new world
 * ({@link NewWorld#endPortal}); everywhere else vanilla's own rule.
 */
@Mixin(EndPortalBlock.class)
public abstract class NewWorldEndPortalMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void heroesEvolved$newWorldEnd(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<DimensionTransition> result) {
        if (!NewWorld.is(level)) return;
        result.setReturnValue(NewWorld.endPortal(level, entity));
    }
}
