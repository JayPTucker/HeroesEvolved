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
 *
 * <p>While the film is on Ted ({@code Finale.TED} to his going off) a second track of the user's, {@code story_ted},
 * plays over it: it fades in as the camera cuts to him and fades out from {@code Finale.DETONATE} under the white flash,
 * and the song is ducked under it for that time, so the two never fight. Both run off the film's own clock
 * ({@code LastDayCinematic.clock()}), so a late join or a jump lands in the right place.
 */
public final class FinaleMusic {
    /** Ticks to fade in, and to fade away if it's cut short (the title, a jump, the end). */
    private static final int FADE_IN = 60, FADE_OUT = 40;
    /** Ted's track: ticks to fade in from his shot's start, and to fade out from his going off. */
    static final float TED_IN = 40, TED_OUT = 45;
    /** How loud Ted's track is at most: under the song rather than over it (the user: "turn it down just a bit"). */
    static final float TED_PEAK = 0.7F;
    /** How low the song goes while Ted's track is fully in. */
    static final float DUCK = 0.55F;
    private static Track track;
    private static TedTrack ted;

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
    public static boolean ours(net.minecraft.client.resources.sounds.SoundInstance sound) {
        return sound instanceof Track || sound instanceof TedTrack;
    }

    /**
     * How loud Ted's track is at film clock {@code c}, 0 to 1: in over {@link #TED_IN} from his shot's start, out over
     * {@link #TED_OUT} from his going off, smoothed at both ends.
     */
    static float tedLevel(float c) {
        float in = (c - com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.TED) / TED_IN;
        float out = 1 - (c - com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.DETONATE) / TED_OUT;
        float k = net.minecraft.util.Mth.clamp(Math.min(in, out), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Fades it away. */
    public static void exit() { if (track != null) track.leaving = true; }

    public static void stop() {
        if (track != null) Minecraft.getInstance().getSoundManager().stop(track);
        track = null;
        stopTed();
    }

    private static void stopTed() {
        if (ted != null) Minecraft.getInstance().getSoundManager().stop(ted);
        ted = null;
    }

    /**
     * Starts Ted's track as his shot begins, once a film. Called from the song's own {@code tick}, which runs while the
     * sound engine walks its list of ticking sounds: playing a new one there adds to that list mid-walk and crashes the
     * game (ConcurrentModificationException in {@code SoundEngine.tickNonPaused}), so the play is queued for after it.
     */
    private static void cueTed(float c) {
        if (ted != null || c < 0) return;
        if (tedLevel(c) <= 0 || c > com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.DETONATE) return;
        TedTrack next = new TedTrack();
        ted = next;
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> { if (ted == next) mc.getSoundManager().play(next); });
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
            float c = com.jayptucker.heroesevolved.client.effects.intro.LastDayCinematic.clock();
            cueTed(c);
            float duck = 1 - (1 - DUCK) * (c < 0 ? 0 : tedLevel(c));
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade * duck);
            mc.getMusicManager().stopPlaying();
        }
    }

    /** Ted's track ({@code story_ted}): its volume follows the film's clock, and it ends once faded out. */
    private static final class TedTrack extends AbstractTickableSoundInstance {
        TedTrack() {
            super(ModSounds.STORY_TED.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = false;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            float c = com.jayptucker.heroesevolved.client.effects.intro.LastDayCinematic.clock();
            if (mc.level == null || !TimeIntroService.isCity(mc.level) || c < 0
                    || c > com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.DETONATE + TED_OUT) {
                if (ted == this) ted = null;
                stop();
                return;
            }
            volume = Math.max(0.001F, TED_PEAK * tedLevel(c));
        }
    }
}
