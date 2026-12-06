package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.TimeBlasts;
import com.jayptucker.heroesevolved.time.TimeBlocks;
import com.jayptucker.heroesevolved.time.TimeFlow;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The world's own clock inside a field ({@link TimeBlocks}): scheduled ticks that come due where time is stopped wait,
 * random ticks (growth, fire, leaves) skip as machines do, and a blast bent time took in hand ({@link TimeBlasts})
 * doesn't bang on every client at once.
 */
@Mixin(ServerLevel.class)
public abstract class TimeBlockTicksMixin {
    @Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$holdBlockTick(BlockPos pos, Block block, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!TimeBlocks.held(level, pos)) return;
        level.scheduleTick(pos, block, 1);
        ci.cancel();
    }

    @Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$holdFluidTick(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!TimeBlocks.held(level, pos)) return;
        level.scheduleTick(pos, fluid, 1);
        ci.cancel();
    }

    @WrapWithCondition(method = "tickChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean heroesevolved$slowBlockGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        return !TimeFlow.skips(level, pos);
    }

    @WrapWithCondition(method = "tickChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean heroesevolved$slowFluidGrowth(FluidState state, Level level, BlockPos pos, RandomSource random) {
        return !TimeFlow.skips((ServerLevel) level, pos);
    }

    @WrapWithCondition(method = "explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/level/Explosion;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean heroesevolved$withholdBang(ServerGamePacketListenerImpl connection, Packet<?> packet, @Local Explosion explosion) {
        return !TimeBlasts.taken(explosion);
    }
}
