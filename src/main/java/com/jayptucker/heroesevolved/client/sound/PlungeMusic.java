package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.hole.PlungeFilm;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.endportal.PlungeScore;
import com.jayptucker.heroesevolved.network.PlungePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * The music of being dragged into the End (docs/agents/audio.md, "All the Way Down"): one recording from the portal's opening to the Dragon's first word. {@link PlungeScore} knows where in it
 * each part of the scene is, {@link FilmScore} plays it there, and it goes on over the change of worlds as the ending's does ({@link #carried}). The console's two showings have it too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PlungeMusic {
    private static final FilmScore SCORE = new FilmScore("all_the_way_down", PlungeScore.MARKS);
    private static double wanted = Double.NaN;

    private PlungeMusic() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (SCORE.playing()) SCORE.cut();
            wanted = Double.NaN;
            return;
        }
        if (mc.isPaused()) { SCORE.tick(); return; }
        wanted = place();
        if (!Double.isNaN(wanted)) { SCORE.follow(wanted, PlungeScore.END); return; }
        if (!SCORE.playing()) return;
        // Skipped, called off, or there was nothing to say to them; what it ends with by itself is left to ring.
        if (!(SCORE.at() >= PlungeScore.SPEAKS_AT)) SCORE.fade();
        SCORE.tick();
    }

    /** Where the scene on this screen has it, or NaN with none of it on. */
    private static double place() {
        PlungePayload now = PlungeFilm.now();
        if (now == null || !PlungeFilm.playing()) return Double.NaN;
        float t = PlungeFilm.t(0);
        int count = now.people().size();
        return switch (now.part()) {
            case PlungePayload.PULL -> t < PlungeFilm.sweeps() + PlungeGeometry.SWEEP_TICKS ? PlungeScore.pull(t) : PlungeScore.under(SCORE.at());
            case PlungePayload.SPACE -> PlungeScore.fall(PlungeFilm.space(0), SCORE.at());
            case PlungePayload.ARRIVE -> PlungeScore.arrive(t, count, SCORE.at());
            case PlungePayload.GREET -> PlungeScore.titles(t);
            default -> Double.NaN;
        };
    }

    /** Whether no fight's music may begin yet: the portal has them (someone dragged in while the Dragon is being fought hears it once they are down). */
    static boolean holds() { return !Double.isNaN(wanted); }

    /** Nothing of the game's own music under it. */
    @SubscribeEvent public static void select(SelectMusicEvent event) { if (SCORE.playing()) event.setMusic(null); }

    /** The game stops every sound as the player changes worlds, but this goes on over it ({@code mixin/CrossingMusicMixin}): whether it did that itself, stopping everything but the music. */
    public static boolean carried(SoundManager sounds) {
        if (!SCORE.playing()) return false;
        SceneMusic.only(sounds);
        return true;
    }

    /** Whether {@code id} is this: slowed and stopped time leave it alone ({@link SlowedSounds}), and so does the hush of the fall. */
    public static boolean is(ResourceLocation id) { return SCORE.is(id); }

    /** Where it should be and where it is, in seconds into it (NaN, nowhere), and how many times it has begun or crossed over (previews). */
    public static double wanted() { return wanted; }
    public static double heard() { return SCORE.at(); }
    public static int begun() { return SCORE.begun(); }
}
