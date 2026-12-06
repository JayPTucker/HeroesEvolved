package com.jayptucker.heroesevolved.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The renderer's own tick count, which sets how far vanilla's clouds have drifted ({@code client/sky/VanillaCloudHoles}). */
@Mixin(LevelRenderer.class)
public interface LevelRendererTicksAccess {
    @Accessor("ticks") int heroes$ticks();
}
