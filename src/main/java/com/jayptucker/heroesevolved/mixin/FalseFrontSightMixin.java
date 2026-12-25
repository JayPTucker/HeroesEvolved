package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mirage.Lies;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A mob that believes in a Mirage's false wall can't see through it ({@code mirage/Lies}). */
@Mixin(Sensing.class)
public abstract class FalseFrontSightMixin {
    @Shadow @Final private Mob mob;

    @ModifyExpressionValue(method = "hasLineOfSight", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean heroes$behindIt(boolean sees, Entity what) { return sees && !Lies.hides(mob, what); }
}
