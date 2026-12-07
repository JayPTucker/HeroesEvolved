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
    /** A door visit's drone (Canvass) hangs over the roof of the house it calls at. */
    public static final double CANVASS_ORBIT = 6, CANVASS_HEIGHT = 10;
    /** A raid's two drones come up this long before the agents and sweep the ground round the house. */
    public static final int RAID_EARLY = 300;
    public static final double RAID_SWEEP = 18, RAID_HEIGHT = 12;
    /** A raid's light holding someone this long marks them; marked, they glow this long; out of its sight this long, it lets them go. */
    public static final int MARK_TICKS = 12, MARK_GLOW = 200, LOSE_TICKS = 50;

    // ------------------------------------------------------------------ the combat raid (Raid, RaidTactics, FieldTech, Flashbang)

    /** A raid's waves, and the quiet between them (the bar fills as the next one comes). */
    public static final int RAID_WAVES = 4, RAID_LULL = 300;
    /** Cover: how far round himself an agent looks, and the band he keeps from whoever he fights (best at the middle). */
    public static final int COVER_SEARCH = 10;
    public static final double COVER_NEAR = 6, COVER_FAR = 18, COVER_BEST = 11;
    /** Down behind cover (plus up to {@link #COVER_HIDE_SPREAD} more), up to this long out to shoot, and this many peeks before he moves up. */
    public static final int COVER_HIDE = 24, COVER_HIDE_SPREAD = 20, COVER_PEEK = 40, COVER_PEEKS = 3, COVER_RETRY = 30;
    /** Heights above his feet: his chest and eyes crouched (the crouching box is {@link #CROUCH_HEIGHT} tall), his eyes standing. */
    public static final double CROUCH_CHEST = .8, CROUCH_EYE = 1.27, STAND_EYE = 1.62, CROUCH_HEIGHT = 1.5;
    /** In the open: how often he changes the way he strafes, and inside what distance he backs off. */
    public static final int STRAFE_SWITCH = 30;
    public static final double STRAFE_BACK = 8;

    /**
     * A field tech's pylon: he kneels for {@link #PYLON_KNEEL} while a ring at the field's {@link #PYLON_RADIUS} fills on
     * the ground, then the pylon spins up on its own (DampenerGeometry.SPIN_UP). He sets it down only with his target
     * within {@link #PYLON_REACH}; hit while kneeling, he stops and tries again after {@link #PYLON_RETRY}. A player's
     * bullets or arrows break it in {@link #PYLON_HITS}.
     */
    public static final int PYLON_KNEEL = 40, PYLON_RADIUS = 12, PYLON_FE = 200_000, PYLON_RETRY = 120, PYLON_HITS = 4;
    public static final double PYLON_REACH = 10;

    /**
     * A breacher's flashbang: thrown at whoever he can't flush (out of every agent's sight for {@link #BANG_HIDDEN}), with
     * {@link #BANG_WINDUP} of arm back; it flies {@link #BANG_FLIGHT}, and hisses with a ring at {@link #BANG_RADIUS}
     * until {@link #BANG_FUSE} after the throw. Anyone in the ring who can see it is blinded and slowed.
     */
    public static final int BANG_WINDUP = 12, BANG_FLIGHT = 14, BANG_FUSE = 44, BANG_BLIND = 70, BANG_SLOW = 50, BANG_HIDDEN = 100, BANGS = 2;
    public static final double BANG_RADIUS = 6, BANG_THROW = 16;

    /** The flashbang's ring: how much of it is drawn {@code ticks} after the throw (0 in the air, full when it goes off). */
    public static float bangRing(int ticks) {
        return ticks < BANG_FLIGHT ? 0 : Math.min(1, (ticks - BANG_FLIGHT) / (float) (BANG_FUSE - BANG_FLIGHT));
    }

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
