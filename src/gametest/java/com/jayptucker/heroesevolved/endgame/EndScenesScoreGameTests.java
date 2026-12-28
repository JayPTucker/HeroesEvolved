package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endportal.GreetingScore;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.endportal.PlungeScore;
import com.jayptucker.heroesevolved.reborn.DoorScoreGameTests;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of what the Dragon says before its fight ({@link GreetingScore}), and of it throwing everyone off the End ({@link CastOffScore}): the beats are where the recordings have them, and they keep to the films. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndScenesScoreGameTests {
    @GameTest(template = "rewind_empty") public static void whatTheDragonSaysIsWhereItsMusicHasIt(GameTestHelper h) {
        var words = Greeting.spoken();
        int first = words.getFirst(), last = words.getLast() - first;
        h.assertTrue(first == PlungeGeometry.SPEAKS && words.size() == 5, "It says four things, and the music begins with the first: " + words);
        // The fight comes in under its last chord, and the titles' last chord dies away under its first.
        h.assertTrue(GreetingScore.END > GreetingScore.FIGHTS + 3 && PlungeScore.END > PlungeScore.SPEAKS_AT + 2 && PlungeScore.END < PlungeScore.SPEAKS_AT + GreetingScore.CHAINED, "One leads into the next");
        DoorScoreGameTests.keeps(h, GreetingScore.MARKS, 0, (int) (GreetingScore.FILM_ENDS * 20), 3);
        DoorScoreGameTests.there(h, "what_you_carried");
        DoorScoreGameTests.same(h, "I was chained here", words.get(1) - first, GreetingScore.CHAINED, "you want", words.get(2) - first, GreetingScore.WANT, "come, then", words.get(3) - first, GreetingScore.COME,
                "it roars", last + PlungeGeometry.ROARS, GreetingScore.ROARS, "it leaves the ground", last + PlungeGeometry.LEAVES, GreetingScore.LEAVES, "the fight", last + PlungeGeometry.FIGHTS, GreetingScore.FIGHTS);
    }

    @GameTest(template = "rewind_empty") public static void theThrowIsWhereItsMusicHasIt(GameTestHelper h) {
        int last = CastOffGeometry.SPEAKS + Speech.ticks(CastOff.line());
        DoorScoreGameTests.keeps(h, CastOffScore.MARKS, 0, last + CastOffGeometry.BEATS + CastOffGeometry.HOME, 3);
        DoorScoreGameTests.there(h, "somewhere_else");
        DoorScoreGameTests.same(h, "they can see", CastOffGeometry.SEEN, CastOffScore.SEEN, "it lands", CastOffGeometry.LANDS, CastOffScore.LANDS, "it speaks", CastOffGeometry.SPEAKS, CastOffScore.SPEAKS,
                "its wings go up", last + CastOffGeometry.RAISES, CastOffScore.RAISES, "they are thrown", last + CastOffGeometry.BEATS, CastOffScore.BEATS, "from under them", last + CastOffGeometry.BEATS + CastOffGeometry.BELOW, CastOffScore.BELOW,
                "it is dark", last + CastOffGeometry.BEATS + CastOffGeometry.DARK, CastOffScore.DARK, "home", CastOffGeometry.length(last), CastOffScore.FILM_ENDS);
    }
}
