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
    public static final int STORM_WARNING = 12, COLLAPSE_WARNING = 8, SUN_FLIGHT = 9, MINE_WARNING = 8;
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
    // The tree's actives of December 2026 (pyro/Flashover, SearingGlare, Wingbeat)
    // ------------------------------------------------------------------

    /** Flashover: how far it finds burning foes, how many it marks, and each ring's radius. */
    public static final double FLASHOVER_RANGE = 16, FLASHOVER_RADIUS = 2;
    /**
     * Flashover's warning, in ticks: the arms sweep open on it ({@code PyroMotion.SWEPT}) and every ring bursts on it.
     * The ember thrown from the hand reaches its ring by {@code FLASHOVER_THROWN}.
     */
    public static final int FLASHOVER_SPOTS = 8, FLASHOVER_WARNING = 12, FLASHOVER_BURN_BONUS = 4, FLASHOVER_BURN = 3;
    public static final float FLASHOVER_THROWN = 4;

    /** Searing Glare: its reach, the cone's half-angle in degrees, and how squarely a foe must face you (a dot). */
    public static final double GLARE_REACH = 12, GLARE_HALF_ANGLE = 55, GLARE_FACING = .2;
    /**
     * Searing Glare's windup (cupped palms feeding a point of fire, then thrown open {@code GLARE_OPEN} ticks before the
     * flash), how long a creature stays lost (a boss {@code GLARE_BOSS}), and its burn in seconds.
     */
    public static final int GLARE_WINDUP = 8, GLARE_OPEN = 2, GLARE_LOST = 60, GLARE_BOSS = 20, GLARE_BURN = 2;

    /** Wingbeat: the first beat's lift and forward push, the second's, the ring's radius, Pillar of Flame's extra lift. */
    public static final double WING_LIFT = .95, WING_PUSH = .3, WING_AGAIN_LIFT = .7, WING_AGAIN_PUSH = .6, WING_RADIUS = 3.5,
            WING_PILLAR = 1.2;
    /**
     * Wingbeat's ring bursts {@code WING_WARNING} ticks after the beat; the drift (and the second beat's window) lasts
     * {@code WING_DRIFT}; the ground is looked for up to {@code WING_GROUND} blocks below; the burn is in seconds.
     */
    public static final int WING_WARNING = 8, WING_DRIFT = 50, WING_GROUND = 6, WING_BURN = 3;

    /** A Flashover ring: 2 + tier, plus a point for each second the foe had left to burn, up to four. */
    public static float flashoverDamage(int tier, int fireTicks) {
        return 2 + tier + Math.min(FLASHOVER_BURN_BONUS, Math.max(0, fireTicks) / 20);
    }

    public static float glareDamage(int tier) { return 2 + .5F * tier; }

    public static float wingDamage(int tier) { return 2 + .5F * tier; }

    /** Whether {@code point} lies in Searing Glare's cone from {@code origin} along {@code aim} (a unit vector). */
    public static boolean inGlare(Vec3 origin, Vec3 aim, Vec3 point, double slack) {
        Vec3 delta = point.subtract(origin);
        double distance = delta.length();
        if (distance > GLARE_REACH + slack) return false;
        return distance < 1 || delta.scale(1 / distance).dot(aim) >= Math.cos(Math.toRadians(GLARE_HALF_ANGLE));
    }

    /** Whether a creature whose eyes are at {@code eye}, looking along {@code look}, faces {@code light}. */
    public static boolean facing(Vec3 eye, Vec3 look, Vec3 light) {
        Vec3 toward = light.subtract(eye);
        return toward.lengthSqr() < 1e-4 || look.normalize().dot(toward.normalize()) > GLARE_FACING;
    }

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
