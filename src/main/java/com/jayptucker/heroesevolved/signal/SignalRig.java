package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Placed;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Reach;
import com.jayptucker.heroesevolved.keeper.KeeperRig;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.signal.SignalPose.*;

/**
 * The Signalman's bones: where each one is for a {@link SignalPose}. In his own pixels, x is to his left, y up and z the way he faces, sixteen to
 * a block, as the keeper's ({@code keeper/KeeperRig}); the server asks for the end of his arm and the lamp, and the drawing for all of him.
 */
public final class SignalRig {
    /** A bone, and which of the boxes tools/generate-signalman.py paints hangs on it. */
    public enum Bone {
        COAT("coat"), TAIL_0("tail"), TAIL_1("tail"), TAIL_2("tail"), TAIL_3("tail"), TAIL_4("tail"), TAIL_5("tail"), TAIL_6("tail"), TAIL_7("tail"), TAIL_8("tail"),
        THIGH_R("thigh"), SHIN_R("shin"), BOOT_R("boot"), THIGH_L("thigh"), SHIN_L("shin"), BOOT_L("boot"), UPPER("upper"), FORE("fore"), HAND("hand"), FINGERS("fingers"),
        NECK("neck"), HEAD("head"), LAMP("lamp"), HAMMER("hammer"), ARM("board"), GLASSES("spec_r"), OTHER("board"), OTHER_GLASSES("spec_l");

        public final String mesh;
        Bone(String mesh) { this.mesh = mesh; }
    }

    static final double THIGH = 13.4, SHIN = 14.1, UPPER = 15.7, FORE = 16.6;
    static final int TAILS = 9;
    /** From the middle of his shoulders to either arm's pin, and from the pin to the end of the arm, in blocks. */
    public static final double SHOULDER = .52, LONG = 2.8;

    private SignalRig() {}

    private static Vec3 own(double[] p, int from) { return KeeperRig.own(p[from], p[from + 1], p[from + 2]); }

    /** Every bone of him in {@code pose}. {@code clock} is his own ticks, for the hem of his coat. */
    public static Map<Bone, Placed> bones(SignalPose pose, double clock) {
        double[] p = pose.is;
        Map<Bone, Placed> to = new EnumMap<>(Bone.class);
        Vec3 hip = own(p, HIP), chest = own(p, CHEST), head = own(p, SignalPose.HEAD), front = new Vec3(0, 0, 1);
        Matrix3d back = GuyRig.hung(chest, hip, front);
        to.put(Bone.COAT, new Placed(back, hip));
        for (int i = 0; i < TAILS; i++) {
            double q = i * Math.PI * 2 / TAILS, out = Math.cos(q) * 3.9, side = Math.sin(q) * 5.6, blown = .1 * Math.sin(clock * .09 + i * 1.3) + p[SWAY] * .4, spread = .5 + .14 * Math.sin(i * 2.4);
            Vec3 from = hip.add(-side, .6, out), till = from.add(-side * spread, -14.6, out * spread - (blown + .1 * p[SWAY]) * 15);
            if (till.y < .6) { double over = .6 - till.y; till = new Vec3(till.x - Math.signum(side) * over * .55 * Math.abs(Math.sin(q)), .6, till.z + over * .75 * Math.cos(q)); }
            to.put(Bone.values()[Bone.TAIL_0.ordinal() + i], new Placed(GuyRig.hung(from, till, new Vec3(-side, 2, out).normalize()), from));
        }
        leg(to, hip.add(-3.2, 0, 0), own(p, FOOT_R), new Vec3(-.1, 0, 1), Bone.THIGH_R, Bone.SHIN_R, Bone.BOOT_R);
        leg(to, hip.add(3.2, 0, 0), own(p, FOOT_L), new Vec3(.1, 0, 1), Bone.THIGH_L, Bone.SHIN_L, Bone.BOOT_L);

        Placed trunk = new Placed(back, chest);
        to.put(Bone.LAMP, trunk.hang(0, 2, 5.4, new Matrix3d()));
        arm(to, trunk.at(-SHOULDER * 16, 1.9, 0), p[SignalPose.ARM], p[FRONT], 1, trunk.at(-SHOULDER * 16, 1.9, 8), Bone.ARM, Bone.GLASSES);
        Vec3 left = trunk.at(SHOULDER * 16, 1.9, 0);
        if (pose.two()) arm(to, left, p[SignalPose.OTHER], 0, -1, trunk.at(SHOULDER * 16, 1.9, 8.8), Bone.OTHER, Bone.OTHER_GLASSES);
        else {
            Vec3 hand = own(p, SignalPose.HAND);
            Reach arm = GuyRig.reach(left, hand, UPPER, FORE, new Vec3(.7, -.6, -.6), new Vec3(0, .3, 1));
            to.put(Bone.UPPER, new Placed(arm.first(), left));
            to.put(Bone.FORE, new Placed(arm.second(), arm.joint()));
            Placed end = new Placed(new Matrix3d(arm.second()), arm.end());
            to.put(Bone.HAND, end);
            to.put(Bone.FINGERS, end.hang(0, -4.3, 0, new Matrix3d().rotateX(-1.5 * (1 - p[OPEN]))));
            if (pose.has()) to.put(Bone.HAMMER, hammer(arm.end(), own(p, SignalPose.HAMMER), p[GRIP]));
        }
        Vec3 collar = chest.add(chest.subtract(hip).normalize().scale(4));
        to.put(Bone.NECK, new Placed(GuyRig.hung(head, collar, front), collar));
        to.put(Bone.HEAD, new Placed(new Matrix3d().rotateY(-p[LOOK]).rotateX(p[LOOK + 1]), head));
        return to;
    }
    /** The hammer, pointing {@code way} from a hand that has {@code grip} blocks of it behind it: its head is up its own y. */
    public static Placed hammer(Vec3 hand, Vec3 way, double grip) {
        Vec3 on = way.normalize();
        return new Placed(KeeperRig.along(on), hand.subtract(on.scale(grip * 16)));
    }
    /** One signal arm on its pin, and the two glasses that go up and down with it before the lamp. {@code side}: 1 his right, -1 his left. */
    private static void arm(Map<Bone, Placed> to, Vec3 pin, double up, double front, int side, Vec3 before, Bone arm, Bone glasses) {
        double c = Math.cos(up), s = Math.sin(up);
        Vec3 way = new Vec3(-side * Math.cos(front) * c, s, Math.sin(front) * c), looks = new Vec3(side * Math.sin(front), 0, Math.cos(front));
        to.put(arm, new Placed(GuyRig.hung(pin, pin.add(way), looks), pin));
        to.put(glasses, new Placed(new Matrix3d().rotateZ(-side * up), before));
    }
    private static void leg(Map<Bone, Placed> to, Vec3 hip, Vec3 foot, Vec3 knee, Bone thigh, Bone shin, Bone boot) {
        Reach leg = GuyRig.reach(hip, foot.add(0, 2, -1), THIGH, SHIN, knee, new Vec3(0, 0, 1));
        to.put(thigh, new Placed(leg.first(), hip));
        to.put(shin, new Placed(leg.second(), leg.joint()));
        to.put(boot, new Placed(new Matrix3d(), leg.end().add(0, -2, 1)));
    }

    public static Vec3 world(Vec3 him, float yaw, Map<Bone, Placed> bones, Bone bone, double x, double y, double z) { return GuyRig.world(him, yaw, bones.get(bone).at(x, y, z)); }
}
