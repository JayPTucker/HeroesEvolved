package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How someone who takes powers moves: slow and certain until the moment of taking, then everything at once. The hand
 * leads and the body leans back against what it holds, as if pulling something heavy out of a well; what comes in
 * rocks the whole body back. Three families: reaching (sense, draw, grip, press), taking in (take, breath) and giving it
 * up (hurl, shed), and the awakening. The arms are in {@code client/AbsorbPoses} on the beats below; the timings the
 * server keeps are {@link AbsorbGeometry}'s. Shapes come from the animation skill's references/shapes.md.
 */
public final class AbsorbMotion {
    /** Sense: bowed over the hand on the heart by here. */
    public static final float SENSED = 6;
    /** The draw: the hand is out and hooked by here, and the body leans back against it. */
    public static final float REACHED = 5;
    /** Take: the hand is torn back to the chest by here; the body settles between the last two. */
    public static final float TORN = 3, SETTLING = 10, SETTLED = 18;
    /** Heart Grip: thrust out by here, held open while the outline shapes, then the fingers close as the server's blow lands. */
    public static final float THRUST = AbsorbGeometry.GRIP_SHAPED - 1, CLOSING = AbsorbGeometry.GRIP_SHAPED, CLOSED = AbsorbGeometry.GRIP_LAND;
    /** Unleash: gathered at the heart by here, thrown by the next. */
    public static final float GATHERED = 4, THROWN = 7;
    /** Cast Off: crossed tight by here, flung open as it lets go. */
    public static final float CROSSED = AbsorbGeometry.CAST_OFF_LAND - 2, FLUNG = AbsorbGeometry.CAST_OFF_LAND;
    /** Stolen Breath: opened by here, held until the breath arrives. */
    public static final float OPENED = 6, BREATHED = AbsorbGeometry.BREATH_ARRIVE + 2;
    /** Nullify: the palm is on the chest by here. */
    public static final float PRESSED = AbsorbGeometry.NULLIFY_LAND;
    /** The awakening: bent over the heart until here (its charge, in ticks), then thrown open. */
    public static final int AWAKENED = 30;

    /** Where the reaching moves come back to: upright, weight back a little, the head steady. */
    private static final BodyPose READY = BodyPose.torso(2, -4, 0).stand(1.5, -2.5, 1.5, 2.5).head(2, .1);

    // Reaching.

    private static final Beats SENSE = Beats
            .from(READY)
            .to(SENSED, BodyPose.torso(10, -8, -5).stand(1.2, -1.5, 1.2, 1.5).head(20, .3), Ease.SMOOTH)
            .hold(SENSED + 18)
            .to(SENSED + 28, READY, Ease.SMOOTH);

    /** Leaning back against the hold, the lead shoulder forward behind the reaching arm. */
    private static final Beats DRAW = Beats
            .from(READY)
            .to(REACHED, BodyPose.torso(-9, 20, 3).hips(0, -1.2).stand(1.5, -4.5, 1.5, 5).head(-2, .15).aim(1, 0), Ease.SMOOTH);

    /** The hand torn home, the body rocked back by what comes in, the chin up; then steadying. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(-9, 20, 3).hips(0, -1.2).stand(1.5, -4.5, 1.5, 5).head(-2, .15))
            .to(TORN, BodyPose.torso(-20, -6, -2).hips(0, -2).stand(2, -6, 2, 3).head(-24, .2), Ease.SNAP)
            .hold(SETTLING)
            .to(SETTLED, READY, Ease.SMOOTH);

    /** A hand thrust at the far foe, the body behind it; the fingers close with a twist through the shoulders. */
    private static final Beats GRIP = Beats
            .from(READY)
            .to(THRUST, BodyPose.torso(10, 26, 4).hips(0, .8).stand(1, -5.5, 1, 6).head(0, .1).aim(1, 0), Ease.SNAP)
            .hold(CLOSING)
            .to(CLOSED, BodyPose.torso(6, 18, -6).hips(0, -.4).stand(1, -5.5, 1, 6).head(-4, .1).aim(1, 0), Ease.SNAP)
            .hold(CLOSED + 5)
            .to(CLOSED + 12, READY, Ease.SMOOTH);

    /** The power gathered under a palm at the heart, wound back, then thrown palm first with the whole body. */
    private static final Beats HURL = Beats
            .from(READY)
            .to(GATHERED, BodyPose.torso(4, -22, -4).hips(0, -.6).stand(1.5, -4, 1.5, 4).head(4, .2), Ease.SMOOTH)
            .to(THROWN, BodyPose.torso(14, 30, 6).hips(0, 1.2).stand(1, -6.5, 1, 6).head(-2, .1).aim(1, 0), Ease.SNAP)
            .hold(THROWN + 5)
            .to(THROWN + 13, READY, Ease.SMOOTH);

    /** A palm driven flat onto the chest, weight on the front foot, and held there while it goes quiet. */
    private static final Beats PRESS = Beats
            .from(READY)
            .to(PRESSED, BodyPose.torso(14, 22, 2).hips(0, 1).stand(1, -5.5, 1, 6.5).head(2, .1).aim(1, 0), Ease.SNAP)
            .hold(PRESSED + 8)
            .to(PRESSED + 16, READY, Ease.SMOOTH);

    // Taking in.

    /** Arms opening low, the chest lifting, the head going back: a long breath in that isn't theirs. */
    private static final Beats BREATH = Beats
            .from(READY)
            .to(OPENED, BodyPose.torso(-12, 0, 0).hips(0, -.6).stand(2, -2.5, 2, 2.5).head(-22, .3), Ease.SMOOTH)
            .hold(BREATHED)
            .to(BREATHED + 3, BodyPose.torso(6, 0, 0).stand(2, -3, 2, 3).head(10, .2), Ease.SNAP)
            .to(BREATHED + 12, READY, Ease.SMOOTH);

    // Giving it up.

    /** Folded over arms crossed tight on the chest, holding it in; then thrown open and back as it goes. */
    private static final Beats SHED = Beats
            .from(READY)
            .to(CROSSED, BodyPose.torso(18, 0, 0).hips(0, -.8).stand(2, -3.5, 2, 3.5).head(14, .2), Ease.SMOOTH)
            .to(FLUNG, BodyPose.torso(-16, 0, 0).hips(0, -1.6).stand(3, -4, 3, 4).head(-16, .2), Ease.SNAP)
            .hold(FLUNG + 6)
            .to(FLUNG + 14, READY, Ease.SMOOTH);

    /**
     * The first time: doubled over a hand clutching the heart, the shoulders hitching as every power near pulls at it,
     * harder and harder; then thrown upright and open, arms wide, drawing it all in.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(30, -10, -6).hips(0, -1).stand(2, -3, 2, 3).head(22, .3))
            .hold(AWAKENED)
            .to(AWAKENED + 3, BodyPose.torso(-18, 0, 0).hips(0, -1.4).lift(.6).stand(3, -3.5, 3, 3.5).head(-20, .2), Ease.SNAP);

    private AbsorbMotion() {}

    /** Straining against what it holds, faded in once the shape has settled. */
    private static BodyPose strained(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 2.2F, size) * Beats.settled(age, from), 0, Beats.wave(age, 3.1F, size * .5) * Beats.settled(age, from), 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case ABSORB_SENSE -> SENSE.at(age);
            // Leaning back against it, the pull rocking the shoulders: harder the longer it's held.
            case ABSORB_DRAW -> strained(DRAW.at(age), age, REACHED, .6 + .9 * Beats.between(age, REACHED, AbsorbGeometry.DRAW_TICKS));
            case ABSORB_TAKE -> TAKE.at(age);
            case ABSORB_GRIP -> GRIP.at(age);
            case ABSORB_HURL -> HURL.at(age);
            case ABSORB_SHED -> age < CROSSED ? strained(SHED.at(age), age, 2, .8) : SHED.at(age);
            case ABSORB_BREATH -> BREATH.at(age);
            case ABSORB_PRESS -> PRESS.at(age);
            case ABSORB_AWAKEN -> age < AWAKENED ? strained(AWAKEN.at(age), age, 0, .4 + 1.6 * Beats.between(age, 0, AWAKENED))
                    : AWAKEN.at(age);
            default -> BodyPose.NONE;
        };
    }
}
