package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of the last night's three films and of supper's two halves ({@link LastNightScore}, {@link MendScore}) is on their clocks: their beats are where the recordings have them, however fast the server runs. */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LastNightScoreGameTests {
    private static final class Beats {
        private final Map<String, double[]> all = new LinkedHashMap<>();
        Beats at(String what, double ticks, double seconds) { all.put(what, new double[] {ticks / 20, seconds}); return this; }
        void same(GameTestHelper h) {
            all.forEach((what, at) -> h.assertTrue(Math.abs(at[0] - at[1]) < .06, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0], at[1])));
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty") public static void hePullsTheLightDownWhereItsMusicHasIt(GameTestHelper h) {
        new Beats().at("It'll go cold", LastNightGeometry.Pulls.COLD.at(), LastNightScore.Pulls.COLD).at("up the wall", LastNightGeometry.Pulls.WALL, LastNightScore.Pulls.WALL)
                .at("he is there", LastNightGeometry.Pulls.CROWN, LastNightScore.Pulls.CROWN).at("the yard", LastNightGeometry.Pulls.YARD, LastNightScore.Pulls.YARD)
                .at("he stirs", LastNightGeometry.Pulls.STIRS, LastNightScore.Pulls.STIRS).at("he pulls", LastNightGeometry.Pulls.PULLS, LastNightScore.Pulls.PULLS)
                .at("it lurches", LastNightGeometry.Pulls.LURCHES, LastNightScore.Pulls.LURCHES).at("he sees them", LastNightGeometry.Pulls.SEES, LastNightScore.Pulls.SEES)
                .at("he asks", LastNightGeometry.Pulls.BEHIND.at(), LastNightScore.Pulls.ASKS).at("and again", LastNightGeometry.Pulls.AGAIN.at(), LastNightScore.Pulls.AGAIN)
                .at("a third time", LastNightGeometry.Pulls.THRICE.at(), LastNightScore.Pulls.THRICE).at("he steps off", LastNightGeometry.Pulls.STEPS, LastNightScore.Pulls.STEPS)
                .at("he is down", LastNightGeometry.Pulls.LANDS, LastNightScore.Pulls.LANDS).at("the end of it", LastNightGeometry.Pulls.END, LastNightScore.Pulls.FILM_ENDS).same(h);
    }

    @GameTest(template = "rewind_empty") public static void theArmClimbsWhereItsMusicHasIt(GameTestHelper h) {
        new Beats().at("its fingers", LastNightGeometry.Climbs.FINGERS, LastNightScore.Climbs.FINGERS).at("it goes", LastNightGeometry.Climbs.GOES, LastNightScore.Climbs.GOES)
                .at("the wall", LastNightGeometry.Climbs.WALL, LastNightScore.Climbs.WALL).at("one pull", LastNightGeometry.Climbs.PULL, LastNightScore.Climbs.PULL)
                .at("over the rail", LastNightGeometry.Climbs.OVER, LastNightScore.Climbs.OVER).at("the light", LastNightGeometry.Climbs.SPREADS, LastNightScore.Climbs.SPREADS)
                .at("the end of it", LastNightGeometry.Climbs.END, LastNightScore.Climbs.FILM_ENDS).same(h);
    }

    @GameTest(template = "rewind_empty") public static void theShieldClosesAndTearsWhereItsMusicHasIt(GameTestHelper h) {
        new Beats().at("the radio", LastNightGeometry.Holds.RADIO, LastNightScore.Holds.RADIO).at("anything to eat", LastNightGeometry.Holds.EAT, LastNightScore.Holds.EAT)
                .at("I had supper on", LastNightGeometry.Holds.SUPPER.at(), LastNightScore.Holds.SUPPER).at("he looks up", LastNightGeometry.Holds.LOOK, LastNightScore.Holds.LOOK)
                .at("whose light it is", LastNightGeometry.Holds.LILY, LastNightScore.Holds.LILY).at("Worldwalking steps in", LastNightGeometry.Holds.STEPS, LastNightScore.Holds.STEPS)
                .at("the hand goes in", LastNightGeometry.Holds.IN, LastNightScore.Holds.IN).at("the hand is out", LastNightGeometry.Holds.OUT, LastNightScore.Holds.OUT)
                .at("the shard", LastNightGeometry.Holds.SHARD, LastNightScore.Holds.SHARD).at("he goes over", LastNightGeometry.Holds.FALLS, LastNightScore.Holds.FALLS)
                .at("he is caught", LastNightGeometry.Holds.CAUGHT, LastNightScore.Holds.CAUGHT).at("laid down", LastNightGeometry.Holds.LAID, LastNightScore.Holds.LAID)
                .at("the two of them", LastNightGeometry.Holds.TWO, LastNightScore.Holds.TWO).at("it rises", LastNightGeometry.Holds.RISES, LastNightScore.Holds.RISES)
                .at("up out of the air", LastNightGeometry.Holds.ROUND, LastNightScore.Holds.ROUND).at("the two are one", LastNightGeometry.Holds.MEET, LastNightScore.Holds.MEET)
                .at("it closes", LastNightGeometry.Holds.CLOSED, LastNightScore.Holds.CLOSED)
                .at("the flare breaks on it", LastNightGeometry.Holds.BREAKS, LastNightScore.Holds.BREAKS).at("their hands", LastNightGeometry.Holds.HANDS, LastNightScore.Holds.HANDS)
                .at("it tears", LastNightGeometry.Holds.TEARS, LastNightScore.Holds.TEARS).at("it leans", LastNightGeometry.Holds.LEANS, LastNightScore.Holds.LEANS)
                .at("Claire", LastNightGeometry.Holds.SHE, LastNightScore.Holds.SHE).at("Peter", LastNightGeometry.Holds.HE, LastNightScore.Holds.HE)
                .at("the masts push", LastNightGeometry.Holds.PUSH, LastNightScore.Holds.PUSH).at("the mirror bursts", LastNightGeometry.Holds.BURSTS, LastNightScore.Holds.BURSTS)
                .at("further off", LastNightGeometry.Holds.FAR, LastNightScore.Holds.FAR).at("Is it gone?", LastNightGeometry.Holds.GONE.at(), LastNightScore.Holds.GONE)
                .at("No", LastNightGeometry.Holds.FURTHER.at(), LastNightScore.Holds.FURTHER)
                .at("the night", LastNightGeometry.Holds.NIGHT, LastNightScore.Holds.NIGHT).at("they go down", LastNightGeometry.Holds.KNEES, LastNightScore.Holds.KNEES)
                .at("the candle", LastNightGeometry.Holds.CANDLE, LastNightScore.Holds.CANDLE).at("it is dark", LastNightGeometry.Holds.BLACK, LastNightScore.Holds.BLACK)
                .at("the end of it", LastNightGeometry.Holds.END, LastNightScore.Holds.FILM_ENDS).same(h);
    }

    @GameTest(template = "rewind_empty") public static void supperInTheBarnIsWhereItsMusicHasIt(GameTestHelper h) {
        new Beats().at("the match", MendGeometry.MATCH, MendScore.Barn.MATCH).at("along the arm", MendGeometry.ALONG, MendScore.Barn.ALONG).at("the jar", MendGeometry.JAR, MendScore.Barn.JAR)
                .at("the blankets", MendGeometry.BLANKET, MendScore.Barn.BLANKET).at("her face", MendGeometry.HER, MendScore.Barn.HER).at("his hands", MendGeometry.HANDS, MendScore.Barn.HANDS)
                .at("I can start", MendGeometry.START.at(), MendScore.Barn.START).at("the plate", MendGeometry.PLATE, MendScore.Barn.PLATE).at("nobody to take it", MendGeometry.NOBODY, MendScore.Barn.NOBODY)
                .at("it is put down", MendGeometry.DOWN, MendScore.Barn.DOWN).at("his hand closes", MendGeometry.CLOSES, MendScore.Barn.CLOSES).at("her bandage", MendGeometry.BANDAGE, MendScore.Barn.BANDAGE)
                .at("it is off", MendGeometry.OFF, MendScore.Barn.OFF).at("Claire", MendGeometry.CLAIRE, MendScore.Barn.CLAIRE).at("between the two of them", MendGeometry.BETWEEN, MendScore.Barn.BETWEEN)
                .at("it stops", MendGeometry.STOPS, MendScore.Barn.STOPS).at("the barn is dark", MendGeometry.BARN_BLACK, MendScore.Barn.BLACK).at("the end of it", MendGeometry.BARN_END, MendScore.Barn.FILM_ENDS).same(h);
    }

    @GameTest(template = "rewind_empty") public static void thePageBurnsWhereItsMusicHasIt(GameTestHelper h) {
        new Beats().at("the page", MendGeometry.PAGE, MendScore.Shop.PAGE).at("it is open", MendGeometry.OPEN, MendScore.Shop.OPEN).at("a shadow on it", MendGeometry.SHADOW, MendScore.Shop.SHADOW)
                .at("a finger", MendGeometry.FINGER, MendScore.Shop.FINGER).at("it fits", MendGeometry.FITS, MendScore.Shop.FITS).at("it goes down", MendGeometry.LOWERS, MendScore.Shop.LOWERS)
                .at("there she is", MendGeometry.LOWERED, MendScore.Shop.LOWERED).at("his face", MendGeometry.FACE, MendScore.Shop.FACE).at("the stove", MendGeometry.STOVE, MendScore.Shop.STOVE)
                .at("its door", MendGeometry.DOOR, MendScore.Shop.DOOR).at("it catches", MendGeometry.CATCHES, MendScore.Shop.CATCHES).at("it is burnt", MendGeometry.BURNT, MendScore.Shop.BURNT)
                .at("her blanket", MendGeometry.COVERS, MendScore.Shop.COVERS).at("her hand", MendGeometry.HOLDS, MendScore.Shop.HOLDS).at("he has hold of it", MendGeometry.HELD_FAST, MendScore.Shop.HELD_FAST)
                .at("the lamp in the window", MendGeometry.WINDOW, MendScore.Shop.WINDOW).at("the shop is dark", MendGeometry.SHOP_BLACK, MendScore.Shop.BLACK).at("the next chapter's name", MendGeometry.TITLE, MendScore.Shop.TITLE)
                .at("the end of it", MendGeometry.SHOP_END, MendScore.Shop.FILM_ENDS).same(h);
    }

    /** On time or a little slow, none of them is ever far out on a beat, comes in hard, or crosses over more than now and then. */
    @GameTest(template = "rewind_empty") public static void theLastNightsAndSuppersMusicKeepsToItsFilms(GameTestHelper h) {
        keeps(h, LastNightScore.Pulls.MARKS, LastNightGeometry.Pulls.END);
        keeps(h, LastNightScore.Climbs.MARKS, LastNightGeometry.Climbs.END);
        keeps(h, LastNightScore.Holds.MARKS, LastNightGeometry.Holds.END);
        keeps(h, MendScore.Barn.MARKS, MendGeometry.BARN_END);
        keeps(h, MendScore.Shop.MARKS, MendGeometry.SHOP_END);
        h.succeed();
    }
    private static void keeps(GameTestHelper h, FilmMarks marks, int end) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < end; t += pace) {
                double wanted = (int) t / 20D;
                var step = marks.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : marks.beats()) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(pace == 1 ? crossed == 0 : crossed <= 8, "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
    }

    /** The recordings are there, and are called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theLastNightsAndSuppersRecordingsAreThere(GameTestHelper h) {
        try (var sounds = LastNightScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json")) {
            String known = sounds == null ? "" : new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String name : new String[] {"up_you_get", "not_that_way", "the_gap", "what_he_held", "a_lamp_in_the_window"}) try (var ogg = LastNightScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + name + ".ogg")) {
                h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of " + name);
                h.assertTrue(known.contains("heroesevolved:music/" + name), "sounds.json doesn't know " + name);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
