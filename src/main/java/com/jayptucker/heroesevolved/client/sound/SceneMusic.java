package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.ChapterFilm;
import com.jayptucker.heroesevolved.client.hole.CastOffFilm;
import com.jayptucker.heroesevolved.client.hole.PlungeFilm;
import com.jayptucker.heroesevolved.client.newworld.FeltFilm;
import com.jayptucker.heroesevolved.client.reborn.BeamFilm;
import com.jayptucker.heroesevolved.client.reborn.ColdFilm;
import com.jayptucker.heroesevolved.client.reborn.CountedFilm;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.client.reborn.HallFilm;
import com.jayptucker.heroesevolved.client.reborn.KiteFilm;
import com.jayptucker.heroesevolved.client.reborn.LastNightFilm;
import com.jayptucker.heroesevolved.client.reborn.LeavingFilm;
import com.jayptucker.heroesevolved.client.reborn.MendFilm;
import com.jayptucker.heroesevolved.client.reborn.MorningFilm;
import com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm;
import com.jayptucker.heroesevolved.client.reborn.NightFilm;
import com.jayptucker.heroesevolved.client.reborn.ReunionFilm;
import com.jayptucker.heroesevolved.client.reborn.SteelFilm;
import com.jayptucker.heroesevolved.client.reborn.SupperFilm;
import com.jayptucker.heroesevolved.endgame.CastOffScore;
import com.jayptucker.heroesevolved.endportal.GreetingScore;
import com.jayptucker.heroesevolved.newworld.FeltScore;
import com.jayptucker.heroesevolved.reborn.BeamScore;
import com.jayptucker.heroesevolved.reborn.ColdScore;
import com.jayptucker.heroesevolved.reborn.DoorScore;
import com.jayptucker.heroesevolved.reborn.HallScore;
import com.jayptucker.heroesevolved.reborn.KiteScore;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film;
import com.jayptucker.heroesevolved.reborn.LastNightScore;
import com.jayptucker.heroesevolved.reborn.LeavingScore;
import com.jayptucker.heroesevolved.reborn.LighthouseScore;
import com.jayptucker.heroesevolved.reborn.NineFifteenScore;
import com.jayptucker.heroesevolved.reborn.MendScore;
import com.jayptucker.heroesevolved.reborn.NightScore;
import com.jayptucker.heroesevolved.reborn.ReunionScore;
import com.jayptucker.heroesevolved.reborn.SteelScore;
import com.jayptucker.heroesevolved.reborn.SupperScore;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import com.jayptucker.heroesevolved.wither.ChapterFourScore;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * The music of scenes that have a piece of their own (docs/agents/audio.md, "A piece for one scene"): each is a recording on its film's own
 * clock, from the film's first tick, and {@link FilmScore} keeps it there. A film may begin part of the way in (the reunion does, if they walk
 * her home), and so does its music. It plays past the last picture to its last note; a player who skips the film hears it fade.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SceneMusic {
    /** The scenes: the recording, how it is kept to the film, where the film on this screen is in ticks (below 0, it isn't on), and when the film and the recording end in seconds. */
    private static final List<Scene> SCENES = List.of(
            new Scene("under_the_crown", ChapterFourScore.MARKS, ChapterFilm::four, ChapterFourScore.FILM_ENDS, ChapterFourScore.END),
            new Scene("what_you_carried", GreetingScore.MARKS, PlungeFilm::spoken, GreetingScore.FILM_ENDS, GreetingScore.END),
            new Scene("somewhere_else", CastOffScore.MARKS, () -> CastOffFilm.t(0), CastOffScore.FILM_ENDS, CastOffScore.END).carried(),
            new Scene("one_of_five", SteelScore.MARKS, () -> SteelFilm.t(0), SteelScore.FILM_ENDS, SteelScore.END),
            new Scene("one_look_back", LeavingScore.MARKS, () -> LeavingFilm.t(0), LeavingScore.FILM_ENDS, LeavingScore.END),
            new Scene("both_hands", BeamScore.MARKS, () -> BeamFilm.t(0), BeamScore.FILM_ENDS, BeamScore.END),
            new Scene("one_of_them_knows", FeltScore.MARKS, () -> FeltFilm.t(0), FeltScore.FILM_ENDS, FeltScore.END),
            new Scene("half_of_a_name", ColdScore.MARKS, () -> ColdFilm.t(0), ColdScore.FILM_ENDS, ColdScore.END),
            new Scene("counting_for_years", HallScore.MARKS, () -> HallFilm.t(0), HallScore.FILM_ENDS, HallScore.END),
            new Scene("her_side_of_the_door", DoorScore.MARKS, () -> DoorFilm.t(0), DoorScore.FILM_ENDS, DoorScore.END),
            new Scene("the_name_on_the_sign", ReunionScore.MARKS, () -> ReunionFilm.t(0), ReunionScore.FILM_ENDS, ReunionScore.END),
            new Scene("nine_evenings", SupperScore.MARKS, () -> SupperFilm.t(0), SupperScore.FILM_ENDS, SupperScore.END),
            new Scene("is_she_in", NightScore.In.MARKS, () -> NightFilm.first() ? NightFilm.t(0) : -1, NightScore.In.FILM_ENDS, NightScore.In.END),
            new Scene("six_oclock", NightScore.Six.MARKS, () -> NightFilm.first() ? -1 : NightFilm.t(0), NightScore.Six.FILM_ENDS, NightScore.Six.END),
            new Scene("all_of_it", LighthouseScore.Dawn.MARKS, () -> MorningFilm.t(0), LighthouseScore.Dawn.FILM_ENDS, LighthouseScore.Dawn.END),
            new Scene("nine_fifteen", NineFifteenScore.MARKS, () -> NineFifteenFilm.t(0), NineFifteenScore.FILM_ENDS, NineFifteenScore.END),
            new Scene("nine_and_one", LighthouseScore.Counted.MARKS, () -> CountedFilm.t(0), LighthouseScore.Counted.FILM_ENDS, LighthouseScore.Counted.END),
            new Scene("come_down_love", KiteScore.Comes.MARKS, () -> KiteFilm.goes() ? -1 : KiteFilm.t(0), KiteScore.Comes.FILM_ENDS, KiteScore.Comes.END),
            new Scene("over_there", KiteScore.Goes.MARKS, () -> KiteFilm.goes() ? KiteFilm.t(0) : -1, KiteScore.Goes.FILM_ENDS, KiteScore.Goes.END),
            new Scene("up_you_get", LastNightScore.Pulls.MARKS, () -> lastNight(Film.PULLS), LastNightScore.Pulls.FILM_ENDS, LastNightScore.Pulls.END),
            new Scene("not_that_way", LastNightScore.Climbs.MARKS, () -> lastNight(Film.CLIMBS), LastNightScore.Climbs.FILM_ENDS, LastNightScore.Climbs.END),
            new Scene("the_gap", LastNightScore.Holds.MARKS, () -> lastNight(Film.HOLDS), LastNightScore.Holds.FILM_ENDS, LastNightScore.Holds.END),
            new Scene("what_he_held", MendScore.Barn.MARKS, () -> MendFilm.barn() ? MendFilm.t(0) : -1, MendScore.Barn.FILM_ENDS, MendScore.Barn.END),
            new Scene("a_lamp_in_the_window", MendScore.Shop.MARKS, () -> MendFilm.barn() ? -1 : MendFilm.t(0), MendScore.Shop.FILM_ENDS, MendScore.Shop.END));

    private SceneMusic() {}

    private static double lastNight(Film film) { return LastNightFilm.which() == film ? LastNightFilm.t(0) : -1; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        for (Scene scene : SCENES) scene.tick(mc);
    }

    /** Nothing of the game's own music under it. */
    @SubscribeEvent public static void select(SelectMusicEvent event) { for (Scene scene : SCENES) if (scene.score.playing()) event.setMusic(null); }

    /** Whether {@code id} is one of these: slowed and stopped time leave it alone ({@link SlowedSounds}), or it would fall behind its film. */
    static boolean is(ResourceLocation id) {
        for (Scene scene : SCENES) if (scene.score.is(id)) return true;
        return false;
    }

    /** The game stops every sound as the player changes worlds, but the Dragon's throwing them off the End goes home with them ({@code mixin/CrossingMusicMixin}): whether it did that itself, stopping everything but the music. */
    public static boolean carried(SoundManager sounds) {
        for (Scene scene : SCENES) if (scene.carried && scene.score.playing()) { only(sounds); return true; }
        return false;
    }

    /** Every sound there is stops, but not the music of a scene (nor the ending's): for a film's moment without a sound, and as the ending changes worlds. The game's own music does stop. */
    public static void only(SoundManager sounds) {
        Minecraft.getInstance().getMusicManager().stopPlaying();
        for (SoundSource source : SoundSource.values()) if (source != SoundSource.MUSIC) sounds.stop(null, source);
    }

    /** Whether a film with a piece of its own is on this screen. */
    static boolean film() { for (Scene scene : SCENES) if (scene.on) return true; return false; }

    /** Something else begins now: what still rings of a film that is over goes away under it. */
    static void makesWay() { for (Scene scene : SCENES) if (!scene.on && scene.score.playing()) scene.score.fade(); }

    /** Where the one that plays should be and where it is, in seconds into it (NaN, nowhere), and how many times it has begun or crossed over (previews). */
    public static double wanted() { for (Scene s : SCENES) if (s.score.playing()) return s.on ? s.last : Double.NaN; return Double.NaN; }
    public static double heard() { for (Scene s : SCENES) if (s.score.playing()) return s.score.at(); return Double.NaN; }
    public static int begun() { for (Scene s : SCENES) if (s.score.playing()) return s.score.begun(); return 0; }

    private static final class Scene {
        /** A film counts as seen to its end from this many seconds before it: the server may take it off the screen a moment early. */
        private static final double EARLY = 1;
        private final FilmScore score;
        private final DoubleSupplier film;
        private final double filmEnds, end;
        /** Whether the film is on, and where it last was, in seconds. */
        private boolean on;
        private double last;
        /** Whether it goes on over a change of worlds. */
        private boolean carried;

        Scene(String name, FilmMarks marks, DoubleSupplier film, double filmEnds, double end) {
            score = new FilmScore(name, marks);
            this.film = film;
            this.filmEnds = filmEnds;
            this.end = end;
        }

        Scene carried() { carried = true; return this; }

        void tick(Minecraft mc) {
            if (mc.level == null) {
                if (score.playing()) score.cut();
                on = false;
                return;
            }
            if (mc.isPaused()) { score.tick(); return; }
            double t = film.getAsDouble();
            on = t >= 0;
            if (on) { last = t / 20; score.follow(last, end); return; }
            if (!score.playing()) return;
            if (last < filmEnds - EARLY) score.fade();
            score.tick();
        }
    }
}
