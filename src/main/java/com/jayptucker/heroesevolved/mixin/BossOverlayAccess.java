package com.jayptucker.heroesevolved.mixin;

import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.UUID;

/** The boss bars on screen, so a note at the top of the screen sits below them (TimeHeldClient). */
@Mixin(BossHealthOverlay.class)
public interface BossOverlayAccess {
    @Accessor("events") Map<UUID, LerpingBossEvent> heroes$events();
}
