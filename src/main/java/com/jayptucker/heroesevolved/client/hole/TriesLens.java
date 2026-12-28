package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.client.effects.TempestCamera.Shot;
import com.jayptucker.heroesevolved.client.effects.setpiece.TriesMarks;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.ease;
import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.look;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;

/**
 * The lens for every other time they tried ({@link TriesFilm}), on {@link UndoneLens}'s behalf from when they first go back until
 * they go for the last time. It is set down beside them and left there while they come and go, so that nothing in the picture
 * changes but them; then it is down on the ground with one of them, at one mark, and up in their face; between two, on one and then low
 * before the other; in among them while they talk; round whoever is at their own head, nearer and less level all the time, and back off
 * them once there is nobody else; and beside a hand held out to them. It goes up and back until all of them are in it; and once there is
 * only one, it is right before them, with the sword between; and then low, on the other side of them, with the fire in the picture.
 */
public final class TriesLens {
    private TriesLens() {}

    /** This much of a cut's own time is still the shot before it (they have only just gone). */
    static final float FROM = FIRST + 2, UNTIL = UndoneGeometry.LEAVES + 2;

    /** How far in it is, as {@link UndoneLens#fov}: 1 for the player's own. */
    public static double zoom(float u) {
        if (u >= TALLY && u < TIRED) return .86;
        if (u >= TIRED && u < IDEA) return Mth.lerp(k(u, TIRED, IDEA), .84, .76);
        if (u >= STALE && u < TALK) return Mth.lerp(k(u, STALE, TALK), .88, .8);
        if (u >= BREAKS && u < ALL) return Mth.lerp(k(u, BREAKS, ALL), .9, .8);
        // (In at each blow, and a little back.)
        if (u >= THINK && u < BREAKS) return 1 - .1 * k(u, THINK, HITS) * (1 - k(u, CLEARS, CLEARS + 24)) - .1 * jolt(u - HITS - 2, 12) - .2 * jolt(u - HITS_AGAIN - 2, 16);
        if (u >= ALL && u < LOOKS) return Mth.lerp(k(u, ALL, ALONE), 1, .86);
        return u >= LOOKS && u < TURNS ? Mth.lerp(k(u, LOOKS, TURNS), .86, .78) : 1;
    }

    private static float k(float u, float from, float to) { return ease((u - from) / (to - from)); }
    private static float jolt(float since, float lasts) { return since < 0 || since > lasts ? 0 : (1 - since / lasts) * (1 - since / lasts); }

    /** How far off level it is, in degrees: a little and a little more as they beat at their own head for it; and level, with nobody there. */
    public static float roll(float u) {
        float in = k(u, THINK + 8, HITS_AGAIN) * (1 - k(u, CLEARS - 1, CLEARS + 5));
        return in * (5.5F * Mth.sin((u - THINK) * .085F) + 2.4F * Mth.sin((u - THINK) * .21F)) + 5 * jolt(u - HITS_AGAIN - 2, 12);
    }

    public static Shot shot(TriesFilm.Place p, float u) {
        Vec3 at = p.at(), away = p.away(), side = p.side();
        if (u < TALLY) {
            // On three legs beside them, and left there: in by a hand's breadth over all of it.
            float in = (u - FROM) / (TALLY - FROM);
            return UndoneLens.clear(at.add(0, 1.2, 0), on(at, away, side, 1.95, 4.35 - .3 * in, 1.6), on(at, away, side, .15, -1.1, 1.0));
        }
        if (u < IDEA) {
            TriesFilm.Held held = TriesFilm.held(p, u);
            Vec3[] ends = TriesMarks.counted(p);
            if (held != null && ends != null) {
                Vec3 mark = ends[0].lerp(ends[1], .5);
                if (u < TIRED) {
                    // On the ground, with the point of the sword; and then up it.
                    float in = k(u, TALLY, SCORED), up = k(u, SCORED, TIRED);
                    return look(on(mark, away, side, .6 - .06 * in, .42 - .04 * in, .27 + .12 * up), on(mark, away, side, -.04 - .4 * up, .02 * (1 - up), .08 + .55 * up));
                }
                // To their face over their own two hands.
                float in = k(u, TIRED, IDEA);
                return UndoneLens.over(on(mark, away, side, .92 - .06 * in, .74 - .04 * in, .92), on(mark, away, side, -.7, 0, 1.31 - .08 * in));
            }
        }
        // The one with an idea, and nobody else; and then who it is they are telling it to, from the ground before them, who goes on with their marks.
        if (u < STALE) return UndoneLens.over(on(at, away, side, 1.15 - .25 * k(u, IDEA, STALE), .12, 1.42), on(at, away, side, -.7, -.3, 1.5));
        if (u < TALK) return UndoneLens.over(on(at, away, side, 2.7 - .2 * k(u, STALE, TALK), .4, .5), on(at, away, side, .6, .5, 1.22));
        // Three times they talked about it: from behind one, from behind the other, and from outside all of them.
        if (u < TALK_TWO) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 2.5 - .15 * k(u, TALK, TALK_TWO), 1.45, 1.6), on(at, away, side, -.25, -.2, 1.22));
        if (u < TALK_MORE) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 2.2 - .15 * k(u, TALK_TWO, TALK_MORE), -1.75, 1.45), on(at, away, side, -.25, .25, 1.2));
        if (u < THINK) return UndoneLens.clear(at.add(0, 1.4, 0), on(at, away, side, 4.3 - .3 * k(u, TALK_MORE, THINK), .55, 1.95), on(at, away, side, -.4, 0, 1.0));
        if (u < BREAKS) {
            // Round them, in somebody's hands, nearer and nearer; and back off them, with nobody there.
            float in = k(u, THINK, HITS_AGAIN), out = k(u, CLEARS + 4, BREAKS), shakes = in * (1 - k(u, CLEARS, CLEARS + 8));
            double angle = Math.toRadians(34 - 62 * in + 10 * out), far = 3.1 - 1.15 * in + 1.9 * out;
            Vec3 them = on(at, away, side, -.2, u < HITS ? .35 * Math.sin((u - THINK) * .1) * (1 - in) : 0, 1.42 - .1 * in - .1 * out);
            Vec3 from = on(at, away, side, -.2 + Math.cos(angle) * far, Math.sin(angle) * far, 1.5 - .1 * in + .35 * out)
                    .add(0, .035 * shakes * Mth.sin(u * .9F), 0).add(side.scale(.04 * shakes * Mth.sin(u * .71F + 1)));
            return UndoneLens.over(from, them);
        }
        if (u < ALL) {
            // From beside the two of them: one down, one up, and what there is between.
            float in = k(u, BREAKS, OFFERS + 14), near = k(u, OFFERS, ALL);
            return UndoneLens.over(UndoneLens.clear(at.add(0, 1, 0), on(at, away, side, 1.15 - .8 * in, 2.5 + .1 * in - .25 * near, .8 + .25 * in), at).at(), on(at, away, side, -.35 + .45 * in - .1 * near, 0, 1.22 + .2 * in - .05 * near));
        }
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
