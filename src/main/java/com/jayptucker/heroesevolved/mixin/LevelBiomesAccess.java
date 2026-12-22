package com.jayptucker.heroesevolved.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a level asks for the biome at a block, so the new world's can be given its own seed ({@link NewWorldSeedMixin}). */
@Mixin(Level.class)
public interface LevelBiomesAccess {
    @Mutable @Accessor("biomeManager")
    void heroes$biomeManager(BiomeManager manager);
}
