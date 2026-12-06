package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.PuppetCamera;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The crosshair picks from the body you hold with Puppet (its eyes, its look), not from your own entranced body, which
 * stays the camera's entity ({@code PuppetCamera}).
 */
@Mixin(GameRenderer.class)
public abstract class PuppetPickMixin {
    @WrapOperation(method = "pick(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity heroes$pickFromPuppet(Minecraft minecraft, Operation<Entity> original) {
        Entity body = PuppetCamera.steered();
        return body != null ? body : original.call(minecraft);
    }
}
