package com.jayptucker.heroesevolved.motion;

import com.jayptucker.heroesevolved.network.ArmPosePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Where the arms leave the body, for anything that starts at a hand: the one place, read by the server and by every
 * power's art. On an upright body the shoulder is 1.375 blocks up (1.17 crouching) and 0.3125 to the side the body (not
 * the head) faces. A gesture that bends or moves the body moves it too, so an effect still starts at the hand that is
 * drawn. The server works that out from the gesture and its age; the client uses what it drew, blending included.
 */
public final class BodyAnchors {
    public static final double UP = 1.375, CROUCHED = 1.17, OUT = .3125;

    /** What the client last drew each body doing. */
    public interface Drawn {
        BodyPose of(LivingEntity body);
    }

    private static Drawn drawn = body -> BodyPose.NONE;

    private BodyAnchors() {}

    /** Called once by the client, which knows what it drew. */
    public static void drawn(Drawn source) { drawn = source; }

    public static Vec3 shoulder(LivingEntity body, float partial, boolean right) {
        return shoulder(body, body.getPosition(partial), partial, right);
    }

    /** The shoulder of a body whose feet are at {@code feet}. */
    public static Vec3 shoulder(LivingEntity body, Vec3 feet, float partial, boolean right) {
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot)), side = right ? OUT : -OUT;
        Vec3 upright = feet.add(-Math.cos(yaw) * side, body.isCrouching() ? CROUCHED : UP, -Math.sin(yaw) * side);
        BodyPose pose = pose(body);
        if (pose.none()) return upright;
        Vector3f moved = moved(pose, rightHanded(body) ? 1 : -1,
                body.isCrouching(), new Vector3f(right ? -5 : 5, body.isCrouching() ? 5.2F : 2, 0));
        return upright.add(world(yaw, moved));
    }

    /**
     * How far the neck, where the head turns, has moved from where it is on an upright body, in blocks. Add it to
     * anything that leaves the face (a voice, a breath, a gaze), worked out from the eyes as if upright. The camera itself
     * never moves for a gesture.
     */
    public static Vec3 neck(LivingEntity body, float partial) {
        BodyPose pose = pose(body);
        if (pose.none()) return Vec3.ZERO;
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        return world(yaw, moved(pose, rightHanded(body) ? 1 : -1,
                body.isCrouching(), new Vector3f(0, body.isCrouching() ? 4.2F : 0, 0)));
    }

    /** Model pixels to blocks in the world: -x is the body's right, -z is ahead, and y points down. */
    private static Vec3 world(double yaw, Vector3f moved) {
        double across = -moved.x * BodyRig.PIXEL, ahead = -moved.z * BodyRig.PIXEL;
        return new Vec3(-Math.cos(yaw) * across - Math.sin(yaw) * ahead, -moved.y * BodyRig.PIXEL,
                -Math.sin(yaw) * across + Math.cos(yaw) * ahead);
    }

    /** The main arm's shoulder, or the other one. */
    public static Vec3 mainShoulder(LivingEntity body, float partial, boolean main) {
        return shoulder(body, partial, (rightHanded(body)) == main);
    }

    /** How far a shoulder moves from where it is on an upright body, in model pixels. */
    static Vector3f moved(BodyPose pose, float main, boolean crouching, boolean right) {
        return moved(pose, main, crouching, new Vector3f(right ? -5 : 5, crouching ? 5.2F : 2, 0));
    }

    /** How far a pivot above the waist ({@code rest}, where vanilla puts it) moves with the torso, in model pixels. */
    private static Vector3f moved(BodyPose pose, float main, boolean crouching, Vector3f rest) {
        Vector3f hips = BodyRig.hips(0, crouching ? 3.2F : 0, 0, crouching ? .5F : 0, 0, 0);
        return BodyRig.carry(BodyRig.torso(pose, main), hips, new Vector3f(rest)).add(BodyRig.moved(pose, main)).sub(rest);
    }

    /** Whether the hand a gesture leads with is their right one: their main hand, or the other for a mimic doing somebody's punch the other way round. */
    public static boolean rightHanded(LivingEntity body) {
        boolean mirrored = body.level().isClientSide() ? com.jayptucker.heroesevolved.network.ClientArmPoseState.mirrored(body.getId())
                : body instanceof ServerPlayer p && ArmPosePayload.mirrored(p);
        return (body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) != mirrored;
    }

    private static BodyPose pose(LivingEntity body) {
        if (body.level().isClientSide()) return drawn.of(body);
        if (!(body instanceof ServerPlayer player)) return BodyPose.NONE;
        ArmPosePayload.Playing playing = ArmPosePayload.gesture(player);
        return playing == null ? BodyPose.NONE : Gestures.settled(body, playing.pose(), playing.age());
    }
}
