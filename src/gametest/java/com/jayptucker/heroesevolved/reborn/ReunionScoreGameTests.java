package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of Claire's coming home ({@link ReunionScore}) is on the film's clock: its beats are where the recording has them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class ReunionScoreGameTests {
    /** A line made longer or shorter moves everything after it: then the piece must be played again with its bars moved (tools/music/the_name_on_the_sign.py). */
    @GameTest(template = "rewind_empty") public static void itsBeatsAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        beats.put("the light on the shop", new double[] {ReunionGeometry.LIGHT, ReunionScore.LIGHT});
        beats.put("You're late", new double[] {ReunionGeometry.LATE.at(), ReunionScore.LATE});
        beats.put("he turns round", new double[] {ReunionGeometry.TURNS, ReunionScore.TURNS});
        beats.put("she has hold of him", new double[] {ReunionGeometry.HUG, ReunionScore.HUG});
        beats.put("they let go", new double[] {ReunionGeometry.PARTS, ReunionScore.PARTS});
        beats.put("he sees her sleeve", new double[] {ReunionGeometry.SEES, ReunionScore.SEES});
        beats.put("she can't heal any more", new double[] {ReunionGeometry.GONE.said(), ReunionScore.LOST});
        beats.put("I'll show you", new double[] {ReunionGeometry.SHOW.at(), ReunionScore.SHOWS});
        beats.put("the end of it", new double[] {ReunionGeometry.END, ReunionScore.FILM_ENDS});
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .2, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        h.succeed();
    }

    /** From the wood or from the bell, on time or a little slow: it is never far out on a beat, never comes in hard, and hardly ever crosses over. */
    @GameTest(template = "rewind_empty") public static void itKeepsToTheFilm(GameTestHelper h) {
        for (int from : new int[] {0, ReunionGeometry.BELL}) for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = from / 20.0;
            int crossed = 0, since = 0;
            for (double t = from; t < ReunionGeometry.END; t += pace) {
                double wanted = (int) t / 20.0;
                var step = ReunionScore.MARKS.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                if (Math.abs(wanted - ReunionScore.HUG) < .03) h.assertTrue(Math.abs(heard - wanted) < .35, "At a pace of %.2f it is %.2f s out as she has hold of him".formatted(pace, heard - wanted));
                heard += .05;
            }
            h.assertTrue(crossed <= (pace == 1 ? 0 : 4), "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
        h.succeed();
    }

    /** The recording is there, and is called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theRecordingIsThere(GameTestHelper h) {
        try (var sounds = ReunionScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json"); var ogg = ReunionScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/the_name_on_the_sign.ogg")) {
            h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of the reunion's music");
            h.assertTrue(sounds != null && new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("heroesevolved:music/the_name_on_the_sign"), "sounds.json doesn't know the reunion's music");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
