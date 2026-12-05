package com.jayptucker.heroesevolved.flight;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared by the rendered flight pose and its server-side particle anchors. */
public final class FlightVisualGeometry {
    public static final double PIVOT_HEIGHT = 0.9D;
    private static final double FOOT_HEIGHT = 0.05D;
    /** Skyhook on a foe ({@link SkyhookLift}): how far above the catch it is carried before the spin. */
    public static final double SKYHOOK_LIFT_HEIGHT = 48;
    /** How long the spin lasts before the throw; the drawing's turn ends on the tick the server lets go. */
    public static final int SKYHOOK_SPIN_TICKS = 16;
    /** The throw leaves along one of this many directions, sent to the drawing as an index. */
    public static final int SKYHOOK_DIRECTIONS = 64;

    private FlightVisualGeometry() {
    }

    public static float yaw(Player player, boolean cycloneActive, float partialTick) {
        Vec3 velocity = ownsMotion(player) ? player.getDeltaMovement() : steps(player);
        if (cycloneActive && velocity.horizontalDistanceSqr() >= 0.01D) {
            return (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
        }
        return Mth.rotLerp(partialTick, player.yRotO, player.getYRot());
    }

    public static float pitch(Player player, float partialTick) {
        return Mth.lerp(partialTick, player.xRotO, player.getXRot());
    }

    public static Vec3 direction(Player player, boolean cycloneActive, float partialTick) {
        return Vec3.directionFromRotation(pitch(player, partialTick),
                yaw(player, cycloneActive, partialTick));
    }

    /**
     * How a flyer is moving, for drawing it. Only the server and the flyer's own client hold its real velocity. Every
     * other client holds whatever velocity the server last broadcast for it, and for a flyer that is the jump it took
     * off with, since a flight's velocity is sent to the flyer alone; there the steps between ticks are the truth
     * (Trello, December 2026: in a hosted world each player saw the other fly upright, pitched along that old jump).
     */
    public static Vec3 travel(Player player) {
        if (ownsMotion(player)) {
            Vec3 velocity = player.getDeltaMovement();
            if (velocity.lengthSqr() >= .03) return velocity;
        }
        return steps(player);
    }

    /** Whether this side moves the player itself, and so knows its velocity: the server, or the player's own client. */
    public static boolean ownsMotion(Player player) {
        return !player.level().isClientSide() || player.isLocalPlayer();
    }

    /** How far the player moved since the last tick; a teleport or a newly tracked player counts as standing still. */
    private static Vec3 steps(Player player) {
        Vec3 displacement = player.position().subtract(new Vec3(player.xOld, player.yOld, player.zOld));
        return displacement.lengthSqr() <= 16 * 16 ? displacement : Vec3.ZERO;
    }

    public static float skyhookYaw(int index) {
        return Math.floorMod(index, SKYHOOK_DIRECTIONS) * 360F / SKYHOOK_DIRECTIONS;
    }

    /** The level direction a Skyhook throw leaves along. */
    public static Vec3 skyhookThrow(int index) {
        return Vec3.directionFromRotation(0, skyhookYaw(index));
    }

    /**
     * How far the spin has turned the flyer past their own facing, {@code age} ticks in: two whole turns and on round to
     * the throw's direction, faster and faster, so the load leaves at full speed from the side it is thrown to.
     */
    public static float skyhookSpin(float facing, int index, float age) {
        float p = Mth.clamp(age / SKYHOOK_SPIN_TICKS, 0, 1);
        float rest = Mth.wrapDegrees(skyhookYaw(index) - facing);
        if (rest < 0) rest += 360;
        return (720 + rest) * p * p;
    }

    public static Vec3 bodyCenter(Vec3 position) {
        return position.add(0.0D, PIVOT_HEIGHT, 0.0D);
    }

    public static Vec3 feet(Vec3 position, Vec3 bodyDirection, boolean posed) {
        if (!posed) {
            return position.add(0.0D, FOOT_HEIGHT, 0.0D);
        }
        // The pose rotates the upright centerline into the full 3D look axis.
        // At level flight the feet are behind the torso at its height; on a
        // climb/dive they move below/above it with the body, not the hitbox.
        return bodyCenter(position).add(bodyDirection.normalize()
                .scale(FOOT_HEIGHT - PIVOT_HEIGHT));
    }
}
