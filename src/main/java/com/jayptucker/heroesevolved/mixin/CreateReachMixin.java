package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Create's moving machinery shoves whoever it sweeps over from a list of its own, in nobody's turn: it meets nobody on the other
 * side of a force field ({@link Fields#sweeps}), on the server or in a player's own game, which is what moves the player. But who
 * already stands on it stays on it: a train that takes its owner in through their own wall doesn't let them fall half way.
 * Applied only with Create installed; {@code require = 0} leaves a changed one be.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap = false)
public abstract class CreateReachMixin {
    /** Who has stood on it, and the level's tick they last did. */
    @Unique private final Map<Entity, Long> heroesevolved$carries = new WeakHashMap<>();

    @Inject(method = "registerColliding", at = @At("HEAD"), require = 0, remap = false)
    private void heroesevolved$stoodOn(Entity who, CallbackInfo ci) { heroesevolved$carries.put(who, who.level().getGameTime()); }

    @ModifyReturnValue(method = "canCollideWith", at = @At("RETURN"), require = 0, remap = false)
    private boolean heroesevolved$throughAField(boolean may, Entity who) {
        if (!may) return false;
        Long stood = heroesevolved$carries.get(who);
        return stood != null && who.level().getGameTime() - stood < 4 || Fields.sweeps((Entity) (Object) this, who);
    }
}
