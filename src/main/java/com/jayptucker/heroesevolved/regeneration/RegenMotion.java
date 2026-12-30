package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How somebody moves who stopped flinching a long time ago: they put the part they can spare in the way, go with it when it lands, and
 * then hit you with whatever it left. Four families: <b>the offer</b>, one part goes forward to meet it, a forearm, a shoulder, a shin,
 * and the head stays up, looking at you; <b>the give</b>, it lands and they go with it, all the way down to the back foot; <b>the
 * knit</b>, drawn in round the wound, elbows tight, one shudder, and then the hand opens and turns over; and <b>the swing</b>, from much
 * too far back, with everything, and no thought about what comes after. They never cover their face, and they never jump out of the way.
 * The arms are {@code client/RegenPoses}', on the same beats.
 */
public final class RegenMotion {
    /** A blow of the fighting style is through by here: it lands on the press. */
    public static final float ARRIVED = 1.5F;
    public static final float BUTTED = 1;
    /** Payback: gathered until here, through by here. A finisher's blow lands three ticks after it is shown. */
    public static final float PULLED = 1.4F, FLUNG = RegenGeometry.HIT;
    /** Shut: round it until the first, open again by the second. */
    public static final float CLOSING = 3, CLOSED = 6;
    /** Drawing a friend's wound in: a palm on it until here, and it's theirs by here. */
    public static final float DRAWN_FROM = 2, DRAWN = 9;
    /** The awakening: dying until here (the awakening's charge, in ticks), then it closes. */
    public static final int AWAKENED = 50;

    /** Weight on the back foot, one arm hanging. Where the fighting comes back to: they aren't guarding anything. */
    private static final BodyPose READY = BodyPose.torso(3, 10, 0).hips(-.2, -.4).stand(1.5, -3, 1.5, 3).head(0, .1);
    private static final BodyPose EASY = BodyPose.torso(0, 4, 0).stand(1.5, -1.5, 1.5, 2);

    // ---- The knit
    /** Round it, tight, one shudder; then up through it, and look at that. */
    private static final Beats MEND = Beats
            .from(BodyPose.torso(20, -10, -8).hips(0, -.4).stand(2, -2.5, 2, 2.5).head(16, .4))
            .to(1.5F, BodyPose.torso(33, -16, -11).hips(-.3, -.8).stand(2.4, -2.5, 2.4, 2.5).head(24, .5), Ease.SNAP).hold(CLOSING)
            .to(CLOSED, BodyPose.torso(-13, 10, 3).hips(.2, .4).lift(.5).stand(2.5, -3, 2.5, 3).head(-4, .2), Ease.SNAP)
            .to(14, EASY.head(10, .4), Ease.SMOOTH);
    /** It goes on closing, and so do they. */
    private static final Beats KNITTING = Beats
            .from(BodyPose.torso(8, 0, 0).head(8, .2))
            .to(4, BodyPose.torso(17, -14, -7).hips(-.2, 0).head(16, .5), Ease.SMOOTH);
    /** One forearm, held up in the other hand and squeezed. */
    private static final Beats KNIT_ARM = Beats
            .from(BodyPose.torso(-8, 24, 2).hips(-.2, -1).stand(1.6, -3.5, 1.6, 4).head(8, .3))
            .to(3, BodyPose.torso(12, 14, -3).hips(0, -.6).stand(2, -3, 2, 3.4).head(16, .4), Ease.SNAP).hold(5)
            .to(13, BodyPose.torso(-3, 14, 0).stand(1.6, -2.5, 1.6, 3).head(6, .4), Ease.SMOOTH);
    /** All of it squeezed out from the middle: down round it, and flung open at the chest. */
    private static final Beats PUSH_OUT = Beats
            .from(BodyPose.torso(24, 0, 0).stand(3, -2.5, 3, 2.5).head(18, .4))
            .to(3, BodyPose.torso(40, 4, 0).hips(0, -.8).stand(3.6, -2.5, 3.6, 2.5).head(26, .5), Ease.SMOOTH)
            .to(5, BodyPose.torso(-22, 0, 0).hips(0, .6).lift(.8).stand(3.6, -3, 3.6, 3).head(-16, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(-14, 2, 0).stand(3.2, -3, 3.2, 3).head(-8, .1), Ease.SMOOTH)
            .to(16, EASY, Ease.SMOOTH);
    /** Sunk, and clenched, while all of it comes up at once: the one shape of theirs that shakes. */
    private static final Beats HARDEN = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -.3).stand(3, -3, 3, 3).head(14, .3))
            .to(6, BodyPose.torso(34, 0, 0).hips(0, -.8).stand(4.6, -3, 4.6, 3).head(20, .4), Ease.SMOOTH)
            .to(9, BodyPose.torso(-16, 0, 0).lift(1).stand(4.2, -3, 4.2, 3).head(-12, .1), Ease.SNAP)
            .to(20, BodyPose.torso(-4, 0, 0).stand(3, -3, 3, 3).head(-2, .1), Ease.SMOOTH);

    // ---- The hand that gives it
    /** A step in, and an open palm with something in it. */
    private static final Beats OFFER = Beats
            .from(BodyPose.torso(7, 12, 3).hips(0, .5).stand(1.2, -4.5, 1.2, 4).head(4, .1).aim(1, 0))
            .to(2.5F, BodyPose.torso(15, 26, 6).hips(.2, 1.8).stand(1, -7, 1, 6).head(4, .15).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(11, 24, 5).hips(.1, 1.2).stand(1, -6.5, 1, 5.6).head(4, .15).aim(1, 0), Ease.SMOOTH)
            .to(16, EASY, Ease.SMOOTH);
    /** The same, for as long as it runs: a little lower for every bit of it they've lost. */
    private static final Beats STREAM = Beats
            .from(BodyPose.torso(14, 24, 5).hips(.2, 1.4).stand(1, -6.5, 1, 5.6).head(6, .15).aim(1, 0))
            .to(40, BodyPose.torso(24, 20, 8).hips(.2, .4).stand(1.6, -6.5, 1.8, 5.6).head(12, .3).aim(1, 0), Ease.SMOOTH);
    /** A fist held out over it, and wrung. */
    private static final Beats BOTTLE = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.8, -2, 1.8, 2).head(14, .3))
            .to(4, BodyPose.torso(17, -8, -4).hips(-.2, -.2).stand(2, -2.4, 2, 2.4).head(24, .5), Ease.SMOOTH).hold(10)
            .to(16, EASY, Ease.SMOOTH);
    /** Wound across, and flicked out of the hand, wherever it goes. */
    private static final Beats FLING = Beats
            .from(BodyPose.torso(6, -30, -5).hips(-.6, -.4).stand(1.8, -4, 1.8, 3.4))
            .to(2.5F, BodyPose.torso(12, 32, 8).hips(.7, .9).stand(1.6, -5.6, 1.6, 4.6).head(-2, .2), Ease.SNAP)
            .to(6, BodyPose.torso(8, 40, 6).hips(.6, .6).stand(1.6, -5, 1.6, 4.2), Ease.SMOOTH)
            .to(13, EASY, Ease.SMOOTH);
    /** A wrist, and no more: from the hip up into their face. */
    private static final Beats EYES = Beats
            .from(BodyPose.torso(4, -14, -4).hips(-.2, -.8).stand(1.4, -3.5, 1.4, 3.6).aim(1, 0))
            .to(1.5F, BodyPose.torso(3, 26, 3).hips(.2, .8).stand(1.2, -5, 1.2, 4.6).head(-4, .1).aim(1, 0), Ease.SNAP)
            .to(12, READY, Ease.SMOOTH);
    /** Out to the side, open, going past. The legs are running. */
    private static final Beats SLAP = Beats
            .from(BodyPose.torso(8, 0, 0))
            .to(3, BodyPose.torso(10, 22, 9).hips(.6, .4).head(-4, .2), Ease.SNAP);
    /** Both arms round all of them, wherever they are, and drawn in. */
    private static final Beats EMBRACE = Beats
            .from(BodyPose.torso(-14, 0, 0).lift(.4).stand(2.4, -3, 2.4, 3).head(-10, .1))
            .to(4, BodyPose.torso(-10, 0, 0).stand(2.6, -3, 2.6, 3).head(-6, .1), Ease.SMOOTH)
            .to(10, BodyPose.torso(23, -6, -2).hips(0, -.5).stand(2.8, -3, 2.8, 3).head(16, .4), Ease.SMOOTH);
    /** A palm on it until it's theirs, and then they've got it, and it hurts. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(14, 24, 5).hips(.2, 1.4).stand(1, -6, 1, 5).aim(1, 0)).hold(DRAWN_FROM)
            .to(DRAWN, BodyPose.torso(28, -8, -9).hips(-.3, -1.2).stand(2, -4, 2, 3.6).head(20, .5), Ease.SMOOTH)
            .to(16, READY, Ease.SMOOTH);
    /** Two fingers on their chest, and everything behind them: be alive. */
    private static final Beats INJECT = Beats
            .from(BodyPose.torso(6, -16, -3).hips(0, -.4).stand(1, -4.5, 1, 4).aim(1, 0))
            .to(2, BodyPose.torso(27, 32, 8).hips(.3, 2.4).stand(.8, -8, .8, 7).head(2, .2).aim(1, 0), Ease.DRIVE)
            .hold(5).to(14, BodyPose.torso(8, 14, 3).stand(1.4, -4, 1.4, 4), Ease.SMOOTH);
    /** A palm laid on whoever did it. No hurry at all. */
    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(-8, 20, 2).hips(-.2, -1.2).stand(1.6, -4, 1.6, 4.4).aim(1, 0))
            .to(3, BodyPose.torso(12, 27, 4).hips(.2, 1.4).stand(1, -6, 1.1, 5).head(8, .15).aim(1, 0), Ease.SMOOTH).hold(8)
            .to(15, READY, Ease.SMOOTH);

    // ---- The offer
    /** Feet in the ground, down behind both arms. Try it. */
    private static final Beats BRACE = Beats
            .from(BodyPose.torso(10, 0, 0).stand(2.4, -5, 2.4, 5))
            .to(4, BodyPose.torso(24, 12, 0).hips(0, 1).stand(2.6, -8, 2.6, 7.6).head(-12, .1), Ease.SMOOTH);
    /** Come on, then. */
    private static final Beats STAND = Beats
            .from(BodyPose.torso(-4, 0, 0).stand(2.4, -3, 2.4, 3))
            .to(5, BodyPose.torso(-17, 0, 0).hips(0, .5).lift(.4).stand(3.4, -3, 3.4, 3).head(-8, .1), Ease.SMOOTH);
    private static final Beats DEFY = Beats
            .from(BodyPose.torso(-6, -8, 0).stand(2.4, -3, 2.4, 3))
            .to(4, BodyPose.torso(-14, 12, 0).hips(0, .6).stand(3, -3.5, 3, 3.5).head(-8, .1), Ease.SMOOTH);
    /** The part they've picked goes out to meet it, and then they go with it. The left arm; the right is this turned about. */
    private static final Beats GUARD_LEFT = Beats
            .from(BodyPose.torso(10, -34, -4).hips(-.3, 1.2).stand(1.2, 4.5, 1.2, -5).head(0, .1).aim(0, 1))
            .to(2, BodyPose.torso(14, -40, -6).hips(-.4, 1.6).stand(1.2, 5, 1.2, -6).head(2, .1).aim(0, 1), Ease.SNAP)
            .to(8, BodyPose.torso(-12, -28, 5).hips(.4, -1.8).stand(1.4, 5, 1.4, -6).head(8, .1).aim(0, 1), Ease.SMOOTH)
            .to(15, READY, Ease.SMOOTH);
    /** The shin, up. On the other leg, leaned back from it. */
    private static final Beats GUARD_LEG = Beats
            .from(BodyPose.torso(-6, 16, 0).hips(-.6, -1).stand(1, -4, 1, 1.4))
            .to(2, BodyPose.torso(-15, 22, -4).hips(-.8, -1.6).stand(1, -5, 1.2, 1.4).head(10, .1), Ease.SNAP).hold(6)
            .to(14, READY, Ease.SMOOTH);
    /** The chest. Arms out of the way of it. */
    private static final Beats GUARD = Beats
            .from(BodyPose.torso(-10, 0, 0).hips(0, .8).stand(2, -3.5, 2, 3.5).head(4, .1))
            .to(2, BodyPose.torso(-18, 0, 0).hips(0, 1.4).stand(2.2, -4.5, 2.2, 4).head(6, 0), Ease.SNAP)
            .to(8, BodyPose.torso(12, 0, 0).hips(0, -1.6).stand(2.2, -4.5, 2.2, 5).head(6, .3), Ease.SMOOTH)
            .to(15, READY, Ease.SMOOTH);

    // ---- The give
    /** Nothing's held up. It just goes. */
    private static final BodyPose LIMP = BodyPose.torso(26, 8, 14).head(30, .7);
    /** Torn out of it: the body first, and then what was holding it. */
    private static final Beats LOOSE = Beats
            .from(BodyPose.torso(34, -34, -12).hips(-.8, -.4).head(18, .4))
            .to(2.5F, BodyPose.torso(-10, 38, 14).hips(1.2, 1.6).head(-6, .2), Ease.DRIVE)
            .to(13, BodyPose.torso(6, 6, 0), Ease.SMOOTH);
    /** The knees, and then all of it. */
    private static final Beats DROP = Beats
            .from(BodyPose.torso(-12, 10, 8).stand(2, -3, 2, 3).head(-14, .1))
            .to(4, BodyPose.torso(4, 6, 6).stand(2, -4, 2, 5).head(-8, .2), Ease.DRIVE);
    /** How far over they've gone: flat on their face, once it's {@link #FELL}. */
    public static final float FELL = 5;
    public static float fallen(float age) { float k = Math.clamp(age / FELL, 0, 1); return k * k; }
    /** Arms up under them, knees soft; and all their weight goes to the ground through it. */
    private static final Beats CATCH = Beats
            .from(BodyPose.torso(-8, 0, 0).stand(2.6, -3, 2.6, 3).head(-26, .1))
            .to(4, BodyPose.torso(-15, 0, 0).lift(.5).stand(3.2, -3.4, 3.2, 3.4).head(-34, .1), Ease.SMOOTH);
    /** Off the edge, and no opinion about it. The legs are the fall's. */
    private static final BodyPose LEAP = BodyPose.torso(-24, 0, 0).head(-6, .2);
    /** They've landed, and it broke something. It's all right. Give it a moment. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(58, 22, 12).hips(0, .4).stand(3, -8, 2.6, 7.6).head(20, .5)).hold(3)
            .to(8, BodyPose.torso(34, 14, 8).hips(0, 0).stand(2.6, -6, 2.4, 6).head(-8, .2), Ease.SMOOTH)
            .to(15, BodyPose.torso(-4, 4, 0).stand(2.2, -3, 2.2, 3).head(-4, .1), Ease.SMOOTH);
    /** One hand down, one foot under them, and up: they never look at the floor. */
    private static final Beats RISE = Beats
            .from(BodyPose.torso(62, 24, 14).stand(3, -8, 3, 8).head(-28, .1))
            .to(5, BodyPose.torso(36, 14, 6).stand(2.6, -6, 2.4, 6).head(-22, .1), Ease.SMOOTH)
            .to(9, BodyPose.torso(-9, 0, 0).lift(.4).stand(2.4, -3.5, 2.4, 3.5).head(-4, .1), Ease.SMOOTH)
            .to(14, EASY, Ease.SMOOTH);
    /** Kneeling over them, straight arms, and the hips push. */
    private static final BodyPose COMPRESS = BodyPose.torso(56, 0, 0).stand(3, -6, 3, 6).head(12, .4).aim(1, 1);
    /** An arm off at the shoulder, bent double round it, and put down like something they won't need. */
    private static final Beats LEAVE = Beats
            .from(BodyPose.torso(22, 30, 10).hips(.2, -.4).stand(2, -4, 2, 4).head(14, .4))
            .to(2, BodyPose.torso(12, -36, -14).hips(-.6, -.8).stand(2.4, -4.6, 2.4, 4).head(8, .2), Ease.DRIVE)
            .to(7, BodyPose.torso(48, -16, -8).hips(-.2, .4).stand(2.6, -6, 2.6, 5.6).head(10, .3), Ease.SMOOTH)
            .to(14, READY, Ease.SMOOTH);

    // ---- The swing
    /** One thump on the chest, chin up. */
    private static final Beats PUMP = Beats
            .from(BodyPose.torso(16, -12, -3).stand(2, -3, 2, 3).head(12, .3))
            .to(2, BodyPose.torso(-16, 8, 2).hips(0, .6).lift(.9).stand(2.8, -3, 2.8, 3).head(-12, 0), Ease.SNAP)
            .to(14, BodyPose.torso(-4, 4, 0).stand(2, -3, 2, 3).head(-2, .1), Ease.SMOOTH);
    /** What grew on that arm, put into somebody: elbow back past the hip, and through to the far side. */
    private static final Beats STRIKE = Beats
            .from(BodyPose.torso(-10, -42, -9).hips(-.6, -1.6).stand(1.4, -5, 1.4, 4.6).head(4, .1))
            .to(1.2F, BodyPose.torso(-13, -48, -11).hips(-.7, -1.9).stand(1.4, -5, 1.4, 4.6).head(6, .1), Ease.SMOOTH)
            .to(RegenGeometry.HIT, BodyPose.torso(23, 38, 11).hips(.6, 2.4).stand(1, -7.4, 1, 6.4).head(-2, .15).aim(1, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(30, 54, 14).hips(.7, 2).stand(1, -7, 1, 6).head(6, .3), Ease.SMOOTH)
            .to(13, READY, Ease.SMOOTH);
    /** The leg: the hip turns over, and the body lies back away from it. */
    private static final Beats KICK = Beats
            .from(BodyPose.torso(8, -26, -4).hips(-.4, -.8).stand(1, 3, 1, -2))
            .to(1.2F, BodyPose.torso(2, -14, -4).hips(-.6, -.4).stand(1, 0, 1, -2), Ease.SMOOTH)
            .to(RegenGeometry.HIT, BodyPose.torso(-24, 34, -10).hips(-.4, 1.8).stand(1, -4, 1.2, -1.4).head(16, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(-16, 26, -7).hips(-.3, 1.2).stand(1, -3, 1.2, 0).head(10, .1), Ease.SMOOTH)
            .to(13, READY, Ease.SMOOTH);
    /** All of the chest, off both feet. */
    private static final Beats BARGE = Beats
            .from(BodyPose.torso(14, -10, 0).hips(0, -2).stand(1.4, -4, 1.4, 4).head(8, .2))
            .to(1.2F, BodyPose.torso(18, -16, -4).hips(0, -2.4).stand(1.4, -4, 1.4, 4).head(10, .2), Ease.SMOOTH)
            .to(RegenGeometry.HIT, BodyPose.torso(-6, 20, 7).hips(.4, 3.4).lift(.6).stand(1.2, -7.4, 1.2, 7).head(-6, .1), Ease.DRIVE)
            .to(7, BodyPose.torso(12, 24, 6).hips(.2, 2).stand(1.2, -6, 1.2, 6), Ease.SMOOTH).to(13, READY, Ease.SMOOTH);
    /** Head down and one shoulder in front of it. The legs are running. */
    private static final Beats CHARGE = Beats
            .from(BodyPose.torso(12, 10, 0).head(-6, .1))
            .to(2.5F, BodyPose.torso(31, 42, 10).hips(.8, 1.4).head(-14, .2), Ease.SNAP);
    /** From much too far back, with everything they've got, and it swings them right round after it. */
    private static final Beats HAYMAKER = Beats
            .from(BodyPose.torso(-16, -46, -12).hips(-.6, -1.8).stand(1.5, -5, 1.5, 4.4).head(6, .1).aim(1, 0))
            .to(ARRIVED, BodyPose.torso(26, 40, 12).hips(.6, 2.6).stand(1, -7.6, 1, 6.6).head(-2, .2).aim(1, 0), Ease.DRIVE)
            .to(5, BodyPose.torso(38, 62, 16).hips(.8, 2.2).stand(1.2, -7, 1.2, 6).head(10, .3), Ease.SMOOTH)
            .to(12, READY, Ease.SMOOTH);
    private static final Beats HOOK = Beats
            .from(BodyPose.torso(-6, 34, 8).hips(.4, -.6).stand(1.2, -4.5, 1.2, 4))
            .to(ARRIVED, BodyPose.torso(16, -38, -10).hips(-.7, 1.4).stand(1.2, -5, 1.2, 5).head(-2, .1).aim(0, 1), Ease.DRIVE)
            .to(4.5F, BodyPose.torso(20, -50, -10).hips(-.7, 1).stand(1.2, -5, 1.2, 5), Ease.SMOOTH)
            .to(10, READY, Ease.SMOOTH);
    /** The part of them with the least in it to break. */
    private static final Beats HEADBUTT = Beats
            .from(BodyPose.torso(-24, 0, 0).hips(0, -1.4).stand(1.6, -4, 1.6, 3.4).head(-14, .1))
            .to(BUTTED, BodyPose.torso(26, 0, 0).hips(0, 2.6).stand(1.2, -7, 1.2, 6).head(26, .6), Ease.DRIVE).hold(3)
            .to(5, BodyPose.torso(10, 0, 0).hips(0, 1).stand(1.2, -6, 1.2, 5).head(-4, .3), Ease.SMOOTH)
            .to(11, READY, Ease.SMOOTH);
    private static final Beats TACKLE = Beats
            .from(BodyPose.torso(18, 14, 0).head(-8, .1))
            .to(ARRIVED, BodyPose.torso(42, 46, 12).hips(.8, 1.8).head(-18, .2), Ease.SNAP).hold(7)
            .to(12, BodyPose.torso(8, 6, 0), Ease.SMOOTH);
    /** The knee up to the chest, and down with all of them on it. */
    private static final Beats STAMP = Beats
            .from(BodyPose.torso(-14, 8, -8).hips(-.8, -.6).lift(1).stand(1.4, -3, 1.4, 1).head(12, .2))
            .to(ARRIVED, BodyPose.torso(26, 12, 4).hips(.4, .6).stand(2.6, -4.4, 2.4, 4).head(12, .3), Ease.DRIVE)
            .to(5, BodyPose.torso(16, 8, 2).stand(2.4, -4, 2.4, 4).head(8, .2), Ease.SMOOTH)
            .to(12, READY, Ease.SMOOTH);
    /** It was owed. */
    private static final Beats PAYBACK = Beats
            .from(BodyPose.torso(-20, -40, -10).hips(-.6, -1.8).stand(1.6, -5, 1.6, 4.4).head(6, .1).aim(1, 0))
            .to(PULLED, BodyPose.torso(-24, -52, -13).hips(-.8, -2.2).stand(1.6, -5, 1.6, 4.4).head(8, .1).aim(1, 0), Ease.SMOOTH)
            .to(FLUNG, BodyPose.torso(30, 42, 13).hips(.6, 3).stand(1, -8, 1, 7).head(-4, .2).aim(1, 0), Ease.DRIVE)
            .to(7, BodyPose.torso(40, 66, 17).hips(.8, 2.4).stand(1.2, -7, 1.2, 6).head(10, .3), Ease.SMOOTH)
            .to(15, READY, Ease.SMOOTH);
    /** Snapped off, and thrown overarm while it's still theirs. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-10, -36, -7).hips(-.4, -1).stand(1.4, -5, 1.4, 4).aim(1, 0)).hold(1)
            .to(3, BodyPose.torso(18, 34, 8).hips(.4, 1.8).stand(1, -6.8, 1, 5.6).head(-4, .1).aim(1, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(26, 46, 10).hips(.4, 1.4).stand(1, -6, 1, 5), Ease.SMOOTH).to(13, READY, Ease.SMOOTH);
    /** Shut round all of it, and let go of. */
    private static final Beats BURSTS = Beats
            .from(BodyPose.torso(30, -8, -2).hips(0, -.6).stand(3.4, -3, 3.4, 3).head(20, .4)).hold(1)
            .to(3, BodyPose.torso(-24, 0, 0).hips(0, .6).lift(1.2).stand(3.8, -3.4, 3.8, 3.4).head(-16, 0), Ease.SNAP)
            .to(8, BodyPose.torso(-15, 0, 0).lift(.4).stand(3.4, -3, 3.4, 3).head(-8, .1), Ease.SMOOTH).to(16, EASY, Ease.SMOOTH);

    /** Doubled over it, and sinking, and it's really no good; then it isn't there, and they stand up and look for it. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(18, -10, -8).stand(1.6, -3, 1.6, 2).head(16, .4))
            .to(22, BodyPose.torso(34, -16, -12).hips(-.6, -.4).stand(2.4, -3.6, 2.2, 3).head(24, .5), Ease.SMOOTH)
            .to(AWAKENED - 5, BodyPose.torso(60, -14, -16).hips(-.8, -.2).stand(3.6, -6.4, 3, 6).head(30, .6), Ease.SMOOTH).hold(AWAKENED)
            .to(AWAKENED + 2.5F, BodyPose.torso(-22, 0, 0).hips(0, .4).lift(1.3).stand(3, -3, 3, 3).head(-20, 0), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-10, 4, 0).stand(2.6, -3, 2.6, 3).head(-8, .1), Ease.SMOOTH)
            .to(AWAKENED + 24, BodyPose.torso(11, 10, 0).stand(2, -2.4, 2, 2.4).head(26, .7), Ease.SMOOTH)
            .to(AWAKENED + 38, EASY, Ease.SMOOTH);

    private RegenMotion() {}

    /** How far their hands have pushed down on a friend's chest, 0 to 1. A push every half second. */
    public static float pressed(float age) { return Math.abs((float) Math.sin(age * Math.PI / 10)); }
    /** One shudder, going away. */
    private static float shudder(float age, float from, float size) { return age < from ? 0 : (float) Beats.wave(age, 2.2F, size) * Math.max(0, 1 - (age - from) / 5); }

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case REGEN_MEND -> MEND.at(age).sway(age < CLOSING ? Beats.wave(age, 2, 1.6) : 0, 0, 0, 0, 0);
            case REGEN_KNITTING -> KNITTING.at(age).sway(Beats.wave(age, 20, 2) + Beats.wave(age, 2.6F, .5), 0, 0, 0, 0);
            case REGEN_KNIT_ARM -> KNIT_ARM.at(age).sway(shudder(age, 2, 2), 0, 0, 0, 0);
            case REGEN_PUSH_OUT -> PUSH_OUT.at(age).sway(age < 4 ? Beats.wave(age, 2, 1.4) : 0, 0, 0, 0, 0);
            case REGEN_HARDEN -> HARDEN.at(age).sway(age < 8 ? Beats.wave(age, 2.2F, 1.6) : 0, 0, age < 8 ? Beats.wave(age, 3.1F, 1) : 0, 0, 0);
            case REGEN_OFFER -> OFFER.at(age);
            case REGEN_STREAM -> STREAM.at(age).sway(Beats.wave(age, 22, 1.2) * Beats.settled(age, 2), 0, 0, 0, 0);
            case REGEN_BOTTLE -> BOTTLE.at(age).sway(age > 3 && age < 11 ? Beats.wave(age, 2.4F, .7) : 0, 0, 0, 0, 0);
            case REGEN_FLING -> FLING.at(age);
            case REGEN_EYES -> EYES.at(age);
            case REGEN_SLAP -> SLAP.at(age);
            case REGEN_EMBRACE -> EMBRACE.at(age).sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, 10), 0, 0, 0, 0);
            case REGEN_DRAW -> DRAW.at(age).sway(shudder(age, DRAWN - 1, 2), 0, 0, 0, 0);
            case REGEN_INJECT -> INJECT.at(age);
            case REGEN_TOUCH -> TOUCH.at(age);
            case REGEN_BRACE -> BRACE.at(age).sway(Beats.wave(age, 26, 1.2) * Beats.settled(age, 4), 0, 0, 0, Beats.wave(age, 7, .2) * Beats.settled(age, 4));
            case REGEN_STAND -> STAND.at(age).sway(Beats.wave(age, 22, 2) * Beats.settled(age, 5), 0, 0, 0, 0);
            case REGEN_DEFY -> DEFY.at(age).sway(Beats.wave(age, 22, 1.5) * Beats.settled(age, 4), 0, 0, 0, 0);
            case REGEN_GUARD_LEFT -> GUARD_LEFT.at(age);
            case REGEN_GUARD_RIGHT -> GUARD_LEFT.at(age).mirrored();
            case REGEN_GUARD_LEG -> GUARD_LEG.at(age);
            case REGEN_GUARD -> GUARD.at(age);
            case REGEN_LIMP -> LIMP.sway(Beats.wave(age, 13, 5), Beats.wave(age, 17, 8), Beats.wave(age, 11, 6), 0, 0);
            case REGEN_LOOSE -> LOOSE.at(age);
            case REGEN_DROP -> DROP.at(age);
            case REGEN_CATCH -> CATCH.at(age).sway(Beats.wave(age, 18, 1.2) * Beats.settled(age, 4), 0, 0, 0, 0);
            case REGEN_LEAP -> LEAP.sway(Beats.wave(age, 24, 2), 0, Beats.wave(age, 31, 2), 0, 0);
            case REGEN_LAND -> LAND.at(age);
            case REGEN_RISE -> RISE.at(age);
            case REGEN_COMPRESS -> COMPRESS.sway(6 * pressed(age), 0, 0, 0, .6 * pressed(age));
            case REGEN_LEAVE -> LEAVE.at(age);
            case REGEN_PUMP -> PUMP.at(age);
            case REGEN_STRIKE -> STRIKE.at(age);
            case REGEN_STRIKE_LEFT -> STRIKE.at(age).mirrored();
            case REGEN_KICK -> KICK.at(age);
            case REGEN_BARGE -> BARGE.at(age);
            case REGEN_CHARGE -> CHARGE.at(age).sway(Beats.wave(age, 5, 1.4) * Beats.settled(age, 2), 0, 0, 0, 0);
            case REGEN_HAYMAKER -> HAYMAKER.at(age);
            case REGEN_HOOK -> HOOK.at(age);
            case REGEN_HEADBUTT -> HEADBUTT.at(age);
            case REGEN_TACKLE -> TACKLE.at(age);
            case REGEN_STAMP -> STAMP.at(age);
            case REGEN_PAYBACK -> PAYBACK.at(age);
            case REGEN_THROW -> THROW.at(age);
            case REGEN_BURSTS -> BURSTS.at(age);
            case REGEN_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3, .4 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
