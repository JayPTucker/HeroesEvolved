package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.RewindTravelClient;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Somebody on their way back through what they have done: the minutes they have already undone lie along the ground behind them, the edge of a
 * clock laid out straight, violet, and fading from the far end. From inside your own trip you see it going away ahead of you, the way you came.
 */
final class RewindArt {
    /** How much of the road is shown behind them, in moments. */
    private static final int TRAIL = 18;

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
            float[] lit = new float[n];
            for (int i = 0; i < n; i++) {
                road[i] = trip.at(Math.min(index, first + i)).add(0, .07, 0);
                lit[i] = fade * (float) Math.pow(i / (n - 1F), .7) * clear(c, road[i], .9F, 3);
            }
            rails(c, road, lit, false, first);
        }
    }
}
