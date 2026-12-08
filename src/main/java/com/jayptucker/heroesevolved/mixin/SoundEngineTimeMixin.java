package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.sound.SlowedSounds;
import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Slowed time bends every sound in it ({@link SlowedSounds}): the pitch the engine works out for a sound is multiplied
 * by its factor (as it starts, and each tick for a ticking sound), and after each tick every other playing channel is
 * given its pitch again, so a record or a loop already playing slows when a field reaches it. The channel's pitch is
 * set past vanilla's 0.5 floor; OpenAL plays it slower and lower.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineTimeMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow protected abstract float calculatePitch(SoundInstance sound);

    @Inject(method = "calculatePitch(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void heroesEvolved$slowed(SoundInstance sound, CallbackInfoReturnable<Float> result) {
        float factor = SlowedSounds.factor(sound);
        if (factor != 1) result.setReturnValue(result.getReturnValue() * factor);
    }

    @Inject(method = "tickNonPaused()V", at = @At("TAIL"))
    private void heroesEvolved$bend(CallbackInfo ci) {
        SlowedSounds.tick(instanceToChannel.keySet(), sound -> {
            ChannelAccess.ChannelHandle handle = instanceToChannel.get(sound);
            if (handle == null || sound instanceof TickableSoundInstance) return; // a ticking sound is repitched next tick by vanilla
            float pitch = calculatePitch(sound);
            handle.execute((Channel channel) -> channel.setPitch(pitch));
        });
    }
}
