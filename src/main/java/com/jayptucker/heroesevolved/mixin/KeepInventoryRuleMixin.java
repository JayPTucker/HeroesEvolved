package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mission.KeptBelongings;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * keepInventory reads as on while somebody who died in the middle of a mission is dying or waking ({@link KeptBelongings}).
 * Here and not in {@code getBoolean}, which asks this: a gravestone mod reads the rule's value straight from it.
 */
@Mixin(GameRules.class)
public abstract class KeepInventoryRuleMixin {
    @ModifyReturnValue(method = "getRule", at = @At("RETURN"))
    private GameRules.Value<?> heroesEvolved$kept(GameRules.Value<?> rule, @Local(argsOnly = true) GameRules.Key<?> key) {
        // (One of its own, so nothing that is done to it reaches the world's.)
        return key == GameRules.RULE_KEEPINVENTORY && KeptBelongings.on() ? GameRules.BooleanValue.create(true).createRule() : rule;
    }
}
