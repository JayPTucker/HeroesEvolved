package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.speed.WallRun;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Banking (Level 6): a runner who meets a wall on a slant rides along it, leaning out, for as long as their speed holds.
 * Superspeed runs straight up a wall ({@link WallRun}); this goes along one.
 *
 * <p>The runner's client owns its movement, so it starts and steers the ride ({@code client/RedshiftBank} calls
 * {@link #steer} after every move). The server is told nothing: it sees the body go along beside a wall and reads the
 * ride from that ({@link Run}, {@link #seen}), so nobody can claim one they aren't making.
 */
public final class Bank {
    public static final int LEVEL = 6;
    /** The slowest pace (blocks a tick) that rides a wall, about twice a sprint; and how near head-on it may be met. */
    public static final double MIN_PACE = .55, SLANT = .82;
    /** How long a ride lasts at {@link #MIN_PACE}, the ticks each block a tick faster adds, and the longest. */
    public static final int SHORTEST = 22, PER_PACE = 34, LONGEST = 80;
    /** Up onto the wall; pressed to it; how steeply looking up or down can take the ride; the sink at its end. */
    static final double STEP_UP = .34, PRESS = .09, CLIMB = .2, SINK = .24, HIGHEST = 7;
    static final double JUMP_AWAY = .55, JUMP_UP = .5, JUMP_ON = 1.12;

    private Bank() {}

    public static int lasts(double pace) { return (int) Math.min(LONGEST, SHORTEST + Math.max(0, pace - MIN_PACE) * PER_PACE); }

    /** One ride: the side the wall is on, the way along it, and the pace that met it. */
    public static final class Ride {
        public final Direction wall;
        public final Vec3 along;
        public final double pace, startY;
        public final int lasts;
        public int age;
        Ride(Direction wall, Vec3 along, double pace, double startY) { this.wall = wall; this.along = along; this.pace = pace; this.startY = startY; lasts = lasts(pace); }
        /** Whether the wall is on their right. */
        public boolean right() { return along.x * wall.getStepZ() - along.z * wall.getStepX() > 0; }
    }

    /** The ride that begins as a body going {@code heading} at {@code pace} touches a wall, or null: too slow, too square to it, or nothing two blocks high there. */
    public static Ride meet(Player body, Vec3 heading, double pace) {
        double length = heading.horizontalDistance();
        if (pace < MIN_PACE || length < 1e-6) return null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            double into = (heading.x * d.getStepX() + heading.z * d.getStepZ()) / length;
            if (into < .06 || into > SLANT || !WallRun.touching(body.level(), body, d)) continue;
            // Something to put both feet on: solid above a runner's step-up too, with room over the head.
            if (body.level().noCollision(body, body.getBoundingBox().deflate(.01).move(d.getStepX() * .1, 1.1, d.getStepZ() * .1))
                    || !body.level().noCollision(body, body.getBoundingBox().deflate(.01).move(0, .9, 0))) continue;
            Vec3 along = new Vec3(heading.x, 0, heading.z).subtract(d.getStepX() * into * length, 0, d.getStepZ() * into * length).normalize();
            return new Ride(d, along, pace, body.getY());
        }
        return null;
    }

    /** One tick of a ride, after the body's move: sets the velocity for the next one. False once it is over. */
    public static boolean steer(Player body, Ride r, boolean able, boolean forward, boolean jump, boolean sneak) {
        Vec3 into = new Vec3(r.wall.getStepX(), 0, r.wall.getStepZ()), v = body.getDeltaMovement();
        // They steer by looking: along it to stay on, away from it to leave.
        Vec3 look = body.getLookAngle();
        double flat = look.horizontalDistance(), on = flat < 1e-4 ? 1 : (look.x * r.along.x + look.z * r.along.z) / flat;
        if (!able || sneak || !forward || on < .2 || r.age > 5 && body.onGround()) {
            if (!body.onGround()) body.setDeltaMovement(r.along.scale(r.pace * .6).add(0, Math.min(0, v.y), 0));
            return false;
        }
        if (jump) {
            body.setDeltaMovement(r.along.scale(r.pace * JUMP_ON).subtract(into.scale(JUMP_AWAY)).add(0, JUMP_UP, 0));
            return false;
        }
        // The wall gave out under their feet, or something stands across the way: off the end of it, still going.
        boolean ended = !WallRun.touching(body.level(), body, r.wall);
        if (r.age > 1 && (ended || Math.abs(v.x * r.along.x + v.z * r.along.z) < r.pace * .2)) {
            body.setDeltaMovement(ended ? r.along.scale(r.pace).add(0, .22, 0) : new Vec3(0, .1, 0));
            return false;
        }
        double left = (r.lasts - r.age) / 14.0;
        double up = r.age < 4 ? STEP_UP : Mth.clamp(look.y * r.pace * .6, -CLIMB, body.getY() - r.startY > HIGHEST ? 0 : CLIMB);
        if (left < 1) up = Mth.lerp(Mth.clamp(left, 0, 1), -SINK, up);
        if (left <= 0) { body.setDeltaMovement(r.along.scale(r.pace * .8).add(0, -SINK, 0)); return false; }
        body.setDeltaMovement(r.along.scale(r.pace * Mth.clamp(.7 + left * .3, .7, 1)).add(into.scale(PRESS)).add(0, up, 0));
        body.resetFallDistance();
        r.age++;
        return true;
    }

    /** The side a wall is on while a body that isn't on the ground goes along beside one, as the server sees it, or null. */
    static Direction seen(Player body, Vec3 moved) {
        double flat = moved.horizontalDistance();
        if (body.onGround() || flat < MIN_PACE * .6 || Math.abs(moved.y) > .55) return null;
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (Math.abs(moved.x * d.getStepX() + moved.z * d.getStepZ()) / flat < .4 && WallRun.beside(body.level(), body, d)) return d;
        return null;
    }
}
