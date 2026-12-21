package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.client.effects.setpiece.SurfaceWake;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * The rush of spray torn off the water behind one flyer ({@link SurfaceWake}): a low wash at the first cruise speed, a
 * loud bright hiss at the top. It follows them, so anyone near hears a pass go by, and fades as they climb away.
 */
public final class SkimSound extends AbstractTickableSoundInstance {
    private final Entity flyer;

    public SkimSound(Entity flyer) {
        super(SoundEvents.WEATHER_RAIN, SoundSource.PLAYERS, RandomSource.create());
        this.flyer = flyer;
        looping = true;
        delay = 0;
        volume = .01F;
        pitch = .7F;
        x = flyer.getX();
        y = flyer.getY();
        z = flyer.getZ();
    }

    @Override
    public void tick() {
        float power = flyer.isRemoved() ? 0 : SurfaceWake.loudness(flyer.getId());
        boolean quiet = power < .02F;
        x = flyer.getX();
        y = flyer.getY();
        z = flyer.getZ();
        volume = Mth.approach(volume, quiet ? 0 : .12F + .5F * Math.min(1, power), quiet ? .05F : .07F);
        pitch = Mth.approach(pitch, .7F + .55F * Math.min(1.3F, power), .04F);
        if (quiet && volume <= .01F) stop();
    }
}
