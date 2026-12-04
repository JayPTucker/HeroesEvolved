package com.jayptucker.heroesevolved.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.text2speech.Narrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The accessibility screen on a fresh game spoke "Press Enter to enable the narrator" aloud on every new run (every dev
 * run, preview and new instance starts with fresh options). It now plays an XP ding instead; the screen, its narrator
 * button and the narrator itself are unchanged, so a player who wants the narrator still turns it on there.
 */
@Mixin(AccessibilityOnboardingScreen.class)
abstract class OnboardingDingMixin {
    @WrapOperation(method = "handleInitialNarrationDelay",
            at = @At(value = "INVOKE", target = "Lcom/mojang/text2speech/Narrator;say(Ljava/lang/String;Z)V"))
    private void heroesevolved$ding(Narrator narrator, String text, boolean interrupt, Operation<Void> original) {
        try {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1F));
        } catch (RuntimeException e) {
            original.call(narrator, text, interrupt);
        }
    }
}
