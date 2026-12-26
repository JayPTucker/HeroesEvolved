package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of how supper at Guynorman's ends ({@link SupperScore}) is on the film's clock: its beats are where the recording has them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class SupperScoreGameTests {
    /** An evening or a line made longer or shorter moves everything after it: then the piece must be played again (tools/music/nine_evenings.py). */
    @GameTest(template = "rewind_empty") public static void suppersBeatsAreWhereItsMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        h.assertTrue(SupperGeometry.EVENINGS.size() == SupperScore.EVENINGS.length && SupperGeometry.CLOCKS == SupperScore.CLOCKS.length, "Another number of evenings, or of clocks, than in the music");
        for (int i = 0; i < SupperScore.EVENINGS.length; i++) beats.put("evening " + (i + 1), new double[] {SupperGeometry.evening(i), SupperScore.EVENINGS[i]});
        for (int i = 0; i < SupperScore.CLOCKS.length; i++) beats.put("clock " + (i + 1), new double[] {SupperGeometry.clock(i), SupperScore.CLOCKS[i]});
        beats.put("tonight", new double[] {SupperGeometry.TONIGHT, SupperScore.TONIGHT});
        beats.put("Get out", new double[] {SupperGeometry.OUT.at(), SupperScore.OUT});
        beats.put("the drawer", new double[] {SupperGeometry.DRAWER, SupperScore.DRAWER});
        beats.put("his arm along the table", new double[] {SupperGeometry.SWEEP, SupperScore.SWEEP});
        beats.put("it is all on the floor", new double[] {SupperGeometry.SPENT, SupperScore.SPENT});
        beats.put("he is alone", new double[] {SupperGeometry.ALONE, SupperScore.ALONE});
        beats.put("the drawer answers", new double[] {SupperGeometry.ANSWERS, SupperScore.ANSWERS});
        beats.put("he has turned to it", new double[] {SupperGeometry.REACHED, SupperScore.REACHED});
        beats.put("the end of it", new double[] {SupperGeometry.END, SupperScore.FILM_ENDS});
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .11, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        h.succeed();
    }

    /** On time or a little slow, it is never far out as his arm goes, at the first clock or at the last, never comes in hard, and hardly ever crosses over. */
    @GameTest(template = "rewind_empty") public static void suppersMusicKeepsToItsFilm(GameTestHelper h) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < SupperGeometry.END; t += pace) {
                double wanted = (int) t / 20.0;
                var step = SupperScore.MARKS.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : new double[] {SupperScore.SWEEP, SupperScore.CLOCKS[0], SupperScore.CLOCKS[8]})
                    if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(crossed <= (pace == 1 ? 0 : 5), "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
        h.succeed();
    }

    /** The recording is there, and is called what the game plays. */
    @GameTest(template = "rewind_empty") public static void suppersRecordingIsThere(GameTestHelper h) {
        try (var sounds = SupperScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json"); var ogg = SupperScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/nine_evenings.ogg")) {
            h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of the supper's music");
            h.assertTrue(sounds != null && new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("heroesevolved:music/nine_evenings"), "sounds.json doesn't know the supper's music");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
