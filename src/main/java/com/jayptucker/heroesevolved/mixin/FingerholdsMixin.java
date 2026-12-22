package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.entropy.Fingerholds;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A wall with an Entropy's finger holds in it is climbed like a ladder, by anyone (entropy/Fingerholds). */
@Mixin(LivingEntity.class)
public abstract class FingerholdsMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean heroesevolved$fingerholds(boolean climbs) {
        return climbs || Fingerholds.at((LivingEntity) (Object) this);
    }
}
