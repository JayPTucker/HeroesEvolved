package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.wayback.WakeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.play;
import static com.jayptucker.heroesevolved.time.wayback.WakeGeometry.*;

/**
 * Sylar steps into the stopped second, as a film on this client (network/TimeIntroPayload.PAST_WAKE; docs/volume-one/way-back-plan.md,
 * "Sylar wakes"), played by {@link MomentFilm}: nine shots on {@link WakeGeometry}'s clock and its sounds. He and Peter are
 * the held film's own two, drawn by {@link WakeStage} on the same clock whether or not this screen is watching, so someone
 * who skipped it sees him do it all from where they stand. Skipping is told to the server: once everyone has, he comes.
 */
public final class WakeFilm {
    /** His footfalls: every half stride of the walk. */
    private static final boolean[] STEPS = new boolean[END + 1];
    static {
        for (int t = SETS_OFF, step = 0; t <= STANDS; t++) {
            int now = (int) (covered(t) / (STRIDE / 2));
            if (now > step) { STEPS[t] = true; step = now; }
        }
    }

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return WakeGeometry.camera(t); }
        @Override public float black(float t) { return MomentFilm.edges(t, END); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        // They stand down the avenue from where he stops, and watch him come.
        @Override public List<Player> cast() { return FilmBodies.round(WakeGeometry.stands(), 14); }
        @Override public Vec3 looks(Player who, int t) { return WakeGeometry.sylar(t).add(0, 1.6, 0); }

        @Override public void sound(int at) {
            // The hand that sticks: a click and a creak of glass, each try harder than the last.
            for (int i = 0; i < TRIES.length - 1; i++) if (at == TRIES[i]) {
                play(SoundEvents.STONE_BUTTON_CLICK_ON, .7F, 1.5F);
                play(SoundEvents.GLASS_HIT, .5F + .2F * i, .6F + .12F * i);
            }
            if (STEPS[at]) play(SoundEvents.STONE_STEP, .55F, .85F);
            switch (at) {
                case STIRS -> play(ModSounds.TIME_SLOW_STOP.get(), .55F, .5F);
                case BREAKS -> {
                    play(SoundEvents.GLASS_BREAK, 1, .55F);
                    play(ModSounds.TIME_UNSLOW.get(), 1, .6F);
                    play(SoundEvents.BELL_RESONATE, .7F, 1.3F);
                }
                case GRIP + 3 -> play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .8F);
                case PULL + 3 -> play(SoundEvents.ARMOR_EQUIP_CHAIN.value(), .9F, .6F);
                case FREE - 1 -> play(SoundEvents.TRIDENT_RETURN, .9F, .7F);
                case FREE + 9 -> play(SoundEvents.PLAYER_SMALL_FALL, .7F, .8F);
                case DOWN -> play(SoundEvents.PLAYER_BIG_FALL, .8F, .7F);
                case RAISE + 4 -> play(SoundEvents.ARMOR_EQUIP_IRON.value(), .5F, 1.4F);
                case FLICK -> {
                    play(SoundEvents.PLAYER_ATTACK_SWEEP, .9F, 1.3F);
                    play(SoundEvents.TRIDENT_THROW.value(), .6F, 1.6F);
                }
                // The drops stop.
                case FLICK + 6 -> play(SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.7F);
                case GUARD - 2 -> play(SoundEvents.TRIDENT_RETURN, 1, 1.2F);
                default -> { }
            }
        }
    };

    private WakeFilm() {}

    /** The server's word: it began at level tick {@code now}. */
    static void start(long now) { MomentFilm.start(REEL, now); }

    /** Ticks into the film, or -1 when it isn't on this screen. */
    public static float t(float partial) { return MomentFilm.t(REEL, partial); }

    /** Whether the held film's Sylar and Peter move on this clock now: from the film's start until the fight begins. */
    static boolean awake() { return IntroScene.inMoment() && IntroScene.wakeAt >= 0 && IntroScene.fightAt < 0; }

    /** Its clock for whatever stands in the world, whoever is watching: it holds on its last frame until the fight begins. */
    static float clock() {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.isPaused() ? 0 : mc.getTimer().getGameTimeDeltaPartialTick(false);
        return Mth.clamp(IntroScene.since(IntroScene.wakeAt, partial), 0, END - .01F);
    }

    /** Whether the sword is coming up: his fight's music begins under it. */
    public static boolean turning() { return awake() && clock() >= GUARD - 12; }
}
