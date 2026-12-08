package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Stopped time as everyone in it hears it (the user's own {@code sfx_time_stop}, December 2026,
 * {@code sounds/ability/time_stop.ogg}, 83.6 s): it starts the moment time stops and plays once, for whoever holds the
 * field, whoever moves in it and whoever it freezes alike, and the whole server when time's reach is server-wide. It
 * follows {@link ClientTimeFlow#stopped}. It outlasts any Still World a full bar can pay for; if time runs again first,
 * it fades away under the stop cue ({@code time_slow_stop}, still played by the server as time stops and starts).
 * Slowed time has its own sounds ({@link TimeSlowLoop}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TimeStopSound {
    /** Ticks to fade away once time runs again. */
    static final int FADE_OUT = 20;

    private static Track track;
    private static boolean stopped;

    private TimeStopSound() {}

    /** Whether it is playing and not on its way out (tests, previews). */
    public static boolean playing() { return track != null && !track.leaving; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (track != null) mc.getSoundManager().stop(track);
            track = null;
            stopped = false;
            return;
        }
        boolean now = ClientTimeFlow.stopped(mc.player);
        if (now == stopped) return;
        stopped = now;
        // A new stop starts it from the top; one still fading from the last stop goes on fading.
        if (track != null) track.leaving = true;
        track = null;
        // Played here, never from a sound's own tick (the engine is walking its ticking sounds then).
        if (now) mc.getSoundManager().play(track = new Track());
    }

    private static final class Track extends AbstractTickableSoundInstance {
        boolean leaving;
        float fade = 1;

        Track() {
            super(ModSounds.TIME_STOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = false;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 1;
        }

        @Override public void tick() {
            if (!leaving) return;
            fade -= 1F / FADE_OUT;
            if (fade <= 0) {
                stop();
                return;
            }
            volume = Math.max(0.001F, fade * fade);
        }
    }
}
