package com.jayptucker.heroesevolved.sword;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * How a body moves with Hiro's sword: five cuts, drawing it over the shoulder, and putting it back. Named for the cuts
 * they are taken from: Kesa (down from the shoulder to the far hip), Kiriage (back up the same line), Yoko (flat across),
 * Karatake (both hands, straight down) and Tsuki (the thrust, on the run). Each cut ends where the next one starts, so a
 * chain is one long movement, and the hips turn before the arm, which turns before the blade.
 *
 * <p>An arm and a blade are two bars swinging in one tilted plane, so a cut is a few angles ({@link Shape}): the blade
 * trails the hand, then whips past it. Vanilla holds a sword square to the arm all the way round; here the wrist
 * ({@link Frame#wrist}) carries it, on top of vanilla's own grip. Everything is worked out for a right-handed body and
 * mirrored for a left-handed one, and it is all plain maths, so the drawn body, the blade's trail and the tests agree.
 */
public final class KatanaMotion {
    /** Ticks each gesture lasts. A cut's outlasts the sword's own recovery (11), so the next one starts from its end. */
    public static final int CUT = 13, DRAW = 11, SHEATHE = 13;
    /** Drawing: the hand closes on the grip; the blade is out and in the hand. */
    public static final float GRIP = 2.75F, CLEAR = 4.75F;
    /** Putting it back: the drops flicked off it; the hand over the shoulder; the tip in the mouth; home. */
    public static final float FLICK = 2F, OVER = 5F, MOUTH = 6F, HOME = 8.5F;
    /** A cut's strike, from the first of the swing to the blade's full reach. */
    public static final float SWING = .7F, THROUGH = 3;

    /** The shoulder a sword arm hangs from and how far down it the fist closes on the grip, in model pixels. */
    public static final float SHOULDER_X = 5, SHOULDER_Y = 2, FIST = 9.7F;

    private KatanaMotion() {}

    public static boolean owns(ArmPose pose) { return cut(pose) || pose == ArmPose.KATANA_DRAW || pose == ArmPose.KATANA_SHEATHE; }

    public static boolean cut(ArmPose pose) {
        return pose == ArmPose.KATANA_KESA || pose == ArmPose.KATANA_KIRIAGE || pose == ArmPose.KATANA_YOKO
                || pose == ArmPose.KATANA_KARATAKE || pose == ArmPose.KATANA_TSUKI;
    }

    // ------------------------------------------------------------------
    // The arms and the blade
    // ------------------------------------------------------------------

    /**
     * The arms and the blade at one moment, in degrees. {@code arm} and {@code blade} are angles in the plane of the cut:
     * 0 is straight ahead, 90 is up, -90 is down.
     *
     * @param tilt  leans the plane: 0 stands upright, 90 lies flat with "up" toward the main side
     * @param in    turns the main arm across the body, toward the middle
     * @param drop  tips the whole plane down in front
     * @param roll  turns the blade in the hand: 0 leads with the edge going down the angles, 180 going up them
     * @param offX  the other arm, as a model part's angles for the left arm of a right-handed body
     * @param grip  how far the other hand has closed on the grip, below the main one (0 to 1)
     */
    public record Shape(float arm, float blade, float tilt, float in, float drop, float roll,
                        float offX, float offY, float offZ, float grip) {
        Shape to(Shape b, float k) {
            return new Shape(arm + (b.arm - arm) * k, blade + (b.blade - blade) * k, tilt + (b.tilt - tilt) * k, in + (b.in - in) * k,
                    drop + (b.drop - drop) * k, roll + (b.roll - roll) * k, offX + (b.offX - offX) * k, offY + (b.offY - offY) * k,
                    offZ + (b.offZ - offZ) * k, grip + (b.grip - grip) * k);
        }
    }

    public static Shape blade(double arm, double blade, double tilt, double in, double drop, double roll) {
        return new Shape((float) arm, (float) blade, (float) tilt, (float) in, (float) drop, (float) roll, 0, 0, 0, 0);
    }

    public static Shape off(Shape s, double x, double y, double z) {
        return new Shape(s.arm, s.blade, s.tilt, s.in, s.drop, s.roll, (float) x, (float) y, (float) z, 0);
    }

    public static Shape both(Shape s, double grip) {
        return new Shape(s.arm, s.blade, s.tilt, s.in, s.drop, s.roll, s.offX, s.offY, s.offZ, (float) grip);
    }

    /** Shapes at ages, like {@link Beats} for the body. A Worldwalker's cuts are written in them too ({@code worldwalking/WorldwalkingMotion}). */
    public static final class Strokes {
        private record Stroke(float age, Shape shape, Ease ease) {}
        private final List<Stroke> strokes = new ArrayList<>();

        public static Strokes from(Shape first) {
            Strokes s = new Strokes();
            s.strokes.add(new Stroke(0, first, Ease.SMOOTH));
            return s;
        }

        /** Arrives at {@code shape} at {@code age}; a null ease runs straight on, for the middle of a swing. */
        public Strokes to(double age, Shape shape, Ease ease) {
            strokes.add(new Stroke((float) age, shape, ease));
            return this;
        }

        public Shape at(float age) {
            for (int i = 1; i < strokes.size(); i++) {
                Stroke to = strokes.get(i);
                if (age >= to.age) continue;
                Stroke from = strokes.get(i - 1);
                float k = Beats.between(age, from.age, to.age);
                return from.shape.to(to.shape, to.ease == null ? k : Beats.ease(to.ease, k));
            }
            return strokes.getLast().shape;
        }
    }

    // The other arm's shapes: hanging; thrown back for balance; drawn in at the ribs; held out ahead; back on the sheath.
    public static final double[] HANG = {-8, 0, -6}, BACK = {48, 0, -34}, RIBS = {-46, 48, 0}, AHEAD = {-56, 6, -10}, SHEATH = {34, 0, -7};

    public static Shape off(Shape s, double[] a) { return off(s, a[0], a[1], a[2]); }

    private static final Strokes KESA = Strokes.from(off(blade(98, 186, 34, 0, 0, 0), AHEAD))
            .to(SWING, off(blade(110, 204, 34, 0, 0, 0), AHEAD), Ease.SNAP)
            .to(1.6, off(blade(52, 142, 36, 4, 0, 0), RIBS), Ease.DRIVE)
            .to(2.3, off(blade(-2, 36, 38, 12, 0, 0), RIBS), null)
            .to(THROUGH, off(blade(-38, -44, 44, 18, 0, 0), BACK), null)
            .to(4.2, off(blade(-48, -62, 48, 20, 0, 0), BACK), Ease.SNAP)
            .to(6.5, off(blade(-44, -54, 47, 19, 0, 0), BACK), Ease.SMOOTH);

    private static final Strokes KIRIAGE = Strokes.from(off(blade(-46, -68, 44, 20, 0, 150), RIBS))
            .to(SWING, off(blade(-52, -84, 50, 22, 0, 180), RIBS), Ease.SNAP)
            .to(1.6, off(blade(-32, -62, 46, 18, 0, 180), RIBS), Ease.DRIVE)
            .to(2.3, off(blade(16, 12, 40, 8, 0, 180), RIBS), null)
            .to(THROUGH, off(blade(62, 84, 34, 0, 0, 180), BACK), null)
            .to(4.2, off(blade(80, 122, 34, 0, 0, 180), BACK), Ease.SNAP)
            .to(6.5, off(blade(76, 114, 34, 0, 0, 180), BACK), Ease.SMOOTH);

    private static final Strokes YOKO = Strokes.from(off(blade(84, 150, 74, 0, 14, 60), AHEAD))
            .to(SWING, off(blade(104, 196, 86, 0, 18, 0), AHEAD), Ease.SNAP)
            .to(1.6, off(blade(58, 146, 88, 0, 20, 0), RIBS), Ease.DRIVE)
            .to(2.3, off(blade(12, 44, 90, 0, 22, 0), RIBS), null)
            .to(THROUGH, off(blade(-24, -42, 90, 0, 22, 0), BACK), null)
            .to(4.2, off(blade(-36, -68, 90, 0, 20, 0), BACK), Ease.SNAP)
            .to(6.5, off(blade(-32, -60, 90, 0, 20, 0), BACK), Ease.SMOOTH);

    /** The other arm raised beside the main one, over the head. */
    private static final double[] RAISED = {-164, 0, 6};
    private static final Strokes KARATAKE = Strokes.from(off(blade(96, 176, 6, 0, 0, 0), RAISED))
            .to(1, off(blade(118, 226, 4, 0, 0, 0), RAISED), Ease.SNAP)
            .to(1.8, both(off(blade(84, 172, 0, 6, 0, 0), RAISED), 0), Ease.DRIVE)
            .to(2.5, both(off(blade(30, 66, 0, 26, 0, 0), -110, 24, 0), .8), null)
            .to(3.2, both(off(blade(-10, 12, 0, 32, 0, 0), -70, 30, 0), 1), null)
            .to(4.4, both(off(blade(-22, -8, 0, 33, 0, 0), -60, 30, 0), 1), Ease.SNAP)
            .to(6.5, both(off(blade(-18, 0, 0, 33, 0, 0), -62, 30, 0), 1), Ease.SMOOTH);

    // The one arm that aims (BodyPose.aim): the point goes where the player looks, whatever the hips do behind it.
    private static final Strokes TSUKI = Strokes.from(off(blade(-112, 4, 0, 0, 0, 0), AHEAD))
            .to(SWING, off(blade(-126, 5, 0, 0, 0, 0), AHEAD), Ease.SNAP)
            .to(2.2, off(blade(-8, -1, 0, 10, 0, 0), BACK), Ease.DRIVE)
            .to(3.2, off(blade(0, 1, 0, 12, 0, 0), BACK), Ease.SNAP)
            .to(6.5, off(blade(-5, -1, 0, 11, 0, 0), BACK), Ease.SMOOTH);

    /** The arm reaching over its own shoulder for the grip, square to the blade as vanilla holds one. */
    private static final double REACH = 123, REACH_TILT = 12;
    private static final Strokes DRAWN = Strokes.from(off(blade(-30, 60, 4, 0, 0, 0), HANG))
            .to(GRIP, off(blade(REACH, REACH + 90, REACH_TILT, 0, 0, 0), SHEATH), Ease.SMOOTH)
            .to(3.4, off(blade(REACH + 3, REACH + 90, REACH_TILT, 0, 0, 0), SHEATH), Ease.SMOOTH)
            .to(CLEAR, off(blade(92, 176, 26, 0, 0, 0), SHEATH), Ease.DRIVE)
            .to(5.8, off(blade(24, 70, 34, 8, 0, 0), RIBS), null)
            .to(6.8, off(blade(-40, -34, 34, 14, 0, 0), BACK), null)
            .to(8, off(blade(-50, -46, 30, 14, 0, 0), BACK), Ease.SNAP)
            .to(DRAW, off(blade(-64, 14, 10, 4, 0, 0), HANG), Ease.SMOOTH);

    private static final Strokes SHEATHED = Strokes.from(off(blade(-58, 6, -10, 0, 0, 0), HANG))
            .to(1, off(blade(-38, 40, -30, 0, 0, 0), HANG), Ease.SNAP)
            .to(FLICK, off(blade(-56, -74, -42, 0, 0, 0), HANG), Ease.DRIVE)
            .to(2.6, off(blade(-52, -66, -42, 0, 0, 0), HANG), Ease.SMOOTH)
            .to(3.8, off(blade(36, 90, -8, 0, 0, 0), SHEATH), Ease.DRIVE)
            .to(OVER, off(blade(REACH, REACH + 92, REACH_TILT, 0, 0, 0), SHEATH), Ease.SNAP)
            .to(HOME, off(blade(REACH + 4, REACH + 94, REACH_TILT, 0, 0, 0), SHEATH), Ease.SMOOTH)
            .to(9.4, off(blade(REACH - 4, REACH + 86, REACH_TILT, 0, 0, 0), SHEATH), Ease.SNAP)
            .to(SHEATHE, off(blade(-60, 30, 4, 0, 0, 0), HANG), Ease.SMOOTH);

    /** The arms and the blade of one of the sword's gestures at an age in ticks. */
    public static Shape shape(ArmPose pose, float age) {
        return switch (pose) {
            case KATANA_KIRIAGE -> KIRIAGE.at(age);
            case KATANA_YOKO -> YOKO.at(age);
            case KATANA_KARATAKE -> KARATAKE.at(age);
            case KATANA_TSUKI -> TSUKI.at(age);
            case KATANA_DRAW -> DRAWN.at(age);
            case KATANA_SHEATHE -> SHEATHED.at(age);
            default -> KESA.at(age);
        };
    }

    // ------------------------------------------------------------------
    // The same, seen from the eyes
    // ------------------------------------------------------------------

    /**
     * One moment of a cut as the player making it sees it: where the hand is in front of the eye (blocks; right, up,
     * ahead), and the blade in the same tilted plane as {@link Shape}. A swing from the shoulder is wider than the view,
     * so here the hand is led across the view instead, and the arm follows it in from below.
     */
    public record Eye(float x, float y, float ahead, float blade, float tilt, float roll, float in, float grip) {
        Eye to(Eye b, float k) {
            return new Eye(x + (b.x - x) * k, y + (b.y - y) * k, ahead + (b.ahead - ahead) * k, blade + (b.blade - blade) * k,
                    tilt + (b.tilt - tilt) * k, roll + (b.roll - roll) * k, in + (b.in - in) * k, grip + (b.grip - grip) * k);
        }
    }

    public static Eye see(double x, double y, double ahead, double blade, double tilt, double roll) {
        return new Eye((float) x, (float) y, (float) ahead, (float) blade, (float) tilt, (float) roll, 0, 0);
    }

    public static Eye two(Eye e) { return new Eye(e.x, e.y, e.ahead, e.blade, e.tilt, e.roll, e.in, 1); }

    private static Eye in(Eye e, double in) { return new Eye(e.x, e.y, e.ahead, e.blade, e.tilt, e.roll, (float) in, e.grip); }

    public static final class Views {
        private record View(float age, Eye eye, Ease ease) {}
        private final List<View> views = new ArrayList<>();

        public static Views from(Eye first) {
            Views v = new Views();
            v.views.add(new View(0, first, Ease.SMOOTH));
            return v;
        }

        public Views to(double age, Eye eye, Ease ease) {
            views.add(new View((float) age, eye, ease));
            return this;
        }

        public Eye at(float age) {
            for (int i = 1; i < views.size(); i++) {
                View to = views.get(i);
                if (age >= to.age) continue;
                View from = views.get(i - 1);
                float k = Beats.between(age, from.age, to.age);
                return from.eye.to(to.eye, to.ease == null ? k : Beats.ease(to.ease, k));
            }
            return views.getLast().eye;
        }
    }

    private static final Views KESA_EYE = Views.from(see(.46, .02, .74, 96, 34, 0))
            .to(SWING, see(.50, .10, .72, 118, 34, 0), Ease.SNAP)
            .to(1.6, see(.36, .02, .82, 78, 40, 0), Ease.DRIVE)
            .to(2.3, see(.06, -.18, .92, 14, 46, 0), null)
            .to(THROUGH, see(-.22, -.34, .84, -48, 50, 0), null)
            .to(4.2, see(-.30, -.38, .80, -66, 52, 0), Ease.SNAP)
            .to(6.5, see(-.27, -.36, .80, -60, 52, 0), Ease.SMOOTH);

    private static final Views KIRIAGE_EYE = Views.from(see(-.26, -.34, .80, -62, 52, 140))
            .to(SWING, see(-.32, -.38, .78, -76, 54, 180), Ease.SNAP)
            .to(1.6, see(-.18, -.30, .86, -40, 50, 180), Ease.DRIVE)
            .to(2.3, see(.10, -.14, .92, 24, 44, 180), null)
            .to(THROUGH, see(.38, .06, .82, 80, 36, 180), null)
            .to(4.2, see(.46, .13, .76, 104, 34, 180), Ease.SNAP)
            .to(6.5, see(.44, .10, .76, 98, 34, 180), Ease.SMOOTH);

    private static final Views YOKO_EYE = Views.from(see(.46, -.06, .74, 96, 70, 50))
            .to(SWING, see(.52, -.12, .72, 122, 84, 0), Ease.SNAP)
            .to(1.6, see(.38, -.15, .84, 84, 88, 0), Ease.DRIVE)
            .to(2.3, see(.06, -.19, .94, 14, 92, 0), null)
            .to(THROUGH, see(-.24, -.22, .84, -52, 94, 0), null)
            .to(4.2, see(-.34, -.24, .78, -74, 94, 0), Ease.SNAP)
            .to(6.5, see(-.31, -.23, .78, -68, 94, 0), Ease.SMOOTH);

    private static final Views KARATAKE_EYE = Views.from(see(.24, .06, .74, 104, 10, 0))
            .to(1, two(see(.06, .22, .70, 134, 2, 0)), Ease.SNAP)
            .to(1.8, two(see(.05, .12, .82, 88, 0, 0)), Ease.DRIVE)
            .to(2.5, two(see(.04, -.12, .94, 34, 0, 0)), null)
            .to(3.2, two(see(.03, -.32, .90, -14, 0, 0)), null)
            .to(4.4, two(see(.03, -.38, .86, -30, 0, 0)), Ease.SNAP)
            .to(6.5, two(see(.03, -.36, .86, -24, 0, 0)), Ease.SMOOTH);

    private static final Views TSUKI_EYE = Views.from(in(see(.44, -.32, .56, 14, 0, 0), 4))
            .to(SWING, in(see(.48, -.34, .44, 12, 0, 0), 6), Ease.SNAP)
            .to(2.2, in(see(.14, -.24, 1.12, 13, 0, 0), 9), Ease.DRIVE)
            .to(3.2, in(see(.11, -.23, 1.22, 12, 0, 0), 9), Ease.SNAP)
            .to(6.5, in(see(.13, -.24, 1.14, 13, 0, 0), 9), Ease.SMOOTH);

    // Drawing and sheathing: the hand goes up past the side of the view and behind it, and comes back the same way.
    private static final Views DRAWN_EYE = Views.from(see(.52, -.62, .62, 60, 10, 0))
            .to(1.4, see(.66, -.08, .52, 110, 20, 0), Ease.SMOOTH)
            .to(GRIP, see(.72, .40, .16, 170, 24, 0), null)
            .to(3.6, see(.74, .46, .14, 170, 24, 0), Ease.SMOOTH)
            .to(CLEAR, see(.52, .16, .70, 116, 34, 0), Ease.DRIVE)
            .to(5.6, see(.22, -.08, .90, 48, 42, 0), null)
            .to(6.6, see(-.08, -.28, .88, -22, 48, 0), null)
            .to(8, see(-.13, -.32, .84, -34, 48, 0), Ease.SNAP)
            .to(DRAW, see(.40, -.36, .80, 50, 20, 0), Ease.SMOOTH);

    private static final Views SHEATHED_EYE = Views.from(see(.40, -.30, .80, 60, 0, 0))
            .to(1, see(.30, -.16, .82, 62, -20, 0), Ease.SNAP)
            .to(FLICK, see(.44, -.32, .84, -30, -44, 0), Ease.DRIVE)
            .to(2.6, see(.43, -.31, .84, -24, -44, 0), Ease.SMOOTH)
            .to(3.8, see(.42, .02, .80, 84, 6, 0), Ease.DRIVE)
            .to(OVER, see(.62, .30, .42, 160, 20, 0), Ease.SNAP)
            .to(MOUTH, see(.74, .46, .14, 172, 24, 0), Ease.SMOOTH)
            .to(HOME, see(.74, .40, .14, 172, 24, 0), Ease.SMOOTH)
            .to(SHEATHE, see(.60, -.80, .50, 60, 10, 0), Ease.SMOOTH);

    /** What the player sees of one of the sword's gestures at an age in ticks. */
    public static Eye eye(ArmPose pose, float age) {
        return switch (pose) {
            case KATANA_KIRIAGE -> KIRIAGE_EYE.at(age);
            case KATANA_YOKO -> YOKO_EYE.at(age);
            case KATANA_KARATAKE -> KARATAKE_EYE.at(age);
            case KATANA_TSUKI -> TSUKI_EYE.at(age);
            case KATANA_DRAW -> DRAWN_EYE.at(age);
            case KATANA_SHEATHE -> SHEATHED_EYE.at(age);
            default -> KESA_EYE.at(age);
        };
    }

    /** In front of the eye: the sword's size during a cut (its first-person {@code display} is .58) and the arm's, slimmer
     *  than a body's so it doesn't hide the blade, and as long, or its end shows; the model height the fist closes at; how much lower the other hand takes
     *  the grip; and how far the blade's flat is turned toward the eye, or a true cut would show only its back. */
    public static final float EYE_SIZE = .84F, EYE_ARM = .62F;
    private static final float PALM = 3.2F, UNDER = 3.4F, FACE = 28;

    /** The sword in front of the eye: from its model's sixteenths to blocks in the camera's space (y up, -z ahead). */
    public static Matrix4f eyeSword(Eye e, float main) {
        float tilt = rad(e.tilt), blade = rad(e.blade);
        Vector3f ahead = new Vector3f(0, 0, -1), up = new Vector3f((float) Math.sin(tilt), (float) Math.cos(tilt), 0);
        Quaternionf in = new Quaternionf().rotateY(rad(e.in));
        Vector3f point = in.transform(mix(ahead, up, blade)), edge = in.transform(mix(ahead, up, blade - (float) Math.PI / 2));
        Quaternionf turn = turn(new Vector3f(point).cross(edge), point, edge).rotateY(rad(e.roll + FACE));
        return new Matrix4f().translate(main * e.x, e.y, -e.ahead).rotate(main > 0 ? turn : mirror(turn))
                .scale(EYE_SIZE / 16).translate(-MID, -PALM, -MID);
    }

    /**
     * An arm behind the sword as it is drawn ({@code sword}, from {@link #eyeSword} or a blend of it), from the arm part's
     * pixels to the camera's space: the hand on the grip and the arm coming up from under the view. {@code second} is the
     * other hand, below the first; {@code k} brings an arm up from out of view (0) to the grip (1).
     */
    public static Matrix4f eyeArm(Matrix4f sword, float main, boolean second, float k) {
        Vector3f hand = sword.transformPosition(new Vector3f(MID, second ? PALM - UNDER : PALM, MID));
        if (main < 0) hand.x = -hand.x;
        float side = second ? -1 : 1;
        hand.lerp(new Vector3f(side * .5F, -1.1F, -.4F), 1 - k);
        Vector3f from = new Vector3f(side * .42F + .45F * hand.x, Math.min(-.8F, hand.y - .5F), Math.min(.1F, hand.z + .5F));
        Vector3f along = new Vector3f(hand).sub(from).normalize(), front = new Vector3f(0, 1, 0);
        front.fma(-front.dot(along), along).normalize();
        Quaternionf turn = turn(new Vector3f(front).cross(along), along, new Vector3f(front).negate());
        if (main < 0) { hand.x = -hand.x; turn = mirror(turn); side = -side; }
        return new Matrix4f().translate(hand).rotate(turn).scale(EYE_ARM / 16, 1.05F / 16, EYE_ARM / 16).translate(side, -FIST, 0);
    }

    /** Vanilla's own idle hold of the sword, in the same terms: {@code equip} is how far it has dipped (0 to 1). */
    public static Matrix4f idle(float main, float equip) {
        return new Matrix4f().translate(main * .56F, -.52F - .6F * equip, -.72F).translate(main * .2F / 16, 2.4F / 16, 1.13F / 16)
                .rotate(new Quaternionf().rotationXYZ(rad(90), main * rad(-60), main * rad(105))).scale(.58F / 16).translate(-MID, -MID, -MID);
    }

    /** Between two places of the sword, carried by its grip: {@code k} 0 is {@code a}, 1 is {@code b}. */
    public static Matrix4f mix(Matrix4f a, Matrix4f b, float k) {
        if (k <= 0) return new Matrix4f(a);
        if (k >= 1) return new Matrix4f(b);
        Vector3f grip = new Vector3f(MID, GRIP_Y, MID);
        Vector3f at = a.transformPosition(new Vector3f(grip)).lerp(b.transformPosition(new Vector3f(grip)), k);
        Quaternionf turn = a.getUnnormalizedRotation(new Quaternionf()).slerp(b.getUnnormalizedRotation(new Quaternionf()), k);
        float scale = a.getScale(new Vector3f()).x * (1 - k) + b.getScale(new Vector3f()).x * k;
        return new Matrix4f().translate(at).rotate(turn).scale(scale).translate(grip.negate());
    }

    // ------------------------------------------------------------------
    // Shapes to turns
    // ------------------------------------------------------------------

    /**
     * The same moment as turns, before the torso's own: the main arm's and the other arm's as model parts, the wrist's in
     * vanilla's held-item frame (what {@code ItemInHandLayer} has when it draws the item), and the blade's own frame.
     */
    public record Frame(Quaternionf main, Quaternionf off, Quaternionf wrist, Quaternionf sword) {}

    /** Vanilla's turn from the arm to the item in its hand, and the sword's own {@code display} turn in that hand. */
    private static final Quaternionf HAND = new Quaternionf().rotateX(-(float) Math.PI / 2).rotateY((float) Math.PI);
    static final Quaternionf HELD = new Quaternionf().rotationXYZ((float) Math.toRadians(10), (float) Math.PI, 0);

    /**
     * {@code pose} at {@code age} for a body whose main hand is on the right ({@code main} 1) or the left (-1).
     *
     * @param free the other hand is empty: only then can it take the grip
     */
    public static Frame frame(ArmPose pose, float age, float main, boolean free) {
        return frame(shape(pose, age), main, free);
    }

    public static Frame frame(Shape s, float main, boolean free) {
        float tilt = rad(s.tilt), arm = rad(s.arm), blade = rad(s.blade);
        Quaternionf plane = new Quaternionf().rotateX(rad(s.drop)), in = new Quaternionf().rotateY(-rad(s.in));
        Vector3f ahead = new Vector3f(0, 0, -1), up = new Vector3f(-(float) Math.sin(tilt), -(float) Math.cos(tilt), 0);
        Vector3f reach = in.transform(plane.transform(mix(ahead, up, arm)));
        Vector3f palm = in.transform(plane.transform(mix(ahead, up, arm + (float) Math.PI / 2)));
        // A model's arm hangs down +y with its front at -z.
        Quaternionf mainArm = turn(new Vector3f(reach).cross(new Vector3f(palm).negate()), reach, new Vector3f(palm).negate());
        Vector3f point = plane.transform(mix(ahead, up, blade)), edge = plane.transform(mix(ahead, up, blade - (float) Math.PI / 2));
        Quaternionf sword = turn(new Vector3f(point).cross(edge), point, edge).rotateY(rad(s.roll));
        Quaternionf wrist = new Quaternionf(mainArm).mul(HAND).conjugate().mul(sword).mul(new Quaternionf(HELD).conjugate());

        Quaternionf offArm = new Quaternionf().rotationZYX(rad(s.offZ), rad(s.offY), rad(s.offX));
        if (s.grip > 0 && free) {
            // The other fist closes under the main one.
            Vector3f hand = new Vector3f(reach).mul(FIST).add(-SHOULDER_X, SHOULDER_Y, 0).fma(-3.2F, point);
            Vector3f to = hand.sub(SHOULDER_X, SHOULDER_Y, 0).normalize();
            Vector3f front = new Vector3f(palm).fma(-palm.dot(to), to).normalize().negate();
            offArm.slerp(turn(new Vector3f(to).cross(front), to, front), s.grip);
        }
        return main > 0 ? new Frame(mainArm, offArm, wrist, sword)
                : new Frame(mirror(mainArm), mirror(offArm), mirror(wrist), mirror(sword));
    }

    /** A direction in the plane: {@code angle} from {@code ahead} toward {@code up}. */
    private static Vector3f mix(Vector3f ahead, Vector3f up, float angle) {
        return new Vector3f(ahead).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), up);
    }

    private static Quaternionf turn(Vector3f x, Vector3f y, Vector3f z) {
        return new Matrix3f(x.normalize(), new Vector3f(y).normalize(), new Vector3f(z).normalize()).getNormalizedRotation(new Quaternionf());
    }

    /** The same turn seen in a mirror that swaps left and right. */
    public static Quaternionf mirror(Quaternionf q) { return new Quaternionf(q.x, -q.y, -q.z, q.w); }

    private static float rad(float degrees) { return (float) Math.toRadians(degrees); }

    // ------------------------------------------------------------------
    // Between the sheath and the hand
    // ------------------------------------------------------------------

    /** Where the fist holds the sword, in vanilla's held-item frame and model pixels: the wrist turns it about this. */
    public static final Vector3fc PIVOT = new Vector3f(0, -2, .3F);
    /** The sword's size on a body, as its own {@code display} has it in a hand. */
    public static final float SIZE = .9F;
    /** On the back: where the sheath's mouth sits, behind the main shoulder, in the body part's pixels (right-handed), and
     *  how far it leans from upright, its foot toward the other hip. */
    public static final float MOUTH_X = -3.2F, MOUTH_Y = .3F, MOUTH_Z = 4, LEAN = 30, SETTLE = 3;
    /** The model's heights of the grip's middle and of the sheath's mouth, and its middle line. */
    private static final float GRIP_Y = 3, MOUTH_AT = 7.6F, MID = 8;
    /** How far out of the mouth the sword is slid when it changes between the sheath and the hand, in pixels. */
    private static final float SLIDE = 6;

    /**
     * The sheath on the back of a body whose main hand is on the right ({@code main} 1) or left (-1): from the sword
     * model's own space (sixteenths, before the item's half-block shift) to the body part's pixels. {@code out} slides a
     * sword out along it; {@code off} is how much further from the back it hangs, over armour.
     */
    public static Matrix4f sheath(float main, float out, float off) {
        float lean = rad(LEAN), settle = rad(SETTLE);
        Vector3f down = new Vector3f((float) Math.sin(lean), (float) Math.cos(lean), -(float) Math.sin(settle)).normalize();
        Vector3f edge = new Vector3f((float) Math.cos(lean), -(float) Math.sin(lean), 0);
        Quaternionf turn = turn(new Vector3f(down).cross(edge), down, new Vector3f(down).cross(edge).cross(down));
        Vector3f at = new Vector3f(MOUTH_X, MOUTH_Y, MOUTH_Z + off).fma(-out, down);
        if (main < 0) { turn = mirror(turn); at.x = -at.x; }
        return new Matrix4f().translate(at).rotate(turn).scale(SIZE).translate(-MID, -MOUTH_AT, -MID);
    }

    /** How much the sword belongs to the sheath rather than the hand during a gesture: 1 in the sheath, 0 in the hand. */
    public static float home(ArmPose pose, float age) {
        if (pose == ArmPose.KATANA_DRAW) return 1 - Beats.move(age, GRIP + .4F, CLEAR, Ease.SMOOTH);
        if (pose == ArmPose.KATANA_SHEATHE) return Beats.move(age, OVER - .6F, MOUTH, Ease.SMOOTH);
        return 0;
    }

    /** How far the sword is slid out of the sheath during a gesture, in pixels. */
    public static float slid(ArmPose pose, float age) {
        if (pose == ArmPose.KATANA_DRAW) return SLIDE * Beats.move(age, GRIP, CLEAR - .6F, Ease.DRIVE);
        if (pose == ArmPose.KATANA_SHEATHE) return SLIDE * (1 - Beats.move(age, MOUTH, HOME, Ease.DRIVE));
        return 0;
    }

    /** From the sword model's own space to vanilla's held-item frame, in pixels: its {@code display} in a hand, turned by a wrist. */
    public static Matrix4f held(Quaternionf wrist) {
        return new Matrix4f().translate(PIVOT).rotate(wrist).translate(-PIVOT.x(), -PIVOT.y(), -PIVOT.z())
                .translate(0, .95F, 1.1F).rotate(HELD).scale(SIZE).translate(-MID, -MID, -MID);
    }

    // ------------------------------------------------------------------
    // The body under them
    // ------------------------------------------------------------------

    private static final Beats KESA_BODY = Beats.from(BodyPose.torso(-4, -20, 5).hips(.6, -.6).stand(1, -1.5, .8, 2).head(2, .2))
            .to(SWING, BodyPose.torso(-6, -28, 7).hips(.8, -1).stand(1, -2, .8, 2.6).head(3, .2), Ease.SNAP)
            .to(2.3F, BodyPose.torso(16, 30, -8).hips(-.6, 1.8).stand(1.2, 4, 1, -3.6).head(4, .15), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(23, 40, -10).hips(-.8, 2.2).stand(1.2, 4.6, 1, -4.2).head(3, .15), Ease.SNAP)
            .to(6.5F, BodyPose.torso(20, 36, -9).hips(-.7, 2).stand(1.2, 4.4, 1, -4).head(2, .15), Ease.SMOOTH);

    private static final Beats KIRIAGE_BODY = Beats.from(BodyPose.torso(20, 34, -9).hips(-.7, 1.6).stand(1.2, 4, 1, -4).head(2, .15))
            .to(SWING, BodyPose.torso(24, 34, -9).hips(-.9, 1.4).stand(1.4, 4.4, 1.4, -4.2).head(4, .15), Ease.SNAP)
            .to(2.3F, BodyPose.torso(2, -10, 5).hips(.4, 1.2).stand(1.2, 2.4, 1, -2.4).head(0, .2), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(-9, -30, 10).hips(.9, .8).stand(1.2, 1.8, 1, -2).head(-2, .2), Ease.SNAP)
            .to(6.5F, BodyPose.torso(-6, -26, 8).hips(.8, .6).stand(1.2, 1.8, 1, -2).head(0, .2), Ease.SMOOTH);

    private static final Beats YOKO_BODY = Beats.from(BodyPose.torso(0, -30, 6).hips(.8, 0).stand(1.6, 0, 1.6, .8).head(0, .15))
            .to(SWING, BodyPose.torso(3, -46, 5).hips(1.2, -.4).stand(2.4, -1.6, 2, 2).head(3, .15), Ease.SNAP)
            .to(2.3F, BodyPose.torso(9, 26, -3).hips(-.4, 1.4).stand(3, 2.4, 2.4, -2.4).head(3, .12), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(11, 50, -5).hips(-1, 1.8).stand(3.2, 3.4, 2.6, -3.2).head(2, .12), Ease.SNAP)
            .to(6.5F, BodyPose.torso(10, 45, -4).hips(-.9, 1.6).stand(3.2, 3.2, 2.6, -3).head(1, .12), Ease.SMOOTH);

    private static final Beats KARATAKE_BODY = Beats.from(BodyPose.torso(-8, 0, 0).hips(0, -.6).stand(.6, 1, .6, -1).head(-2, .3))
            .to(1, BodyPose.torso(-17, -5, 1).hips(0, -1.2).lift(.6).stand(.4, .6, .4, -.8).head(-6, .4), Ease.SNAP)
            .to(2.5F, BodyPose.torso(22, 5, 0).hips(0, 2.6).stand(1, 5.6, 1.2, -5).head(6, .3), Ease.DRIVE)
            .to(4, BodyPose.torso(34, 6, 0).hips(0, 3).stand(1, 6.4, 1.4, -5.6).head(4, .3), Ease.SNAP)
            .to(6.5F, BodyPose.torso(30, 6, 0).hips(0, 2.8).stand(1, 6.2, 1.4, -5.4).head(0, .25), Ease.SMOOTH);

    private static final Beats TSUKI_BODY = Beats.from(BodyPose.torso(8, -28, 2).hips(0, -.6).stand(.8, -2, .6, 2).head(0, .1).aim(1, 0))
            .to(SWING, BodyPose.torso(10, -40, 3).hips(.4, -1.2).stand(1, -3, .8, 2.8).head(2, .1).aim(1, 0), Ease.SNAP)
            .to(2.3F, BodyPose.torso(15, 38, -3).hips(-.2, 3.2).stand(.6, 6.4, 1, -5.8).head(0, .1).aim(1, 0), Ease.DRIVE)
            .to(3.4F, BodyPose.torso(18, 46, -4).hips(-.2, 3.8).stand(.6, 7, 1, -6.4).head(0, .1).aim(1, 0), Ease.SNAP)
            .to(6.5F, BodyPose.torso(16, 42, -3).hips(-.2, 3.4).stand(.6, 6.8, 1, -6).head(0, .1).aim(1, 0), Ease.SMOOTH);

    private static final Beats DRAW_BODY = Beats.from(BodyPose.torso(0, 0, 0).stand(0, 0, 0, 0))
            .to(GRIP, BodyPose.torso(11, 16, 9).hips(-.6, .4).stand(1, -1.4, .8, 1.6).head(4, .3), Ease.SMOOTH)
            .to(CLEAR, BodyPose.torso(-2, -20, 5).hips(.4, -.2).stand(1, -1.4, .8, 1.8).head(0, .2), Ease.DRIVE)
            .to(6.8F, BodyPose.torso(14, 24, -6).hips(-.4, 1.4).stand(1, 2.4, .8, -2).head(3, .15), Ease.SNAP)
            .to(DRAW, BodyPose.torso(2, 6, 0).hips(0, .4).stand(.6, .8, .4, -.6).head(0, .2), Ease.SMOOTH);

    private static final Beats SHEATHE_BODY = Beats.from(BodyPose.torso(0, 4, 0).stand(.4, .4, .4, -.4))
            .to(FLICK, BodyPose.torso(6, -12, 5).hips(.6, 0).stand(1, .8, .8, -.6).head(4, .2), Ease.SNAP)
            .to(OVER, BodyPose.torso(8, 12, 8).hips(-.4, .2).stand(1, -.8, .8, 1).head(2, .25), Ease.SMOOTH)
            .to(HOME, BodyPose.torso(12, 17, 9).hips(-.6, .4).stand(1, -1, .8, 1.2).head(10, .3), Ease.SMOOTH)
            .to(9.4F, BodyPose.torso(8, 12, 6).hips(-.4, .3).stand(1, -.8, .8, 1).head(6, .3), Ease.SNAP)
            .to(SHEATHE, BodyPose.torso(0, 0, 0).stand(0, 0, 0, 0), Ease.SMOOTH);

    /** The body under one of the sword's gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case KATANA_KESA -> KESA_BODY.at(age);
            case KATANA_KIRIAGE -> KIRIAGE_BODY.at(age);
            case KATANA_YOKO -> YOKO_BODY.at(age);
            case KATANA_KARATAKE -> KARATAKE_BODY.at(age);
            case KATANA_TSUKI -> TSUKI_BODY.at(age);
            case KATANA_DRAW -> DRAW_BODY.at(age);
            case KATANA_SHEATHE -> SHEATHE_BODY.at(age);
            default -> BodyPose.NONE;
        };
    }
}
