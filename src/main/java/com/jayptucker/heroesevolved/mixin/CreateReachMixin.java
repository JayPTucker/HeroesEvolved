package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create's moving machinery shoves whoever it sweeps over from a list of its own, in nobody's turn: it meets nobody on the other
 * side of a force field ({@link Fields#sweeps}). Applied only with Create installed; {@code require = 0} leaves a changed one be.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap = false)
public abstract class CreateReachMixin {
    @ModifyReturnValue(method = "canCollideWith", at = @At("RETURN"), require = 0, remap = false)
    private boolean heroesevolved$throughAField(boolean may, Entity who) { return may && Fields.sweeps((Entity) (Object) this, who); }
}
