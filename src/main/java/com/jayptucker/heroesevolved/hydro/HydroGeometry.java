package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Hydrokinesis's shared numbers and shapes. The server moves water by these and {@code HydroArt} draws it by the same
 * ones, so a wave hits where it is seen and a whip cracks where it is drawn.
 */
public final class HydroGeometry {
    private HydroGeometry() {}

    // ------------------------------------------------------------------
    // The one body of water (Waters)
    // ------------------------------------------------------------------

    /** How big it is: a dog, a cow or a small whale. What that does to a blow, to how wide it is, and to how much it carries. */
    public static final int DOG = 0, COW = 1, WHALE = 2;
    private static final float[] FORCE = {.67F, 1, 1}, WIDE = {.72F, 1, 1.5F};
    private static final int[] CARRIES = {2, 4, 8};
    public static float force(int size) { return FORCE[Mth.clamp(size, 0, 2)]; }
    public static float wide(int size) { return WIDE[Mth.clamp(size, 0, 2)]; }
    public static int carries(int size) { return CARRIES[Mth.clamp(size, 0, 2)]; }
    /** How far it can be from its owner before it gets up and follows, and how near it must be to a foe to strike for them. */
    public static final double LEASH = 32, STRIKES_FOR = 5;
    /** Called: the wet line shows for this long, then it runs along it this fast; a swell is slower and wider. */
    public static final int WARNING = 10;
    public static final double RUN = 1.45, SWELL = .5, RUN_WIDTH = 1.15, SWELL_WIDTH = 2.3;
    /** Lying down it is a pool this wide; a foe's foot in it sends them over, once. */
    public static final double POOL = 1.5;
    /** Dried a size for this long by fire; brought back to its size by a bottle or a bucket for this long; held by ice. */
    public static final int DRIED = 200, BOTTLED = 600, POURED = 2400, FROZEN = 60, HOLD_THAT = 400;
    /** In the Nether it boils this long after it leaves you, and this long passes before there is any more. */
    public static final int BOILS = 100, BOILED = 200;
    /** The way it went stays wet this long (Slipstream). */
    public static final int WET = 120;
    /** Low Tide: no water at all for this long, and a tick more for each past the safe time; then a dog for this long. */
    public static final int LOW_TIDE = 80, DRIPS = 100;
    public static final double TIDE_REACH = 16;
    /** A wave that stands stands this long, and with Breakwater. */
    public static final int WALL = 160, BREAKWATER = 400;

    /** Where the front of water called home is along its road, {@code age} ticks after the call. */
    public static double front(float age, boolean swell) { return Math.max(0, age - WARNING) * (swell ? SWELL : RUN); }

    /** Scale added to a piece whose water is a dog: drawn thinner and paler. */
    public static final float THIN = 32;

    /**
     * The way over the ground from one place to another, a block at a time: round corners, up steps of two, down drops of eight
     * and under shut doors, never through a wall. Straight if it can be. Null if there is no way within {@code most} blocks.
     */
    public static @org.jetbrains.annotations.Nullable java.util.List<Vec3> road(BlockGetter level, Vec3 from, Vec3 to, int most) {
        BlockPos a = BlockPos.containing(from.x, from.y + .1, from.z), b = BlockPos.containing(to.x, to.y + .1, to.z);
        java.util.List<Vec3> straight = straight(level, from, to);
        if (straight != null) return straight;
        record Step(BlockPos at, double cost, double guess) {}
        java.util.PriorityQueue<Step> open = new java.util.PriorityQueue<>(java.util.Comparator.comparingDouble(Step::guess));
        java.util.Map<BlockPos, BlockPos> came = new java.util.HashMap<>();
        java.util.Map<BlockPos, Double> cost = new java.util.HashMap<>();
        open.add(new Step(a, 0, 0)); cost.put(a, 0.0);
        BlockPos end = null;
        for (int tries = 0; !open.isEmpty() && tries < 2600; tries++) {
            Step s = open.poll();
            if (s.cost > cost.getOrDefault(s.at, 1e9) + 1e-6) continue;
            if (Math.abs(s.at.getX() - b.getX()) <= 1 && Math.abs(s.at.getZ() - b.getZ()) <= 1 && Math.abs(s.at.getY() - b.getY()) <= 3) { end = s.at; break; }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0 || dx != 0 && dz != 0 && (!wide(level, s.at.offset(dx, 0, 0)) || !wide(level, s.at.offset(0, 0, dz)))) continue;
                BlockPos next = step(level, s.at, dx, dz);
                if (next == null) continue;
                double c = s.cost + (dx != 0 && dz != 0 ? 1.41 : 1) + Math.abs(next.getY() - s.at.getY()) * .3;
                if (c > most || c >= cost.getOrDefault(next, 1e9)) continue;
                cost.put(next, c); came.put(next, s.at);
                open.add(new Step(next, c, c + Math.hypot(next.getX() - b.getX(), next.getZ() - b.getZ())));
            }
        }
        if (end == null) return null;
        java.util.LinkedList<Vec3> out = new java.util.LinkedList<>();
        out.add(to);
        for (BlockPos p = end; p != null && !p.equals(a); p = came.get(p)) out.addFirst(Vec3.atBottomCenterOf(p));
        out.addFirst(from);
        return new java.util.ArrayList<>(out);
    }

    private static @org.jetbrains.annotations.Nullable java.util.List<Vec3> straight(BlockGetter level, Vec3 from, Vec3 to) {
        double length = to.subtract(from).horizontalDistance();
        int n = Math.max(1, (int) Math.ceil(length));
        java.util.List<Vec3> out = new java.util.ArrayList<>(n + 1);
        out.add(from);
        BlockPos at = BlockPos.containing(from.x, from.y + .1, from.z);
        for (int i = 1; i <= n; i++) {
            Vec3 on = from.lerp(to, i / (double) n);
            BlockPos flat = BlockPos.containing(on.x, at.getY() + .1, on.z);
            if (flat.getX() != at.getX() || flat.getZ() != at.getZ()) {
                BlockPos next = step(level, at, flat.getX() - at.getX(), flat.getZ() - at.getZ());
                if (next == null) return null;
                at = next;
            }
            out.add(new Vec3(on.x, at.getY(), on.z));
        }
        if (Math.abs(at.getY() - to.y) > 3) return null;
        out.set(out.size() - 1, to);
        return out;
    }

    /** Whether water can be in a block: air, plants, water, and the crack under a door. */
    private static boolean wide(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() || state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock || state.getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) < .3;
    }
    private static @org.jetbrains.annotations.Nullable BlockPos step(BlockGetter level, BlockPos at, int dx, int dz) {
        BlockPos next = at.offset(dx, 0, dz);
        for (int up = 0; up <= 2; up++) if (wide(level, next.above(up)) && wide(level, at.above(up))) {
            BlockPos foot = next.above(up);
            for (int down = 0; down <= 8 + up; down++) {
                if (!wide(level, foot.below()) || !level.getFluidState(foot.below()).isEmpty()) return foot;
                foot = foot.below();
            }
            return null;
        }
        return null;
    }

    /** The place on a line nearest to another. */
    public static Vec3 nearest(Vec3 a, Vec3 b, Vec3 to) {
        Vec3 line = b.subtract(a);
        double length = line.lengthSqr();
        return length < 1e-6 ? a : a.add(line.scale(Mth.clamp(to.subtract(a).dot(line) / length, 0, 1)));
    }

    /** How long a road is, and the place {@code far} along it. */
    public static double length(java.util.List<Vec3> road) {
        double d = 0;
        for (int i = 1; i < road.size(); i++) d += road.get(i).distanceTo(road.get(i - 1));
        return d;
    }
    public static Vec3 along(java.util.List<Vec3> road, double far) {
        for (int i = 1; i < road.size(); i++) {
            double d = road.get(i).distanceTo(road.get(i - 1));
            if (far <= d && d > 1e-6) return road.get(i - 1).lerp(road.get(i), Math.max(0, far / d));
            far -= d;
        }
        return road.getLast();
    }

    /**
     * The ground a wave rolls over the way it is pointed: twice as far downhill, half as far up, and as far as the first wall.
     */
    public static java.util.List<Vec3> slope(BlockGetter level, Vec3 from, Vec3 dir, double reach) {
        java.util.List<Vec3> out = new java.util.ArrayList<>();
        out.add(from);
        double y = from.y, left = reach;
        for (int i = 1; i <= 40 && left > 0; i++) {
            Vec3 was = out.getLast();
            BlockPos at = BlockPos.containing(was.x, y + .1, was.z), flat = BlockPos.containing(was.x + dir.x, y + .1, was.z + dir.z);
            BlockPos next = at.getX() == flat.getX() && at.getZ() == flat.getZ() ? at : step(level, at, flat.getX() - at.getX(), flat.getZ() - at.getZ());
            if (next == null) break;
            left -= next.getY() > at.getY() ? 2 : next.getY() < at.getY() ? .5 : 1;
            y = next.getY();
            out.add(new Vec3(was.x + dir.x, y, was.z + dir.z));
        }
        return out;
    }
    /** A wave runs a block and a half every two ticks once it is up. */
    public static final double WAVE_PACE = .8;
    public static double waveFront(float age, double length) { return Mth.clamp((age - WAVE_RISE) * WAVE_PACE, 0, length); }
    /** How tall a held wave has climbed, and how wide one is for its height. */
    public static double climb(float age) { return 1.2 + 3.8 * Mth.clamp(age / 36, 0, 1); }
    public static double waveHalf(double height, int size) { return (1.4 + height * .5) * Math.max(.8, wide(size)); }
    public static int waveLife(double length) { return WAVE_RISE + (int) Math.ceil(length / WAVE_PACE) + WAVE_BREAK; }

    // ------------------------------------------------------------------
    // The kit
    // ------------------------------------------------------------------

    public static final float WHIP_FLIGHT = 4;
    /** A wave rises for WAVE_RISE ticks, rolls for the rest of its piece's length less WAVE_BREAK, then breaks. */
    public static final int WAVE_RISE = 4, WAVE_BREAK = 8;
    /** Octopus Form: how long it can last, its tentacles' reach, where shots are swallowed, and how many arms. */
    public static final int LASH_EVERY = 8;
    public static final double OCTOPUS_CATCH = 3.2, OCTOPUS_BURST = 6;
    public static final double RIDE_SPEED = .8, RIDE_WATER_SPEED = 1.25;
    /** Maelstrom: the whirlpool's wind-up, the waterspout's life, its ring and how far its pull reaches. */
    public static final int SPOUT_WINDUP = 30, SPOUT_TICKS = 160;
    public static final float SPOUT_RING = 6.5F;
    public static final double SPOUT_PULL = 14, SPOUT_REACH = 28;

    // ------------------------------------------------------------------
    // Waterbending (the fighting style)
    // ------------------------------------------------------------------

    /** A lash's reach and the ticks it takes to unroll. */
    public static final double LASH_REACH = 7;
    public static final float DAGGER_FLIGHT = 4;
    /** Water Wheel's radius; a full turn takes WHEEL_SPIN ticks. */
    public static final double WHEEL_RADIUS = 4;
    public static final float WHEEL_SPIN = 8;
    /** A Flow Step pushes this long; a Geyser Vault's column reaches this far and flips the body over FLIP ticks. */
    public static final int STEP_TICKS = 4, VAULT_FLIP = 12;
    public static final double VAULT_RADIUS = 2.2;
    /** A Geyser (the skill) marks its spot this long before it bursts, and reaches this far round it. */
    public static final int GEYSER_DELAY = 14;
    /**
     * The awakening (December 2026; {@code HydroService.awaken}). Alone, three columns of water spiral up round the
     * bender and at {@link #AWAKEN_FLING} ticks break outward as one wave to {@link #AWAKEN_REACH}, which is when it
     * lands. For an ally, a geyser's mark under each of their attackers and the geysers {@link #GEYSER_DELAY} later.
     */
    public static final int AWAKEN_FLING = 12;
    public static final double AWAKEN_REACH = 10;
    public static final float AWAKEN_WAVE_DAMAGE = 6, AWAKEN_GEYSER_DAMAGE = 6;
    public static final int AWAKEN_GEYSERS = 12;
    public static final double GEYSER_RADIUS = 2.4;

    // ------------------------------------------------------------------
    // The body
    // ------------------------------------------------------------------

    /** A hand reaching along the look: {@code main} for the main arm, otherwise the other one. */
    public static Vec3 hand(Player player, float partial, boolean main) {
        return BodyAnchors.mainShoulder(player, partial, main).add(player.getViewVector(partial).scale(.64));
    }

    /** Waist height, where carried water circles and the Water Wheel is swung. */
    public static Vec3 waist(Player player, float partial) {
        return player.getPosition(partial).add(0, player.isCrouching() ? .6 : .9, 0);
    }

    public static Vec3 chest(Vec3 feet) { return feet.add(0, 1.2, 0); }

    /** The horizontal aim, falling back to the body's facing when looking straight up or down. */
    public static Vec3 level(Vec3 look, float yaw) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() > 1e-4) return flat.normalize();
        double radians = Math.toRadians(yaw);
        return new Vec3(-Math.sin(radians), 0, Math.cos(radians));
    }

    // ------------------------------------------------------------------
    // Shapes shared by gameplay and drawing
    // ------------------------------------------------------------------

    /** How many ticks a wave of this piece rolls for. */
    public static int waveTravel(Piece piece) { return piece.ticks - WAVE_RISE - WAVE_BREAK; }

    /** How far a wave's front has rolled {@code age} ticks in, rolling {@code reach} in {@code travel} ticks. */
    public static double waveFront(float age, double reach, int travel) {
        float k = Mth.clamp((age - WAVE_RISE) / travel, 0, 1);
        // It surges off the hands and slows a little as it reaches its end.
        return reach * (.25 * k * (2 - k) + .75 * k);
    }

    /** How tall the wave stands at this age: rising, holding, then collapsing as it breaks. */
    public static float waveRise(float age, int travel) {
        float rise = smooth(age / WAVE_RISE), fall = smooth((age - WAVE_RISE - travel) / WAVE_BREAK);
        return rise * (1 - fall);
    }

    /**
     * The surface under {@code at}: the top of the first block a body could stand on (or water) found from {@code up}
     * blocks above to {@code down} below, or null if there is none. Both sides call it with the same blocks.
     */
    public static Vec3 ground(BlockGetter level, Vec3 at, int up, int down) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + up, at.z).mutable();
        for (int i = 0; i <= up + down; i++, pos.move(net.minecraft.core.Direction.DOWN)) {
            if (level.isOutsideBuildHeight(pos)) return null;
            BlockPos below = pos.below();
            boolean floor = !level.getBlockState(below).getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty();
            boolean open = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
            if (floor && open) return new Vec3(at.x, pos.getY(), at.z);
        }
        return null;
    }

    /** The surface a wave stands on at {@code distance} along its path, followed from its start a block at a time. */
    public static double waveFloor(BlockGetter level, Vec3 start, Vec3 dir, double distance) {
        double y = start.y;
        for (double d = 1; d <= distance + .01; d += 1) {
            Vec3 found = ground(level, new Vec3(start.x + dir.x * d, y, start.z + dir.z * d), 2, 4);
            if (found != null) y = found.y;
        }
        return y;
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------
    // Sending pieces
    // ------------------------------------------------------------------

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        SetPiecePayload.send(level, piece, from, to, (float) size, bound);
    }

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, boolean thin, Entity bound) {
        SetPiecePayload.send(level, piece, from, to, (float) size + (thin ? THIN : 0), bound);
    }

    /** A piece for one viewer only. */
    public static void showTo(ServerPlayer viewer, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        PacketDistributor.sendToPlayer(viewer, new SetPiecePayload(piece.ordinal(), from, to, (float) size,
                bound == null ? -1 : bound.getId(), viewer.getRandom().nextInt(), 0));
    }
}
