package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.time.TemporalVoice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Every sound inside slowed time plays slower and lower, tape-style: mobs, footsteps, blasts, a jukebox's record, music.
 * {@code mixin/SoundEngineTimeMixin} multiplies each sound's pitch by {@link #factor} as it starts and sets it again on
 * every playing channel each tick, so a sound already playing (a record, a loop) bends as a field reaches it and comes
 * back to pace when the field ends, eased over a few ticks either way.
 *
 * <p>The rate is the server fields' at the sound ({@link ClientTimeFlow#fieldRate}; at the listener for one without a
 * place), floored at the dragged voices' {@link TemporalVoice.Drag#FLOOR} (slower turns sound to rumble). Left alone:
 * stopped time (its sounds are held back on the server), a film's scene, the master channel (menus), slowed and stopped
 * time's own sounds ({@code heroesevolved:time_*}), the music of films and of Chapter Two's bosses (it keeps its own time), and sounds right by someone moving faster than time, who keeps pace.</p>
 */
public final class SlowedSounds {
    /** The share of the way to its new rate a playing sound moves each tick. */
    static final float EASE = 0.2F;
    /** Sounds this close to someone moving through bent time are theirs and keep pace. */
    static final double MOVER_REACH = 2.5;

    /** Each playing sound's current pitch factor, while it is bent or easing back. */
    private static final Map<SoundInstance, Float> FACTORS = new HashMap<>();

    private SlowedSounds() {}

    /** The pitch factor a sound plays at now: 1, or eased towards its field's rate. */
    public static float factor(SoundInstance sound) {
        Float eased = FACTORS.get(sound);
        if (eased != null) return eased;
        // A sound begun inside slowed time starts at its rate (and is remembered there, so it doesn't ease in from pace).
        float target = target(sound);
        if (target != 1) FACTORS.put(sound, target);
        return target;
    }

    /** The factor slowed time asks of {@code sound}: 1 outside it, else the field's rate, never below the floor. */
    static float target(SoundInstance sound) {
        if (!ClientTimeFlow.active() || sound.getSource() == SoundSource.MASTER) return 1;
        ResourceLocation id = sound.getLocation();
        if (HeroesEvolved.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("time_") || EndingMusic.is(id) || PlungeMusic.is(id) || SceneMusic.is(id) || BossMusic.is(id)) return 1;
        Vec3 at = place(sound);
        float rate = ClientTimeFlow.fieldRate(at.x, at.y, at.z);
        if (rate >= 1 || rate <= 0 || ClientTimeFlow.moverNear(at.x, at.y, at.z, MOVER_REACH)) return 1;
        return (float) Math.max(rate, TemporalVoice.Drag.FLOOR);
    }

    private static Vec3 place(SoundInstance sound) {
        if (sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE)
            return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return new Vec3(sound.getX(), sound.getY(), sound.getZ());
    }

    /**
     * Eases each playing sound towards its target and reports those whose pitch must be set again (after the engine's own
     * tick). Sounds no longer playing are forgotten.
     */
    public static void tick(Set<SoundInstance> playing, java.util.function.Consumer<SoundInstance> repitch) {
        FACTORS.keySet().retainAll(playing);
        if (!ClientTimeFlow.active() && FACTORS.isEmpty()) return;
        for (SoundInstance sound : playing) {
            float target = target(sound);
            Float was = FACTORS.get(sound);
            if (was == null) {
                if (target == 1) continue;
                // A sound already playing when time slowed starts from pace; one begun inside started at its rate.
                was = 1F;
            }
            float now = was + (target - was) * EASE;
            if (Math.abs(now - target) < .005F) now = target;
            if (now == 1) FACTORS.remove(sound);
            else FACTORS.put(sound, now);
            if (now != was) repitch.accept(sound);
        }
    }
}
