package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.sound.EndingMusic;
import com.jayptucker.heroesevolved.client.sound.PlungeMusic;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The ending's music goes on from the End into the new world ({@link EndingMusic#carried}), and the portal's into the End ({@link PlungeMusic#carried}); any other change of worlds stops every sound, as ever. */
@Mixin(Minecraft.class)
public abstract class CrossingMusicMixin {
    @WrapOperation(method = "updateScreenAndTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;stop()V"))
    private void heroesEvolved$carry(SoundManager sounds, Operation<Void> stop, @Local(argsOnly = true) Screen screen) {
        if (!(screen instanceof ReceivingLevelScreen) || !EndingMusic.carried(sounds) && !PlungeMusic.carried(sounds)) stop.call(sounds);
    }
}
