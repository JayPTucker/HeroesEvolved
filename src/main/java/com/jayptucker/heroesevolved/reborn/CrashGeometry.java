package com.jayptucker.heroesevolved.reborn;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the light of Chapter Two came down (docs/volume-two-chapter-two.md, "The crash site and the reunion"): the shape of it
 * and the places in it, which the digging ({@link CrashSite}), the fight ({@link Listeners}), Claire ({@link ClaireBack}) and the
 * drawing ({@code client/effects/setpiece/CrashArt}) all read.
 *
 * <p>Two numbers place everything: {@code along}, blocks back from the crater's middle the way she came, and {@code across}, blocks
 * to the right of that line for somebody walking up it to the crater. She came in low: through the tops of the trees, touched twice,
 * ploughed the ground up for the rest of the way and stopped.</p>
 */
public final class CrashGeometry {
    private CrashGeometry() {}

    // ---- the ground
    /** How long the furrow is, and how far before it the trees have their tops off. */
    public static final int LENGTH = 62, SHEARED = 34;
    /** The crater she stopped in: how far across from its middle, and how deep. */
    public static final double CRATER = 7.6, DEEP = 3.4;
    /** Where she first touched and where she touched again, each as the far end and the near end of a gouge; from the last on it is one furrow. */
    private static final double[][] TOUCHES = {{62, 55}, {50, 42}, {38, -1}};
    /** Trees are black for this far to both sides, and singed for this far. */
    public static final double BLACK = 6.5, SINGED = 12;
    /** How far from the crater's middle nothing green stands. */
    public static final double BARE = 13;

    /** How deep the ground is dug at a place, in blocks: 0 where it isn't. */
    public static double depth(double along, double across) {
        double off = Math.hypot(along, across), out = off < CRATER ? DEEP * (1 - off * off / (CRATER * CRATER)) : 0;
        double wide = wide(along);
        if (wide > 0 && Math.abs(across) < wide) {
            double k = Mth.clamp(1 - along / LENGTH, 0, 1), in = across / wide;
            out = Math.max(out, (1.1 + 1.6 * k) * (1 - in * in * in * in) * ends(along));
        }
        return out;
    }
    /** Half of how wide it is dug there; 0 between the gouges. */
    public static double wide(double along) {
        for (double[] t : TOUCHES) if (along <= t[0] && along >= t[1]) return (1.7 + 1.6 * Mth.clamp(1 - along / LENGTH, 0, 1)) * Math.sqrt(ends(along));
        return 0;
    }
    /** Each gouge starts shallow and stops shallow; the last runs down into the crater. */
    private static double ends(double along) {
        for (double[] t : TOUCHES) if (along <= t[0] && along >= t[1]) return Math.min(1, .25 + Math.min((t[0] - along) / 3, t[1] < 0 ? 9 : (along - t[1]) / 2.5));
        return 0;
    }
    /** How high what was thrown out is heaped there, in blocks: along both sides of the furrow, and round the crater but where it comes in; highest a
     *  block or so back from the edge, so that whoever is down there can walk out over it. */
    public static double bank(double along, double across) {
        double off = Math.hypot(along, across), wide = wide(along), out = 0;
        boolean in = along > 0 && Math.abs(across) < wide + .6;
        if (off >= CRATER && off < CRATER + 3.6 && !in) out = 2.2 * heap((off - CRATER) / 3.8);
        double by = Math.abs(across) - wide;
        if (wide > 0 && off > CRATER && by >= 0 && by < 2.8) out = Math.max(out, (1.1 + .9 * Mth.clamp(1 - along / LENGTH, 0, 1)) * heap(by / 3));
        return out;
    }
    /** How high a heap is, 0 to 1, from its inner edge (0) to its outer (1). */
    private static double heap(double k) { return k < .36 ? .4 + .6 * k / .36 : 1 - (k - .36) / .64; }
    /** How high over the ground she still was there: the tops of the trees are off above it. */
    public static double over(double along) { return along <= LENGTH ? 0 : 3 + (along - LENGTH) * .36; }

    // ---- the people
    /** The trunk she is behind, and where she comes out to. */
    public static final double[] TREE = {-12.5, 7}, BEHIND = {-14.6, 7.9}, OUT = {-13, 3.6};
    /** Where the seam stands, in the crater. */
    public static final double[] SEAM = {1.6, .4};
    /** Where the ones who are there already stand and listen: up to six of them, along the rim, black against what glows in it. */
    public static final double[][] LISTEN = {{5.6, 7}, {1.4, -8.9}, {-6.9, -5.8}, {8.2, -5.6}, {-.6, 9.2}, {13.5, 6.2}};
    /** Whoever comes from somewhere else for what happens next stands here: on level ground before her, clear of the heaps round the crater. */
    public static final double[][] STAND = {{-11.8, .6}, {-14, .2}, {-16, 1.4}, {-12.6, -1.4}, {-15, -1.6}, {-10.8, -2.4}, {-17.2, -.4}, {-13.4, -3.4}};
    /** Nobody comes nearer than this without those it takes ({@link Team.Quest#CRASH}); they count as there together within this. */
    public static final double KEEP = 34, ROUND = 72;

    /** What still burns, low: burnt stumps and heaps along it. {@code along}, {@code across}, and how big. */
    public static final float[][] EMBERS = {{-5.8F, -8.6F, 1.2F}, {3.5F, 9.4F, 1}, {10, -5.4F, 1.1F}, {16.5F, 5.6F, .9F}, {24, -6.2F, 1.2F}, {31, 5.4F, .8F}, {37.5F, -4.8F, 1},
            {45, 5, .9F}, {53, -4.4F, .8F}, {60, 3.8F, .7F}, {-9.5F, 1.5F, .7F}, {-2, -11, .8F}, {-13.5F, -5.5F, .9F}, {8, 11, .9F}};
    /** Where the smoke comes up, behind the seam; how high it goes, in blocks; and which way it leans. */
    public static final double[] SMOKE = {-4.6, -2.6};
    public static final float TALL = 105;
    public static final Vec3 LEANS = new Vec3(.42, 0, .23);

    /** Where it is: the block of the ground in the middle of the crater, as high as that was before it was one, and the way she was going, in degrees. */
    public record Place(BlockPos crater, float yaw) {
        /** The way she was going, one block long. */
        public Vec3 way() { return Vec3.directionFromRotation(0, yaw); }
        /** Over the middle of the block that is so far along and across, on the ground as it was at the crater. */
        public Vec3 at(double along, double across) {
            Vec3 way = way();
            return Vec3.atBottomCenterOf(crater.above()).add(way.scale(-along)).add(-way.z * across, 0, way.x * across);
        }
        public Vec3 at(double[] spot) { return at(spot[0], spot[1]); }
        /** How far along and across {@code x}, {@code z} is. */
        public double[] of(double x, double z) {
            Vec3 way = way();
            double dx = x - crater.getX() - .5, dz = z - crater.getZ() - .5;
            return new double[] {-(dx * way.x + dz * way.z), -dx * way.z + dz * way.x};
        }
    }
}
