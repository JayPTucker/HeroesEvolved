package com.jayptucker.heroesevolved.endgame;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The tower crystals and what they do for the Living Seal (December 24, 2026; docs/the-living-seal.md, "The crystals"): how
 * much each one mends it, which two pillars are the linked ones, and the shape of a linked pillar's top. {@link SealSpires}
 * runs them and {@code client/effects/setpiece/SpireArt} draws them, both from here.
 */
public final class SpireGeometry {
    private SpireGeometry() {}

    // ---- Mending ----
    /** What one standing crystal gives back each second, as a share of the Dragon's whole health: an ordinary one, and a linked one. All ten together give a hundredth. */
    public static final float MENDS = .000625F, LINKED_MENDS = .0025F;

    // ---- The two linked pillars ----
    /** How far the flat top reaches from the pillar's middle, and the dome over it (the purpur ring in the floor is its foot). */
    public static final double CROWN = 9.4, DOME = 7.5;
    /** How far a hand reaches the crystal from: whoever breaks it has to be up there with it. */
    public static final double HAND = 6;
    /** Ticks both linked crystals have to break within, or the first forms again: ten seconds, and longer for someone alone, who has to cross the island between them. */
    public static final int TOGETHER = 200, TOGETHER_ALONE = 800;
    public static int together(int fighters) { return fighters <= 1 ? TOGETHER_ALONE : TOGETHER; }

    // ---- Its guards ----
    /** How many Sealbound stand on each linked pillar. */
    public static int guards(int fighters) { return fighters <= 1 ? 1 : fighters <= 3 ? 2 : fighters <= 5 ? 3 : 4; }
    public static final float GUARD_HEALTH = 60, GUARD_DAMAGE = 7;
    /** The most and the least of a Sealbound's health one full blow takes, whatever swings it: five blows at the fewest, a dozen at the most. */
    public static final float GUARD_MOST = .2F, GUARD_LEAST = 1 / 12F;
    /** Where they stand while nobody is up there: this far from the crystal, facing out. And how long the top has to be empty before they are whole again. */
    public static final double POST = 4.6;
    public static final int GUARDS_REST = 200;

    // ---- The way up ----
    /** The updraft at a linked pillar's foot: how far out it stands, toward the middle of the island, and how wide it is. */
    public static final double LIFT_OUT = 12, LIFT_RADIUS = 2.4;
    /** How far it keeps from an altar and from the altar's own updraft. */
    static final double LIFT_CLEAR = 9;

    // ---- What the Dragon does about it ----
    /** Ticks it puts up with somebody on a pillar while nobody below hits it, how long one hit holds its eye, and how long after one swoop the next may come. */
    public static final int NOTICES = 100, HOLDS = 40, SWOOP_EVERY = 160;
    /** The swoop: its run in and out, how high it passes over the floor, and the lane it sweeps. */
    public static final double SWOOP_RUN = 34, SWOOP_RISE = 13, SWOOP_EXIT = 12, SWOOP_LOW = 2.8;
    public static final float SWOOP_RADIUS = 3.4F;
    public static final int SWOOP_APPROACH = 14, SWOOP_PULLOUT = 18;

    /**
     * The two linked pillars: across the island from each other, so nobody is at both, clear of the altars and their
     * updrafts, and the lowest such two there are. The same two every time in one world.
     */
    public static List<SpikeFeature.EndSpike> pair(ServerLevel level) {
        List<SpikeFeature.EndSpike> all = SpikeFeature.getSpikesForLevel(level);
        SpikeFeature.EndSpike one = null, two = null;
        int lowest = Integer.MAX_VALUE;
        for (int i = 0; i < all.size() / 2; i++) {
            SpikeFeature.EndSpike a = all.get(i), b = all.get(i + all.size() / 2);
            int high = Math.max(a.getHeight(), b.getHeight());
            if (high >= lowest || crowded(a) || crowded(b)) continue;
            lowest = high; one = a; two = b;
        }
        return one == null ? List.of() : List.of(one, two);
    }
    private static boolean crowded(SpikeFeature.EndSpike spike) {
        for (Vec3 altar : EndGeometry.ALTAR_OFFSETS)
            if (Math.hypot(spike.getCenterX() - altar.x, spike.getCenterZ() - altar.z) < CROWN + 5) return true;
        return false;
    }
    /** The middle of a pillar's flat top, on its floor. */
    public static Vec3 top(SpikeFeature.EndSpike spike) { return new Vec3(spike.getCenterX() + .5, spike.getHeight(), spike.getCenterZ() + .5); }
    /** The middle of the dome over {@code top}: the crystal's own foot. */
    public static Vec3 heart(Vec3 top) { return top.add(0, 1, 0); }
    /** Whether {@code at} is under the dome over {@code top}: only what is above the floor. */
    public static boolean domed(Vec3 top, Vec3 at) { return at.y > top.y - .6 && at.distanceToSqr(heart(top)) <= DOME * DOME; }
    /** Whether {@code at} is over the flat top, or just off its edge. */
    public static boolean over(Vec3 top, Vec3 at, double more) { return Math.abs(at.x - top.x) < CROWN + more && Math.abs(at.z - top.z) < CROWN + more && flat(top, at) < CROWN + more; }
    static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    /** Where a lane through {@code at} along {@code way} meets the rim of a round top {@code radius} wide: the ends of the swoop's mark. */
    public static Vec3[] chord(Vec3 top, double radius, Vec3 at, Vec3 way) {
        Vec3 to = at.subtract(top).multiply(1, 0, 1);
        double along = to.dot(way), off = to.lengthSqr() - along * along, half = Math.sqrt(Math.max(1, radius * radius - off));
        return new Vec3[]{at.add(way.scale(-along - half)), at.add(way.scale(-along + half))};
    }
    /**
     * Which way out from a pillar's middle its updraft stands: toward the middle of the island, or as little to one side of
     * that as keeps it out of the altars' own, which carry whoever crouches in them straight up beside a knot.
     */
    static Vec3 liftWay(Vec3 top) {
        double in = Math.atan2(.5 - top.z, .5 - top.x);
        for (int turn = 0; turn <= 90; turn += 15) for (int side = 1; side >= -1; side -= 2) {
            double angle = in + Math.toRadians(turn * side);
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle)), foot = top.add(way.scale(LIFT_OUT));
            boolean clear = true;
            for (Vec3 altar : EndGeometry.ALTAR_OFFSETS)
                if (flat(foot, altar.add(.5, 0, .5)) < LIFT_CLEAR || flat(foot, altar.add(6.5, 0, .5)) < LIFT_CLEAR) clear = false;
            if (clear) return way;
        }
        return new Vec3(Math.cos(in), 0, Math.sin(in));
    }
    /** What a linked pillar has left: no crystal in reach of the fight yet, its dome up, its crystal open to a hand, broken for now, broken for good. */
    public static final int NONE = 0, DOMED = 1, OPEN = 2, BROKEN = 3, GONE = 4;
}
