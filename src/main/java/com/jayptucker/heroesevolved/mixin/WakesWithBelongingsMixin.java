package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.FallenFighter;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The other half of {@link KeepsBelongingsMixin}: the body they wake in has everything the one that fell was carrying. */
@Mixin(ServerPlayer.class)
public abstract class WakesWithBelongingsMixin {
    @ModifyExpressionValue(method = "restoreFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean heroesEvolved$wakes(boolean rule, @Local(argsOnly = true) ServerPlayer fallen) { return rule || FallenFighter.keeps(fallen); }
}
