package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.network.RoadPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The path somebody really ran, as the server saw them run it, and the late images standing along it. It is the one thing
 * every Redshift move lays, bends or brings light down; the light is a sweep along these points ({@link Arrival}), and
 * nothing is ever stored on a foe. Clients hold the same points ({@code client/ClientRoads}) and draw the smear, the
 * images and the light from them.
 */
public final class Road {
    /** Where they were, facing where, how far into their stride, how near flat out, and how far along; {@code gap}: they came here without crossing between (a seam, a door). */
    public record Point(Vec3 at, float yaw, float phase, float pace, double s, boolean gap) {}

    /** One of them, late: how far along it stands and how hard it was running. */
    public static final class Image {
        public final double s;
        public final float force;
        /** The mark foes go for ({@link LateLight}), once somebody hunts it. */
        LateLight light;
        /** On fire (Out of the Fire), and struck by a foe since (Dead Stop after a dodge sends it first). */
        boolean burning, struck;
        public boolean burning() { return burning; }
        Image(double s, float force) { this.s = s; this.force = force; }
    }

    /** An image's {@code force} when what is late is a Heavyweight with a weight on their head ({@code heavyweight/WaitForIt}). */
    public static final float LADEN = 1.2F;
    private static int next;

    public final int id = ++next;
    public final ServerPlayer runner;
    public final ServerLevel level;
    public final List<Point> points = new ArrayList<>();
    public final List<Image> images = new ArrayList<>();
    /** When its last footfall was laid. */
    long laidAt;
    private int sent;
    private long wholeAt = -1000;
    private double tail;

    public Road(ServerPlayer runner) { this.runner = runner; level = runner.serverLevel(); laidAt = level.getGameTime(); }

    public boolean empty() { return points.size() < 2; }
    public double length() { return points.isEmpty() ? 0 : points.getLast().s; }
    /** How far along the oldest of it still hanging in the air is. */
    public double tail() { return tail; }
    public Vec3 end() { return points.isEmpty() ? runner.position() : points.getLast().at; }

    /** A step on. {@code phase} is their stride, {@code pace} how near flat out. */
    public void step(Vec3 at, float yaw, float phase, float pace, boolean gap) {
        double s = 0;
        if (!points.isEmpty()) {
            Point was = points.getLast();
            double d = was.at.distanceTo(at);
            if (d < .12 && !gap) return;
            s = was.s + (gap ? .01 : d);
        }
        points.add(new Point(at, yaw, phase, pace, s, gap));
        laidAt = level.getGameTime();
    }

    /** Leaves a late image {@code back} blocks behind the end. */
    public Image leave(double back, float force) {
        Image i = new Image(Math.max(0, length() - back), force);
        images.add(i);
        return i;
    }

    /** Lets go of everything older than {@code s} along. */
    public void trim(double s) {
        tail = Math.max(tail, Math.min(s, length()));
        int drop = 0;
        while (drop + 2 < points.size() && points.get(drop + 1).s <= tail) drop++;
        if (drop > 0) { points.subList(0, drop).clear(); sent = Math.max(0, sent - drop); }
    }

    private int before(double s) {
        int lo = 0, hi = points.size() - 1;
        while (hi - lo > 1) { int m = lo + hi >>> 1; if (points.get(m).s <= s) lo = m; else hi = m; }
        return lo;
    }

    public Vec3 at(double s) {
        if (points.isEmpty()) return runner.position();
        if (points.size() == 1) return points.getFirst().at;
        int i = before(s);
        Point a = points.get(i), b = points.get(i + 1);
        if (b.gap) return s >= b.s ? b.at : a.at;
        return a.at.lerp(b.at, Math.clamp((s - a.s) / Math.max(1e-6, b.s - a.s), 0, 1));
    }

    /** The way they were going there, level or not. */
    public Vec3 way(double s) {
        Vec3 d = at(Math.min(length(), s + .4)).subtract(at(Math.max(tail, s - .4)));
        return d.lengthSqr() < 1e-6 ? Vec3.directionFromRotation(0, points.isEmpty() ? 0 : points.get(before(s)).yaw) : d.normalize();
    }

    /** How far along the road runs nearest to {@code to}, between {@code from} and its end; {@code out[0]} how far off it is. */
    public double near(Vec3 to, double from, double[] out) {
        double best = from, far = Double.MAX_VALUE;
        for (int i = 0; i + 1 < points.size(); i++) {
            Point a = points.get(i), b = points.get(i + 1);
            if (b.s < from || b.gap) continue;
            Vec3 d = b.at.subtract(a.at);
            double k = Math.clamp(to.subtract(a.at).dot(d) / Math.max(1e-9, d.lengthSqr()), 0, 1);
            double off = a.at.add(d.scale(k)).distanceToSqr(to);
            if (off < far) { far = off; best = a.s + (b.s - a.s) * k; }
        }
        if (out != null) out[0] = Math.sqrt(far);
        return Math.max(best, from);
    }

    /** True if the light on the road at {@code s} touches {@code box}. */
    public boolean touches(double s, AABB box) {
        Vec3 at = at(s);
        double dx = Math.max(0, Math.max(box.minX - at.x, at.x - box.maxX)), dz = Math.max(0, Math.max(box.minZ - at.z, at.z - box.maxZ));
        return dx * dx + dz * dz <= RedshiftGeometry.HALF * RedshiftGeometry.HALF && box.maxY > at.y - .4 && box.minY < at.y + 2.1;
    }

    /** How many times the road goes past {@code box} from {@code s} on: twice for a there and back. */
    public int passes(double s, AABB box) {
        int n = 0;
        boolean in = false;
        for (double x = s; x <= length(); x += .5) {
            boolean now = touches(x, box);
            if (now && !in) n++;
            in = now;
        }
        return n;
    }

    public AABB bounds() {
        AABB box = new AABB(end(), end());
        for (Point q : points) box = box.minmax(new AABB(q.at, q.at));
        return box.inflate(2, 2.5, 2);
    }

    /** Crosses itself: the loop's middle and how wide it is, or null ({@code Full Circle}). */
    Loop loop() {
        if (points.size() < 8) return null;
        for (int j = points.size() - 2; j > 6; j--) {
            Point c = points.get(j), d = points.get(j + 1);
            if (length() - c.s > 26) break;
            for (int i = 0; i + 6 < j; i++) {
                Point a = points.get(i), b = points.get(i + 1);
                if (a.s < tail || c.s - b.s < 9 || Math.abs(a.at.y - c.at.y) > 2.5 || !crosses(a.at, b.at, c.at, d.at)) continue;
                Vec3 sum = Vec3.ZERO;
                int n = 0;
                for (int k = i; k <= j; k++, n++) sum = sum.add(points.get(k).at);
                Vec3 middle = sum.scale(1.0 / n);
                double r = 0;
                for (int k = i; k <= j; k++) r += points.get(k).at.subtract(middle).horizontalDistance();
                return new Loop(middle, r / n);
            }
        }
        return null;
    }
    record Loop(Vec3 middle, double radius) {}
    private static boolean crosses(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        double s1 = side(a, b, c), s2 = side(a, b, d), s3 = side(c, d, a), s4 = side(c, d, b);
        return s1 * s2 < 0 && s3 * s4 < 0;
    }
    private static double side(Vec3 a, Vec3 b, Vec3 p) { return (b.x - a.x) * (p.z - a.z) - (b.z - a.z) * (p.x - a.x); }

    // ---- Telling clients

    /** Sends what is new, or all of it now and then for whoever has just come into view. */
    public void sync(int state, int ticks) {
        long now = level.getGameTime();
        boolean whole = now - wholeAt >= 60 || state != RoadPayload.LIVE;
        if (whole) { sent = 0; wholeAt = now; }
        int from = Math.max(0, sent - 1);
        send(new RoadPayload(runner.getId(), id, state, whole, (float) tail, List.copyOf(points.subList(from, points.size())), images.stream().map(RoadPayload.Late::of).toList(), 0, 0, 0, ticks));
        sent = points.size();
    }

    /** The light sets off down it: {@code delay} ticks from now, at {@code v} blocks a tick. */
    public void light(int delay, double v, int kind, int at) {
        send(new RoadPayload(runner.getId(), id, RoadPayload.LIGHT, true, (float) tail, List.copyOf(points), images.stream().map(RoadPayload.Late::of).toList(), delay, (float) v, kind, at));
    }

    public void gone() { send(new RoadPayload(runner.getId(), id, RoadPayload.GONE, true, 0, List.of(), List.of(), 0, 0, 0, 0)); }

    void send(RoadPayload payload) {
        if (runner.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(runner, payload); }
        catch (RuntimeException ignored) { /* a game-test's player has nobody watching */ }
    }

    /** Whoever hunts its images finds nothing there any more. */
    void dark() { for (Image i : images) if (i.light != null) { i.light.discard(); i.light = null; } }
}
