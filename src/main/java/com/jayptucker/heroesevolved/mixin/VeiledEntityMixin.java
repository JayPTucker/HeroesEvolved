package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.town.Downstairs;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The pictures and frames on the walls of the rooms under the first town's lab are told to nobody's game, as the rooms aren't ({@link Downstairs}). */
@Mixin(Entity.class)
public abstract class VeiledEntityMixin {
    @ModifyReturnValue(method = "broadcastToPlayer", at = @At("RETURN"))
    private boolean heroesevolved$veiled(boolean shown, ServerPlayer viewer) {
        return shown && !Downstairs.secret((Entity) (Object) this);
    }
}
