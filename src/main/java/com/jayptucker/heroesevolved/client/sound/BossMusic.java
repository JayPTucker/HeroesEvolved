package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyScore;
import com.jayptucker.heroesevolved.keeper.KeeperEntity;
import com.jayptucker.heroesevolved.keeper.KeeperScore;
import com.jayptucker.heroesevolved.signal.SignalScore;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
import com.jayptucker.heroesevolved.sounds.FightScore;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import com.jayptucker.heroesevolved.turning.DirectorScore;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * The music of Volume Two's bosses (docs/agents/audio.md, "A piece for a fight"): one recording each, with a stretch for every part of the fight that goes round until the next one begins
 * ({@link FightScore}). It follows the boss this screen can see: the next part comes in on a blow, on the next bar; he goes down on one; and it is gone while a film has the screen, which has a
 * piece of its own ({@link SceneMusic}), and when he is.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BossMusic {
    private static final List<Fight> FIGHTS = List.of(new Fight("everything_twice", GuyScore.SCORE, BossMusic::guynorman), new Fight("one_slice_at_a_time", KeeperScore.SCORE, BossMusic::keeper),
            new Fight("two_hundred_and_eleven", DirectorScore.SCORE, BossMusic::director), new Fight("and_a_second", SignalScore.SCORE, BossMusic::signalman));
    /** Ticks: how fast it makes way for a film. */
    private static final int FOR_A_FILM = 12;

    private BossMusic() {}

    /** Which part of his fight Guynorman is in. (With a film on he is still there, and nobody sees him; and some nights he is only passing.) */
    private static int guynorman(Level here) {
        GuyEntity him = GuyEntity.fought(here);
        return him == null || !him.sings() || him.isInvisible() ? FightScore.NONE : him.act() == GuyAct.DOWN ? FightScore.DOWN : him.part();
    }

    private static int keeper(Level here) {
        KeeperEntity him = KeeperEntity.fought(here);
        return him == null ? FightScore.NONE : KeeperScore.part(him.act(), him.part(), him.lamp().power() > 0);
    }

    private static int director(Level here) {
        DirectorEntity him = DirectorEntity.fought(here);
        return him == null ? FightScore.NONE : DirectorScore.part(him.state(), him.phase());
    }

    private static int signalman(Level here) {
        SignalmanEntity him = SignalmanEntity.fought(here);
        return him == null ? FightScore.NONE : SignalScore.part(him.act(), him.part());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        for (Fight fight : FIGHTS) fight.tick(mc);
    }

    /** Nothing of the game's own music under it. */
    @SubscribeEvent public static void select(SelectMusicEvent event) { for (Fight fight : FIGHTS) if (fight.score.playing()) event.setMusic(null); }

    /** Whether {@code id} is one of these: slowed and stopped time leave it alone ({@link SlowedSounds}), or it would lose its place. */
    static boolean is(ResourceLocation id) {
        for (Fight fight : FIGHTS) if (fight.score.is(id)) return true;
        return false;
    }

    /** Which part is heard, where in the recording that is in seconds (NaN, nowhere), and how many times it has begun or crossed over (previews). */
    public static int part() { for (Fight f : FIGHTS) if (f.score.playing()) return f.place.part(); return FightScore.NONE; }
    public static double heard() { for (Fight f : FIGHTS) if (f.score.playing()) return f.score.at(); return Double.NaN; }
    public static int begun() { for (Fight f : FIGHTS) if (f.score.playing()) return f.score.begun(); return 0; }

    private static final class Fight {
        private final FilmScore score;
        private final FightScore.Follower place;
        private final ToIntFunction<Level> part;
        private final double end;

        Fight(String name, FightScore laid, ToIntFunction<Level> part) {
            score = new FilmScore(name, laid.marks());
            place = new FightScore.Follower(laid);
            end = laid.end();
            this.part = part;
        }

        void tick(Minecraft mc) {
            if (mc.level == null) {
                if (score.playing()) score.cut();
                place.silent();
                return;
            }
            if (mc.isPaused()) { score.tick(); return; }
            boolean down = place.part() == FightScore.DOWN, film = SceneMusic.film();
            int now = part.applyAsInt(mc.level);
            if (film && now != FightScore.DOWN) now = FightScore.NONE;
            // The last blow rings out by itself, over whatever comes next and when he has gone.
            if (down && now != 1) { score.tick(); if (!score.playing()) place.silent(); return; }
            double at = place.at(now, score.at());
            if (Double.isNaN(at)) {
                if (score.playing()) score.fade(film ? FOR_A_FILM : FilmScore.AWAY);
                score.tick();
                return;
            }
            if (!score.playing()) SceneMusic.makesWay();
            score.follow(at, end);
        }
    }
}
