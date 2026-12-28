package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.setpiece.KeeperArt;
import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Whoever the lighthouse's lamp is on is lit by it, as they would be beside a torch ({@link KeeperArt#on}); and whoever they were every other time they tried,
 * close to, by the fire ({@link TriesFilm#firelit}).
 */
@Mixin(EntityRenderer.class)
public abstract class LampLitMixin {
    @ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
    private int heroesevolved$lampLit(int light, Entity entity, float partial) { return TriesFilm.firelit(entity, KeeperArt.on(entity, light)); }
}
