package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of what the Dragon says ({@code endgame/Greeting}), in seconds from its first word ({@link PlungeGeometry#SPEAKS}): "What You Carried" ({@code tools/music/what_you_carried.py}), played by
 * {@code client/sound/SceneMusic}. It comes in under the last of the titles' ({@link PlungeScore}), and it ends on the fight's own first beat, in the fight's own key
 * ({@code client/sound/EndBattleMusic}), which comes in under it. Nobody sings in it.
 *
 * <p>Its lines are as long as the words are: change one in {@code en_us.json}, and the music has to be written to it again. A test says so.</p>
 */
public final class GreetingScore {
    private GreetingScore() {}

    /** "I was chained here"; "You want"; "Come, then", and the beat with it; the roar; its feet leave the ground; the film gives them their own eyes back; and the fight. */
    public static final double CHAINED = 6.2, WANT = 12.6, COME = 17.8, ROARS = 23.7, LEAVES = 25.7, FILM_ENDS = 27, FIGHTS = 27.6;
    /** The recording's end. */
    public static final double END = 32.6;

    public static final FilmMarks MARKS = new FilmMarks(new double[] {}, new double[] {CHAINED, COME, ROARS});
}
