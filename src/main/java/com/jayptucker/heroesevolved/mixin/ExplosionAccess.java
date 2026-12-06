package com.jayptucker.heroesevolved.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a blast hits with, so one bent time paces can land each blow as its front arrives ({@code TimeBlasts}). */
@Mixin(Explosion.class)
public interface ExplosionAccess {
    @Accessor("damageCalculator") ExplosionDamageCalculator heroesevolved$damageCalculator();
    @Accessor("damageSource") DamageSource heroesevolved$damageSource();
}
