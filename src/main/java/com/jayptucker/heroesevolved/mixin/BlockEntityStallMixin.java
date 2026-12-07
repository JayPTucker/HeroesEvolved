package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Machines inside an electromagnetic pulse (and ones an electrokinetic shut off with Kill Switch) skip their ticks, and so
 * do machines in bent time: every tick where it is stopped, all but one in n where it is slowed ({@code TimeFlow.skips}).
 */
@Mixin(Level.class)
public abstract class BlockEntityStallMixin {
    @WrapWithCondition(method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
    private boolean heroesevolved$stallMachine(TickingBlockEntity ticker) {
        return !((Object) this instanceof ServerLevel level && (GridDisruption.stalled(level, ticker.getPos())
                || com.jayptucker.heroesevolved.time.TimeFlow.skips(level, ticker.getPos())));
    }
}
