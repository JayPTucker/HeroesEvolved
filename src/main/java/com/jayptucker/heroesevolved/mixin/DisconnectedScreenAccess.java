package com.jayptucker.heroesevolved.mixin;

import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a disconnect screen's button goes back to (client.MismatchScreens). */
@Mixin(DisconnectedScreen.class)
public interface DisconnectedScreenAccess {
    @Accessor("parent") Screen heroes$parent();
}
