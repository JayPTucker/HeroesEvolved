package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.TimedParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the particles a block's breaking makes (its shatter, and the chips knocked off it while someone digs), so the
 * way back's frozen moment can hold them in the air ({@code client/effects/intro/FrozenDebris}). Nothing about them
 * changes anywhere else. A block's own {@code addDestroyEffects} runs inside {@code destroy}, so it is marked too.
 */
@Mixin(ParticleEngine.class)
public abstract class FrozenDebrisMixin {
    /** How deep this thread is in a {@code destroy} or {@code crack} now (only the render thread adds particles). */
    @Unique private static int heroes$breaking;

    @Inject(method = "destroy", at = @At("HEAD"))
    private void heroes$shatterStarts(BlockPos pos, BlockState state, CallbackInfo ci) { heroes$breaking++; }

    @Inject(method = "destroy", at = @At("RETURN"))
    private void heroes$shatterEnds(BlockPos pos, BlockState state, CallbackInfo ci) { heroes$breaking = Math.max(0, heroes$breaking - 1); }

    @Inject(method = "crack", at = @At("HEAD"))
    private void heroes$chipStarts(BlockPos pos, Direction side, CallbackInfo ci) { heroes$breaking++; }

    @Inject(method = "crack", at = @At("RETURN"))
    private void heroes$chipEnds(BlockPos pos, Direction side, CallbackInfo ci) { heroes$breaking = Math.max(0, heroes$breaking - 1); }

    @Inject(method = "add", at = @At("HEAD"))
    private void heroes$markDebris(Particle particle, CallbackInfo ci) {
        if (heroes$breaking > 0) ((TimedParticle) particle).heroes$debris();
    }
}
