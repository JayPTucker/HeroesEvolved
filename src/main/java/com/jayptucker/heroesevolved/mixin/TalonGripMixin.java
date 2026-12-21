package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Crouching doesn't slip the End Dragon's talons while they still grip (SealFight's Talon Snatch); after that, it drops
 * the rider free. Only vanilla's crouch dismount asks this, so a teleport, a death or the fight letting go is untouched.
 */
@Mixin(Player.class)
public abstract class TalonGripMixin {
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean heroesevolved$grip(boolean wants) {
        return wants && !EndBattle.gripped((Player) (Object) this);
    }
}
