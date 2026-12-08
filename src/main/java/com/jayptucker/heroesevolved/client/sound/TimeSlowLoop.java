package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Slowed time as everyone in it hears it (the user's own three sounds, December 2026): {@code time_slow_start} as time
 * slows, {@code time_slow_loop} faded in under it and looped for as long as time stays slowed, and {@code time_slow_end}
 * once it runs at pace again, the loop fading away under it. It follows {@link ClientTimeFlow#slowed}, so it is the same
 * for Between Seconds and a speedster's Perception, for whoever holds the field, whoever it catches, and the whole server
 * when time's reach is server-wide. Stopped time has its own sound ({@link TimeStopSound}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TimeSlowLoop {
    /** Ticks for the loop to come up under the start, and to fade away under the end. */
    static final int FADE_IN = 40, FADE_OUT = 15;
    /** A loop the engine still hasn't started after this long was stopped from outside (a dimension change): start again. */
    private static final int GRACE = 40;

    private static Track track;
    private static boolean slowed;

    private TimeSlowLoop() {}

    /** Whether the loop is playing and not on its way out (tests, previews). */
    public static boolean playing() { return track != null && !track.leaving; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (track != null) mc.getSoundManager().stop(track);
            track = null;
            slowed = false;
            return;
        }
        boolean now = ClientTimeFlow.slowed(mc.player);
        if (now != slowed) {
            slowed = now;
            // Played here, never from the loop's own tick (the engine is walking its ticking sounds then).
            cue(mc, now ? ModSounds.TIME_SLOW_START.get() : ModSounds.TIME_SLOW_END.get());
        }
        if (track != null && track.age > GRACE && !mc.getSoundManager().isActive(track)) track = null;
        if (now) {
            // Slowed again before it had faded away: it comes up again where it is.
            if (track != null) track.leaving = false;
            else mc.getSoundManager().play(track = new Track());
        } else if (track != null) track.leaving = true;
    }

    private static void cue(Minecraft mc, SoundEvent sound) {
        mc.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.PLAYERS, 1, 1,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    private static final class Track extends AbstractTickableSoundInstance {
        int age;
        boolean leaving;
        float fade = 1;

        Track() {
            super(ModSounds.TIME_SLOW_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            age++;
            fade = leaving ? fade - 1F / FADE_OUT : Math.min(1, fade + 1F / FADE_OUT);
            if (fade <= 0) {
                stop();
                if (track == this) track = null;
                return;
            }
            float in = Math.min(1, age / (float) FADE_IN);
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade);
        }
    }
}
