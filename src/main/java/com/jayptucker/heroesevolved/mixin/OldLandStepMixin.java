package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.worldwalking.OldGround;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/** A body walking in the old land is stopped and held up by that land, whatever this world has there and whoever else has changed how it looks for blocks ({@link OldGround#collide}). */
@Mixin(Entity.class)
public abstract class OldLandStepMixin {
    @WrapMethod(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;")
    private Vec3 heroes$overTheOldLand(Vec3 way, Operation<Vec3> original) {
        Vec3 there = OldGround.any() ? OldGround.collide((Entity) (Object) this, way) : null;
        return there == null ? original.call(way) : there;
    }
}
