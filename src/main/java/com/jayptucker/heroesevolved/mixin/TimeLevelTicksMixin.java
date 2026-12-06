package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.TimeBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A scheduled tick set inside a slowed field waits as many times longer as time there is slowed ({@link TimeBlocks#stretch}). */
@Mixin(LevelTicks.class)
public abstract class TimeLevelTicksMixin implements TimeBlocks.TimeTicksOwner {
    @Unique private ServerLevel heroesevolved$level;

    @Override
    public void heroesevolved$own(ServerLevel level) { heroesevolved$level = level; }

    @ModifyVariable(method = "schedule", at = @At("HEAD"), argsOnly = true)
    private ScheduledTick<?> heroesevolved$stretch(ScheduledTick<?> tick) {
        return heroesevolved$level == null ? tick : TimeBlocks.stretch(heroesevolved$level, tick);
    }
}
