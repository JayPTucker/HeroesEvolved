package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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

    /**
     * Where one biome ends and the next begins is blurred by the seed too. A server makes its levels with the world's own
     * ({@code MinecraftServer.createLevels}), but the land and every client use this one's: left alone, the new world's
     * mobs, snow and rain kept to edges a few blocks off from those of its ground.
     */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void heroesEvolved$newWorldBiomeEdges(CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (NewWorld.is(level)) ((LevelBiomesAccess) level).heroes$biomeManager(new BiomeManager(level, BiomeManager.obfuscateSeed(level.getSeed())));
    }
}
