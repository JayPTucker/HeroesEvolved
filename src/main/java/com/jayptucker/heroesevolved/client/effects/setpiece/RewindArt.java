package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.RewindTravelClient;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Somebody on their way back through what they have done: the hours they have already undone stand along the road behind them, each a ring of
 * marks they came through, turned the wrong way round, and a violet seam threads them. From inside your own trip you see them going away
 * ahead of you, the way you came.
 */
final class RewindArt {
    /** How much of the road is shown behind them, in moments, and how many of those to a ring. */
    private static final int TRAIL = 18, EVERY = 3;

    private RewindArt() {}

    static boolean live() { return !RewindTravelClient.trips().isEmpty(); }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        long now = RewindTravelClient.clock();
        for (RewindTravelClient.Trip trip : RewindTravelClient.trips()) {
            if (!trip.here()) continue;
            float index = trip.index(now, c.partial), fade = clamp((trip.count() - 1 - index) / 4F + .25F, 0, 1);
            int first = Math.max(0, (int) index - TRAIL), n = (int) Math.ceil(index) - first + 1;
            if (n < 2) continue;
            Vec3[] road = new Vec3[n];
            float[] wide = new float[n], core = new float[n], lit = new float[n];
            for (int i = 0; i < n; i++) {
                road[i] = trip.at(Math.min(index, first + i)).add(0, .95, 0);
                float u = i / (n - 1F);
                lit[i] = fade * (float) Math.pow(u, .7) * clear(c, road[i], .9F, 3);
                wide[i] = .05F + .1F * u; core[i] = wide[i] * .3F;
            }
            c.ribbon(road, wide, c.soft() ? DUSK : DEEP, lit);
            if (c.glow()) c.ribbon(road, core, ICE, lit);
            // The rings stay where they were set down: every third moment of the road, not of the picture.
            for (int m = first - first % EVERY + EVERY; m < index - 1; m += EVERY) {
                Vec3 at = trip.at(m).add(0, .95, 0), way = norm(trip.at(Math.min(index, m + 1)).subtract(trip.at(Math.max(0, m - 1))), UP);
                float since = index - m, f = fade * (1 - since / (TRAIL + EVERY)) * clear(c, at, 1.2F, 3.5F);
                marks(c, at, way, .62F + .02F * since, .14F, .04F, -since * .025F - m * .08F, false, f);
            }
        }
    }
}
