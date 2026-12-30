package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Numbers and places shared by the server (where a ring is, and who it touches) and the drawing ({@code NoteArt},
 * {@code SonicArt}). A ring is never sent and never stored: both sides are told of a note once, and {@link #rings} says where
 * every ring of it has got to.
 */
public final class SonicGeometry {
    // ---- The rings
    /** What a ring covers in a tick, how far it goes, and how many of a note's own ticks there are from one to the next. */
    public static final double SPEED = .4, REACH = 12;
    public static final int PERIOD = 20;
    /** How long a note sings; with a friend beside it (Sustain); how long on somebody, and at your shoulder. */
    public static final int SUNG = 160, SUSTAINED = 240, STUCK = 60, CARRIED = 120;
    /** Turned up: three a second, for this long. A Bell Jar's stop here and come back, twice as often. */
    public static final int LOUD_PERIOD = 7, LOUD_TICKS = 60, JAR_PERIOD = 10;
    public static final double JAR = 5;
    /** Beside a jukebox: near enough to the beat of anything that's on one. */
    public static final int BEAT = 12;
    /** How near a ring has to be to the middle of somebody, over and above half of how wide they are. */
    public static final double HALF = .5;
    /** How far a ring reaches over the ground it runs along, and under it. */
    public static final double TALL = 2.2, UNDER = .4;
    /** Where two are going to cross shows this many ticks before they do. */
    public static final int AHEAD = 5;
    /** Which way a note's rings run. */
    public static final int OUT = 0, IN = 1, BACK = 2;
    /** More than anything needs: the rings one note can have out at once. */
    public static final int MOST = 8;

    /**
     * How far each ring of a note has got, {@code phase} of the note's own ticks after it was sung. It starts one every
     * {@code period} until {@code stops}, and the last of them runs on. Returns how many there are.
     */
    public static int rings(double phase, double stops, int period, double reach, int way, double[] into) {
        return rings(phase, stops, period, reach, way, into, null);
    }
    /** {@code which}: which of the note's rings each one is, counted from its first. */
    public static int rings(double phase, double stops, int period, double reach, int way, double[] into, int[] which) {
        if (phase < 0) return 0;
        double life = life(reach, way);
        int n = 0;
        for (int k = Math.max(0, (int) Math.ceil((phase - life) / period)); k * period <= phase && k * period < stops && n < into.length; k++) {
            double s = (phase - k * period) * SPEED;
            if (which != null) which[n] = k;
            into[n++] = way == IN ? reach - s : way == BACK && s > reach ? 2 * reach - s : s;
        }
        return n;
    }
    /** How long one of its rings lasts, in the note's own ticks. */
    public static double life(double reach, int way) { return (way == BACK ? 2 : 1) * reach / SPEED; }

    /**
     * The ground a ring runs along, one step a block out from {@code base}: how high it is at each, and NaN past where the ring
     * stops. It climbs a step and runs down a slope; a wall stops it unless it's coming down from {@code over} it; wool, snow and
     * water soak it up three times as fast.
     */
    public static float[] walk(Level level, Vec3 base, double dx, double dz, int most, boolean over) {
        float[] high = new float[most + 1];
        java.util.Arrays.fill(high, Float.NaN);
        double y = base.y, left = most;
        high[0] = (float) y;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 1; i <= most; i++) {
            at.set(net.minecraft.util.Mth.floor(base.x + dx * i), net.minecraft.util.Mth.floor(y + .02), net.minecraft.util.Mth.floor(base.z + dz * i));
            if (!level.hasChunkAt(at)) return high;
            double top = top(level, at);
            if (top >= 0) {
                int up = 0;
                while (top >= 0 && up < (over ? 6 : 1)) {
                    double next = top(level, at.move(Direction.UP));
                    up++;
                    if (next < 0) { at.move(Direction.DOWN); break; }
                    top = next;
                    if (up >= (over ? 6 : 1)) return high;
                }
                if (top > 1.01 && !over) return high;
                y = at.getY() + top;
            } else {
                int down = 0;
                while (down++ < 5 && (top = top(level, at.move(Direction.DOWN))) < 0 && !level.getFluidState(at).is(FluidTags.WATER)) { }
                if (top >= 0) y = at.getY() + top;
                else if (level.getFluidState(at).is(FluidTags.WATER)) y = at.getY() + .9;
            }
            left -= soaks(level, at) ? 3 : 1;
            if (left < 0) return high;
            high[i] = (float) y;
        }
        return high;
    }
    /** How high the solid part of a block comes, or less than nothing. */
    private static double top(Level level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.isAir()) return -1;
        var shape = s.getCollisionShape(level, at);
        return shape.isEmpty() ? -1 : shape.max(Direction.Axis.Y);
    }
    private static boolean soaks(Level level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.isAir()) return false;
        return s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.SNOW) || s.is(Blocks.POWDER_SNOW) || level.getFluidState(at).is(FluidTags.WATER);
    }
    /** How high a ring is at {@code far} from its note, or NaN if it doesn't get there. */
    public static double height(float[] walked, double far) {
        int i = Math.min(walked.length - 1, (int) far), j = Math.min(walked.length - 1, i + 1);
        if (Float.isNaN(walked[i])) return Double.NaN;
        return Float.isNaN(walked[j]) ? far - i > .6 ? Double.NaN : walked[i] : walked[i] + (walked[j] - walked[i]) * (far - i);
    }
    /** Where a note's rings run from: the ground under it, or the air it hangs in if there's none within {@code down}. */
    public static Vec3 base(Level level, Vec3 at, double down) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(net.minecraft.util.Mth.floor(at.x), net.minecraft.util.Mth.floor(at.y), net.minecraft.util.Mth.floor(at.z));
        for (int i = 0; i <= down; i++, p.move(Direction.DOWN)) {
            if (!level.hasChunkAt(p)) break;
            double top = top(level, p);
            if (top >= 0 && p.getY() + top <= at.y + .6) return new Vec3(at.x, p.getY() + top, at.z);
            if (level.getFluidState(p).is(FluidTags.WATER)) return new Vec3(at.x, p.getY() + .9, at.z);
        }
        return at;
    }
    /** Where two rings meet: the two places, on the flat, or false if they don't. {@code into}: x, z, x, z. */
    public static boolean meet(double ax, double az, double ra, double bx, double bz, double rb, double[] into) {
        double dx = bx - ax, dz = bz - az, d = Math.sqrt(dx * dx + dz * dz);
        if (d < .05 || d > ra + rb || d < Math.abs(ra - rb)) return false;
        double a = (ra * ra - rb * rb + d * d) / (2 * d), h = Math.sqrt(Math.max(0, ra * ra - a * a));
        double mx = ax + dx * a / d, mz = az + dz * a / d;
        into[0] = mx - dz * h / d; into[1] = mz + dx * h / d;
        into[2] = mx + dz * h / d; into[3] = mz - dx * h / d;
        return true;
    }
    /** A crossing's worth, for this many rings at once: a third and a fourth are worth half as much again each. */
    public static double crossing(int tier, int rings) { return (3 + tier) * (1 + Math.max(0, rings - 2) * .5); }
    /** How far off her shoulder a note she takes with her rides. */
    public static Vec3 shoulder(Entity on, float partial) {
        double yaw = Math.toRadians(on instanceof net.minecraft.world.entity.LivingEntity l ? net.minecraft.util.Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : on.getYRot());
        return on.getPosition(partial).add(-Math.cos(yaw) * .75, on.getBbHeight() + .1, -Math.sin(yaw) * .75);
    }

    // ---- The five keys
    /** How far a cry throws a note, how near its line somebody has to be, and how far on she sings one as she runs. */
    public static final double CRY = 24, HIGH_C = 40, CRY_WIDE = 1.1, AHEAD_OF = 8, DUET = 3, IN_THE_FACE = 8;
    public static final int SCREAM = 100;
    public static final double SCREAM_REACH = 20, SCREAM_CONE = .9, SCREAM_NEAR = 3;
    /** Listening: how far, for how long it shows, and how far off one voice can be. */
    public static final double LISTEN = 32, BELOW = 24, ONE_VOICE = 512;
    public static final int SHOWS = 100, HEARD = 60, NO_FEET = 120, NEXT_BLOW = 100;
    /** The Note's key: how near a note she has to be to turn it, and how far off she can put one. */
    public static final double TURN = 32, PUT = 16;
    public static final int HOLDS = 20;
    /** The wall: how wide and high, how long, and how it rolls. */
    public static final double WALL = 5, WALL_HIGH = 3, WALL_SPEED = .75, ROUND = 2.6, FLOOR = 4;
    public static final int WALL_TICKS = 120, WALL_ROLLS = 16, ONE_BLOW = 24;
    /** Crescendo: how long it can be built for, how far on they can meet, how fast its rings are, and how far she rides one. */
    public static final int BUILD = 60;
    public static final double MEETS = 24, CRESCENDO_RATE = 3, RIDES = 16;
    public static final int STOPS = 40;
    /** Encore: how many of the notes she's sung come back. */
    public static final int ENCORE = 12, THIS_FIGHT = 600;

    // ---- The tree's
    /**
     * Slapback ({@link Slapback}): how far the note flies in all, how many surfaces it bounces off, how fast it goes,
     * how close it must pass a foe to strike it, and how long a struck foe shows for the singer.
     */
    public static final double SLAPBACK_LENGTH = 40, SLAPBACK_SPEED = 4, SLAPBACK_WIDTH = 1.2;
    public static final int SLAPBACK_BOUNCES = 4, SLAPBACK_GLOW = 100;
    /** A strike after {@code bounces} bounces: louder each time it echoes. */
    public static float slapbackDamage(int tier, int bounces) { return 4 + tier + 2 * bounces; }
    /** The tick (after the throw) the note reaches a point {@code distance} blocks along its path. */
    public static int slapbackAt(double distance) { return (int) Math.ceil(distance / SLAPBACK_SPEED); }

    /**
     * Counterpoint ({@link Counterpoint}): how long the note is held, how far round her it covers a friend, and how far
     * away a shot's thrower can still be answered.
     */
    public static final int COUNTER_TICKS = 40;
    public static final double COUNTER_RADIUS = 5, COUNTER_REACH = 24;
    public static float counterDamage(int tier) { return 4 + tier; }

    private SonicGeometry() {}

    /** Just in front of the mouth: where every cry starts. It moves with her chest and head as a gesture bends them. */
    public static Vec3 mouth(Player player, float partial) {
        Vec3 eye = player.getEyePosition(partial);
        return eye.add(0, -0.12, 0).add(player.getViewVector(partial).scale(0.3)).add(BodyAnchors.neck(player, partial));
    }
    /** Where a wall of sound stands for somebody facing {@code normal}: a step ahead, up from the ground. */
    public static Vec3 wallAt(Vec3 feet, Vec3 normal) { return feet.add(normal.scale(2.2)); }
    /** Where one that's rolling has got to. */
    public static Vec3 rolled(Vec3 start, Vec3 normal, double age) { return start.add(normal.scale(WALL_SPEED * Math.clamp(age, 0, WALL_ROLLS))); }

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        SetPiecePayload.send(level, piece, from, to, (float) size, bound);
    }
}
