package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mirage.LieSolids;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** The few things a Mirage tells that stop a body, or hold one up, though there is no block there ({@code mirage/LieSolids}). */
@Mixin(Entity.class)
public abstract class LieCollisionMixin {
    @ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> heroes$lies(List<VoxelShape> was, Vec3 move) {
        Entity body = (Entity) (Object) this;
        return LieSolids.with(body, body.getBoundingBox().expandTowards(move).inflate(.05), was);
    }
}
