package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Whose turn it is, for the force fields ({@link Act}): an entity's and a machine's. And what a turn taken on one side of a wall
 * finds on the other, which is nobody, and may break there, which is nothing ({@link Fields#within}, {@link Fields#refuses}).
 */
@Mixin(Level.class)
public abstract class ForceFieldTurnsMixin {
    @WrapOperation(method = "guardEntityTick", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private void heroesevolved$itsTurn(Consumer<Object> tick, Object entity, Operation<Void> original) {
        Act.by((Entity) entity, () -> original.call(tick, entity));
    }

    @WrapOperation(method = "tickBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
    private void heroesevolved$machinesTurn(TickingBlockEntity machine, Operation<Void> original) {
        Act.machine((Level) (Object) this, machine.getPos(), () -> original.call(machine));
    }

    @ModifyVariable(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;", at = @At("HEAD"), argsOnly = true)
    private Predicate<? super Entity> heroesevolved$onThisSide(Predicate<? super Entity> wanted, Entity but, AABB area) {
        return Fields.within((Level) (Object) this, area, wanted);
    }
    @ModifyVariable(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V", at = @At("HEAD"), argsOnly = true)
    private <T extends Entity> Predicate<? super T> heroesevolved$onThisSide(Predicate<? super T> wanted, EntityTypeTest<Entity, T> kind, AABB area) {
        return Fields.within((Level) (Object) this, area, wanted);
    }

    /** (This drops the block's loot before it asks for the change.) */
    @WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z")
    private boolean heroesevolved$throughAField(BlockPos at, boolean drop, Entity by, int recursion, Operation<Boolean> original) {
        Level level = (Level) (Object) this;
        return !Fields.refuses(level, at, level.getFluidState(at).createLegacyBlock()) && original.call(at, drop, by, recursion);
    }
}
