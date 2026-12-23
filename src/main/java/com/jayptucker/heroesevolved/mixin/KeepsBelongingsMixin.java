package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.FallenFighter;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Someone who falls in the End's fights drops nothing and spills no experience, whatever the world's keepInventory rule says. */
@Mixin(Player.class)
public abstract class KeepsBelongingsMixin {
    @ModifyExpressionValue(method = {"dropEquipment", "getBaseExperienceReward"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean heroesEvolved$keeps(boolean rule) { return rule || FallenFighter.keeps((Player) (Object) this); }
}
