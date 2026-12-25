package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How somebody moves who has all the time in the world. No wind-up and no follow-through: one exact movement, stopped dead,
 * and then nothing at all while the world does the moving. Between them they stand very straight, one thumb on the back of the
 * other wrist, as if they were wearing a watch ({@link #STRAIGHT}). Four families:
 *
 * <p><b>The take</b> ({@code TAKE}, {@code PALM}, {@code LOW}, {@code GIVE}, {@code THOUGHT}, {@code HALT}, {@code GRIP},
 * {@code THROW}, {@code COUNTER}): a half step with the foot under the hand, side-on, the arm straight out and the other behind the
 * back. It stops the moment it touches; there is no push in it. <b>The turn</b> ({@code WIND}, {@code TURN}, {@code RECALL},
 * {@code PLANT}, {@code SNAP}, {@code FEED}, {@code SWAP}): head bowed over the hands, one winding something small above the
 * other. <b>The hold</b> ({@code STILL}, {@code FAINT}, {@code THIRTEENTH}, {@code CRUSH}, {@code FRAME}, {@code SPLIT}): both
 * fists drawn in, shaking, and then dead still. <b>The blade</b> ({@code DRAW}, {@code ROUND_CUT}, {@code FACE_OFF}; the four cuts
 * themselves are {@code sword/KatanaMotion}'s): the hips, then the arm, then the edge. Taken off their feet ({@code HANG},
 * {@code RIDE}, {@code BACKFALL}, {@code BACKPEDAL}, {@code BLINK}, {@code SLIPPED}) they go as time takes them.
 *
 * <p>The way back's hold ({@code KNEEL}, {@code KNELT}, {@code SLIP}) and the last blow over Sylar ({@code EXECUTE}) are the
 * story's. The beats below are the server's and the drawing's too. Arms: {@code client/TimePoses}.
 */
public final class TimeMotion {
    /** A move made on the key press is there by here, and stops. */
    public static final float ARRIVED = 1.4F;
    /** The fingers up beside the head by here, and snapped by here (the server's tick for what it does). */
    public static final float RAISED = 1.8F, SNAPPED = 3;
    /** Down for an ankle by here (the server's tick). */
    public static final float SWEPT = 3;
    /** The arm and the straight back held until here after a take, then home by here. */
    public static final float HELD = 7, HOME = 11;
    /** Plant: raised until here, then pressed down at the ground by here. */
    public static final float PRESSING = 2, PRESSED = 5;
    /** Recall: the watch held at the chest until here, then flicked open out to the side by here. */
    public static final float OPENING = 6, OPENED = 8;
    /** Wind and turn: the hands come to the crown by here. */
    public static final float LIFTED = 3;
    /** Turn: twisted at the chest until here, then pointed out at the target by here. */
    public static final float FLICKING = 4, FLICKED = 6;
    /** Frame: both hands raised before the face by here. */
    public static final float FRAMED = 3;
    /** Crush: the hand reaches out by here, then the fingers close on the point between these. */
    public static final float REACHED = 3, CLOSING_IN = 6, CRUSHED = 8;
    /** Still: drawn in, clenched and shaking until here, then locked dead still. */
    public static final float CLENCHED = 5, LOCKED = 7;
    /** The Thirteenth Hour: clenched until here, then let go of everything, standing in an hour nobody else has. */
    public static final float STRUCK = 6, OPENED_OUT = 8;
    /** Trade Places: two hands with a place in each, crossed over by here and let go by here. */
    public static final float CROSSED = 1.6F, UNCROSSED = 8;
    /** Under Only the Fall: carried up by the small of the back until here, then stood on their feet. */
    public static final float CARRIED = 11;
    /** The road, backwards: how long one stride takes. */
    public static final float STRIDE = 5;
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

    // ---- The silhouettes

    /** Very straight, the feet together. Nothing moves until the next one. */
    private static final BodyPose STRAIGHT = BodyPose.torso(-3, 0, 0).stand(.4, -1.2, .4, 1.2).head(1, 0);
    /** The take: side-on behind a straight arm, a half step onto the foot under it, the back as straight as it was. */
    private static final BodyPose TOUCHING = BodyPose.torso(2, 46, 0).hips(0, 1.6).stand(.2, 5.2, 1.4, -4.8).head(-2, .1).aim(1, 0);
    /** Watching the hands: the back still straight and the head right down over them. */
    private static final BodyPose BOWED = BodyPose.torso(5, -10, 0).stand(.6, -1.6, .6, 1.6).head(26, .3);
    /** Drawn in: folded over both fists, the heels apart. */
    private static final BodyPose CLOSED = BodyPose.torso(20, 0, 0).hips(0, -.4).stand(2.4, -3.2, 2.4, 3).head(22, 0);
    /** Locked: still over the fists, the eyes up on what has stopped. */
    private static final BodyPose LOCKED_IN = BodyPose.torso(8, 0, 0).hips(0, -.2).stand(2.4, -3.2, 2.4, 3).head(-6, 0);
    /** Down and long, one hand at the height of an ankle, looking up along it. */
    private static final BodyPose LONG = BodyPose.torso(50, 40, 10).hips(0, .6).stand(1.2, 8.6, 2.6, -8.4).head(-32, .1).aim(1, 0);
    /** Edge-on: as thin as somebody can stand. */
    private static final BodyPose THIN = BodyPose.torso(-6, -74, 0).stand(.2, -2.4, .2, 2.4).head(0, 0);

    // ---- The take

    /** There, and stopped: no push, no give. Then stood up straight again, as if nothing had been done. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(-2, 8, 0).stand(.4, -1, .4, 1).head(0, 0))
            .to(ARRIVED, TOUCHING, Ease.SNAP)
            .hold(HELD)
            .to(HOME, STRAIGHT, Ease.SMOOTH);
    /** Stop: the same arm with the whole weight behind it, low and long, the back foot dug in. */
    private static final Beats HALT = Beats
            .from(BodyPose.torso(-8, -14, 0).hips(0, -1).stand(1, -2.6, 1, 2.6).head(2, .1))
            .to(ARRIVED, BodyPose.torso(16, 40, 0).hips(0, 2.2).stand(1.2, 7.6, 2.8, -7.4).head(-12, .1).aim(1, 0), Ease.SNAP)
            .hold(HELD)
            .to(HOME, STRAIGHT, Ease.SMOOTH);
    /** A coin across a room: underhand, up off the back foot, and the body left leaning after it. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(14, -38, -6).hips(-.4, -1).stand(1.4, -4.6, 1, 4.2).head(-2, .1))
            .to(SWEPT, BodyPose.torso(-9, 30, 5).hips(.3, 1.6).stand(.4, 5, 2.6, -5.4).head(6, .2).aim(1, 0), Ease.SNAP)
            .hold(HELD)
            .to(HOME, STRAIGHT, Ease.SMOOTH);
    private static final Beats LOW = Beats
            .from(BodyPose.torso(14, -10, 0).stand(1, -2.5, 1, 3).head(-8, .1))
            .to(SWEPT, LONG, Ease.SNAP)
            .hold(8)
            .to(13, STRAIGHT, Ease.SMOOTH);
    /** A hand put on somebody, not at them: slower, and the head goes with it. */
    private static final Beats GIVE = Beats
            .from(STRAIGHT)
            .to(4, BodyPose.torso(9, 30, 4).hips(0, 1.2).stand(.4, 4.2, 1.2, -3.8).head(4, .3).aim(1, 0), Ease.SMOOTH)
            .hold(9)
            .to(14, STRAIGHT, Ease.SMOOTH);
    /** The blow that is still in the air, taken by the wrist and led round: the hips go right across under it. */
    private static final Beats COUNTER = Beats
            .from(BodyPose.torso(2, -44, -6).hips(-.6, -.4).stand(1, -3.6, 1, 3.4).head(0, 0))
            .to(ARRIVED, BodyPose.torso(8, 52, 6).hips(.6, 1.2).stand(.4, 5, 1.6, -4.6).head(-2, .1).aim(1, 0), Ease.SNAP)
            .hold(7)
            .to(12, STRAIGHT, Ease.SMOOTH);
    /** Leaning back off a palm that is holding somebody where they are. */
    private static final BodyPose LEANING = BodyPose.torso(-10, 34, -3).hips(0, -1.4).stand(.6, 5.6, 1.6, -4.6).head(8, .1).aim(1, 0);
    private static final Beats GRIP = Beats.from(TOUCHING).to(8, LEANING, Ease.SMOOTH);

    // ---- The turn

    private static final Beats SNAP = Beats
            .from(BodyPose.torso(0, -6, 0).stand(.4, -1.2, .4, 1.2).head(8, .2))
            .to(RAISED, BodyPose.torso(-2, -16, -4).stand(.5, -1.6, .5, 1.6).head(10, .5), Ease.SMOOTH)
            .to(SNAPPED, BodyPose.torso(-8, 6, 1).stand(.5, -1.6, .5, 1.6).head(-10, .5), Ease.SNAP)
            .hold(10)
            .to(14, STRAIGHT, Ease.SMOOTH);
    private static final Beats WIND = Beats.from(STRAIGHT).to(LIFTED, BOWED, Ease.SMOOTH);
    private static final Beats TURN = Beats
            .from(STRAIGHT)
            .to(LIFTED, BOWED, Ease.SMOOTH)
            .hold(FLICKING)
            .to(FLICKED, TOUCHING, Ease.SNAP)
            .hold(11)
            .to(15, STRAIGHT, Ease.SMOOTH);
    /** The lid of a watch sprung open, and the head round to what it says. */
    private static final Beats RECALL = Beats
            .from(STRAIGHT)
            .to(LIFTED, BOWED, Ease.SMOOTH)
            .hold(OPENING)
            .to(OPENED, BodyPose.torso(-5, 30, 3).stand(.8, -2, .8, 2).head(-4, .9), Ease.SNAP)
            .hold(12)
            .to(16, STRAIGHT, Ease.SMOOTH);
    /** Something small set down on the ground, and pressed until it holds. */
    private static final Beats PLANT = Beats
            .from(BodyPose.torso(8, 6, 0).stand(.8, -2, .8, 2).head(18, .2))
            .hold(PRESSING)
            .to(PRESSED, BodyPose.torso(56, 24, 6).hips(0, .4).stand(1.4, -7.6, 2.4, 7.4).head(-4, .2), Ease.SNAP)
            .hold(11)
            .to(16, STRAIGHT, Ease.SMOOTH);
    /** Two cups and one ball: a quarter turn of the shoulders, and what was there is here. */
    private static final Beats SWAP = Beats
            .from(BodyPose.torso(4, -26, 0).stand(1.6, -2.4, 1.6, 2.4).head(4, .1))
            .to(CROSSED, BodyPose.torso(4, 26, 0).stand(1.6, -2.4, 1.6, 2.4).head(-2, .1), Ease.SNAP)
            .hold(UNCROSSED)
            .to(13, STRAIGHT, Ease.SMOOTH);

    // ---- The hold

    private static final Beats STILL = Beats.from(STRAIGHT).to(CLENCHED, CLOSED, Ease.SMOOTH).to(LOCKED, LOCKED_IN, Ease.SNAP);
    /** Gone ahead and not gone yet: drawn in, with the head up on where they already are. */
    private static final Beats FAINT = Beats.from(STRAIGHT).to(4, BodyPose.torso(12, 0, 0).hips(0, .4).stand(1.4, -4.4, 1.4, 4).head(-8, 0), Ease.SMOOTH);
    /** The hour that isn't on any clock: both fists shaking with it, then everything let go of, and the chin up. */
    private static final Beats THIRTEENTH = Beats
            .from(STRAIGHT)
            .to(STRUCK - 1, CLOSED, Ease.SMOOTH)
            .hold(STRUCK)
            .to(OPENED_OUT, BodyPose.torso(-15, 0, 0).hips(0, .8).stand(2.2, -3, 2.2, 2.8).head(-20, 0), Ease.SNAP)
            .hold(18)
            .to(24, STRAIGHT, Ease.SMOOTH);
    private static final Beats FRAME = Beats
            .from(STRAIGHT)
            .to(FRAMED, BodyPose.torso(-4, 10, 4).stand(1, -4, 1, 3.6).head(2, .6).aim(1, 1), Ease.SNAP);
    /** A point a long way off reached for, and shut in the fist: the whole body closes round it. */
    private static final Beats CRUSH = Beats
            .from(STRAIGHT)
            .to(REACHED, BodyPose.torso(2, 40, 0).hips(0, 1.4).stand(.4, 5, 1.4, -4.6).head(-2, .1).aim(1, 0), Ease.SMOOTH)
            .hold(CLOSING_IN)
            .to(CRUSHED, BodyPose.torso(16, 16, 4).hips(0, -.8).stand(1, 5, 1.8, -4.6).head(-8, .1).aim(1, 0), Ease.SNAP)
            .hold(14)
            .to(20, STRAIGHT, Ease.SMOOTH);
    /** Folded over a hand flat on the breastbone, two people in one coat; then stepped apart, and turned to look. */
    private static final Beats SPLIT = Beats
            .from(STRAIGHT)
            .to(PRESSED_IN, BodyPose.torso(16, -10, 0).hips(0, -.4).stand(1.6, -3, 1.6, 2.6).head(20, 0), Ease.SMOOTH)
            .hold(SHUDDERED)
            .to(TORN, BodyPose.torso(-6, 34, -10).hips(-1.2, 0).stand(3.2, -2.4, .8, 3).head(-4, 1), Ease.SNAP)
            .hold(TORN_HELD)
            .to(SPLIT_DONE, STRAIGHT, Ease.SMOOTH);

    // ---- The blade

    /** One cut where a fold went: the hips, then the arm behind them. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(12, -46, -8).hips(-.8, -.6).stand(1.4, -5.4, 1.6, 4.6).head(0, .1))
            .to(ARRIVED + .8F, BodyPose.torso(10, 54, 8).hips(.6, 1.2).stand(.6, 5.4, 2, -5.4).head(-2, .1), Ease.SNAP)
            .hold(5)
            .to(9, STRAIGHT, Ease.SMOOTH);
    /** Round Cut: wound to the far hip and all the way through to the other, low, the feet staying where they were. */
    private static final Beats ROUND_CUT = Beats
            .from(BodyPose.torso(16, -64, -8).hips(-1, 0).stand(3.4, -4.6, 3.4, 4.6).head(0, .3))
            .to(3, BodyPose.torso(14, 72, 8).hips(1, .4).stand(3.4, -4.6, 3.4, 4.6).head(0, .3), Ease.SNAP)
            .hold(9)
            .to(16, STRAIGHT, Ease.SMOOTH);
    /** Ten Paces: side-on and low, the far shoulder at them, a hand by a grip it hasn't touched. */
    private static final Beats FACE_OFF = Beats
            .from(STRAIGHT)
            .to(8, BodyPose.torso(6, -40, -3).hips(-.4, -.6).stand(2.6, -5.4, 1.8, 5).head(2, .05), Ease.SMOOTH);

    // ---- Off their feet

    /** Edge-on, and then not there; what stops at the other end is standing up straight. */
    private static final Beats SLIPPED_BY = Beats.from(THIN).hold(2).to(7, STRAIGHT, Ease.SMOOTH);
    private static final Beats BLINK = Beats
            .from(BodyPose.torso(10, 26, 0).hips(0, .8).stand(.4, 3.6, .8, -3.2).head(4, .1))
            .to(ARRIVED + 1, STRAIGHT, Ease.SNAP);
    /** Lying on the air as if it were water, one knee's worth lower than they meant to be. */
    private static final BodyPose AFLOAT = BodyPose.torso(16, 0, 0).head(-10, 0);
    /** Lifted back up a fall by the small of the back, everything else trailing; then set on their feet. */
    private static final Beats BACKFALL = Beats
            .from(BodyPose.torso(38, 0, 0).head(20, 0))
            .hold(CARRIED - 2)
            .to(CARRIED + 2, STRAIGHT, Ease.SMOOTH);
    /** Running the wrong way up a road, leaning back into it. */
    private static final BodyPose BACKWARDS = BodyPose.torso(-13, 0, 0).head(8, 0);
    /** Hanging off one hand from something that is about to go. */
    private static final BodyPose HANGING = BodyPose.torso(6, 22, -9).head(-16, .2);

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
            .from(STRAIGHT)
            .to(BLOW_STEP, BodyPose.torso(10, 8, 0).hips(0, .4).stand(1.5, -6, 1.5, 4).head(12, .3), Ease.SMOOTH)
            .to(BLOW_RAISED, BodyPose.torso(-14, -22, -6).hips(0, -.4).stand(1.5, -5, 1.5, 5).head(24, .1), Ease.SMOOTH)
            .to(BLOW_FALLS, BodyPose.torso(-18, -27, -7).hips(0, -.6).stand(1.5, -5, 1.5, 5).head(28, .1), Ease.SMOOTH)
            .to(BLOW_STOPPED, BodyPose.torso(9, 12, 2).hips(0, .7).stand(1, -6.5, 1.5, 5).head(4, .5), Ease.DRIVE)
            .to(BLOW_SHRINKS, BodyPose.torso(-9, 2, -2).hips(0, -.9).stand(2, -6.5, 2, 3).head(-2, .4), Ease.SNAP)
            .to(BLOW_LOWERED, BodyPose.torso(0, 0, 0).hips(0, -.4).stand(1.5, -4.5, 1.5, 3).head(2, .2), Ease.SMOOTH)
            .to(BLOW_DONE, STRAIGHT, Ease.SMOOTH);

    private TimeMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case TIME_HALT -> HALT.at(age);
            case TIME_THROW -> THROW.at(age);
            case TIME_TAKE, TIME_THOUGHT, TIME_REACH -> pose == ArmPose.TIME_REACH ? TAKE.at(Math.min(age, HELD)) : TAKE.at(age);
            // The other hand's.
            case TIME_PALM -> TAKE.at(age).mirrored();
            case TIME_LOW -> LOW.at(age);
            case TIME_GIVE -> GIVE.at(age);
            case TIME_COUNTER -> COUNTER.at(age);
            // Somebody is leaning on the other side of it.
            case TIME_GRIP -> GRIP.at(age).sway(Beats.wave(age, 17, .9) * Beats.settled(age, 8), 0, Beats.wave(age, 23, .7) * Beats.settled(age, 8), 0, 0);
            case TIME_SNAP -> SNAP.at(age);
            // One tooth of the wheel at a time: the shoulders go with the wrist and stop with it.
            case TIME_WIND, TIME_FEED -> WIND.at(age).sway(0, 2.4 * tooth(age) * Beats.settled(age, LIFTED), 0, 0, 0);
            case TIME_TURN -> TURN.at(age);
            case TIME_RECALL -> RECALL.at(age);
            case TIME_PLANT -> PLANT.at(age);
            case TIME_SWAP -> SWAP.at(age);
            case TIME_STILL -> {
                // Shaking with it until it stops; then nothing moves at all.
                double shake = 1.5 * Beats.between(age, 0, CLENCHED) * (1 - Beats.between(age, CLENCHED, LOCKED));
                yield STILL.at(age).sway(Beats.wave(age, 1.7F, shake), 0, Beats.wave(age, 2.3F, shake * .6), 0, 0);
            }
            case TIME_FAINT -> FAINT.at(age).sway(0, 0, Beats.wave(age, 2.1F, .35) * Beats.settled(age, 4), 0, 0);
            case TIME_THIRTEENTH -> {
                double shake = 1.8 * Beats.between(age, 0, STRUCK) * (1 - Beats.between(age, STRUCK, OPENED_OUT));
                yield THIRTEENTH.at(age).sway(Beats.wave(age, 1.5F, shake), 0, Beats.wave(age, 2.3F, shake * .6), 0, 0);
            }
            case TIME_FRAME -> FRAME.at(age);
            case TIME_CRUSH -> CRUSH.at(age);
            case TIME_SPLIT -> {
                // Shuddering while the hand presses in (two bodies in one), stopped dead the moment they part.
                double shake = 1.6 * Beats.between(age, 0, PRESSED_IN) * (1 - Beats.between(age, SHUDDERED, TORN));
                yield SPLIT.at(age).sway(Beats.wave(age, 1.3F, shake), Beats.wave(age, 1.9F, shake * .8), Beats.wave(age, 2.1F, shake * .5), 0, 0);
            }
            case TIME_DRAW -> DRAW.at(age);
            case TIME_ROUND_CUT -> ROUND_CUT.at(age);
            case TIME_FACE_OFF -> FACE_OFF.at(age);
            case TIME_SLIPPED -> SLIPPED_BY.at(age);
            case TIME_BLINK -> BLINK.at(age);
            case TIME_HANG -> AFLOAT.sway(Beats.wave(age, 46, 3), Beats.wave(age, 61, 4), Beats.wave(age, 53, 3), 0, 0);
            case TIME_BACKFALL -> BACKFALL.at(age);
            case TIME_BACKPEDAL -> BACKWARDS.sway(0, Beats.wave(age, STRIDE * 2, 12), 0, 0, 0);
            case TIME_RIDE -> HANGING.sway(Beats.wave(age, 31, 3), Beats.wave(age, 43, 6), Beats.wave(age, 37, 3), 0, 0);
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

    /** A wheel turned by its teeth: quickly on to the next, and a stop, four ticks to each. Runs from -1 to 1 and back. */
    public static float tooth(float age) {
        float at = age / 4, n = (float) Math.floor(at), on = Beats.move(at - n, 0, .45F, Ease.SNAP);
        return ((int) n % 2 == 0 ? on : 1 - on) * 2 - 1;
    }
}
