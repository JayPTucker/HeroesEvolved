package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.overgrowth.GrowthSolids;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Overgrowth's plants aren't blocks, but they stop a body, or hold it up, like one ({@code overgrowth/GrowthSolids}); and nothing that grows holds its planter back. Nor does a web a spider's legs ({@code shapeshift/SeenParts}). */
@Mixin(Entity.class)
public abstract class PlantCollisionMixin {
    @ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> heroes$plants(List<VoxelShape> was, Vec3 move) {
        Entity body = (Entity) (Object) this;
        return GrowthSolids.with(body, body.getBoundingBox().expandTowards(move).inflate(.05), was);
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void heroes$footing(BlockState state, Vec3 slow, CallbackInfo ci) {
        if ((state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.COBWEB)) && GrowthSolids.wields((Entity) (Object) this)) ci.cancel();
        else if (state.is(Blocks.COBWEB) && (Object) this instanceof net.minecraft.world.entity.LivingEntity body && com.jayptucker.heroesevolved.shapeshift.SeenParts.unstuck(body)) ci.cancel();
    }
}
