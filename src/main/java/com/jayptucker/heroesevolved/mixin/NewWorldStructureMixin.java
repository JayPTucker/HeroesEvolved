package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A structure the new world's config file leaves out is never begun there, even where its set still plans others
 * ({@link NewWorldGen#keepsStructure}; whole sets are {@link NewWorldStructuresMixin}'s). The set then tries its next one,
 * as vanilla does when a structure doesn't fit, so the others take its places.
 */
@Mixin(ChunkGenerator.class)
public abstract class NewWorldStructureMixin {
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void heroesEvolved$leaveOutStructure(StructureSet.StructureSelectionEntry entry, StructureManager manager, RegistryAccess access,
                                                 RandomState random, StructureTemplateManager templates, long seed, ChunkAccess chunk,
                                                 ChunkPos pos, SectionPos section, CallbackInfoReturnable<Boolean> cir) {
        LevelAccessor level = ((StructureManagerAccess) manager).heroes$level();
        if (level instanceof ServerLevelAccessor server && !NewWorldGen.keepsStructure(server.getLevel(), entry.structure())) cir.setReturnValue(false);
    }
}
