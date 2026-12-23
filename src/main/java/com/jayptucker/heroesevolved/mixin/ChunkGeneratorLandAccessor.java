package com.jayptucker.heroesevolved.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Which biomes a generator lays down and what each grows, so the old world can keep Minecraft's own (newworld/KeptLand). */
@Mixin(ChunkGenerator.class)
public interface ChunkGeneratorLandAccessor {
    @Mutable @Accessor("biomeSource") void heroesEvolved$setBiomeSource(BiomeSource source);

    @Mutable @Accessor("generationSettingsGetter") void heroesEvolved$setGenerationSettings(Function<Holder<Biome>, BiomeGenerationSettings> getter);

    @Mutable @Accessor("featuresPerStep") void heroesEvolved$setFeaturesPerStep(Supplier<List<FeatureSorter.StepFeatureData>> features);
}
