package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.forcefield.Placed;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Some bombs dig their crater past the level and past the chunk, straight out of its sections, where nothing says which block is
 * meant. So a section in a server's world knows where it is, and asks as the chunk does ({@link Fields#stays}). One that is still
 * being made, or a copy that is only sent to somebody, is nowhere and asks nothing.
 */
@Mixin(LevelChunkSection.class)
public abstract class ForceFieldSectionMixin implements Placed {
    @Unique private LevelChunk heroesevolved$chunk;
    @Unique private int heroesevolved$bottom;

    @Override public void heroesevolved$in(LevelChunk chunk, int bottom) {
        heroesevolved$bottom = bottom;
        heroesevolved$chunk = chunk;
    }

    /** (Answering with what was asked for is how a section says that nothing changed.) */
    @WrapMethod(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;")
    private BlockState heroesevolved$throughAField(int x, int y, int z, BlockState state, boolean locks, Operation<BlockState> original) {
        return heroesevolved$chunk != null && Fields.stays(heroesevolved$chunk, heroesevolved$bottom, x, y, z, state) ? state : original.call(x, y, z, state, locks);
    }
}
