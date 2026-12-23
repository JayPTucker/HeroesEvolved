package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;

/**
 * How Shade's body moves: small, because the shadow does the large part of it. Four families. <b>The stalk</b> (wait, pick,
 * beckon, the stance between): low, side on, the weight on the back foot, the head turned to the ground and not to the foe.
 * <b>The reach</b> (reach, tap, grab, set, close, take, cover, heron, cut): one long line from the back heel to the
 * fingertips, close to the ground; the hand stops there and the shadow's goes on. <b>The drop</b> (drop, dive, duck, curl):
 * no jump, the knees go, and the body folds straight down. <b>The snap</b> (snap, jab, lift, pull, jaws, letting go): the
 * fist closes or the open hand lifts, small and sharp, and stays exactly there. Arms: {@code client/ShadePoses}.
 */
public final class ShadeMotion {
    /** The hand is all the way out by here. */
    public static final float OUT = 4;
    /** The awakening's charge: they look down, and their own shadow looks back; then it lets go of the ground. */
    public static final int AWAKENED = 30;

    // ---- The stalk

    /** Low and side on, looking at the ground. What most gestures come from and go back to. */
    private static final BodyPose STALK = BodyPose.torso(18, 24, 4).hips(-.3, -1).stand(1.4, -5, 1.8, 5.5).head(16, .2);

    private static final Beats WAIT = Beats
            .from(BodyPose.torso(40, 30, 9).hips(0, 1.2).stand(1, -8, 1.6, 8).head(-6, .1))
            .to(8, BodyPose.torso(44, 32, 10).hips(0, .8).stand(1.4, -8, 2, 8).head(-10, .1), Ease.SMOOTH);
    private static final Beats PICK = Beats
            .from(STALK)
            .to(5, BodyPose.torso(22, 34, 6).hips(.2, .4).stand(1, -6.5, 1.6, 6).head(8, .1), Ease.SMOOTH)
            .hold(11)
            .to(13, BodyPose.torso(8, 4, -2).hips(-.4, -.8).stand(1.2, -5, 1.6, 5).head(4, .1), Ease.SNAP);
    private static final Beats BECKON = Beats
            .from(STALK)
            .to(6, BodyPose.torso(6, 26, 4).hips(-.3, -.6).stand(1.2, -5, 1.6, 5).head(2, .1).aim(1, 0), Ease.SMOOTH)
            .hold(10)
            .to(14, BodyPose.torso(2, 14, 1).hips(-.4, -1).stand(1.2, -4.5, 1.6, 4.5), Ease.SNAP);

    // ---- The reach

    private static final BodyPose GATHERED = BodyPose.torso(26, -14, -4).hips(-.2, -1).stand(1.4, -4, 1.8, 6).head(6, .2);
    private static final BodyPose LONG = BodyPose.torso(46, 34, 12).hips(0, 1.8).stand(1, -8, 1.4, 8).head(-14, .1);
    private static final Beats REACH = Beats
            .from(GATHERED).to(OUT, LONG, Ease.SNAP)
            .to(14, BodyPose.torso(42, 32, 10).hips(0, 1.4).stand(1, -8, 1.4, 8).head(-12, .1), Ease.SMOOTH);
    private static final Beats TAP = Beats
            .from(BodyPose.torso(20, 6, 0).stand(1.4, -4, 1.8, 5).head(10, .2))
            .to(5, BodyPose.torso(26, 26, 6).hips(0, .6).stand(1.2, -6, 1.6, 6).head(4, .1), Ease.SMOOTH)
            .hold(9)
            .to(12, STALK, Ease.SMOOTH);
    /** Both hands down to the ground on either side of the line, and up with a jerk. */
    private static final Beats GRAB = Beats
            .from(BodyPose.torso(30, -8, -2).stand(2, -4, 2, 5).head(4, .2))
            .to(OUT, BodyPose.torso(58, 12, 4).hips(0, 1).stand(2.4, -8, 2.4, 7).head(-24, .1), Ease.SNAP)
            .to(12, BodyPose.torso(54, 10, 4).hips(0, .6).stand(2.4, -8, 2.4, 7).head(-22, .1), Ease.SMOOTH);
    private static final Beats SET = Beats
            .from(STALK)
            .to(6, BodyPose.torso(62, 20, 8).hips(0, .6).stand(2.6, -8, 2.6, 8).head(-10, .2), Ease.SMOOTH)
            .hold(11)
            .to(17, STALK, Ease.SMOOTH);
    private static final Beats CLOSE = Beats
            .from(BodyPose.torso(4, -10, -2).stand(1.2, -4, 1.6, 4.5))
            .to(OUT, BodyPose.torso(2, 32, 5).hips(.2, .8).stand(.8, -6, 1.4, 5.5).head(-2, .1).aim(1, 0), Ease.SNAP)
            .hold(HAND_SHUTS)
            .to(HAND_SHUTS + 1.6F, BodyPose.torso(-4, 22, 2).hips(-.1, -.8).stand(.8, -5.5, 1.4, 5).aim(1, 0), Ease.SNAP)
            .to(15, BodyPose.torso(6, 18, 3).hips(-.2, -.6).stand(1.2, -5, 1.6, 5), Ease.SMOOTH);
    /** The hand goes out for it, shuts, and comes back in against the chest. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(4, 26, 4).hips(.2, .8).stand(.8, -6, 1.4, 5.5).aim(1, 0))
            .hold(3)
            .to(8, BodyPose.torso(20, -12, -3).hips(-.3, -.8).stand(1.4, -4, 1.8, 5).head(16, .4), Ease.SMOOTH);
    private static final Beats SET_DOWN = Beats
            .from(BodyPose.torso(20, -10, -3).stand(1.4, -4, 1.8, 5).head(14, .4))
            .to(5, BodyPose.torso(30, 24, 6).hips(0, 1).stand(1.2, -7, 1.6, 6.5).head(-4, .2), Ease.SMOOTH)
            .hold(9)
            .to(15, BodyPose.torso(8, 10, 1).hips(-.3, -.8).stand(1.4, -4, 1.8, 5), Ease.SMOOTH);
    private static final Beats COVER_EYES = Beats
            .from(BodyPose.torso(16, -16, -4).stand(1, -5, 1.6, 5))
            .to(2, BodyPose.torso(10, 32, 5).hips(0, 1.6).stand(.8, -7, 1.4, 6).head(-4, .1).aim(1, 0), Ease.SNAP)
            .hold(8)
            .to(13, STALK, Ease.SMOOTH);
    private static final Beats COVER_FRIEND = Beats
            .from(STALK)
            .to(6, BodyPose.torso(28, 12, 2).hips(0, 1.4).stand(1.8, -7, 1.8, 6).head(-8, .1).aim(1, 1), Ease.SMOOTH)
            .hold(12)
            .to(17, BodyPose.torso(8, 6, 0).stand(1.4, -4, 1.8, 4.5), Ease.SMOOTH);
    /** One arm bent, the neck drawn back over the shoulder; then it goes in, once. */
    private static final Beats HERON = Beats
            .from(BodyPose.torso(4, 14, 2).stand(.4, -2, .6, 3).head(4, .1))
            .to(HERON_BACK - 1, BodyPose.torso(-10, -22, -5).hips(-.3, -1.4).stand(.6, -3, 1.6, 5.5).head(2, .1).aim(1, 0), Ease.SMOOTH)
            .hold(HERON_BACK)
            .to(HERON_IN, BodyPose.torso(26, 40, 8).hips(.2, 2).stand(.6, -9, 1.2, 8).head(-12, .1).aim(1, 0), Ease.SNAP)
            .hold(12)
            .to(17, BodyPose.torso(10, 20, 3).hips(0, -.4).stand(1, -5, 1.4, 5), Ease.SMOOTH);
    /** Down behind them, one knee to the ground, and the edge of the hand drawn across their heels. */
    private static final Beats CUT = Beats
            .from(BodyPose.torso(34, -30, -8).stand(2.4, -5, 2.4, 7).head(4, .2))
            .to(5, BodyPose.torso(60, -34, -8).hips(0, .6).stand(3, -7, 3, 8).head(-6, .2), Ease.SMOOTH)
            .hold(CUT_LOOSE_AT - 2)
            .to(CUT_LOOSE_AT, BodyPose.torso(58, 40, 12).hips(.4, 1).stand(3, -7, 3, 8).head(-4, .2), Ease.SNAP)
            .hold(13)
            .to(21, BodyPose.torso(10, 16, 2).hips(-.4, -1).stand(1.4, -4, 1.8, 5).head(-2, .1), Ease.SMOOTH);
    /** Kneeling, one hand flat on the ground, looking at where they all are. */
    private static final Beats LOW_SUN = Beats
            .from(BodyPose.torso(20, 10, 2).stand(2, -5, 2, 6))
            .to(7, BodyPose.torso(62, 30, 12).hips(0, .4).stand(2.2, -8, 2.6, 8).head(-34, .1), Ease.SMOOTH)
            .to(LOW_SUN_TICKS, BodyPose.torso(66, 32, 12).hips(0, .2).stand(2.4, -8, 2.8, 8).head(-38, .1), Ease.SMOOTH);
    private static final Beats LOW_SUN_SHUT = Beats
            .from(BodyPose.torso(66, 32, 12).hips(0, .2).stand(2.4, -8, 2.8, 8).head(-38, .1))
            .to(2, BodyPose.torso(70, 26, 10).hips(0, -.2).stand(2.4, -8, 2.8, 8).head(-34, .1), Ease.SNAP)
            .hold(LOW_SUN_HEAP - LOW_SUN_CLOSES - 4)
            .to(LOW_SUN_HEAP - LOW_SUN_CLOSES, BodyPose.torso(24, -24, -8).hips(-.4, -1.6).stand(2, -6, 2.4, 6).head(-10, .1), Ease.DRIVE)
            .to(23, BodyPose.torso(4, 4, 0).stand(1.6, -4, 1.8, 4.5), Ease.SMOOTH);

    // ---- The drop

    /** The knees go. No jump, no dive. */
    private static final Beats DROP = Beats
            .from(BodyPose.torso(12, 0, 0).stand(1, -2, 1, 2).head(16, .2))
            .to(ShadeGeometry.DROP, BodyPose.torso(66, 0, 0).lift(-4).stand(4, -6, 4, 6).head(30, .4), Ease.DRIVE);
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(34, 10, 2).head(-14, .1))
            .to(ShadeGeometry.DROP, BodyPose.torso(82, 6, 0).lift(-4).head(-30, .1), Ease.DRIVE);
    private static final Beats COME_UP = Beats
            .from(BodyPose.torso(64, 14, 4).lift(-5).stand(3.4, -7, 3.4, 7).head(-30, .1))
            .to(ShadeGeometry.COME_UP, BodyPose.torso(16, 26, 5).hips(-.2, -.6).stand(1.2, -5.5, 1.6, 5.5).head(4, .1), Ease.SNAP);
    private static final Beats COME_UP_RUN = Beats
            .from(BodyPose.torso(76, 10, 2).lift(-5).head(-34, .1))
            .to(ShadeGeometry.COME_UP, BodyPose.torso(24, 0, 0).head(-10, .1), Ease.SNAP);
    /** Lying in somebody's shadow: nobody sees this but themselves, looking up. */
    private static final BodyPose UNDER = BodyPose.torso(-4, 0, 0).head(-10, .1);
    private static final Beats DUCK = Beats
            .from(BodyPose.torso(70, 0, 0).lift(-6).stand(4, -6, 4, 6).head(20, .4))
            .hold(1.5F)
            .to(6, BodyPose.torso(26, 30, 8).hips(.4, -.4).stand(2, -6, 2, 6).head(-8, .1), Ease.SNAP)
            .to(11, STALK, Ease.SMOOTH);
    /** Curled up small, arms over the head: the shell is the shadow's. */
    private static final Beats CURL = Beats
            .from(BodyPose.torso(24, 0, 0).stand(2, -3, 2, 3).head(20, .4))
            .to(SHELL_SHUTS - 2, BodyPose.torso(68, 0, 0).hips(0, -.6).stand(4, -6, 4, 6).head(34, .6), Ease.SNAP);
    /** Doubled over a hand on the ground, and it is all happening under that hand. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(62, 34, 12).stand(1.6, -8, 1.8, 8).head(-14, .1))
            .to(2, BodyPose.torso(66, 34, 12).lift(-.6).stand(2, -8, 2.2, 8).head(-10, .1), Ease.SNAP)
            .hold(6)
            .to(13, STALK, Ease.SMOOTH);
    private static final BodyPose POUNCE = BodyPose.torso(22, 16, 4).head(24, .1);

    // ---- The snap

    /** The hand shuts, and what it was reaching for is over. */
    private static final Beats SNAP = Beats
            .from(LONG)
            .to(1.8F, BodyPose.torso(26, 6, 2).hips(-.2, -1.2).stand(1.2, -7, 1.6, 7).head(-8, .1), Ease.SNAP)
            .hold(5)
            .to(9.5F, STALK, Ease.SMOOTH);
    /** Drawn down hand over hand, the whole back in it. */
    private static final Beats PULL = Beats
            .from(BodyPose.torso(54, 10, 4).hips(0, .6).stand(2.4, -8, 2.4, 7).head(-22, .1))
            .to(4, BodyPose.torso(38, 0, 0).hips(0, -1.6).stand(3, -8, 3, 6).head(-16, .1), Ease.SNAP);
    private static final Beats CATCH_ARM = Beats
            .from(BodyPose.torso(20, -20, -5).stand(1.4, -5, 1.8, 5))
            .to(2, BodyPose.torso(4, 24, 4).hips(-.2, -.8).stand(1.2, -5.5, 1.6, 5.5).head(-4, .1).aim(1, 0), Ease.SNAP)
            .hold(8)
            .to(13, STALK, Ease.SMOOTH);
    private static final Beats CATCH = Beats
            .from(BodyPose.torso(-6, 0, 0).head(10, .1))
            .to(6, BodyPose.torso(10, 0, 0).head(20, .1), Ease.SMOOTH);
    /** Both hands drawn down from the sky to the sides, slowly; held there, heavy. */
    private static final Beats DUSK = Beats
            .from(BodyPose.torso(-10, 0, 0).lift(.6).stand(1.6, -3, 1.6, 3).head(-12, .1))
            .to(12, BodyPose.torso(14, 0, 0).hips(0, -.4).stand(3, -4, 3, 4).head(12, .2), Ease.SMOOTH);
    private static final Beats LET_GO = Beats
            .from(BodyPose.torso(16, 0, 0).stand(2.4, -4, 2.4, 4).head(10, .2))
            .to(3, BodyPose.torso(-4, 0, 0).stand(2, -3, 2, 3).head(-4, .1), Ease.SNAP)
            .to(10, BodyPose.torso(6, 10, 1).stand(1.2, -4, 1.6, 4), Ease.SMOOTH);
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-6, -30, -6).hips(0, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(.5F)
            .to(2, BodyPose.torso(18, 32, 6).hips(.2, 1.6).stand(1, -7, 1, 6).aim(1, 0), Ease.DRIVE)
            .to(12, STALK, Ease.SMOOTH);
    /** Both arms open like a jaw, one high and one low, side on so the shadow is all in outline. */
    private static final Beats JAWS = Beats
            .from(BodyPose.torso(10, 0, 0).stand(1, -4, 1.4, 4))
            .to(CROC_UP, BodyPose.torso(8, 44, 4).hips(0, -.6).stand(1.4, -6, 2, 6).head(0, 0), Ease.SMOOTH);
    private static final Beats JAWS_SHUT = Beats
            .from(BodyPose.torso(8, 44, 4).hips(0, -.6).stand(1.4, -6, 2, 6))
            .to(2, BodyPose.torso(24, 44, 8).hips(.2, 1.8).stand(1, -8, 1.6, 7.5).head(-10, 0), Ease.SNAP)
            .hold(7)
            .to(13, STALK, Ease.SMOOTH);
    /** Hands to the head, fingers spread, the head going down and then up under it. */
    private static final Beats ANTLERS = Beats
            .from(BodyPose.torso(34, 0, 0).head(30, .4))
            .to(8, BodyPose.torso(30, 0, 0).head(20, .3), Ease.SMOOTH)
            .to(12, BodyPose.torso(-6, 0, 0).head(-22, 0), Ease.SNAP)
            .to(21, BodyPose.torso(8, 0, 0).head(0, 0), Ease.SMOOTH);
    /** Lying along the air with the arms out for wings. */
    private static final Beats OWL = Beats
            .from(BodyPose.torso(20, 0, 0).head(-10, .1))
            .to(7, BodyPose.torso(58, 0, 0).head(-44, .1), Ease.SMOOTH);

    // ---- Shadowboxing

    private static final Beats JAB = Beats
            .from(BodyPose.torso(8, 34, 5).hips(0, 1.4).stand(.8, -7, 1.4, 6).head(4, 0).aim(1, 0))
            .hold(1)
            .to(3.4F, BodyPose.torso(10, 16, 3).hips(-.2, -.6).stand(1, -6, 1.6, 6).head(8, .1).aim(1, 0), Ease.SNAP)
            .to(9.5F, STALK, Ease.SMOOTH);
    /** The off fist, straight down at the shadow by their feet. */
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(48, -34, -12).hips(0, 1.4).stand(1.4, 7, 1, -8).head(-14, .1))
            .hold(1.2F)
            .to(4, BodyPose.torso(36, -20, -6).hips(0, 0).stand(1.6, 6, 1.4, -7).head(-8, .1), Ease.SNAP)
            .to(9.5F, STALK, Ease.SMOOTH);
    /** Hardly anything: up onto the front foot, and one open hand lifts. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(26, 20, 5).hips(0, -.8).stand(1.4, -6, 1.8, 6).head(6, .1))
            .to(3.5F, BodyPose.torso(-6, 30, 2).hips(.2, 1).lift(.8).stand(.8, -5, 1.2, 4).head(-6, .1), Ease.SNAP)
            .hold(8)
            .to(14, STALK, Ease.SMOOTH);
    private static final Beats SCYTHE = Beats
            .from(BodyPose.torso(50, -36, -10).stand(2.6, -7, 3, 8).head(-10, .1))
            .to(3, BodyPose.torso(54, 40, 14).hips(.4, .8).stand(2.6, -8, 3, 8).head(-14, .1), Ease.DRIVE)
            .to(10, STALK, Ease.SMOOTH);
    private static final Beats UPPERCUT = Beats
            .from(BodyPose.torso(44, -30, 10).stand(2.8, -6, 2.8, 6).head(-6, .1))
            .hold(1)
            .to(3.4F, BodyPose.torso(-12, 34, -4).hips(0, 1).lift(1.4).stand(.6, -4, 1, 3.5).head(-8, .1), Ease.SNAP)
            .to(12, STALK, Ease.SMOOTH);
    private static final Beats BOTH = Beats
            .from(BodyPose.torso(14, 36, 5).hips(0, 1.6).stand(.6, -7, 1.2, 6).aim(1, 0))
            .hold(1)
            .to(3.5F, BodyPose.torso(-6, 14, 2).hips(0, -1).stand(1, -7, 1.4, 5).aim(1, 0), Ease.SNAP)
            .to(10, STALK, Ease.SMOOTH);
    /** Run low, one hand trailing along the ground: torso and arms only, the legs are the run's. */
    private static final Beats TRIP = Beats
            .from(BodyPose.torso(30, 0, 0).head(-10, .1))
            .to(3, BodyPose.torso(46, 26, 12).head(-26, .1), Ease.SNAP)
            .to(12, BodyPose.torso(20, 0, 0).head(-6, .1), Ease.SMOOTH);
    private static final Beats RUNNING = Beats
            .from(BodyPose.torso(20, 0, 0).head(-6, .1))
            .to(4, BodyPose.torso(28, 12, 4).head(-12, .1), Ease.SMOOTH);

    // ---- Turnabout, and what it costs

    /** The one standing up is the shadow: loose, tall, its head on one side. The one who was them folds away underneath. */
    private static final Beats TURNABOUT = Beats
            .from(BodyPose.torso(66, 0, 0).lift(-3).stand(3, -5, 3, 5).head(30, .5))
            .to(STANDS_UP - 4, BodyPose.torso(20, 0, 4).stand(1.6, -3, 1.6, 3).head(24, .5), Ease.SMOOTH)
            .to(STANDS_UP, BodyPose.torso(-16, 0, 0).lift(1.4).stand(1, -2, 1, 2).head(-14, .1), Ease.SNAP)
            .to(STANDS_UP + 7, STALK, Ease.SMOOTH);
    /** On the ground without it: patting the place where it was. */
    private static final Beats SHADOWLESS = Beats
            .from(BodyPose.torso(-14, -10, -5).stand(2, -3, 2, 3).head(-10, .2))
            .to(6, BodyPose.torso(30, 24, 6).stand(2.4, -4, 2.4, 4).head(34, .6), Ease.SMOOTH)
            .to(14, BodyPose.torso(26, -26, -6).stand(2.4, -4, 2.4, 4).head(34, .6), Ease.SMOOTH)
            .to(24, BodyPose.torso(4, 0, 0).stand(1.6, -3, 1.6, 3).head(-4, .1), Ease.SMOOTH);
    private static final Beats SIT_UP = Beats
            .from(BodyPose.torso(-50, 0, 0).lift(-6).stand(1, -6, 2, -6).head(20, .2))
            .to(8, BodyPose.torso(30, 0, 0).lift(-2).stand(2.4, -5, 2.4, 5).head(20, .3), Ease.SNAP)
            .to(13, BodyPose.torso(8, 0, 0).stand(1.4, -3, 1.4, 3), Ease.SMOOTH);
    /** A foot brought down on it. */
    private static final Beats STAMP = Beats
            .from(BodyPose.torso(-10, -8, -8).hips(-1, 0).stand(0, -8, 0, 1))
            .hold(1)
            .to(3, BodyPose.torso(24, 10, 6).stand(2.4, -5, 2.4, 4).head(24, .4), Ease.SNAP)
            .hold(8)
            .to(13, BodyPose.torso(4, 0, 0).stand(1.4, -3, 1.4, 3), Ease.SMOOTH);
    /** Caught in the light: thrown up straight, a forearm over the eyes. */
    private static final Beats BLINKING = Beats
            .from(BodyPose.torso(-20, 10, 4).hips(0, -1).stand(2, -3, 2, 4).head(-10, .1))
            .to(4, BodyPose.torso(16, -24, -6).hips(-.4, -1.2).stand(2, -3, 2.2, 5).head(20, .4), Ease.SMOOTH)
            .to(18, BodyPose.torso(8, 0, 0).stand(1.6, -3, 1.6, 4), Ease.SMOOTH);

    // ---- Out ahead, and the Supers

    /** Standing where they were with nobody in: the head down, everything slack. */
    private static final Beats AHEAD = Beats
            .from(STALK)
            .to(8, BodyPose.torso(16, 0, 3).stand(1.2, -1.6, 1.2, 1.6).head(34, .6), Ease.SMOOTH);
    private static final Beats FALLS = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.4, -3, 1.4, 3))
            .to(5, BodyPose.torso(-6, 0, 0).lift(.8).stand(1.2, -2, 1.2, 2).head(-10, .1), Ease.SMOOTH)
            .to(FALLS_DARK, BodyPose.torso(24, 10, 3).stand(2, -5, 2.2, 5).head(6, .1), Ease.SNAP);
    private static final Beats WALKS_AWAY = Beats
            .from(BodyPose.torso(6, 0, 0).head(6, 0))
            .to(20, BodyPose.torso(4, 0, 0).head(4, 0), Ease.SMOOTH);
    private static final Beats CUP = Beats
            .from(BodyPose.torso(34, 0, 0).stand(2.6, -4, 2.6, 5).head(16, .3))
            .to(HANDS_UP_AT, BodyPose.torso(-8, 0, 0).lift(1).stand(2.4, -3, 2.4, 3).head(-14, .1), Ease.SMOOTH)
            .to(HANDS_UP_AT + 6, BodyPose.torso(14, 0, 0).stand(3, -4, 3, 4).head(8, .2), Ease.SNAP);
    private static final Beats OPEN_HANDS = Beats
            .from(BodyPose.torso(26, 0, 0).stand(2.6, -4, 2.6, 4).head(16, .3))
            .hold(1)
            .to(4, BodyPose.torso(-20, 0, 0).hips(0, .6).lift(1).stand(2.8, -4, 2.8, 3.5).head(-14, 0), Ease.SNAP)
            .to(18, BodyPose.torso(2, 0, 0).stand(1.8, -3, 1.8, 3), Ease.SMOOTH);
    /** A blanket drawn up over everything, and a finger to the lips. */
    private static final Beats GOOD_NIGHT = Beats
            .from(BodyPose.torso(28, 0, 0).stand(2, -4, 2, 4).head(12, .2))
            .to(NIGHT_FALLS - 6, BodyPose.torso(-14, 0, 0).lift(1.4).stand(1.6, -3, 1.6, 3).head(-18, .1), Ease.SMOOTH)
            .to(NIGHT_FALLS, BodyPose.torso(16, 0, 0).stand(2, -4, 2, 4).head(10, .2), Ease.DRIVE)
            .to(36, BodyPose.torso(10, 14, 3).hips(-.4, -.4).stand(1.2, -4, 1.6, 4).head(8, .1), Ease.SMOOTH);
    /** They look down. It looks up. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(-10, -8, -4).stand(2, -3, 2, 4).head(-10, .2))
            // Down at the ground, which is moving; and the knees go.
            .to(7, BodyPose.torso(20, 0, 0).stand(2, -3, 2, 3).head(38, .6), Ease.SMOOTH)
            .to(ShadeWakes.DROPS, BodyPose.torso(30, 0, 0).stand(3, -4, 3, 4).head(42, .6), Ease.SMOOTH)
            .to(ShadeWakes.DROPS + ShadeGeometry.DROP, BodyPose.torso(66, 0, 0).lift(-4).stand(4, -6, 4, 6).head(30, .4), Ease.DRIVE)
            .hold(AWAKENED + ShadeWakes.UP)
            // Out of it hunched and heavy, one vertebra at a time, the head last.
            .to(AWAKENED + ShadeWakes.UP + 9, BodyPose.torso(48, 14, 5).lift(-2).stand(3.2, -5.5, 3.2, 5.5).head(26, .5), Ease.SMOOTH)
            .to(AWAKENED + ShadeWakes.UP + 24, BodyPose.torso(10, 6, 2).stand(2.2, -3.6, 2.2, 3.6).head(20, .4), Ease.SMOOTH)
            .to(AWAKENED + ShadeWakes.UP + 32, BodyPose.torso(2, 0, 0).stand(2, -3, 2, 3).head(-8, .1), Ease.SMOOTH)
            .to(AWAKENED + ShadeWakes.RELEASES, STALK, Ease.SMOOTH);

    private ShadeMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SHADE_REACH -> REACH.at(age);
            case SHADE_WAIT -> WAIT.at(age).sway(Beats.wave(age, 34, .8) * Beats.settled(age, 8), 0, 0, 0, 0);
            case SHADE_SNAP -> SNAP.at(age);
            case SHADE_TAP -> TAP.at(age);
            case SHADE_TRIP -> TRIP.at(age);
            case SHADE_BOTH -> BOTH.at(age);
            case SHADE_POUNCE -> POUNCE.sway(Beats.wave(age, 16, 1), 0, 0, 0, 0);
            case SHADE_LAND -> LAND.at(age);
            case SHADE_DROP -> DROP.at(age);
            case SHADE_DIVE -> DIVE.at(age);
            case SHADE_UNDER -> UNDER;
            case SHADE_COME_UP -> COME_UP.at(age);
            case SHADE_COME_UP_RUN -> COME_UP_RUN.at(age);
            case SHADE_BLINK -> BLINKING.at(age);
            case SHADE_GRAB -> GRAB.at(age);
            case SHADE_PULL -> PULL.at(age).sway(Beats.wave(age, 20, 1.6) * Beats.settled(age, 4), 0, 0, 0, Beats.wave(age, 20, .5) * Beats.settled(age, 4));
            case SHADE_TREAD, SHADE_CLOSE_RUN -> RUNNING.at(age);
            case SHADE_SET -> SET.at(age);
            case SHADE_CATCH -> CATCH.at(age);
            case SHADE_CATCH_ARM -> CATCH_ARM.at(age);
            case SHADE_CLOSE -> CLOSE.at(age);
            case SHADE_DUSK -> DUSK.at(age).sway(Beats.wave(age, 40, 1.4) * Beats.settled(age, 12), 0, 0, 0, 0);
            case SHADE_LET_GO -> LET_GO.at(age);
            case SHADE_COVER_EYES -> COVER_EYES.at(age);
            case SHADE_TAKE -> TAKE.at(age);
            case SHADE_SET_DOWN -> SET_DOWN.at(age);
            case SHADE_THROW -> THROW.at(age);
            case SHADE_JAWS -> JAWS.at(age).sway(0, 0, 0, 0, -.8 * Beats.between(age, CROC_UP, CROC_GROWS));
            case SHADE_JAWS_SHUT -> JAWS_SHUT.at(age);
            case SHADE_ANTLERS -> ANTLERS.at(age);
            case SHADE_OWL -> OWL.at(age).sway(Beats.wave(age, 60, 2) * Beats.settled(age, 7), 0, Beats.wave(age, 80, 4) * Beats.settled(age, 7), 0, 0);
            case SHADE_CURL -> CURL.at(age);
            case SHADE_HERON -> HERON.at(age);
            case SHADE_JAB -> JAB.at(age);
            case SHADE_CROSS -> CROSS.at(age);
            case SHADE_LIFT -> LIFT.at(age);
            case SHADE_SCYTHE -> SCYTHE.at(age);
            case SHADE_DUCK -> DUCK.at(age);
            case SHADE_UPPERCUT -> UPPERCUT.at(age);
            case SHADE_TURNABOUT -> TURNABOUT.at(age);
            case SHADE_SHADOWLESS -> SHADOWLESS.at(age);
            case SHADE_SIT_UP -> SIT_UP.at(age);
            case SHADE_STAMP -> STAMP.at(age);
            case SHADE_PICK -> PICK.at(age);
            case SHADE_AHEAD -> AHEAD.at(age).sway(Beats.wave(age, 70, .8) * Beats.settled(age, 8), 0, 0, 0, 0);
            case SHADE_BECKON -> BECKON.at(age);
            case SHADE_COVER_FRIEND -> COVER_FRIEND.at(age);
            case SHADE_LOW_SUN -> LOW_SUN.at(age);
            case SHADE_LOW_SUN_SHUT -> LOW_SUN_SHUT.at(age);
            case SHADE_CUT -> CUT.at(age);
            case SHADE_FALLS -> FALLS.at(age);
            case SHADE_WALKS_AWAY -> WALKS_AWAY.at(age);
            case SHADE_CUP -> CUP.at(age);
            case SHADE_OPEN_HANDS -> OPEN_HANDS.at(age);
            case SHADE_GOOD_NIGHT -> GOOD_NIGHT.at(age);
            case SHADE_AWAKEN -> AWAKEN.at(age).sway(age < ShadeWakes.DROPS ? Beats.wave(age, 3.4F, .1 + .7 * Beats.between(age, 0, ShadeWakes.DROPS)) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
