package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mission.KeptBelongings;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** The other half of {@link KeepsBelongingsMixin}: the body they wake in has everything the one that fell was carrying. */
@Mixin(PlayerList.class)
public abstract class WakesWithBelongingsMixin {
    @WrapMethod(method = "respawn")
    private ServerPlayer heroesEvolved$wakes(ServerPlayer fallen, boolean won, Entity.RemovalReason reason, Operation<ServerPlayer> original) {
        return KeptBelongings.waking(fallen, () -> original.call(fallen, won, reason));
    }
}
