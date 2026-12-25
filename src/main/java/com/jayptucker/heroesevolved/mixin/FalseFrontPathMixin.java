package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mirage.Lies;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A mob that believes in a Mirage's false wall, or in what is growling in front of it, walks round it ({@code mirage/Lies}). */
@Mixin(WalkNodeEvaluator.class)
public abstract class FalseFrontPathMixin {
    @ModifyReturnValue(method = "getPathTypeOfMob(Lnet/minecraft/world/level/pathfinder/PathfindingContext;IIILnet/minecraft/world/entity/Mob;)Lnet/minecraft/world/level/pathfinder/PathType;", at = @At("RETURN"))
    private PathType heroes$believes(PathType was, PathfindingContext context, int x, int y, int z, Mob mob) {
        return was != PathType.BLOCKED && Lies.blocks(mob, x, y, z) ? PathType.BLOCKED : was;
    }
}
