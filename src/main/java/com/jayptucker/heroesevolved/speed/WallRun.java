package com.jayptucker.heroesevolved.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Wall running: a speedster who hits a wall fast enough runs straight up it, and the faster they hit it the higher they
 * go. Over the top they vault onto it still running; out of height (or on a jump) they kick off it in a backflip.
 *
 * <p>The runner's client owns its movement, so it starts and steers the climb ({@code client/SpeedWallRun}, which
 * calls {@link #steer} after every move) and tells the server ({@code SpeedWallRunPayload}), which checks the run,
 * counts the climb as running and shows everyone the body on the wall. The rules and numbers live here so the client,
 * the server and the tests read the same ones.</p>
 */
public final class WallRun {
    /** The slowest pace (blocks a tick) that runs up a wall: 25 blocks a second. Setting 1 never reaches it; setting 2
     *  does with a little Momentum; setting 3 and up as soon as the run is up to speed. */
    public static final double MIN_PACE = 1.25;
    /** How high a run at {@link #MIN_PACE} climbs, the height each block a tick faster adds, and the most any run climbs
     *  (0.75 blocks of height for every block a second over 25; 32 from about 57 blocks a second). */
    public static final double LOW_REACH = 8, REACH_PER_PACE = 15, MAX_REACH = 32;
    /** Climbing speed: this share of the pace, between these (blocks a tick). */
    public static final double CLIMB_SHARE = .55, MIN_CLIMB = .65, MAX_CLIMB = 1.4;
    /** The last blocks of the height ease the climb down to {@link #SPENT} of its speed, so the run visibly gives out. */
    public static final double EASE = 2.5, SPENT = .35;
    /** The step-up a runner already has (vanilla's 0.6 and Accelerate's block): anything lower is stepped onto, not run up. */
    public static final double STEP = .6 + SpeedService.STEP_UP;
    /** How far from straight at the wall a run may come in, and how far the look may turn off it before you drop off
     *  (cosines: about 53 and 70 degrees). */
    public static final double APPROACH = .6, HOLD = .35;
    /** Ticks of running the pace is remembered for: the step that meets the wall is cut short by it. */
    public static final int PACE_TICKS = 4;
    /** Look up at least this far (degrees, so negative) as you hit a thin wall at Vibrate's Momentum and you run up it
     *  instead of shaking through it. */
    public static final float LOOK_UP = -20;
    /** Ticks after a vault in which meeting the same wall again carries the same climb on (a cliff that steps back). */
    public static final int RESUME = 6;

    /** Velocities: pressed to the wall while climbing; a vault's push over the top; a kick-off's push away and up;
     *  letting go. */
    public static final double PRESS = .08, VAULT_AHEAD = .45, VAULT_UP = .32, KICK_AWAY = .5, KICK_UP = .42,
            JUMP_AWAY = .62, JUMP_UP = .55, LET_GO = .12;

    private WallRun() {}

    /** How high a wall run that met the wall at {@code pace} blocks a tick climbs. */
    public static double reach(double pace) {
        if (pace < MIN_PACE) return 0;
        return Math.min(MAX_REACH, LOW_REACH + (pace - MIN_PACE) * REACH_PER_PACE);
    }

    /** How fast (blocks a tick) a run at {@code pace} climbs with {@code left} blocks of its height still to go. */
    public static double climb(double pace, double left) {
        double speed = Mth.clamp(pace * CLIMB_SHARE, MIN_CLIMB, MAX_CLIMB);
        return speed * Mth.clamp(left / EASE, SPENT, 1);
    }

    /** The longest a climb from {@code pace} can last, in ticks (the server forgets a run it hears no end of by then). */
    public static int longest(double pace) {
        double reach = reach(pace), fast = Mth.clamp(pace * CLIMB_SHARE, MIN_CLIMB, MAX_CLIMB);
        return (int) Math.ceil(reach / fast + EASE / (fast * SPENT)) + 4;
    }

    /** The body's box pushed {@code by} blocks toward {@code toward}, kept just off the floor and the walls beside it. */
    private static AABB pressed(AABB box, Direction toward, double by) {
        double sideX = toward.getAxis() == Direction.Axis.X ? 0 : .01, sideZ = toward.getAxis() == Direction.Axis.Z ? 0 : .01;
        return box.deflate(sideX, .01, sideZ).move(toward.getStepX() * by, 0, toward.getStepZ() * by);
    }

    /** How near a wall the server's copy of the body must be to believe a climb: it can be a move behind the client's. */
    public static final double NEAR = .35;

    /** True if a wall stands within {@link #NEAR} of the body's {@code toward} side (the server's check of a claimed climb). */
    public static boolean beside(Level level, Entity body, Direction toward) {
        return !level.noCollision(body, pressed(body.getBoundingBox(), toward, NEAR));
    }

    /** True while the body is pressed to a wall on its {@code toward} side anywhere up its height. */
    public static boolean touching(Level level, Entity body, Direction toward) {
        return !level.noCollision(body, pressed(body.getBoundingBox(), toward, .1));
    }

    /**
     * The side of the body a wall worth running up is pressed against, roughly along {@code heading} (within
     * {@link #APPROACH}), or null: something solid there even above the runner's step-up, with room overhead to climb.
     */
    public static Direction wall(Level level, Entity body, Vec3 heading) {
        double length = Math.sqrt(heading.x * heading.x + heading.z * heading.z);
        if (length < 1.0E-6) return null;
        Direction best = null;
        double bestDot = APPROACH;
        AABB box = body.getBoundingBox();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            double dot = (heading.x * d.getStepX() + heading.z * d.getStepZ()) / length;
            if (dot < bestDot) continue;
            AABB at = pressed(box, d, .1);
            if (level.noCollision(body, at) || level.noCollision(body, at.move(0, STEP + .01, 0))) continue;
            best = d;
            bestDot = dot;
        }
        // A runner in a low tunnel only bumps the wall: there must be a block of air above the head to climb into.
        return best == null || !level.noCollision(body, box.deflate(.01, 0, .01).move(0, 1, 0)) ? null : best;
    }

    /**
     * True if the wall ahead is thin enough for Vibrate to shake through: open space for the body within
     * {@link SpeedService#VIBRATE_WALL} and a half blocks past something solid, and nothing unbreakable on the way. The
     * server's own check ({@code Passage.through}) also asks for protected ground, which a client can't know; a runner
     * who wants to climb instead looks up.
     */
    public static boolean thin(Level level, Entity body, Vec3 heading) {
        Vec3 along = new Vec3(heading.x, 0, heading.z).normalize();
        boolean solid = false;
        for (double d = .5; d <= SpeedService.VIBRATE_WALL + 1.5; d += .5) {
            AABB box = body.getBoundingBox().move(along.scale(d));
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                    BlockPos.containing(box.maxX, box.maxY - .01, box.maxZ)))
                if (level.getBlockState(pos).getDestroySpeed(level, pos) < 0) return false;
            if (!level.noCollision(body, box)) solid = true;
            else if (solid) return true;
        }
        return false;
    }

    /** One climb under way: the side the wall is on, the pace that met it, and where the feet started. */
    public static final class Climb {
        public final Direction toward;
        public final double pace, reach, startY;
        public int age;

        public Climb(Direction toward, double pace, double startY) {
            this.toward = toward;
            this.pace = pace;
            this.reach = reach(pace);
            this.startY = startY;
        }

        /** Height still to climb with the feet at {@code y}. */
        public double left(double y) { return reach - (y - startY); }
    }

    /** How a climb ended: still going, over the top, kicked off (height spent or a jump), or let go of. */
    public enum End { NONE, VAULT, KICK, JUMP, DROP;
        public static End of(int ordinal) { End[] all = values(); return all[Math.floorMod(ordinal, all.length)]; }
    }

    /**
     * One tick of a climb, after the body's move: sets the velocity for the next move, or ends the climb (setting the
     * vault's or kick's push) and says how. {@code able} is everything Accelerate needs (it is on, not in water, not
     * flying or riding); {@code forward}, {@code jump} (a fresh press) and {@code sneak} are the runner's keys.
     */
    public static End steer(Player body, Climb c, boolean able, boolean forward, boolean jump, boolean sneak) {
        Level level = body.level();
        Vec3 into = new Vec3(c.toward.getStepX(), 0, c.toward.getStepZ());
        Vec3 look = body.getLookAngle();
        double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
        double facing = lookLength < 1.0E-4 ? 1 : (look.x * into.x + look.z * into.z) / lookLength;
        Vec3 v = body.getDeltaMovement();
        if (!able || sneak || !forward || facing < HOLD || c.age > 1 && body.onGround()) {
            if (!body.onGround()) body.setDeltaMovement(into.scale(-LET_GO).add(0, Math.min(0, v.y), 0));
            return End.DROP;
        }
        if (jump) {
            body.setDeltaMovement(into.scale(-JUMP_AWAY).add(0, JUMP_UP, 0));
            return End.JUMP;
        }
        // Something overhead stopped the climb (the move was cut short going up): let go of the wall.
        if (c.age > 0 && body.verticalCollision && !body.onGround()) {
            body.setDeltaMovement(into.scale(-LET_GO).add(0, 0, 0));
            return End.DROP;
        }
        if (!touching(level, body, c.toward)) {
            // The wall fell away under the feet: over the top (or into a ledge it steps back to), still running.
            body.setDeltaMovement(into.scale(VAULT_AHEAD).add(0, VAULT_UP, 0));
            body.resetFallDistance();
            return End.VAULT;
        }
        double left = c.left(body.getY());
        if (left <= .05) {
            body.setDeltaMovement(into.scale(-KICK_AWAY).add(0, KICK_UP, 0));
            return End.KICK;
        }
        // Along the wall the body keeps a little of any drift; into it, it stays pressed; up it, it climbs.
        Vec3 along = v.subtract(into.scale(v.dot(into))).multiply(.5, 0, .5);
        body.setDeltaMovement(along.add(into.scale(PRESS)).add(0, climb(c.pace, left), 0));
        body.resetFallDistance();
        c.age++;
        return End.NONE;
    }
}
