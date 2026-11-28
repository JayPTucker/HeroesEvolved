package com.jayptucker.heroesevolved.motion;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The maths of a bent body, shared by the drawn model ({@code client/BodyMotion}) and by where effects start
 * ({@link BodyAnchors}). Everything is in the player model's own space: pixels, with y down, -z ahead and -x to the
 * player's right. {@code main} is 1 for a right-handed player and -1 for a left-handed one.
 */
public final class BodyRig {
    /** How far a straight leg reaches from the hip. There are no knees. */
    public static final float LEG = 12;
    /** One model pixel in blocks: sixteen to a block, drawn at the player's 15/16 scale. */
    public static final float PIXEL = .9375F / 16;

    private BodyRig() {}

    /** The torso's turn about the hips: turned about the spine, then tipped, then folded straight ahead. */
    public static Quaternionf torso(BodyPose pose, float main) {
        return new Quaternionf().rotateX(pose.fold()).rotateZ(-pose.tilt() * main).rotateY(-pose.turn() * main);
    }

    /** The waist: the bottom of the body box, wherever the body's pivot and angles have put it. */
    public static Vector3f hips(float x, float y, float z, float xRot, float yRot, float zRot) {
        return new Quaternionf().rotationZYX(zRot, yRot, xRot).transform(new Vector3f(0, LEG, 0)).add(x, y, z);
    }

    /** How far everything above the legs moves, the drop to the stance included. */
    public static Vector3f moved(BodyPose pose, float main) {
        return new Vector3f(-pose.side() * main, drop(pose, main) - pose.rise(), -pose.ahead());
    }

    /**
     * How far the hips come down so that the leg reaching furthest still stands on the ground and neither foot sinks
     * through it.
     */
    public static float drop(BodyPose pose, float main) {
        if (pose.feet() <= 0) return 0;
        float reach = Math.max(reach(foot(pose, main, true)), reach(foot(pose, main, false)));
        return (LEG - reach) * pose.feet();
    }

    /** Where a foot stands, across the ground from its own (moved) hip joint; y is left at 0. */
    public static Vector3f foot(BodyPose pose, float main, boolean mainFoot) {
        // Outward is -x for the right leg and +x for the left.
        float out = mainFoot ? -main * pose.mainOut() : main * pose.offOut();
        return new Vector3f(out + pose.side() * main, 0, pose.ahead() - (mainFoot ? pose.mainAhead() : pose.offAhead()));
    }

    private static float reach(Vector3f foot) {
        // Past this the stance would put the hips on the floor: a foot that far out simply lifts.
        return (float) Math.sqrt(Math.max(9, LEG * LEG - foot.x * foot.x - foot.z * foot.z));
    }

    /** The turn that points a straight leg at its foot's spot. */
    public static Quaternionf leg(BodyPose pose, float main, boolean mainFoot) {
        Vector3f d = foot(pose, main, mainFoot);
        d.y = LEG - drop(pose, main);
        d.normalize();
        return new Quaternionf().rotationZYX((float) Math.atan2(-d.x, d.y), 0, (float) Math.asin(d.z));
    }

    /** A pivot carried round the hips by the torso. */
    public static Vector3f carry(Quaternionf torso, Vector3f hips, Vector3f pivot) {
        return torso.transform(pivot.sub(hips)).add(hips);
    }

    /** A share of a turn: 0 is none of it, 1 all of it. */
    public static Quaternionf share(Quaternionf turn, float k) {
        return k >= 1 ? new Quaternionf(turn) : new Quaternionf().slerp(turn, Math.max(0, k));
    }

    /**
     * A model part's angles (x, y, z) for a turn. Never {@code Quaternionf.getEulerAnglesZYX}: in JOML 1.10.5 its pitch
     * is wrong for almost every turn. At the pole (y near 90 degrees) pitch and roll are one turn, so pitch takes it all.
     */
    public static Vector3f angles(Quaternionf turn) {
        Matrix3f m = new Matrix3f().set(turn);
        float s = -m.m02();
        if (Math.abs(s) > .9999F)
            return new Vector3f((float) Math.atan2(-m.m21(), m.m11()), (float) Math.copySign(Math.PI / 2, s), 0);
        return new Vector3f((float) Math.atan2(m.m12(), m.m22()), (float) Math.asin(s), (float) Math.atan2(m.m01(), m.m00()));
    }

    /** Whether the feet are free to stand: on the ground and not doing something that poses the legs. */
    public static boolean standing(LivingEntity body) {
        return body.onGround() && !body.isPassenger() && !body.isInWater() && !body.isFallFlying() && !body.isSleeping()
                && body.getPose() != Pose.SWIMMING;
    }
}
