package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.client.CryoRideClient;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * The hiss of a Glacier Ride's blades on the ice, following one rider: quiet and low pulling away, a bright rush at full
 * momentum, hushed in the air of a leap. It fades out when the ride ends instead of cutting off.
 */
public final class GlacierRideSound extends AbstractTickableSoundInstance {
    private final Entity rider;

    public GlacierRideSound(Entity rider) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, RandomSource.create());
        this.rider = rider;
        looping = true;
        delay = 0;
        volume = .01F;
        pitch = 1.3F;
        x = rider.getX();
        y = rider.getY();
        z = rider.getZ();
    }

    @Override
    public void tick() {
        boolean riding = !rider.isRemoved() && CryoRideClient.isRiding(rider.getId());
        x = rider.getX();
        y = rider.getY();
        z = rider.getZ();
        float speed = Mth.clamp(CryoRideClient.speed(rider.getId()) / 1.8F, 0, 1);
        float glide = CryoRideClient.glide(rider.getId());
        boolean air = CryoRideClient.leapAge(rider.getId(), 0) >= 0;
        float target = !riding || speed < .02F ? 0 : (.12F + .38F * speed) * (air ? .35F : 1);
        volume = Mth.approach(volume, target, riding ? .05F : .07F);
        pitch = Mth.approach(pitch, 1.25F + .45F * speed + .2F * glide, .03F);
        if (!riding && volume <= .01F) stop();
    }
}
