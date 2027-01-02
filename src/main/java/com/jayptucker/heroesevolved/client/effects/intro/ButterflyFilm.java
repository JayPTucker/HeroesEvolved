package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.time.TimeMotion;
import com.jayptucker.heroesevolved.time.wayback.ButterflyGeometry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.play;
import static com.jayptucker.heroesevolved.time.wayback.ButterflyGeometry.*;

/**
 * The butterfly effect as a film on this client (network/TimeIntroPayload.PAST_BUTTERFLY; the plan:
 * docs/volume-one/way-back-plan.md, "The butterfly effect"), played by {@link MomentFilm}: seven shots on {@link ButterflyGeometry}'s
 * clock and its sounds. Sylar, the travellers and the player's later self are all real; how much of that later self is
 * here is read off the same clock ({@link #presence}) by whatever draws them (StoryActorRenderer), so they flicker the
 * same for everyone, and for someone who skipped the film.
 */
public final class ButterflyFilm {
    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return ButterflyGeometry.camera(t); }
        @Override public float black(float t) { return MomentFilm.edges(t, END); }
        // Whoever stands over him looks down at him, on one knee before them; the rest at the two of them, from round the road.
        @Override public List<Player> cast() { return FilmBodies.round(ButterflyGeometry.sylar(), 14); }
        @Override public Vec3 looks(Player who, int t) {
            Vec3 from = strikes(), at = FilmBodies.spot(who) == null ? who.position() : FilmBodies.spot(who);
            return ButterflyGeometry.sylar().add(0, at.subtract(from).horizontalDistance() < 1 ? .95 : 1.5, 0);
        }

        @Override public void sound(int at) {
            // Every time they drop out of the world: a small, falling tear of the same sound they came in with.
            for (int i = 0; i < OUTS.length; i++) if (at == OUTS[i]) play(ModSounds.TIME_BLINK.get(), .45F, 1.5F - i * .08F);
            switch (at) {
                case 4 -> play(SoundEvents.ANVIL_LAND, .35F, .5F);
                // The last blow: a step in, up over their head, and starting to fall as somebody arrives under it.
                case STRIKES + (int) TimeMotion.BLOW_STEP -> play(SoundEvents.STONE_STEP, .7F, .8F);
                case STRIKES + (int) TimeMotion.BLOW_RAISED - 6 -> play(SoundEvents.ARMOR_EQUIP_CHAIN.value(), .7F, .7F);
                case APPEAR -> {
                    play(SoundEvents.PLAYER_ATTACK_SWEEP, .7F, .7F);
                    play(ModSounds.TIME_BLINK.get(), 1, .8F);
                    play(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, .6F);
                }
                // It stops dead over the hand.
                case STRIKES + (int) TimeMotion.BLOW_STOPPED -> play(SoundEvents.AMETHYST_BLOCK_CHIME, .9F, .6F);
                case FADE -> play(ModSounds.TIME_UNSLOW.get(), .7F, .5F);
                case SEES -> play(SoundEvents.SPYGLASS_USE, 1, .7F);
                case SEES + 14, SEES + 24, SEES + 34, SEES + 44 -> play(SoundEvents.STONE_BUTTON_CLICK_ON, .5F, 1.6F);
                case SEES + 56 -> play(SoundEvents.BELL_RESONATE, .7F, 1.4F);
                case GONE - 2 -> play(ModSounds.TIME_BLINK.get(), .8F, .5F);
                case FOLD -> {
                    play(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.1F, .45F);
                    play(ModSounds.TIME_BLINK.get(), 1, .55F);
                }
                default -> { }
            }
        }
    };
    private static final int[] OUTS = ButterflyGeometry.outs();
    /** The later self's entity, from the server's cue; -1 for none. */
    private static int visitor = -1;

    private ButterflyFilm() {}

    /** The server's word: the scene began at level tick {@code now}, and {@code id} is the player's later self. */
    static void start(long now, int id) {
        visitor = id;
        MomentFilm.start(REEL, now);
    }

    /** Ticks into the film, or -1 when it isn't on this screen. */
    public static float t(float partial) { return MomentFilm.t(REEL, partial); }

    /** Whether {@code actor} is the player's later self. */
    public static boolean later(StoryActorEntity actor) { return visitor >= 0 && actor.getId() == visitor; }

    /** How much of the later self is here now, 0 to 1. */
    public static float presence(float partial) {
        float t = MomentFilm.clock(REEL, partial);
        return t < 0 ? 0 : ButterflyGeometry.presence(t);
    }
}
