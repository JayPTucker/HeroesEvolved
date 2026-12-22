package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hiro's sword leaves its own line in the air ({@code client/effects/KatanaTrail}): vanilla's sweep puff isn't drawn over it. */
@Mixin(Player.class)
public abstract class KatanaSweepMixin {
    @Inject(method = "sweepAttack", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$ownLine(CallbackInfo callback) {
        if (Katana.ready((Player) (Object) this)) callback.cancel();
    }
}
