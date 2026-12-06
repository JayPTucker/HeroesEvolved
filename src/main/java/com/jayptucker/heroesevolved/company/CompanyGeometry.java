package com.jayptucker.heroesevolved.company;

import net.minecraft.world.phys.Vec3;

/**
 * The Company's numbers that its operations and their drawing share (December 2026): its drones' flight, sight and
 * searchlights, where each operation flies them, how long a light must hold someone to mark them. The server
 * ({@link CompanyDrone}, {@link Investigation}, {@link Convoy}, {@link Raid}) and the art
 * ({@code client/effects/setpiece/CompanyArt}) both read these, so the pool of light a player sees is exactly the ground
 * the drone sees.
 */
public final class CompanyGeometry {
    private CompanyGeometry() {}

    // ------------------------------------------------------------------ a drone

    /** Its health: three or four arrows, a few bullets, one good blow from a power that brings fliers down. */
    public static final float HEALTH = 10;
    /** An aimed power use whose key is good (not strong) takes this share of it (strong takes all of it). */
    public static final float AIMED_GOOD = .6F;
    /** How far it sees; how close under it it sees without its light; its light's pool on the ground. */
    public static final double SIGHT = 28, UNDER = 5, POOL = 3.2, POOL_HEIGHT = 4;
    /** Its top speed (blocks a tick); how far above the ground under it it must stay. */
    public static final double SPEED = .42, CLEARANCE = 6;
    /** Where it circles by default; how far behind and above whoever it tracks it hovers. */
    public static final double ORBIT = 9, HEIGHT = 9, TRACK_BACK = 4, TRACK_UP = 8;
    /** How fast its sweep runs (radians a tick); how quickly its light's pool follows where it is aimed. */
    public static final float SWEEP_RATE = .011F, BEAM_EASE = .2F;
    /** A recalled drone flies off for this long, then is gone. */
    /** A shot-down drone's fall: blocks a tick per tick, and the longest it tumbles before it breaks up anyway. */
    public static final double WRECK_FALL = .06;
    public static final int WRECK_TICKS = 100;
    public static final int RECALL_TICKS = 80;

    // ------------------------------------------------------------------ the operations

    /** An investigator's drone: up this far into his walk, circling the spot. */
    public static final double INVESTIGATION_ORBIT = 9, INVESTIGATION_HEIGHT = 9;
    /** A convoy's drone circles the road round the convoy, wider than its warning. */
    public static final double CONVOY_ORBIT = 14, CONVOY_HEIGHT = 11;
    /** A raid's two drones come up this long before the agents and sweep the ground round the house. */
    public static final int RAID_EARLY = 300;
    public static final double RAID_SWEEP = 18, RAID_HEIGHT = 12;
    /** A raid's light holding someone this long marks them; marked, they glow this long; out of its sight this long, it lets them go. */
    public static final int MARK_TICKS = 12, MARK_GLOW = 200, LOSE_TICKS = 50;

    /** An investigator can't see a hand this far behind him (the cosine from where he looks: about 107 degrees). */
    public static final double BEHIND = -.3;

    /** The ground at a point (a drone's heightmap, or a test's floor). */
    public interface Ground { Vec3 at(double x, double z); }

    /** Whether {@code at} stands in a searchlight's pool lying at {@code beam}. */
    public static boolean inPool(Vec3 beam, Vec3 at) {
        double dx = at.x - beam.x, dz = at.z - beam.z;
        return dx * dx + dz * dz <= POOL * POOL && Math.abs(at.y - beam.y) <= POOL_HEIGHT;
    }

    /**
     * Where a sweeping light's pool is aimed at {@code phase}: a loop round {@code center} that crosses itself and never
     * runs the same way twice in a row (two rates that don't divide).
     */
    public static Vec3 sweep(Vec3 center, double radius, float phase, Ground ground) {
        return ground.at(center.x + radius * Math.sin(phase * 1.3 + 2), center.z + radius * Math.cos(phase * .9));
    }

    // ------------------------------------------------------------------ what the drawing reads

    /** Its rotors' turns a tick (blurred discs). */
    public static final float ROTOR_TURNS = .9F;

    /** How lit its red lamp is at {@code time}: a short blink every second, steady once it has someone. */
    public static float lamp(float time, boolean spotted) {
        if (spotted) return 1;
        float t = time % 20;
        return t < 3 ? 1 : t < 6 ? 1 - (t - 3) / 3 : 0.08F;
    }
}
