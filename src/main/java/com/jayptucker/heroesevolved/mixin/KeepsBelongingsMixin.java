package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.mission.KeptBelongings;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;

/** Someone who falls in a mission, or in the End's fights, drops nothing and spills no experience, whatever the world's keepInventory rule says. */
@Mixin(ServerPlayer.class)
public abstract class KeepsBelongingsMixin {
    @WrapMethod(method = "die")
    private void heroesEvolved$keeps(DamageSource source, Operation<Void> original) {
        KeptBelongings.dying((ServerPlayer) (Object) this, () -> original.call(source));
    }
}
