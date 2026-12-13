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

    /** Between both palms pushed out along the look: where a two-handed blast leaves (Blowback). */
    public static Vec3 palms(LivingEntity e, float partial) {
        return hand(e, partial).add(offHand(e, partial)).scale(.5);
    }

    // ------------------------------------------------------------------
    // December 2026: the actives in the places of Focused Beam, Power Transfer and Second Leap (now Rank III rewards)
    // ------------------------------------------------------------------

    /**
     * Blowback ({@code radiation/Blowback}): how far in front the blast reaches, the cosine of its half-angle, and the
     * caster's push the other way: its speed along the aim, the least lift that carries it (about nine blocks from level
     * ground) and the most it can throw them up.
     */
    public static final double BLOWBACK_REACH = 6, BLOWBACK_CONE = .7, BLOWBACK_SPEED = 1.25, BLOWBACK_LIFT = .45, BLOWBACK_UP = 1.1;

    /** The push Blowback gives its caster: the other way from {@code look}, lifted so it carries. Aimed down, it throws them up. */
    public static Vec3 blowback(Vec3 look) {
        Vec3 v = look.normalize().scale(-BLOWBACK_SPEED);
        return new Vec3(v.x, Mth.clamp(v.y, BLOWBACK_LIFT, BLOWBACK_UP), v.z);
    }

    /**
     * Fuel Rod ({@code radiation/FuelRod}): its reach and speed (blocks a tick), how far it radiates, the Core it carries
     * out, how long it radiates once it lands, and how long it takes to fly home to the hand.
     */
    public static final double ROD_RANGE = 32, ROD_SPEED = 3.2, ROD_REACH = 3;
    public static final int ROD_CORE = 15, ROD_TICKS = 160, ROD_HOME = 8, ROD_MAX_FLIGHT = 10;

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
