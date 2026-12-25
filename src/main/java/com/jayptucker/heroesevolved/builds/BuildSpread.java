package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everyone's builds hang in space (docs/falling-builds.md), worked out from how big each really is: a castle looks
 * bigger than a hut and hangs further off, and none ever touches another, the sun, Earth, or the line the rift tears along,
 * however many there are and however they turn. If they can't all have the room they should, all of them look a little
 * smaller. Drawn by {@code client/effects/setpiece/BuildArt}, on {@link DriftGeometry}'s stage.
 */
public final class BuildSpread {
    /** One's middle on the stage, how much smaller than life it is drawn there, and how far round its middle it may reach, as an angle in degrees. */
    public record Spot(Vec3 at, float scale, float round) {}

    /** Clear sky between any two of them, and past this much more is no better. In degrees. */
    static final double GAP = 2.2, ROOM = 13;
    /** Nothing is put further off than this: past it, it is drawn smaller in proportion, nearer than the sun. */
    static final double FAR = 900;
    /** Whoever floats there is never nearer than this to one's edge. */
    static final double NEAR = 14;
    /** Half as wide as the sun and Earth look, with their light; and what is kept clear of the way between them, and of the line of the rift. */
    private static final double SUN = 18, EARTH = 5, BETWEEN = 7, RIFT = 6;
    private static final int LOOKS = 3000;
    private static final Vec3[] SKY = sky();

    private BuildSpread() {}

    /** Half as wide as one looks that reaches {@code r} blocks from its middle, before anything is made smaller to fit: more for a bigger one, though never as much more as it is bigger. In degrees. */
    static double looks(double r, boolean first) {
        double a = 6.6 * Math.pow(Math.max(3, r) / 13, .37);
        return first ? Mth.clamp(a * 1.75, 14, 25) : Mth.clamp(a, 4.4, 23);
    }

    /** How far a build of {@code size} may reach from its middle, whichever way it is turned. */
    static double reach(Vec3i size) { return .5 * Math.sqrt((double) size.getX() * size.getX() + (double) size.getY() * size.getY() + (double) size.getZ() * size.getZ()); }

    /** A place for each of {@code sizes} (blocks along each side), the first in front of them as their eyes open. */
    public static List<Spot> spread(List<Vec3i> sizes) {
        for (double k = 1; ; k *= .93) {
            List<Spot> out = placed(sizes, k);
            if (out != null) return out;
        }
    }

    private static List<Spot> placed(List<Vec3i> sizes, double k) {
        List<Spot> out = new ArrayList<>();
        List<Vec3> ways = new ArrayList<>();
        double[] round = new double[sizes.size()];
        for (int i = 0; i < round.length; i++) {
            double r = reach(sizes.get(i));
            round[i] = looks(r, i == 0) * k;
            Vec3 way = i == 0 ? Vec3.directionFromRotation(-3, 53) : null;
            if (way == null) {
                double best = Double.NEGATIVE_INFINITY;
                for (Vec3 d : SKY) {
                    if (!clear(d, round[i])) continue;
                    double gap = ROOM;
                    for (int j = 0; j < i && gap >= GAP; j++) gap = Math.min(gap, apart(d, ways.get(j)) - round[i] - round[j]);
                    if (gap < GAP) continue;
                    double worth = gap - out(d);
                    if (worth > best) { best = worth; way = d; }
                }
                if (way == null) return null;
            }
            ways.add(way);
            double off = Math.max(r / Math.sin(Math.toRadians(round[i])), r + NEAR), scale = Math.min(1, FAR / off);
            out.add(new Spot(way.scale(off * scale), (float) scale, (float) round[i]));
        }
        return out;
    }

    static double apart(Vec3 a, Vec3 b) { return Math.toDegrees(Math.acos(Mth.clamp(a.dot(b), -1, 1))); }

    /** Whether one that reaches {@code round} degrees may hang along {@code d}: clear of the sun, of Earth and the way the wave goes between them, and of the rift. */
    static boolean clear(Vec3 d, double round) {
        return apart(d, DriftGeometry.SUN) >= SUN + round && apart(d, DriftGeometry.EARTH) >= EARTH + round
                && from(d, DriftGeometry.SUN, DriftGeometry.EARTH) >= BETWEEN + round
                && from(d, new Vec3(0, -DriftGeometry.HIGH, DriftGeometry.RIFT.z).normalize(), new Vec3(0, DriftGeometry.HIGH, DriftGeometry.RIFT.z).normalize()) >= RIFT + round;
    }

    /** How far {@code d} is from the way across the sky from {@code a} to {@code b}. */
    private static double from(Vec3 d, Vec3 a, Vec3 b) {
        double least = 180;
        for (int i = 0; i <= 12; i++) least = Math.min(least, apart(d, a.lerp(b, i / 12.0).normalize()));
        return least;
    }

    /** What it costs to hang along {@code d}: nothing where they look before the sun is struck, more the further up, down or behind them it is. */
    private static double out(Vec3 d) {
        double yaw = Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = Math.toDegrees(Math.asin(d.y));
        if (yaw < -100) yaw += 360;
        return .45 * Math.max(0, Math.abs(pitch - 2) - 9) + .3 * Math.max(0, Math.max(32 - yaw, yaw - 190));
    }

    /** Ways spread evenly over all of the sky that is ever well in sight. */
    private static Vec3[] sky() {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < LOOKS; i++) {
            double y = 1 - 2 * (i + .5) / LOOKS, a = i * Math.PI * (3 - Math.sqrt(5)), r = Math.sqrt(1 - y * y);
            if (Math.abs(y) < Math.sin(Math.toRadians(52))) out.add(new Vec3(Math.cos(a) * r, y, Math.sin(a) * r));
        }
        return out.toArray(Vec3[]::new);
    }
}
