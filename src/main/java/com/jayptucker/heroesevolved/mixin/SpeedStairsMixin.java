package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A speedster runs up stairs at their running pace: when a runner's move steps up a tread and still has ground to cover,
 * the rest is climbed tread by tread ({@link SpeedMovement#climb}). Only runners with Accelerate on, on both sides, so
 * the client's prediction and the server's check of the move agree.
 */
@Mixin(Entity.class)
public abstract class SpeedStairsMixin {
    @Shadow private Vec3 collide(Vec3 movement) { throw new AssertionError(); }

    /** True while the rest of a climb is being collided, so those passes are left as they are. */
    @Unique private boolean heroes$climbing;

    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 heroes$climbStairs(Vec3 moved, Vec3 movement) {
        if (heroes$climbing || !((Object) this instanceof Player player) || !SpeedMovement.shortOnStairs(player, movement, moved))
            return moved;
        heroes$climbing = true;
        try {
            return SpeedMovement.climb(player, movement, moved, m -> collide(m));
        } finally {
            heroes$climbing = false;
        }
    }
}
