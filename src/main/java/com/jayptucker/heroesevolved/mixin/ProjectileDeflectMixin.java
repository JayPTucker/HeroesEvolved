package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.ProjectileTimeService;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A shot turned aside (a player batting a ghast's fireball back, a breeze, a shield's deflection) takes its new heading
 * into slowed time: the slow kept the old heading and put it back on the next tick, so a fireball struck in slowed time
 * came straight on (December 2026).
 */
@Mixin(Projectile.class)
public abstract class ProjectileDeflectMixin {
    @Inject(method = "deflect", at = @At("RETURN"))
    private void heroes$deflected(ProjectileDeflection deflection, Entity entity, Entity owner, boolean byPlayer,
                                  CallbackInfoReturnable<Boolean> cir) {
        Projectile self = (Projectile) (Object) this;
        if (!self.level().isClientSide) ProjectileTimeService.deflected(self);
    }
}
