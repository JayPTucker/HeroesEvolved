package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.wayback.TheftGeometry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.play;
import static com.jayptucker.heroesevolved.time.wayback.TheftGeometry.*;

/**
 * Sylar's theft as a film on this client (network/TimeIntroPayload.PAST_THEFT; the plan: docs/volume-one/way-back-plan.md, "The
 * theft"), played by {@link MomentFilm}: four shots on {@link TheftGeometry}'s clock (the street's mouth as he folds in,
 * the hall as he steps out of it, close on his hand on Claire's shoulder, wide on Noah's empty arms) and its sounds.
 * The players and Sylar are real; the hall's Claire and Noah are the held film's ({@link LastDayCinematic}). Its music is
 * the end of the fight's, already playing (client/sound/WayBackMusic).
 */
public final class TheftFilm {
    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return TheftGeometry.camera(t); }

        /** A dip as he crosses from the street to the hall; the other cuts are straight. */
        @Override public float black(float t) {
            float d = Math.abs(t - SHOTS[1]);
            return Math.max(MomentFilm.edges(t, END), d < 4 ? 1 - d / 4 : 0);
        }

        /** His folds, the hand, the take, from the game's own sounds. */
        @Override public void sound(int at) {
            switch (at) {
                case ARRIVE, EMERGE -> { play(ModSounds.TIME_BLINK.get(), .9F, .7F); play(SoundEvents.ILLUSIONER_MIRROR_MOVE, .8F, .5F); }
                case IN -> play(ModSounds.TIME_BLINK.get(), .8F, .6F);
                case HAND -> play(SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, .5F);
                case TAKE -> {
                    play(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.1F, .45F);
                    play(ModSounds.TIME_BLINK.get(), 1, .5F);
                }
                default -> { }
            }
        }
    };

    private TheftFilm() {}

    /** The server's word: the theft began at level tick {@code now}. */
    static void start(long now) { MomentFilm.start(REEL, now); }

    /** Ticks into the film, or -1 when it isn't on this screen. */
    public static float t(float partial) { return MomentFilm.t(REEL, partial); }
}
