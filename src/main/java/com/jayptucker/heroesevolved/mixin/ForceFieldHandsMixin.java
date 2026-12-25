package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nobody's hand reaches through a force field ({@link Fields#keepsOff}): breaking, using, placing and every power that asks whether
 * somebody may touch a block all ask the level this.
 */
@Mixin(ServerLevel.class)
public abstract class ForceFieldHandsMixin {
    @ModifyReturnValue(method = "mayInteract", at = @At("RETURN"))
    private boolean heroesevolved$throughAField(boolean may, Player player, BlockPos at) {
        return may && !Fields.keepsOff(player, at);
    }
}
