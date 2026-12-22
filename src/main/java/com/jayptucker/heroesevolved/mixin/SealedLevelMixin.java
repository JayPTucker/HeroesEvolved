package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Sealed ground never changes, whoever asks: hands, blasts, fluids, fire, pistons, powers and other mods ({@link Sealed}). */
@Mixin(value = Level.class, priority = 1500)
public abstract class SealedLevelMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean heroesevolved$sealed(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        Level level = (Level) (Object) this;
        // A client takes what the server tells it through here too, so its own guesses are stopped in SealedClientLevelMixin.
        return (level.isClientSide || !Sealed.refuses(level, pos, state)) && original.call(pos, state, flags, recursion);
    }

    /** Asked first here too: this drops the block's loot before it asks for the change. */
    @WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z")
    private boolean heroesevolved$sealedNeverDrops(BlockPos pos, boolean drop, Entity by, int recursion, Operation<Boolean> original) {
        Level level = (Level) (Object) this;
        return !Sealed.refuses(level, pos, level.getFluidState(pos).createLegacyBlock()) && original.call(pos, drop, by, recursion);
    }
}
