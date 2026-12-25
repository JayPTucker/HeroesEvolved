package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared sizes and body anchors for electrokinesis. */
public final class ElectroGeometry {
    public static final int STRIKE_DELAY = 16, SURGE_TICKS = 30, SCAR_TICKS = 80, ORB_PRIME = 6;
    public static final double STRIKE_RADIUS = 3.5, RIDE_RADIUS = 1.15, SCAR_RADIUS = .9;
    /** Ride the Lightning runs along the ground: it follows a drop this deep, and stops at the edge of a deeper one. */
    public static final double RIDE_DROP = 4.5;

    // ------------------------------------------------------------------
    // The circuit (electro/Circuit): who is on the line, and what its closing does
    // ------------------------------------------------------------------

    /** Two neighbours further apart than this snap the line between them; its wielder may stand this far from the nearest end. */
    public static final double LINE_REACH = 16, LEASH = 40;
    /** How long the white front takes to run the whole line after the hand goes down: everything on it is struck on this tick. */
    public static final int CLOSE_FRONT = 2;
    /** The most bodies and things one line runs through. */
    public static final int MOST_POSTS = 16;
    /** Turns wound round one foe stop counting here. */
    public static final int MOST_TURNS = 4;
    /** Rungs carried: three at Level 1, five at 10, seven at 20. One not on a line is home again after RUNG_HOME ticks. */
    public static int rungs(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }
    public static final int RUNG_HOME = 60;
    /** What one bolt does, before the wielder's Level: the rest of it is in the closing. */
    public static final double BOLT = 3.6, KNOT = 2.4;
    /** The Forge Energy that hits like one more foe on the line, and the most one closing takes. */
    public static final int RF_A_FOE = 10_000, RF_MOST = 40_000;
    /** What a closing does to a foe wound {@code turns} times, with {@code load} turns (and batteries) on the whole line. */
    public static double closing(double load, int turns) { return 1.2 * (2 + load) * (1 + .25 * (Math.min(turns, MOST_TURNS) - 1)); }
    /** How much of Arc Flash each foe a closing strikes fills, how far it reaches, the longest it can be held, and the fuse it blows. */
    public static final double FLASH_FED = .08, FLASH_REACH = 12;
    public static final int FLASH_LONGEST = 320, FUSE = 40;
    /** Dead Short: the hand meets the floor on this tick, and how long the circuit can be kept closed. */
    public static final int PALM_DOWN = 4, KEPT = 60;
    /** High Wire: how far a line is thrown at Level 1 and at 20, how fast it carries you, and along real metal (a sprint is .28). */
    public static final double WIRE_NEAR = 24, WIRE_FAR = 48, WIRE_SPEED = .56, RAIL_SPEED = .84;
    public static double wire(int level) { return WIRE_NEAR + (WIRE_FAR - WIRE_NEAR) * Math.clamp((level - 1) / 19.0, 0, 1); }

    /**
     * Ride the Lightning held (electro/LivingBolt): how fast the bolt goes, in blocks a tick (a sprint is .28), how long it can
     * be held at Level 6 and at 20, and how long it takes to be somebody again.
     */
    public static final double BOLT_SPEED = 1.9;
    public static final int BOLT_LEAST = 30, BOLT_MOST = 60, REFORMED = 9;
    public static int boltTicks(int level) { return (int) Math.round(BOLT_LEAST + (BOLT_MOST - BOLT_LEAST) * Math.clamp((level - 6) / 14.0, 0, 1)); }

    // ------------------------------------------------------------------
    // The lightning language (ElectroArt.bolt): every bolt is a stepped leader that feels its way to its mark, a return
    // stroke that lights the whole channel at once, dart leaders that re-strike it, and an afterglow. The server lands
    // its hits on these ticks (AGENTS.md, "The server and the drawing share their numbers").
    // ------------------------------------------------------------------

    /** A hand bolt's leader takes LEADER_TICKS to reach what it hits; the return stroke, and the hit, land then. */
    public static final int LEADER_TICKS = 2;
    /** Each hop of Chain Lightning is a dart leader that dances on to the next body HOP_GAP ticks after the last landed. */
    public static final int HOP_GAP = 2;
    /** A channel re-strikes RESTRIKES times, RESTRIKE_GAP ticks apart, each dimmer than the last and never branched. */
    public static final int RESTRIKES = 2, RESTRIKE_GAP = 2;
    /** An orb that lashed nothing flies home to the hand over ORB_HOME ticks. */
    public static final int ORB_HOME = 10;
    /** Live Current stays on a body this far off the aim (the cosine of the angle) before it looks for another. */
    public static final double TETHER_HOLD = .55;

    /** The tick Chain Lightning's hop {@code hop} lands after the release (0: the first body). */
    public static int hopLands(int hop) { return LEADER_TICKS + hop * HOP_GAP; }
    /** Ball Lightning: ticks from the press until the orb leaves the hand, slung sidearm (the arm's beat is {@code ElectroMotion.SLUNG}). */
    public static final int SLING = 6;

    // ------------------------------------------------------------------
    // Surges through metal (Trello #233): the server's hits and the drawn crawl run on these
    // ------------------------------------------------------------------

    /** How many blocks of metal the surge crosses a tick, and how long a link's crawl takes to reach its block. */
    public static final int SURGE_BLOCKS_PER_TICK = 3, SURGE_CRAWL = 3;
    /** The most metal one surge runs through, and how far from where it entered. */
    public static final int SURGE_MOST_BLOCKS = 64, SURGE_REACH = 24;
    /** A surge carries this share of the hit's damage, losing SURGE_LOSS a block of metal, never under SURGE_FLOOR of it. */
    public static final float SURGE_SHARE = .6F, SURGE_LOSS = .02F, SURGE_FLOOR = .5F;
    /** The most bodies one surge shocks, and how long before the same body can be shocked by a surge again. */
    public static final int SURGE_MOST_HITS = 10, SURGE_GAP = 10;
    /**
     * Water conducts too (Trello #272): current spreads through all the water connected to where it went in, out to
     * {@link #WATER_REACH} blocks (searched {@link #WATER_MOST_BLOCKS} water blocks at most: a full ocean hemisphere of
     * that radius), at the metal's pace and share. A caster in the same water takes {@link #JOLT_SHARE} of what reaches
     * them, at most once every {@link #JOLT_GAP} ticks, however many ways the current comes back.
     */
    public static final int WATER_REACH = 24, WATER_MOST_BLOCKS = 30_000, JOLT_GAP = 20;
    public static final float JOLT_SHARE = .5F;

    /** The tick a surge reaches the metal {@code depth} blocks from where it entered (0: the block it entered). */
    public static int surgeArrives(int depth) { return depth / SURGE_BLOCKS_PER_TICK + SURGE_CRAWL; }

    // ------------------------------------------------------------------
    // The tree actives of December 2026 (electro/OppositesAttract, CircuitBreaker, BlueJet): the server lands every beat
    // on these ticks and ElectroArt draws on the same ones
    // ------------------------------------------------------------------

    /** Opposites Attract: how far either charge reaches, and how long the first waits for its opposite. */
    public static final double POLE_RANGE = 20;
    public static final int POLE_WINDOW = 80;
    /** The pull takes POLE_PULL ticks; the two meet, and the shock lands, on its last. A charge mark is re-sent this often. */
    public static final int POLE_PULL = 6, POLE_RESEND = 10;
    /** How hard the two charges meet: 3 + level to each. */
    public static float poleDamage(int tier) { return 3 + tier; }

    /** Circuit Breaker: how long it stays closed, how far from you a friend it covers may stand, how far the current runs back. */
    public static final int BREAKER_TICKS = 30;
    public static final double BREAKER_REACH = 4, BREAKER_RETURN = 16;
    /** What the current that runs back into the attacker deals: 4 + level. */
    public static float breakerDamage(int tier) { return 4 + tier; }
    /** The most rungs a grounded blow brings home. */
    public static final int BREAKER_MOST_RUNGS = 3;

    /** Blue Jet: how high the jet throws you (at least JET_LEAST, or there is no room), and how long you may hang there. */
    public static final double JET_HEIGHT = 8, JET_LEAST = 1.5;
    public static final int JET_WINDOW = 40;
    /**
     * The dive: how far it can be aimed, how long its leader takes to step down to the spot (you arrive with the return
     * stroke, and the strike lands, on that tick: the palm is driven down by {@code ElectroMotion.DRIVEN}) and how wide
     * the strike is.
     */
    public static final double DIVE_RANGE = 20, DIVE_RADIUS = 3;
    public static final int DIVE_TICKS = 6;
    /** The dive's strike: 4 + level. */
    public static float diveDamage(int tier) { return 4 + tier; }

    /** The surge's damage {@code depth} blocks along the metal, from a hit of {@code damage}. */
    public static float surgeDamage(float damage, int depth) {
        return damage * SURGE_SHARE * Math.max(SURGE_FLOOR, 1 - SURGE_LOSS * depth);
    }

    private ElectroGeometry() {}

    public static Vec3 hand(Player player, float partial, double reach) {
        return BodyAnchors.mainShoulder(player, partial, true).add(player.getViewVector(partial).scale(reach));
    }

    /** Where a cast leaves the body of anyone who isn't a player (a gifted mob, Peter, Sylar): in front of the chest, as {@code MobMoves.hand} has it. */
    public static Vec3 palm(LivingEntity body, float partial) {
        return body.getEyePosition(partial).add(level(body.getViewVector(partial), body.getYRot()).scale(.5)).subtract(0, .45, 0);
    }

    public static Vec3 chest(Vec3 feet) { return feet.add(0, 1.17, 0); }

    // ------------------------------------------------------------------
    // Lightning style: strikes from the fists, a clap, a slam, and dodges as a bolt
    // ------------------------------------------------------------------

    /** A spark's reach, and how far off the aim line it still finds a body (lightning seeks the nearest conductor). */
    public static final double SPARK_REACH = 12, SPARK_SEEK = 1.3;
    /** Thunderclap's cone (reach, and half its angle in degrees) and Grounding Strike's ring. */
    public static final double CLAP_REACH = 6, CLAP_HALF_ANGLE = 40, GROUND_RADIUS = 4.5;
    /** A spark's leader reaches its end in SPARK_FLIGHT ticks; the clap's fan opens over CLAP_OPEN. */
    public static final float SPARK_FLIGHT = 2, CLAP_OPEN = 4;
    /** An Arc Step and a Flashback each push this long; the static a Flashback leaves bursts FLASHBACK_FUSE ticks later. */
    public static final int STEP_TICKS = 3, FLASHBACK_FUSE = 12;
    /** The line an Arc Step leaves, at chest height: how long it hums there, and how near it a foe has to pass. */
    public static final int TRIP_STAYS = 60;
    public static final double TRIP_NEAR = .75;
    /** How far the static a Flashback leaves behind reaches when it bursts. */
    public static final double FLASHBACK_RADIUS = 2.5;
    /** Scale added to a spark that Ground Out loaded, so it draws as a chain. */
    public static final float CHAINED = 4;

    /** A fist reaching along the look: {@code main} for the main arm (the rear, cross hand), otherwise the lead. */
    public static Vec3 fist(LivingEntity player, float partial, boolean main) {
        return BodyAnchors.mainShoulder(player, partial, main).add(player.getViewVector(partial).scale(.66));
    }

    /** Where the palms meet for a Thunderclap: a forearm in front of the chest. */
    public static Vec3 clap(Player player, float partial, Vec3 forward) {
        return player.getPosition(partial).add(0, player.isCrouching() ? 1.0 : 1.22, 0).add(forward.scale(.55));
    }

    /** The horizontal aim, falling back to the body's facing when looking straight up or down. */
    public static Vec3 level(Vec3 look, float yaw) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() > 1e-4) return flat.normalize();
        double radians = Math.toRadians(yaw);
        return new Vec3(-Math.sin(radians), 0, Math.cos(radians));
    }

    /** True if {@code point} lies in the clap's horizontal cone of {@code reach} and {@code halfAngle} round {@code forward}. */
    public static boolean inCone(Vec3 origin, Vec3 forward, double reach, double halfAngle, Vec3 point) {
        Vec3 delta = point.subtract(origin).multiply(1, 0, 1);
        double distance = delta.length();
        if (distance > reach) return false;
        return distance < .7 || delta.scale(1 / distance).dot(forward) >= Math.cos(Math.toRadians(halfAngle));
    }

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        show(level, piece, from, to, size, bound, 0);
    }

    /** Draws {@code piece} {@code delay} ticks from now (the client waits at most 200). Its seed is random. */
    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound, int delay) {
        SetPiecePayload.send(level, piece, from, to, (float) size, bound, delay);
    }

    /**
     * Draws {@code piece} now with the seed {@code seed}, for art that reads the seed as data (a miss, a hop's number, the
     * body a tether holds). Never pass such a value to {@link #show(ServerLevel, Piece, Vec3, Vec3, double, Entity, int)}:
     * its last argument is a delay, and an entity's id there once held every Live Current tether back ten seconds.
     */
    public static void seeded(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound, int seed) {
        SetPiecePayload.sendSeeded(level, piece, from, to, (float) size, bound, 0, seed);
    }
}
