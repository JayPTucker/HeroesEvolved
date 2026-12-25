package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** What a blast does it does from its own middle ({@link Act}): through a force field it neither hurts, shoves nor breaks. */
@Mixin(Explosion.class)
public abstract class ForceFieldBlastMixin {
    @Shadow @Final private Level level;
    @Shadow @Final private double x;
    @Shadow @Final private double y;
    @Shadow @Final private double z;

    @WrapMethod(method = "explode")
    private void heroesevolved$itsTurn(Operation<Void> original) { Act.blast(level, new Vec3(x, y, z), original::call); }

    @WrapMethod(method = "finalizeExplosion")
    private void heroesevolved$itsTurn(boolean particles, Operation<Void> original) { Act.blast(level, new Vec3(x, y, z), () -> original.call(particles)); }
}
