package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.forcefield.Placed;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nothing changes a block through a force field, nor takes the generator from under one ({@link Fields#stays}). Asked of the
 * chunk, not the level: a great bomb digs its crater straight out of the chunks.
 */
@Mixin(LevelChunk.class)
public abstract class ForceFieldChunkMixin {
    @WrapMethod(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;")
    private BlockState heroesevolved$throughAField(BlockPos at, BlockState state, boolean moving, Operation<BlockState> original) {
        return Fields.stays((LevelChunk) (Object) this, at, state) ? null : original.call(at, state, moving);
    }

    /** What is written past the chunk, into its sections, is asked there ({@link ForceFieldSectionMixin}). */
    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V", at = @At("TAIL"))
    private void heroesevolved$sectionsKnowWhereTheyAre(CallbackInfo ci) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (!(chunk.getLevel() instanceof ServerLevel)) return;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) if (sections[i] instanceof Placed section) section.heroesevolved$in(chunk, SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i)));
    }
}
