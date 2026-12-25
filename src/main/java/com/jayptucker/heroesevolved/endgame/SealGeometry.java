package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import net.minecraft.world.phys.Vec3;

/**
 * The Living Seal (the native End Dragon) in numbers: its moves, the five beats of each, its locks, how hard it hits and
 * what it takes. The server's hits, the poses on its body and every mark on the ground read these, so a warning fills
 * exactly as its hit lands (the bosses skill's fight-design.md).
 */
public final class SealGeometry {
    private SealGeometry() {}

    // ---- Who it fights and how much it can take ----
    /** Tuned for an awakened power at this Power Level (the End's entry level). */
    public static final int BASELINE_LEVEL = EndGeometry.MIN_LEVEL;
    /** Health for one fighter of strength 1; the party's strength scales it (combat/BossScaling). */
    public static final float BASE_HEALTH = 1100;
    /** No blow takes more than this share of its health, and no second more than this: a flawless fight lasts 50 s. */
    public static final float HIT_CAP = .04F, SECOND_CAP = .02F;
    /**
     * In the air it takes {@code AIR_TAKES} of what a blow would do on the ground, after the out-of-reach lock's factor
     * (BossLocks.hitFactor: plain weapons half, a power in full, a reach or hit-there key more). On the ground plain
     * weapons do {@code PLAIN_BODY}; its head takes more, the rest of its body a little less.
     */
    public static final float AIR_TAKES = .5F, PLAIN_BODY = .6F, HEAD_TAKES = 1.2F, BODY_TAKES = .85F;
    /** Crashed or slumped after a chain it takes this much more; staggered, a little more. */
    public static final float OPEN_TAKES = 1.35F, STAGGER_TAKES = 1.2F;

    // ---- The Seal (phase one's shield): four knots at the altars ----
    /** What it takes with this many knots standing (index): all four, a quarter. */
    public static final float[] SEAL_TAKES = {1, .75F, .55F, .4F, .25F};
    /** While any knot stands it can't be brought below this share of its health. */
    public static final float SEAL_GATE = .7F;
    /** A knot's health (scaled by the party, BossScaling.lockScale), and how long a broken one takes to re-form. */
    public static final float KNOT_HEALTH = 40;
    public static final int KNOT_MEND = 600;
    /** A knot floats this far over its altar's focus (the focus the counter-resonators use in Sylar's stage). */
    public static final double KNOT_LIFT = .6;
    /** A shard sent back hits it for this share of its health, past the Seal; a feeding knot's backfire for this. */
    public static final float RETURNED_SHARE = .04F, BACKFIRE_SHARE = .1F;
    /** A feeding knot drinks this long, from the windup of the move it feeds. */
    public static final int FEED_TICKS = 160;

    // ---- Out of reach ----
    /**
     * An aimed bring-down adds this much drag (strong, good); at 1 it is dragged out of the sky. It fades slowly, so one
     * player alone gets there in two strong uses or three good ones, each a full aim cooldown apart (BossLocks.AIM_COOLDOWN).
     */
    public static final float DRAG_STRONG = .55F, DRAG_GOOD = .38F, DRAG_FADE = .001F;

    // ---- Riftbrand (phase two's curse) ----
    /** Its breath brands for {@code BRAND_TICKS}; while seen the Seal drinks {@code BRAND_DRAIN} a second and mends {@code BRAND_FEED}. */
    public static final int BRAND_TICKS = 240, BRAND_UNSEEN = 60;
    public static final float BRAND_DRAIN = 1, BRAND_FEED = .004F;
    /** A fighter whose gear refuses the brand pays this many seconds of it at once (combat/BossGear). */
    public static final float BRAND_REFUSED = 3;

    // ---- The open star (phase three's weak point) ----
    public static final float STAR_RADIUS = 3, STAR_TAKES = 1.5F;
    public static final int STAR_CRACKS = 3, STAR_WINDOW = 100, STAR_REEL = 40;

    // ---- Windows ----
    /** Three charged hits during windups, spaced {@code STANCE_GAP}, break its stance; it reels {@code STAGGER}. */
    public static final int STANCE_HITS = 3, STANCE_GAP = 8, STAGGER = 36, INTERRUPT_GAP = 100;
    /** A crash (the Seal shattered, a feeding knot's backfire) leaves it stunned on the ground. */
    public static final int CRASH_TICKS = 50, DRAGGED_TICKS = 30;
    /** How long it slumps after a chain, by phase. */
    public static int slump(int phase) { return phase <= 1 ? 26 : phase == 2 ? 18 : 12; }
    /** How much of a move's rest it keeps in each phase. */
    public static float restScale(int phase) { return phase <= 1 ? .6F : phase == 2 ? .45F : .32F; }

    // ---- The hunt and the landings ----
    /** Air chains before it lands, by phase (phase three no longer hunts: its wings are torn). */
    public static final int[] AIR_CHAINS = {2, 2, 0};
    /** How long it stays down, by phase; its ground timer pauses while a move plays. Phase three stays down. */
    public static final int[] LANDED_TICKS = {240, 220, Integer.MAX_VALUE / 4};
    /** It takes off early when nobody stays within {@code IDLE_REACH} for {@code IDLE_TAKEOFF} ticks. */
    public static final int IDLE_TAKEOFF = 80;
    public static final double IDLE_REACH = 24;
    public static final double ORBIT_RADIUS = 30, ORBIT_SPEED = .018, ORBIT_LIFT = 12, ISLAND_RADIUS = 64;
    /** Phase changes: it holds for this long and can't be hurt. */
    public static final int TRANSITION_TICKS = 40;

    // ---- Shapes ----
    /** Riftdive: it climbs behind the marked spot, dives through it along the strip and pulls out beyond. */
    public static final double DIVE_RUN = 34, DIVE_HEIGHT = 24, DIVE_EXIT = 16, DIVE_STRIP = 11;
    public static final float DIVE_RADIUS = 4.5F, DIVE_IMPACT = 6;
    public static final int DIVE_APPROACH = 16, DIVE_PULLOUT = 18;
    /** Severing Breath: a low run along the strip, dropping pools. */
    public static final double RUN_HALF = 22, RUN_ALT = 8, RUN_LEAD = 12;
    public static final float RUN_RADIUS = 3, POOL_RADIUS = 2.8F;
    public static final int RUN_TICKS = 34, RUN_POOLS = 9, POOL_TICKS = 110, POOL_TICKS_LAST = 170;
    /** Starfall: shards thrown from its rings to a ring round each fighter, landing {@code SHARD_FLIGHT} after the windup. */
    public static final float SHARD_RADIUS = 3.2F;
    public static final int SHARD_FLIGHT = 20;
    /**
     * Loose shards: while a move of its goes for one fighter, each of the others has a shard thrown at them from its chest
     * (the user, December 23, 2026: it should "handle multiple targets at once"), landing {@code LOOSE_FLIGHT} after its mark
     * goes down, no sooner than {@link #looseEvery} after the last thing that went for them, at {@code LOOSE_SHARE} of a
     * Starfall shard's damage. There are many more of them, so one sent back is worth {@code LOOSE_RETURNED} of its health.
     */
    public static final int LOOSE_FLIGHT = 26;
    public static final float LOOSE_SHARE = .7F, LOOSE_RETURNED = .01F;
    public static int looseEvery(int phase) { return phase <= 1 ? 90 : phase == 2 ? 75 : 60; }
    /** How far round its body a move reaches everyone by itself, so nobody in there has a shard as well (0: it is for one fighter). */
    public static double reaches(Move move) {
        return switch (move) { case TAIL -> TAIL_RADIUS; case BUFFET -> BUFFET_REACH; case ROAR -> ROAR_RADIUS; case GALE -> GALE_RADIUS; case SWEEP -> SWEEP_REACH; default -> 0; };
    }
    /** Whether shards go with {@code move}: not with what already comes down on everybody, nor as it leaves the ground. */
    public static boolean scatters(Move move) {
        return move != Move.STARFALL && move != Move.MAELSTROM && move != Move.UNMAKING && move != Move.BROOD && move != Move.TAKEOFF;
    }
    /**
     * Shackles (endgame/SealShackles): against three or more it chains pairs of them together, whoever stand nearest each
     * other. It takes {@code SHACKLE} ticks to close and stands {@code SHACKLE_HOLDS}; a blow of its on one end is worth
     * {@code SHACKLE_SHARE} of itself on the other. Pulled {@code SHACKLE_SNAPS} blocks apart it breaks; left alone it shuts,
     * drags both to the middle of it and does {@code SHACKLE_DAMAGE}.
     */
    public static final int SHACKLE = 24, SHACKLE_HOLDS = 150;
    public static final double SHACKLE_REACH = 13, SHACKLE_SNAPS = 17;
    public static final float SHACKLE_SHARE = .5F, SHACKLE_DAMAGE = 13;
    /** How long between them in a phase, and how many pairs at once: one for each two of them, three at most. */
    public static int shackleEvery(int phase) { return phase <= 1 ? 520 : phase == 2 ? 460 : 400; }
    public static int shackles(int fighters) { return fighters < 3 ? 0 : Math.min(3, fighters / 2); }
    /** Sky Harpoon: a thread from its head; whoever it catches is hauled down. */
    public static final float HARPOON_RADIUS = 1.4F;
    public static final double HARPOON_REACH = 48;
    /** Descent: it glides over the marked ring and slams into it. */
    public static final float LAND_RADIUS = 7;
    public static final int LAND_DROP = 10;
    /** Its ground moves, measured from the body. */
    public static final double BITE_FROM = 3, BITE_REACH = 13;
    public static final float BITE_RADIUS = 2.6F, TAIL_RADIUS = 12, TAIL_HALF = 1.22F, SCORCH_RADIUS = 16, SCORCH_HALF = .56F,
            ROAR_RADIUS = 16, TAKEOFF_RADIUS = 9, BUFFET_REACH = 18;
    /** Seal Rush: a charge down a lane at someone 12 to 30 blocks away, ending past them. */
    public static final double RUSH_MIN = 12, RUSH_REACH = 30, RUSH_OVER = 5;
    public static final float RUSH_RADIUS = 3.2F;
    public static final int RUSH_TICKS = 14;
    /** Rift Leap (phase three): an arc onto a ring by the farthest fighter, its shock rolling out from there. */
    public static final float LEAP_RADIUS = 6;
    public static final double LEAP_HEIGHT = 10, LEAP_SHORT = 3, LEAP_MIN = 10;
    public static final int LEAP_TICKS = 12;
    /**
     * The Unmaking: from over the island's centre it breathes a curtain of its fire from its jaws to the ground and turns
     * once all the way round, in {@code UNMAKING_TURN} ticks. The curtain passes a spot faster the further out it is: at a
     * sprint you can stay ahead of it only within about ten blocks of the middle. A tower hides you, a power used in the
     * {@code UNMAKING_DODGE} ticks before it passes slips it, and {@code UNMAKING_SHARD} ticks apart a shard comes down
     * where each fighter is running to. It hits within {@code UNMAKING_HALF} of itself, once a pass.
     */
    public static final double UNMAKING_HEIGHT = 24, UNMAKING_HALF = 1.3, UNMAKING_REACH = 78;
    public static final int UNMAKING_DODGE = 14, UNMAKING_TURN = 250, UNMAKING_SHARD = 42, UNMAKING_FALLS = 26;
    /** How far round it has turned {@code t} ticks into it (0 to 1): it takes a moment to get going, and to stop. */
    public static double unmade(double t) {
        double k = Math.clamp(t / UNMAKING_TURN, 0, 1), e = .06;
        return k < e ? k * k / (2 * e * (1 - e)) : k > 1 - e ? 1 - (1 - k) * (1 - k) / (2 * e * (1 - e)) : (k - e / 2) / (1 - e);
    }
    /**
     * Chain Sweep (the first phase, while a knot still holds it): it takes one of its own chains in its jaws, tears it off
     * the altar, and swings it all the way round itself along the ground, {@code SWEEP_REACH} long: jump it, or be out of its
     * reach, or right in under the body ({@code SWEEP_HOLE}). Then, {@code SWEEP_PAUSE} ticks later, all the way back at the
     * height of a head ({@code SWEEP_HIGH} to {@code SWEEP_TOP}): duck it. The far end trails the jaws by {@code SWEEP_LAG} ticks.
     */
    public static final double SWEEP_REACH = 21, SWEEP_HOLE = 4;
    public static final float SWEEP_LOW = .85F, SWEEP_HIGH = 1.6F, SWEEP_TOP = 2.3F;
    public static final int SWEEP_TURN = 24, SWEEP_PAUSE = 16, SWEEP_LAG = 4, SWEEP_ALL = 2 * SWEEP_TURN + SWEEP_PAUSE + SWEEP_LAG;
    /** How far round the jaws are {@code t} ticks into it: 0 to 1 and back. */
    public static double swept(double t) {
        double k = t < SWEEP_TURN + SWEEP_PAUSE / 2.0 ? Math.clamp(t / SWEEP_TURN, 0, 1) : 1 - Math.clamp((t - SWEEP_TURN - SWEEP_PAUSE) / SWEEP_TURN, 0, 1);
        return k;
    }
    /** The angle of the chain {@code r} blocks out from the body, {@code t} ticks into it: it lies out along {@code start} first, and goes round {@code way} (1 or -1). */
    public static double chain(double start, int way, double t, double r) { return start + way * Math.PI * 2 * swept(t - SWEEP_LAG * (r / SWEEP_REACH) * (r / SWEEP_REACH)); }
    /** Whether the chain is on its way back, up at the height of a head: it rises over the pause. */
    public static float raised(double t) { return (float) Math.clamp((t - SWEEP_TURN - SWEEP_LAG) / (SWEEP_PAUSE - SWEEP_LAG - 2.0), 0, 1); }
    /**
     * Undertow (the second phase): it goes into the ground head first as if it were water ({@code UNDER_ENTRY} wide), and the
     * light of it runs along under the island after someone, no faster than {@code UNDER_SPEED}, cracking the ground over it.
     * {@code UNDER_FIX} ticks before it comes up the place is fixed: a disc {@code UNDER_RADIUS} wide and {@code FISSURES}
     * lanes out from it, which open {@code FISSURE_LATE} ticks after it does.
     */
    public static final float UNDER_ENTRY = 5, UNDER_RADIUS = 6.5F, FISSURE_HALF = 1.5F;
    public static final double UNDER_DEPTH = 17, UNDER_RISE = 19, UNDER_SPEED = .52, FISSURE_LONG = 21;
    public static final int UNDER_PLUNGE = 10, UNDER_SINK = 8, UNDER_RUN = 50, UNDER_FIX = 24, UNDER_UP = 9, UNDER_BREAKS = 4, FISSURES = 5, FISSURE_LATE = 9, UNDER_OUT = 18;
    public static final float OUTLAST_LEFT = 6;
    /** A low pressure ring (Wing Buffet and Rift Leap's shock): a jump clears it. */
    public static final double WAVE_SPEED = 1.35;
    public static final float WAVE_HEIGHT = .8F;
    /**
     * Wing Gale: three great beats ({@code GALE_BEAT} apart) into a cone ahead; everyone in it is shoved outward each tick
     * by {@code GALE_PUSH} and on each beat by {@code GALE_SHOVE}, pushes their own clients add to their steps
     * ({@code network/ImpulsePayload}), so they can lean into it; in the air the steady push is {@code GALE_AIR} of itself. Out of sight of its chest (behind a tower or a wall) the
     * wind misses you; crouching halves it.
     */
    public static final float GALE_RADIUS = 24, GALE_HALF = .78F;
    public static final double GALE_PUSH = .16, GALE_SHOVE = .55, GALE_AIR = .35;
    public static final int GALE_BEAT = 8, GALE_TICKS = 3 * GALE_BEAT;
    /**
     * Talon Snatch: from behind and above, it skims the lane through a fighter's spot {@code SNATCH_LOW} off the ground;
     * the first fighter within {@code SNATCH_RADIUS} of its talons is carried up for {@code SNATCH_CARRY} ticks and flung.
     * The caught fighter hangs {@code SNATCH_HANG} under the Dragon's position, on a carry seat
     * ({@code CarryGeometry.Hold.TALONS}), so every client places them under the Dragon it draws. For its first
     * {@code SNATCH_GRIP} ticks the talons hold fast; after that, crouching drops them free, lower than the throw would.
     */
    public static final double SNATCH_HANG = 2.4;
    public static final int SNATCH_GRIP = 6;
    public static final double SNATCH_RUN = 26, SNATCH_RISE = 9, SNATCH_LOW = 2.6, SNATCH_STRIP = 9, SNATCH_CLIMB = 13, SNATCH_FLING = 1.05, SNATCH_THROW = .9;
    public static final float SNATCH_RADIUS = 2.4F;
    public static final int SNATCH_APPROACH = 10, SNATCH_CARRY = 12;
    /**
     * Breath Maelstrom: a ring of {@code MAEL_SEATS} seats {@code MAEL_RADIUS} round the party, {@code MAEL_GAP} of them
     * left open; it circles once over {@code MAEL_CIRCLE} ticks breathing a pool into each, then the ring's centre bursts
     * {@code MAEL_BURST} ticks after it closes, on everyone within {@code MAEL_INNER} of it.
     */
    public static final int MAEL_SEATS = 12, MAEL_GAP = 2, MAEL_CIRCLE = 28, MAEL_BURST = 16;
    public static final double MAEL_RADIUS = 12, MAEL_ALT = 8;
    public static final float MAEL_INNER = 10.5F;
    /** Brood Spew: the wings leave its jaw over this many ticks after the windup. */
    public static final int SPEW_TICKS = 10;

    // ---- The brood: Riftwings ----
    /**
     * A Riftwing circles {@code WING_ORBIT} round and {@code WING_HEIGHT} over its fighter. Its spit's ring fills over
     * {@link #spitWindup}; the glob leaves its jaw {@code GLOB_FLIGHT} ticks before the ring fills and lands as it does,
     * bursting into a pool and hitting {@link #globDamage} within {@code GLOB_RADIUS}. It stalls {@code STALL_HEIGHT} over
     * the spot for {@code STALL_TICKS} (the window), then climbs for {@code CLIMB_TICKS}. One that lives {@code HOME_AFTER}
     * ticks flies home and mends {@code MEND_SHARE} of the Dragon's health within {@code HOME_REACH} of its head; with
     * nothing left to feed the Dragon (SealFight.mends) it falls apart instead.
     * <p>
     * Its speeds are a fighter's, not the Dragon's (the user, December 21, 2026: "way too fast and you cannot keep up with
     * them"): it flew at 18 blocks a second and hung in reach for half a second. A sprint is 5.6 blocks a second, and it
     * circles slower than that; {@code HOME_SPEED} only has to beat the Dragon's own hunting circle (11).
     */
    public static final float WING_HEALTH = 16, GLOB_RADIUS = 2.6F, MEND_SHARE = .02F, HOME_REACH = 4;
    public static final int GLOB_FLIGHT = 8, STALL_TICKS = 30, CLIMB_TICKS = 24, LAUNCH_TICKS = 24, LAUNCH_MOST = 60, FIRST_DIVE = 30, DIVE_STAGGER = 20, HOME_AFTER = 400;
    public static final double WING_ORBIT = 11, WING_HEIGHT = 11, STALL_HEIGHT = 3.5, WING_SPEED = .45, WING_ACCEL = .07, HOME_SPEED = .65, LAUNCH_SPEED = 1;
    /** How far round its circle it goes in a tick (radians): circling, and slower while it climbs back to it. */
    public static final float WING_TURN = .02F, CLIMB_TURN = .01F;
    /** A new wing's flight to its place takes a tick for every {@code LAUNCH_SPEED} blocks, within bounds: it came from the Dragon's jaw in under a second, however far off that was. */
    public static int launchTicks(double distance) { return (int) Math.clamp(Math.round(distance / LAUNCH_SPEED), LAUNCH_TICKS, LAUNCH_MOST); }
    /** The most wings gear from other mods adds to a spew (combat/BossGear); each adds one to it and two to the cap. */
    public static final int BROOD_GEAR_MAX = 2;
    /**
     * The brood grows with the party and with time (the user, December 18, 2026: "more ... coming out from the Ender
     * dragon with time, as there will be several players fighting it"): a spew is one wing more for every fighter past
     * the first, and each spew is one bigger than the last, up to {@code BROOD_SWELL_MAX} more; the sky holds two plus
     * three a fighter, never past {@code BROOD_MAX}.
     */
    public static final int BROOD_SWELL_MAX = 3, BROOD_MAX = 24;
    public static int broodCount(int phase, int fighters, int gear, int spews) {
        return (phase <= 1 ? 2 : 3) + Math.max(0, fighters - 1) + Math.clamp(gear, 0, BROOD_GEAR_MAX) + Math.clamp(spews, 0, BROOD_SWELL_MAX);
    }
    public static int broodCap(int fighters, int gear) { return Math.min(BROOD_MAX, 2 + 3 * Math.max(1, fighters) + 2 * Math.clamp(gear, 0, BROOD_GEAR_MAX)); }
    /** Ticks between spews, by phase: each spew comes 30 sooner than the last, down to three fifths of the first wait. */
    public static int broodCooldown(int phase, int spews) {
        int base = phase <= 1 ? 500 : phase == 2 ? 400 : 300;
        return Math.max(base * 3 / 5, base - 30 * Math.max(0, spews));
    }
    /** Once it has spewed, it sheds one wing from a wingtip this often between spews: sooner each phase and for a bigger party. */
    public static int shedEvery(int phase, int fighters) {
        int base = phase <= 1 ? 260 : phase == 2 ? 210 : 160;
        return Math.max(80, base * 4 / (3 + Math.max(1, fighters)));
    }
    /** Ticks between one wing's dives, by phase. */
    public static int diveCooldown(int phase) { return phase <= 1 ? 70 : phase == 2 ? 60 : 50; }
    /** A spit's windup: its ring fills over this (never under the 12-tick floor for an area mark). */
    public static int spitWindup(int phase) { return phase >= 3 ? 26 : 32; }
    /** How many wings may dive at once: two more for every three fighters past the first, one more in the last phase. */
    public static int divers(int fighters, int phase) { return 1 + Math.max(0, fighters - 1) * 2 / 3 + (phase >= 3 ? 1 : 0); }
    /** A new wing's first dive waits {@code DIVE_STAGGER} more for each earlier wing, up to this many (so a big brood never outlives its turn). */
    public static final int STAGGER_MAX = 6;
    public static float globDamage(int phase) { return 7 * (1 + .2F * (Math.max(1, phase) - 1)); }

    // ---- Gear never trivialises it ----
    /** 30% of every blow is the Seal's fracture, which no armour stops; heavy blows also take 5% of your maximum health. */
    public static final float PIERCE = .3F, HEAVY_SHARE = .05F;

    // ---- Moves ----
    /** The Unmaking's windup. */
    public static final int UNMAKING_WINDUP = 70;
    /**
     * Every move: its windup at the first phase (the opening pose and signal; the mark fills over it, plus
     * {@link #travel}), its rest before the next, and whether it is cast in the air.
     */
    public enum Move {
        RIFTDIVE(26, 10, true), BREATH(30, 10, true), STARFALL(24, 8, true), HARPOON(14, 6, true), DESCENT(28, 6, true),
        BITE(10, 4, false), TAIL(16, 6, false), BUFFET(18, 6, false), SCORCH(22, 8, false), RUSH(20, 8, false),
        ROAR(26, 8, false), LEAP(20, 8, false), TAKEOFF(14, 10, false), UNMAKING(70, 20, false),
        // December 2026: the brood and three moves of the redesign (appended: ordinals go over the network).
        /** Brood Spew, cast in the air or on the ground. */
        BROOD(28, 8, true), GALE(22, 8, false), SNATCH(24, 8, true), MAELSTROM(30, 10, true),
        // The rebuild of December 22, 2026.
        SWEEP(30, 10, false), UNDERTOW(18, 10, true),
        /** Spire Swoop: low over the top of a pillar somebody is on (SpireGeometry, December 24, 2026). */
        SWOOP(30, 10, true);
        public final int windup, rest;
        public final boolean air;
        Move(int windup, int rest, boolean air) { this.windup = windup; this.rest = rest; this.air = air; }
        public static Move byId(int id) { return id < 0 || id >= values().length ? null : values()[id]; }
    }
    /** How long after its windup a move's hit lands: the mark fills over windup plus this. */
    public static int travel(Move move) {
        return switch (move) { case RIFTDIVE -> DIVE_APPROACH; case SWOOP -> SpireGeometry.SWOOP_APPROACH; case DESCENT -> LAND_DROP; case STARFALL -> SHARD_FLIGHT; case LEAP -> LEAP_TICKS; case SNATCH -> SNATCH_APPROACH; case UNDERTOW -> UNDER_PLUNGE; case MAELSTROM -> MAEL_CIRCLE; default -> 0; };
    }
    /** How long the strike runs (the live beat), for the poses. */
    public static int strike(Move move) {
        return switch (move) {
            case BITE -> 3; case TAIL -> 4; case BUFFET -> 3; case SCORCH -> 8; case RUSH -> RUSH_TICKS; case ROAR -> 6;
            case LEAP -> LEAP_TICKS; case TAKEOFF -> 8; case RIFTDIVE -> DIVE_APPROACH + DIVE_PULLOUT; case BREATH -> RUN_TICKS;
            case STARFALL -> SHARD_FLIGHT; case HARPOON -> 4; case DESCENT -> LAND_DROP; case UNMAKING -> UNMAKING_TURN;
            case BROOD -> SPEW_TICKS; case GALE -> GALE_TICKS; case SNATCH -> SNATCH_APPROACH + SNATCH_CARRY; case MAELSTROM -> MAEL_CIRCLE;
            case SWEEP -> SWEEP_ALL; case UNDERTOW -> UNDER_PLUNGE + UNDER_SINK + UNDER_RUN + UNDER_UP + UNDER_OUT; case SWOOP -> SpireGeometry.SWOOP_APPROACH + SpireGeometry.SWOOP_PULLOUT;
        };
    }
    /** The end pose: the strike held before the window opens (four ticks at least; five on the bite, a bait). */
    public static int hold(Move move) {
        return switch (move) { case BITE -> 5; case SCORCH, ROAR, DESCENT, GALE -> 8; case TAKEOFF -> 0; case BREATH -> 4; case UNMAKING -> 20; default -> 6; };
    }
    /** The shortest a move's windup may run however fast it gets: 8 ticks for the bite, 10 for the harpoon, 12 with an area mark. */
    public static int floor(Move move) { return move == Move.BITE ? 8 : move == Move.HARPOON ? 10 : 12; }
    public static boolean feintable(Move move) {
        return move == Move.BITE || move == Move.TAIL || move == Move.RUSH || move == Move.RIFTDIVE || move == Move.LEAP || move == Move.SNATCH;
    }
    /**
     * One cast's windup: shorter each phase, longer against weaker parties, and from the second phase every third cast
     * of a feintable move (in the last phase every other one) holds its opening pose half again as long. Never under
     * {@link #floor}.
     */
    public static int castWindup(Move move, int phase, int cast, float partyAverage) {
        float scale = phase <= 1 ? 1 : phase == 2 ? .82F : .68F;
        if (feint(move, phase, cast)) scale *= 1.45F;
        scale *= BossScaling.windupScale(partyAverage);
        return Math.max(floor(move), Math.round(move.windup * scale));
    }
    public static boolean feint(Move move, int phase, int cast) { return feintable(move) && (phase == 2 && cast % 3 == 2 || phase >= 3 && cast % 2 == 1); }
    public static boolean heavy(Move move) {
        return move == Move.RIFTDIVE || move == Move.DESCENT || move == Move.RUSH || move == Move.LEAP || move == Move.UNMAKING || move == Move.TAIL
                || move == Move.SNATCH || move == Move.MAELSTROM || move == Move.UNDERTOW;
    }
    /** What each move does before armour, at the first phase; 20% more each phase. */
    public static float damage(Move move, int phase) {
        float base = switch (move) {
            case BITE -> 14; case TAIL -> 16; case BUFFET -> 12; case SCORCH -> 13; case RUSH -> 18; case ROAR -> 7; case LEAP -> 19;
            case TAKEOFF -> 11; case RIFTDIVE -> 19; case BREATH -> 14; case STARFALL -> 11; case HARPOON -> 10; case DESCENT -> 20; case UNMAKING -> 26;
            case BROOD -> 0; case GALE -> 5; case SNATCH -> 15; case MAELSTROM -> 18; case SWEEP -> 14; case UNDERTOW -> 17; case SWOOP -> 15;
        };
        return base * (1 + .2F * (Math.max(1, phase) - 1));
    }
    /** A burning pool's bite every half second. */
    public static float poolDamage(int phase) { return phase >= 3 ? 5 : 4; }
    /** Moves that drink from a knot while they wind up, from the second phase (the room weapon). */
    public static boolean feeds(Move move, int phase) {
        return phase >= 2 && (move == Move.BREATH || move == Move.UNMAKING || move == Move.LEAP || move == Move.MAELSTROM || move == Move.UNDERTOW || phase == 2 && move == Move.RIFTDIVE);
    }
    /** Moves a charged hit can't break. */
    public static boolean committed(Move move) { return move == Move.DESCENT || move == Move.TAKEOFF || move == Move.UNMAKING || move == Move.MAELSTROM || move == Move.UNDERTOW; }

    // ---- Locks ----
    /**
     * What each phase asks: the Seal, Starfall and reach; reach, the feeding knot and Riftbrand; The Unmaking, the star and
     * the knot. Its brood (too many bodies) is in every phase.
     */
    public static BossLocks.Lock[] locks(int phase) {
        return switch (Math.max(1, Math.min(3, phase))) {
            case 1 -> new BossLocks.Lock[]{BossLocks.Lock.SHIELD, BossLocks.Lock.PROJECTILES, BossLocks.Lock.OUT_OF_REACH, BossLocks.Lock.BODIES};
            case 2 -> new BossLocks.Lock[]{BossLocks.Lock.OUT_OF_REACH, BossLocks.Lock.ROOM_WEAPON, BossLocks.Lock.CURSE, BossLocks.Lock.BODIES};
            default -> new BossLocks.Lock[]{BossLocks.Lock.UNBLOCKABLE, BossLocks.Lock.WEAK_POINT, BossLocks.Lock.ROOM_WEAPON, BossLocks.Lock.BODIES};
        };
    }
    /** The top of each phase's health: nothing it mends lifts it back into a beaten phase. */
    public static float phaseTop(int phase) { return phase <= 1 ? 1 : phase == 2 ? 2 / 3F : 1 / 3F; }

    // ---- Chains: what it does next, by where its focus stands (never dice) ----
    /** In the air: a chain of air moves, the harpoon first for anyone up high. */
    public static Move[] airChain(int phase, int turn, boolean high) {
        boolean odd = Math.floorMod(turn, 2) == 1;
        if (high) return odd ? new Move[]{Move.HARPOON, Move.STARFALL} : new Move[]{Move.HARPOON, Move.RIFTDIVE};
        if (phase <= 1) return odd ? new Move[]{Move.STARFALL, Move.RIFTDIVE} : new Move[]{Move.BREATH, Move.STARFALL};
        return switch (Math.floorMod(turn, 4)) {
            case 0 -> new Move[]{Move.STARFALL, Move.MAELSTROM, Move.RIFTDIVE};
            case 1 -> new Move[]{Move.UNDERTOW, Move.SNATCH, Move.BREATH};
            case 2 -> new Move[]{Move.BREATH, Move.SNATCH, Move.STARFALL};
            default -> new Move[]{Move.UNDERTOW, Move.MAELSTROM, Move.SNATCH};
        };
    }
    /** On the ground: close (under 9), mid (to 18), far, or up high. */
    public static Move[] groundChain(int phase, int turn, double distance, boolean high) {
        boolean odd = Math.floorMod(turn, 2) == 1;
        if (high) return phase >= 3 ? new Move[]{Move.HARPOON, Move.LEAP} : new Move[]{Move.HARPOON, Move.RUSH};
        if (distance < 9) return switch (phase) {
            case 1 -> odd ? new Move[]{Move.BITE, Move.TAIL, Move.SWEEP} : new Move[]{Move.BUFFET, Move.BITE};
            case 2 -> odd ? new Move[]{Move.BITE, Move.SCORCH, Move.TAIL} : new Move[]{Move.TAIL, Move.BITE, Move.GALE};
            default -> odd ? new Move[]{Move.BITE, Move.TAIL, Move.GALE, Move.ROAR} : new Move[]{Move.TAIL, Move.BITE, Move.SCORCH, Move.BUFFET};
        };
        if (distance < 18) return switch (phase) {
            case 1 -> odd ? new Move[]{Move.SWEEP, Move.RUSH} : new Move[]{Move.RUSH, Move.BITE};
            case 2 -> odd ? new Move[]{Move.GALE, Move.SCORCH, Move.RUSH} : new Move[]{Move.RUSH, Move.SCORCH, Move.BITE};
            default -> odd ? new Move[]{Move.GALE, Move.LEAP, Move.BITE} : new Move[]{Move.RUSH, Move.BITE, Move.TAIL};
        };
        return switch (phase) {
            case 1 -> odd ? new Move[]{Move.RUSH, Move.BITE} : new Move[]{Move.RUSH, Move.TAIL};
            case 2 -> odd ? new Move[]{Move.RUSH, Move.SCORCH} : new Move[]{Move.RUSH, Move.BITE, Move.GALE};
            default -> odd ? new Move[]{Move.LEAP, Move.BITE, Move.TAIL} : new Move[]{Move.LEAP, Move.GALE, Move.SCORCH, Move.ROAR};
        };
    }

    // ---- Shapes on the ground ----
    /** The Dragon's forward direction for a yaw, as vanilla flies it. */
    public static Vec3 forward(float yaw) { return EndGeometry.forward(yaw); }
    public static float yaw(Vec3 direction) { return EndGeometry.yaw(direction); }
    /** Its chest, where the Seal's rings orbit and the star opens: the body part's centre. */
    public static Vec3 chest(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) { return body(dragon).getBoundingBox().getCenter(); }
    /** The native body's chest part (vanilla keeps the field private; the parts list holds it by name). */
    public static net.minecraft.world.entity.boss.EnderDragonPart body(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
        for (var part : dragon.getSubEntities()) if ("body".equals(part.name)) return part;
        return dragon.getSubEntities()[2];
    }
}
