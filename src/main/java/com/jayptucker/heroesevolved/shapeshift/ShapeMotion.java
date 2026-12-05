package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a shapeshifter moves: a body that doesn't quite fit, moving from the spine. A change curls it up, one shoulder
 * rising before the other (the uneven {@code tilt}); then it unrolls through the new shape, and afterwards it tries the
 * new weight from foot to foot (the hips rocking side to side, dying away). The arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry} on the beats below; they leave the legs alone, so these set {@code stand}. Shapes
 * come from the animation skill's references/shapes.md.
 */
public final class ShapeMotion {
    /** Study: the fingers at the temple by here. */
    public static final float STUDIED = 4;
    /** Sweep: the palm up before the face by here, drawn down over it by {@code SWEPT}. */
    public static final float FACED = 3, SWEPT = 11;
    /** Lunge: thrown out by here, held until {@code LUNGE_HELD}, back by {@code LUNGE_BACK}. */
    public static final float LUNGED = 2, LUNGE_HELD = 6, LUNGE_BACK = 9;
    /** Touch: the palm on the creature by here. */
    public static final float TOUCHED = 3;
    /** Shed: the shoulders rolled back by here, loose again between {@code SHED_EASING} and {@code SHED_EASED}. */
    public static final float SHED = 3, SHED_EASING = 7, SHED_EASED = 13;
    /** Reflect and Guard: up (or crossed) by here, held until {@code HELD}, let go by {@code LET_GO}. */
    public static final float UP = 3, HELD = 12, LET_GO = 16;
    /** Slam: the fists raised by here, driven down by {@code DRIVEN}. */
    public static final float RAISED = 3, DRIVEN = 6;
    /** Nightmare: reared up by here, held until {@code REARED}, dropped by {@code DROPPED}. */
    public static final float FLUNG = 4, REARED = 16, DROPPED = 22;
    /** The awakening: curled round a hand at the temple for its charge (in ticks); then it unrolls. */
    public static final int AWAKENED = 30;
    /** The awakening's release: unrolled by here, then trying the new weight until {@code AWAKE_SETTLED}. */
    public static final float AWAKE_OPEN = AWAKENED + 5, AWAKE_SETTLED = AWAKENED + 24;

    private ShapeMotion() {}

    /** Not quite at home in itself: one shoulder a little high, the weight on one hip. */
    private static final BodyPose UNEASY = BodyPose.torso(4, 0, 4).hips(.5, 0).head(2, 0).stand(1, -1, 1, 1);
    /** Curled up round a change, the near shoulder hiked higher than the other. */
    private static final BodyPose CURLED = BodyPose.torso(20, -6, 10).hips(.3, -.5).head(14, 0).stand(1.5, -1.5, 1, 1.5);

    /** Study: the head cocked to the hand at the temple, the weight dropped on one hip, watching. */
    private static final Beats STUDY = Beats
            .from(UNEASY)
            .to(STUDIED, BodyPose.torso(2, 8, 6).hips(1, 0).head(-4, .5).stand(.5, -1, 1.5, 1.5), Ease.SMOOTH);

    /** Sweep: curled down under the hand as it draws the new face, then unrolled through it, chin up. */
    private static final Beats SWEEP = Beats
            .from(UNEASY)
            .to(FACED, BodyPose.torso(-4, 0, 6).head(-10, 0).stand(1, -1, 1, 1), Ease.SMOOTH)
            .to(SWEPT * .6F, CURLED, Ease.SMOOTH)
            .to(SWEPT + 3, BodyPose.torso(-6, 0, -4).hips(-.4, .2).head(-6, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /** Lunge: the spine thrown out after the lengthening arm, the hips going with it, then pulled back in. */
    private static final Beats LUNGE = Beats
            .from(UNEASY)
            .to(LUNGED, BodyPose.torso(20, 22, 6).hips(0, 1.2).head(-8, .3).stand(1, -5, 1, 4).aim(1, 0), Ease.SNAP)
            .hold(LUNGE_HELD)
            .to(LUNGE_BACK + 3, UNEASY, Ease.SMOOTH);

    /** Touch: leaning in over the palm, the head tipped to the creature as its shape is taken. */
    private static final Beats TOUCH = Beats
            .from(UNEASY)
            .to(TOUCHED, BodyPose.torso(16, 12, 4).hips(0, .6).head(6, .4).stand(1, -3, 1, 2.5).aim(1, 0), Ease.SMOOTH);

    /** Shed: curled, then the chest thrown back out of the old shape, one shoulder first; then loose again. */
    private static final Beats SHED_OUT = Beats
            .from(CURLED)
            .to(SHED, BodyPose.torso(-16, 0, -8).hips(-.5, .4).head(-14, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SNAP)
            .hold(SHED_EASING)
            .to(SHED_EASED, UNEASY, Ease.SMOOTH);

    /** Reflect: leaning back from the attacker behind the raised palm, the head turned a little away. */
    private static final Beats REFLECT = Beats
            .from(UNEASY)
            .to(UP, BodyPose.torso(-8, -10, 4).hips(0, -.5).head(4, .3).stand(1, -3.5, 1, 2).aim(1, 0), Ease.SNAP)
            .hold(HELD)
            .to(LET_GO + 2, UNEASY, Ease.SMOOTH);

    /** Guard: curled in behind the crossed forearms as the plates lock on, the shoulders hiked unevenly. */
    private static final Beats GUARD = Beats
            .from(UNEASY)
            .to(UP, CURLED, Ease.SNAP)
            .hold(HELD)
            .to(LET_GO + 2, UNEASY, Ease.SMOOTH);

    /** Slam: reared up under the raised fists, then folded down from the spine after them. */
    private static final Beats SLAM = Beats
            .from(UNEASY)
            .to(RAISED, BodyPose.torso(-14, 0, 4).hips(0, .2).head(-12, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .to(DRIVEN, BodyPose.torso(36, 0, -6).hips(0, -.5).head(-18, 0).stand(1.5, -2.5, 1.5, 2.5), Ease.SNAP)
            .hold(DRIVEN + 4)
            .to(DRIVEN + 10, UNEASY, Ease.SMOOTH);

    /** Nightmare: reared up and back as the arms fling wide, crooked, one shoulder high; then dropped. */
    private static final Beats NIGHTMARE = Beats
            .from(CURLED)
            .to(FLUNG, BodyPose.torso(-18, 0, -10).hips(.4, .3).head(-16, 0).stand(1.5, -2, 1.5, 2), Ease.SNAP)
            .hold(REARED)
            .to(DROPPED, UNEASY, Ease.SMOOTH);

    /**
     * The first time: curled tighter and tighter round a hand at the temple, the shoulders hitching up unevenly, until
     * the change takes; then it unrolls through the new shape and tries the new weight from foot to foot.
     */
    private static final Beats AWAKEN = Beats
            .from(UNEASY)
            .to(AWAKENED * .7F, BodyPose.torso(26, -8, 14).hips(.3, -.6).head(18, 0).stand(1.5, -1.5, 1, 1.5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKE_OPEN, BodyPose.torso(-12, 0, -6).hips(-.4, .4).head(-12, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH)
            .to(AWAKE_SETTLED, UNEASY, Ease.SMOOTH);

    /** Trying the new weight: the hips rocking side to side from {@code from}, dying away over a second. */
    private static BodyPose rocking(BodyPose pose, float age, float from) {
        double rock = Beats.settled(age, from) * (1 - Beats.between(age, from + 4, from + 24));
        return pose.sway(0, 0, Beats.wave(age, 14, 4 * rock), Beats.wave(age, 14, .8 * rock), 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SHIFT_STUDY -> STUDY.at(age).sway(Beats.wave(age, 7, 1.5) * Beats.settled(age, STUDIED - 2), 0, 0, 0, 0);
            case SHIFT_SWEEP -> rocking(SWEEP.at(age), age, SWEPT);
            case SHIFT_LUNGE -> LUNGE.at(age);
            case SHIFT_TOUCH -> TOUCH.at(age);
            case SHIFT_SHED -> rocking(SHED_OUT.at(age), age, SHED_EASING);
            case SHIFT_REFLECT -> REFLECT.at(age);
            case SHIFT_GUARD -> GUARD.at(age);
            case SHIFT_SLAM -> SLAM.at(age);
            case SHIFT_NIGHTMARE -> NIGHTMARE.at(age).sway(0, 0, Beats.wave(age, 2.3F, 2) * Beats.between(age, FLUNG, REARED), 0, 0);
            case SHIFT_AWAKEN -> {
                if (age >= AWAKENED) yield rocking(AWAKEN.at(age), age, AWAKE_OPEN);
                // The shoulders hitch up unevenly, harder as the change comes.
                double hitch = 1 + 3 * Beats.between(age, 0, AWAKENED);
                yield AWAKEN.at(age).sway(0, 0, Beats.wave(age, 9, hitch), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
