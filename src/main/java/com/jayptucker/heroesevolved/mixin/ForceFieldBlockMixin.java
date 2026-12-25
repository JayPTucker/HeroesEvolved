package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * To whoever reaches through a force field a block is as hard as bedrock and yields nothing, so a drill turns on it and a quarry
 * passes it by ({@link Fields#hard}). And a block's own tick is its turn ({@link Act}): a dispenser, a fire that spreads.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class ForceFieldBlockMixin {
    @Shadow protected abstract BlockState asState();

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float heroesevolved$throughAField(float hardness, BlockGetter level, BlockPos at) {
        return hardness >= 0 && Fields.hard(level, at, asState()) ? -1 : hardness;
    }

    @WrapMethod(method = "getDrops")
    private List<ItemStack> heroesevolved$throughAField(LootParams.Builder loot, Operation<List<ItemStack>> original) {
        Vec3 at = loot.getOptionalParameter(LootContextParams.ORIGIN);
        return at != null && Fields.yieldsNothing(loot.getLevel(), BlockPos.containing(at), asState()) ? List.of() : original.call(loot);
    }

    @WrapMethod(method = "tick")
    private void heroesevolved$itsTurn(ServerLevel level, BlockPos at, RandomSource random, Operation<Void> original) {
        // (A command block does what whoever may run commands told it to.)
        if (asState().getBlock() instanceof GameMasterBlock) original.call(level, at, random);
        else Act.machine(level, at, () -> original.call(level, at, random));
    }
}
