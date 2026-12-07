package com.jayptucker.heroesevolved.mixin;

import java.util.Map;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.ModMismatchDisconnectedScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The failed channels and the screen behind NeoForge's join-failure table (client.MismatchScreens). */
@Mixin(value = ModMismatchDisconnectedScreen.class, remap = false)
public interface ModMismatchScreenAccess {
    @Accessor("mismatchedChannelData") Map<ResourceLocation, Component> heroes$failures();

    @Accessor("parent") Screen heroes$parent();
}
