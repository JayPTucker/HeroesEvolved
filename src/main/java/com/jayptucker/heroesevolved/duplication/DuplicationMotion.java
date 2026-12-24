package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;

/**
 * How Duplication's body moves: somebody who is always working with somebody else, and knows exactly where they are. Four
 * families. <b>The step out</b>: the shoulder goes first, then the hip, and the one who leaves and the one who stays push
 * off each other. <b>The blow in step</b>: everybody winds up on the same count, a big one that can be read from behind, and
 * lands it together. <b>The hand-off</b>: cupped hands, a bent back, an offered shoulder; somebody is always somebody
 * else's step. <b>The fold</b>: turned side-on, arms in, chin down, flat as a page before it is home. The same pose is
 * played by the player and by every one of them, so nothing here may look as if it had only one side. Arms:
 * {@code client/DuplicationPoses}.
 */
public final class DuplicationMotion {
    /** The awakening's charge: caught between two ways out until here, and then they have taken both. */
    public static final int AWAKENED = 30;
    /** Of the awakening after that: the step apart, the look, the two hands, and one again (DuplicationWakes keeps the same). */
    public static final int APART = 8, LOOK = 15, HANDS = 28, JOINS = 40;
    /** A blow of Tag is there by here, and has let go by here. */
    public static final float THERE = 1.4F, STAYS = 5, EASED = 9;
    /** All Together: the count they all wind up on is over here. */
    public static final float WOUND = STRIKE - 3;
    /** The lift is over their heads by here. */
    public static final float UP = 8;
    /** Pile On: down in the crouch by here, and landed on it by here. */
    public static final float COILED = PILE_FROM - 1, LANDED = PILE_FROM + PILE_JUMP;

    private DuplicationMotion() {}

    // ---- The step out

    /** The shoulder leads, the hip after it, and both hands push off whoever that was; then easy on the other foot. */
    private static final Beats STEP_OUT = Beats
            .from(BodyPose.torso(3, -12, -5).hips(-.7, 0).stand(.6, -1.5, 1.2, 1.5).head(2, .2))
            .to(3, BodyPose.torso(7, 32, 15).hips(1.5, .4).stand(2.6, 1.5, 1.4, -1).head(2, .7), Ease.SNAP)
            .to(6, BodyPose.torso(-4, -20, -9).hips(-1.5, -.2).stand(1.2, 0, 2.6, -1.5).head(-2, -.6), Ease.DRIVE)
            .to(10, BodyPose.torso(0, -5, -4).hips(-.9, 0).stand(.8, -.5, 1.4, .5).head(-2, .1), Ease.SMOOTH)
            .to(15, BodyPose.torso(0, 0, 0).stand(.3, 0, .3, 0), Ease.SMOOTH);

    /** That one, there. The weight goes back and one arm goes out. */
    private static final Beats POINT = Beats
            .from(BodyPose.torso(4, -10, -2).stand(.6, -2, .6, 2).aim(1, 0))
            .to(5, BodyPose.torso(-3, 27, 3).hips(-.2, -.5).stand(1.2, -4.5, 1.4, 4).head(0, 0).aim(1, 0), Ease.SNAP);

    /** A hand flat between their shoulders, and off with you. */
    private static final Beats SEND = Beats
            .from(BodyPose.torso(-4, -26, -4).hips(-.2, -.9).stand(1, -4, 1.2, 3.6).head(0, .1))
            .to(3, BodyPose.torso(15, 26, 5).hips(.3, 1.9).stand(1, -6.5, 1.2, 5.5).head(-6, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(9, 19, 3).hips(.2, 1.1).stand(1, -6.5, 1.2, 5.5).head(-4, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(0, 4, 0).stand(.6, -2, .6, 2), Ease.SMOOTH);

    /** Stay. A palm pressed down on the air twice, as one would to a dog, and backing off already. */
    private static final Beats LEAVE = Beats
            .from(BodyPose.torso(12, 14, 3).hips(0, .6).stand(1, -4, 1, 4).head(14, .2))
            .to(4, BodyPose.torso(30, 22, 5).hips(0, .2).stand(1.6, -6.5, 1.6, 6).head(8, .1), Ease.SNAP)
            .to(7, BodyPose.torso(23, 18, 4).hips(0, 0).stand(1.6, -6.5, 1.6, 6).head(8, .1), Ease.SMOOTH)
            .to(10, BodyPose.torso(31, 22, 5).hips(0, .2).stand(1.6, -6.5, 1.6, 6).head(8, .1), Ease.SNAP)
            .to(16, BodyPose.torso(-2, 6, 0).hips(0, -.8).stand(1, -3.5, 1, 3).head(6, .1), Ease.SMOOTH);

    /** They stop, the other doesn't: hauled round by the wrist, and the hand comes open. */
    private static final Beats LET_GO = Beats
            .from(BodyPose.torso(15, 38, 13).hips(.9, 1.2).stand(1.6, 5, 1.8, -5).head(-6, .2))
            .to(3, BodyPose.torso(10, 48, 17).hips(1.4, 1).stand(2.2, 5.5, 2.2, -5).head(-6, .3), Ease.SNAP)
            .to(8, BodyPose.torso(-10, 4, -5).hips(-.5, -1.7).stand(2.2, 4.5, 2.4, -4.5).head(2, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(0, 0, 0).stand(.8, 1.5, .8, -1.5), Ease.SMOOTH);

    /** Up off their own shoulders: both knees up, one foot down hard on what was there, arms thrown up after it. */
    private static final Beats STEP_UP = Beats
            .from(BodyPose.torso(26, 10, 0).head(10, .2))
            .to(3, BodyPose.torso(-11, -8, 0).head(-20, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(-3, -12, -3).head(-10, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(6, 0, 0).head(6, .1), Ease.SMOOTH);

    /** Underneath: they take the weight in the legs and give it all back. */
    private static final Beats UNDER = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -.4).stand(3, -4, 3, 4.5).head(-16, 0))
            .to(2.5F, BodyPose.torso(34, 0, 0).hips(0, -.8).stand(4.5, -5, 4.5, 5.5).head(-24, 0), Ease.SNAP)
            .to(5.5F, BodyPose.torso(-7, 0, 0).hips(0, .4).stand(2, -1.5, 2, 1.5).head(-22, 0), Ease.DRIVE)
            .to(14, BodyPose.torso(0, 0, 0).stand(.8, -1, .8, 1).head(-6, 0), Ease.SMOOTH);

    /** Somebody stands on them: wide, hollow-backed, both hands up round two ankles. */
    private static final Beats CARRY = Beats
            .from(BodyPose.torso(10, 0, 0).stand(2, -2, 2, 2.5).head(4, 0))
            .to(5, BodyPose.torso(-4, 0, 0).hips(0, -.3).stand(2.6, -2.6, 2.6, 3).head(6, 0), Ease.SMOOTH);

    /** And the one on top: arms a little out, everything in the ankles. */
    private static final Beats TALL = Beats
            .from(BodyPose.torso(8, 0, 6).stand(.2, -.4, .2, .4))
            .to(6, BodyPose.torso(2, 8, 0).stand(-.6, -.8, -.6, .8).head(4, .1), Ease.SMOOTH);

    /** Shoulder first and nothing going to stop it. */
    private static final Beats CHARGE = Beats
            .from(BodyPose.torso(18, 26, 6).head(-8, .1))
            .to(3, BodyPose.torso(36, 58, 14).head(-22, .2), Ease.SNAP);

    // ---- The blow in step

    /** One and two and: the wind-up is everybody's, high behind the shoulder. Then all of it, at once. */
    private static final Beats TOGETHER = Beats
            .from(BodyPose.torso(2, -10, -2).hips(0, -.2).stand(1, -3.5, 1.2, 3.5).head(0, .1))
            .to(WOUND, BodyPose.torso(-13, -46, -9).hips(-.6, -1.6).stand(1.6, -5.5, 1.6, 4.5).head(4, .05), Ease.SMOOTH)
            .to(STRIKE, BodyPose.torso(24, 47, 9).hips(.6, 2.6).stand(1.6, -8, 1.4, 7).head(-6, .05), Ease.DRIVE)
            .to(STRIKE + 3, BodyPose.torso(27, 52, 10).hips(.6, 2.8).stand(1.6, -8, 1.4, 7).head(-6, .05), Ease.SNAP)
            .to(STRIKE + 8, BodyPose.torso(3, 12, 2).stand(1, -4, 1, 3.5), Ease.SMOOTH);

    /** A late one: they have only just got there, and it lands off a run. */
    private static final Beats LATE = Beats
            .from(BodyPose.torso(-8, -40, -7).hips(-.4, -1).head(2, .05))
            .to(3, BodyPose.torso(26, 48, 10).hips(.6, 2.4).stand(1.6, -7.5, 1.4, 6.5).head(-6, .05), Ease.DRIVE)
            .hold(5)
            .to(10, BodyPose.torso(3, 10, 2).stand(1, -4, 1, 3.5), Ease.SMOOTH);

    /** Down, under it, and up with both arms as far as they go. Then it only gets heavier. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(38, 0, 0).hips(0, -.6).stand(3.4, -4.5, 3.4, 5).head(-14, 0))
            .to(UP, BodyPose.torso(-6, 0, 0).hips(0, .5).stand(2.4, -3.2, 2.4, 3.4).head(-24, 0), Ease.SMOOTH);

    /** Over their heads and away: the whole back goes with it. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-20, 0, 0).hips(0, -1.8).stand(2, -4.5, 2, 4.5).head(-10, 0))
            .to(3, BodyPose.torso(34, 0, 0).hips(0, 2.4).stand(1.8, -7.5, 1.8, 6.5).head(-14, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(38, 0, 0).hips(0, 2.6).stand(1.8, -7.5, 1.8, 6.5).head(-16, 0), Ease.SNAP)
            .to(14, BodyPose.torso(2, 0, 0).stand(1, -3, 1, 3), Ease.SMOOTH);

    /** Heave: a proper lift, from right down there, and they watch it go. */
    private static final Beats HEAVE = Beats
            .from(BodyPose.torso(50, 0, 0).hips(0, -.6).stand(4, -5.5, 4, 6).head(-20, 0))
            .to(2, BodyPose.torso(58, 0, 0).hips(0, -.8).stand(4.6, -6, 4.6, 6.5).head(-22, 0), Ease.SNAP)
            .to(5, BodyPose.torso(-16, 0, 0).hips(0, .8).lift(1.2).stand(2, -1.5, 2, 1.5).head(-34, 0), Ease.DRIVE)
            .to(9, BodyPose.torso(-12, 0, 0).hips(0, .2).stand(2.2, -2.4, 2.2, 2.4).head(-34, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(-3, 0, 0).stand(1.2, -2, 1.2, 2).head(-22, 0), Ease.SMOOTH);

    /** Thrown down on it: folded up small, then both heels. */
    private static final Beats HEELS = Beats
            .from(BodyPose.torso(-8, 0, 0).head(-6, 0))
            .to(4, BodyPose.torso(42, 6, 0).head(10, .2), Ease.SNAP)
            .to(8, BodyPose.torso(-22, 4, 0).head(22, 0), Ease.DRIVE);

    /** Shoulder to shoulder at a run: square on, low, an arm each side round the next one. */
    private static final Beats LINE = Beats
            .from(BodyPose.torso(16, 0, 0).head(-8, 0))
            .to(3, BodyPose.torso(29, 0, 0).head(-20, 0), Ease.SNAP);

    /** Everybody low: right down on the back leg, and the other one goes round. */
    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(26, -38, -6).hips(-.4, -.4).stand(2, -5, 3, 4.5).head(-6, .1))
            .to(4, BodyPose.torso(44, 34, 14).hips(.4, .4).stand(6.5, 5, 3.4, -4.5).head(-24, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(40, 52, 12).hips(.2, .4).stand(5, 6, 3.4, -4.5).head(-20, .1), Ease.SNAP)
            .to(14, BodyPose.torso(6, 10, 2).stand(1.6, 2.5, 1.6, -2.5), Ease.SMOOTH);

    /** They meet, with it in between: both arms wide, then shut, and the brow very nearly touching the other's. */
    private static final Beats MEET = Beats
            .from(BodyPose.torso(-6, 16, 0).hips(0, -1.2).stand(1.4, -4.5, 1.6, 4).head(0, .1))
            .to(4, BodyPose.torso(29, 6, 0).hips(0, 2.6).stand(1.4, -7.5, 1.6, 6.5).head(-2, 0), Ease.DRIVE)
            .to(8, BodyPose.torso(25, 4, 0).hips(0, 2.1).stand(1.4, -7.5, 1.6, 6.5).head(2, 0), Ease.SNAP)
            .to(14, BodyPose.torso(0, 0, 0).stand(.8, -2.5, .8, 2.5), Ease.SMOOTH);

    // ---- Which one they are in

    /** Nothing has moved. There is only somebody new behind the eyes: a breath, and a look down at the hands. */
    private static final Beats CHANGE = Beats
            .from(BodyPose.torso(9, 0, 0).hips(0, -.3).stand(1, -.6, 1, .6).head(16, .1))
            .to(3, BodyPose.torso(-7, 0, 0).hips(0, .2).stand(.6, -.4, .6, .4).head(-8, 0), Ease.SNAP)
            .to(10, BodyPose.torso(0, 0, 0).stand(.3, 0, .3, 0), Ease.SMOOTH);

    /** Looking out of somebody else: this one has gone still, a hand at the temple, the chin down. */
    private static final Beats LOOKING = Beats
            .from(BodyPose.torso(2, 0, 0).stand(.6, -1.5, .6, 1.5))
            .to(6, BodyPose.torso(8, 13, 4).hips(.5, 0).stand(.8, -2, 1.2, 2.4).head(20, .3), Ease.SMOOTH);

    /** Two ways at once: thrown off the shoulder the other one goes off by. */
    private static final Beats TWO_WAYS = Beats
            .from(BodyPose.torso(20, -34, -12).head(-8, .2))
            .to(4, BodyPose.torso(26, 24, 9).head(-14, .1), Ease.DRIVE)
            .to(16, BodyPose.torso(12, 0, 0).head(-6, .1), Ease.SMOOTH);

    /** Which one was it? Round on the heel as they pass, back to back, and square again. */
    private static final Beats SHUFFLE = Beats
            .from(BodyPose.torso(8, -36, -8).hips(-.8, 0).stand(1.6, 2, 1.6, -2).head(2, .2))
            .to(5, BodyPose.torso(14, 58, 13).hips(1.2, 0).stand(2, -3, 2.2, 3).head(4, .8), Ease.SNAP)
            .to(9, BodyPose.torso(8, -18, -6).hips(-.8, 0).stand(2, 2, 2, -2).head(2, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(0, 0, 0).stand(.6, 0, .6, 0), Ease.SMOOTH);

    // ---- The fold

    /** Arms open; and they come in, each a small knock in the chest; and then the arms are round only one. */
    private static final Beats HOME = Beats
            .from(BodyPose.torso(-4, 0, 0).hips(0, -.2).stand(1.2, -2, 1.2, 2).head(-6, 0))
            .to(3, BodyPose.torso(-12, 0, 0).hips(0, -.7).stand(1.6, -2.6, 1.6, 2.6).head(-8, 0), Ease.SNAP)
            .to(8, BodyPose.torso(17, 0, 0).hips(0, .2).stand(1.2, -2.4, 1.2, 2.4).head(20, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(0, 0, 0).stand(.3, 0, .3, 0), Ease.SMOOTH);

    /** Side-on, arms in, chin down: as thin as anybody can make themselves, and then thinner. */
    private static final Beats FOLDING = Beats
            .from(BodyPose.torso(2, 12, 0).stand(.2, -1, .2, 1))
            .to(5, BodyPose.torso(8, 62, 0).stand(-1.2, -.6, -1.2, .6).head(26, 1), Ease.SNAP);

    /** Waiting with its arms folded. There is nothing in it but what it will do. */
    private static final Beats FOLDED = Beats
            .from(BodyPose.torso(0, 10, 0).stand(.6, -1, 1, 1))
            .to(5, BodyPose.torso(-3, 14, 3).hips(.6, 0).stand(1.2, -1.6, 1.8, 1.6).head(6, .1), Ease.SMOOTH);

    /** Up a stair of backs, two at a time. */
    private static final Beats STAIR = Beats
            .from(BodyPose.torso(20, 18, 3).head(-12, .1))
            .to(3, BodyPose.torso(12, -16, -3).head(-14, .1), Ease.SNAP)
            .to(8, BodyPose.torso(8, 0, 0).head(-8, .1), Ease.SMOOTH);

    /** The back somebody goes over: hands on the knees, flat as a table, and up again. */
    private static final Beats BENT = Beats
            .from(BodyPose.torso(58, 0, 0).stand(1.6, -3.5, 1.6, 4).head(24, 0))
            .to(2, BodyPose.torso(74, 0, 0).stand(2.2, -4.5, 2.2, 5).head(30, 0), Ease.SNAP)
            .hold(6)
            .to(9, BodyPose.torso(66, 0, 0).stand(1.6, -3.5, 1.6, 4).head(20, 0), Ease.SMOOTH);

    /** A hand in the back, and another, and another: the hips go first and the head is last. */
    private static final Beats PUSHED = Beats
            .from(BodyPose.torso(-6, 0, 0).head(-10, 0))
            .to(3, BodyPose.torso(-18, 0, 0).head(-14, 0), Ease.SNAP)
            .to(9, BodyPose.torso(24, 0, 0).head(-14, 0), Ease.SMOOTH);

    /** And whose hands those were. */
    private static final Beats SHOVE = Beats
            .from(BodyPose.torso(-6, 0, 0).hips(0, -1).stand(1.2, -4, 1.2, 4).head(0, 0))
            .to(2.5F, BodyPose.torso(28, 0, 0).hips(0, 2.6).stand(1.2, -7.5, 1.2, 6.5).head(-10, 0), Ease.DRIVE)
            .to(8, BodyPose.torso(18, 0, 0).hips(0, 1.6).stand(1.2, -6, 1.2, 5).head(-6, 0), Ease.SMOOTH);

    // ---- Scatter, and what one is told

    /** Both hands brought together, and opened: what it will do, shown. */
    private static final Beats RING = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.2, -2.4, 1.2, 2.4).head(6, 0))
            .to(7, BodyPose.torso(16, 0, 0).hips(0, -.2).stand(1.8, -3, 1.8, 3).head(14, 0), Ease.SMOOTH);

    /** Walking at them, square on and in no hurry. */
    private static final Beats WALKING = Beats
            .from(BodyPose.torso(2, 0, 0))
            .to(6, BodyPose.torso(7, 0, 0).head(6, 0), Ease.SMOOTH);

    /** Flat out over it, arms and legs: whoever comes down comes down on this. */
    private static final Beats NET = Beats
            .from(BodyPose.torso(12, 0, 0).head(24, 0))
            .to(4, BodyPose.torso(42, 0, 0).head(10, 0), Ease.SNAP)
            .to(16, BodyPose.torso(20, 0, 0).head(16, 0), Ease.SMOOTH);

    /** Down on the ground, the legs out in front, quite still. */
    private static final Beats SAT = Beats
            .from(BodyPose.torso(14, 0, 0).head(10, 0))
            .to(5, BodyPose.torso(9, 0, 0).lift(-9.4).head(8, 0), Ease.SMOOTH);

    /** Asleep, sitting up as far as anybody knows: the head has gone. */
    private static final BodyPose ASLEEP = BodyPose.torso(16, 4, 7).lift(-9.4).head(34, .4);

    /** Told to mind something, and minding it: feet apart, one hand on it. */
    private static final Beats KEEPING = Beats
            .from(BodyPose.torso(4, 12, 2).stand(1, -3, 1.2, 3))
            .to(5, BodyPose.torso(8, 22, 4).hips(.3, .6).stand(1.8, -4, 2, 3.6).head(-2, .1), Ease.SMOOTH);

    // ---- Tag

    /** The jab. Nothing much, and already leaving. */
    private static final Beats JAB = Beats
            .from(BodyPose.torso(6, -24, -3).hips(-.2, .8).stand(.9, 4.5, .9, -4.5).head(0, .05))
            .to(THERE, BodyPose.torso(10, -36, -5).hips(-.3, 1.8).stand(.9, 5.5, .9, -5.5).head(-2, 0), Ease.SNAP)
            .hold(4)
            .to(EASED, BodyPose.torso(2, -4, 0).hips(0, -.3).stand(.8, 3, .8, -3).head(0, .1), Ease.SMOOTH);

    /** The hook, thrown while still coming out through somebody's shoulder, so all of it is hip. */
    private static final Beats HOOK = Beats
            .from(BodyPose.torso(4, -38, -8).hips(-.6, 0).stand(1.6, -4.5, 1.4, 4).head(2, .1))
            .to(THERE + .6F, BodyPose.torso(17, 56, 15).hips(1.1, 1.6).stand(2, -6, 1.4, 4.5).head(-4, .1), Ease.DRIVE)
            .to(STAYS, BodyPose.torso(18, 64, 14).hips(1, 1.4).stand(2, -6, 1.4, 4.5).head(-4, .15), Ease.SNAP)
            .to(12, BodyPose.torso(20, 30, 4).stand(1.4, -4, 1.4, 4).head(4, .1), Ease.SMOOTH);

    /** Tag: a hand back on the one behind, and down out of the way at once. */
    private static final Beats HAND_ON = Beats
            .from(BodyPose.torso(8, -34, -10).hips(-.8, .2).stand(1.4, 3.5, 1.6, -3.5).head(0, .3))
            .to(3, BodyPose.torso(24, -48, -18).hips(-1.6, -.4).stand(1.6, 4, 2.8, -4).head(-6, .4), Ease.SNAP)
            .to(7, BodyPose.torso(36, -20, -8).hips(-.6, -.6).stand(2, 4.5, 2.4, -4.5).head(-16, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(16, 0, 0).stand(1.2, 3, 1.2, -3).head(-8, .1), Ease.SMOOTH);

    /** Over the bent back on one hand, and the heel comes down from as high as a leg goes. */
    private static final Beats HEEL = Beats
            .from(BodyPose.torso(26, 20, 8).lift(3).head(4, .1))
            .to(3, BodyPose.torso(-26, 8, -14).lift(8).head(18, .1), Ease.SNAP)
            .to(6, BodyPose.torso(16, 24, -4).lift(3).head(10, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(20, 18, 0).stand(1.4, 5, 1.4, -4).head(0, .1), Ease.SNAP)
            .to(16, BodyPose.torso(0, 0, 0).stand(.8, 2, .8, -2), Ease.SMOOTH);

    /** Both of them low, one from each side. */
    private static final Beats LOW = Beats
            .from(BodyPose.torso(32, -30, -8).hips(-.4, 0).stand(2, -4.5, 2.6, 4.5).head(-12, .1))
            .to(3, BodyPose.torso(46, 28, 12).hips(.4, .4).stand(6, 5.5, 3, -4.5).head(-26, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(42, 40, 10).hips(.4, .4).stand(5.4, 6, 3, -4.5).head(-24, .1), Ease.SNAP)
            .to(13, BodyPose.torso(6, 6, 2).stand(1.6, 3, 1.6, -3), Ease.SMOOTH);

    /** Either Side: thrown over sideways past the blow, a shoulder leading, and up again beyond it. For the main side. */
    private static final Beats SIDE = Beats
            .from(BodyPose.torso(8, 14, 16).head(0, .2))
            .to(3, BodyPose.torso(20, 42, 40).head(-4, .5), Ease.SNAP)
            .to(7, BodyPose.torso(16, -16, 6).head(-6, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(2, -10, -2).head(0, .1), Ease.SMOOTH);

    // ---- Getting about

    /** Hands cupped at the knee, and all of it thrown up. */
    private static final Beats LEG_UP = Beats
            .from(BodyPose.torso(44, 0, 0).hips(0, -.6).stand(3.4, -3.5, 3.4, 4).head(-8, 0))
            .to(3, BodyPose.torso(52, 0, 0).hips(0, -.8).stand(4.2, -4, 4.2, 4.5).head(-10, 0), Ease.SNAP)
            .to(6, BodyPose.torso(-14, 0, 0).hips(0, .6).stand(1.8, -1.5, 1.8, 1.5).head(-36, 0), Ease.DRIVE)
            .to(9, BodyPose.torso(-10, 0, 0).hips(0, 0).stand(1.8, -1.6, 1.8, 1.6).head(-36, 0), Ease.SMOOTH)
            .to(15, BodyPose.torso(0, 0, 0).stand(.6, 0, .6, 0).head(-14, 0), Ease.SMOOTH);

    /** A long vault off two flat hands. */
    private static final Beats VAULT = Beats
            .from(BodyPose.torso(30, 0, 0).head(-10, 0))
            .to(4, BodyPose.torso(50, 0, 0).head(-26, 0), Ease.SNAP)
            .to(10, BodyPose.torso(6, 0, 0).head(-6, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(12, 0, 0).head(-6, 0), Ease.SMOOTH);

    private static final BodyPose LADDER = BodyPose.torso(4, 0, 0).head(-20, 0);

    // ---- The nodes

    /** Shoulder to shoulder, forearms up, sinking into it as it is leaned on. */
    private static final Beats WALL = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.6, -3.5, 1.6, 3.5))
            .to(4, BodyPose.torso(15, 0, 0).hips(0, .5).stand(2.6, -5, 2.6, 5).head(-8, 0), Ease.SNAP);

    /** Both palms turned up, level with each other: the same in each. */
    private static final Beats SHARES = Beats
            .from(BodyPose.torso(4, 0, 9).hips(1, 0).stand(1.4, 0, 1.6, 0).head(10, 0))
            .to(5, BodyPose.torso(4, 0, -7).hips(-.8, 0).stand(1.4, 0, 1.6, 0).head(10, 0), Ease.SMOOTH)
            .to(9, BodyPose.torso(0, 0, 0).stand(1.2, 0, 1.2, 0).head(4, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(0, 0, 0).stand(.3, 0, .3, 0), Ease.SMOOTH);

    /** In front of a friend, arms out to the sides of them, back to them. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(8, 0, 0).hips(0, .8).stand(1.6, -4, 1.6, 4))
            .to(4, BodyPose.torso(-6, 0, 0).hips(0, -.6).stand(3.6, -3, 3.6, 3).head(6, 0), Ease.SNAP);

    /** Somebody is coming down: under them, knees and arms, and it takes all of both. */
    private static final Beats CATCH = Beats
            .from(BodyPose.torso(-10, 0, 0).stand(2, -2.5, 2, 2.5).head(-34, 0))
            .to(3, BodyPose.torso(30, 0, 0).hips(0, -1).stand(4.2, -4.5, 4.2, 5).head(2, 0), Ease.SNAP)
            .to(8, BodyPose.torso(10, 0, 0).hips(0, -.4).stand(2.6, -3.5, 2.6, 3.5).head(8, 0), Ease.SMOOTH)
            .to(14, BodyPose.torso(0, 0, 0).stand(.8, -1, .8, 1), Ease.SMOOTH);

    /** Now: an arm up for everybody to see, and down. */
    private static final Beats NOW = Beats
            .from(BodyPose.torso(-4, -10, -3).stand(1.2, -3, 1.4, 3).head(-6, .1))
            .to(5, BodyPose.torso(-15, -22, -7).hips(-.3, -.8).stand(1.6, -4, 1.6, 4).head(-10, .1), Ease.SNAP)
            .hold(8)
            .to(11, BodyPose.torso(22, 30, 7).hips(.3, 2).stand(1.6, -6.5, 1.4, 5.5).head(-6, .05), Ease.DRIVE)
            .to(20, BodyPose.torso(0, 0, 0).stand(.6, -2, .6, 2), Ease.SMOOTH);

    // ---- A Full House

    /** All of them at once, out of every side: the arms go out and the chest with them. */
    private static final Beats HOUSE = Beats
            .from(BodyPose.torso(32, 0, 0).hips(0, -.4).stand(2, -2.5, 2, 2.5).head(26, 0))
            .to(5, BodyPose.torso(38, 0, 0).hips(0, -.6).stand(2.6, -3, 2.6, 3).head(30, 0), Ease.SMOOTH)
            .to(8, BodyPose.torso(-20, 0, 0).hips(0, .6).stand(3.6, -3, 3.6, 3).head(-22, 0), Ease.DRIVE)
            .to(15, BodyPose.torso(-15, 0, 0).hips(0, .3).stand(3.4, -3, 3.4, 3).head(-16, 0), Ease.SMOOTH)
            .to(24, BodyPose.torso(0, 0, 0).stand(.8, -1, .8, 1), Ease.SMOOTH);

    /** Beside themselves: two people in one pair of boots, who each want a different foot. */
    private static final Beats BESIDE = Beats
            .from(BodyPose.torso(26, 0, 20).hips(1.6, .4).stand(3, 1, 2, -1).head(16, .3))
            .to(4, BodyPose.torso(20, -20, -16).hips(-1.6, 0).stand(2.4, -1, 3, 1).head(16, .3), Ease.SNAP);

    // ---- What is found

    /** Up on the toes for it, and clap. */
    private static final Beats FIVE = Beats
            .from(BodyPose.torso(-6, -24, -5).hips(-.3, -.6).stand(1, -3, 1, 3).head(-4, .1))
            .to(4, BodyPose.torso(-2, 26, 6).hips(.3, 1).lift(1).stand(.6, -2.5, .8, 2.5).head(-6, .05), Ease.DRIVE)
            .to(7, BodyPose.torso(3, 20, 4).hips(.2, .6).stand(1, -3, 1, 3).head(-2, .05), Ease.SNAP)
            .to(14, BodyPose.torso(0, 0, 0).stand(.3, 0, .3, 0), Ease.SMOOTH);

    // ---- The Signatures and the Supers

    /** The hinge. One hand has the rest of them on the end of it, and the further round it goes the further they lean away. */
    private static final Beats CHAIN = Beats
            .from(BodyPose.torso(0, 18, 6).stand(1.2, 0, 1.4, 0).head(0, .3))
            .to(CHAIN_LINE, BodyPose.torso(-2, 22, 8).hips(.4, 0).stand(2.4, 0, 2.8, 0).head(0, .5), Ease.SMOOTH)
            .to(CHAIN_GOES, BodyPose.torso(-10, 12, -24).hips(-2.4, -.4).stand(3.2, 0, 4.4, 0).head(0, .3), Ease.DRIVE)
            .to(CHAIN_GOES + 5, BodyPose.torso(16, 44, 14).hips(1.4, 1.2).stand(2.6, -3, 2, 3).head(0, .2), Ease.SNAP)
            .to(CHAIN_GOES + 10, BodyPose.torso(0, 0, 0).stand(.8, 0, .8, 0), Ease.SMOOTH);

    /** Everybody on. Right down, and then a leap with everything spread. */
    private static final Beats PILE = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.4, -3, 1.4, 3).head(-4, 0))
            .to(COILED, BodyPose.torso(48, 0, 0).hips(0, -1).stand(3.4, -6, 3.4, 5.5).head(-28, 0), Ease.SMOOTH)
            .to(PILE_FROM + 4, BodyPose.torso(-14, 0, 0).lift(3).head(-18, 0), Ease.SNAP)
            .to(LANDED, BodyPose.torso(56, 0, 0).lift(-2).head(-4, 0), Ease.DRIVE)
            .to(LANDED + 6, BodyPose.torso(64, 0, 8).lift(-3).head(-10, 0), Ease.SMOOTH);

    /** An elbow through the next one's, both sides, chest out. */
    private static final Beats ARMS = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.6, -1.5, 1.6, 1.5))
            .to(5, BodyPose.torso(-6, 0, 0).hips(0, .4).stand(3, -2, 3, 2).head(6, 0), Ease.SNAP);

    /** Have another. A hand held out to each side with somebody on the end of it. */
    private static final Beats PLUS = Beats
            .from(BodyPose.torso(14, 0, 0).stand(1, -2.5, 1, 2.5).head(12, 0))
            .to(8, BodyPose.torso(20, 0, 0).hips(0, -.3).stand(1.6, -3, 1.6, 3).head(18, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(-12, 0, 0).hips(0, .5).stand(2.2, -2.5, 2.2, 2.5).head(-14, 0), Ease.SNAP)
            .hold(20)
            .to(30, BodyPose.torso(0, 0, 0).stand(.6, 0, .6, 0), Ease.SMOOTH);

    /**
     * Left? Right? Left? No time; and they have gone both ways, off the same foot. Then somebody is looking at them who
     * leans when they lean. A hand comes up, and so does theirs. They step into each other like a door closing.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.6, -1, 1.6, 1).head(-4, 0))
            .to(5, BodyPose.torso(12, 6, 15).hips(1.7, 0).stand(3, -1, 2, 1).head(-6, .2), Ease.SNAP)
            .hold(9)
            .to(14, BodyPose.torso(12, -6, -15).hips(-1.7, 0).stand(2, 1, 3, -1).head(-6, .2), Ease.SNAP)
            .hold(18)
            .to(22, BodyPose.torso(14, 8, 18).hips(1.9, 0).stand(3.2, -1, 2, 1).head(-8, .2), Ease.SNAP)
            .to(AWAKENED, BodyPose.torso(22, 0, 0).hips(0, -.8).stand(3.6, -1, 3.6, 1).head(4, 0), Ease.SMOOTH)
            .to(AWAKENED + 4, BodyPose.torso(12, 30, 32).hips(3, 0).stand(5, 0, 1, 0).head(0, .3), Ease.SNAP)
            .to(AWAKENED + APART, BodyPose.torso(6, -10, 8).hips(.8, 0).stand(3, 0, 2, 0).head(0, 0), Ease.SMOOTH)
            // The other one is on their off side: they look round at it.
            .to(AWAKENED + LOOK, BodyPose.torso(0, -38, -3).hips(-.3, 0).stand(1.2, 1, 1.4, -1).head(2, 1), Ease.SMOOTH)
            .to(AWAKENED + LOOK + 7, BodyPose.torso(2, -42, 9).hips(.7, 0).stand(1.2, 1, 1.6, -1).head(4, 1), Ease.SMOOTH)
            .to(AWAKENED + HANDS, BodyPose.torso(5, -52, -4).hips(-1, .3).stand(1.2, 1.4, 1.8, -1).head(2, 1), Ease.SMOOTH)
            .hold(AWAKENED + JOINS - 5)
            .to(AWAKENED + JOINS, BodyPose.torso(10, -40, -17).hips(-2, .2).stand(1, 0, 3, 0).head(8, .8), Ease.DRIVE)
            .to(AWAKENED + JOINS + 5, BodyPose.torso(-9, 8, 5).hips(.4, 0).stand(1.2, 0, 1.2, 0).head(-10, .1), Ease.SNAP)
            .to(AWAKENED + JOINS + 13, BodyPose.torso(9, 0, 0).stand(.6, 0, .6, 0).head(22, 0), Ease.SMOOTH);

    /** Waking, how far to their main side their own body has stepped, {@code age} ticks in, in blocks. */
    public static double aside(double age) {
        double t = age - AWAKENED;
        return DuplicationWakes.SIDE * ease(t / APART) * (1 - ease((t - JOINS + 7) / 8));
    }

    /** The body at an age: every pose this power shows. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case DUP_STEP_OUT -> STEP_OUT.at(age);
            case DUP_POINT -> POINT.at(age).sway(0, 0, Beats.wave(age, 40, .8) * Beats.settled(age, 6), 0, 0);
            case DUP_SEND -> SEND.at(age);
            case DUP_LEAVE -> LEAVE.at(age);
            case DUP_LET_GO -> LET_GO.at(age);
            case DUP_STEP_UP -> STEP_UP.at(age);
            case DUP_UNDER -> UNDER.at(age);
            case DUP_UNDER_HELD -> CARRY.at(age).sway(Beats.wave(age, 34, 1) * Beats.settled(age, 5), 0, Beats.wave(age, 23, 1.8) * Beats.settled(age, 5), Beats.wave(age, 23, .3) * Beats.settled(age, 5), 0);
            case DUP_TALL -> TALL.at(age).sway(0, 0, Beats.wave(age, 23, -2.6) * Beats.settled(age, 6), Beats.wave(age, 23, .4) * Beats.settled(age, 6), 0);
            // Every other stride is a shoulder's worth.
            case DUP_CHARGE -> CHARGE.at(age).sway(0, Beats.wave(age, 7, 3) * Beats.settled(age, 3), 0, 0, 0);
            case DUP_TOGETHER -> TOGETHER.at(age);
            case DUP_TOGETHER_LATE -> LATE.at(age);
            case DUP_LIFT -> LIFT.at(age).sway(Beats.wave(age, 13, 1.4) * Beats.settled(age, UP), 0, Beats.wave(age, 19, 1.6) * Beats.settled(age, UP), 0, 0);
            case DUP_THROW -> THROW.at(age);
            case DUP_HEAVE -> HEAVE.at(age);
            case DUP_HEELS -> HEELS.at(age);
            case DUP_LINE -> LINE.at(age).sway(0, 0, Beats.wave(age, 8, 2) * Beats.settled(age, 3), 0, 0);
            case DUP_SWEEP -> SWEEP.at(age);
            case DUP_MEET -> MEET.at(age);
            case DUP_CHANGE -> CHANGE.at(age);
            case DUP_LOOK -> LOOKING.at(age).sway(Beats.wave(age, 46, .8) * Beats.settled(age, 6), 0, 0, 0, 0);
            case DUP_TWO_WAYS -> TWO_WAYS.at(age);
            case DUP_SHUFFLE -> SHUFFLE.at(age);
            case DUP_HOME -> HOME.at(age);
            case DUP_FOLDING -> FOLDING.at(age);
            case DUP_FOLDED -> FOLDED.at(age).sway(Beats.wave(age, 48, .9) * Beats.settled(age, 6), 0, 0, 0, 0);
            case DUP_STAIR -> STAIR.at(age);
            case DUP_BENT -> BENT.at(age);
            case DUP_PUSHED -> PUSHED.at(age).sway(age < 24 ? Beats.wave(age, 3, 3) * Beats.settled(age, 3) : 0, 0, 0, 0, 0);
            case DUP_SHOVE -> SHOVE.at(age);
            case DUP_RING -> RING.at(age).sway(Beats.wave(age, 18, 1.2) * Beats.settled(age, 7), 0, 0, 0, 0);
            case DUP_WALKING -> WALKING.at(age).sway(0, 0, Beats.wave(age, 20, 1.4) * Beats.settled(age, 6), 0, 0);
            case DUP_NET -> NET.at(age);
            case DUP_SIT -> SAT.at(age).sway(Beats.wave(age, 52, .9) * Beats.settled(age, 5), 0, 0, 0, 0);
            case DUP_ASLEEP -> ASLEEP.sway(Beats.wave(age, 60, 2), 0, 0, 0, 0);
            case DUP_KEEP -> KEEPING.at(age).sway(Beats.wave(age, 50, .8) * Beats.settled(age, 5), Beats.wave(age, 90, 3) * Beats.settled(age, 5), 0, 0, 0);
            case DUP_JAB -> JAB.at(age);
            case DUP_HOOK -> HOOK.at(age);
            case DUP_HAND_ON -> HAND_ON.at(age);
            case DUP_HEEL -> HEEL.at(age);
            case DUP_LOW -> LOW.at(age);
            case DUP_SIDE_RIGHT -> SIDE.at(age);
            case DUP_SIDE_LEFT -> SIDE.at(age).mirrored();
            case DUP_LEG_UP -> LEG_UP.at(age);
            case DUP_VAULT -> VAULT.at(age);
            case DUP_LADDER -> LADDER.sway(0, Beats.wave(age, 8, 9), Beats.wave(age, 8, 4), 0, 0);
            case DUP_WALL -> WALL.at(age).sway(Beats.wave(age, 32, 1.2) * Beats.settled(age, 5), 0, 0, 0, 0);
            case DUP_SHARES -> SHARES.at(age);
            case DUP_TAKE -> TAKE.at(age).sway(Beats.wave(age, 36, 1) * Beats.settled(age, 5), 0, 0, 0, 0);
            case DUP_CATCH -> CATCH.at(age);
            case DUP_NOW -> NOW.at(age);
            case DUP_HOUSE -> HOUSE.at(age);
            case DUP_BESIDE -> BESIDE.at(age).sway(Beats.wave(age, 17, 3) * Beats.settled(age, 4), Beats.wave(age, 11, 14) * Beats.settled(age, 4), Beats.wave(age, 13, 12) * Beats.settled(age, 4), Beats.wave(age, 13, 1.4) * Beats.settled(age, 4), 0);
            case DUP_FIVE -> FIVE.at(age);
            case DUP_CHAIN -> CHAIN.at(age);
            // The heap under them heaves.
            case DUP_PILE -> PILE.at(age).sway(age > LANDED + 6 ? Beats.wave(age, 6, 3) : 0, 0, age > LANDED + 6 ? Beats.wave(age, 9, 5) : 0, 0, 0);
            case DUP_ARMS -> ARMS.at(age).sway(0, 0, Beats.wave(age, 26, 1.6) * Beats.settled(age, 5), Beats.wave(age, 26, .3) * Beats.settled(age, 5), 0);
            case DUP_PLUS -> PLUS.at(age);
            case DUP_AWAKEN -> AWAKEN.at(age).sway(age > 22 && age < AWAKENED ? Beats.wave(age, 3.2F, 1.4) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
