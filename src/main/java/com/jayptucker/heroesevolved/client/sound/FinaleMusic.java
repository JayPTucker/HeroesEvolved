package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/**
 * The Last Day film's music ({@code story_peter}, the user's own track, 70 seconds): it fades in on the film's first
 * frame, swells as the blast throws you into the wall, and dies away in the dark after it, where "103 years later..."
 * follows it ({@code PrologueService.PODS_YEARS}). While it plays it stands in for the pods' short sting. Played once,
 * relative to the listener, on the music channel; vanilla's music is kept out of the way.
 */
public final class FinaleMusic {
    /** Ticks to fade in, and to fade away if it's cut short (the title, a jump, the end). */
    private static final int FADE_IN = 60, FADE_OUT = 40;
    private static Track track;

    private FinaleMusic() {}

    /** The film begins. */
    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (playing()) return;
        stop();
        mc.getMusicManager().stopPlaying();
        track = new Track();
        mc.getSoundManager().play(track);
    }

    /** Whether it is still playing (not fading away). */
    public static boolean playing() {
        return track != null && !track.leaving && Minecraft.getInstance().getSoundManager().isActive(track);
    }

    /** Whether {@code sound} is the song (the film lets nothing else play). */
    public static boolean ours(net.minecraft.client.resources.sounds.SoundInstance sound) { return sound instanceof Track; }

    /** Fades it away. */
    public static void exit() { if (track != null) track.leaving = true; }

    public static void stop() {
        if (track != null) Minecraft.getInstance().getSoundManager().stop(track);
        track = null;
    }

    private static final class Track extends AbstractTickableSoundInstance {
        int age;
        boolean leaving;
        float fade = 1;

        Track() {
            super(ModSounds.STORY_PETER.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = false;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || !TimeIntroService.isCity(mc.level)) { stop(); return; }
            age++;
            if (leaving) fade -= 1F / FADE_OUT;
            if (fade <= 0) { stop(); return; }
            float in = Math.min(1, age / (float) FADE_IN);
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade);
            mc.getMusicManager().stopPlaying();
        }
    }
}
