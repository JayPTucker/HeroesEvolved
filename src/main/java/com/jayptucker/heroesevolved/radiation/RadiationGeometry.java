package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Where Induced Radioactivity comes from on the body, read by both the server (where a cone, beam or lance starts) and
 * {@code RadiationArt} (where it is drawn), so the heat always leaves the hands the player sees: the main palm along the
 * look, the cupped hands in front of the chest where a core is held, and the core itself, glowing in the chest.
 */
public final class RadiationGeometry {
    private RadiationGeometry() {}

    /** How far ahead of the chest the cupped hands hold a core. */
    public static final double CUPPED = .5;
    /** How far along the look the palm reaches. */
    public static final double PALM = .64;

    private static double yaw(LivingEntity e, float partial) { return Math.toRadians(Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)); }

    /** The main palm, reaching along the look (the server passes a partial of 1). */
    public static Vec3 hand(LivingEntity e, float partial) {
        return BodyAnchors.mainShoulder(e, partial, true).add(e.getViewVector(partial).scale(PALM));
    }

    /** The off palm, the same on the other side. */
    public static Vec3 offHand(LivingEntity e, float partial) {
        return BodyAnchors.mainShoulder(e, partial, false).add(e.getViewVector(partial).scale(PALM));
    }

    /** Between the cupped hands, in front of the chest. */
    public static Vec3 cupped(LivingEntity e, float partial) {
        double yaw = yaw(e, partial);
        return e.getPosition(partial).add(-Math.sin(yaw) * CUPPED, e.getBbHeight() * .61, Math.cos(yaw) * CUPPED);
    }

    /** The core: the heart of the reactor, in the chest. */
    public static Vec3 core(LivingEntity e, float partial) {
        double yaw = yaw(e, partial);
        return e.getPosition(partial).add(-Math.sin(yaw) * .12, e.getBbHeight() * .66, Math.cos(yaw) * .12);
    }

    /** Between both palms pushed out along the look: where most of it leaves. */
    public static Vec3 palms(LivingEntity e, float partial) {
        return hand(e, partial).add(offHand(e, partial)).scale(.5);
    }

    // ------------------------------------------------------------------ What a vent is worth, and how far each one goes

    /** 3, and one more for every fifteen Core there was, up to four and half their Level. */
    public static double worth(double core, int level) { return 3 + Math.min(core / 15, 4 + level / 2.0); }

    /** Radiant Heat: its reach and the cosine of its half-angle, tapped and left open; straight down; and the wave ahead of a runner. */
    public static final double HEAT = 6, HEAT_CONE = .78, OPEN_CONE = .56, DOWN = 9, DOWN_WIDE = 2.6, FRONT = 11, FRONT_WIDE = 1.7;
    public static final int FRONT_TICKS = 12;
    /** Fission Leap: under the feet, and where a slam lands; hot ground round it. */
    public static final double KICK = 3, SLAM = 4.2, HOT_GROUND = 3.2;
    /** The Pulse: out, and kept in a moment; the bell, and how long; what goes ahead of a runner. */
    public static final double PULSE = 12, KEPT = 24, BELL = 4, AHEAD = 14;
    public static final int BELL_FALLS = 8, BELL_TICKS = 40, AHEAD_TICKS = 10, PULSE_TICKS = 100, DEAD_ZONE = 160;
    /** The Beam: how wide it hits, a sweep's reach, half its arc and its ticks, and how far a wire cuts. */
    public static final double BEAM_WIDE = .55, SWEEP = 14, SWEEP_ARC = Math.toRadians(58), WIRE = 7;
    public static final int SWEEP_TICKS = 14;
    /** Critical Mass: a piece's speed, what pulls it down, and how wide it goes off. */
    public static final double THROW = 1.15, FALLS = .05, PIECE = 4.2, SMALL = 2, IN_HANDS = 6;

    /** Which way a sweep points {@code age} ticks in, from one side of {@code way} to the other. */
    public static Vec3 sweep(Vec3 way, double age) {
        double k = Mth.clamp((age - 1) / (SWEEP_TICKS - 1), 0, 1), turn = SWEEP_ARC * (1 - 2 * k * k * (3 - 2 * k));
        return way.yRot((float) turn);
    }

    /**
     * Fuel Rod ({@code radiation/FuelRod}): its reach and speed (blocks a tick), how far it radiates, the Core it carries
     * out at most, how long it radiates once it lands, and how long it takes to fly home to the hand.
     */
    public static final double ROD_RANGE = 32, ROD_SPEED = 3.2, ROD_REACH = 3;
    public static final int ROD_CORE = 30, ROD_TICKS = 160, ROD_HOME = 8, ROD_MAX_FLIGHT = 10;

    /** Ticks the rod takes to fly {@code distance} blocks: the server lands it then, and the drawing arrives then. */
    public static int rodFlight(double distance) {
        return Mth.clamp((int) Math.ceil(distance / ROD_SPEED), 1, ROD_MAX_FLIGHT);
    }

    /**
     * Quarantine ({@code radiation/Quarantine}): how far away it can be marked, the ring's radius, the fence's height,
     * the ticks from the mark to the fence standing (the telegraph fills exactly then) and how long the fence stands.
     */
    public static final double QUARANTINE_RANGE = 16, QUARANTINE_RADIUS = 4, FENCE_HEIGHT = 3.5;
    public static final int QUARANTINE_WINDUP = 16, QUARANTINE_TICKS = 100;
}
