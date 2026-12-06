package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Rain and snow fall on bent time's clocks. Each column's drops ({@code ticks} read for the rain's and snow's fall, and
 * the partial tick beside them) run on the rain's clock over that column ({@link ClientTimeFlow#rainClock}): crawling
 * inside a slowed field, hanging inside a stopped one, falling as ever beyond its edge, so the rain itself shows where the
 * edge is. What isn't drawn column by column (another mod's weather hook, snow's drift) keeps the camera's rate.
 * Splashes and the patter happen as often as time runs where they land.
 */
@Mixin(LevelRenderer.class)
public abstract class TemporalWeatherMixin {
    /** The frame's partial tick as it came in, for the columns (the camera's rate replaces the argument itself). */
    @Unique private float heroes$rawPartial;

    @ModifyExpressionValue(method = "renderSnowAndRain", at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 0),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 1)})
    private int heroes$weatherTicks(int ticks) {
        return ClientTimeFlow.weatherTicks();
    }

    @ModifyExpressionValue(method = "renderSnowAndRain", at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 2),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 3)})
    private int heroes$columnTicks(int ticks, @Local BlockPos.MutableBlockPos column) {
        return ClientTimeFlow.rainTicks(column.getX() + 0.5, column.getZ() + 0.5);
    }

    @ModifyVariable(method = "renderSnowAndRain", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float heroes$weatherPartial(float partial) {
        heroes$rawPartial = partial;
        return ClientTimeFlow.weatherPartial(partial);
    }

    @ModifyVariable(method = "renderSnowAndRain", at = @At(value = "LOAD", ordinal = 3), argsOnly = true, ordinal = 0)
    private float heroes$rainPartial(float partial, @Local BlockPos.MutableBlockPos column) {
        return ClientTimeFlow.rainPartial(column.getX() + 0.5, column.getZ() + 0.5, heroes$rawPartial);
    }

    @ModifyVariable(method = "renderSnowAndRain", at = @At(value = "LOAD", ordinal = 4), argsOnly = true, ordinal = 0)
    private float heroes$snowPartial(float partial, @Local BlockPos.MutableBlockPos column) {
        return ClientTimeFlow.rainPartial(column.getX() + 0.5, column.getZ() + 0.5, heroes$rawPartial);
    }

    @WrapWithCondition(method = "tickRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean heroes$slowSplash(ClientLevel level, ParticleOptions type, double x, double y, double z, double dx, double dy, double dz) {
        return ClientTimeFlow.splashes(x, z);
    }

    @WrapWithCondition(method = "tickRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
    private boolean heroes$slowPatter(ClientLevel level, BlockPos at, SoundEvent sound, SoundSource source, float volume, float pitch, boolean delay) {
        return ClientTimeFlow.splashes(at.getX() + 0.5, at.getZ() + 0.5);
    }
}
