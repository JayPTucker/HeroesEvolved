package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.client.effects.TempestCamera.Shot;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.ease;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;

/**
 * The lens for every other time they tried ({@link TriesFilm}), on {@link UndoneLens}'s behalf from when they first go back until
 * they go for the last time. It is set down beside them and left there while they come and go, so that nothing in the picture
 * changes but them; then it is in among them while they talk; it goes up and back until all of them are in it; and once there is
 * only one, it is right before them, with the sword between; and then low, on the other side of them, with the fire in the picture.
 */
final class TriesLens {
    private TriesLens() {}

    /** This much of a cut's own time is still the shot before it (they have only just gone). */
    static final float FROM = FIRST + 2, UNTIL = UndoneGeometry.LEAVES + 2;

    /** How far in it is, as {@link UndoneLens#fov}: 1 for the player's own. */
    static double zoom(float u) {
        if (u >= ALL && u < LOOKS) return Mth.lerp(k(u, ALL, ALONE), 1, .86);
        return u >= LOOKS && u < TURNS ? Mth.lerp(k(u, LOOKS, TURNS), .86, .78) : 1;
    }

    private static float k(float u, float from, float to) { return ease((u - from) / (to - from)); }

    static Shot shot(TriesFilm.Place p, float u) {
        Vec3 at = p.at(), away = p.away(), side = p.side();
        if (u < TALK) {
            // On three legs beside them, and left there: in by a hand's breadth over all of it.
            float in = (u - FROM) / (TALK - FROM);
            return UndoneLens.clear(at.add(0, 1.2, 0), on(at, away, side, 1.95, 4.35 - .3 * in, 1.6), on(at, away, side, .15, -1.1, 1.0));
        }
        // Three times they talked about it: from behind one, from behind the other, and from outside all of them.
        if (u < TALK_TWO) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 2.5 - .15 * k(u, TALK, TALK_TWO), 1.45, 1.6), on(at, away, side, -.25, -.2, 1.22));
        if (u < TALK_MORE) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 2.2 - .15 * k(u, TALK_TWO, TALK_MORE), -1.75, 1.45), on(at, away, side, -.25, .25, 1.2));
        if (u < ALL) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 4.3 - .3 * k(u, TALK_MORE, ALL), .55, 1.95), on(at, away, side, -.4, 0, 1.0));
        if (u < LOOKS) {
            // And all of them: up, and back, until there is only the one.
            float up = k(u, ALL - 8, ALONE), down = k(u, ALONE - 4, LOOKS + 6);
            return UndoneLens.clear(at.add(0, 2.6, 0), on(at, away, side, 6.2 + 4.6 * up - 1.6 * down, .9 - .5 * up, 2.2 + 5 * up - 1.4 * down), on(at, away, side, -.6 - .5 * up + .5 * down, 0, 1.0));
        }
        if (u < TURNS) {
            // Before them, the sword between, and the fire at the lens's back. (They say it over the dialogue box.)
            float in = k(u, LOOKS, TURNS);
            return UndoneLens.over(on(at, away, side, -2.1 + .2 * in, 1.05 - .15 * in, 1.5), at.add(0, 1.42, 0));
        }
        // And from their other side, close, and from under it: their face, the edge of what they are looking at, and the marks in the ground behind them.
        float in = k(u, TURNS, UNTIL);
        return UndoneLens.over(UndoneLens.clear(at.add(0, 1.2, 0), on(at, away, side, -1.4 + .15 * in, -1.75 + .15 * in, 1.0), at).at(), on(at, away, side, -.15, -.1, 1.42));
    }

    /** A place: this far from where they all began, away from the fire and toward the side it is filmed from, and up. */
    private static Vec3 on(Vec3 at, Vec3 away, Vec3 side, double back, double along, double up) { return at.add(away.scale(back)).add(side.scale(along)).add(0, up, 0); }
}
