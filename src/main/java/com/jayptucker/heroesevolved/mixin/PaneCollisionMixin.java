package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.invisibility.PaneSolids;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A pane nobody can see still stops whoever walks into it ({@code invisibility/PaneSolids}). */
@Mixin(Entity.class)
public abstract class PaneCollisionMixin {
    @ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> heroes$panes(List<VoxelShape> was, Vec3 move) {
        Entity body = (Entity) (Object) this;
        return PaneSolids.with(body, body.getBoundingBox().expandTowards(move).inflate(.05), was);
    }
}
