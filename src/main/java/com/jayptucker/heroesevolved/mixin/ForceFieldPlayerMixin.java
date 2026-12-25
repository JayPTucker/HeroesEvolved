package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;

/** A player's own tick, which their connection runs and not the level: what they hold and wear, what they are using ({@link Act}). */
@Mixin(ServerPlayer.class)
public abstract class ForceFieldPlayerMixin {
    @WrapMethod(method = "doTick")
    private void heroesevolved$theirTurn(Operation<Void> original) { Act.by((ServerPlayer) (Object) this, original::call); }
}
