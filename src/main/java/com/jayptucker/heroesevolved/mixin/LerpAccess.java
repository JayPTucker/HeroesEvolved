package com.jayptucker.heroesevolved.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the server last said a body is and which way its head is turned, for a film that turned it its own way meanwhile (client/effects/FilmBodies). */
@Mixin(LivingEntity.class)
public interface LerpAccess {
    @Accessor("lerpX") double heroes$toX();
    @Accessor("lerpY") double heroes$toY();
    @Accessor("lerpZ") double heroes$toZ();
    @Accessor("lerpXRot") double heroes$toPitch();
    @Accessor("lerpYHeadRot") double heroes$toHead();
    @Accessor("lerpHeadSteps") int heroes$headSteps();
}
