package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cuts a player's own step ({@code MoverType.SELF}) to its share once ({@link PlayerTimeSlow#step}): the slowed-time rate
 * while their tick runs in slow motion, a dragged speedster's stride while flying or gliding (flight bypasses the walking
 * speed).
 */
@Mixin(Entity.class)
public abstract class SlowedFlightMovementMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 heroesevolved$slowFlightStep(Vec3 movement, MoverType type) {
        if (type != MoverType.SELF || !((Object) this instanceof Player player)) return movement;
        double scale = PlayerTimeSlow.step(player);
        return scale == 1 ? movement : movement.scale(scale);
    }
}
