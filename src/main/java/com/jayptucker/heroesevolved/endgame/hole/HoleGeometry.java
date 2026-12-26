package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.endgame.EndGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The black hole Sylar opens as he dies (docs/the-living-seal.md, "His death"; docs/2.0-plan.md, part one): where it
 * hangs, how big it is, how hard it pulls, and the timing of its opening. Shared by the server ({@link BlackHole}) and
 * its drawing ({@code client/effects/setpiece/HoleArt}), so the dark the players see is the dark that takes them.
 */
public final class HoleGeometry {
    private HoleGeometry() {}

    /** The dark at its heart: whoever reaches this far in is taken. */
    public static final double CORE = 3.2;
    /** The disc of light that turns round it, inner and outer edge. */
    public static final float DISC_IN = 5.5F, DISC_OUT = 17;
    /** How far it reaches out for anyone who comes later: a gentle pull that grows to a hard one at the core. */
    public static final double REACH = 16;
    /** The pull at the edge of its reach and at the core, in blocks a tick of speed added each tick. */
    public static final double PULL_EDGE = .012, PULL_CORE = .16;
    /** Ticks it takes to tear fully open; its size grows with {@link #opened}. */
    public static final int OPEN_TICKS = 60;
    /**
     * Sylar's death draws everyone in the End: their pull starts at {@link #DRAW_FROM} ticks after it opens and grows for
     * {@link #DRAW_TICKS}; anyone it hasn't brought in by then is taken where they are.
     */
    public static final int DRAW_FROM = 40, DRAW_TICKS = 170;
    /** The fastest the pull moves anyone, in blocks a tick (under the 3.9 a tick a move must stay below). */
    public static final double MAX_SPEED = 1.9;
    /** How often its picture is sent again to those who can see it, and how far off they can be. */
    public static final int SHOW_EVERY = 20;
    public static final double SEEN_FROM = 360;
    /** Height over the island's floor it hangs at: never low enough to catch anyone walking to the exit portal. */
    public static final double LOW = 18, HIGH = 40;
    /** How far from the island's middle it may hang (inside the arena's ring). */
    public static final double FARTHEST = 96;

    /** How far it has opened {@code age} ticks after it began to tear, 0 to 1: there at once, small and whole, and then wider, with a little overshoot as it settles. */
    public static float opened(float age) {
        float k = Mth.clamp(age / OPEN_TICKS, 0, 1), first = 1 - Mth.clamp(age / 8, 0, 1);
        return k < .4F ? Math.max(.17F * (1 - first * first * first), (k / .75F) * (k / .75F) * 1.06F) : k < .75F ? (k / .75F) * (k / .75F) * 1.06F : Mth.lerp((k - .75F) / .25F, 1.06F, 1);
    }

    /** Where it hangs when Sylar dies at {@code died}: over where he fell, never too low, too high or off the island. */
    public static Vec3 spot(Vec3 died, double floor) {
        Vec3 flat = new Vec3(died.x - .5, 0, died.z - .5);
        if (flat.length() > FARTHEST) flat = flat.normalize().scale(FARTHEST);
        double y = Mth.clamp(died.y + 6, floor + LOW, floor + HIGH);
        return new Vec3(flat.x + .5, y, flat.z + .5);
    }

    /** A world that won its End before part one: where Sylar died is unknown, so it hangs over the island's heart. */
    public static Vec3 oldSpot(double floor) { return EndGeometry.center(floor).add(0, 26, 0); }

    /**
     * The pull on someone {@code distance} blocks from its heart who came later (not drawn by his death), in blocks a tick
     * added this tick: nothing past {@link #REACH}, a little at its edge, hard near the core.
     */
    public static double pull(double distance) {
        if (distance >= REACH) return 0;
        double k = 1 - distance / REACH;
        return PULL_EDGE + (PULL_CORE - PULL_EDGE) * k * k * k;
    }

    /** The pull on someone his death drew, {@code since} ticks into it: from a tug to a haul nobody can walk against. */
    public static double draw(int since) {
        if (since < 0) return 0;
        double k = Mth.clamp(since / (double) DRAW_TICKS, 0, 1);
        return .03 + .22 * k * k;
    }

    // ------------------------------------------------------------------
    // Eating the End (HoleEater on the server, client/hole/HoleEatClient and HoleArt for the drawing)
    // ------------------------------------------------------------------

    /**
     * Ticks after it begins to tear that it begins to eat the End: about as it turns on everyone (it had Sylar as it opened,
     * EndGeometry.SWALLOWED).
     */
    public static final int EAT_FROM = 60;
    /**
     * How far round the island's heart (the End's 0, 0) it eats, every height: the island, its pillars and exit portal,
     * the ring of gateways and the platform travellers arrive on. The outer islands, past a thousand blocks of void, can
     * only be reached through the gateways it eats.
     */
    public static final double EAT_RADIUS = 192;
    /** About how long the island takes to go, in ticks, at a steady pace of blocks a tick... */
    public static final int EAT_TICKS = 640;
    /** ...never more blocks a tick than this (a bigger End just takes longer), nor fewer than this. */
    public static final double MOST_A_TICK = 1400, LEAST_A_TICK = 120;
    /** The fastest its edge sweeps through empty air, in blocks a tick. */
    public static final double FRONT_SPEED = 5;
    /** Ticks after the last block before it hauls in everyone it has been holding round it, and the haul's longest. */
    public static final int TAKE_AFTER = 30, HAUL_TICKS = 60;
    /**
     * A power torn out of someone as it draws them in (BlackHole.tearPower, TornPowerArt): it is torn out over their pull,
     * the rip lasting {@link #TORN_RIP} ticks after it takes them; someone it pulls in by walking too near is given
     * {@link #TORN_NEAR} ticks (how long it takes is up to them). The body lights in its colour over the first
     * {@link #TORN_STIR} of the pull and drains over the last part, from {@link #TORN_DRAIN}.
     */
    public static final int TORN_RIP = 24, TORN_NEAR = 50;
    public static final float TORN_STIR = .15F, TORN_DRAIN = .78F;

    /** How much of a power is still in the body {@code k} (0 to 1) of the way through its tearing out: 0 to 1. */
    public static float tornGlow(float k) {
        if (k <= 0) return 0;
        float stir = Mth.clamp(k / TORN_STIR, 0, 1), drain = Mth.clamp((k - TORN_DRAIN) / (1 - TORN_DRAIN), 0, 1);
        return stir * stir * (3 - 2 * stir) * (1 - drain * drain);
    }
    /**
     * Where the drawn wait while it eats: on a ring this far out from its heart (past the disc's outer edge) and this far
     * above it, turning once in {@link #ORBIT_TICKS}, so they watch everything go in below and around them.
     */
    public static final double ORBIT = 24, ORBIT_RISE = 7;
    public static final int ORBIT_TICKS = 900;

    // ------------------------------------------------------------------
    // The inrush (BlackHole on the server, client/hole/LastCutFilm and endgame/LastCutMotion for the drawing)
    // ------------------------------------------------------------------

    /**
     * Ticks after it opens that everyone in his death's scene turns from it and fights its pull (it had him as it
     * opened, EndGeometry.SWALLOWED); from {@link #SWEEP_FROM} it sweeps them off their feet one after another, at most
     * {@link #SWEEP_GAP} apart and all within {@link #SWEEP_SPREAD}, each into its heart in {@link #SWEEP_TICKS}. It begins
     * to eat the End as the first goes.
     */
    public static final int INRUSH_FROM = 64, SWEEP_FROM = 164, SWEEP_GAP = 8, SWEEP_SPREAD = 40, SWEEP_TICKS = 34;
    /** With someone here who could have stopped time, they go first, on every screen, and the rest this long after them. */
    public static final int LEAD = 26;
    /** While they fight it, it yanks them back toward it every {@link #JOLT_EVERY} ticks, this hard (blocks a tick). */
    public static final int JOLT_EVERY = 11;
    public static final double JOLT = .36;
    /** How far apart its first pull scatters everyone standing round the wounded one, in blocks. */
    public static final double SCATTER = 3.8;
    /** How near the line from Peter to whoever he shouts at nobody is thrown, in blocks. */
    public static final double IN_THE_WAY = 2.4;
    /** A step the wounded limps away from it, and is dragged back by the next, while it is busy with Peter and Claire. */
    public static final double LIMPED = .16;
    /** No nearer than this, across, to the spot under it: the End's exit portal opens there as he dies. */
    public static final double JOLT_NEAREST = 5;
    /** The most things it tears out of one pack while they fight it (each pack loses none to this many, at random). */
    public static final int TEAR_MOST = 3;

    /** When (ticks after the inrush begins) the {@code i}th of {@code n} in the scene is swept off their feet. */
    public static int swept(int i, int n) {
        int gap = n <= 1 ? 0 : Math.min(SWEEP_GAP, SWEEP_SPREAD / (n - 1));
        return SWEEP_FROM + i * gap;
    }

    /** The same with the first of them {@code led}: seen off on their own ({@link #LEAD}), and then the others. */
    public static int swept(int i, int n, boolean led) { return !led || i == 0 ? swept(i, n) : swept(i - 1, n - 1) + LEAD; }

    /** Where someone swept from {@code from} is, {@code k} (0 to 1) of the way into its heart: as a block torn loose is. */
    public static Vec3 sweep(Vec3 from, Vec3 core, float k, int turn) { return flying(from, core, k * k, turn); }

    /** Whether the block column at {@code x, z} is one it eats. */
    public static boolean eats(int x, int z) {
        double cx = x + .5, cz = z + .5;
        return cx * cx + cz * cz <= EAT_RADIUS * EAT_RADIUS;
    }

    /** The farthest anything it eats can be from its heart at {@code core}, in a level from {@code minY} to {@code maxY}. */
    public static double farthest(Vec3 core, int minY, int maxY) {
        double flat = Math.sqrt(core.x * core.x + core.z * core.z) + EAT_RADIUS + 1;
        double tall = Math.max(core.y - minY, maxY - core.y) + 1;
        return Math.sqrt(flat * flat + tall * tall);
    }

    /**
     * The eating's schedule, from {@code counts[i]}: about how many blocks lie between {@code i} and {@code i + 1} blocks
     * of its heart. Entry {@code i} of the result is the tick (after it begins eating) its edge reaches {@code i} blocks
     * out: blocks go at a steady pace ({@link #EAT_TICKS} for all of them, within {@link #MOST_A_TICK} and
     * {@link #LEAST_A_TICK} a tick), and the edge never sweeps empty air faster than {@link #FRONT_SPEED}. The server works
     * to it and sends it to every client that draws it, so a block flies just as it goes.
     */
    public static float[] schedule(double[] counts) {
        double total = 0;
        for (double n : counts) total += n;
        double rate = Mth.clamp(total / EAT_TICKS, LEAST_A_TICK, MOST_A_TICK);
        float[] at = new float[counts.length + 1];
        double t = 0;
        for (int i = 0; i < counts.length; i++) { at[i] = (float) t; t += counts[i] / rate + 1 / FRONT_SPEED; }
        at[counts.length] = (float) t;
        return at;
    }

    /** How long the whole schedule takes, in ticks. */
    public static float length(float[] schedule) { return schedule.length == 0 ? 0 : schedule[schedule.length - 1]; }

    /** How far out it has eaten {@code ticks} after it began (everything closer to its heart than this is gone). */
    public static double eatenTo(float[] schedule, float ticks) {
        int n = schedule.length;
        if (n == 0) return Double.MAX_VALUE;
        if (ticks < schedule[0]) return 0;
        if (ticks >= schedule[n - 1]) return Double.MAX_VALUE;
        int lo = 0, hi = n - 1;
        while (hi - lo > 1) { int mid = (lo + hi) >>> 1; if (schedule[mid] <= ticks) lo = mid; else hi = mid; }
        float span = schedule[hi] - schedule[lo];
        return lo + (span <= 0 ? 1 : (ticks - schedule[lo]) / span);
    }

    /** The tick (after it began) a block {@code distance} blocks from its heart goes: the inverse of {@link #eatenTo}. */
    public static float leaves(float[] schedule, double distance) {
        int n = schedule.length;
        if (n == 0) return 0;
        if (distance >= n - 1) return schedule[n - 1];
        int i = (int) Math.floor(Math.max(0, distance));
        return Mth.lerp((float) (distance - i), schedule[i], schedule[i + 1]);
    }

    /**
     * The spot on its ring where someone it drew waits while it eats, at game time {@code now}: {@code slot} (0 to 1)
     * spaces them out round it.
     */
    public static Vec3 orbit(Vec3 core, float slot, long now) {
        double a = (slot + (now % ORBIT_TICKS) / (double) ORBIT_TICKS) * Mth.TWO_PI;
        return core.add(Math.cos(a) * ORBIT, ORBIT_RISE, Math.sin(a) * ORBIT);
    }

    /** How long a block torn loose {@code distance} blocks from its heart takes to fly in, in ticks. */
    public static float flight(double distance) { return 18 + (float) Math.min(distance, 240) * .32F; }

    /**
     * Where a block torn loose at {@code from} is, {@code k} (0 to 1) of the way through its flight into the heart at
     * {@code core}: it pops up as it tears loose, swings round the hole's axis faster and faster ({@code turn}, +1 or -1,
     * the way it swings), and falls in.
     */
    public static Vec3 flying(Vec3 from, Vec3 core, float k, int turn) {
        k = Mth.clamp(k, 0, 1);
        float fall = (float) Math.pow(k, 1.7);
        Vec3 rel = from.subtract(core);
        double swing = turn * 1.9 * fall * fall, cos = Math.cos(swing), sin = Math.sin(swing);
        Vec3 turned = new Vec3(rel.x * cos - rel.z * sin, rel.y, rel.x * sin + rel.z * cos).scale(1 - fall);
        double pop = Math.sin(Math.min(k * 3, 1) * Math.PI) * (1.2 + rel.length() * .03) * (1 - fall);
        return core.add(turned).add(0, pop, 0);
    }

    /**
     * A held player whose client never says its films are over (network/CrossReadyPayload) crosses this long after they
     * were taken, or after the End was eaten if that came later: the eruption's length and some to spare.
     */
    public static final int CROSS_AFTER = DriftGeometry.LENGTH + 300;
}
