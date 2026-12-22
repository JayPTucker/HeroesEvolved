package com.jayptucker.heroesevolved.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a body is holding Jump: how a player on somebody's shoulder kicks their way off it (heavyweight/Load). */
@Mixin(LivingEntity.class)
public interface JumpingAccess {
    @Accessor("jumping") boolean heroes$jumping();
}
