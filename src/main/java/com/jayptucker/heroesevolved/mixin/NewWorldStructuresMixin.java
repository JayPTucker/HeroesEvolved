package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The new world plans its structures without villages or the old world's ruins (the structure sets tagged
 * {@code heroesevolved:left_out_of_new_world}; docs/2.0-plan.md, "No villages spawn in the new world"), nor those its
 * config file leaves out ({@code NewWorldGen.keepsStructureSet}). Every other level plans them as vanilla does.
 */
@Mixin(ChunkMap.class)
public abstract class NewWorldStructuresMixin {
    @Shadow @Final ServerLevel level;

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;createState(Lnet/minecraft/core/HolderLookup;Lnet/minecraft/world/level/levelgen/RandomState;J)Lnet/minecraft/world/level/chunk/ChunkGeneratorStructureState;"))
    private ChunkGeneratorStructureState heroesEvolved$leaveOut(ChunkGenerator generator, HolderLookup<StructureSet> sets, RandomState state, long seed,
                                                              Operation<ChunkGeneratorStructureState> original) {
        if (!NewWorld.is(level)) return original.call(generator, sets, state, seed);
        java.util.Set<StructureSet> out = new java.util.HashSet<>();
        level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).getTag(NewWorld.LEFT_OUT)
                .ifPresent(tag -> tag.forEach(holder -> out.add(holder.value())));
        // and the structures the new world's config file leaves out (heroesevolved-new-world.toml, NewWorldGen)
        var rules = com.jayptucker.heroesevolved.newworld.NewWorldGen.rules();
        var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        if ((out.isEmpty() && rules.empty()) || !(sets instanceof HolderLookup.RegistryLookup<StructureSet> lookup)) return original.call(generator, sets, state, seed);
        return original.call(generator, lookup.filterElements(set -> !out.contains(set)
                && com.jayptucker.heroesevolved.newworld.NewWorldGen.keepsStructureSet(rules, registry, set)), state, seed);
    }
}
