package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Placed;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Reach;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.keeper.KeeperPose.*;

/**
 * The keeper's bones: where each one is for a {@link KeeperPose}. His hands and feet are where the pose has them, and his elbows and knees
 * are worked out from that. In his own pixels, x is to his left, y up and z the way he faces, sixteen to a block; the server asks for his
 * hands, and the drawing for all of him.
 */
public final class KeeperRig {
    /** A bone, and which of the boxes tools/generate-keeper.py paints hangs on it. */
    public enum Bone {
        COAT("coat"), TAIL_0("tail"), TAIL_1("tail"), TAIL_2("tail"), TAIL_3("tail"), TAIL_4("tail"), TAIL_5("tail"), TAIL_6("tail"), TAIL_7("tail"), TAIL_8("tail"),
        THIGH_R("thigh"), SHIN_R("shin"), BOOT_R("boot"), THIGH_L("thigh"), SHIN_L("shin"), BOOT_L("boot"),
        UPPER_R("upper"), FORE_R("fore"), HAND_R("hand"), FINGERS_R("fingers"), UPPER_L("upper"), FORE_L("fore"), HAND_L("hand"), FINGERS_L("fingers"),
        NECK("neck"), HEAD("head"), LID("lid"), EYE("eye"), HAT("hat"), POLE("pole");

        public final String mesh;
        Bone(String mesh) { this.mesh = mesh; }
        /** Whether it is him, and not what he has on. */
        public boolean flesh() { return switch (this) { case THIGH_R, SHIN_R, THIGH_L, SHIN_L, HAND_R, HAND_L, FINGERS_R, FINGERS_L, NECK, HEAD, LID, EYE -> true; default -> false; }; }
    }

    /** His long bones, in pixels: thigh, shin, upper arm, forearm. And how long the pole is, in blocks, and how much of it is behind his hand. */
    static final double THIGH = 14.6, SHIN = 15.2, UPPER = 15.7, FORE = 16.3;
    public static final double LONG = 4.1;
    static final int TAILS = 9;

    private KeeperRig() {}

    /** A point of his (ahead, up, to his right, in blocks) in his own pixels. */
    public static Vec3 own(double ahead, double up, double right) { return new Vec3(-right * 16, up * 16, ahead * 16); }
    private static Vec3 own(double[] p, int from) { return own(p[from], p[from + 1], p[from + 2]); }

    /** Every bone of him in {@code pose}. {@code clock} is his own ticks, for the hem of his coat. */
    public static Map<Bone, Placed> bones(KeeperPose pose, double clock) {
        double[] p = pose.is;
        Map<Bone, Placed> to = new EnumMap<>(Bone.class);
        Vec3 hip = own(p, HIP), chest = own(p, CHEST), head = own(p, KeeperPose.HEAD), up = chest.subtract(hip).normalize(), front = new Vec3(0, 0, 1);
        // The coat hangs off his shoulders: its middle is at his hips, and it leans as he does.
        Matrix3d back = GuyRig.hung(chest, hip, front);
        double sinks = 1 - .62 * p[KeeperPose.GONE];
        to.put(Bone.COAT, new Placed(new Matrix3d(back).scale(1, sinks, 1 + .25 * p[KeeperPose.GONE]), hip));
        for (int i = 0; i < TAILS; i++) {
            double q = i * Math.PI * 2 / TAILS, out = Math.cos(q) * 4.2, side = Math.sin(q) * 6.2, blown = .12 * Math.sin(clock * .09 + i * 1.3) + p[SWAY] * .4, spread = .32 + .1 * Math.sin(i * 2.4) + .9 * p[KeeperPose.GONE];
            Vec3 from = hip.add(-side, 1, out), till = from.add(-side * spread, -15, out * spread - (blown + .1 * p[SWAY]) * 15);
            // (Sat down, it lies on the boards round him.)
            if (till.y < .6) { double over = .6 - till.y; till = new Vec3(till.x - Math.signum(side) * over * .55 * Math.abs(Math.sin(q)), .6, till.z + over * .75 * Math.cos(q)); }
            to.put(Bone.values()[Bone.TAIL_0.ordinal() + i], new Placed(GuyRig.hung(from, till, new Vec3(-side, 2, out).normalize()), from));
        }
        leg(to, hip.add(-3.2, 0, 0), own(p, FOOT_R), new Vec3(-.1, 0, 1), Bone.THIGH_R, Bone.SHIN_R, Bone.BOOT_R);
        leg(to, hip.add(3.2, 0, 0), own(p, FOOT_L), new Vec3(.1, 0, 1), Bone.THIGH_L, Bone.SHIN_L, Bone.BOOT_L);
        arm(to, chest.add(-7.4, 0, 0), own(p, KeeperPose.HAND_R), -1, 0, Bone.UPPER_R, Bone.FORE_R, Bone.HAND_R, Bone.FINGERS_R);
        arm(to, chest.add(7.4, 0, 0), own(p, KeeperPose.HAND_L), 1, p[OPEN], Bone.UPPER_L, Bone.FORE_L, Bone.HAND_L, Bone.FINGERS_L);
        Vec3 collar = chest.add(up.scale(4));
        to.put(Bone.NECK, new Placed(GuyRig.hung(head, collar, front), collar));
        Placed face = new Placed(new Matrix3d().rotateY(-p[LOOK]).rotateX(p[LOOK + 1]), head);
        to.put(Bone.HEAD, face);
        to.put(Bone.EYE, new Placed(new Matrix3d(face.turn()).scale(1, Math.max(.001, Math.min(1, p[KeeperPose.EYE])), 1), face.at(-2, 3.2, 5.4)));
        to.put(Bone.LID, new Placed(new Matrix3d(face.turn()).scale(1, 1 - .7 * Math.min(1, p[KeeperPose.EYE]), 1), face.at(-2, 4.4, 5.4)));
        double bare = p[BARE];
        Placed on = face.hang(0, 5.8, 0, new Matrix3d());
        Vec3 off = own(p, KeeperPose.HAT);
        to.put(Bone.HAT, bare <= 0 ? on : new Placed(new Matrix3d(on.turn()).rotateX(-.35 * Math.sin(bare * Math.PI)).lerp(new Matrix3d(), Math.max(0, bare * 2 - 1)), on.at().lerp(off, bare)));
        if (p[KeeperPose.HAS] < .5) {
            Vec3 way = own(p, KeeperPose.POLE).normalize(), hand = own(p, KeeperPose.HAND_R);
            to.put(Bone.POLE, new Placed(along(way), hand.subtract(way.scale(p[GRIP] * 16))));
        }
        return to;
    }
    /** The turn of something whose length is its own +y, laid along {@code way}: its hook curls to the ground, or ahead of him. */
    public static Matrix3d along(Vec3 way) {
        Vec3 hint = Math.abs(way.y) > .8 ? new Vec3(0, 0, 1) : new Vec3(0, -1, 0);
        return GuyRig.hung(way, Vec3.ZERO, hint);
    }

    private static void leg(Map<Bone, Placed> to, Vec3 hip, Vec3 foot, Vec3 knee, Bone thigh, Bone shin, Bone boot) {
        Vec3 ankle = foot.add(0, 2, -1);
        Reach leg = GuyRig.reach(hip, ankle, THIGH, SHIN, knee, new Vec3(0, 0, 1));
        to.put(thigh, new Placed(leg.first(), hip));
        to.put(shin, new Placed(leg.second(), leg.joint()));
        to.put(boot, new Placed(new Matrix3d(), leg.end().add(0, -2, 1)));
    }
    private static void arm(Map<Bone, Placed> to, Vec3 shoulder, Vec3 hand, int side, double open, Bone upper, Bone fore, Bone palm, Bone fingers) {
        Reach arm = GuyRig.reach(shoulder, hand, UPPER, FORE, new Vec3(side * .7, -.6, -.6), new Vec3(0, .3, 1));
        to.put(upper, new Placed(arm.first(), shoulder));
        to.put(fore, new Placed(arm.second(), arm.joint()));
        Placed end = new Placed(new Matrix3d(arm.second()), arm.end());
        to.put(palm, end);
        to.put(fingers, end.hang(0, -4.5, 0, new Matrix3d().rotateX(-1.5 * (1 - open))));
    }

    public static Vec3 world(Vec3 him, float yaw, Vec3 own) { return GuyRig.world(him, yaw, own); }
    public static Vec3 world(Vec3 him, float yaw, Map<Bone, Placed> bones, Bone bone, double x, double y, double z) { return GuyRig.world(him, yaw, bones.get(bone).at(x, y, z)); }
}
