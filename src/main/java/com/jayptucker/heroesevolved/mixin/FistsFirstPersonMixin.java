package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.network.ClientFists;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * In first person, a stowed item is drawn as an empty hand while the fists are up: vanilla's own bare arm between
 * strikes, the gesture's arms during one (events/FirstPersonArmEvents). client/FistsClient raises the item again after.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class FistsFirstPersonMixin {
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack heroesevolved$stowed(ItemStack stack, @Local(argsOnly = true) AbstractClientPlayer player) {
        return ClientFists.hides(player, stack) ? ItemStack.EMPTY : stack;
    }
}
