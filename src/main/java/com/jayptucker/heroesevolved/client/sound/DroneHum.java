package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.company.CompanyDrone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A Company drone's rotors (December 2026): a high, thin whine that follows it, a little higher as it hurries, and stops
 * the moment it is shot down. One for each drone within earshot ({@link #follow}, from its drawing).
 */
public final class DroneHum extends AbstractTickableSoundInstance {
    /** Heard this far off. */
    private static final double EARSHOT = 40;
    private static final Map<CompanyDrone, DroneHum> PLAYING = new WeakHashMap<>();

    private final CompanyDrone drone;

    private DroneHum(CompanyDrone drone) {
        super(SoundEvents.BEE_LOOP, SoundSource.HOSTILE, RandomSource.create());
        this.drone = drone;
        looping = true;
        delay = 0;
        volume = .55F;
        pitch = 1.75F;
        attenuation = Attenuation.LINEAR;
        x = drone.getX();
        y = drone.getY();
        z = drone.getZ();
    }

    /** Starts {@code drone}'s hum if it is within earshot and isn't humming yet. */
    public static void follow(CompanyDrone drone) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !drone.isAlive() || drone.distanceToSqr(mc.player) > EARSHOT * EARSHOT) return;
        DroneHum hum = PLAYING.get(drone);
        if (hum != null && !hum.isStopped()) return;
        hum = new DroneHum(drone);
        PLAYING.put(drone, hum);
        mc.getSoundManager().play(hum);
    }

    @Override public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (drone.isRemoved() || !drone.isAlive() || mc.player == null || drone.distanceToSqr(mc.player) > EARSHOT * EARSHOT * 1.2) {
            stop();
            return;
        }
        x = drone.getX();
        y = drone.getY();
        z = drone.getZ();
        pitch = 1.7F + (float) Math.min(.35, drone.getDeltaMovement().length() * .8);
    }
}
