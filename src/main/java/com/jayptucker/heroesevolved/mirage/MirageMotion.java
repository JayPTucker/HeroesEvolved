package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * How a Mirage's body moves: somebody telling a story to a room. One arm goes wide and everybody looks where it went; the
 * face stays straight; and when it is time to be believed there is a clap. The open hand leads and the head goes with it
 * (or, better, away from it), the weight sits back on one hip, and nothing is ever strained at: there is nothing there to
 * strain at. Four families. <b>The show</b> (wolves, herds, giants): from across the body to flung open, and held there to
 * be looked at. <b>The look</b> (hush, over there, him): the head and the hand point two different ways. <b>The mime</b>
 * (walls, houses, doors, pits): flat palms on something that isn't there, and the body believes in it. <b>The clap</b>: arms
 * wide, together, and kept together until it lands. Arms: {@code client/MiragePoses}.
 */
public final class MirageMotion {
    /** The awakening's charge: something comes, and doesn't get there. They look on the release. */
    public static final int AWAKENED = 36;
    /** The awakening: the arms are up by here; then, after the release, the hand is on it, and through it. */
    public static final float COVERED = 3, TOUCHES = AWAKENED + 17, THROUGH = AWAKENED + 23;
    /** The show: flung open by here, and held there to here. */
    public static final float OUT = 2.5F, SHOW_ENDS = 10;
    /** The clap: together, and let open once it has had its blow. */
    public static final float CLAPPED = 1.6F, OPENS = SHADOW + 1;
    /** Misdirection: the hand that isn't there is out by here, the one that is by here; and the hammer that isn't, up and down. */
    public static final float FEINTED = 1, STRUCK = 2.6F, HAMMER_UP = 3, HAMMER_DOWN = 6;

    private MirageMotion() {}

    // ---- The show

    private static final Beats SHOW = Beats
            .from(BodyPose.torso(10, -26, -6).hips(.5, -.4).stand(1.4, 3.5, 1.4, -4).head(2, .1))
            .to(OUT, BodyPose.torso(-9, 30, 6).hips(-.7, -1.1).stand(2, 4, 2, -5).head(-3, .25), Ease.SNAP)
            .to(SHOW_ENDS, BodyPose.torso(-7, 27, 5).hips(-.6, -1).stand(2, 4, 2, -5).head(-3, .2), Ease.SMOOTH)
            .to(16, BodyPose.torso(1, 8, 1).stand(1, 2.4, 1, -3), Ease.SMOOTH);
    /** Out of the sky: over and behind the head with one arm, and the whole of them follows it across. */
    private static final Beats SKY = Beats
            .from(BodyPose.torso(-20, -24, -8).hips(.3, -1).stand(1.8, 4, 1.8, -4).head(-20, .1))
            .to(6, BodyPose.torso(8, 24, 8).hips(-.3, .8).stand(1.8, 4, 1.8, -4.6).head(-14, .1), Ease.DRIVE)
            .to(11, BodyPose.torso(12, 30, 9).hips(-.4, 1).stand(1.8, 4, 1.8, -4.6).head(-6, .1), Ease.SMOOTH)
            .to(18, BodyPose.torso(2, 8, 2).stand(1, 2.4, 1, -3), Ease.SMOOTH);
    /** Running, and not alone: the legs are the run's. */
    private static final Beats HERD = Beats
            .from(BodyPose.torso(16, 0, 0).hips(0, 1).head(-8, 0))
            .to(3, BodyPose.torso(5, 0, 0).hips(0, 1).head(-6, 0), Ease.SNAP)
            .to(14, BodyPose.torso(9, 0, 0).hips(0, 1).head(-6, 0), Ease.SMOOTH)
            .to(20, BodyPose.torso(8, 0, 0).head(-4, 0), Ease.SMOOTH);
    /** This tall: from a hand held over their own boots to as high as the arm goes, and up on their toes after it. */
    private static final Beats TALL = Beats
            .from(BodyPose.torso(36, 14, 10).hips(.4, -.6).stand(2.4, -3, 2.4, 3.6).head(-14, .1))
            .to(1.5F, BodyPose.torso(33, 14, 10).hips(.4, -.6).stand(2.4, -3, 2.4, 3.6).head(-14, .1), Ease.SMOOTH)
            .to(6, BodyPose.torso(-13, -6, -9).hips(-.6, 0).lift(1.5).stand(1.2, -2, 1.2, 2.4).head(-20, .1), Ease.SNAP)
            .to(11, BodyPose.torso(-11, -6, -9).hips(-.6, 0).lift(1.2).stand(1.2, -2, 1.2, 2.4).head(-20, .1), Ease.SMOOTH)
            .to(18, BodyPose.torso(0, 4, 0).stand(1, -2, 1, 2.4), Ease.SMOOTH);
    /** Held: a sheepdog's man, leaning the way it goes. */
    private static final Beats DRIVE = Beats
            .from(BodyPose.torso(-6, 22, 5).hips(-.5, -.8).stand(1.8, -4.5, 1.8, 4).aim(1, 0))
            .to(5, BodyPose.torso(8, 20, 6).hips(-.4, .9).stand(1.8, -5, 1.8, 4.6).head(-3, .1).aim(1, 0), Ease.SMOOTH);
    /** Held: something very big by one finger, and it comes along. */
    private static final Beats LEAD = Beats
            .from(BodyPose.torso(-8, -10, -8).hips(-.5, 0).head(-16, .1))
            .to(6, BodyPose.torso(3, -14, -10).hips(-.8, .4).head(-4, .1), Ease.SMOOTH);

    // ---- The look

    /** A finger to the lips, a shoulder up, and eyes somewhere else. */
    private static final Beats HUSH = Beats
            .from(BodyPose.torso(8, 6, 2).stand(1.4, -3, 1.4, 3.4))
            .to(3, BodyPose.torso(20, 30, 8).hips(.4, -.8).stand(2, -3.6, 2, 4).head(6, .55), Ease.SNAP)
            .to(9, BodyPose.torso(19, 26, 7).hips(.4, -.8).stand(2, -3.6, 2, 4).head(6, .5), Ease.SMOOTH)
            .to(14, BodyPose.torso(4, 6, 1).stand(1, -2, 1, 2.4), Ease.SMOOTH);
    /** Him: the arm says so, and the rest of them has nothing to do with it. */
    private static final Beats POINT = Beats
            .from(BodyPose.torso(2, 18, 2).hips(-.3, 0).stand(1.2, -3.4, 1.2, 3.4).aim(1, 0))
            .to(2, BodyPose.torso(-8, 44, 9).hips(-1.2, -1.2).stand(1.8, -4, 2.2, 4).head(4, .7).aim(1, 0), Ease.SNAP)
            .to(9, BodyPose.torso(-7, 41, 8).hips(-1.1, -1.1).stand(1.8, -4, 2.2, 4).head(4, .65).aim(1, 0), Ease.SMOOTH)
            .to(15, BodyPose.torso(1, 10, 1).stand(1, -2.4, 1, 2.6).aim(.4, 0), Ease.SMOOTH);
    /** Those two: both ways at once, out of a shrug. */
    private static final Beats BOTH = Beats
            .from(BodyPose.torso(16, 0, 0).hips(0, -.4).stand(1.8, -2, 1.8, 2.4).head(8, .2))
            .to(2.5F, BodyPose.torso(-8, 0, 0).hips(0, -.8).stand(2.4, -2, 2.4, 2.4).head(2, .1), Ease.SNAP)
            .to(9, BodyPose.torso(-6, 0, 0).hips(0, -.7).stand(2.4, -2, 2.4, 2.4).head(2, .1), Ease.SMOOTH)
            .to(15, BodyPose.torso(1, 0, 0).stand(1.2, -2, 1.2, 2.2), Ease.SMOOTH);
    /** Held: up they come, one hand and then the other. */
    private static final Beats STIR = Beats
            .from(BodyPose.torso(10, 0, 0).stand(2, -2.6, 2, 2.8))
            .to(4, BodyPose.torso(-5, 0, 0).hips(0, -.4).stand(2.2, -2.6, 2.2, 2.8).head(-4, .1), Ease.SNAP);

    // ---- The mime

    /** Flat palms put against it in the middle, and slid along it both ways to its ends. */
    private static final Beats FRONT = Beats
            .from(BodyPose.torso(12, 0, 0).hips(0, .6).stand(1.4, -3.6, 1.4, 3.6).head(-6, 0))
            .to(1.5F, BodyPose.torso(-5, 0, 0).hips(0, -.7).stand(1.8, -3.8, 1.8, 3.4).head(2, 0), Ease.SNAP)
            .to(7, BodyPose.torso(7, 0, 0).hips(0, .9).stand(2.8, -3.8, 2.8, 3.4).head(-3, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(1, 0, 0).stand(1.2, -2, 1.2, 2.2), Ease.SMOOTH);
    /** Held: a roof over the head, and in under it. */
    private static final Beats HOUSE = Beats
            .from(BodyPose.torso(-12, 0, 0).lift(1).stand(1.6, -2, 1.6, 2).head(-14, 0))
            .to(5, BodyPose.torso(14, 0, 0).hips(0, -.6).stand(3, -2.4, 3, 2.6).head(8, .2), Ease.SMOOTH)
            .to(12, BodyPose.torso(19, 0, 0).hips(0, -1).stand(3.4, -2.6, 3.4, 2.8).head(10, .3), Ease.SMOOTH);
    /** One stroke of a wide brush: up one side, over, and down the other. */
    private static final Beats PAINT = Beats
            .from(BodyPose.torso(26, -20, -8).hips(.6, .4).head(-8, .1))
            .to(3.5F, BodyPose.torso(-8, 4, 0).lift(.8).head(-12, .1), Ease.SNAP)
            .to(7, BodyPose.torso(24, 30, 9).hips(-.6, .6).head(-6, .1), Ease.DRIVE)
            .to(14, BodyPose.torso(6, 8, 2), Ease.SMOOTH);
    /** Crouched, and the ground wiped away with the flat of the hand. */
    private static final Beats PIT = Beats
            .from(BodyPose.torso(44, -30, -10).hips(.4, -.6).stand(2, -4.5, 2.6, 5.5).head(-12, .1))
            .to(5, BodyPose.torso(48, 34, 11).hips(-.4, .6).stand(2, -6, 2.6, 6.4).head(-14, .1), Ease.SNAP)
            .to(10, BodyPose.torso(42, 34, 10).hips(-.4, .4).stand(2, -6, 2.6, 6.4).head(-10, .1), Ease.SMOOTH)
            .to(18, BodyPose.torso(20, 10, 3).stand(1.6, -4, 1.8, 4), Ease.SMOOTH);
    /** The hand shuts on it, and it goes in a pocket. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(8, 24, 4).hips(0, .8).stand(1, -4, 1, 3.6).aim(1, 0))
            .to(2, BodyPose.torso(9, 25, 4).hips(0, .9).stand(1, -4, 1, 3.6).aim(1, 0), Ease.SMOOTH)
            .to(6, BodyPose.torso(3, -24, -5).hips(.5, -1).stand(1.4, -4, 1.4, 3.2).head(6, .5), Ease.SNAP)
            .to(13, BodyPose.torso(1, -4, 0).stand(1, -2, 1, 2), Ease.SMOOTH);

    // ---- The clap

    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-12, 0, 0).hips(0, -.8).stand(1.8, -3, 1.8, 3).head(4, 0))
            .to(CLAPPED, BodyPose.torso(17, 0, 0).hips(0, 1.1).stand(1.8, -3.6, 1.8, 3.6).head(-7, 0), Ease.DRIVE)
            .to(4, BodyPose.torso(11, 0, 0).hips(0, .8).stand(1.8, -3.6, 1.8, 3.6).head(-3, 0), Ease.SNAP)
            .hold(OPENS)
            .to(OPENS + 2, BodyPose.torso(-4, 0, 0).hips(0, -.4).stand(1.8, -3, 1.8, 3).head(0, 0), Ease.SNAP)
            .to(17, BodyPose.torso(1, 0, 0).stand(1, -2, 1, 2), Ease.SMOOTH);
    private static final Beats CLAP_RUN = Beats
            .from(BodyPose.torso(4, 0, 0).head(-4, 0))
            .to(CLAPPED, BodyPose.torso(15, 10, 2).hips(0, .8).head(-9, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(11, 0, 0).head(-6, 0), Ease.SMOOTH);
    /** Held: both hands shut on it, and it would like to stop being true. */
    private static final Beats PRESS = Beats
            .from(BodyPose.torso(16, 0, 0).hips(0, 1).stand(1.8, -3.6, 1.8, 3.6).head(-6, 0))
            .to(6, BodyPose.torso(22, 0, 0).hips(0, .4).stand(2.8, -3.8, 2.8, 4).head(-8, 0), Ease.SMOOTH);

    // ---- Misdirection

    /** The false left goes high; the true right goes in low, from the other side of it. */
    private static final Beats JAB = Beats
            .from(BodyPose.torso(-2, -30, -6).hips(-.4, -.4).stand(1.2, 4, .6, -5).aim(0, 1))
            .to(FEINTED, BodyPose.torso(0, -32, -6).hips(-.4, -.4).stand(1.2, 4, .6, -5).aim(0, 1), Ease.SMOOTH)
            .to(STRUCK, BodyPose.torso(24, 36, 12).hips(.6, 1.8).stand(1, -6.4, 1.2, 5.4).head(-6, .1), Ease.DRIVE)
            .to(10, BodyPose.torso(3, 8, 2).stand(1, -3, 1, 3), Ease.SMOOTH);
    /** Look, over there. And then the other hand. */
    private static final Beats LOOK = Beats
            .from(BodyPose.torso(-10, 30, 6).hips(-.4, -.6).stand(1.2, -4, 1.4, 4).head(-8, .5).aim(1, 0))
            .to(2, BodyPose.torso(-11, 32, 6).hips(-.4, -.6).stand(1.2, -4, 1.4, 4).head(-8, .5).aim(1, 0), Ease.SMOOTH)
            .to(4, BodyPose.torso(14, -34, -8).hips(.4, 1.6).stand(1, 5, .8, -6).head(-2, .1), Ease.DRIVE)
            .to(12, BodyPose.torso(3, -6, -1).stand(1, 2.4, 1, -3), Ease.SMOOTH);
    /** Both hands round the handle of nothing, up, and down with all of it. */
    private static final Beats HAMMER = Beats
            .from(BodyPose.torso(8, -20, -6).hips(.4, -.8).stand(1.8, -4, 1.8, 4))
            .to(HAMMER_UP, BodyPose.torso(-26, -12, 2).hips(.2, -1.6).lift(1).stand(2, -4.6, 2, 4).head(-6, .1), Ease.SNAP)
            .to(HAMMER_DOWN, BodyPose.torso(48, 14, 4).hips(-.2, 2.4).stand(2.4, -6.6, 2.4, 6).head(-18, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(44, 12, 4).hips(-.2, 2.2).stand(2.4, -6.6, 2.4, 6).head(-18, .1), Ease.SMOOTH)
            .to(17, BodyPose.torso(6, 2, 0).stand(1.4, -3, 1.4, 3), Ease.SMOOTH);
    /** A hand waved up here, and the foot goes in down there. */
    private static final Beats LOW = Beats
            .from(BodyPose.torso(-12, -14, -10).hips(-1.4, -.4).stand(0, -1, 1.6, 1).head(8, .2))
            .to(STRUCK, BodyPose.torso(-20, 20, -14).hips(-1.6, .6).stand(-1.4, -10.5, 2, 2).head(16, .3), Ease.DRIVE)
            .to(5, BodyPose.torso(-17, 16, -12).hips(-1.6, .4).stand(-1, -9, 2, 2).head(14, .3), Ease.SMOOTH)
            .to(11, BodyPose.torso(1, 2, 0).stand(1, -2.4, 1, 2.4), Ease.SMOOTH);
    /** Just out of reach: back from the waist, hands behind them, interested. */
    private static final Beats DODGE = Beats
            .from(BodyPose.torso(-14, 14, 4).hips(0, -1.4).stand(1, -5, 1.4, 4))
            .to(2, BodyPose.torso(-30, 18, 6).hips(.4, -2.2).stand(1, -6.4, 1.6, 4).head(18, .3), Ease.SNAP)
            .to(7, BodyPose.torso(-22, 16, 5).hips(.4, -1.8).stand(1, -6, 1.6, 4).head(16, .3), Ease.SMOOTH)
            .to(12, BodyPose.torso(0, 6, 1).stand(1, -2.4, 1, 2.4), Ease.SMOOTH);
    /** Just in reach: the same lean the other way, and one finger. */
    private static final Beats COUNTER = Beats
            .from(BodyPose.torso(-12, -20, -4).hips(0, -1.6).stand(1, -4, 1.2, 4))
            .to(2, BodyPose.torso(22, 40, 8).hips(.2, 2.4).stand(.8, -8, 1, 6.6).head(-10, .1).aim(1, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(19, 38, 7).hips(.2, 2.2).stand(.8, -8, 1, 6.6).head(-10, .1).aim(1, 0), Ease.SMOOTH)
            .to(13, BodyPose.torso(3, 8, 1).stand(1, -3, 1, 3).aim(.3, 0), Ease.SMOOTH);
    /** Standing easy, one hip out, as if they had been here some time. */
    private static final Beats IDLE = Beats
            .from(BodyPose.torso(-3, 14, 5).hips(1.1, -.3).stand(.6, 1.6, 2, -2.6).head(0, .1))
            .hold(18)
            .to(24, BodyPose.torso(0, 4, 1).stand(1, 1, 1, -1.4), Ease.SMOOTH);

    // ---- The tree's, and the price

    /** Come on, then: arms wide, chin up, nothing in the way. */
    private static final Beats DARE = Beats
            .from(BodyPose.torso(10, 0, 0).stand(1.6, -2.4, 1.6, 2.4))
            .to(3, BodyPose.torso(-17, 0, 0).hips(0, .8).stand(2.8, -2.4, 2.8, 2.6).head(8, .1), Ease.SNAP)
            .to(14, BodyPose.torso(-15, 0, 0).hips(0, .7).stand(2.8, -2.4, 2.8, 2.6).head(8, .1), Ease.SMOOTH)
            .to(20, BodyPose.torso(-1, 0, 0).stand(1.2, -1.6, 1.2, 1.8), Ease.SMOOTH);
    /** Held: hands folded, heels together, and a perfectly straight face. */
    private static final Beats FACE = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1, -1, 1, 1))
            .to(5, BodyPose.torso(-3, 0, 0).lift(.6).stand(.2, 0, .2, 0).head(2, 0), Ease.SMOOTH);
    /** It comes up off the ground into both hands and over the head, and the air goes. */
    private static final Beats HEAT = Beats
            .from(BodyPose.torso(34, 0, 0).hips(0, -.6).stand(3, -3, 3, 3).head(10, .2))
            .to(13, BodyPose.torso(-6, 0, 0).lift(.6).stand(3, -3, 3, 3).head(-12, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(-20, 0, 0).lift(1.2).stand(3.2, -3, 3.2, 3).head(-16, 0), Ease.SNAP)
            .to(26, BodyPose.torso(-2, 0, 0).stand(1.8, -2.4, 1.8, 2.4), Ease.SMOOTH);
    /** Only Light: they look at their hands, and through them. */
    private static final Beats LIGHT = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.2, -1.6, 1.2, 1.6))
            .to(6, BodyPose.torso(17, -6, -3).hips(0, -.8).stand(1.4, -1.6, 1.4, 1.8).head(20, .4), Ease.SMOOTH)
            .hold(20)
            .to(30, BodyPose.torso(3, 0, 0).stand(1.2, -1.4, 1.2, 1.4), Ease.SMOOTH);
    /** The ground is lava: wiped wide with both hands, and up off it on their toes as if it burned. */
    private static final Beats LAVA = Beats
            .from(BodyPose.torso(48, 0, 0).hips(0, .4).stand(3.2, -4, 3.2, 4).head(-14, .1))
            .to(5, BodyPose.torso(52, 0, 0).hips(0, .4).stand(3.6, -4, 3.6, 4).head(-14, .1), Ease.SMOOTH)
            .to(8, BodyPose.torso(-18, 0, 4).lift(2.2).stand(1, -2, 1, 3).head(18, .2), Ease.SNAP)
            .to(17, BodyPose.torso(-13, 0, 3).lift(1.6).stand(1, -2, 1, 3).head(16, .2), Ease.SMOOTH)
            .to(26, BodyPose.torso(1, 0, 0).stand(1.2, -2, 1.2, 2.2), Ease.SMOOTH);
    /** A town, by its edges, off the ground and over. */
    private static final Beats FATA = Beats
            .from(BodyPose.torso(52, 0, 0).hips(0, -1.4).stand(4, -3.4, 4, 4).head(-20, .2))
            .to(7, BodyPose.torso(50, 0, 0).hips(0, -1.4).stand(4, -3.4, 4, 4).head(-20, .2), Ease.SMOOTH)
            .to(24, BodyPose.torso(-20, 0, 0).lift(1).stand(3, -3, 3, 3).head(-26, .1), Ease.SMOOTH)
            .hold(32)
            .to(40, BodyPose.torso(-2, 0, 0).stand(1.6, -2.4, 1.6, 2.4), Ease.SMOOTH);

    // ---- The Supers

    /** Nothing Under Them: a finger that has their eye, and goes down to what they are standing on. */
    private static final Beats NOTHING = Beats
            .from(BodyPose.torso(0, 34, 4).hips(-.4, 0).stand(1, -5, 1.2, 4).aim(1, 0))
            .to(9, BodyPose.torso(-6, 38, 5).hips(-.6, -.6).stand(1, -5, 1.2, 4).head(0, .1).aim(1, 0), Ease.SMOOTH)
            .to(NOTHING_AT, BodyPose.torso(22, 26, 7).hips(.2, 1).stand(1.2, -5.6, 1.4, 4.6).head(14, .1), Ease.SMOOTH)
            .to(NOTHING_AT + 7, BodyPose.torso(20, 25, 7).hips(.2, 1).stand(1.2, -5.6, 1.4, 4.6).head(18, .1), Ease.SMOOTH)
            .to(NOTHING_AT + 14, BodyPose.torso(1, 6, 1).stand(1, -2.6, 1, 2.6), Ease.SMOOTH);
    /** Safe as Houses: the roof, and then the walls pushed out to where they belong. */
    private static final Beats SAFE = Beats
            .from(BodyPose.torso(26, 0, 0).hips(0, -.6).stand(2.6, -2.4, 2.6, 2.6).head(-6, 0))
            .to(6, BodyPose.torso(-15, 0, 0).lift(1.4).stand(2.2, -2.4, 2.2, 2.4).head(-18, 0), Ease.SMOOTH)
            .to(HOUSE_AT - 3, BodyPose.torso(16, 0, 0).hips(0, -.8).stand(3, -2.6, 3, 2.8).head(0, 0), Ease.SMOOTH)
            .to(HOUSE_AT, BodyPose.torso(-7, 0, 0).stand(4.4, -2, 4.4, 2.2).head(0, 0), Ease.DRIVE)
            .to(HOUSE_AT + 14, BodyPose.torso(-4, 0, 0).stand(4.2, -2, 4.2, 2.2), Ease.SMOOTH)
            .to(HOUSE_AT + 24, BodyPose.torso(0, 0, 0).stand(1.4, -1.6, 1.4, 1.8), Ease.SMOOTH);
    /** You're Fine: both palms pressing the trouble down, a nod, and an open hand. */
    private static final Beats FINE = Beats
            .from(BodyPose.torso(-8, 0, 0).hips(0, -.4).stand(1.6, -2.4, 1.6, 2.6))
            .to(8, BodyPose.torso(13, 0, 0).hips(0, .5).stand(2, -3, 2, 3).head(4, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(17, 0, 0).hips(0, .6).stand(2, -3, 2, 3).head(16, .1), Ease.SMOOTH)
            .to(19, BodyPose.torso(-6, 20, 4).hips(-.4, .2).stand(1.8, -3, 1.8, 3).head(-6, .1), Ease.SNAP)
            .to(34, BodyPose.torso(-5, 18, 4).hips(-.4, .2).stand(1.8, -3, 1.8, 3).head(-4, .1), Ease.SMOOTH)
            .to(44, BodyPose.torso(0, 3, 0).stand(1.2, -2, 1.2, 2), Ease.SMOOTH);

    // ---- The awakening

    /** Both arms over the face and as small as they go; then one eye; and a hand, out to where it can't be, and on through it. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(-8, 0, 0).hips(0, -1).stand(1.8, -3, 1.8, 3))
            .to(COVERED, BodyPose.torso(26, -12, -5).hips(.3, -1.6).stand(2.6, -3, 2.8, 4.4).head(26, .4), Ease.SNAP)
            .to(12, BodyPose.torso(32, -16, -7).hips(.4, -2).stand(3, -3, 3.2, 4.8).head(30, .5), Ease.SMOOTH)
            .to(AWAKENED - 8, BodyPose.torso(30, -14, -6).hips(.4, -1.9).stand(3, -3, 3.2, 4.8).head(28, .5), Ease.SMOOTH)
            .to(AWAKENED + 4, BodyPose.torso(5, -6, -3).hips(.2, -1.2).stand(1.8, -2.6, 2, 3.6).head(0, .2), Ease.SMOOTH)
            .hold(AWAKENED + 9)
            .to(TOUCHES, BodyPose.torso(8, 24, 4).hips(0, .4).stand(1, -4.6, 1.2, 4).head(-3, .1).aim(1, 0), Ease.SMOOTH)
            .hold(TOUCHES + 3)
            .to(THROUGH, BodyPose.torso(20, 34, 7).hips(0, 1.8).stand(.9, -6.4, 1.1, 5.6).head(-10, .1).aim(1, 0), Ease.SMOOTH)
            .to(THROUGH + 12, BodyPose.torso(6, 18, 3).hips(0, .2).stand(1, -4.6, 1.2, 4).head(6, .3).aim(.7, 0), Ease.SMOOTH);

    private static double sway(float age, float from, float period, double size) { return Beats.wave(age, period, size) * Beats.settled(age, from); }

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case MIRAGE_SHOW -> SHOW.at(age);
            case MIRAGE_SKY -> SKY.at(age);
            case MIRAGE_HERD -> HERD.at(age).sway(0, sway(age, 2, 9, 4), 0, 0, 0);
            case MIRAGE_TALL -> TALL.at(age);
            case MIRAGE_DRIVE -> DRIVE.at(age).sway(sway(age, 4, 30, 1.2), sway(age, 4, 44, 5), sway(age, 4, 44, 2.4), sway(age, 4, 44, .5), 0);
            case MIRAGE_LEAD -> LEAD.at(age).sway(0, sway(age, 5, 24, 4), sway(age, 5, 24, 2), 0, 0);
            case MIRAGE_HUSH -> HUSH.at(age);
            case MIRAGE_POINT -> POINT.at(age);
            case MIRAGE_BOTH -> BOTH.at(age);
            case MIRAGE_STIR -> STIR.at(age).sway(sway(age, 3, 9, 1.6), sway(age, 3, 18, 9), sway(age, 3, 18, 3), 0, 0);
            case MIRAGE_FRONT -> FRONT.at(age);
            case MIRAGE_HOUSE -> HOUSE.at(age).sway(sway(age, 10, 40, 1), 0, 0, 0, 0);
            case MIRAGE_PAINT -> PAINT.at(age);
            case MIRAGE_PIT -> PIT.at(age);
            case MIRAGE_TAKE -> TAKE.at(age);
            case MIRAGE_CLAP -> CLAP.at(age);
            case MIRAGE_CLAP_RUN -> CLAP_RUN.at(age);
            case MIRAGE_PRESS -> PRESS.at(age).sway(sway(age, 4, 2.7F, .5 + .9 * Beats.between(age, 10, HOLD_MOST)), 0, 0, 0, 0);
            case MIRAGE_JAB -> JAB.at(age);
            case MIRAGE_LOOK -> LOOK.at(age);
            case MIRAGE_HAMMER -> HAMMER.at(age);
            case MIRAGE_LOW -> LOW.at(age);
            case MIRAGE_DODGE -> DODGE.at(age);
            case MIRAGE_COUNTER -> COUNTER.at(age);
            case MIRAGE_IDLE -> IDLE.at(age).sway(0, 0, sway(age, 2, 34, 1), 0, 0);
            case MIRAGE_DARE -> DARE.at(age);
            case MIRAGE_FACE -> FACE.at(age).sway(sway(age, 6, 50, .6), 0, 0, 0, 0);
            case MIRAGE_HEAT -> HEAT.at(age);
            case MIRAGE_LIGHT -> LIGHT.at(age);
            case MIRAGE_LAVA -> LAVA.at(age);
            case MIRAGE_FATA -> FATA.at(age).sway(sway(age, 24, 26, 1.4), 0, 0, 0, 0);
            case MIRAGE_NOTHING -> NOTHING.at(age);
            case MIRAGE_SAFE -> SAFE.at(age);
            case MIRAGE_FINE -> FINE.at(age);
            case MIRAGE_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3.1F, .2 + .7 * (1 - Beats.between(age, 14, AWAKENED - 6))) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
