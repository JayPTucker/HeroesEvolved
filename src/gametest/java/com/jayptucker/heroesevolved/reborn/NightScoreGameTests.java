package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of the night Guynorman comes to town ({@link NightScore}) is on its two films' clocks: their beats are where the recordings have them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class NightScoreGameTests {
    /** A line made longer or shorter moves everything after it: then that piece must be played again (tools/music/is_she_in.py). */
    @GameTest(template = "rewind_empty") public static void theFirstFilmsBeatsAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        for (int i = 0; i < NightScore.In.OUT.length; i++) beats.put("lamp " + (i + 1), new double[] {NightGeometry.In.out(i, NightScore.In.OUT.length), NightScore.In.OUT[i]});
        for (int i = 0; i < 3; i++) beats.put("knock " + (i + 1), new double[] {NightGeometry.In.knock(i), NightScore.In.KNOCKS[i]});
        for (int i = 0; i < NightGeometry.In.TIMES; i++) beats.put("I had supper on, " + (i + 1), new double[] {NightGeometry.In.again(i), NightScore.In.AGAIN[i]});
        beats.put("the door moves", new double[] {NightGeometry.In.OPENS, NightScore.In.OPENS});
        beats.put("Is she in?", new double[] {NightGeometry.In.EVENING.at(), NightScore.In.ASKS});
        beats.put("Peter's door", new double[] {NightGeometry.In.PORCH, NightScore.In.PORCH});
        beats.put("Everybody in", new double[] {NightGeometry.In.EVERYBODY.at(), NightScore.In.NOW});
        beats.put("a polo shirt", new double[] {NightGeometry.In.POLO.at(), NightScore.In.POLO});
        beats.put("Guy?", new double[] {NightGeometry.In.GUY.at(), NightScore.In.GUY});
        beats.put("he hears his name", new double[] {NightGeometry.In.HEARD, NightScore.In.HEARD});
        beats.put("he turns round", new double[] {NightGeometry.In.ROUND, NightScore.In.ROUND});
        beats.put("the last lamp goes", new double[] {NightGeometry.In.LAMP, NightScore.In.LAMP});
        beats.put("the arm is down", new double[] {NightGeometry.In.FALLS + 7, NightScore.In.SMASH});
        beats.put("the end of it", new double[] {NightGeometry.In.END, NightScore.In.FILM_ENDS});
        same(h, beats);
    }

    /** The same for the second (tools/music/six_oclock.py): and a beat of its music is one of his steps. */
    @GameTest(template = "rewind_empty") public static void theSecondFilmsBeatsAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        beats.put("She'll be home", new double[] {NightGeometry.Six.HOME.at(), NightScore.Six.HOME});
        beats.put("it is down", new double[] {NightGeometry.Six.DOWN, NightScore.Six.DOWN});
        beats.put("from inside", new double[] {NightGeometry.Six.DOOR, NightScore.Six.DOOR});
        for (int i = 0; i < 2; i++) beats.put("knock " + (i + 1), new double[] {NightGeometry.Six.knock(i), NightScore.Six.KNOCKS[i]});
        beats.put("the street", new double[] {NightGeometry.Six.STREET, NightScore.Six.STREET});
        beats.put("he is gone", new double[] {NightGeometry.Six.GONE, NightScore.Six.GONE});
        beats.put("Is everybody okay?", new double[] {NightGeometry.Six.OKAY.at(), NightScore.Six.OKAY});
        beats.put("the last lamp", new double[] {NightGeometry.Six.LAST, NightScore.Six.LAST});
        beats.put("Wait", new double[] {NightGeometry.Six.WAIT.at(), NightScore.Six.WAIT});
        beats.put("it is dark", new double[] {NightGeometry.Six.BLACK, NightScore.Six.BLACK});
        for (int i = 0; i < 3; i++) beats.put("glass " + (i + 1), new double[] {NightGeometry.Six.glass(i), NightScore.Six.GLASS[i]});
        beats.put("the end of it", new double[] {NightGeometry.Six.END, NightScore.Six.FILM_ENDS});
        same(h, beats);
    }
    private static void same(GameTestHelper h, Map<String, double[]> beats) {
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .11, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        h.succeed();
    }

    /** On time or a little slow, neither is ever far out on a beat, comes in hard, or crosses over more than now and then. */
    @GameTest(template = "rewind_empty") public static void theyKeepToTheFilms(GameTestHelper h) {
        keeps(h, NightScore.In.MARKS, NightGeometry.In.END, NightScore.In.KNOCKS[0], NightScore.In.ROUND);
        keeps(h, NightScore.Six.MARKS, NightGeometry.Six.END, NightScore.Six.WALK, NightScore.Six.LAST);
        h.succeed();
    }
    private static void keeps(GameTestHelper h, FilmMarks marks, int end, double... on) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < end; t += pace) {
                double wanted = (int) t / 20.0;
                var step = marks.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : on) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(crossed <= (pace == 1 ? 0 : 4), "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
    }

    /** The recordings are there, and are called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theRecordingsAreThere(GameTestHelper h) {
        try (var sounds = NightScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json")) {
            String known = sounds == null ? "" : new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String name : new String[] {"is_she_in", "six_oclock"}) try (var ogg = NightScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + name + ".ogg")) {
                h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of " + name);
                h.assertTrue(known.contains("heroesevolved:music/" + name), "sounds.json doesn't know " + name);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
