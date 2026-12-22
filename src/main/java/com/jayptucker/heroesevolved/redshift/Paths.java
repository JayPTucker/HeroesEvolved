package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The line a pass runs: planned whole before the first step, so it follows the ground, climbs what a runner climbs and
 * ends at the first thing they couldn't run through, and so the road it lays is as smooth as the path and not as coarse
 * as a tick.
 */
public final class Paths {
    /** The furthest a path steps down before it runs on through the air. */
    private static final double DROP = 2.75;

    private Paths() {}

    public static final class Path {
        public final List<Vec3> points = new ArrayList<>();
        private final List<Double> along = new ArrayList<>();
        /** It met something and ends there. */
        public boolean blocked;
        /** Where the legs asked for end, as far along the path as they are (one shorter if it was blocked first). */
        public final List<Double> legs = new ArrayList<>();

        void add(Vec3 at) {
            along.add(points.isEmpty() ? 0 : along.getLast() + points.getLast().distanceTo(at));
            points.add(at);
        }
        public double length() { return along.isEmpty() ? 0 : along.getLast(); }
        private int before(double s) {
            int lo = 0, hi = points.size() - 1;
            while (hi - lo > 1) { int m = lo + hi >>> 1; if (along.get(m) <= s) lo = m; else hi = m; }
            return lo;
        }
        public Vec3 at(double s) {
            if (points.size() < 2) return points.getFirst();
            int i = before(s);
            double a = along.get(i), b = along.get(i + 1);
            return points.get(i).lerp(points.get(i + 1), Math.clamp((s - a) / Math.max(1e-6, b - a), 0, 1));
        }
        public Vec3 way(double s) {
            Vec3 d = at(Math.min(length(), s + .5)).subtract(at(Math.max(0, s - .5)));
            return d.lengthSqr() < 1e-8 ? Vec3.ZERO : d.normalize();
        }
        /** How far along it comes nearest to {@code to}. */
        public double nearest(Vec3 to) {
            double best = 0, far = Double.MAX_VALUE;
            for (int i = 0; i < points.size(); i++) { double d = points.get(i).distanceToSqr(to); if (d < far) { far = d; best = along.get(i); } }
            return best;
        }
    }

    /** From where {@code p} stands through {@code via} in turn, along the ground ({@code air}: exactly as given). */
    public static Path walk(ServerPlayer p, List<Vec3> via, boolean air, double step) { return walk(p, p.position(), via, air, step); }

    public static Path walk(ServerPlayer p, Vec3 start, List<Vec3> via, boolean air, double step) {
        Path path = new Path();
        path.add(start);
        Vec3 at = start, from = start;
        for (Vec3 to : via) {
            Vec3 leg = to.subtract(from);
            int n = Math.max(1, (int) Math.ceil((air ? leg.length() : leg.horizontalDistance()) / step));
            for (int i = 1; i <= n; i++) {
                Vec3 want = from.add(leg.scale(i / (double) n)), next = air ? SpeedService.safe(p, want) ? want : null : onto(p, new Vec3(want.x, at.y, want.z));
                if (next == null) { path.blocked = true; return path; }
                path.add(next);
                at = next;
            }
            path.legs.add(path.length());
            from = air ? to : new Vec3(to.x, at.y, to.z);
        }
        return path;
    }

    /** The ground a runner's next step finds at {@code want}: up a block, or down to {@link #DROP}; null if it is a wall. */
    static Vec3 onto(ServerPlayer p, Vec3 want) {
        Vec3 at = null;
        for (double up = 0; up <= 1.05; up += .35) if (SpeedService.safe(p, want.add(0, up, 0))) { at = want.add(0, up, 0); break; }
        if (at == null) return null;
        Vec3 down = at;
        for (double d = .125; d <= DROP; d += .125) {
            Vec3 lower = at.add(0, -d, 0);
            if (!SpeedService.safe(p, lower)) return down;
            down = lower;
        }
        return at;
    }

    /** Round {@code centre} at {@code radius}, from the side {@code from} is on, for {@code turn} radians (its sign is which way). */
    static List<Vec3> arc(Vec3 centre, Vec3 from, double radius, double end, double turn) {
        List<Vec3> out = new ArrayList<>();
        double a = Math.atan2(from.z - centre.z, from.x - centre.x);
        int n = Math.max(4, (int) Math.ceil(Math.abs(turn) * Math.max(radius, end) / .55));
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n;
            out.add(RedshiftGeometry.round(centre, radius + (end - radius) * k, a + turn * k));
        }
        return out;
    }
}
