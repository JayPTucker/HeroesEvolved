package com.jayptucker.heroesevolved.forcefield;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A force field's shape and numbers, shared by the server (who gets in, what the beam meets) and {@code FieldArt}, so the wall
 * people see is the wall that stops them. No game classes but vectors: either side may ask.
 *
 * <p>Every field is one shape, a box with its corners rounded off: every place within {@code r} blocks of a core. A generator's
 * core is a point, which makes it a ball; a quest place's is the place itself. It is closed underneath as well as over the top.</p>
 */
public final class FieldGeometry {
    private FieldGeometry() {}

    // ------------------------------------------------------------------
    // A generator's levels
    // ------------------------------------------------------------------

    public static final int LEVELS = 5;
    /** How far out the wall stands, level by level: a higher level may still stand at a lower one's distance. */
    private static final int[] RADIUS = {8, 14, 20, 28, 36};
    /** Forge Energy a tick at each of those distances, whatever the level. */
    private static final int[] UPKEEP = {1_000, 4_000, 10_000, 25_000, 60_000};
    /** How long it is down once it has been broken, in minutes. */
    private static final int[] DOWN = {10, 8, 6, 4, 2};
    /** Field Coils the step up to each level takes. */
    private static final int[] COILS = {0, 1, 2, 4, 8};
    /** The battery: this much, and this much more for each level after the first. The most it takes from one transfer. */
    public static final int BATTERY = 10_000_000, BATTERY_MORE = 10_000_000, RECEIVES = 1_000_000;
    /** From these levels on no monster appears inside it, and its nights are as quiet as a town's. */
    public static final int CLEAR = 2, QUIET = 3;

    public static int level(int level) { return Math.clamp(level, 1, LEVELS); }
    public static int radius(int level) { return RADIUS[level(level) - 1]; }
    /** What it costs a tick to stand at the distance level {@code reach} opened. */
    public static int upkeep(int reach) { return UPKEEP[level(reach) - 1]; }
    /** How many skins it has: one a level. */
    public static int skins(int level) { return level(level); }
    public static int downTicks(int level) { return DOWN[level(level) - 1] * 60 * 20; }
    public static int downMinutes(int level) { return DOWN[level(level) - 1]; }
    /** Coils it takes to get from the level before to {@code level}. */
    public static int coils(int level) { return COILS[level(level) - 1]; }
    public static int battery(int level) { return BATTERY + (level(level) - 1) * BATTERY_MORE; }

    // ------------------------------------------------------------------
    // Its skins, and what the beam does to them
    // ------------------------------------------------------------------

    /** Blocks between one skin and the next one in. */
    public static final double GAP = .4;
    /** Ticks of True Blue that go through one skin (the whole beam lasts 64), and the ticks one takes to grow back. */
    public static final int BURNS = 12, GROWS = 200;
    /** Ticks after the beam leaves it before a skin starts to grow back. */
    public static final int HEALS_AFTER = 30;
    /** Ticks it takes to shut, from its foot to the top. It stops nobody until it has. */
    public static final int SHUTS = 36;
    /** Ticks the tear takes to run over all of it once the last skin goes, and it takes to draw aside for those it opens to. */
    public static final int TEARS = 34, OPENS = 24;
    /** How near the wall a body stands that is stopped by it. */
    public static final double STANDS_OFF = .32;
    /** How far across the hole is that the beam burns in one skin before that skin goes. */
    public static final double HOLE = 2.4;

    /** Skins the quest places' walls have. */
    public static final int SHIP_SKINS = 2, NOONDAY_SKINS = 4;

    // ------------------------------------------------------------------
    // Its shape
    // ------------------------------------------------------------------

    /** Every place within {@code r} of a box {@code half} blocks each way from {@code centre}. */
    public record Shape(Vec3 centre, Vec3 half, double r) {
        public static Shape ball(Vec3 centre, double r) { return new Shape(centre, Vec3.ZERO, r); }
        public static Shape round(AABB place, double r) { return new Shape(place.getCenter(), new Vec3(place.getXsize() / 2, place.getYsize() / 2, place.getZsize() / 2), r); }

        /** How far {@code p} is outside it; under 0 inside, by as much as the way out is long. */
        public double off(Vec3 p) {
            double x = Math.abs(p.x - centre.x) - half.x, y = Math.abs(p.y - centre.y) - half.y, z = Math.abs(p.z - centre.z) - half.z;
            double ox = Math.max(x, 0), oy = Math.max(y, 0), oz = Math.max(z, 0);
            return Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(0, Math.max(x, Math.max(y, z))) - r;
        }
        public boolean holds(Vec3 p) { return off(p) < 0; }
        /** Whether all of {@code box} is inside it: it bulges nowhere inward, so its corners tell. */
        public boolean holds(AABB box) {
            for (int i = 0; i < 8; i++) if (!holds(new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ))) return false;
            return true;
        }

        /** Which way is straight out at {@code p}. */
        public Vec3 out(Vec3 p) {
            double x = p.x - centre.x, y = p.y - centre.y, z = p.z - centre.z;
            double ox = Math.max(Math.abs(x) - half.x, 0), oy = Math.max(Math.abs(y) - half.y, 0), oz = Math.max(Math.abs(z) - half.z, 0);
            Vec3 way = new Vec3(Math.copySign(ox, x), Math.copySign(oy, y), Math.copySign(oz, z));
            if (way.lengthSqr() > 1e-8) return way.normalize();
            // Inside the core: by the nearest side of it (never straight down).
            double dx = half.x - Math.abs(x), dy = y < 0 ? 1e9 : half.y - y, dz = half.z - Math.abs(z);
            return dx <= dy && dx <= dz ? new Vec3(Math.copySign(1, x), 0, 0) : dz <= dy ? new Vec3(0, 0, Math.copySign(1, z)) : new Vec3(0, 1, 0);
        }
        /** The place on it nearest {@code p}, then {@code past} further out. */
        public Vec3 surface(Vec3 p, double past) {
            Vec3 at = p;
            // (A step or two: from inside the core the first only reaches a side of it.)
            for (int i = 0; i < 3; i++) at = at.add(out(at).scale(past - off(at)));
            return at;
        }

        /** How far along {@code way} (a unit long) from {@code from} it is met, from outside or inside; or -1 if not within {@code range}. */
        public double meets(Vec3 from, Vec3 way, double range) {
            double d = 0, side = Math.signum(off(from));
            for (int i = 0; i < 160 && d <= range; i++) {
                double gap = off(from.add(way.scale(d))) * side;
                if (gap < .01) return d;
                d += Math.max(gap, .02);
            }
            return -1;
        }

        /** The box round all of it. */
        public AABB box() { return new AABB(centre.subtract(half).subtract(r, r, r), centre.add(half).add(r, r, r)); }
        /** The furthest any two places on it are apart, about. */
        public double across() { return half.length() * 2 + r * 2; }
        /** Its top. */
        public Vec3 crown() { return centre.add(0, half.y + r, 0); }
        public Shape smaller(double by) { return new Shape(centre, half, Math.max(.5, r - by)); }

        /** Whether it and {@code other} have any place in common. */
        public boolean touches(Shape other) {
            double x = Math.max(0, Math.abs(centre.x - other.centre.x) - half.x - other.half.x), y = Math.max(0, Math.abs(centre.y - other.centre.y) - half.y - other.half.y),
                    z = Math.max(0, Math.abs(centre.z - other.centre.z) - half.z - other.half.z);
            return Math.sqrt(x * x + y * y + z * z) < r + other.r;
        }
        /** The same for a plain box. */
        public boolean touches(AABB box) { return touches(new Shape(box.getCenter(), new Vec3(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2), 0)); }
    }
}
