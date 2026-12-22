package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Past red: the overcharge. Their light has stretched until no eye can see it, so nobody sees them, and their road has no
 * end. It is over when they stop, and then they are Left Behind: in the dark until the first of it reaches them, wherever
 * on the road that is, so going back to meet it is quicker and wastes the rest.
 */
final class PastRed {
    private PastRed() {}

    static void begin(ServerPlayer p) {
        pose(p, ArmPose.RS_PAST_RED, 16);
        show(p, Piece.RS_PAST_RED, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(Run.way(p)), 1.6, p);
        sound(p, p.position(), RedshiftSounds.PAST_RED, 1.4F, 1);
        shake(p, p.position(), 18, .35F, 10);
        Run.quicken(p, 1);
        say(p, "redshift.heroesevolved.past_red");
        LateLight.turn(p);
    }

    static void tick(ServerPlayer p, int over) {
        Run.Runner r = Run.of(p);
        long age = Reserve.now(p) - IMAGES.pool(p).surgeAt;
        // Every second past the safe time is a second longer in the dark: say so as each passes.
        if (over > 0 && over % 20 == 1) { say(p, "redshift.heroesevolved.too_far"); sound(p, p.position(), RedshiftSounds.LATE, .5F, .6F); }
        if (age > 24 && (r.quiet > 6 || r.still > 5) || over > LEFT_MOST - LEFT) IMAGES.endSurge(p);
    }

    /** They stopped, {@code left} ticks from their light. */
    static void over(ServerPlayer p, int left) {
        Run.halt(p);
        pose(p, ArmPose.RS_STOP, 16);
        sound(p, p.position(), RedshiftSounds.STOP, 1.2F, .7F);
        Road road = Run.road(p);
        if (road == null || road.images.isEmpty()) { IMAGES.pool(p).spentUntil = -1000; return; }
        road = Run.take(p);
        double length = road.length();
        if (left <= 0) {
            // Nothing Faster: it is already there, and all of it lands.
            Arrival.start(p, road, Arrival.Kind.LEFT, 1.25, 2, Math.max(LIGHT * 3, length / 12), null);
            return;
        }
        say(p, "redshift.heroesevolved.left_behind");
        int delay = 12;
        // The nearest of it gets home as the dark is due to end, and the rest right behind it in one long roar.
        double first = Math.max(1, length - road.images.getLast().s);
        double v = Math.max(1.1, Math.max(first / Math.max(4, left - delay - 1.2), length / 70));
        if (first / v < left - delay - 4) delay = Math.max(4, (int) (left - first / v - 2));
        Arrival.start(p, road, Arrival.Kind.LEFT, 1.25, delay, v, null).onMet(() -> { IMAGES.pool(p).spentUntil = Reserve.now(p); IMAGES.sync(p, true); say(p, "redshift.heroesevolved.found"); });
    }
}
