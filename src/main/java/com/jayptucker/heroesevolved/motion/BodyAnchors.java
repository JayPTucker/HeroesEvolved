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
        Vector3f moved = moved(pose, body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1,
                body.isCrouching(), right);
        // Model space to the world: -x is the body's right, -z is ahead, and y points down.
        double across = -moved.x * BodyRig.PIXEL, ahead = -moved.z * BodyRig.PIXEL;
        return upright.add(-Math.cos(yaw) * across - Math.sin(yaw) * ahead, -moved.y * BodyRig.PIXEL,
                -Math.sin(yaw) * across + Math.cos(yaw) * ahead);
    }

    /** The main arm's shoulder, or the other one. */
    public static Vec3 mainShoulder(LivingEntity body, float partial, boolean main) {
        return shoulder(body, partial, (body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) == main);
    }

    /** How far a shoulder moves from where it is on an upright body, in model pixels. */
    static Vector3f moved(BodyPose pose, float main, boolean crouching, boolean right) {
        Vector3f hips = BodyRig.hips(0, crouching ? 3.2F : 0, 0, crouching ? .5F : 0, 0, 0);
        Vector3f rest = new Vector3f(right ? -5 : 5, crouching ? 5.2F : 2, 0);
        return BodyRig.carry(BodyRig.torso(pose, main), hips, new Vector3f(rest)).add(BodyRig.moved(pose, main)).sub(rest);
    }

    private static BodyPose pose(LivingEntity body) {
        if (body.level().isClientSide()) return drawn.of(body);
        if (!(body instanceof ServerPlayer player)) return BodyPose.NONE;
        ArmPosePayload.Playing playing = ArmPosePayload.gesture(player);
        return playing == null ? BodyPose.NONE : Gestures.settled(body, playing.pose(), playing.age());
    }
}
