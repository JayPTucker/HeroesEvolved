package com.jayptucker.heroesevolved.mixin;

import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.BitSet;

/** Which toast slots (32 px each, down the top right) are taken, so a note at the top steps below them (TimeHeldClient). */
@Mixin(ToastComponent.class)
public interface ToastsAccess {
    @Accessor("occupiedSlots") BitSet heroes$occupied();
}
