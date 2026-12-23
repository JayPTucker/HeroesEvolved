package com.jayptucker.heroesevolved.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything about a plant that follows from its age, in one place, read by the server and the drawing alike: the three
 * ages, how fast it grows, how tall a hedge or a tree is, how short a leash has got, how hard it strikes. A plant's
 * <b>growth</b> is counted in ticks of growing at the plain rate, so one with hold of a foe is ripe in half the time.
 */
public final class GrowthGeometry {
    /** Growth at which a sprout is grown, then ripe, then (Late Harvest) swollen. */
    public static final int GROWN = 60, RIPE = 160, SWOLLEN = 260;
    /** How long it stays ripe before it withers, and how long the withering is drawn. */
    public static final int STAYS = 600, GONE = 30;
    /** How far its planter can go before it withers, and how near its blossom mends. */
    public static final double LEFT = 64, MENDS = 4;

    /** What was planted. {@code counted}: one of the plants a planter can only keep so many of. {@code blossoms}: it comes into flower, and mends. */
    public enum Kind {
        BURR(true, true, 4), TENDRIL(true, true, 9), HEDGE(true, true, 18), TREE(true, true, 26), SNARE(true, true, 7), CACTUS(true, false, 12),
        POPPIES(false, false, 10), TRELLIS(false, false, 16), RUNNER(false, false, 24), LINE(true, false, 12), BOUGH(false, false, 12), HOLLOW(false, false, 40),
        CANE(false, false, 8), REED(false, false, 6), SCARECROW(false, false, 10), FRUIT(false, false, 2), STRIDER(false, true, 40),
        /** Over somebody Shade has pulled under ({@link PushingUpDaisies}); out of whatever Entropy has rotted ({@link ComeUpRoses}). */
        DAISY(false, false, 4), ROSE(false, false, 3);
        public final boolean counted, blossoms;
        /** What it takes to cut a sprout of it down; twice that grown, three times ripe. */
        public final double tough;
        Kind(boolean counted, boolean blossoms, double tough) { this.counted = counted; this.blossoms = blossoms; this.tough = tough; }
    }

    /** What a plant is besides its age, synced: asleep (waiting for a foe), alight, come up bare (no blossom), in the dark, twice as high, arched over, a lift, a leaning trunk, one that swells, a net, wide on a line of march, joined to another, one whose light is late (foes see seed leaves: {@link BeforeYouKnowIt}), one a Heavyweight carries ({@link GrowingOnMe}: {@code off.x} is the {@code HeftEntity} it stands on), and one that is rotting. */
    public static final int ASLEEP = 1, ALIGHT = 2, BARE = 4, DIM = 8, TALL = 16, ROOF = 32, LIFT = 64, LEAN = 128, SWELLS = 256, NET = 512, WALKS = 1024, GRAFTED = 2048, LATE = 4096, CARRIED = 8192, ROTS = 16384;

    /** Something growing, on either side of the wire. */
    public interface Grown {
        Kind kind();
        Vec3 root();
        Vec3 dir();
        double size();
        /** Growth so far. */
        double growth();
        /** Ticks since it was planted. */
        double lived();
        int state();
        int seed();
        List<Vec3> path();
        /** Whether it stands in {@code e}'s way: a foe's, never a friend's. */
        boolean stops(Entity e);
        /** Whom it holds, rides or shelters, or null. */
        Entity on();
        default boolean is(int flag) { return (state() & flag) != 0; }
        default int stage() { return GrowthGeometry.stage(growth()); }
    }

    private GrowthGeometry() {}

    public static int stage(double growth) { return growth >= RIPE ? 2 : growth >= GROWN ? 1 : 0; }
    public static double ease(double x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    public static double back(double x) { x = Mth.clamp(x, 0, 1); double q = x - 1; return 1 + 2.7 * q * q * q + 1.7 * q * q; }

    // ---- Bark

    /** Rings of bark, and plants that can be kept, at a Level. */
    public static int rings(int level) { return level >= 30 ? 10 : level >= 20 ? 8 : level >= 10 ? 6 : 4; }
    public static final int RING_BACK = 160;

    // ---- How fast

    /** What a plant is rooted in: burnt ground is the richest there is. */
    public enum Soil { BURNT(1.5), RICH(1.25), POOR(.75); public final double rate; Soil(double rate) { this.rate = rate; } }
    private static final TagKey<Block> BURNT_GROUND = tag("burnt_ground"), RICH_GROUND = tag("rich_ground");
    private static TagKey<Block> tag(String path) { return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("heroesevolved", path)); }
    public static Soil soil(BlockState s) {
        return s.is(BURNT_GROUND) ? Soil.BURNT : s.is(RICH_GROUND) || s.is(BlockTags.DIRT) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) ? Soil.RICH : Soil.POOR;
    }

    /** The one answer to how fast it grows: its ground, whether it drinks from a foe, is talked to, stands in snow past its middle age, in the flare's last days, or was tended. */
    public static double rate(Soil soil, boolean drinks, boolean tended, boolean snow, boolean flare, int stage) {
        return soil.rate * (drinks ? 2 : 1) * (tended ? 2 : 1) * (snow && stage == 1 ? .5 : 1) * (flare ? 2 : 1);
    }

    // ---- How hard

    /** How hard it strikes when it is picked, as a share of what it does ripe. */
    public static double strikes(double growth) {
        return growth >= RIPE ? 1 : growth >= GROWN ? .5 + .4 * (growth - GROWN) / (RIPE - GROWN) : .15 + .3 * growth / GROWN;
    }
    public static final double BURST = 9, SNAP = 7, VOLLEY = 6.5, CROP = 13, TIMBER = 17, SPRUNG = 6;
    public static final double BURST_RADIUS = 3;

    // ---- Burr

    public static final double THROW = 24, FLIES = 1.9;
    public static int flight(double distance) { return Math.max(2, (int) Math.ceil(distance / FLIES)); }
    /** Where a burr thrown from one place to another is, {@code k} of the way: a flat lob. */
    public static Vec3 flown(Vec3 from, Vec3 to, double k) {
        double d = from.distanceTo(to);
        return from.lerp(to, k).add(0, Math.sin(Math.PI * k) * Math.min(1.6, d * .06), 0);
    }
    /** How big the pod is. */
    public static double pod(double growth) { return .17 + .13 * ease(growth / GROWN) + .2 * ease((growth - GROWN) / (RIPE - GROWN)) + .12 * ease((growth - RIPE) / (SWOLLEN - RIPE)); }
    /** Where something riding a body sits: {@code off} is across to the right, up as a share of its height, and forward, in half widths. */
    public static Vec3 seat(Entity body, Vec3 off, float partial) {
        double yaw = Math.toRadians(body instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : body.getViewYRot(partial)), w = body.getBbWidth() * .5;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x);
        return body.getPosition(partial).add(right.scale(off.x * w)).add(fwd.scale(off.z * w)).add(0, off.y * body.getBbHeight(), 0);
    }

    // ---- Tendril

    public static final double TENDRIL = 16, VINE_SPEED = 1.7, HELD_AT = 1.7;
    /** Ticks a vine takes to reach something this far off. */
    public static int reaches(double distance) { return Math.max(3, (int) Math.ceil(distance / VINE_SPEED)); }
    /** How long the leash is: what it was when it took hold, down to nothing as the vine ripens. */
    public static double leash(double growth, double first) { return HELD_AT * .8 + Math.max(0, first - HELD_AT * .8) * (1 - ease(growth / RIPE)); }
    public static final double HANGS = 3.1;

    // ---- Hedge

    public static final double HEDGE_LONG = 7, HEDGE_THICK = .45, RING_WIDE = 3.4, BOWER_WIDE = 2.3;
    /** Knee high at once, over your head grown, a little more in blossom; twice that for Blackthorn. */
    public static double hedge(double growth, double lived, boolean tall) {
        double up = back(lived / 7);
        return up * (.62 + 1.75 * ease(growth / GROWN) + .35 * ease((growth - GROWN) / (RIPE - GROWN))) * (tall ? 1 + ease(growth / GROWN) : 1);
    }
    /** A thorn's way across: blocks a tick. */
    public static final double THORN = 2.1;
    public static final double HEDGE_WALKS = .05;

    // ---- Tree

    public static final double LIFTS = 12;
    public static final int LIFT_TICKS = 18;
    /** Its height to the crown: a post at first, then a trunk, then a tree. */
    public static double tree(double growth, double lived, double size, boolean lift) {
        if (lift) return LIFTS * ease(lived / LIFT_TICKS);
        return size * back(lived / 9) * (2.2 + 2.6 * ease(growth / GROWN) + 2.8 * ease((growth - GROWN) / (RIPE - GROWN)));
    }
    public static double trunk(double growth, double size) { return (.2 + .3 * ease(growth / GROWN) + .22 * ease((growth - GROWN) / (RIPE - GROWN))) * Math.max(.6, size); }
    /** How far the crown reaches from the trunk: four and a half blocks, ripe. */
    public static double crown(double growth, double size) { return size * (.7 + 1.5 * ease(growth / GROWN) + 2.3 * ease((growth - GROWN) / (RIPE - GROWN))); }
    public static final int CROP_FALLS = 9, TIMBER_FALLS = 16;
    public static final double TIMBER_LONG = 16;
    public static final int HOLLOW_TICKS = 100;
    public static final double HOLLOW = .85, HOLLOW_HIGH = 2.7;

    // ---- Spring

    /** How fast picking (and, held, spring itself) runs out from the feet, in blocks a tick. */
    public static final double SPRING = 32, RUNS = 2.2;
    public static final int SPRING_AGE = 14;
    public static double sprung(int age) { return Math.min(SPRING, 2.5 + age * .8); }

    // ---- Wild

    public static final int WILD = 160, HEARTWOOD = 80, WOODEN = 120, BUDS = 3;
    public static final double WILD_MENDS = 8;

    // ---- Getting around

    public static final double RUNNER_SPEED = .56, RUNNER_WIDE = .9, RUNNER_STEP = .55;
    public static final int RUNNER_STAYS = 600;
    public static double runner(int level) { return level >= 20 ? 48 : 24; }

    // ---- The signatures and Supers

    public static final double YEAR_WIDE = 6;
    /** Four Seasons: when each begins, and when the year is over. */
    public static final int YEAR_PLAN = 20, SPRING_AT = 20, SUMMER_AT = 38, AUTUMN_AT = 62, WINTER_AT = 88, YEAR = 108;
    public static final int WALK_TICKS = 240, WALK_UP = 18;
    public static final int TRAP_SHUTS = 10, TRAP_CHEW = 14, TRAP_SPITS = TRAP_SHUTS + 3 * TRAP_CHEW + 6, TRAP = TRAP_SPITS + 24;
    public static final double TRAP_WIDE = 4.2;
    public static final int OAK_UP = 22, OAK = 240, ORCHARD_UP = 24, ORCHARD = 200;
    public static final double OAK_REACH = 9, ORCHARD_REACH = 24;

    // ---- Paths

    /** The point {@code k} of the way along a path, 0 to 1. */
    public static Vec3 along(List<Vec3> path, double k) {
        if (path.size() == 1) return path.getFirst();
        double at = Mth.clamp(k, 0, 1) * (path.size() - 1);
        int i = Math.min(path.size() - 2, (int) at);
        return path.get(i).lerp(path.get(i + 1), at - i);
    }
    public static double length(List<Vec3> path) {
        double d = 0;
        for (int i = 1; i < path.size(); i++) d += path.get(i).distanceTo(path.get(i - 1));
        return d;
    }
    /** The nearest point of a path, level, to {@code to}. */
    public static Vec3 nearest(List<Vec3> path, Vec3 to) {
        Vec3 best = path.getFirst();
        double least = Double.MAX_VALUE;
        for (int i = 0; i < Math.max(1, path.size() - 1); i++) {
            Vec3 a = path.get(i), b = path.get(Math.min(path.size() - 1, i + 1)), ab = b.subtract(a);
            double l = ab.x * ab.x + ab.z * ab.z, k = l < 1e-6 ? 0 : Mth.clamp(((to.x - a.x) * ab.x + (to.z - a.z) * ab.z) / l, 0, 1);
            Vec3 at = a.add(ab.scale(k));
            double d = Mth.square(at.x - to.x) + Mth.square(at.z - to.z);
            if (d < least) { least = d; best = at; }
        }
        return best;
    }
    public static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    /** The same path with a point at least every {@code step} blocks. */
    public static List<Vec3> fine(List<Vec3> path, double step) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 a = path.get(i), b = path.get(i + 1);
            int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / step));
            for (int j = 0; j < n; j++) out.add(a.lerp(b, j / (double) n));
        }
        out.add(path.getLast());
        return out;
    }
    public static BlockPos below(Vec3 root) { return BlockPos.containing(root.x, root.y - .2, root.z); }
}
