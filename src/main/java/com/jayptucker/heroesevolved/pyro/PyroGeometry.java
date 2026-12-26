package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Shared fire shapes and anchors for gameplay and rendering. */
public final class PyroGeometry {
    public static final double BREATH_SLOPE = .51;
    public static final int STORM_WARNING = 12, SUN_FLIGHT = 9, MINE_WARNING = 8;
    public static final float BLUE_SCALE = 32;

    private PyroGeometry() {}

    public static Vec3 castingHand(Player player, float partial) {
        return hand(player, partial, true);
    }

    // ------------------------------------------------------------------
    // Firebending: strikes from the fists and feet, and jet dodges
    // ------------------------------------------------------------------

    /** Reach of a jab or cross, the roundhouse's crescent, the flip kick's arc and the sweep kick's ring. */
    public static final double JAB_REACH = 16, KICK_REACH = 7, FLIP_REACH = 5, SWEEP_RADIUS = 4;
    /** Half the roundhouse's crescent and the flip kick's arc, in degrees either side of the aim. */
    public static final double KICK_HALF_ANGLE = 55, FLIP_HALF_ANGLE = 45;
    /** A jab fills this many ticks reaching its end; the kick's crescent opens to full reach over KICK_OPEN. */
    public static final float JAB_FLIGHT = 3, KICK_OPEN = 6;
    /** A sweep kick's ring reaches its edge in SWEEP_OPEN ticks; the body turns once over SWEEP_SPIN. */
    public static final float SWEEP_OPEN = 7, SWEEP_SPIN = 8;
    /** A jet step pushes this long; the backflip turns once over FLIP_SPIN ticks. */
    public static final int STEP_TICKS = 4, FLIP_SPIN = 11;
    /** Scale added to a jab for a Counterflame-loaded fist (as BLUE_SCALE is for blue fire). */
    public static final float BLAZING = 2;

    // ------------------------------------------------------------------
    // Fire needs air (pyro/Embers): dark, blue, out, and the burst
    // ------------------------------------------------------------------

    /** How long a dark foe keeps: its cracks turn blue at {@code BLUE}, and it is out at {@code OUT}. White Heat's are the second two. */
    public static final int BLUE = 60, OUT = 100, WHITE_BLUE = 40, WHITE_OUT = 160, BOSS_OUT = 40, COAL_OUT = 1200;
    /** A backdraft's radius, how far it drags air in from (Flashpoint: further), and the ticks between two links of a chain. */
    public static final double BURST_RADIUS = 2, DRAG = 5, DRAG_FAR = 8;
    public static final int LINK = 10;
    /** What a fist sets alight burns three seconds, and its burst is a third of a spear's. */
    public static final int FIST_FIRE = 60;
    public static final double FIST_BURST = .33, FIST_REACH = .8;
    /** A burst throws its owner when they're this near it: about six blocks, ten when they jump as it goes off. */
    public static final double THROWN_FROM = 4, THROW = .78, THROW_JUMPED = 1.05;
    /** A player who has gone dark pats it out by sneaking still for this long. */
    public static final int PAT_OUT = 20;

    /** Bars in the ribs: how many fires a pyrokinetic of {@code level} can hold dark. */
    public static int ribs(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    /** What a burst does to the one it comes out of: 5, and a little for each second of burning that was put out. */
    public static double burst(int fireTicks) { return 5 + .6 * Math.min(6, Math.max(0, fireTicks) / 20.0); }

    /** Runaway: how long until it is out by itself, and the shortest anyone is Out of Puff. A friend beside them this long ends it. */
    public static final int RUNAWAY_LONGEST = 320, PUFFED = 40, BREATH_BACK = 20;

    // ---- The five moves

    /** Cinder Spear: how far a bolt flies in a tick, how long it is drawn, and how much one can grow. */
    public static final double BOLT_SPEED = 16;
    public static final int FORGE = 24, SNATCH = 24;
    /** Dragon's Breath: a puff's reach (Long Draught's), the cone's from the first to the last, and the breath in. */
    public static final double PUFF = 6, LONG_PUFF = 24, CONE = 6, CONE_LONGEST = 10, INHALE = 10, INHALE_ROUND = 8;
    public static final int BREATH_LONGEST = 100, INHALE_TICKS = 14, INHALE_LONGEST = 60;
    /** Firestorm: the ring, the ring climbed into walls, how long it stands, when the air inside runs short; the hoop. */
    public static final double RING = 2, WALLS = 3.2, HOOP = 1.1;
    public static final int RING_STANDS = 110, AIRLESS = 40, LID = 8, HOOP_ROLLS = 44;
    /** Sunfall: the small sun, the charged one, how far it drinks fire from, the black sun's reach and how long it hangs. */
    public static final double SUN = 4, SUN_GROWN = 8, DRINKS = 16, BLACK_SUN = 6;
    public static final int SUN_CHARGE = 50, BLACK_HANGS = 90, BLACK_STAYS = 100;
    /** The seed of a piece whose fire is dark (a sun, a bird, a mine). */
    public static final int DARK = 1;

    /** Flashover: how far it finds burning foes, how many, and how long after they go dark they open. */
    public static final double FLASHOVER_RANGE = 16;
    public static final int FLASHOVER_SPOTS = 8, FLASHOVER_WARNING = 12;

    /** Wingbeat: the first beat's lift and forward push, the second's, the ring's radius. */
    public static final double WING_LIFT = .95, WING_PUSH = .3, WING_AGAIN_LIFT = .7, WING_AGAIN_PUSH = .6, WING_RADIUS = 3.5;

    /**
     * Wingbeat's ring bursts {@code WING_WARNING} ticks after the beat; the drift (and the second beat's window) lasts
     * {@code WING_DRIFT}; the ground is looked for up to {@code WING_GROUND} blocks below; the burn is in seconds.
     */
    public static final int WING_WARNING = 8, WING_DRIFT = 50, WING_GROUND = 6, WING_BURN = 3;

    public static float wingDamage(int tier) { return 2 + .5F * tier; }

    /** A hand reaching along the look: {@code main} for the main arm, otherwise the other one. */
    public static Vec3 hand(Player player, float partial, boolean main) {
        return BodyAnchors.mainShoulder(player, partial, main).add(player.getViewVector(partial).scale(.64));
    }

    /** Hip height, where a kicked crescent leaves the body. */
    public static Vec3 hip(Player player, float partial) {
        return player.getPosition(partial).add(0, player.isCrouching() ? .55 : .85, 0);
    }

    /** The horizontal aim, falling back to the body's facing when looking straight up or down. */
    public static Vec3 level(Vec3 look, float yaw) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() > 1e-4) return flat.normalize();
        double radians = Math.toRadians(yaw);
        return new Vec3(-Math.sin(radians), 0, Math.cos(radians));
    }

    /** True if {@code point} lies in a horizontal crescent of {@code reach} and {@code halfAngle} round {@code forward}. */
    public static boolean inCrescent(Vec3 origin, Vec3 forward, double reach, double halfAngle, Vec3 point) {
        Vec3 delta = point.subtract(origin).multiply(1, 0, 1);
        double distance = delta.length();
        if (distance > reach) return false;
        return distance < .8 || delta.scale(1 / distance).dot(forward) >= Math.cos(Math.toRadians(halfAngle));
    }

    public static Vec3 breathOrigin(Player player, float partial) {
        return player.getEyePosition(partial).add(0, -.17, 0).add(player.getViewVector(partial).scale(.34));
    }

    public static void show(ServerLevel level, Piece piece, Vec3 start, Vec3 end, double size, boolean blue, Entity bound) {
        SetPiecePayload.send(level, piece, start, end, (float) size + (blue ? BLUE_SCALE : 0), bound);
    }

    public static void showPrivate(ServerPlayer player, Piece piece, Vec3 at, double size, boolean blue) {
        PacketDistributor.sendToPlayer(player, new SetPiecePayload(piece.ordinal(), at, at,
                (float) size + (blue ? BLUE_SCALE : 0), -1, player.getRandom().nextInt(), 0));
    }
}
