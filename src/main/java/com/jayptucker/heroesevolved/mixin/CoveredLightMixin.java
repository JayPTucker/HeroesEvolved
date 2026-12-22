package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.shade.Lights;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockStateExtension;
import org.spongepowered.asm.mixin.Mixin;

/**
 * A light with a shadow's hand closed over it ({@link Lights}) gives none, and one set down somewhere gives what was taken:
 * the block itself never changes. NeoForge asks a state for its light through an interface's default method, which a mixin
 * can't inject into, so this is that same method on the state itself. The light engine, the drawing of blocks and every
 * light mod ask here, on any thread; when no light in the game is covered it costs one read of a flag.
 */
@Mixin(BlockState.class)
public abstract class CoveredLightMixin implements IBlockStateExtension {
    @Override
    public int getLightEmission(BlockGetter level, BlockPos pos) {
        BlockState self = (BlockState) (Object) this;
        return Lights.emission(level, pos, self.getBlock().getLightEmission(self, level, pos));
    }
}
