package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.client.hole.HeldClient;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.LastCutFilm;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.endgame.EndingScore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * The ending's music (docs/agents/audio.md, "The whole ending"): "How It Ends" from Sylar's last hit, through his death, the black hole,
 * space, the wait for the new world and the fall, to the Endborn king's order, one recording that never stops
 * ({@link EndingScore} knows where in it each of the films is, {@link FilmScore} plays it there); and "What the Sky Let Go" as they come
 * round in the crater, which just plays to its end. Showings of the films from the console have it too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EndingMusic {
    private static final String ENDING = "how_it_ends";
    private static final FilmScore SCORE = new FilmScore(ENDING, EndingScore.MARKS), SONG = new FilmScore("what_the_sky_let_go", EndingScore.MARKS);
    /** Ticks it goes on with no film to follow before it is let go: one hands over to the next, and the new world takes a moment to say anything. */
    private static final int GRACE = 10, CROSSING = 60;

    /** Ticks since the last film ended with the new world still to come (0 outside that), and since there was anything to follow. */
    private static int waited, alone;
    /** Ticks since they should have struck the ground: the server's word is a moment behind, or never comes (they had fallen here before, and are on their feet). */
    private static int late;
    private static double wanted = Double.NaN;

    private EndingMusic() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (SCORE.playing()) SCORE.cut();
            if (SONG.playing()) SONG.cut();
            waited = alone = 0;
            wanted = Double.NaN;
            return;
        }
        SONG.tick();
        if (mc.isPaused()) { SCORE.tick(); return; }
        wanted = place(mc);
        if (!Double.isNaN(wanted)) { alone = 0; SCORE.follow(wanted, EndingScore.END); return; }
        if (!SCORE.playing()) { waited = 0; return; }
        // On its way to the new world, it goes on waiting for it.
        if (++alone <= (waited > 0 ? CROSSING : GRACE)) { if (waited > 0) SCORE.follow(EndingScore.loading(++waited), EndingScore.END); else SCORE.tick(); return; }
        waited = 0;
        SCORE.fade();
        SCORE.tick();
    }

    /** Where the film on the screen has it, or NaN with none. */
    private static double place(Minecraft mc) {
        var cut = LastCutClient.cut();
        if (cut != null && LastCutFilm.playing()) { waited = 0; return EndingScore.death(cut, LastCutClient.t(0), LastCutFilm.left()); }
        if (DriftFilm.playing()) { waited = 0; return EndingScore.adrift(DriftFilm.t(0)); }
        if (mc.screen instanceof ReceivingLevelScreen && (waited > 0 || LandfallClient.falling()) || LandfallClient.hung() || HeldClient.waiting()) return EndingScore.loading(++waited);
        float left = LandfallClient.toGround();
        if (!Float.isNaN(left)) {
            late = left > 0 ? 0 : late + 1;
            if (late > 12) { waited = 0; return Double.NaN; }
            return EndingScore.falling(left, ++waited);
        }
        double at = LandfallClient.music();
        if (!Double.isNaN(at)) waited = 0;
        return at;
    }

    /** They come round in the crater. */
    public static void wake() { SONG.play(); }

    /** They were only shown it, and are back where they were. */
    public static void shown() { SONG.fade(); }

    /** Nothing of the game's own music under it. */
    @SubscribeEvent public static void select(SelectMusicEvent event) { if (SCORE.playing() || SONG.playing()) event.setMusic(null); }

    /**
     * The game stops every sound as the player changes worlds, but the ending goes on over it ({@code mixin/CrossingMusicMixin}):
     * whether it did that itself, stopping everything but the music.
     */
    public static boolean carried(SoundManager sounds) {
        if (!SCORE.playing()) return false;
        Minecraft.getInstance().getMusicManager().stopPlaying();
        for (SoundSource source : SoundSource.values()) if (source != SoundSource.MUSIC) sounds.stop(null, source);
        return true;
    }

    /** Whether {@code id} is the ending's: slowed and stopped time leave it alone ({@link SlowedSounds}), or it would fall behind its film. */
    static boolean is(ResourceLocation id) { return id.getNamespace().equals(HeroesEvolved.MOD_ID) && id.getPath().equals(ENDING); }

    /** Where it should be and where it is, in seconds into it (NaN, nowhere), and how many times it has begun or crossed over (previews). */
    public static double wanted() { return wanted; }
    public static double heard() { return SCORE.at(); }
    public static int begun() { return SCORE.begun(); }
    public static boolean song() { return SONG.playing(); }
}
