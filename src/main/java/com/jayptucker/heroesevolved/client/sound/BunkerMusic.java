package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * The waking's music: the user's own "Exploring Bunker" (story_exploring, looped; it replaced the synthesized
 * story_wake_music on December 3, 2026). It fades in when the server
 * starts it (once the player is out of their pod and the alarm is over) and loops until the server says they have reached
 * the head of the stair, then fades away while the user's "Exit the Bunker" (story_exit) fades in over it and plays once
 * through, not looped. If the server only says they have left (a bunker too shallow to know where its stair's head is), the
 * same crossfade happens then. Both stop by themselves if the player leaves the Overworld (the server starts the exploring
 * music again if they come back inside). Vanilla's background music is kept out of the way while either plays.
 */
public final class BunkerMusic {
    /** Ticks for the exploring music to fade in and to fade away. */
    private static final int FADE_IN = 80, FADE_OUT = 100;
    /** Ticks for "Exit the Bunker" to fade in under the exploring music's fade (its first notes are already full). */
    private static final int EXIT_FADE_IN = 40;
    private static Track playing, exit;
    /** Whether "Exit the Bunker" has been started since the exploring music last started: it plays once. */
    private static boolean sung;

    private BunkerMusic() {}

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (playing != null && mc.getSoundManager().isActive(playing) && !playing.leaving) return;
        if (playing != null) mc.getSoundManager().stop(playing);
        // Back inside after a relog: the exploring music takes over again.
        if (exit != null) exit.leaving = true;
        sung = false;
        mc.getMusicManager().stopPlaying();
        playing = new Track(ModSounds.STORY_EXPLORING.get(), true, FADE_IN, FADE_OUT);
        mc.getSoundManager().play(playing);
    }

    /** At the head of the stair: the exploring music fades away and "Exit the Bunker" fades in over it, once. */
    public static void surface() {
        if (playing != null) playing.leaving = true;
        if (sung) return;
        sung = true;
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        exit = new Track(ModSounds.STORY_EXIT.get(), false, EXIT_FADE_IN, FADE_OUT);
        mc.getSoundManager().play(exit);
    }

    /** Out of the bunker: the exploring music fades away, if the head of the stair hasn't already faded it. */
    public static void exit() {
        surface();
    }

    private static final class Track extends AbstractTickableSoundInstance {
        final int fadeIn, fadeOut;
        int age;
        boolean leaving;
        float fade = 1;

        Track(SoundEvent sound, boolean loop, int fadeIn, int fadeOut) {
            super(sound, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.fadeIn = fadeIn;
            this.fadeOut = fadeOut;
            looping = loop;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001F;
        }

        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
                end();
                return;
            }
            age++;
            if (leaving) fade -= 1F / fadeOut;
            if (fade <= 0) {
                end();
                return;
            }
            // Eased in, so it rises out of the quiet (or the fading music) rather than arriving.
            float in = Math.min(1, age / (float) fadeIn);
            volume = Math.max(0.001F, in * in * (3 - 2 * in) * fade);
            mc.getMusicManager().stopPlaying();
        }

        private void end() {
            stop();
            if (playing == this) playing = null;
            if (exit == this) exit = null;
        }
    }
}
