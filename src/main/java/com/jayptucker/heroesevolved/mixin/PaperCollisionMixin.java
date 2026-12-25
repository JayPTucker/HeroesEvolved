package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.duplication.PaperSolids;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** A Duplicator's bridge of their own backs is ground to whoever runs across it ({@code duplication/PaperSolids}). */
@Mixin(Entity.class)
public abstract class PaperCollisionMixin {
    @ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> heroes$backs(List<VoxelShape> was, Vec3 move) {
        Entity body = (Entity) (Object) this;
        return PaperSolids.with(body, body.getBoundingBox().expandTowards(move).inflate(.05), was);
    }
}
