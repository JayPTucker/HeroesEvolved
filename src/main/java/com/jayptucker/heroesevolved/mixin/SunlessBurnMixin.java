package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.events.Blackout;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * No sun, no burning: while the moon covers the sun at totality, nothing undead catches fire in the overworld's daylight
 * ({@link Blackout#sunGone}), so the blackout's dead walk at noon. Server-side only in effect (vanilla asks only there).
 */
@Mixin(Mob.class)
public abstract class SunlessBurnMixin {
    @ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
    private boolean heroes$noSunInTotality(boolean burns) {
        return burns && !Blackout.sunGone(((Mob) (Object) this).level());
    }
}
