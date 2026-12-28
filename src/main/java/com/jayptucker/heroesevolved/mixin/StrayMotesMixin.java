package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.UnseenClient;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** An enderman that is left out of a scene's picture ({@link UnseenClient#stray}) leaves none of its purple motes in it either. */
@Mixin(EnderMan.class)
abstract class StrayMotesMixin {
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean heroesevolved$noMotes(Level level, ParticleOptions mote, double x, double y, double z, double dx, double dy, double dz) {
        return !UnseenClient.stray((EnderMan) (Object) this);
    }
}
