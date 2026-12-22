package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a precise conductor of time moves: in the hands, exact. The body turns slowly against the gesture, then one crisp
 * movement is stopped dead, and after it the body is held exactly still while the world moves (no breath, no sway: the
 * stillness is the point). Three families: the wrist (snap, wind, turn, recall: a watch held at the chest), the hand
 * thrown at the world (halt, plant, throw, crush, the blink) and the blade (draw, cut), plus holding time itself
 * (still, frame), and the way back's hold (kneel, knelt, slip). The arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's references/shapes.md.
 */
public final class TimeMotion {
    /** Halt: the palm is thrust out by here, then drawn back into a fist between these. */
    public static final float THRUST = 3, CLOSING = 8, CLOSED = 13;
    /** Snap: the hand raised beside the head by here, the fingers snapped between these. */
    public static final float RAISED = 3, SNAPPED = 6;
    /** Plant: raised until here, then pressed down at the ground by here. */
    public static final float PRESSING = 1, PRESSED = 6;
    /** Recall: the watch held at the chest until here, then flicked open out to the side by here. */
    public static final float OPENING = 7, OPENED = 11;
    /** Wind and turn: the hands come to the crown by here. */
    public static final float LIFTED = 3;
    /** Turn: twisted at the chest until here, then flicked out at the target by here. */
    public static final float FLICKING = 6, FLICKED = 9;
    /** Frame: both hands raised before the face by here. */
    public static final float FRAMED = 4;
    /** Throw: raised back until here, then whipped forward along the aim by here. */
    public static final float WHIPPING = 1, WHIPPED = 4;
    /** Draw: the blade is across the body by here. */
    public static final float DRAWN = 3;
    /** Blink: folded in by here, gone and back by here. */
    public static final float FOLDED = 2, UNFOLDED = 6;
    /** Crush: the hand reaches out by here, then the fingers close on the point between these. */
    public static final float REACHED = 4, CLOSING_IN = 6, CRUSHED = 10;
    /** Still: drawn in, clenched and shaking until here, then locked dead still. */
    public static final float CLENCHED = 5, LOCKED = 8;
    /**
     * Split (The Other You): the hand pressed flat to the chest by here, the body shuddering with it until here, then
     * torn open sideways (the other self slides out of you) by here; held until here, then square again by here.
     */
    public static final float PRESSED_IN = 2, SHUDDERED = 8, TORN = 10, TORN_HELD = 20, SPLIT_DONE = 26;
    /**
     * The hold (the way back, time/wayback/WayBackHold): dropped onto one knee by here, the forward hand slapped onto
     * the knee, and settled by here; then held dead still. A slip: pitched forward onto the free hand by here, shaking
     * until here, back up on the knee by here (the held kneel takes over from here, where the two are the same pose).
     */
    public static final float DROPPED = 3, KNELT = 8, SLIPPED = 2, CAUGHT = 10, SLIP_DONE = 18;
    /**
     * The last blow over Sylar (time/wayback/WayBackButterfly): stepped up to him by here, drawn up overhead by here and
     * held, shaking, until it falls here; stopped dead by here; back off a step by here; the arm down by here, and done.
     */
    public static final float BLOW_STEP = 8, BLOW_RAISED = 20, BLOW_FALLS = 46, BLOW_STOPPED = 49, BLOW_SHRINKS = 54, BLOW_LOWERED = 84, BLOW_DONE = 96;

    /** Where every move comes back to: upright, square, the hands low. Nothing moves until the next gesture. */
    private static final BodyPose SQUARE = BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3);

    // The hand thrown at the world: the body turns slowly against it, then stops dead.

    /** The shoulders turn away, then the palm thrust out square, and held dead still as the clock locks. */
    private static final Beats HALT = Beats
            .from(BodyPose.torso(2, -10, 0).stand(1.5, -3.5, 1.5, 3))
            .to(THRUST, BodyPose.torso(6, 18, 2).hips(0, .5).stand(1, -5.5, 1.5, 4.5).head(-2, .7).aim(1, 0), Ease.SNAP)
            .hold(CLOSING)
            .to(CLOSED, BodyPose.torso(4, 14, 1).hips(0, .4).stand(1, -5, 1.5, 4).head(0, .7).aim(1, 0), Ease.SMOOTH);

    /** Raised with the elbow out, the head turned a little from it; then pressed down at the ground ahead, bowing. */
    private static final Beats PLANT = Beats
            .from(BodyPose.torso(-4, -8, -4).stand(1.5, -3.5, 1.5, 3).head(-6, .3))
            .hold(PRESSING)
            .to(PRESSED, BodyPose.torso(34, 10, 4).hips(0, -.3).stand(2, -6, 2, 5).head(-14, .4).aim(1, 0), Ease.SNAP)
            .hold(12)
            .to(18, SQUARE, Ease.SMOOTH);

    /** Turned away with the arm raised back, then whipped round behind it along the aim, stopped dead. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-4, -26, -6).hips(0, -.3).stand(1, -4, 1.5, 4).head(0, .5))
            .hold(WHIPPING)
            .to(WHIPPED, BodyPose.torso(10, 26, 6).hips(0, .7).stand(.5, -6, 1.5, 5).head(-2, .7).aim(1, 0), Ease.SNAP)
            .hold(9)
            .to(14, SQUARE, Ease.SMOOTH);

    /** A hand reached out at a point in space, the body leaning after it; the fingers close and the body is pulled in. */
    private static final Beats CRUSH = Beats
            .from(SQUARE)
            .to(REACHED, BodyPose.torso(8, 16, 2).hips(0, .5).stand(1, -5, 1.5, 4).head(-4, .7).aim(1, 0), Ease.SMOOTH)
            .hold(CLOSING_IN)
            .to(CRUSHED, BodyPose.torso(14, 20, 4).hips(0, .7).stand(1, -6, 1.5, 5).head(-6, .7).aim(1, 0), Ease.SNAP)
            .hold(14)
            .to(20, SQUARE, Ease.SMOOTH);

    /** Folded in on the step, the head ducked; then upright and square, stopped dead where it lands. */
    private static final Beats BLINK = Beats
            .from(SQUARE)
            .to(FOLDED, BodyPose.torso(16, 0, 0).hips(0, -.2).stand(1.5, -4, 1.5, 3.5).head(10, 0), Ease.SNAP)
            .to(UNFOLDED, SQUARE, Ease.SNAP);

    // The wrist: a watch held at the chest, the head bowed over it.

    /** Raised beside the head, the head tipped to it; the snap stops the body dead, the chin up on the world. */
    private static final Beats SNAP = Beats
            .from(BodyPose.torso(0, -6, -2).stand(1.5, -3.5, 1.5, 3).head(4, .2))
            .to(RAISED, BodyPose.torso(-2, -12, -4).stand(1.5, -3.5, 1.5, 3).head(6, .3), Ease.SMOOTH)
            .to(SNAPPED, BodyPose.torso(-4, 4, 0).stand(1.5, -3.5, 1.5, 3).head(-6, .6), Ease.SNAP);

    /** Bowed over a crown turned at the chest, the shoulders turning slowly against the wrist. */
    private static final Beats WIND = Beats
            .from(SQUARE)
            .to(LIFTED, BodyPose.torso(14, 0, 0).stand(1.5, -3.5, 1.5, 3).head(18, 0), Ease.SMOOTH);

    /** Bowed over the crown, then the head and shoulders up and turned to the target as it is flicked out. */
    private static final Beats TURN = Beats
            .from(SQUARE)
            .to(LIFTED, BodyPose.torso(12, -6, 0).stand(1.5, -3.5, 1.5, 3).head(16, .1), Ease.SMOOTH)
            .hold(FLICKING)
            .to(FLICKED, BodyPose.torso(4, 18, 2).hips(0, .4).stand(1, -5, 1.5, 4).head(-2, .7).aim(1, 0), Ease.SNAP)
            .hold(14)
            .to(20, SQUARE, Ease.SMOOTH);

    /** The watch held at the chest, head bowed to it; then flicked open out to the side, the head turning after it. */
    private static final Beats RECALL = Beats
            .from(SQUARE)
            .to(LIFTED, BodyPose.torso(10, -8, 0).stand(1.5, -3.5, 1.5, 3).head(16, .1), Ease.SMOOTH)
            .hold(OPENING)
            .to(OPENED, BodyPose.torso(-2, 22, 4).stand(1.5, -3.5, 1.5, 3.5).head(-4, .8), Ease.SNAP)
            .hold(14)
            .to(20, SQUARE, Ease.SMOOTH);

    // The blade.

    /** Wound round to the far hip, then the blade drawn across and the body turned through it, stopped dead. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(10, -28, -6).hips(-.2, -.3).stand(1.5, -5, 1.5, 4).head(4, .5))
            .to(DRAWN, BodyPose.torso(8, 30, 6).hips(.2, .6).stand(1, -6, 1.5, 5).head(-2, .4).aim(1, 0), Ease.SNAP)
            .hold(8)
            .to(12, SQUARE, Ease.SMOOTH);

    // Holding time itself: drawn in tight and clenched, then locked.

    /** Drawn in, fists clenched, chin down and eyes shut, shaking with it; then locked dead still while the world stops. */
    private static final Beats STILL = Beats
            .from(SQUARE)
            .to(CLENCHED, BodyPose.torso(16, 0, 0).hips(0, -.3).stand(2.5, -3.5, 2.5, 3).head(20, 0), Ease.SMOOTH)
            .to(LOCKED, BodyPose.torso(8, 0, 0).hips(0, -.2).stand(2.5, -3.5, 2.5, 3).head(6, 0), Ease.SNAP);

    /** Both hands up framing a point like a photograph, the head tilted behind them, sighting. */
    private static final Beats FRAME = Beats
            .from(SQUARE)
            .to(FRAMED, BodyPose.torso(4, 6, 6).stand(1.5, -4.5, 1.5, 3.5).head(-2, .8).aim(1, 1), Ease.SMOOTH);

    /**
     * The hand pressed flat to the chest, the body folding over it and the chin down, straining; then torn open
     * sideways away from the main hand (the other self leaves on that side) and held, the head turned to watch it.
     */
    private static final Beats SPLIT = Beats
            .from(SQUARE)
            .to(PRESSED_IN, BodyPose.torso(12, -8, 0).hips(0, -.3).stand(2, -3.5, 2, 3).head(14, 0), Ease.SMOOTH)
            .hold(SHUDDERED)
            .to(TORN, BodyPose.torso(-4, 26, -8).hips(-.6, 0).stand(2.5, -4, 1.5, 4).head(-4, 1), Ease.SNAP)
            .hold(TORN_HELD)
            .to(SPLIT_DONE, SQUARE, Ease.SMOOTH);

    // Holding the moment: the way back's hold, on one knee by the breach.

    /**
     * On one knee: the back knee down (players have no knees, so a long stance with the hips dropped to it), upright over
     * it with the weight between the feet, the head up on what is held.
     */
    private static final BodyPose ON_KNEE = BodyPose.torso(22, 4, 0).hips(0, -.5).stand(2, -9.5, 2, 8).head(2, .4);

    /** Peter's hold breaks onto them: sagging under it, then dropped onto the knee and folded past it, then settled. */
    private static final Beats KNEEL = Beats
            .from(BodyPose.torso(10, 0, 0).hips(0, -.2).stand(1.5, -4.5, 1.5, 4).head(14, .2))
            .to(DROPPED, BodyPose.torso(32, 4, 2).hips(0, -.6).stand(2, -9.5, 2, 8).head(18, .2), Ease.SNAP)
            .to(KNELT, ON_KNEE, Ease.SMOOTH);

    /** The grip slips: pitched forward and down onto the free hand, head dropped; up again, then back onto the knee. */
    private static final Beats SLIP = Beats
            .from(ON_KNEE)
            .to(SLIPPED, BodyPose.torso(42, 6, 6).hips(0, -.2).stand(2, -9.5, 2, 8).head(20, .1), Ease.SNAP)
            .to(CAUGHT, BodyPose.torso(36, 4, 4).hips(0, -.3).stand(2, -9.5, 2, 8).head(0, .3), Ease.SMOOTH)
            .to(SLIP_DONE, ON_KNEE, Ease.SMOOTH);

    /** Up over him with everything behind it; falling; stopped as if it had hit something; and shrunk back from it. */
    private static final Beats EXECUTE = Beats
            .from(SQUARE)
            .to(BLOW_STEP, BodyPose.torso(10, 8, 0).hips(0, .4).stand(1.5, -6, 1.5, 4).head(12, .3), Ease.SMOOTH)
            .to(BLOW_RAISED, BodyPose.torso(-14, -22, -6).hips(0, -.4).stand(1.5, -5, 1.5, 5).head(24, .1), Ease.SMOOTH)
            .to(BLOW_FALLS, BodyPose.torso(-18, -27, -7).hips(0, -.6).stand(1.5, -5, 1.5, 5).head(28, .1), Ease.SMOOTH)
            .to(BLOW_STOPPED, BodyPose.torso(9, 12, 2).hips(0, .7).stand(1, -6.5, 1.5, 5).head(4, .5), Ease.DRIVE)
            .to(BLOW_SHRINKS, BodyPose.torso(-9, 2, -2).hips(0, -.9).stand(2, -6.5, 2, 3).head(-2, .4), Ease.SNAP)
            .to(BLOW_LOWERED, BodyPose.torso(0, 0, 0).hips(0, -.4).stand(1.5, -4.5, 1.5, 3).head(2, .2), Ease.SMOOTH)
            .to(BLOW_DONE, SQUARE, Ease.SMOOTH);

    private TimeMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case TIME_HALT -> HALT.at(age);
            case TIME_PLANT -> PLANT.at(age);
            case TIME_THROW -> THROW.at(age);
            case TIME_CRUSH -> CRUSH.at(age);
            case TIME_BLINK -> BLINK.at(age);
            case TIME_SNAP -> SNAP.at(age);
            // The shoulders turn slowly against the wrist as it winds the crown.
            case TIME_WIND -> WIND.at(age).sway(0, Beats.wave(age, 9, 3) * Beats.settled(age, LIFTED), 0, 0, 0);
            case TIME_TURN -> TURN.at(age).sway(0, Beats.wave(age, 9, 3) * Beats.settled(age, LIFTED)
                    * (1 - Beats.between(age, FLICKING, FLICKED)), 0, 0, 0);
            case TIME_RECALL -> RECALL.at(age);
            case TIME_DRAW -> DRAW.at(age);
            case TIME_STILL -> {
                // Shaking with the strain until it locks; then nothing moves at all.
                double shake = 1.2 * Beats.between(age, 0, CLENCHED) * (1 - Beats.between(age, CLENCHED, LOCKED));
                yield STILL.at(age).sway(Beats.wave(age, 1.7F, shake), 0, Beats.wave(age, 2.3F, shake * .6), 0, 0);
            }
            case TIME_FRAME -> FRAME.at(age);
            case TIME_SPLIT -> {
                // Shuddering while the hand presses in (two bodies in one), stopped dead the moment it tears.
                double shake = 1.6 * Beats.between(age, 0, PRESSED_IN) * (1 - Beats.between(age, SHUDDERED, TORN));
                yield SPLIT.at(age).sway(Beats.wave(age, 1.3F, shake), Beats.wave(age, 1.9F, shake * .8), Beats.wave(age, 2.1F, shake * .5), 0, 0);
            }
            case TIME_KNEEL -> KNEEL.at(age);
            // Held dead still: the world is stopped, and so is the one holding it.
            case TIME_KNELT -> ON_KNEE;
            case TIME_SLIP -> {
                // Shaking from the jolt until it is caught; still again on the knee.
                double shake = 1.6 * Beats.between(age, 0, SLIPPED) * (1 - Beats.between(age, SLIPPED, CAUGHT));
                yield SLIP.at(age).sway(Beats.wave(age, 1.3F, shake), Beats.wave(age, 1.9F, shake * .7), Beats.wave(age, 2.1F, shake * .5), 0, 0);
            }
            case TIME_EXECUTE -> {
                // Shaking with it held up there; and again, less, for a while after it stops.
                double shake = 1.1 * Beats.between(age, BLOW_STEP, BLOW_RAISED) * (1 - Beats.between(age, BLOW_FALLS, BLOW_STOPPED))
                        + .8 * Beats.between(age, BLOW_STOPPED, BLOW_SHRINKS) * (1 - Beats.between(age, BLOW_SHRINKS, BLOW_LOWERED));
                yield EXECUTE.at(age).sway(Beats.wave(age, 2.1F, shake), Beats.wave(age, 2.9F, shake * .7), 0, 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
