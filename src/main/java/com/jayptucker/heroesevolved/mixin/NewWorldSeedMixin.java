package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The new world's land is its own (docs/the-new-world.md): its three dimensions make their land, their structures and
 * their features from the world's seed mixed with a salt ({@link NewWorld#seed}), so the same seed doesn't give the old
 * map again. Everything that makes a level's land asks this (its chunk map's noise and structure state, decoration).
 */
@Mixin(ServerLevel.class)
public abstract class NewWorldSeedMixin {
    @ModifyReturnValue(method = "getSeed", at = @At("RETURN"))
    private long heroesEvolved$newWorldSeed(long seed) {
        return NewWorld.seed(((ServerLevel) (Object) this).dimension(), seed);
    }
}
