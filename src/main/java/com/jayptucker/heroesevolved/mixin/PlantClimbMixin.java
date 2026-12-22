package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.overgrowth.GrowthSolids;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A trellis, and the steep of a Runner, are climbed like vines, but twice as fast, as an Overgrowth climbs any vine or tree ({@code overgrowth/GrowthSolids}). */
@Mixin(LivingEntity.class)
public abstract class PlantClimbMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean heroes$trellis(boolean was) {
        LivingEntity body = (LivingEntity) (Object) this;
        return was || !body.isSpectator() && (GrowthSolids.climbs(body) || GrowthSolids.leaves(body));
    }

    @ModifyReturnValue(method = "handleRelativeFrictionAndCalculateMovement", at = @At("RETURN"))
    private Vec3 heroes$quickly(Vec3 was) { return was.y == .2 && GrowthSolids.quick((LivingEntity) (Object) this) ? new Vec3(was.x, .32, was.z) : was; }
}
