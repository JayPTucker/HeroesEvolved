package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.redshift.Reactions;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Before You Know It (with a Redshift, {@code redshift/Run} and {@code redshift/Arrival}): the light off whatever a friend
 * has just planted, where a Redshift runs by it, runs as late as the runner does. Foes go on seeing two seed leaves while
 * it grows up for real, solid and thorned, and see all of it at once when the light has come by.
 *
 * <p>It is only ever about how old a plant <em>looks</em> to one viewer ({@code PlantPayload.seen}); how old it is, and
 * what it stops, everyone is told as it is, so a body and the server never disagree about a hedge.
 *
 * <p>As enemies it is the runner who is behind: a foe's plants along their own road look as old as when they last ran by.
 */
public final class BeforeYouKnowIt {
    /** How near the road has to go by it, and the longest it can be late, in ticks. */
    public static final double NEAR = 3;
    public static final int LONGEST = 200;
    private static final Set<Kind> ROOTED = EnumSet.of(Kind.HEDGE, Kind.TREE, Kind.SNARE, Kind.CACTUS, Kind.BURR, Kind.CANE);

    /** The light of it that is still on {@code road}, {@code s} along, and how old it was when it set out. */
    static final class Late {
        final Road road; double s, growth; long since; boolean told;
        Late(Road road, double s, double growth, long since) { this.road = road; this.s = s; this.growth = growth; this.since = since; }
        boolean over(long now) { return now - since > LONGEST || now - since > 10 && road.images.isEmpty(); }
    }

    private BeforeYouKnowIt() {}

    private static boolean rooted(Plant g) { return ROOTED.contains(g.kind) && g.on == null && !g.isGone(); }

    /** {@code runner} has just run by {@code at}, on {@code road}. */
    public static void ran(ServerPlayer runner, Road road, Vec3 at) {
        if (!Garden.any()) return;
        long now = road.level.getGameTime();
        for (Plant g : Garden.near(road.level, at, NEAR)) {
            if (!rooted(g)) continue;
            if (g.p == runner || Garden.friend(g.p, runner)) {
                if (g.late != null || g.stage() > 0) continue;
                g.late = new Late(road, road.length(), 0, now);
                g.set(GrowthGeometry.LATE, true);
                g.tell();
                if (g.p != runner) { Together.found(runner, NewPowers.REDSHIFT, "before_you_know_it"); Together.found(g.p, NewPowers.OVERGROWTH, "before_you_know_it"); }
            } else if (Garden.foe(g.p, runner)) {
                Late old = g.behind.get(runner);
                if (old == null || old.road != road) g.behind.put(runner, old = new Late(road, road.length(), g.growth, now));
                old.s = road.length(); old.growth = g.growth; old.since = now;
                if (old.told) { old.told = false; Plant.send(runner, g.payload(runner)); }
            }
        }
    }
    /** Planted across a foe's road behind them: they went by before there was anything there. */
    static void planted(Plant g) {
        if (!rooted(g)) return;
        for (Road road : Reactions.roads(g.level)) {
            if (!Garden.foe(g.p, road.runner)) continue;
            double[] off = new double[1];
            double s = road.near(g.heart(), road.tail(), off);
            if (off[0] <= NEAR && s < road.length() - 6) g.behind.put(road.runner, new Late(road, s, 0, g.level.getGameTime()));
        }
    }

    /** How old {@code g} looks to {@code viewer}, or -1 for as old as it is. */
    static double seen(Plant g, ServerPlayer viewer) {
        if (g.late != null && viewer != g.p && Garden.foe(g.p, viewer)) return 0;
        Late behind = g.behind.isEmpty() ? null : g.behind.get(viewer);
        // While they are still going by it they see it as it is.
        return behind == null || g.level.getGameTime() - behind.since < 4 && behind.growth > 0 ? -1 : behind.growth;
    }

    /** Asked by every plant with any of its light still out, each tick. */
    static void tick(Plant g) {
        long now = g.level.getGameTime();
        if (g.late != null && g.late.over(now)) shows(g);
        for (Map.Entry<ServerPlayer, Late> e : List.copyOf(g.behind.entrySet())) {
            Late b = e.getValue();
            if (b.over(now)) { g.behind.remove(e.getKey()); if (g.seen.contains(e.getKey())) Plant.send(e.getKey(), g.payload(e.getKey())); }
            else if (!b.told && now - b.since >= 4) { b.told = true; if (g.seen.contains(e.getKey())) Plant.send(e.getKey(), g.payload(e.getKey())); }
        }
    }

    /** Light on its way down {@code road}: between these two ticks each image has gone from {@code was} to {@code now} blocks from where it stood. */
    public static void light(Road road, List<Road.Image> flying, double was, double now) {
        if (!Garden.any()) return;
        for (Plant g : Garden.all()) {
            if (g.late != null && g.late.road == road && passed(g.late.s, flying, was, now)) shows(g);
            for (Map.Entry<ServerPlayer, Late> e : g.behind.entrySet()) if (e.getValue().road == road && passed(e.getValue().s, flying, was, now)) e.getValue().since = -1000;
        }
    }
    private static boolean passed(double s, List<Road.Image> flying, double was, double now) {
        for (Road.Image i : flying) if (i.s + was <= s + .5 && i.s + now >= s) return true;
        return false;
    }

    /** All of it at once. */
    private static void shows(Plant g) {
        g.late = null;
        g.set(GrowthGeometry.LATE, false);
        if (g.isGone()) return;
        Vec3 a = g.path.isEmpty() ? g.root : g.path.getFirst(), b = g.path.isEmpty() ? g.root : g.path.getLast();
        OvergrowthService.show(g.p, Piece.TG_KNEW, a, b, 1 + g.stage(), null, g.stage());
        OvergrowthService.sound(g.p, g.heart(), SoundEvents.AZALEA_LEAVES_PLACE, 1, .8F);
        if (g.stage() > 0) OvergrowthService.sound(g.p, g.heart(), SoundEvents.AMETHYST_BLOCK_CHIME, .7F, 1.3F);
    }
}
