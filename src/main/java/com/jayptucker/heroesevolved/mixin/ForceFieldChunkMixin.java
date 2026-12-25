package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;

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
}
