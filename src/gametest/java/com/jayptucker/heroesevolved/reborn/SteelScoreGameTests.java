package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of the steel coming out ({@link SteelScore}) is on the film's clock: its beats are where the recording has them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class SteelScoreGameTests {
    /** A shot or a line made longer or shorter moves everything after it: then the piece must be played again (tools/music/one_of_five.py). */
    @GameTest(template = "rewind_empty") public static void theSteelsBeatsAreWhereItsMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        h.assertTrue(SteelGeometry.touches() == SteelScore.TOUCHED.length, "Another number of pieces than in the music");
        for (int i = 0; i < SteelScore.TOUCHED.length; i++) beats.put("piece " + (i + 1), new double[] {SteelGeometry.touched(i), SteelScore.TOUCHED[i]});
        beats.put("no", new double[] {SteelGeometry.NO, SteelScore.NO});
        beats.put("they are on the table", new double[] {SteelGeometry.LAID, SteelScore.LAID});
        beats.put("out of their eyes", new double[] {SteelGeometry.EYES, SteelScore.EYES});
        beats.put("he has hold of the last", new double[] {SteelGeometry.GRIPS, SteelScore.GRIPS});
        beats.put("everything stops", new double[] {SteelGeometry.OUT, SteelScore.STOPS});
        beats.put("the room, stopped", new double[] {SteelGeometry.ROOM, SteelScore.ROOM});
        beats.put("Sylar's face", new double[] {SteelGeometry.HIM, SteelScore.HIM});
        beats.put("his", new double[] {SteelGeometry.HIS, SteelScore.HIS});
        beats.put("it goes on", new double[] {SteelGeometry.RUNS, SteelScore.RUNS});
        beats.put("she has the jar", new double[] {SteelGeometry.CATCHES, SteelScore.CATCHES});
        beats.put("it rings in the dish", new double[] {SteelGeometry.RINGS, SteelScore.RINGS});
        beats.put("his hand on the rest", new double[] {SteelGeometry.PALM, SteelScore.PALM});
        beats.put("all of them", new double[] {SteelGeometry.THEM, SteelScore.THEM});
        beats.put("they sit up", new double[] {SteelGeometry.UP, SteelScore.UP});
        beats.put("the dish goes", new double[] {SteelGeometry.SLIDES, SteelScore.SLIDES});
        beats.put("the end of it", new double[] {SteelGeometry.END, SteelScore.FILM_ENDS});
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .06, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        // (Their heart, which the film plays, is what the piano plays with it.)
        h.assertTrue(SteelGeometry.BEATS == 22, "The music has 1.1 s from one beat of their heart to the next");
        h.succeed();
    }

    /** On time or a little slow, it is never far out as the room stops or goes on, never comes in hard, and hardly ever crosses over. */
    @GameTest(template = "rewind_empty") public static void theSteelsMusicKeepsToItsFilm(GameTestHelper h) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < SteelGeometry.END; t += pace) {
                double wanted = (int) t / 20.0;
                var step = SteelScore.MARKS.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : new double[] {SteelScore.STOPS, SteelScore.RUNS, SteelScore.RINGS})
                    if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(crossed <= (pace == 1 ? 0 : 5), "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
        h.succeed();
    }

    /** The recording is there, and is called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theSteelsRecordingIsThere(GameTestHelper h) {
        try (var sounds = SteelScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json"); var ogg = SteelScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/one_of_five.ogg")) {
            h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of the steel's music");
            h.assertTrue(sounds != null && new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("heroesevolved:music/one_of_five"), "sounds.json doesn't know the steel's music");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
