package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** The client never guesses at a change the server will refuse, so nothing flickers in sealed ground ({@link Sealed}). */
@Mixin(ClientLevel.class)
public abstract class SealedClientLevelMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean heroesevolved$sealed(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        return !Sealed.refuses((Level) (Object) this, pos, state) && original.call(pos, state, flags, recursion);
    }
}
