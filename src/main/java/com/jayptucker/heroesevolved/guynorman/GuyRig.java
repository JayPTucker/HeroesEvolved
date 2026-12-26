package com.jayptucker.heroesevolved.guynorman;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Vector3d;

/**
 * Guynorman's bones: where each one is for a {@link GuyPose}. The hand and the feet go where the pose puts them, and the elbow and knees are
 * worked out from that, so the fist that is drawn is the fist that hits: the server asks this for it, and so does the model.
 *
 * <p>It is the sketches' rig (tools/effect-sketches/guynorman-model.js) number for number: change one and change the other. In his own
 * pixels, x is to his left, y is up and z the way he faces, sixteen to a block.
 */
public final class GuyRig {
    /** A bone, and which of the boxes tools/generate-guynorman.py paints hangs on it. */
    public enum Bone {
        HIPS("hips"), WAIST("waist"), CHEST("chest"), CHAIR("chair"), HEAD("head"), ARM_L("armL"), HAND_L("handL"), SCARF("scarf"), SCARF_END("scarfEnd"),
        THIGH_L("thighL"), SHIN_L("shinL"), FOOT_L("footL"), THIGH_R("thighR"), SHIN_R("shinR"), FOOT_R("footR"),
        UPPER("upper"), FORE("fore"), CORE("core"), JAW_R("jawR"), JAW_L("jawL"), HAND("hand"), THUMB("thumb"),
        FINGER_0("finger"), FINGER_1("finger"), FINGER_2("finger"), TIP_0("tip"), TIP_1("tip"), TIP_2("tip"),
        TIME("time"), COLD("cold"), VOLT("volt"), LIFT("lift"), HEAL("heal");

        public final String mesh;

        Bone(String mesh) {
            this.mesh = mesh;
        }

        public static Bone of(GuyBlade blade) {
            return values()[TIME.ordinal() + blade.ordinal()];
        }

        /** The blade it is, or null. */
        public GuyBlade blade() {
            return ordinal() < TIME.ordinal() ? null : GuyBlade.values()[ordinal() - TIME.ordinal()];
        }

        static Bone finger(int i) {
            return values()[FINGER_0.ordinal() + i];
        }

        static Bone tip(int i) {
            return values()[TIP_0.ordinal() + i];
        }
    }

    /** Where a bone is and how it is turned (and, for the arm, how big). */
    public record Placed(Matrix3d turn, Vec3 at) {
        public Vec3 at(double x, double y, double z) {
            return at.add(turned(turn, x, y, z));
        }

        public Placed hang(double x, double y, double z, Matrix3d turned) {
            return new Placed(new Matrix3d(turn).mul(turned), at(x, y, z));
        }
    }

    /** Two bones that meet: how each is turned, and where they do. */
    public record Reach(Matrix3d first, Vec3 joint, Matrix3d second, Vec3 end) {}

    private static final double[] FINGERS = { -9, -1, 7.5 };
    /** The arm's two long bones, at the size it is in the second part. */
    public static final double UPPER = 26, FORE = 36;

    private GuyRig() {}

    /** Turned about x, then y, then z of its own. */
    public static Matrix3d turned(double x, double y, double z) {
        return new Matrix3d().rotateX(x).rotateY(y).rotateZ(z);
    }

    static Vec3 turned(Matrix3d turn, double x, double y, double z) {
        Vector3d v = turn.transform(new Vector3d(x, y, z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** Every bone of him in pose, in his own pixels. */
    public static Map<Bone, Placed> bones(GuyPose pose) {
        double[] p = pose.is;
        double f = p[GuyPose.SIZE], split = p[GuyPose.SPLIT], curl = p[GuyPose.CURL];
        Map<Bone, Placed> to = new EnumMap<>(Bone.class);
        Placed root = new Placed(new Matrix3d().rotateY(p[GuyPose.TWIST]).rotateZ(p[GuyPose.ROLL]), new Vec3(p[GuyPose.SIDE], p[GuyPose.LIFT], p[GuyPose.FORWARD]));
        Placed hips = root.hang(0, 33, 0, new Matrix3d()), waist = hips.hang(0, 0, 0, turned(p, GuyPose.WAIST)), chest = waist.hang(-1, 17, 1, turned(p, GuyPose.CHEST));
        to.put(Bone.HIPS, hips);
        to.put(Bone.WAIST, waist);
        to.put(Bone.CHEST, chest);
        to.put(Bone.CHAIR, chest.hang(3, 12, -14, turned(-.1, 0, .12)));
        to.put(Bone.HEAD, chest.hang(7, 20, 14, turned(p, GuyPose.HEAD)));
        Placed armL = chest.hang(18, 15, 8, turned(p, GuyPose.ARM_L)), handL = armL.hang(0, -13, 0, turned(p, GuyPose.HAND_L));
        to.put(Bone.ARM_L, armL);
        to.put(Bone.HAND_L, handL);
        // her scarf hangs straight down off his wrist, whatever the wrist does
        double swing = p[GuyPose.SCARF], out = p[GuyPose.SCARF + 1];
        Placed scarf = new Placed(turned(.1 + swing, 0, .12 + out), handL.at(1, -10.5, 3));
        to.put(Bone.SCARF, scarf);
        to.put(Bone.SCARF_END, scarf.hang(0, -14, 1, turned(-.2 + swing * .8, 0, -.1 + out * .8)));
        leg(to, root, 9, 25, -2, 12, 13, new Vec3(p[GuyPose.FOOT_L], p[GuyPose.FOOT_L + 1] + 1.5, p[GuyPose.FOOT_L + 2]), .15, .1, p[GuyPose.HEEL_L],
            Bone.THIGH_L, Bone.SHIN_L, Bone.FOOT_L);
        leg(to, root, -9, 25, 0, 12, 12.5, new Vec3(p[GuyPose.FOOT_R], p[GuyPose.FOOT_R + 1] + 2, p[GuyPose.FOOT_R + 2]), -.25, -.22, p[GuyPose.HEEL_R],
            Bone.THIGH_R, Bone.SHIN_R, Bone.FOOT_R);

        Vec3 shoulder = chest.at(-23, 20, 2);
        Reach arm = reach(shoulder, three(p, GuyPose.HAND), UPPER * f, FORE * f, three(p, GuyPose.POLE), null);
        Placed fore = new Placed(hung(arm.joint, arm.end, three(p, GuyPose.FACE)).scale(f), arm.joint);
        to.put(Bone.UPPER, new Placed(new Matrix3d(arm.first).scale(f), shoulder));
        to.put(Bone.FORE, fore);
        to.put(Bone.CORE, fore);
        to.put(Bone.JAW_R, fore.hang(-8.5 - split * 2, 0, 0, turned(0, .05 + split * .1, -.07 - split * .16)));
        to.put(Bone.JAW_L, fore.hang(8 + split * 2, 0, 0, turned(0, -.05 - split * .1, .07 + split * .16)));
        for (GuyBlade blade : GuyBlade.values()) to.put(Bone.of(blade), fore.hang(blade.x, blade.y, blade.z, blade.turn));
        Placed hand = new Placed(new Matrix3d().rotateY(p[GuyPose.TWIST]).mul(turned(p, GuyPose.GRIP)).scale(f), arm.end);
        to.put(Bone.HAND, hand);
        for (int i = 0; i < 3; i++) {
            Placed finger = hand.hang(FINGERS[i], -6, 10, turned(-.85 + i * .08 + curl * 1.5, 0, (i - 1) * .12));
            to.put(Bone.finger(i), finger);
            to.put(Bone.tip(i), finger.hang(0, -11, 0, turned(.95 + curl * .5, 0, 0)));
        }
        to.put(Bone.THUMB, hand.hang(12, -3, 2, turned(-.2, 0, .85 - curl * .5)));
        return to;
    }

    private static void leg(Map<Bone, Placed> to, Placed root, double x, double y, double z, double thigh, double shin, Vec3 foot, double knee, double turned, double heel,
        Bone first, Bone second, Bone third) {
        Vec3 hip = root.at(x, y, z), front = new Vec3(0, 0, 1);
        Reach leg = reach(hip, foot.add(0, 1.5, -1), thigh, shin, new Vec3(knee, 0, 1), front);
        to.put(first, new Placed(leg.first, hip));
        to.put(second, new Placed(leg.second, leg.joint));
        to.put(third, new Placed(new Matrix3d().rotateY(turned).rotateX(heel), leg.end.add(0, -1.5, 1)));
    }

    private static Vec3 three(double[] p, int from) {
        return new Vec3(p[from], p[from + 1], p[from + 2]);
    }

    private static Matrix3d turned(double[] p, int from) {
        return turned(p[from], p[from + 1], p[from + 2]);
    }

    /** Two bones from a toward b, bent toward pole. Bones hang down their own -y. */
    public static Reach reach(Vec3 a, Vec3 b, double l1, double l2, Vec3 pole, Vec3 hint) {
        Vec3 to = b.subtract(a), way = to.normalize();
        double far = Mth.clamp(to.length(), Math.abs(l1 - l2) + .5, l1 + l2 - .05);
        Vec3 side = pole.subtract(way.scale(pole.dot(way)));
        side = side.length() < 1e-3 ? new Vec3(0, 0, 1) : side.normalize();
        double along = (l1 * l1 - l2 * l2 + far * far) / (2 * far), out = Math.sqrt(Math.max(0, l1 * l1 - along * along));
        Vec3 joint = a.add(way.scale(along)).add(side.scale(out)), end = a.add(way.scale(far)), front = hint == null ? side.scale(-1) : hint;
        return new Reach(hung(a, joint, front), joint, hung(joint, end, front), end);
    }

    /** A bone hung from one place to another, its front turned as near to hint as that lets it. */
    public static Matrix3d hung(Vec3 from, Vec3 till, Vec3 hint) {
        Vec3 y = from.subtract(till).normalize(), z = hint.subtract(y.scale(hint.dot(y)));
        z = z.length() < 1e-3 ? new Vec3(0, 1, 0) : z.normalize();
        Vec3 x = y.cross(z);
        return new Matrix3d(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z);
    }

    /** A place in the world as his own pixels, for a hand that has to be somewhere. yaw is his body's, in degrees. */
    public static Vec3 own(Vec3 him, float yaw, Vec3 place) {
        return place.subtract(him).yRot((float) Math.toRadians(yaw)).scale(16);
    }

    /** His own pixels as a place in the world. */
    public static Vec3 world(Vec3 him, float yaw, Vec3 own) {
        return him.add(own.scale(1 / 16D).yRot((float) Math.toRadians(-yaw)));
    }

    /** Where a pixel of a bone is in the world. */
    public static Vec3 world(Vec3 him, float yaw, Map<Bone, Placed> bones, Bone bone, double x, double y, double z) {
        return world(him, yaw, bones.get(bone).at(x, y, z));
    }

    /** A blade's foot and tip in the world. */
    public static Vec3[] edge(Vec3 him, float yaw, Map<Bone, Placed> bones, GuyBlade blade) {
        Bone bone = Bone.of(blade);
        return new Vec3[] { world(him, yaw, bones, bone, 0, 0, 0), world(him, yaw, bones, bone, 0, blade.length * GuyBlade.TIP, 0) };
    }
}
