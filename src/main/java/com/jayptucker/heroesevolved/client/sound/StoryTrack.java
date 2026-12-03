package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.function.Supplier;

/**
 * One of the user's own recorded tracks scoring a stretch of the Last Day: looped, relative to the listener on the music
 * channel, faded in as it starts and away as it ends, dipping a little underground, and started once a day. Stops by
 * itself outside the city. Vanilla's music is kept out of the way while it plays.
 */
public final class StoryTrack {
    /** From the street doors opening ("I'm ready") until the wave hits. */
    public static final StoryTrack LEAVING = new StoryTrack(ModSounds.STORY_LEAVING);
    /**
     * From getting up after the wave until the film (whose song fades in over it), Noah's scene or the pods. At its own
     * full level: a first cut 5 dB lower was "really quiet".
     */
    public static final StoryTrack AFTER_BLAST = new StoryTrack(ModSounds.STORY_AFTER_BLAST);

    /** Ticks to fade in, and to fade away. */
    private static final int FADE_IN = 60, FADE_OUT = 60;
    /** How loud it stays underground (at 0.3 the user found it far too quiet). */
    private static final float BELOW = 0.8F;

    private final Supplier<SoundEvent> sound;
    private Track track;
    /** Whether it has started this day (it isn't started twice). */
    private boolean begun;

    private StoryTrack(Supplier<SoundEvent> sound) { this.sound = sound; }

    /** Starts it, once a day. */
    public void start() {
        if (begun) return;
        begun = true;
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        track = new Track(sound);
        mc.getSoundManager().play(track);
    }

    public boolean begun() { return begun; }

    /** Down in the safe house: a little quieter. */
    public void underground() { if (track != null) track.below = true; }

    /** Fades it away. */
    public void exit() { if (track != null) track.leaving = true; }

    /** Cuts it, and forgets the day. */
    public void stop() {
        if (track != null) Minecraft.getInstance().getSoundManager().stop(track);
        track = null;
        begun = false;
    }

    private final class Track extends AbstractTickableSoundInstance {
        Track(Supplier<SoundEvent> event) {
            super(event.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        int age;
        boolean leaving, below;
        float fade = 1, low = 1;

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || !TimeIntroService.isCity(mc.level)) { end(); return; }
            age++;
            if (leaving) fade -= 1F / FADE_OUT;
            if (fade <= 0) { end(); return; }
            if (below) low = Math.max(BELOW, low - 0.01F);
            float in = Math.min(1, age / (float) FADE_IN);
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade * low);
            mc.getMusicManager().stopPlaying();
        }

        private void end() {
            stop();
            if (track == this) track = null;
        }
    }
}
