package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a builder moves: someone judging weight and balance, with the hands and the knees. A build squats down to frame
 * the shape, rises with it as it goes up, and then checks it, one foot back, one hand out, the head tipped to sight
 * along it. The arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry} on the beats below; they leave
 * the legs alone, so these set {@code stand}. Shapes come from the animation skill's references/shapes.md.
 */
public final class AssemblyMotion {
    /** Form: the hands frame the shape by here, push it apart between {@code FRAMED} + 1 and {@code FORMED}. */
    public static final float FRAMED = 3, FORMED = 8, CHECKED = 12;
    /** Flick: snapped out by here, settling between {@code FLICK_SETTLING} and {@code FLICK_SETTLED}. */
    public static final float FLICKED = 2, FLICK_SETTLING = 3, FLICK_SETTLED = 8;
    /** Plant: pressed down by here, flicked up between {@code LOCKING} and {@code LOCKED}. */
    public static final float PRESSED = 4, LOCKING = 6, LOCKED = 9;
    /** Raise: the arms swept up from low to high by here. */
    public static final float RISEN = 10;
    /** Call: the hand drawn home to the chest by here. */
    public static final float CALLED = 6;
    /** The hammer: wound up over the head by here, brought down by {@code STRUCK}, held until {@code HAMMER_HELD}. */
    public static final float WOUND = 2.5F, STRUCK = 5, HAMMER_HELD = 8, HAMMER_UP = 12;
    /** The awakening: squatting lower to frame a shape it can't yet hold, for its charge (in ticks). */
    public static final int AWAKENED = 50;
    /** The awakening's release: risen with it by here, then checking it until {@code AWAKE_CHECKED}. */
    public static final float AWAKE_RISEN = AWAKENED + 6, AWAKE_CHECKED = AWAKENED + 16;

    private AssemblyMotion() {}

    /** At rest between builds: square, the weight even, the head up looking at the work. */
    private static final BodyPose SQUARE = BodyPose.torso(4, 0, 0).head(2, 0).stand(1.5, -1.5, 1.5, 1.5);
    /** Squatting to frame: folded over the knees, hips back, the head up on the shape. */
    private static final BodyPose FRAMING = BodyPose.torso(16, 0, 0).hips(0, -.7).head(-10, 0).stand(2, -2, 2, 2);
    /** Checking the work: one foot back, the weight on it, the head tipped to sight along the shape. */
    private static final BodyPose CHECKING = BodyPose.torso(-2, 10, 0).hips(0, -.3).head(-2, .5).stand(1.5, -4, 1.5, 1.5);

    /** Form: squats to frame it, rises as it snaps together, then checks it with one foot back. */
    private static final Beats FORM = Beats
            .from(SQUARE)
            .to(FRAMED, FRAMING, Ease.SMOOTH)
            .to(FORMED, BodyPose.torso(-4, 0, 0).hips(0, .2).head(-8, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .to(CHECKED, CHECKING, Ease.SMOOTH);

    /** Flick: the shoulder turns in after the flat hand, the weight goes forward, then settles back. */
    private static final Beats FLICK = Beats
            .from(SQUARE)
            .to(FLICKED, BodyPose.torso(10, 18, 2).hips(0, .7).head(-4, .3).stand(1.5, -3.5, 1.5, 3).aim(1, 0), Ease.SNAP)
            .hold(FLICK_SETTLING)
            .to(FLICK_SETTLED + 3, CHECKING, Ease.SMOOTH);

    /** Plant: squatted right down over the palms, then up off the knees as the pad locks. */
    private static final Beats PLANT = Beats
            .from(SQUARE)
            .to(PRESSED, BodyPose.torso(32, 0, 0).hips(0, -.9).head(-18, 0).stand(2, -2.5, 2, 2.5), Ease.SMOOTH)
            .hold(LOCKING)
            .to(LOCKED, BodyPose.torso(-6, 0, 0).hips(0, .2).head(-6, 0).stand(2, -2, 2, 2), Ease.SNAP)
            .to(LOCKED + 5, SQUARE, Ease.SMOOTH);

    /** Raise: rising out of a squat with the arms, the chin following the turrets up. */
    private static final Beats RAISE = Beats
            .from(FRAMING)
            .to(RISEN, BodyPose.torso(-10, 0, 0).hips(0, .3).head(-18, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH);

    /** Stride: balancing on air, arms out, the weight easing from side to side. */
    private static final Beats STRIDE = Beats
            .from(SQUARE)
            .to(3, BodyPose.torso(2, 0, 0).head(4, 0).stand(.8, -1.5, .8, 1.5), Ease.SMOOTH);

    /** Call: leaning out after the open hand, then drawn back upright as the Matter comes home. */
    private static final Beats CALL = Beats
            .from(BodyPose.torso(12, 12, 0).hips(0, .5).head(-4, .3).stand(1.5, -3, 1.5, 2.5).aim(1, 0))
            .to(CALLED, BodyPose.torso(-4, -4, 0).hips(0, -.3).head(2, .2).stand(1.5, -3, 1.5, 2), Ease.SMOOTH);

    /** Monument's gather: squatted a little, turning with each hand as it hauls the Matter in. */
    private static final Beats GATHER = Beats
            .from(SQUARE)
            .to(4, BodyPose.torso(10, 0, 0).hips(0, -.5).head(-6, 0).stand(2, -2.5, 2, 2.5), Ease.SMOOTH);

    /** The hammer: arched back under it overhead (the chin level, or the face is under the fists), then folded down from the hips after it, then up. */
    private static final Beats HAMMER = Beats
            .from(SQUARE)
            .to(WOUND, BodyPose.torso(-8, 0, 0).hips(0, .3).head(4, 0).stand(2, -3, 2, 3), Ease.SMOOTH)
            .to(STRUCK, BodyPose.torso(30, 0, 0).hips(0, -.6).head(-20, 0).stand(2, -3.5, 2, 3.5), Ease.SNAP)
            .hold(HAMMER_HELD)
            .to(HAMMER_UP, SQUARE, Ease.SMOOTH);

    /**
     * The first time: squatting lower and lower over a shape the hands are framing and can't yet hold, the head
     * tipping as it judges it; then it rises with the shape and checks it, one foot back, one hand out.
     */
    private static final Beats AWAKEN = Beats
            .from(SQUARE)
            .to(AWAKENED * .7F, BodyPose.torso(32, 0, 0).hips(0, -1.3).head(-16, 0).stand(2.5, -2.5, 2.5, 2.5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKE_RISEN, BodyPose.torso(-8, 0, 0).hips(0, .3).head(-14, 0).stand(2, -2, 2, 2), Ease.SMOOTH)
            .to(AWAKE_CHECKED, CHECKING, Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case MATTER_FORM -> FORM.at(age);
            case MATTER_FLICK -> FLICK.at(age);
            case MATTER_PLANT -> PLANT.at(age);
            case MATTER_RAISE -> RAISE.at(age);
            // Balancing: the weight eases side to side with the arms.
            case MATTER_STRIDE -> STRIDE.at(age).sway(0, 0, Beats.wave(age, 25, 5), Beats.wave(age, 25, .6), 0);
            case MATTER_CALL -> CALL.at(age);
            case KINETIC_GATHER -> GATHER.at(age).sway(0, Beats.wave(age, 16.5F, 10) * Beats.settled(age, 0), 0, 0, 0);
            case STYLE_HAMMER -> HAMMER.at(age);
            case MATTER_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                // Judging it: the head tips one way and the other, the weight shifts under it.
                double judge = Beats.settled(age, 6);
                yield AWAKEN.at(age).sway(0, 0, Beats.wave(age, 30, 6 * judge), Beats.wave(age, 30, .5 * judge), 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
