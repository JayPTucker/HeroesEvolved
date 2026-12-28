package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;

import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.reborn.NineFifteenGeometry;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.time.wayback.WakeGeometry;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How a story actor's whole body moves in each {@link Pose}, on the shared rig ({@code motion/BodyPose}): the arms, legs
 * and head as model angles, and the waist, hips and feet as a {@link BodyPose}, at any age in ticks since the pose began.
 * {@code StoryActorRenderer} draws it and blends from the pose before ({@link #blend}), so nothing pops.
 *
 * <p>Moves follow the animation skill: the body leads and the arm arrives last, a wind-up, a snap and a held shape that
 * look nothing alike, overshoot and settle, and a held pose that breathes. A fight's strike is set on the very tick the
 * script lands it, so its wind-up is a pose of its own ({@link Pose#WIND}) a few ticks before.
 *
 * <p>A frame is a flat array (so two can be blended number by number): how much of vanilla's arms and legs to replace,
 * the four limbs' angles, the head's nod and turn on top of where the actor looks, whether each arm aims along that look,
 * the body pose, how far the whole model drops (kneeling), how far it is laid back (on the ground, 0 to 1), and how far
 * each knee folds (the actor model draws a bent leg as thigh and shin, {@code StoryActorRenderer}).
 */
public final class ActorMotion {
    public static final int ARMS = 0, LEGS = 1, RIGHT_ARM = 2, LEFT_ARM = 5, RIGHT_LEG = 8, LEFT_LEG = 11, HEAD = 14,
            AIM_RIGHT = 16, AIM_LEFT = 17, BODY = 18, DROP = BODY + BodyPose.SIZE, LAID = DROP + 1, KNEES = LAID + 1,
            SIZE = KNEES + 2;

    private static final float PI = (float) Math.PI, HALF = PI / 2;
    /**
     * One knee down, on real knees: the back thigh nearly straight down with its shin folded flat behind it on the road,
     * the front thigh well forward with its shin upright and the foot planted, and the hips dropped to match. In model
     * pixels (thigh and shin 6 each, 4 thick): the back knee puts the hips 6 cos(back) + 2 up, the front thigh is then
     * acos((hips - 6) / 6) forward, and the drop is what is left of the standing 12, at 0.9375/16 of a block a pixel.
     */
    static final float KNEE_BACK = .15F, FOLD_BACK = HALF - KNEE_BACK, KNEE_FRONT = -1.243F, FOLD_FRONT = 1.243F,
            KNEE_DROP = .238F;

    /** How long HELD and LEAP take to go from upright to stretched out in the air, in ticks (the renderer turns the body). */
    public static final float OVER = 9;

    private ActorMotion() {}

    /** A frame being built: everything vanilla's until a part is set. */
    static final class Shape {
        final float[] v = new float[SIZE];

        Shape() { System.arraycopy(BodyPose.NONE.values(), 0, v, BODY, BodyPose.SIZE); }

        Shape copy() { Shape s = new Shape(); System.arraycopy(v, 0, s.v, 0, SIZE); return s; }

        Shape arms(float rx, float ry, float rz, float lx, float ly, float lz) {
            v[ARMS] = 1;
            v[RIGHT_ARM] = rx; v[RIGHT_ARM + 1] = ry; v[RIGHT_ARM + 2] = rz;
            v[LEFT_ARM] = lx; v[LEFT_ARM + 1] = ly; v[LEFT_ARM + 2] = lz;
            return this;
        }

        Shape legs(float rx, float rz, float lx, float lz) {
            v[LEGS] = 1;
            v[RIGHT_LEG] = rx; v[RIGHT_LEG + 2] = rz;
            v[LEFT_LEG] = lx; v[LEFT_LEG + 2] = lz;
            return this;
        }

        /** The chin dropped by {@code nod} degrees (raised when negative) and the face turned {@code turn} degrees, on top of the look. */
        Shape head(float nod, float turn) { v[HEAD] = (float) Math.toRadians(nod); v[HEAD + 1] = (float) Math.toRadians(turn); return this; }

        Shape aim(float right, float left) { v[AIM_RIGHT] = right; v[AIM_LEFT] = left; return this; }

        Shape body(BodyPose pose) { System.arraycopy(pose.values(), 0, v, BODY, BodyPose.SIZE); return this; }

        Shape drop(float blocks) { v[DROP] = blocks; return this; }

        Shape laid(float k) { v[LAID] = k; return this; }

        /** How far each knee folds the shin back from straight, in radians. */
        Shape knees(float right, float left) { v[KNEES] = right; v[KNEES + 1] = left; return this; }

        /** Adds to one number: for the waves that keep a held shape alive. */
        Shape add(int i, float by) { v[i] += by; return this; }
    }

    /** A pose's frames at ages in ticks, eased between, like {@link Beats} for the whole body. */
    static final class Track {
        private record Key(float age, float[] frame, Ease ease) {}
        private final List<Key> keys = new ArrayList<>();

        Track(Shape first) { keys.add(new Key(0, first.v, Ease.SMOOTH)); }

        Track to(float age, Shape shape, Ease ease) { keys.add(new Key(age, shape.v, ease)); return this; }

        float[] at(float age) {
            for (int i = 1; i < keys.size(); i++) {
                Key to = keys.get(i);
                if (age >= to.age) continue;
                Key from = keys.get(i - 1);
                return lerp(from.frame, to.frame, Beats.ease(to.ease, Beats.between(age, from.age, to.age)));
            }
            return keys.getLast().frame.clone();
        }
    }

    static float[] lerp(float[] a, float[] b, float k) {
        float[] out = new float[SIZE];
        for (int i = 0; i < SIZE; i++) out[i] = a[i] + (b[i] - a[i]) * k;
        return out;
    }

    private static Shape shape() { return new Shape(); }

    private static float wave(float age, float period, double size) { return (float) Beats.wave(age, period, size); }

    // ------------------------------------------------------------------
    // The poses
    // ------------------------------------------------------------------

    private static final Map<Pose, Track> TRACKS = new EnumMap<>(Pose.class);

    /** The arms hanging easy, for poses that only use the body. */
    private static Shape easy() { return shape().arms(.05F, 0, .06F, .05F, 0, -.06F); }

    static {
        // On the ground ---------------------------------------------------------------------------------------------

        // A neighbour's hello: the weight goes onto one hip, the hand comes up beside the head (the arm last), and waves.
        // Raised past the shoulder, the arm's roll turns round: a negative roll keeps the hand out to the side, where a
        // positive one (outward for a hanging arm) swings it across the face.
        TRACKS.put(Pose.WAVE, new Track(shape().arms(-.4F, 0, .1F, .05F, 0, -.06F)
                .body(BodyPose.torso(2, -6, 0).stand(.5, 0, .5, 0)).head(-4, 0))
                .to(3, shape().arms(-2.6F, -.1F, -.34F, .1F, 0, -.1F)
                        .body(BodyPose.torso(-3, 8, -5).hips(.8, 0).stand(1, -.5, .5, .5)).head(-6, 0), Ease.SNAP)
                .to(5, shape().arms(-2.5F, -.1F, -.26F, .1F, 0, -.1F)
                        .body(BodyPose.torso(-2, 7, -4).hips(.6, 0).stand(1, -.5, .5, .5)).head(-5, 0), Ease.SMOOTH));
        // Talking: one hand then the other turns over as he makes a point; a little lean in.
        TRACKS.put(Pose.TALK, new Track(shape().arms(-.5F, -.25F, .08F, -.3F, .3F, -.06F)
                .body(BodyPose.torso(4, 5, 0)).head(0, 0))
                .to(5, shape().arms(-.62F, -.3F, .1F, -.35F, .32F, -.06F).body(BodyPose.torso(5, 6, 0)).head(2, 0), Ease.SMOOTH));
        // Something shook the building: a flinch (shoulders up, hands half raised, the body jerks back), then frozen,
        // eyes up, listening.
        TRACKS.put(Pose.STARTLE, new Track(shape().arms(-1.15F, -.35F, .4F, -1.05F, .4F, -.4F)
                .body(BodyPose.torso(-10, -12, 0).hips(0, -1.2).stand(1.5, -1.5, 1.5, 2)).head(-14, 11))
                .to(4, shape().arms(-.85F, -.3F, .3F, -.8F, .32F, -.3F)
                        .body(BodyPose.torso(-4, -6, 0).hips(0, -.6).stand(1.5, -1, 1.5, 1.5)).head(-16, 6), Ease.SMOOTH));
        // Pointing up the avenue, the body turned after the arm's line.
        TRACKS.put(Pose.POINT, new Track(shape().arms(-1.2F, 0, .2F, -.2F, 0, -.1F).aim(1, 0)
                .body(BodyPose.torso(2, 4, 0).stand(1, -1, 1, 1)))
                .to(3, shape().arms(-HALF, -.05F, 0, -.3F, .2F, -.12F).aim(1, 0)
                        .body(BodyPose.torso(6, 18, 0).aim(1, 0).hips(0, .6).stand(1.5, -2.5, 1, 2)), Ease.SNAP));
        // Both hands out to him, palms up, leaning in, the shoulders catching with each sob.
        TRACKS.put(Pose.PLEAD, new Track(shape().arms(-1.05F, -.3F, 0, -1.05F, .3F, 0)
                .body(BodyPose.torso(12, 0, 0).hips(0, .8).stand(1, -2, 1, 2.5)).head(-10, 0)));
        // The shove: drawn in, then everything driven through both palms on a long step.
        TRACKS.put(Pose.SHOVE, new Track(shape().arms(-1.0F, -.2F, 0, -1.0F, .2F, 0)
                .body(BodyPose.torso(-6, 0, 0).hips(0, -1).stand(1, -1.5, 1, 1)))
                .to(3, shape().arms(-1.62F, -.12F, 0, -1.62F, .12F, 0)
                        .body(BodyPose.torso(18, 0, 0).hips(0, 3).stand(1.2, -4.5, 1.2, 3.5)).head(-6, 0), Ease.DRIVE)
                .to(7, shape().arms(-1.5F, -.12F, 0, -1.5F, .12F, 0)
                        .body(BodyPose.torso(14, 0, 0).hips(0, 2.4).stand(1.2, -4.5, 1.2, 3.5)).head(-4, 0), Ease.SMOOTH));
        // The stun gun held out along his look, bladed behind it, the other hand under the grip.
        TRACKS.put(Pose.AIM, new Track(shape().arms(-1.1F, -.06F, 0, -1.0F, .5F, 0).aim(1, 1)
                .body(BodyPose.torso(2, 4, 0).aim(1, 1).stand(1.2, -2, 1.2, 2)))
                .to(4, shape().arms(-HALF, -.06F, 0, -HALF + .1F, .5F, 0).aim(1, 1)
                        .body(BodyPose.torso(5, 14, 0).aim(1, 1).hips(0, .5).stand(1.5, -3.5, 1.5, 3)), Ease.SNAP));
        // Holding someone by the shoulders (or taking hold of Sylar in the air).
        TRACKS.put(Pose.REACH, new Track(shape().arms(-1.2F, .2F, 0, -1.2F, -.2F, 0).body(BodyPose.torso(6, 0, 0)))
                .to(3, shape().arms(-1.4F, .3F, 0, -1.4F, -.3F, 0).body(BodyPose.torso(14, 0, 0).hips(0, 1.2)).head(4, 0), Ease.SNAP));
        // One palm laid flat on the glass, leaning on it, head bowed.
        TRACKS.put(Pose.HAND_ON_GLASS, new Track(shape().arms(-1.45F, -.05F, 0, .1F, 0, -.05F)
                .body(BodyPose.torso(8, 10, 0).hips(0, .6).stand(1, -2.5, 1, 2)).head(8, 0)));
        // The palm in the corner of a window: turned in from the shoulder until it is in front of the face, and just under the eyes.
        TRACKS.put(Pose.AT_WINDOW, new Track(shape().arms(-1.2F, -.2F, 0, .08F, 0, -.05F).body(BodyPose.torso(2, 0, 0)))
                .to(5, shape().arms(-1.8F, -.4F, 0, .1F, 0, -.05F).body(BodyPose.torso(4, 0, 0).hips(0, .4).stand(.6, -1.4, .6, 1.2)).head(-4, 0), Ease.SMOOTH));
        // Down on one knee, doubled over: the front foot planted ahead, the back leg folded under him to the knee.
        TRACKS.put(Pose.KNEEL, new Track(shape().arms(-.6F, 0, .3F, -.6F, 0, -.3F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(20, 0, 0)).head(24, 0).drop(KNEE_DROP)));
        // Snatched up off that knee by the ribs, and hung there: arched off whatever has hold, both hands dragging at it.
        TRACKS.put(Pose.SNARED, new Track(shape().arms(-.6F, 0, .3F, -.6F, 0, -.3F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(20, 0, 0)).head(24, 0).drop(KNEE_DROP))
                .to(5, shape().arms(-1.5F, 0, .7F, -1.3F, 0, -.8F).legs(-.5F, .1F, .2F, -.1F).knees(.8F, .7F)
                        .body(BodyPose.torso(-22, 0, 0)).head(-30, 0), Ease.SNAP)
                .to(13, shape().arms(-.82F, -.62F, 0, -.9F, .62F, 0).legs(-.12F, .07F, .16F, -.09F).knees(.35F, .55F)
                        .body(BodyPose.torso(-8, 0, 0)).head(-12, 0), Ease.SMOOTH));
        // Ted: on both knees (each like a kneel's back leg, the shins flat on the road), arms flung out, arched back with
        // what is coming up through him. Without folded knees it read as a lunge in the film's close shot of him.
        TRACKS.put(Pose.GLOW, new Track(shape().arms(-.3F, 0, 1.25F, -.3F, 0, -1.25F).legs(KNEE_BACK, .1F, KNEE_BACK, -.1F)
                .knees(FOLD_BACK, FOLD_BACK).body(BodyPose.torso(-14, 0, 0)).head(-38, 0).drop(KNEE_DROP)));
        // Ted's last six seconds (the film's beats, LastDayFinale.Finale.TED_*): kneeling, arched and shaking, as in GLOW;
        // a push off the right foot, folded forward over it, head down; up on his feet, wide and arched, the right arm
        // flung high and the left lower and late, chin to the sky; folded down into a crouch round the light, arms
        // crossed in over his chest; thrown open as he goes, everything flung wide.
        Shape kneeling = shape().arms(-.3F, 0, 1.25F, -.3F, 0, -1.25F).legs(KNEE_BACK, .1F, KNEE_BACK, -.1F)
                .knees(FOLD_BACK, FOLD_BACK).body(BodyPose.torso(-14, 0, 0)).head(-38, 0).drop(KNEE_DROP);
        Shape tall = shape().arms(-.55F, 0, 2.25F, -.25F, 0, -1.55F).legs(-.05F, .2F, .08F, -.2F)
                .body(BodyPose.torso(-26, 6, 0).stand(1.6, -1.5, 1.6, 2)).head(-42, -6);
        Shape folded = shape().arms(-1.25F, .7F, -.15F, -1.1F, -.75F, .2F).legs(KNEE_FRONT, .14F, KNEE_FRONT, -.14F)
                .knees(FOLD_FRONT, FOLD_FRONT).body(BodyPose.torso(42, 0, 0)).head(30, 0).drop(KNEE_DROP);
        Shape open = shape().arms(-.75F, 0, 2.05F, -.65F, 0, -2.1F).legs(-.25F, .22F, -.25F, -.22F).knees(.6F, .6F)
                .body(BodyPose.torso(-30, 0, 0)).head(-46, 0).drop(.12F);
        int rise = LastDayFinale.Finale.TED_RISE, tall0 = LastDayFinale.Finale.TED_TALL, fold = LastDayFinale.Finale.TED_FOLD,
                crouched = LastDayFinale.Finale.TED_CROUCHED, thrown = LastDayFinale.Finale.TED_OPEN;
        TRACKS.put(Pose.SURGE, new Track(kneeling).to(rise, kneeling.copy(), Ease.SMOOTH)
                .to(rise + 8, shape().arms(-.45F, 0, .5F, -.2F, 0, -.9F).legs(KNEE_FRONT, .1F, KNEE_BACK, -.08F)
                        .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(26, 0, 0)).head(18, 0).drop(.16F), Ease.SMOOTH)
                .to(tall0, tall, Ease.SNAP)
                .to(fold, tall.copy(), Ease.SMOOTH)
                .to(crouched, folded, Ease.SMOOTH)
                .to(thrown, folded.copy(), Ease.SMOOTH)
                // The snap open: a tenth past, then back (it lasts the four ticks left before he goes).
                .to(thrown + 2, open.copy().add(BODY, -.08F).add(RIGHT_ARM + 2, .12F).add(LEFT_ARM + 2, -.12F), Ease.SNAP)
                .to(thrown + 4, open, Ease.SMOOTH));
        // The left wrist brought up across the chest, the right hand pulling the cuff back, head bowed to read it.
        TRACKS.put(Pose.WATCH, new Track(shape().arms(-1.1F, -.35F, 0, -1.35F, .55F, .1F)
                .body(BodyPose.torso(6, -8, 0)).head(30, 11)));
        // Shut in a pod: palms on the glass in front, no higher than the waist (the hands must stay inside it).
        TRACKS.put(Pose.SEALED, new Track(shape().arms(-.47F, -.18F, 0, -.47F, .18F, 0).body(BodyPose.torso(3, 0, 0)).head(-7, 0)));
        // Pinned on his back under the slab: one hand pushing at it, the other reaching up, the head lifted to see.
        TRACKS.put(Pose.PINNED, new Track(shape().arms(-2.3F, .1F, .25F, -.55F, 0, -.5F).head(-20, 0).laid(1)));
        // Lying still under the stone, the head fallen to one side.
        TRACKS.put(Pose.DEAD, new Track(shape().arms(.1F, 0, .55F, -.25F, 0, -.18F).legs(.05F, .08F, -.05F, -.1F)
                .head(0, 43).laid(1)));
        // A child sitting in the road by her mother, knees up, hands over her face, folded over and shaking with sobs.
        TRACKS.put(Pose.CRY, new Track(shape().arms(-2.05F, .55F, 0, -2.05F, -.55F, 0).legs(-1.4F, .12F, -1.4F, -.12F)
                .body(BodyPose.torso(24, 0, 0)).head(30, 0).drop(.6F)));
        // In someone's arms: hers round their neck, her knees drawn up, her face in their shoulder.
        TRACKS.put(Pose.CLING, new Track(shape().arms(-2.6F, -.55F, .1F, -2.6F, .55F, -.1F).legs(-1.1F, .1F, -.9F, -.1F)
                .body(BodyPose.torso(14, 0, 0)).head(20, 20)));

        // In somebody's arms: folded at the hips and knees over one of them, back against the other; one arm round the neck, the
        // other hand closed in the front of their clothes, and the face turned in to them (the renderer lays the whole of it back).
        TRACKS.put(Pose.CARRIED, new Track(shape().arms(-1.25F, -.85F, 0, -1.15F, 0, -.85F).legs(-.86F, .05F, -.72F, -.05F)
                .body(BodyPose.torso(14, 0, 0)).head(24, -30).knees(1.42F, 1.22F)));

        // In the air ------------------------------------------------------------------------------------------------

        // Held up by his own power: arms a little out, legs hanging and drifting, the chest rising.
        TRACKS.put(Pose.HOVER, new Track(shape().arms(-.15F, 0, .35F, -.15F, 0, -.35F).legs(.12F, .05F, -.05F, -.05F)
                .body(BodyPose.torso(4, 0, 0))));
        // Lying along the line of flight (the renderer turns the body): fist first, the other arm back, the head up.
        TRACKS.put(Pose.FLY, new Track(shape().arms(-PI + .1F, 0, .05F, .2F, 0, -.12F).legs(.04F, .02F, -.04F, -.02F).head(-62, 0)));
        // The wind-up before a blow: the body turned away, the striking arm drawn back, the other up as a guard, the eyes
        // never leaving the target.
        TRACKS.put(Pose.WIND, new Track(shape().arms(.2F, 0, .35F, -.9F, .25F, 0).legs(.2F, .05F, -.25F, -.05F)
                .body(BodyPose.torso(-4, -20, 0)))
                .to(5, shape().arms(.75F, .1F, .55F, -1.05F, .35F, 0).legs(.3F, .08F, -.35F, -.05F)
                        .body(BodyPose.torso(-8, -38, 4)).head(4, 0), Ease.SMOOTH));
        // The blow: the hips and shoulders whip round, the arm arrives last, a tenth past its line, and the other is
        // flung back; then held, still turned into it.
        TRACKS.put(Pose.STRIKE, new Track(shape().arms(-HALF - .2F, 0, -.05F, .7F, 0, -.5F).aim(1, 0).legs(.45F, .1F, -.35F, -.05F)
                .body(BodyPose.torso(12, 34, 0).aim(1, 0)).head(-4, 0))
                .to(3, shape().arms(-HALF, 0, 0, .55F, 0, -.45F).aim(1, 0).legs(.3F, .05F, -.25F, -.05F)
                        .body(BodyPose.torso(9, 26, 0).aim(1, 0)), Ease.SMOOTH));
        // Thrown end over end (the renderer spins the body): limbs flung wide.
        TRACKS.put(Pose.TUMBLE, new Track(shape().arms(0, 0, 2.3F, 0, 0, -2.3F).legs(0, .5F, 0, -.5F).head(23, 0)));
        // Sylar's grip across the sky: the hand out at whoever he holds, fingers clawed, leaning back against the weight
        // of it, the other arm braced low.
        TRACKS.put(Pose.GRIP, new Track(shape().arms(-HALF, 0, 0, .35F, 0, -.4F).aim(1, 0).legs(.25F, .05F, -.15F, -.05F)
                .body(BodyPose.torso(-6, 22, 0).aim(1, 0)).head(-6, 0))
                .to(6, shape().arms(-HALF, 0, 0, .5F, 0, -.55F).aim(1, 0).legs(.35F, .05F, -.2F, -.05F)
                        .body(BodyPose.torso(-12, 28, -6).aim(1, 0)).head(-8, 0), Ease.SMOOTH));
        // The hurl: whatever he held is flung away with the whole body, the hand sweeping across and open.
        TRACKS.put(Pose.THROW, new Track(shape().arms(-1.2F, .9F, 0, .3F, 0, -.5F).legs(.3F, .05F, -.3F, -.05F)
                .body(BodyPose.torso(-6, 32, 0)).head(-6, 0))
                .to(3, shape().arms(-1.75F, -.95F, .45F, .7F, 0, -.7F).legs(-.35F, .1F, .4F, -.05F)
                        .body(BodyPose.torso(16, -42, 8)).head(4, -11), Ease.DRIVE)
                .to(9, shape().arms(-1.5F, -.8F, .35F, .55F, 0, -.6F).legs(-.25F, .08F, .3F, -.05F)
                        .body(BodyPose.torso(12, -34, 6)).head(2, -6), Ease.SMOOTH));
        // Peter's lightning: both palms driven out along his look, the chest behind them, the legs flung back.
        TRACKS.put(Pose.BOLT, new Track(shape().arms(-HALF - .15F, -.15F, 0, -HALF - .15F, .15F, 0).aim(1, 1).legs(.55F, .05F, .4F, -.05F)
                .body(BodyPose.torso(16, 6, 0).aim(1, 1)).head(-6, 0))
                .to(4, shape().arms(-HALF, -.12F, 0, -HALF, .12F, 0).aim(1, 1).legs(.4F, .05F, .3F, -.05F)
                        .body(BodyPose.torso(10, 4, 0).aim(1, 1)).head(-2, 0), Ease.SMOOTH));
        // A blow taken: folded back round it, head snapped back, arms flung; then coming back to himself.
        TRACKS.put(Pose.HIT, new Track(shape().arms(.6F, 0, 1.2F, .4F, 0, -1.1F).legs(-.6F, .15F, -.3F, -.1F)
                .body(BodyPose.torso(-28, -14, 10)).head(-28, 17))
                .to(10, shape().arms(.1F, 0, .55F, .05F, 0, -.5F).legs(-.2F, .1F, -.05F, -.05F)
                        .body(BodyPose.torso(-6, -4, 3)).head(-6, 0), Ease.SMOOTH));
        // Both fists raised over the head, arched, then hammered down with the whole body behind them.
        TRACKS.put(Pose.SLAM, new Track(shape().arms(-2.9F, .1F, .25F, -2.9F, -.1F, -.25F).legs(.3F, .05F, .2F, -.05F)
                .body(BodyPose.torso(-16, 0, 0)).head(-10, 0))
                .to(5, shape().arms(-2.95F, .1F, .2F, -2.95F, -.1F, -.2F).legs(.4F, .05F, .3F, -.05F)
                        .body(BodyPose.torso(-22, 0, 0)).head(-12, 0), Ease.SMOOTH)
                .to(8, shape().arms(-.75F, .15F, .1F, -.75F, -.15F, -.1F).legs(-.2F, .05F, -.1F, -.05F)
                        .body(BodyPose.torso(36, 0, 0)).head(14, 0), Ease.DRIVE)
                .to(14, shape().arms(-.85F, .15F, .1F, -.85F, -.15F, -.1F).legs(-.1F, .05F, -.05F, -.05F)
                        .body(BodyPose.torso(30, 0, 0)).head(10, 0), Ease.SMOOTH));
        // Smashed into the road and lying spread in the crater (the renderer lays the body down).
        TRACKS.put(Pose.CRATER, new Track(shape().arms(-.2F, 0, 1.35F, -.4F, 0, -1.2F).legs(.05F, .3F, -.05F, -.25F)
                .head(-10, 29).laid(1)));
        // Lifted out of it by his own power: drawn up off the ground, limp and head hung, then the head comes up last.
        TRACKS.put(Pose.RISE, new Track(shape().arms(-.2F, 0, 1.2F, -.4F, 0, -1.1F).legs(.05F, .2F, -.05F, -.2F)
                .head(20, 23).laid(1))
                .to(14, shape().arms(.2F, 0, .55F, .2F, 0, -.55F).legs(.15F, .05F, .1F, -.05F)
                        .body(BodyPose.torso(10, 0, 0)).head(26, 0), Ease.SMOOTH)
                .to(20, shape().arms(.15F, 0, .7F, .15F, 0, -.7F).legs(.1F, .05F, .05F, -.05F)
                        .body(BodyPose.torso(-4, 0, 0)).head(-8, 0), Ease.SNAP));

        // The Last Day's ending ------------------------------------------------------------------------------------

        // Peter on one knee in front of the breach, both hands up against the blast: the body drops onto the back knee,
        // leans into it, and the hands drive out and up last; then he holds it, shaking.
        TRACKS.put(Pose.HOLD_BACK, new Track(shape().arms(-1.3F, -.1F, .15F, -1.2F, .1F, -.15F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(6, 0, 0)).head(-6, 0).drop(KNEE_DROP))
                .to(6, shape().arms(-1.6F, -.15F, .1F, -1.5F, .15F, -.1F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                        .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(18, 0, 0)).head(-18, 0).drop(KNEE_DROP), Ease.SMOOTH)
                .to(10, shape().arms(-2.1F, -.18F, 0, -2.0F, .18F, 0).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                        .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(16, 0, 0)).head(-16, 0).drop(KNEE_DROP), Ease.DRIVE));
        // Up off the knee, spent: a hand on the knee, the weight pushed up through it, still bent over.
        TRACKS.put(Pose.STAND_UP, new Track(shape().arms(-.6F, 0, .1F, -.2F, 0, -.15F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(26, 0, 0)).head(14, 0).drop(KNEE_DROP))
                .to(14, shape().arms(-.5F, 0, .1F, .05F, 0, -.12F).legs(-.8F, .1F, .2F, -.05F).knees(.8F, .95F)
                        .body(BodyPose.torso(30, 0, 0)).head(10, 0).drop(.107F), Ease.SMOOTH)
                .to(26, shape().arms(.05F, 0, .12F, .1F, 0, -.12F).legs(.05F, .05F, -.05F, -.05F)
                        .body(BodyPose.torso(16, 0, 0)).head(-4, 0), Ease.SMOOTH));
        // Stumbling for the breach, one hand reaching out for it, the other arm hanging, bent over.
        TRACKS.put(Pose.STAGGER, new Track(shape().arms(-1.0F, -.1F, .1F, .2F, 0, -.15F)
                .body(BodyPose.torso(20, 0, 0)).head(-10, 0))
                .to(12, shape().arms(-1.45F, -.05F, .05F, .3F, 0, -.18F)
                        .body(BodyPose.torso(16, 0, 0)).head(-14, 0), Ease.SMOOTH));
        // The blade goes in from behind: thrown up onto the toes, back arched, arms flung out, head back.
        TRACKS.put(Pose.IMPALED, new Track(shape().arms(-.5F, 0, .5F, -.5F, 0, -.5F).legs(.1F, .05F, -.1F, -.05F)
                .body(BodyPose.torso(-22, 0, 0)).head(-34, 0))
                .to(6, shape().arms(-.35F, 0, .6F, -.35F, 0, -.6F).legs(.15F, .05F, -.05F, -.05F)
                        .body(BodyPose.torso(-16, 0, 0)).head(-24, 0), Ease.SMOOTH));
        // Hung on the sword: folded over it, everything hanging.
        TRACKS.put(Pose.LIMP, new Track(shape().arms(.25F, 0, .15F, .3F, 0, -.12F).legs(.3F, .05F, .12F, -.05F)
                .body(BodyPose.torso(30, 0, 0)).head(44, 0)));
        // Sylar's thrust: turned in behind the blade, everything driven through one arm on a long step.
        TRACKS.put(Pose.STAB, new Track(shape().arms(-.2F, -.15F, .05F, .35F, 0, -.2F)
                .body(BodyPose.torso(-6, -24, 0).stand(1.2, -1.5, 1.2, 1.5)).head(-4, 0))
                .to(com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.DRIVE, shape().arms(-.42F, -.05F, 0, .6F, 0, -.3F)
                        .body(BodyPose.torso(16, 20, 0).aim(1, 0).hips(0, 2.6).stand(1.5, -4, 1.5, 3.5)).head(-8, 0), Ease.DRIVE)
                .to(8, shape().arms(-.38F, -.05F, 0, .5F, 0, -.25F)
                        .body(BodyPose.torso(12, 16, 0).aim(1, 0).hips(0, 2.2).stand(1.5, -4, 1.5, 3.5)).head(-6, 0), Ease.SMOOTH));
        // And up: the arm raised with the weight on the blade, leaning back under it, the free hand bracing the wrist.
        TRACKS.put(Pose.SWORD_LIFT, new Track(shape().arms(-.45F, -.05F, 0, -.3F, .45F, 0)
                .body(BodyPose.torso(10, 14, 0).hips(0, 1.8).stand(1.5, -3, 1.5, 3)).head(-8, 0))
                .to(com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.LIFT_TICKS, shape().arms(-.95F, -.08F, 0, -.9F, .55F, 0)
                        .body(BodyPose.torso(-10, 8, 0).hips(0, .6).stand(1.5, -2, 1.5, 2)).head(-18, 0), Ease.SMOOTH));
        // Running: arms pumping, leaning into it (the legs swing in alive()).
        TRACKS.put(Pose.RUN, new Track(shape().arms(-.4F, 0, .08F, .4F, 0, -.08F).legs(.0F, .02F, .0F, -.02F)
                .body(BodyPose.torso(14, 0, 0)).head(-10, 0)));
        // Claire held back: leaning out of Noah's arms toward the breach, both hands reaching for it.
        TRACKS.put(Pose.PULLED_BACK, new Track(shape().arms(-1.35F, -.15F, .05F, -1.25F, .15F, -.05F)
                .body(BodyPose.torso(22, 0, 0).stand(1, -2, 1, 2)).head(-12, 0)));
        // "NOO!": everything thrown at it, the head back with the scream.
        TRACKS.put(Pose.SCREAM, new Track(shape().arms(-1.7F, -.1F, .1F, -1.55F, .1F, -.1F)
                .body(BodyPose.torso(26, 0, 0).stand(1.2, -2.5, 1.2, 2.5)).head(-26, 0))
                .to(10, shape().arms(-1.55F, -.1F, .12F, -1.4F, .1F, -.12F)
                        .body(BodyPose.torso(30, 0, 0).stand(1.2, -2.5, 1.2, 2.5)).head(-14, 0), Ease.SMOOTH));
        // Noah's arms round her from behind, braced and leaning back against her.
        TRACKS.put(Pose.RESTRAIN, new Track(shape().arms(-1.25F, .55F, 0, -1.25F, -.55F, 0)
                .body(BodyPose.torso(-8, 0, 0).hips(0, -1).stand(1.5, -1.5, 1.5, 2)).head(8, 0)));

        // Sylar's death (endgame/Reckoning) ------------------------------------------------------------------------

        // Standing over him: weight on both feet, shoulders forward, fists down and shut, the eyes on him on his knee.
        TRACKS.put(Pose.DEFY, new Track(shape().arms(.1F, 0, .17F, .08F, 0, -.17F)
                .body(BodyPose.torso(7, 0, 0).stand(1.3, -.8, 1.3, .8)).head(15, 0)));
        // The arm thrown out at him: drawn back with the shoulder first, then the body goes and the hand arrives last; held
        // there a breath, and it falls to a shut fist while they go on talking.
        TRACKS.put(Pose.ACCUSE, new Track(shape().arms(.45F, .1F, .3F, -.1F, 0, -.2F)
                .body(BodyPose.torso(-3, -18, 0).stand(1.3, -.8, 1.3, .8)).head(12, 0))
                .to(4, shape().arms(-1.42F, -.12F, 0, .5F, 0, -.32F)
                        .body(BodyPose.torso(17, 20, 0).hips(0, 1.8).stand(1.3, -2.4, 1.3, 2.4)).head(6, 0), Ease.DRIVE)
                .to(8, shape().arms(-1.26F, -.1F, 0, .4F, 0, -.26F)
                        .body(BodyPose.torso(13, 16, 0).hips(0, 1.4).stand(1.3, -2.4, 1.3, 2.4)).head(9, 0), Ease.SMOOTH)
                .to(30, shape().arms(-1.2F, -.1F, 0, .38F, 0, -.26F)
                        .body(BodyPose.torso(12, 15, 0).hips(0, 1.4).stand(1.3, -2.4, 1.3, 2.4)).head(10, 0), Ease.SMOOTH)
                .to(44, shape().arms(-.3F, -.12F, .1F, .18F, 0, -.2F)
                        .body(BodyPose.torso(10, 6, 0).hips(0, .8).stand(1.3, -1.6, 1.3, 1.6)).head(13, 0), Ease.SMOOTH));
        // Leaning against the pull with everything, hands out for something to hold.
        TRACKS.put(Pose.BRACE, new Track(shape().arms(-1.0F, -.1F, .2F, -.9F, .1F, -.2F)
                .body(BodyPose.torso(14, 0, 0).stand(1.6, -2, 1.6, 2)).head(-6, 0))
                .to(6, shape().arms(-1.55F, -.12F, .1F, -1.35F, .14F, -.12F)
                        .body(BodyPose.torso(27, 0, 0).hips(0, 1.4).stand(1.8, -4, 1.8, 3)).head(-18, 0), Ease.DRIVE));
        // The left palm drawn back past the ear, and then thrown at the button out to that side with a step behind it. It stays
        // there, the arm straight and the shoulder over it, the other hand flat to the wall.
        TRACKS.put(Pose.PRESS, new Track(shape().arms(.05F, .1F, .1F, -.7F, -.2F, -.1F)
                .body(BodyPose.torso(2, 4, 0).stand(.6, 0, .6, 0)).head(-2, 0))
                .to(4, shape().arms(-.35F, .15F, .16F, -2.8F, -.45F, 0)
                        .body(BodyPose.torso(-7, 24, 4).hips(.5, -1).stand(1.2, -1.6, 1.2, 1)).head(-3, 0), Ease.SMOOTH)
                .to(7, shape().arms(.45F, .1F, .2F, -2.02F, -.42F, 0)
                        .body(BodyPose.torso(17, -26, -5).hips(-.8, 1.8).stand(1.4, -3.4, 1.6, 3.2)).head(-8, 0), Ease.DRIVE)
                .to(13, shape().arms(-.75F, .1F, .1F, -1.96F, -.4F, 0)
                        .body(BodyPose.torso(12, -22, -3).hips(-.6, 1.4).stand(1.4, -3, 1.6, 3)).head(-6, 0), Ease.SMOOTH));
        // Both hands round her wrist, heels dug in ahead of him, hauling back against the whole weight of the hole.
        TRACKS.put(Pose.HOLD_ON, new Track(shape().arms(-1.5F, -.5F, 0, -1.5F, .5F, 0)
                .body(BodyPose.torso(8, 0, 0).stand(1.4, -1, 1.4, 1)).head(-6, 0))
                .to(7, shape().arms(-2.02F, -.5F, 0, -1.96F, .5F, 0)
                        .body(BodyPose.torso(-12, 0, 0).hips(0, -1.6).stand(1.6, 4.4, 1.6, 1.2)).head(-10, 0), Ease.DRIVE));
        // His strength goes with his power: the head drops, the pull has him up off his heels, and he goes down on one knee
        // with both arms dragged out straight above him, looking up at her along them.
        TRACKS.put(Pose.LOSING, new Track(shape().arms(-2.02F, -.5F, 0, -1.96F, .5F, 0)
                .body(BodyPose.torso(-12, 0, 0).hips(0, -1.6).stand(1.6, 4.4, 1.6, 1.2)).head(-10, 0))
                .to(6, shape().arms(-1.95F, -.46F, 0, -1.9F, .46F, 0)
                        .body(BodyPose.torso(10, 0, 0).hips(0, .6).stand(1.6, 3, 1.6, -1)).head(22, 0), Ease.SNAP)
                .to(14, shape().arms(-2.3F, -.42F, 0, -2.24F, .42F, 0).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F)
                        .knees(FOLD_FRONT, FOLD_BACK).body(BodyPose.torso(14, 0, 0)).head(-30, 0).drop(KNEE_DROP), Ease.SMOOTH));
        // At the end of his arms, face down along the pull: one arm straight back to him, the other reaching for his sleeve,
        // the back arched, the face up to him, the legs streaming.
        TRACKS.put(Pose.HELD, new Track(shape().arms(-1.6F, -.2F, .1F, -1.4F, .15F, -.1F).legs(.25F, .05F, -.1F, -.05F)
                .body(BodyPose.torso(16, 0, 0)).head(-20, 0))
                .to(OVER, shape().arms(-PI + .02F, 0, .46F, -2.72F, 0, .1F).legs(.2F, .07F, -.02F, -.07F)
                        .body(BodyPose.torso(-10, 0, 0)).head(-80, 0), Ease.SMOOTH));
        // Her hand goes: thrown back onto his heels by it, and then everything he has after her, one hand out, screaming.
        TRACKS.put(Pose.CRY_OUT, new Track(shape().arms(-2.02F, -.5F, 0, -1.96F, .5F, 0)
                .body(BodyPose.torso(-12, 0, 0).hips(0, -1.6).stand(1.6, 4.4, 1.6, 1.2)).head(-10, 0))
                .to(3, shape().arms(-1.5F, -.1F, .15F, -1.35F, .1F, -.15F)
                        .body(BodyPose.torso(-22, 0, 0).hips(0, -3).stand(1.6, 3.5, 1.6, -1)).head(-6, 0), Ease.SNAP)
                .to(8, shape().arms(-2.25F, -.06F, .05F, .55F, 0, -.5F)
                        .body(BodyPose.torso(30, 16, 0).hips(0, 2.6).stand(1.5, -4, 1.5, 4)).head(-44, 0), Ease.DRIVE)
                .to(13, shape().arms(-2.1F, -.06F, .05F, .42F, 0, -.42F)
                        .body(BodyPose.torso(25, 13, 0).hips(0, 2.2).stand(1.5, -4, 1.5, 4)).head(-36, 0), Ease.SMOOTH));
        // Round from her to the only one who can still do something: one arm flung up behind him at her, the other thrown out
        // to them, the whole body in it, once for each thing he shouts (ReckoningGeometry.STOP).
        TRACKS.put(Pose.CALL, new Track(shape().arms(-2.1F, -.06F, .05F, .42F, 0, -.42F)
                .body(BodyPose.torso(25, 13, 0).hips(0, 2.2).stand(1.5, -4, 1.5, 4)).head(-10, 0))
                .to(5, shape().arms(-.7F, -.3F, .3F, -2.4F, .1F, -.5F)
                        .body(BodyPose.torso(-8, -24, 0).hips(0, -1.4).stand(1.8, -3, 1.8, 3)).head(4, 0), Ease.SMOOTH)
                .to(9, shape().arms(-1.62F, -.12F, .06F, -3.5F, 0, .62F)
                        .body(BodyPose.torso(24, 18, 0).hips(0, 2.4).stand(1.8, -4.6, 1.8, 4)).head(-16, 0), Ease.DRIVE)
                .to(16, shape().arms(-1.42F, -.1F, .1F, -3.4F, 0, .55F)
                        .body(BodyPose.torso(16, 12, 0).hips(0, 1.6).stand(1.8, -4.6, 1.8, 4)).head(-10, 0), Ease.SMOOTH)
                .to(20, shape().arms(-1.66F, -.14F, .04F, -3.56F, 0, .68F)
                        .body(BodyPose.torso(28, 20, 0).hips(0, 2.8).stand(1.8, -4.6, 1.8, 4)).head(-20, 0), Ease.DRIVE)
                .to(28, shape().arms(-1.44F, -.1F, .1F, -3.4F, 0, .56F)
                        .body(BodyPose.torso(17, 13, 0).hips(0, 1.8).stand(1.8, -4.6, 1.8, 4)).head(-12, 0), Ease.SMOOTH));
        // Off the ground after her: stretched out head first, both hands reaching past his head, the legs kicked back.
        TRACKS.put(Pose.LEAP, new Track(shape().arms(-1.9F, -.05F, .05F, -1.1F, .05F, -.1F).legs(-.7F, .04F, .6F, -.04F)
                .body(BodyPose.torso(12, 0, 0)).head(-16, 0))
                .to(OVER, shape().arms(-PI + .08F, 0, .1F, -2.6F, 0, -.05F).legs(.3F, .05F, -.12F, -.05F)
                        .body(BodyPose.torso(-6, 0, 0)).head(-64, 0), Ease.SMOOTH));
    }

    static {
        // Sylar's death: Peter catches him, and the wave (endgame/GripGeometry) --------------------------------------------

        int snap = GripGeometry.WINDUP, closed = snap + GripGeometry.CLOSED - GripGeometry.SEIZE, hoist = snap + GripGeometry.HOIST - GripGeometry.SEIZE,
                up = snap + GripGeometry.UP - GripGeometry.SEIZE;
        // The hand dragged back past the hip with the shoulder behind it; then the whole of him goes into it and it is out,
        // open, at Sylar. It shuts. He sits back against the weight and hauls it up over his head's height, and it stays there.
        TRACKS.put(Pose.SEIZE, new Track(shape().arms(.35F, .1F, .3F, -.35F, .15F, -.12F)
                .body(BodyPose.torso(-2, -14, 0).stand(1.2, -1, 1.2, 1)).head(0, 0))
                .to(snap - 1, shape().arms(.75F, .15F, .42F, -.7F, .3F, -.05F)
                        .body(BodyPose.torso(-7, -30, 0).hips(0, -1.6).stand(1.4, -2.6, 1.4, 1.6)).head(4, 0), Ease.SMOOTH)
                .to(snap + 2, shape().arms(-HALF - .12F, -.05F, 0, .75F, 0, -.55F).aim(1, 0)
                        .body(BodyPose.torso(19, 26, 0).hips(0, 2.6).stand(1.5, -3.6, 1.5, 3.4)).head(-4, 0), Ease.DRIVE)
                .to(closed, shape().arms(-HALF + .04F, -.05F, 0, .55F, 0, -.42F).aim(1, 0)
                        .body(BodyPose.torso(13, 20, 0).hips(0, 1.6).stand(1.5, -3.6, 1.5, 3.4)).head(0, 0), Ease.SMOOTH)
                .to(hoist, shape().arms(-HALF + .3F, -.1F, .08F, .3F, 0, -.3F).aim(1, 0)
                        .body(BodyPose.torso(17, 10, 0).hips(0, .4).stand(1.5, -3.6, 1.5, 3.4)).head(-2, 0), Ease.SMOOTH)
                .to(up - 2, shape().arms(-HALF - .52F, .14F, .04F, .5F, 0, -.5F).aim(1, 0)
                        .body(BodyPose.torso(-9, 16, 0).hips(0, -1.8).stand(1.5, -3.2, 1.5, 3.2)).head(2, 0), Ease.DRIVE)
                .to(up + 8, shape().arms(-HALF + .05F, .1F, .03F, .18F, 0, -.24F).aim(1, 0)
                        .body(BodyPose.torso(4, 13, 0).stand(1.2, -1, 1.2, 1)).head(1, 0), Ease.SMOOTH));
        // Holding him there: the arm out and up at him, the other hand a fist, the weight on the back foot.
        TRACKS.put(Pose.GRASP, new Track(shape().arms(-HALF + .05F, .1F, .03F, .16F, 0, -.22F).aim(1, 0)
                .body(BodyPose.torso(3, 14, 0).hips(0, -.5).stand(1.4, -2, 1.4, 1.8)).head(2, 0)));
        // The elbow drops back with the hand, and it shuts and is wrenched up with the shoulder under it; let down again slowly.
        TRACKS.put(Pose.CLENCH, new Track(shape().arms(-HALF + .05F, .1F, .03F, .16F, 0, -.22F).aim(1, 0)
                .body(BodyPose.torso(3, 14, 0).hips(0, -.5).stand(1.4, -2, 1.4, 1.8)).head(2, 0))
                .to(GripGeometry.CLENCHED - 1, shape().arms(-HALF + .42F, -.16F, .12F, .3F, 0, -.3F).aim(1, 0)
                        .body(BodyPose.torso(-4, -6, 0).hips(0, -1.2).stand(1.4, -2.2, 1.4, 2)).head(4, 0), Ease.SMOOTH)
                .to(GripGeometry.CLENCHED + 3, shape().arms(-HALF - .18F, .08F, 0, .62F, 0, -.42F).aim(1, 0)
                        .body(BodyPose.torso(19, 26, 0).hips(0, 2).stand(1.5, -3, 1.5, 2.8)).head(-6, 0), Ease.DRIVE)
                .to(GripGeometry.CLENCHED + 9, shape().arms(-HALF - .08F, .08F, .02F, .5F, 0, -.36F).aim(1, 0)
                        .body(BodyPose.torso(14, 22, 0).hips(0, 1.5).stand(1.5, -3, 1.5, 2.8)).head(-2, 0), Ease.SMOOTH)
                .to(42, shape().arms(-HALF + .05F, .1F, .03F, .16F, 0, -.22F).aim(1, 0)
                        .body(BodyPose.torso(3, 14, 0).hips(0, -.5).stand(1.4, -2, 1.4, 1.8)).head(2, 0), Ease.SMOOTH));
        // It is being pulled open: the other hand goes to it, he leans in over both, and is pushed back up off his front foot.
        TRACKS.put(Pose.STRAIN, new Track(shape().arms(-HALF + .05F, .08F, .02F, .1F, 0, -.2F).aim(1, 0)
                .body(BodyPose.torso(4, 12, 0).stand(1.4, -2, 1.4, 1.8)).head(2, 0))
                .to(5, shape().arms(-HALF + .08F, -.08F, 0, -HALF + .12F, .12F, 0).aim(1, 1)
                        .body(BodyPose.torso(24, 4, 0).hips(0, 2.2).stand(1.7, -4, 1.7, 3)).head(-8, 0), Ease.DRIVE)
                .to(15, shape().arms(-HALF + .06F, .14F, 0, -HALF + .1F, -.12F, 0).aim(1, 1)
                        .body(BodyPose.torso(17, 2, 0).hips(0, 1).stand(1.7, -4, 1.7, 3)).head(-4, 0), Ease.SMOOTH)
                .to(GripGeometry.THROWN - GripGeometry.STRAINS, shape().arms(-HALF + .02F, .52F, 0, -HALF + .04F, -.5F, 0).aim(1, 1)
                        .body(BodyPose.torso(-3, 0, 0).hips(0, -1.4).stand(1.7, -4, 1.7, 3)).head(4, 0), Ease.SMOOTH));
        // It takes them in the chest: doubled round it, the hands and feet left behind; flat on the back with the arms flung,
        // the legs coming down after; along the ground; up on both elbows to look; and round onto one knee, a hand down.
        // (The nod is what the body is laid back by, so the face comes off the ground to where the look has it: at him.)
        int air = GripGeometry.AIR, slid = GripGeometry.SLID, look = GripGeometry.LOOK, rises = GripGeometry.RISES, knelt = GripGeometry.KNELT;
        TRACKS.put(Pose.BLOWN, new Track(shape().arms(-1.2F, -.1F, .3F, -1.1F, .1F, -.35F).legs(-.4F, .08F, -.15F, -.06F).knees(.3F, .2F)
                .body(BodyPose.torso(10, 0, 0)).head(10, 0))
                .to(3, shape().arms(-1.55F, .1F, .35F, -1.35F, -.1F, -.5F).legs(-1.0F, .14F, -.65F, -.1F).knees(.35F, .55F)
                        .body(BodyPose.torso(34, 0, 0)).head(26, 0).laid(.18F), Ease.SNAP)
                .to(air - 3, shape().arms(-1.1F, 0, .9F, -.8F, 0, -1.1F).legs(-.8F, .16F, -.4F, -.12F).knees(.5F, .8F)
                        .body(BodyPose.torso(16, 0, 0)).head(34, 0).laid(.78F), Ease.SMOOTH)
                .to(air, shape().arms(-.35F, 0, 1.5F, -.3F, 0, -1.35F).legs(-.95F, .14F, -.6F, -.1F).knees(.6F, .7F)
                        .body(BodyPose.torso(0, 0, 0)).head(-6, 0).laid(1), Ease.DRIVE)
                .to(air + 5, shape().arms(-.25F, 0, 1.75F, -.4F, 0, -1.5F).legs(-.12F, .16F, .02F, -.12F).knees(.15F, .05F)
                        .head(6, 0).laid(1), Ease.SNAP)
                .to(slid + 1, shape().arms(-.1F, 0, 1.6F, -.2F, 0, -1.3F).legs(-.2F, .14F, .02F, -.1F).knees(.3F, .05F)
                        .head(18, 0).laid(1), Ease.SMOOTH)
                .to(look, shape().arms(1.5F, 0, .34F, 1.42F, 0, -.4F).legs(-.62F, .12F, -.06F, -.1F).knees(1.15F, .1F)
                        .head(62, 0).laid(.7F), Ease.SMOOTH)
                .to(rises, shape().arms(1.46F, 0, .36F, 1.5F, 0, -.36F).legs(-.66F, .12F, -.1F, -.1F).knees(1.2F, .16F)
                        .head(62, 0).laid(.69F), Ease.SMOOTH)
                .to((rises + knelt) / 2F, shape().arms(.35F, 0, .3F, .95F, 0, -.42F).legs(-1.35F, .1F, -.35F, -.12F).knees(1.75F, 1.35F)
                        .body(BodyPose.torso(26, -12, 0)).head(24, 0).laid(.26F).drop(.16F), Ease.SMOOTH)
                .to(knelt, shape().arms(-.95F, -.3F, .1F, -.35F, .1F, -.22F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F).knees(FOLD_FRONT, FOLD_BACK)
                        .body(BodyPose.torso(17, -8, 0)).head(-3, 0).drop(KNEE_DROP), Ease.SMOOTH));
    }

    static {
        // His death once more (endgame/PartingGeometry, EndGeometry.WAVES) -------------------------------------------------

        // "W- what did you do?!": back off it, both hands coming up empty; then the one of them out at whoever did it, and all of him after
        // it. "You can't step on a butterfly...": it has nothing left to point at. It comes back to his own head, and he folds round it.
        TRACKS.put(Pose.AGHAST, new Track(shape().arms(.05F, 0, .08F, .05F, 0, -.08F).body(BodyPose.torso(2, 0, 0)).head(0, 0))
                .to(6, shape().arms(-.55F, .1F, .5F, -.5F, -.1F, -.48F).body(BodyPose.torso(-10, 5, 0).hips(0, -1).stand(1, 1.6, 1, -1.2)).head(-3, 0), Ease.SNAP)
                .to(11, shape().arms(-.5F, .1F, .44F, -.62F, -.1F, -.4F).body(BodyPose.torso(-7, -8, 0).hips(0, -.8).stand(1, 1.6, 1, -1.2)).head(0, 0), Ease.SMOOTH)
                .to(16, shape().arms(-1.42F, -.1F, .26F, -.2F, 0, -.36F).body(BodyPose.torso(13, 15, 0).hips(0, 1).stand(1, 2, 1, -1.4)).head(4, 0), Ease.SNAP)
                .to(27, shape().arms(-1.34F, .02F, .34F, -.16F, 0, -.32F).body(BodyPose.torso(11, 11, 0).hips(0, .8).stand(1, 2, 1, -1.4)).head(2, 0), Ease.SMOOTH)
                .to(37, shape().arms(-1.0F, .05F, .3F, -.3F, 0, -.26F).body(BodyPose.torso(6, 3, 0).hips(0, .2).stand(1, 1.6, 1, -1.2)).head(7, 0), Ease.SMOOTH)
                .to(52, shape().arms(-2.72F, -.12F, -.3F, -.42F, .1F, -.2F).body(BodyPose.torso(11, -5, 2).stand(1, 1.6, 1, -1.2)).head(15, 0), Ease.SMOOTH)
                .to(74, shape().arms(-2.66F, -.14F, -.32F, -.24F, .06F, -.14F).body(BodyPose.torso(15, -4, 2).stand(1, 1.6, 1, -1.2)).head(12, 0), Ease.SMOOTH)
                .to(104, shape().arms(-.4F, -.1F, .1F, -.1F, 0, -.12F).body(BodyPose.torso(9, 0, 0).stand(1, 1.6, 1, -1.2)).head(4, 0), Ease.SMOOTH));

        // Up off the knee into it, the arm across the eyes and the other hand out at it; and every wave of it that comes down on them
        // throws them open, back on their heels, and they get the arm up again. The last look is at him, with nothing in the way.
        Shape into = shape().arms(-2.0F, -.72F, .08F, -.95F, .3F, -.42F).legs(-.38F, .1F, .42F, -.1F).knees(.42F, .3F)
                .body(BodyPose.torso(24, -10, 0).hips(0, 1.2)).head(6, 0).drop(.04F);
        Track buffeted = new Track(shape().arms(-.95F, -.3F, .1F, -.35F, .1F, -.22F).legs(KNEE_FRONT, .08F, KNEE_BACK, -.05F).knees(FOLD_FRONT, FOLD_BACK)
                .body(BodyPose.torso(17, -8, 0)).head(-3, 0).drop(KNEE_DROP))
                .to(9, shape().arms(-1.0F, -.2F, .12F, -.5F, .1F, -.3F).legs(-.8F, .1F, .2F, -.08F).knees(.85F, .8F).body(BodyPose.torso(27, -8, 0)).head(-14, 0).drop(.12F), Ease.SMOOTH)
                .to(18, into, Ease.SMOOTH);
        for (int i = 1; i < com.jayptucker.heroesevolved.endgame.EndGeometry.WAVES.length; i++) {
            int hit = com.jayptucker.heroesevolved.endgame.EndGeometry.WAVES[i] + GripGeometry.REACHED - GripGeometry.RISE_FROM;
            float hard = .8F + .1F * i;
            buffeted.to(hit - 1, into, Ease.SMOOTH)
                    .to(hit + 2, shape().arms(-.7F, 0, 1.25F * hard, -.8F, 0, -1.35F * hard).legs(-.62F, .16F, .2F, -.16F).knees(.25F, .75F)
                            .body(BodyPose.torso(-17 * hard, 9, 4)).head(-18 * hard, 9).drop(.05F), Ease.SNAP)
                    .to(hit + 8, shape().arms(-1.35F, -.2F, .5F, -.75F, .1F, -.85F).legs(.3F, .12F, -.5F, -.12F).knees(.5F, .4F)
                            .body(BodyPose.torso(6, -4, -2)).head(2, 0).drop(.05F), Ease.SMOOTH)
                    .to(hit + 13, i < 3 ? into : shape().arms(-.7F, -.15F, .3F, -.6F, .1F, -.36F).legs(-.25F, .1F, .3F, -.1F).knees(.25F, .2F)
                            .body(BodyPose.torso(10, 0, 0)).head(-9, 0).drop(.02F), Ease.SMOOTH);
        }
        TRACKS.put(Pose.BUFFETED, buffeted);

        // Both hands at once to her mouth, and her back a hand's breadth from it; and there she stops, her eyes the only thing over
        // them. "HOLY-": they come an inch away for it.
        TRACKS.put(Pose.GASPS, new Track(shape().arms(-.7F, -.15F, .3F, -.6F, .1F, -.36F).body(BodyPose.torso(8, 0, 0)).head(-6, 0))
                .to(5, shape().arms(-1.88F, -.6F, .02F, -1.94F, .66F, -.02F).body(BodyPose.torso(-12, 0, 0).hips(0, -1).stand(1, 1.4, 1, -1.6)).head(-4, 0), Ease.SNAP)
                .to(12, shape().arms(-1.9F, -.6F, .02F, -1.96F, .66F, -.02F).body(BodyPose.torso(-4, 0, 0).hips(0, -.6).stand(1, 1.4, 1, -1.6)).head(-1, 0), Ease.SMOOTH)
                .to(17, shape().arms(-1.89F, -.6F, .02F, -1.95F, .66F, -.02F).body(BodyPose.torso(-2, 0, 0).hips(0, -.5).stand(1, 1.4, 1, -1.6)).head(-2, 0), Ease.SMOOTH)
                .to(21, shape().arms(-1.62F, -.46F, .12F, -1.68F, .52F, -.12F).body(BodyPose.torso(-6, 0, 0).hips(0, -.7).stand(1, 1.4, 1, -1.6)).head(-9, 0), Ease.SNAP)
                .to(40, shape().arms(-1.58F, -.44F, .14F, -1.64F, .5F, -.14F).body(BodyPose.torso(-6, 0, 0).hips(0, -.7).stand(1, 1.4, 1, -1.6)).head(-10, 0), Ease.SMOOTH));
    }

    static {
        // The day the sun is struck (reborn/Girders) -----------------------------------------------------------------------

        // Out of the flinch the hands forget what they were doing and sink; the weight goes back on the heels with the face to
        // the sky; and by the time it has gone into the sun one hand has got as far as her collar, and stays there.
        TRACKS.put(Pose.AWED, new Track(shape().arms(-.95F, -.3F, .32F, -.85F, .32F, -.34F)
                .body(BodyPose.torso(-6, -6, 0).hips(0, -1).stand(1.3, -1.2, 1.3, 1.6)).head(-4, 0))
                .to(16, shape().arms(-.28F, -.1F, .2F, -.2F, .08F, -.22F)
                        .body(BodyPose.torso(-10, -4, 0).hips(0, -1.4).stand(1.3, -1, 1.3, 1.8)).head(-6, 0), Ease.SMOOTH)
                .to(38, shape().arms(-.3F, -.1F, .16F, -.14F, .06F, -.18F)
                        .body(BodyPose.torso(-9, -2, 0).hips(0, -1.2).stand(1.3, -1, 1.3, 1.8)).head(-5, 0), Ease.SMOOTH)
                .to(52, shape().arms(-1.72F, -.62F, .02F, -.1F, .04F, -.14F)
                        .body(BodyPose.torso(-5, -8, 0).hips(0, -.8).stand(1.2, -.8, 1.2, 1.4)).head(-2, 0), Ease.SMOOTH));
        // Thrown one way and then the other: knees apart and giving, arms wide for anything to hold.
        TRACKS.put(Pose.UNSTEADY, new Track(shape().arms(-.7F, -.1F, .5F, -.6F, .1F, -.6F)
                .body(BodyPose.torso(-6, 0, 0).stand(1.4, -1, 1.4, 1)).head(0, 0))
                .to(3, shape().arms(-.75F, 0, 1.15F, -.3F, 0, -.75F)
                        .body(BodyPose.torso(13, 10, 9).hips(1.6, 1).stand(2.6, -2.4, 2.2, 2.6)).head(-8, 6), Ease.SNAP)
                .to(11, shape().arms(-.35F, 0, .7F, -.8F, 0, -1.2F)
                        .body(BodyPose.torso(9, -12, -9).hips(-1.6, -.6).stand(2.4, 2.2, 2.6, -2.2)).head(-6, -8), Ease.SMOOTH)
                .to(20, shape().arms(-.7F, 0, .95F, -.55F, 0, -.85F)
                        .body(BodyPose.torso(15, 5, 5).hips(.8, .4).stand(2.6, -1.8, 2.5, 2.2)).head(-10, 3), Ease.SMOOTH));
        // Set down, and she backs away from the one who had her: a hand to the side of her head, the other out between them; two
        // steps and a half; then it all stops, and there are only two open hands and no words to put in them.
        TRACKS.put(Pose.REELS, new Track(shape().arms(-.5F, -.2F, .3F, -.5F, .2F, -.3F)
                .body(BodyPose.torso(8, 0, 0)).head(4, 0))
                .to(5, shape().arms(-1.0F, -.05F, .5F, -2.35F, .5F, .1F)
                        .body(BodyPose.torso(-9, 12, 6).hips(.8, -1.6).stand(1.6, 1.4, 1.6, -2)).head(6, -6), Ease.SNAP)
                .to(30, shape().arms(-1.15F, -.1F, .3F, -2.2F, .55F, .12F)
                        .body(BodyPose.torso(-6, 6, 2).hips(0, -1).stand(1.5, .6, 1.5, -1.4)).head(4, 0), Ease.SMOOTH)
                .to(44, shape().arms(-.85F, .22F, .2F, -.8F, -.2F, -.22F)
                        .body(BodyPose.torso(-3, 0, 0).hips(0, -.8).stand(1.3, -.4, 1.3, .6)).head(2, 0), Ease.SMOOTH));
    }

    static {
        // Claire comes back (reborn/ClaireBack, reborn/Reunion) --------------------------------------------------------------

        // Out from behind the tree side on, both fists by one ear and the branch up behind it, the weight on the back foot.
        TRACKS.put(Pose.BAT, new Track(shape().arms(-1.5F, -.2F, .1F, -1.3F, .8F, 0).body(BodyPose.torso(4, 14, 0)).head(0, 0))
                .to(4, shape().arms(-2.02F, .1F, .3F, -1.78F, 1.02F, .05F)
                        .body(BodyPose.torso(7, 30, 3).hips(.6, -1.4).stand(1.8, -2.4, 1.8, 2.4)).head(4, -12), Ease.SNAP)
                .to(12, shape().arms(-1.94F, .06F, .26F, -1.7F, .98F, .03F)
                        .body(BodyPose.torso(8, 26, 2).hips(.4, -1.2).stand(1.8, -2.2, 1.8, 2.2)).head(4, -10), Ease.SMOOTH));
        // The cut hand comes up in front of her, held by the wrist, and she waits for it.
        TRACKS.put(Pose.HAND, new Track(shape().arms(-.5F, -.2F, .06F, -.2F, .1F, -.06F).body(BodyPose.torso(3, 0, 0)).head(8, 0))
                .to(9, shape().arms(-1.34F, -.4F, .1F, -.98F, .62F, 0)
                        .body(BodyPose.torso(3, 4, 0).hips(.4, 0).stand(.8, -.6, .6, .6)).head(22, -8), Ease.SMOOTH)
                .to(40, shape().arms(-1.3F, -.36F, -.06F, -.95F, .6F, 0)
                        .body(BodyPose.torso(6, 3, 0).hips(.4, 0).stand(.8, -.6, .6, .6)).head(25, -8), Ease.SMOOTH));
        // One hand holds the ball against his apron, the other goes round it (alive, below); his head is down over it.
        Shape winding = shape().arms(-.98F, -.5F, .04F, -.86F, .58F, -.04F).body(BodyPose.torso(8, 0, 0)).head(20, 0);
        TRACKS.put(Pose.WINDS, new Track(winding));
        // It is gone out of them. His hands stay where they were, open; his head comes up and stops.
        TRACKS.put(Pose.DROPS, new Track(winding)
                .to(4, shape().arms(-.82F, -.34F, .1F, -.74F, .4F, -.1F).body(BodyPose.torso(2, 0, 0)).head(2, 0), Ease.SNAP)
                .to(26, shape().arms(-.62F, -.22F, .1F, -.56F, .26F, -.1F).body(BodyPose.torso(0, 0, 0)).head(-4, 0), Ease.SMOOTH));
        // His hand goes over his eyes, and all of him comes down round it.
        TRACKS.put(Pose.WEEPS, new Track(shape().arms(-.9F, -.3F, .05F, -.1F, 0, -.08F).body(BodyPose.torso(4, 0, 0)).head(8, 0))
                .to(9, shape().arms(-2.1F, -.62F, .02F, .02F, 0, -.08F)
                        .body(BodyPose.torso(14, 6, 2).stand(.6, 0, .6, 0)).head(22, 4), Ease.SMOOTH));
        // Both of his arms right round her, his face down on her shoulder; hers up round his neck.
        TRACKS.put(Pose.EMBRACE, new Track(shape().arms(-1.2F, .1F, .1F, -1.15F, -.1F, -.1F).body(BodyPose.torso(5, 0, 0)).head(4, 0))
                .to(9, shape().arms(-1.42F, -.66F, .06F, -1.2F, .72F, -.06F)
                        .body(BodyPose.torso(13, 4, 3).hips(0, .6).stand(.8, -.8, .8, .8)).head(20, 26), Ease.SMOOTH));
        TRACKS.put(Pose.IN_ARMS, new Track(shape().arms(-1.3F, .1F, .1F, -1.3F, -.1F, -.1F).body(BodyPose.torso(3, 0, 0)).head(-4, 0))
                .to(9, shape().arms(-2.25F, -.48F, .1F, -2.05F, .56F, -.1F)
                        .body(BodyPose.torso(9, -3, -3).hips(0, .6).stand(.4, -.4, .4, .4)).head(6, 26), Ease.SMOOTH));
        // Her arm out in front of her, the palm up; and it in both of his, turned over to the light.
        TRACKS.put(Pose.GIVES, new Track(shape().arms(-.4F, -.05F, .05F, .04F, 0, -.07F).body(BodyPose.torso(2, 0, 0)).head(4, 0))
                .to(8, shape().arms(-1.02F, -.2F, .02F, .04F, 0, -.07F)
                        .body(BodyPose.torso(3, -6, 0)).head(12, -4), Ease.SMOOTH));
        TRACKS.put(Pose.TAKES, new Track(shape().arms(-.6F, -.2F, .06F, -.6F, .2F, -.06F).body(BodyPose.torso(6, 0, 0)).head(8, 0))
                .to(8, shape().arms(-1.06F, -.2F, 0, -.92F, .5F, 0)
                        .body(BodyPose.torso(10, 4, 0).hips(0, -.4)).head(17, 4), Ease.SMOOTH));
    }

    static {
        // Guynorman, told about Lily (reborn/Supper) ------------------------------------------------------------------------

        // The sewing hands stop, and find each other: a man caught thinking of something.
        TRACKS.put(Pose.GLANCES, new Track(shape().arms(-1.0F, -.2F, .02F, -.88F, .44F, 0).body(BodyPose.torso(9, 4, 0)).head(12, 0))
                .to(8, shape().arms(-.72F, -.36F, .04F, -.68F, .42F, -.04F).body(BodyPose.torso(3, 0, 0)).head(3, 0), Ease.SMOOTH)
                .to(30, shape().arms(-.8F, -.5F, .02F, -.78F, .54F, -.02F).body(BodyPose.torso(6, 0, 0).hips(0, -.4)).head(7, 0), Ease.SMOOTH));
        // All his weight on two flat hands, and his face to the wood.
        Shape leaning = shape().arms(-1.02F, -.1F, .2F, -1.02F, .1F, -.2F)
                .body(BodyPose.torso(27, 0, 0).hips(0, -1.6).stand(1.4, -.8, 1.4, 1.2)).head(16, 0);
        TRACKS.put(Pose.LEANS, new Track(shape().arms(-.7F, -.2F, .1F, -.7F, .2F, -.1F).body(BodyPose.torso(8, 0, 0)).head(8, 0))
                .to(9, leaning, Ease.SMOOTH)
                .to(50, leaning.copy().head(4, 0), Ease.SMOOTH));
        // Round to his left with both arms, and through everything on it from there; he comes up out of that with his mouth
        // open and his arms thrown back; and when it has all gone out of him there is only the edge of the table to hold on to.
        TRACKS.put(Pose.SWEEPS, new Track(leaning)
                .to(3, shape().arms(-1.2F, .85F, .1F, -.95F, 1.0F, -.1F)
                        .body(BodyPose.torso(24, 38, -4).hips(-.8, -1).stand(1.8, -2.6, 1.8, 2.4)).head(2, -20), Ease.SNAP)
                .to(9, shape().arms(-1.25F, -.95F, .1F, -1.1F, -.55F, -.1F)
                        .body(BodyPose.torso(22, -46, 5).hips(1, -1).stand(1.8, 2.4, 1.8, -2.6)).head(-4, 24), Ease.DRIVE)
                .to(15, shape().arms(.5F, .15F, .7F, .5F, -.15F, -.7F)
                        .body(BodyPose.torso(21, -4, 0).hips(0, .8).stand(2, -3, 2, 2)).head(-24, 0), Ease.SNAP)
                .to(30, shape().arms(.42F, .12F, .6F, .42F, -.12F, -.6F)
                        .body(BodyPose.torso(17, 0, 0).hips(0, .6).stand(2, -2.6, 2, 1.8)).head(-19, 0), Ease.SMOOTH)
                .to(46, shape().arms(-.98F, -.1F, .22F, -.98F, .1F, -.22F)
                        .body(BodyPose.torso(34, 0, 0).hips(0, -2).stand(1.6, -1, 1.6, 1.4)).head(30, 0), Ease.SMOOTH));
    }

    /** On a chair: the thighs out level, the shins straight down from them, and the hips on its seat (half a block up). */
    private static Shape seated() { return shape().legs(-1.44F, .09F, -1.44F, -.09F).knees(1.4F, 1.4F).drop(.09F); }

    static {
        // At a table (reborn/Supper) ------------------------------------------------------------------------------------------

        TRACKS.put(Pose.AT_TABLE, new Track(seated().arms(-.98F, -.42F, .04F, -.98F, .42F, -.04F).body(BodyPose.torso(7, 0, 0)).head(4, 0)));
        // As big as she can make it: how high it was, how wide, and which way it went.
        TRACKS.put(Pose.TELLS, new Track(seated().arms(-1.35F, -.1F, .3F, -1.25F, .1F, -.3F).body(BodyPose.torso(4, 0, 0)).head(-6, 0)));
        TRACKS.put(Pose.LAUGHS, new Track(seated().arms(-.98F, -.42F, .04F, -.98F, .42F, -.04F).body(BodyPose.torso(7, 0, 0)).head(4, 0))
                .to(5, seated().arms(-1.0F, -.62F, .05F, -.9F, .36F, -.06F).body(BodyPose.torso(-15, 4, 3)).head(-26, 0), Ease.SNAP)
                .to(20, seated().arms(-1.0F, -.62F, .05F, -.95F, .4F, -.06F).body(BodyPose.torso(-8, 3, 2)).head(-14, 0), Ease.SMOOTH));
        TRACKS.put(Pose.PORES, new Track(seated().arms(-1.12F, -.42F, .02F, -1.12F, .42F, -.02F).body(BodyPose.torso(21, 0, 3)).head(17, 0)));
        // Her head on her own arms, turned to one side.
        TRACKS.put(Pose.DOZES, new Track(seated().arms(-1.5F, -.72F, .1F, -1.5F, .72F, -.1F).body(BodyPose.torso(43, 0, 4)).head(32, 26)));
        TRACKS.put(Pose.BENDS, new Track(shape().arms(-1.15F, -.4F, .02F, -1.0F, .5F, -.02F)
                .body(BodyPose.torso(29, -6, 0).hips(0, -1.4).stand(1.2, -1, 1.2, 1.2)).head(12, 0)));
        // Down it goes, square to the edge; a hand stays on it a moment; and he looks up to see whether that was the door.
        TRACKS.put(Pose.LAYS, new Track(shape().arms(-1.02F, -.3F, .03F, -.98F, .36F, -.03F).body(BodyPose.torso(6, 0, 0)).head(10, 0))
                .to(9, shape().arms(-1.08F, -.16F, .02F, -.5F, .3F, -.08F)
                        .body(BodyPose.torso(33, 12, 0).hips(0, .8).stand(1, -2, 1, 1.6)).head(10, -4), Ease.SMOOTH)
                .to(15, shape().arms(-1.06F, -.18F, .02F, -.4F, .24F, -.08F)
                        .body(BodyPose.torso(31, 10, 0).hips(0, .7).stand(1, -2, 1, 1.6)).head(10, -4), Ease.SMOOTH)
                .to(22, shape().arms(-.35F, -.08F, .06F, -.2F, .06F, -.07F).body(BodyPose.torso(8, 2, 0).stand(.6, -.8, .6, .6)).head(-8, 0), Ease.SMOOTH));
        // Her chair, and nobody else in the house. The scarf is round his left hand on the table; the right goes out to the candle
        // and shuts on it. By the next time anybody sees him he has turned round in the chair, and he looks up.
        Shape sits = seated().arms(-.42F, -.1F, .06F, -1.06F, .46F, -.02F).body(BodyPose.torso(17, 0, 0)).head(21, 0);
        int out = com.jayptucker.heroesevolved.reborn.SupperGeometry.PINCHED - com.jayptucker.heroesevolved.reborn.SupperGeometry.ALONE,
                turns = com.jayptucker.heroesevolved.reborn.SupperGeometry.TURNS - com.jayptucker.heroesevolved.reborn.SupperGeometry.ALONE;
        Shape after = seated().arms(-.5F, -.16F, .06F, -1.06F, .46F, -.02F).body(BodyPose.torso(14, 0, 0)).head(17, 0);
        TRACKS.put(Pose.LEFT, new Track(sits)
                .to(out - 24, sits.copy().head(8, 0), Ease.SMOOTH)
                .to(out - 3, seated().arms(-1.3F, -.1F, .02F, -1.06F, .46F, -.02F).body(BodyPose.torso(21, 6, 0)).head(9, 0), Ease.SMOOTH)
                .to(out + 4, seated().arms(-1.3F, -.1F, .02F, -1.06F, .46F, -.02F).body(BodyPose.torso(21, 6, 0)).head(9, 0), Ease.SMOOTH)
                .to(out + 20, after, Ease.SMOOTH)
                .to(turns - 1, after.copy(), Ease.SMOOTH)
                .to(turns, seated().arms(-.5F, -.2F, .06F, -.92F, .42F, -.03F).body(BodyPose.torso(13, 0, 3)).head(25, 0), Ease.SNAP)
                .to(turns + 10, seated().arms(-.5F, -.2F, .06F, -.92F, .42F, -.03F).body(BodyPose.torso(12, 0, 3)).head(23, 0), Ease.SMOOTH)
                .to(turns + 34, seated().arms(-.5F, -.2F, .06F, -.98F, .4F, -.03F).body(BodyPose.torso(7, 0, 1)).head(-5, 0), Ease.SMOOTH));
    }

    static {
        // The butterfly effect (time/wayback/WayBackButterfly) -------------------------------------------------------------

        // The arm that was thrown out at him comes back, and both hands turn over in front of the face: they can see through
        // them. The weight goes back onto the heels, the head down to look.
        TRACKS.put(Pose.VANISH, new Track(shape().arms(-1.35F, -.1F, 0, -.4F, .1F, -.2F)
                .body(BodyPose.torso(6, 10, 0).stand(1.2, -2, 1.2, 1.6)).head(4, 0))
                .to(7, shape().arms(-1.2F, -.42F, .12F, -1.12F, .46F, -.12F)
                        .body(BodyPose.torso(-2, 0, 0).hips(0, -.8).stand(1.4, -1.2, 1.4, 1.4)).head(26, 0), Ease.SMOOTH)
                .to(26, shape().arms(-1.32F, -.34F, -.2F, -1.24F, .38F, .2F)
                        .body(BodyPose.torso(5, 0, 0).hips(0, -.4).stand(1.4, -1.2, 1.4, 1.4)).head(20, 0), Ease.SMOOTH));
        // It takes him by surprise: a breath in, thrown back from the hips with the arms loose and out, face to the sky;
        // then he folds forward out of it, leaning in at them, one hand turned up as if to hand them the joke.
        TRACKS.put(Pose.LAUGH, new Track(shape().arms(-.35F, -.1F, .12F, -.3F, .1F, -.12F).body(BodyPose.torso(12, 0, 0)).head(10, 0))
                .to(5, shape().arms(.22F, .1F, .42F, .22F, -.1F, -.42F)
                        .body(BodyPose.torso(-15, 0, 0).hips(0, 1.4).stand(1.6, -1, 1.6, 1)).head(-24, 0), Ease.SNAP)
                .to(20, shape().arms(.14F, .1F, .36F, .14F, -.1F, -.36F)
                        .body(BodyPose.torso(-11, 0, 0).hips(0, 1).stand(1.6, -1, 1.6, 1)).head(-18, 0), Ease.SMOOTH)
                .to(33, shape().arms(-.95F, -.3F, .5F, .12F, 0, -.22F)
                        .body(BodyPose.torso(17, 14, 0).hips(0, 1).stand(1.6, -2.4, 1.6, 1.8)).head(-6, 0), Ease.SMOOTH));
    }

    static {
        // Sylar steps into the stopped second (time/wayback/WayBackWake): one track each, on that film's clock ---------------

        Shape thrust = shape().arms(-.38F, -.05F, 0, .5F, 0, -.25F)
                .body(BodyPose.torso(12, 16, 0).aim(1, 0).hips(0, 2.2).stand(1.5, -4, 1.5, 3.5)).head(-6, 0);
        Shape low = shape().arms(-.06F, .12F, .26F, .06F, 0, -.1F).body(BodyPose.torso(4, -4, 0));
        TRACKS.put(Pose.WAKES, new Track(thrust)
                .to(WakeGeometry.STIRS + 8, thrust, Ease.SMOOTH)
                // It strains at him before it gives: the chin first, then the shoulders, against something that holds.
                .to(WakeGeometry.TRIES[1], shape().arms(-.38F, -.05F, 0, .46F, 0, -.27F)
                        .body(BodyPose.torso(14, 14, 0).aim(1, 0).hips(0, 2.2).stand(1.5, -4, 1.5, 3.5)).head(3, 4), Ease.SMOOTH)
                .to(WakeGeometry.BREAKS - 1, shape().arms(-.4F, -.05F, 0, .4F, 0, -.3F)
                        .body(BodyPose.torso(19, 11, 0).aim(1, 0).hips(0, 2.6).stand(1.5, -4, 1.5, 3.5)).head(12, 6), Ease.SMOOTH)
                // Loose: thrown open from the chest, his face to the sky, the first breath of it.
                .to(WakeGeometry.BREAKS + 3, shape().arms(-.34F, -.02F, .04F, .3F, 0, -.62F)
                        .body(BodyPose.torso(-9, 6, 0).aim(1, 0).hips(0, 1).stand(1.5, -4, 1.5, 3.5)).head(-34, 8), Ease.SNAP)
                .to(WakeGeometry.BREAKS + 11, shape().arms(-.36F, -.03F, .02F, .16F, 0, -.34F)
                        .body(BodyPose.torso(0, 8, 0).aim(1, 0).hips(0, 1.4).stand(1.5, -4, 1.5, 3.5)).head(-24, 16), Ease.SMOOTH)
                // What hangs over the road; then everyone, over the other shoulder; and then what he is holding.
                .to(58, shape().arms(-.38F, -.04F, 0, .12F, 0, -.22F)
                        .body(BodyPose.torso(3, 8, 0).aim(1, 0).hips(0, 1.6).stand(1.5, -4, 1.5, 3.5)).head(-20, 42), Ease.SMOOTH)
                .to(66, shape().arms(-.38F, -.04F, 0, .12F, 0, -.2F)
                        .body(BodyPose.torso(3, 8, 0).aim(1, 0).hips(0, 1.6).stand(1.5, -4, 1.5, 3.5)).head(-16, 38), Ease.SMOOTH)
                .to(75, shape().arms(-.38F, -.04F, 0, .12F, 0, -.2F)
                        .body(BodyPose.torso(3, 12, -4).aim(1, 0).hips(0, 1.6).stand(1.5, -4, 1.5, 3.5)).head(-2, -40), Ease.SMOOTH)
                .to(82, shape().arms(-.38F, -.04F, 0, .12F, 0, -.2F)
                        .body(BodyPose.torso(4, 12, -5).aim(1, 0).hips(0, 1.6).stand(1.5, -4, 1.5, 3.5)).head(0, -36), Ease.SMOOTH)
                // A hand on Peter's shoulder, almost kindly; and then all of him goes back with the blade.
                .to(WakeGeometry.GRIP + 4, shape().arms(-.38F, -.05F, 0, -1.3F, .1F, 0)
                        .body(BodyPose.torso(13, 4, 0).aim(1, 0).hips(0, 2.4).stand(1.5, -4, 1.5, 3.5)).head(15, 2), Ease.SMOOTH)
                .to(WakeGeometry.PULL + 2, shape().arms(-.4F, -.05F, 0, -1.24F, .12F, 0)
                        .body(BodyPose.torso(17, 9, 0).aim(1, 0).hips(0, 3).stand(1.5, -4, 1.5, 3.5)).head(13, 2), Ease.SMOOTH)
                .to(WakeGeometry.FREE, shape().arms(.42F, .12F, .22F, -1.55F, .08F, 0)
                        .body(BodyPose.torso(-7, -40, 3).hips(.6, -2.4).stand(2, 4, 2, -5)).head(9, 6), Ease.DRIVE)
                .to(WakeGeometry.FREE + 4, shape().arms(.5F, .16F, .34F, -1.5F, .02F, -.05F)
                        .body(BodyPose.torso(-4, -44, 4).hips(.8, -2.6).stand(2, 4, 2, -5)).head(12, 6), Ease.SNAP)
                // He watches him all the way down.
                .to(WakeGeometry.FREE + 16, shape().arms(.12F, .1F, .3F, -.1F, 0, -.14F)
                        .body(BodyPose.torso(5, -14, 0).stand(.8, 1, .8, -1)).head(30, 6), Ease.SMOOTH)
                .to(WakeGeometry.RAISE, low.copy().head(34, 4), Ease.SMOOTH)
                // The sword laid across in front of his eyes, two fingers under the flat of it: he reads it.
                .to(WakeGeometry.RAISE + 11, shape().arms(-1.42F, -.5F, .08F, -1.32F, .5F, 0)
                        .body(BodyPose.torso(4, 10, 0).stand(.8, 1, .8, -1)).head(9, -16), Ease.SMOOTH)
                .to(WakeGeometry.FLICK - 6, shape().arms(-1.46F, -.54F, .08F, -1.28F, .46F, 0)
                        .body(BodyPose.torso(5, 13, 0).stand(.8, 1, .8, -1)).head(10, -22), Ease.SMOOTH)
                // Wound across himself, and the whole arm thrown down and out.
                .to(WakeGeometry.FLICK, shape().arms(-1.7F, -.95F, .1F, -.35F, .2F, -.2F)
                        .body(BodyPose.torso(8, 40, -4).hips(-.6, 0).stand(1.4, -1.5, 1.4, 2)).head(4, -4), Ease.SMOOTH)
                .to(WakeGeometry.FLICKED, shape().arms(-.72F, .7F, .5F, .4F, 0, -.5F)
                        .body(BodyPose.torso(15, -34, 5).hips(1, 1).stand(1.8, 2, 1.8, -3)).head(4, 0), Ease.DRIVE)
                .to(WakeGeometry.FLICK + 5, shape().arms(-.5F, .92F, .72F, .5F, 0, -.55F)
                        .body(BodyPose.torso(17, -44, 7).hips(1.2, 1).stand(1.8, 2, 1.8, -3)).head(6, 4), Ease.SNAP)
                .to(WakeGeometry.FLICK + 13, shape().arms(-.46F, .8F, .62F, .34F, 0, -.34F)
                        .body(BodyPose.torso(12, -36, 5).hips(1, .8).stand(1.6, 1.6, 1.6, -2.4)).head(4, 12), Ease.SMOOTH)
                // The drops stopped in the air beside him. His head goes over: he likes it.
                .to(WakeGeometry.NEW + 4, low.copy().body(BodyPose.torso(3, -6, 4)).head(2, 34), Ease.SMOOTH)
                .to(WakeGeometry.NEW + 16, low.copy().body(BodyPose.torso(1, -4, 6)).head(-5, 26), Ease.SMOOTH)
                .to(WakeGeometry.SETS_OFF, low.copy().body(BodyPose.torso(5, 0, 0)).head(-4, 6), Ease.SMOOTH)
                .to(WakeGeometry.SETS_OFF + 14, low.copy().body(BodyPose.torso(7, 0, 0)).head(-6, -24), Ease.SMOOTH)
                .to(WakeGeometry.STOPPED + 26, low.copy().body(BodyPose.torso(7, 0, 0)).head(-7, -8), Ease.SMOOTH)
                .to(WakeGeometry.STANDS, low.copy().body(BodyPose.torso(3, -4, 0).stand(.8, 1, .8, -1)).head(-4, 0), Ease.SMOOTH)
                // "One in there": the open hand goes to the breach with his eyes; "one out here": and comes round to you.
                .to(WakeGeometry.LOOKS_IN + 6, shape().arms(-.02F, .12F, .26F, -1.22F, -.12F, -.08F)
                        .body(BodyPose.torso(5, -16, 0).stand(1, 1.5, 1, -1.5)).head(0, -42), Ease.SMOOTH)
                .to(WakeGeometry.LOOKS_BACK - 4, shape().arms(-.02F, .12F, .26F, -1.12F, -.18F, -.14F)
                        .body(BodyPose.torso(4, -14, 0).stand(1, 1.5, 1, -1.5)).head(0, -40), Ease.SMOOTH)
                .to(WakeGeometry.LOOKS_BACK + 10, shape().arms(0, .1F, .26F, -.72F, -.1F, -.5F)
                        .body(BodyPose.torso(8, -8, 0).stand(1, 1.5, 1, -1.5)).head(-2, 0), Ease.SMOOTH)
                // "Now, how did you do that?": the head over, the hand dropping.
                .to(WakeGeometry.LOOKS_BACK + 26, shape().arms(.02F, .1F, .26F, -.2F, 0, -.24F)
                        .body(BodyPose.torso(5, -4, 7).stand(1, 1.2, 1, -1.2)).head(4, 9), Ease.SMOOTH)
                .to(WakeGeometry.HOLDING + 10, shape().arms(0, .1F, .24F, .02F, 0, -.12F)
                        .body(BodyPose.torso(6, 0, 0).stand(1, 1.2, 1, -1.2)).head(10, 0), Ease.SMOOTH)
                .to(WakeGeometry.GUARD - 6, shape().arms(.3F, .1F, .3F, -.1F, .05F, -.16F)
                        .body(BodyPose.torso(12, -24, 0).hips(0, -.6).stand(1.8, 2.6, 1.8, -2.6)).head(-2, 0), Ease.SMOOTH)
                .to(WakeGeometry.GUARD + 2, shape().arms(-1.12F, -.3F, .06F, -.4F, .16F, -.34F)
                        .body(BodyPose.torso(8, -10, 0).stand(2.2, 2.6, 2.2, -2.8)).head(-8, 0), Ease.SNAP)
                .to(WakeGeometry.GUARD + 9, shape().arms(-.95F, -.28F, .06F, -.35F, .15F, -.3F)
                        .body(BodyPose.torso(12, -16, 0).stand(2.2, 2.6, 2.2, -2.8)).head(-6, 0), Ease.SMOOTH));

        // Peter: as still as the rest of it until the hand that has him moves. The blade drags him back with it; his knees go,
        // and he goes over off them onto his back.
        Shape run = shape().arms(-.35F, 0, .6F, -.35F, 0, -.6F).legs(.15F, .05F, -.05F, -.05F).body(BodyPose.torso(-16, 0, 0)).head(-24, 0);
        TRACKS.put(Pose.RELEASED, new Track(run)
                .to(WakeGeometry.PULL + 2, run, Ease.SMOOTH)
                .to(WakeGeometry.PULL + 6, shape().arms(-.6F, 0, .5F, -.6F, 0, -.5F).legs(.05F, .05F, .12F, -.05F)
                        .body(BodyPose.torso(-24, 4, 0)).head(-36, 0), Ease.SNAP)
                .to(WakeGeometry.FREE + 1, shape().arms(.1F, 0, .4F, .15F, 0, -.4F).legs(-.18F, .05F, .1F, -.05F).knees(.2F, .1F)
                        .body(BodyPose.torso(-20, 0, 0)).head(-20, 6), Ease.SMOOTH)
                .to(WakeGeometry.FREE + 9, shape().arms(.2F, 0, .3F, .25F, 0, -.3F).legs(-.5F, .1F, -.38F, -.1F).knees(1.5F, 1.45F)
                        .body(BodyPose.torso(6, 0, 4)).head(20, 10).drop(.3F), Ease.DRIVE)
                .to(WakeGeometry.FREE + 13, shape().arms(.15F, 0, .35F, .2F, 0, -.3F).legs(-.45F, .1F, -.3F, -.1F).knees(1.5F, 1.5F)
                        .body(BodyPose.torso(-6, 0, 5)).head(-4, 20).drop(.32F), Ease.SMOOTH)
                .to(WakeGeometry.DOWN, shape().arms(.1F, 0, .7F, -.25F, 0, -.3F).legs(-.1F, .08F, -.2F, -.1F).knees(.2F, .35F)
                        .head(-6, 38).laid(1), Ease.DRIVE)
                .to(WakeGeometry.DOWN + 6, shape().arms(.1F, 0, .55F, -.25F, 0, -.18F).legs(.05F, .08F, -.05F, -.1F)
                        .head(0, 43).laid(1), Ease.SNAP));
    }

    /** On the floor, the knees a little up. */
    private static Shape floored() { return shape().legs(-1.5F, .26F, -1.5F, -.26F).knees(.5F, .5F).drop(.6F); }

    static {
        // Supper in the barn (reborn/Mending) ---------------------------------------------------------------------------------

        TRACKS.put(Pose.FLOOR, new Track(floored().arms(-.7F, -.3F, .04F, -.7F, .3F, -.04F).body(BodyPose.torso(7, 0, 0)).head(4, 0)));
        TRACKS.put(Pose.TENDS, new Track(floored().arms(-1.12F, -.34F, .02F, -1.12F, .34F, -.02F).body(BodyPose.torso(10, 0, 0)).head(8, 0)));
        TRACKS.put(Pose.BETWEEN, new Track(floored().arms(-.7F, -.3F, .04F, -.7F, .3F, -.04F).body(BodyPose.torso(5, 0, 0)).head(2, 0))
                .to(10, floored().arms(-.95F, 0, 1.12F, -.95F, 0, -1.12F).body(BodyPose.torso(1, 0, 0)).head(0, 0), Ease.SMOOTH));
        TRACKS.put(Pose.CURLED, new Track(seated().arms(-.72F, -.46F, .06F, -.8F, .52F, -.04F).body(BodyPose.torso(9, 0, 9)).head(24, 14)));
    }

    static {
        // Hugh and Nell, outside the tunnel (reborn/NineFifteen) -------------------------------------------------------------------------------

        // One hand in the other before him, his weight on one leg, and a stoop he has had since the railway.
        TRACKS.put(Pose.WAITS, new Track(shape().arms(-.62F, -.52F, .02F, -.56F, .56F, -.02F).body(BodyPose.torso(6, 0, 1).stand(.8, -.4, .8, .8)).head(2, 0)));
        // The hand goes up to the peak of it, has it, and brings it down to the other one; and his chin follows it.
        Shape held = shape().arms(-.8F, -.5F, .02F, -.76F, .54F, -.02F).body(BodyPose.torso(9, 0, 0).stand(.6, -.3, .6, .6)).head(17, 0);
        TRACKS.put(Pose.UNCAPS, new Track(shape().arms(-.62F, -.52F, .02F, -.56F, .56F, -.02F).body(BodyPose.torso(4, 0, 0).stand(.8, -.4, .8, .8)).head(2, 0))
                .to(9, shape().arms(-2.72F, -.36F, .1F, -.3F, .3F, -.04F).body(BodyPose.torso(1, -5, 0).stand(.8, -.4, .8, .8)).head(12, 0), Ease.SMOOTH)
                .to(13, shape().arms(-2.78F, -.3F, .06F, -.32F, .32F, -.04F).body(BodyPose.torso(1, -5, 0).stand(.8, -.4, .8, .8)).head(8, 0), Ease.SMOOTH)
                .to(27, held, Ease.SMOOTH));
        // His left hand, as high as hers is; and the cap down by his leg.
        TRACKS.put(Pose.ANSWERS, new Track(held)
                .to(12, shape().arms(-.16F, 0, .1F, -2.5F, .12F, .24F).body(BodyPose.torso(3, 4, 2).stand(.6, -.3, .6, .6)).head(6, 0), Ease.SMOOTH));
        // Down to where she is, with both arms out.
        TRACKS.put(Pose.LOW, new Track(shape().arms(-1.3F, .34F, .1F, -1.3F, -.34F, -.1F).legs(KNEE_FRONT, .1F, KNEE_BACK, -.07F).knees(FOLD_FRONT, FOLD_BACK)
                .body(BodyPose.torso(10, 0, 0)).head(2, 0).drop(KNEE_DROP)));
        TRACKS.put(Pose.HOLDS_HER, new Track(shape().arms(-1.3F, .34F, .1F, -1.3F, -.34F, -.1F).legs(KNEE_FRONT, .1F, KNEE_BACK, -.07F).knees(FOLD_FRONT, FOLD_BACK)
                .body(BodyPose.torso(10, 0, 0)).head(2, 0).drop(KNEE_DROP))
                .to(8, shape().arms(-1.18F, -.6F, .04F, -1.42F, .66F, -.04F).legs(KNEE_FRONT, .1F, KNEE_BACK, -.07F).knees(FOLD_FRONT, FOLD_BACK)
                        .body(BodyPose.torso(17, 3, 2)).head(16, 24).drop(KNEE_DROP), Ease.SMOOTH));
        // Hers: straight up beside her head, as it was at the window; and what is left of the wave.
        Shape up = shape().arms(-2.95F, 0, -.3F, .04F, 0, -.08F).body(BodyPose.torso(-2, 0, -2)).head(-6, 0);
        TRACKS.put(Pose.HAND_UP, new Track(up));
        TRACKS.put(Pose.WAVES_ON, new Track(up).to(NineFifteenGeometry.DOWN - NineFifteenGeometry.WAVES, up.copy(), Ease.SMOOTH)
                .to(NineFifteenGeometry.DOWN - NineFifteenGeometry.WAVES + 11, shape().arms(-.1F, 0, .1F, .04F, 0, -.08F).body(BodyPose.torso(1, 0, 0)).head(-4, 0), Ease.SMOOTH));
        TRACKS.put(Pose.ROUND_HIM, new Track(shape().arms(-2.0F, .2F, .1F, -2.0F, -.2F, -.1F).legs(.1F, .03F, -.05F, -.03F).body(BodyPose.torso(8, 0, 0)).head(-10, 0))
                .to(6, shape().arms(-2.2F, -.5F, .06F, -2.0F, .56F, -.06F).legs(.24F, .03F, .1F, -.03F).body(BodyPose.torso(13, -3, -2)).head(2, 28), Ease.SMOOTH));
    }

    /** How long it takes to come into each pose from the one before, in ticks: quick for a blow, slow for a fall. */
    public static float blendTicks(Pose pose) {
        return switch (pose) {
            case STRIKE, BOLT, HIT, THROW -> 1.5F;
            case STARTLE, WIND, SLAM, TUMBLE -> 2.5F;
            case PINNED, DEAD, CRATER, CRY, LIMP, DEFY, WEEPS, EMBRACE, IN_ARMS, GIVES, TAKES, WAITS, ANSWERS, HOLDS_HER, ROUND_HIM -> 8;
            case LOW -> 14;
            case STAB, IMPALED, BLOWN, GASPS -> 1.5F;
            case CLENCH, UNSTEADY -> 2;
            case IDLE, CARRIED -> 6;
            default -> 4;
        };
    }

    /** The whole body in {@code pose}, {@code age} ticks after it began; null for vanilla's own (IDLE, and anything not drawn here). */
    public static float[] frame(Pose pose, float age) {
        Track track = TRACKS.get(pose);
        if (track == null) return null;
        float[] f = track.at(age);
        Shape s = new Shape();
        System.arraycopy(f, 0, s.v, 0, SIZE);
        alive(pose, Math.max(0, age), s);
        return s.v;
    }

    /** What keeps a held shape alive: breathing, trembling, the wave of a hand, sobs, the strain of a grip. */
    private static void alive(Pose pose, float age, Shape s) {
        float breath = wave(age, 46, 1.2);
        switch (pose) {
            case WAVE -> {
                // The hand waves from the wrist up once it's raised.
                float on = Beats.settled(age, 5);
                s.add(RIGHT_ARM + 2, on * wave(age, 9, .32)).add(BODY + 1, on * wave(age, 18, .03));
            }
            case TALK -> {
                s.add(RIGHT_ARM, wave(age, 23, .26)).add(LEFT_ARM, wave(age + 7, 31, .2))
                        .add(RIGHT_ARM + 1, wave(age, 37, .12)).add(HEAD, wave(age, 17, .06)).add(HEAD + 1, wave(age, 53, .1))
                        .add(BODY + 1, wave(age, 41, .05));
            }
            case STARTLE -> s.add(RIGHT_ARM, wave(age, 3.1F, .03)).add(LEFT_ARM, -wave(age, 3.1F, .03)).add(HEAD + 1, wave(age, 29, .25));
            // She has stopped breathing; and the hand at her collar isn't steady.
            case AWED -> s.add(BODY, (float) Math.toRadians(breath * .4)).add(RIGHT_ARM, Beats.settled(age, 50) * wave(age, 3.3F, .02)).add(HEAD + 1, wave(age, 67, .03));
            case UNSTEADY -> s.add(RIGHT_ARM + 2, wave(age, 5.1F, .1)).add(LEFT_ARM + 2, wave(age + 2, 5.7F, .1)).add(BODY + 2, (float) Math.toRadians(wave(age, 7.3F, 3))).add(BODY, (float) Math.toRadians(wave(age, 4.3F, 2))).add(HEAD, wave(age, 4.1F, .03));
            case REELS -> {
                // Two steps and a half back, each a lurch of its own; and after them she only breathes hard.
                float on = 1 - Beats.move(age, 26, 36, Ease.SMOOTH), step = wave(age + 2, 15, .5) * on, hard = Beats.settled(age, 30);
                s.v[LEGS] = Math.max(s.v[LEGS], on);
                s.add(RIGHT_LEG, step).add(LEFT_LEG, -step).add(BODY + 2, (float) Math.toRadians(wave(age, 15, 5) * on)).add(BODY + 1, (float) Math.toRadians(wave(age + 5, 15, 6) * on))
                        .add(RIGHT_ARM + 2, wave(age, 11, .1) * on).add(BODY, hard * (float) Math.toRadians(wave(age, 19, 2))).add(HEAD, hard * wave(age, 19, .03)).add(HEAD + 1, hard * wave(age, 31, .09));
            }
            case PLEAD -> {
                float sob = Math.max(0, wave(age, 14, 1));
                s.add(RIGHT_ARM, wave(age, 2.9F, .05)).add(LEFT_ARM, -wave(age, 2.9F, .05)).add(BODY, sob * .07F).add(HEAD, sob * .08F);
            }
            case WAVES_ON -> {
                // Slowly, from the shoulder, as somebody waves who was told to keep on until they couldn't be seen.
                float on = Beats.settled(age, 6) * (1 - Beats.move(age, NineFifteenGeometry.DOWN - NineFifteenGeometry.WAVES - 4, NineFifteenGeometry.DOWN - NineFifteenGeometry.WAVES, Ease.SMOOTH));
                s.add(RIGHT_ARM + 2, on * wave(age, 13, .36)).add(BODY + 2, on * (float) Math.toRadians(wave(age, 13, 2.2))).add(HEAD + 1, on * wave(age, 26, .05));
            }
            case HAND_ON_GLASS, AT_WINDOW, SEALED, KNEEL, WATCH, WAITS, UNCAPS, ANSWERS, LOW, HOLDS_HER, ROUND_HIM -> s.add(BODY, (float) Math.toRadians(breath)).add(HEAD, (float) Math.toRadians(breath * .5));
            case GLOW -> {
                float hard = wave(age, 2.99F, .15);
                s.add(RIGHT_ARM, hard).add(LEFT_ARM, -hard).add(BODY, hard * .2F).add(HEAD, hard * .3F);
            }
            case SURGE -> {
                // Shaking on his knees; staggering on his feet, a lurch and a turn each step, the arms jerking; a fine fast
                // tremble folded round the light; and violent once he's thrown open.
                int t0 = LastDayFinale.Finale.TED_TALL, f0 = LastDayFinale.Finale.TED_FOLD, o0 = LastDayFinale.Finale.TED_OPEN;
                float hard = age < t0 ? wave(age, 2.99F, .15) : age < f0 ? wave(age, 3.4F, .1) : age < o0 ? wave(age, 2.1F, .05) : wave(age, 1.7F, .2);
                float stagger = age >= t0 && age < f0 ? Beats.settled(age - t0, 6) * (1 - Beats.settled(age - f0 + 8, 8)) : 0;
                s.add(RIGHT_ARM, hard).add(LEFT_ARM, -hard * .8F).add(BODY, hard * .2F).add(HEAD, hard * .3F)
                        .add(BODY + 1, stagger * (float) Math.toRadians(wave(age, 16, 11)))
                        .add(BODY + 2, stagger * (float) Math.toRadians(wave(age + 4, 16, 6)))
                        .add(RIGHT_ARM + 2, stagger * wave(age, 16, .18)).add(LEFT_ARM + 2, -stagger * wave(age + 5, 16, .22));
            }
            case PINNED -> s.add(RIGHT_ARM, wave(age, 31, .25)).add(RIGHT_ARM + 2, wave(age, 2.7F, .03)).add(LEFT_ARM, wave(age, 2.3F, .05))
                    .add(HEAD, wave(age, 53, .12));
            case CRY -> {
                // Sobs: a catch every eight ticks or so that lifts the shoulders and drops the head.
                float sob = (float) Math.pow(Math.max(0, Math.sin(age * 2 * Math.PI / 8.5)), 3);
                s.add(BODY, -sob * .1F).add(HEAD, sob * .12F).add(RIGHT_ARM, sob * .08F).add(LEFT_ARM, sob * .08F);
            }
            case CLING -> s.add(BODY, (float) Math.toRadians(breath)).add(HEAD + 1, wave(age, 61, .1));
            // The branch isn't steady, and she won't stand still either.
            case BAT -> s.add(RIGHT_ARM, wave(age, 5.3F, .035)).add(LEFT_ARM, wave(age, 5.3F, .035)).add(BODY + 1, (float) Math.toRadians(wave(age, 27, 2.5))).add(BODY, (float) Math.toRadians(wave(age, 17, 1.4)));
            case HAND, GIVES, DROPS -> s.add(BODY, (float) Math.toRadians(breath * .7)).add(RIGHT_ARM, wave(age, 3.7F, .012));
            case TAKES -> s.add(BODY, (float) Math.toRadians(breath)).add(LEFT_ARM + 1, wave(age, 34, .06)).add(HEAD, wave(age, 43, .03));
            case GLANCES -> s.add(RIGHT_ARM + 1, wave(age, 13, .05)).add(LEFT_ARM + 1, wave(age + 4, 13, .05)).add(BODY, (float) Math.toRadians(breath * .6));
            // (Shaking, and it doesn't stop.)
            case LEANS, SWEEPS -> s.add(BODY, (float) Math.toRadians(breath * 1.4 + wave(age, 2.3F, .5))).add(HEAD, wave(age, 2.9F, .015));
            case AT_TABLE, BENDS, LAYS, LEFT, FLOOR, TENDS, BETWEEN, CURLED -> s.add(BODY, (float) Math.toRadians(breath * .8)).add(HEAD, wave(age, 47, .02));
            case TELLS -> s.add(RIGHT_ARM, wave(age, 17, .5)).add(RIGHT_ARM + 2, wave(age + 3, 13, .3)).add(LEFT_ARM, wave(age + 6, 21, .45)).add(LEFT_ARM + 2, -wave(age, 15, .3))
                    .add(BODY + 1, wave(age, 19, .16)).add(BODY, wave(age, 11, .05)).add(HEAD, wave(age, 9, .06)).add(HEAD + 1, wave(age, 23, .16));
            case LAUGHS -> {
                float ha = (float) Math.pow(Math.max(0, Math.sin(age * 2 * Math.PI / 4.6)), 2) * Beats.settled(age, 4);
                s.add(BODY, -ha * .07F).add(HEAD, -ha * .08F).add(LEFT_ARM, ha * .07F);
            }
            // (Small screws.)
            case PORES -> s.add(RIGHT_ARM + 1, wave(age, 9, .09)).add(LEFT_ARM + 1, wave(age + 3, 11, .08)).add(HEAD + 1, wave(age, 31, .08)).add(BODY, (float) Math.toRadians(breath * .6));
            case DOZES -> s.add(BODY, (float) Math.toRadians(breath * 1.6));
            case WINDS -> s.add(RIGHT_ARM, wave(age, 15, .17)).add(RIGHT_ARM + 1, wave(age + 3.75F, 15, .2)).add(LEFT_ARM, wave(age + 2, 15, .03)).add(HEAD, wave(age, 57, .04)).add(BODY, (float) Math.toRadians(breath));
            case WEEPS, EMBRACE -> {
                // He makes no noise about it: the shoulders go, and go again, and then a long breath.
                float sob = (float) Math.pow(Math.max(0, Math.sin(age * 2 * Math.PI / 11)), 3) * (.55F + .45F * wave(age, 71, 1));
                s.add(BODY, (float) Math.toRadians(breath) - sob * .07F).add(HEAD, sob * .08F).add(RIGHT_ARM, sob * .05F).add(LEFT_ARM, sob * .03F);
            }
            case IN_ARMS -> s.add(BODY, (float) Math.toRadians(breath)).add(HEAD, wave(age, 11, .02)).add(BODY + 2, (float) Math.toRadians(wave(age, 83, 1.5)));
            // Their steps, coming up through the arms: the feet swing, the head rocks.
            case SNARED -> {
                // Fighting it, hard at first: the legs kicking for a ground that isn't there.
                float fights = Beats.settled(age, 7) * (1 - .55F * Beats.between(age, 30, 60));
                s.add(RIGHT_LEG, wave(age, 15, .45) * fights).add(LEFT_LEG, -wave(age + 2, 15, .45) * fights).add(KNEES, wave(age + 4, 15, .3) * fights).add(KNEES + 1, -wave(age + 6, 15, .3) * fights)
                        .add(RIGHT_ARM, wave(age, 11, .12) * fights).add(LEFT_ARM, -wave(age, 11, .12) * fights).add(BODY + 1, (float) Math.toRadians(wave(age, 13, 9) * fights));
            }
            case CARRIED -> s.add(RIGHT_LEG, wave(age, 11, .06)).add(LEFT_LEG, wave(age + 2, 11, .07)).add(KNEES, wave(age, 11, .1)).add(KNEES + 1, wave(age + 3, 11, .12))
                    .add(HEAD, wave(age, 11, .04)).add(BODY, (float) Math.toRadians(breath));
            case HOVER -> {
                float drift = wave(age, 52, .08);
                s.add(RIGHT_LEG, drift).add(LEFT_LEG, -drift).add(BODY, (float) Math.toRadians(breath * 1.5))
                        .add(RIGHT_ARM + 2, wave(age, 47, .05)).add(LEFT_ARM + 2, -wave(age, 47, .05));
            }
            case FLY -> s.add(RIGHT_LEG, wave(age, 6, .06)).add(LEFT_LEG, -wave(age, 6, .06));
            case GRIP -> {
                // The strain of holding something heavy at the end of a hand: a fine fast tremble through the arm.
                float strain = Beats.settled(age, 6);
                s.add(RIGHT_ARM, strain * wave(age, 2.3F, .04)).add(RIGHT_ARM + 1, strain * wave(age, 3.1F, .03))
                        .add(BODY + 1, strain * wave(age, 19, .04));
            }
            case TUMBLE -> s.add(RIGHT_ARM + 2, wave(age, 7, .3)).add(LEFT_ARM + 2, -wave(age, 7, .3));
            case CRATER -> s.add(RIGHT_ARM + 2, wave(age, 37, .05)).add(HEAD, wave(age, 41, .05));
            case HOLD_BACK -> {
                // Holding it: the arms shake harder the longer it goes on, the shoulders heave with each push.
                float on = Beats.settled(age, 10), hard = Math.min(1, age / 400F);
                float shake = on * (0.03F + 0.05F * hard);
                s.add(RIGHT_ARM, wave(age, 2.3F, shake)).add(LEFT_ARM, -wave(age + 1, 2.6F, shake))
                        .add(RIGHT_ARM + 1, wave(age, 3.7F, shake * .6)).add(BODY, (float) Math.toRadians(wave(age, 23, 3)))
                        .add(HEAD, (float) Math.toRadians(wave(age, 11, 2)));
            }
            case STAGGER -> {
                // Each step a lurch, the reaching hand swaying with it. The legs are the walk's: whoever moves him steps
                // them over the ground he covers, or he slides on still legs.
                float step = wave(age, 14, .55);
                s.add(BODY + 1, (float) Math.toRadians(wave(age, 14, 6))).add(RIGHT_ARM, wave(age, 14, .1)).add(LEFT_ARM, -step * .4F);
            }
            case RUN -> {
                float stride = wave(age, 9, .85);
                s.add(RIGHT_LEG, stride).add(LEFT_LEG, -stride).add(RIGHT_ARM, -stride * .8F).add(LEFT_ARM, stride * .8F)
                        .add(BODY + 1, (float) Math.toRadians(wave(age, 9, 5)));
            }
            case PULLED_BACK, SCREAM -> {
                // Pulling against his hold.
                float pull = wave(age, 7, .12);
                s.add(RIGHT_ARM, pull).add(LEFT_ARM, -pull).add(BODY + 1, (float) Math.toRadians(wave(age, 13, 7)))
                        .add(HEAD + 1, wave(age, 17, .1));
            }
            case VANISH -> s.add(RIGHT_ARM, wave(age, 2.7F, .035)).add(LEFT_ARM, -wave(age, 3.1F, .035)).add(HEAD + 1, wave(age, 31, .16));
            case LAUGH -> {
                // The laugh itself: the ribs and shoulders jerk with each "ha", hard while he is thrown back, a chuckle after.
                float hard = Beats.settled(age, 4) * (1 - .7F * Beats.settled(age, 26));
                float ha = (float) Math.pow(Math.max(0, Math.sin(age * 2 * Math.PI / 4.6)), 2) * hard;
                s.add(BODY, -ha * .1F).add(HEAD, -ha * .09F).add(RIGHT_ARM + 2, ha * .09F).add(LEFT_ARM + 2, -ha * .09F);
            }
            case RESTRAIN -> s.add(BODY + 1, (float) Math.toRadians(wave(age, 13, 5))).add(RIGHT_ARM + 1, wave(age, 7, .05));
            case DEFY, ACCUSE -> {
                // Breathing hard through the nose; the fists never quite still.
                float hard = (float) Math.toRadians(wave(age, 34, 1.8));
                s.add(BODY, hard).add(HEAD, -hard * .5F).add(RIGHT_ARM, wave(age, 34, .03)).add(LEFT_ARM, wave(age + 3, 34, .03))
                        .add(HEAD + 1, wave(age, 71, .05));
            }
            // Straining at it he shakes; loose, he breathes; walking, the free arm swings a little with it.
            case WAKES -> {
                float strain = Beats.between(age, WakeGeometry.STIRS + 6, WakeGeometry.BREAKS - 1) * (age < WakeGeometry.BREAKS ? 1 : 0);
                s.add(BODY + 1, (float) Math.toRadians(wave(age, 1.9F, 2.2 * strain))).add(HEAD + 1, wave(age, 1.7F, .05 * strain));
                if (age < WakeGeometry.BREAKS) break;
                s.add(BODY, (float) Math.toRadians(breath)).add(HEAD, (float) Math.toRadians(-breath * .5));
                float walk = Beats.move(age, WakeGeometry.SETS_OFF, WakeGeometry.SETS_OFF + 14, Ease.SMOOTH)
                        * (1 - Beats.move(age, WakeGeometry.STANDS - 14, WakeGeometry.STANDS, Ease.SMOOTH));
                float swing = com.jayptucker.heroesevolved.time.wayback.WakeGeometry.stride(age);
                s.add(LEFT_ARM, swing * .26F * walk).add(RIGHT_ARM, -swing * .07F * walk).add(BODY + 1, (float) Math.toRadians(-swing * 3 * walk));
            }
            case BRACE -> s.add(BODY + 1, (float) Math.toRadians(wave(age, 11, 6))).add(BODY, (float) Math.toRadians(wave(age, 11, 3)))
                    .add(RIGHT_ARM, wave(age, 7, .1)).add(LEFT_ARM, -wave(age + 2, 8, .1)).add(HEAD + 1, wave(age, 23, .12));
            // The arm that holds him shakes with it, all the way down to the feet; harder as it closes, and hardest as it gives.
            case SEIZE, GRASP, CLENCH, STRAIN -> {
                float grips = pose == Pose.SEIZE ? Beats.settled(age, GripGeometry.WINDUP + 2) : 1;
                float hard = grips * switch (pose) { case STRAIN -> .035F + .06F * Math.min(1, age / 20); case CLENCH -> .03F + .045F * Beats.settled(age, 2) * (1 - Beats.between(age, 14, 34)); default -> .024F; };
                s.add(RIGHT_ARM, wave(age, 2.3F, hard)).add(RIGHT_ARM + 1, wave(age, 3.1F, hard * .8)).add(BODY + 1, wave(age, 19, .02) * grips + wave(age, 2.7F, hard * .3))
                        .add(HEAD, wave(age, 2.9F, hard * .35)).add(BODY, (float) Math.toRadians(breath) * grips).add(LEFT_ARM, pose == Pose.STRAIN ? -wave(age, 2.6F, hard) : wave(age, 34, .03));
            }
            // His head going from side to side at it, no, and his breath coming short.
            case AGHAST -> {
                float no = Beats.between(age, 24, 32) * (1 - Beats.between(age, 84, 100));
                s.add(HEAD + 1, wave(age, 15, .13) * no).add(BODY, (float) Math.toRadians(wave(age, 17, 1.8))).add(RIGHT_ARM, wave(age, 2.9F, .025)).add(LEFT_ARM, wave(age, 17, .04));
            }
            case BUFFETED -> s.add(BODY + 1, (float) Math.toRadians(wave(age, 11, 4))).add(BODY, (float) Math.toRadians(wave(age, 7, 1.6))).add(RIGHT_ARM, wave(age, 3.1F, .03)).add(LEFT_ARM, wave(age + 1, 2.7F, .05));
            // She isn't breathing, and her hands shake.
            case GASPS -> s.add(RIGHT_ARM, wave(age, 2.6F, .018)).add(LEFT_ARM, wave(age + 1, 2.9F, .018)).add(HEAD, wave(age, 3.3F, .008));
            // Down, the breath knocked out of them; up on their elbows, it comes back.
            case BLOWN -> {
                float down = Beats.settled(age, GripGeometry.SLID), knee = Beats.settled(age, GripGeometry.KNELT);
                s.add(HEAD, down * wave(age, 17, .045)).add(BODY, down * (float) Math.toRadians(wave(age, 17, 2.4))).add(RIGHT_ARM, knee * wave(age, 17, .04));
            }
            case HOLD_ON -> {
                // Each heave of the hole (every 22 ticks, ReckoningGeometry.dragged) jerks him forward off his heels, and he
                // hauls back; the arms shake the whole time.
                float since = (age + 13) % 22, heave = age < 20 ? 0 : (float) Math.pow(Math.max(0, 1 - since / 11), 2);
                s.add(BODY, .13F * heave).add(HEAD, .1F * heave + wave(age, 2.7F, .02))
                        .add(RIGHT_ARM, wave(age, 2.3F, .025)).add(LEFT_ARM, wave(age, 2.3F, .025))
                        .add(BODY + 1, (float) Math.toRadians(wave(age, 44, 4)));
            }
            case LOSING -> {
                // The same heaves, and nothing left to haul back with: each one drags the whole of him after it, and he shakes.
                float since = (age + 13) % 22, heave = (float) Math.pow(Math.max(0, 1 - since / 13), 2);
                s.add(BODY, .2F * heave).add(HEAD, .16F * heave + wave(age, 2.3F, .035))
                        .add(RIGHT_ARM, wave(age, 1.9F, .05)).add(LEFT_ARM, wave(age + 1, 2.1F, .05))
                        .add(BODY + 1, (float) Math.toRadians(wave(age, 13, 4)));
            }
            case HELD -> {
                // Streaming in it like a flag: the legs and hips whip, the free hand grabs.
                float loose = Beats.settled(age, OVER);
                s.add(RIGHT_LEG, loose * wave(age, 9, .3)).add(LEFT_LEG, loose * wave(age + 3, 9, .3))
                        .add(BODY + 1, loose * (float) Math.toRadians(wave(age, 17, 5)))
                        .add(LEFT_ARM, loose * wave(age, 15, .22)).add(LEFT_ARM + 2, loose * wave(age + 4, 19, .14))
                        .add(HEAD + 1, loose * wave(age, 21, .1));
            }
            case CRY_OUT -> {
                float shake = Beats.settled(age, 8);
                s.add(RIGHT_ARM, shake * wave(age, 2.9F, .05)).add(BODY, shake * (float) Math.toRadians(wave(age, 4.3F, 2)))
                        .add(HEAD, shake * wave(age, 3.3F, .03));
            }
            case CALL -> s.add(RIGHT_ARM, wave(age, 2.7F, .035)).add(LEFT_ARM, wave(age + 1, 3.1F, .04)).add(BODY, (float) Math.toRadians(wave(age, 4.3F, 1.6)))
                    .add(BODY + 1, (float) Math.toRadians(wave(age, 13, 3))).add(HEAD, wave(age, 3.3F, .03));
            case LEAP -> s.add(RIGHT_LEG, wave(age, 8, .14)).add(LEFT_LEG, -wave(age, 8, .14)).add(LEFT_ARM, wave(age, 13, .1));
            case LIMP -> s.add(RIGHT_ARM, wave(age, 31, .06)).add(LEFT_ARM, wave(age + 9, 31, .06)).add(HEAD + 1, wave(age, 43, .05));
            default -> { }
        }
    }

    /**
     * The body as drawn: {@code to} at {@code age}, coming in from {@code from} as it was ({@code fromAge}) when the
     * change came. Either may be null (vanilla's own); null if both are.
     */
    public static float[] blend(Pose from, float fromAge, Pose to, float age) {
        float[] now = frame(to, age);
        float k = Beats.ease(Ease.SMOOTH, Beats.between(age, 0, blendTicks(to)));
        if (k >= 1 || from == to) return now;
        float[] before = frame(from, fromAge);
        if (before == null && now == null) return null;
        if (before == null) before = vanillaLike(now);
        if (now == null) now = vanillaLike(before);
        return lerp(before, now, k);
    }

    /** Vanilla's own body, in a frame shaped like {@code like}: nothing replaced, nothing bent. */
    static float[] vanillaLike(float[] like) {
        float[] v = new Shape().v;
        // The angles stay where the other frame has them, so only the weights blend: vanilla's own swing comes back.
        System.arraycopy(like, RIGHT_ARM, v, RIGHT_ARM, LEFT_LEG + 3 - RIGHT_ARM);
        v[ARMS] = 0;
        v[LEGS] = 0;
        return v;
    }

    /** The body pose in a frame. */
    public static BodyPose body(float[] frame) {
        float[] b = new float[BodyPose.SIZE];
        System.arraycopy(frame, BODY, b, 0, BodyPose.SIZE);
        return BodyPose.of(b);
    }
}
