package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Overgrowth's body moves: a gardener's hands on a tree's back. The feet stay where they were put; everything above
 * them bends, waits one beat, and comes back faster than it went, the arm after the shoulder and the hand after the arm.
 * Four families. <b>The sow</b> (burrs, seeds, a tree's place): underarm from the hip, the hand opening low. <b>The
 * reach</b> (tendrils, trellis, runner): a long slow lean from the back heel out through the open hand, the way a plant
 * leans to a window; then the grip, and the pull comes from the back. <b>The bend</b> (hedges, trees, Willow style): over
 * like a branch, a beat at the bottom, and up. <b>The pick</b> (spring, quills, the wild): both hands close and pull up to
 * the chest as if at a weed, the head tips back, the shoulders open. Arms: {@code client/OvergrowthPoses}.
 */
public final class OvergrowthMotion {
    /** The awakening's charge: one shoot comes up between the fingers; here the whole crater goes green. */
    public static final int AWAKENED = 38;
    /** The sow: the hand has opened by here. */
    public static final float SOWN = 2, SOW_REST = 11;
    /** The reach: as far out as it goes, closed on what it took, hauled in. */
    public static final float REACHED = 4, GRIPPED = 6, HAULED = 9.5F;
    /** The bend: at the bottom, up again. */
    public static final float BENT = 2.5F, UP = 5.5F;
    /** The pick: closed on it, pulled. */
    public static final float CLOSED = 1.5F, PULLED = 4.5F;
    /** What each strike of the style is through by, and when a sway is flat and when it comes back. */
    public static final float WHIPPED = 2.2F, FLAT = 2, SPRUNG = 8;

    private OvergrowthMotion() {}

    // ---- The sow

    private static final Beats SOW = Beats
            .from(BodyPose.torso(12, -16, -5).hips(.5, -.4).stand(1.4, -4, 1.4, 4).head(2, .1))
            .to(4, BodyPose.torso(17, -30, -9).hips(.9, -.9).stand(1.8, -4.5, 1.8, 4.5).head(4, .1), Ease.SNAP)
            .to(14, BodyPose.torso(15, -26, -8).hips(.8, -.8).stand(1.8, -4.4, 1.8, 4.4).head(4, .1), Ease.SMOOTH);
    /** Something is getting heavy in that hand: sunk over it, the shoulder dropping. */
    private static final Beats FEED = Beats
            .from(BodyPose.torso(15, -28, -9).hips(.8, -.8).stand(1.8, -4.5, 1.8, 4.5).head(6, .1))
            .to(8, BodyPose.torso(20, -16, -14).hips(1.4, -.4).stand(3, -4.5, 2.6, 4.5).head(14, .3), Ease.SMOOTH)
            .to(24, BodyPose.torso(23, -14, -17).hips(1.8, -.2).stand(3.4, -4.6, 3, 4.6).head(16, .3), Ease.SMOOTH);
    private static final Beats SOW_THROW = Beats
            .from(BodyPose.torso(18, -26, -8).hips(.6, -.6).stand(1.5, -5, 1.5, 4.8).head(2, .1))
            .to(SOWN, BodyPose.torso(12, 30, 5).hips(-.2, 1.7).stand(1, -7, 1, 6).head(-4, .1).aim(.6, 0), Ease.DRIVE)
            .to(5, BodyPose.torso(-3, 38, 7).hips(-.4, 2).stand(1, -7.4, 1, 6.2).head(-4, .1).aim(.6, 0), Ease.SNAP)
            .to(SOW_REST, BodyPose.torso(3, 12, 2).hips(0, .4).stand(1, -4.6, 1, 3.8), Ease.SMOOTH);
    /** In the air: folded over both hands, then thrown open as they leave. */
    private static final Beats SCATTER = Beats
            .from(BodyPose.torso(34, 0, 0).head(8, .2))
            .to(2.5F, BodyPose.torso(42, 0, 0).head(10, .2), Ease.SMOOTH)
            .to(5, BodyPose.torso(-14, 0, 0).head(16, .3), Ease.DRIVE)
            .to(15, BodyPose.torso(-2, 0, 0).head(6, .2), Ease.SMOOTH);
    /** Running: a shrug that starts at the hips and goes out of both sleeves behind. The legs are the run's. */
    private static final Beats SHAKE = Beats
            .from(BodyPose.torso(20, -10, 0).head(-10, .1))
            .to(3, BodyPose.torso(26, 0, 0).head(-14, .1), Ease.SNAP)
            .hold(16)
            .to(23, BodyPose.torso(8, 0, 0).head(-4, .1), Ease.SMOOTH);
    /** As they go by: the whole near side comes round behind the flat of the hand. */
    private static final Beats SLAP = Beats
            .from(BodyPose.torso(4, -34, -8).hips(.6, -.6).stand(1.6, 4, 1.6, -4))
            .to(1.6F, BodyPose.torso(16, 44, 9).hips(-.6, 1.4).stand(1.4, -6, 1.4, 5).head(-2, .1), Ease.DRIVE)
            .to(4, BodyPose.torso(12, 54, 11).hips(-.8, 1.2).stand(1.4, -6.4, 1.4, 5.2), Ease.SNAP)
            .to(11, BodyPose.torso(2, 14, 2).stand(1, -4, 1, 3.4), Ease.SMOOTH);
    /** Down on one knee, a seed pressed in with the thumb, and patted. */
    private static final Beats PRESS = Beats
            .from(BodyPose.torso(30, 14, 6).hips(0, .4).stand(1.6, -6, 2.2, 6).head(6, .2))
            .to(3, BodyPose.torso(60, 24, 12).hips(.2, .6).stand(1.8, -8, 2.6, 8).head(6, .3), Ease.SNAP)
            .to(6, BodyPose.torso(56, 22, 11).hips(.2, .5).stand(1.8, -8, 2.6, 8).head(6, .3), Ease.SMOOTH)
            .to(7.5F, BodyPose.torso(62, 24, 12).hips(.2, .6).stand(1.8, -8, 2.6, 8).head(6, .3), Ease.DRIVE)
            .to(13, BodyPose.torso(12, 6, 2).stand(1.2, -4, 1.4, 4).head(2, .1), Ease.SMOOTH);
    /** Mast Year: a great armful of it, thrown up and out over everything. */
    private static final Beats MAST = Beats
            .from(BodyPose.torso(30, 0, 0).stand(3, -3, 3, 3).head(16, .3))
            .to(3.5F, BodyPose.torso(42, 0, 0).hips(0, -.6).stand(3.6, -3, 3.6, 3).head(18, .3), Ease.SMOOTH)
            .to(7, BodyPose.torso(-22, 0, 0).hips(0, 1).lift(1.4).stand(2.6, -3, 2.6, 3).head(-16, 0), Ease.DRIVE)
            .to(19, BodyPose.torso(-6, 0, 0).stand(2, -3, 2, 3).head(-6, 0), Ease.SMOOTH);

    // ---- The reach

    private static final Beats REACH = Beats
            .from(BodyPose.torso(-4, -10, -3).hips(0, -1).stand(1, -4.5, 1, 5).head(-2, .1).aim(1, 0))
            .to(REACHED, BodyPose.torso(20, 34, 8).hips(-.2, 2.4).stand(.8, -8, .8, 7.4).head(-10, .05).aim(1, 0), Ease.SMOOTH)
            .to(GRIPPED, BodyPose.torso(23, 38, 9).hips(-.2, 2.7).stand(.8, -8.2, .8, 7.6).head(-11, .05).aim(1, 0), Ease.SMOOTH)
            .to(HAULED, BodyPose.torso(-12, -16, -5).hips(.2, -1.6).stand(1.4, -7, 1.6, 5).head(0, .1).aim(1, 0), Ease.SNAP)
            .to(16, BodyPose.torso(-3, -5, -1).hips(0, -.4).stand(1.2, -4.8, 1.2, 4), Ease.SMOOTH);
    /** Hand over hand, sat right back on it. */
    private static final Beats HAUL = Beats
            .from(BodyPose.torso(14, 22, 5).hips(0, 1.4).stand(1.6, -7, 1.8, 6).aim(1, 1))
            .to(5, BodyPose.torso(-20, -10, -4).hips(0, -2.2).stand(2.2, -8, 2.4, 5).head(6, .1).aim(1, 1), Ease.DRIVE)
            .to(9, BodyPose.torso(12, 24, 5).hips(0, 1).stand(2, -7.6, 2.2, 5.6).aim(1, 1), Ease.SMOOTH)
            .to(14, BodyPose.torso(-22, -12, -4).hips(0, -2.4).stand(2.4, -8, 2.6, 5).head(6, .1).aim(1, 1), Ease.DRIVE)
            .to(23, BodyPose.torso(-4, 0, 0).hips(0, -.4).stand(1.4, -5, 1.4, 4), Ease.SMOOTH);
    /** One arm up the vine and the body trailing off it. */
    private static final Beats COIL = Beats
            .from(BodyPose.torso(10, 16, 4).head(-10, .1).aim(1, 0))
            .to(4, BodyPose.torso(-16, 26, 12).head(-20, .1).aim(1, 0), Ease.SNAP)
            .to(13, BodyPose.torso(-8, 18, 8).head(-14, .1).aim(1, 0), Ease.SMOOTH);
    /** On the run, low: a long throw along the grass. */
    private static final Beats TRIP = Beats
            .from(BodyPose.torso(26, -30, -10).hips(.4, 0).stand(2, 4, 2, -5).head(-10, .1))
            .to(2.4F, BodyPose.torso(46, 30, 10).hips(-.2, 2).stand(2, -8, 2.4, 8).head(-22, .05), Ease.DRIVE)
            .to(6, BodyPose.torso(42, 40, 12).hips(-.3, 2.2).stand(2, -8.4, 2.4, 8.4).head(-20, .05), Ease.SNAP)
            .to(15, BodyPose.torso(8, 12, 2).stand(1.2, -4.6, 1.2, 4), Ease.SMOOTH);
    /** Both hands on the sapling's head, and the whole weight hung on it until it is down. */
    private static final Beats BEND_DOWN = Beats
            .from(BodyPose.torso(-14, 0, 0).hips(0, .6).lift(1).stand(1.5, -4, 1.5, 3.5).head(-10, .1))
            .to(3, BodyPose.torso(-10, 0, 0).hips(0, .8).lift(1).stand(1.5, -4, 1.5, 3.5).head(-8, .1), Ease.SMOOTH)
            .to(8, BodyPose.torso(56, 6, 4).hips(0, -.6).stand(3.4, -6.5, 3.4, 6.5).head(4, .3), Ease.DRIVE)
            .to(11, BodyPose.torso(52, 6, 4).hips(0, -.5).stand(3.4, -6.4, 3.4, 6.4).head(2, .3), Ease.SMOOTH)
            .to(17, BodyPose.torso(8, 0, 0).stand(1.5, -4, 1.5, 3.6), Ease.SMOOTH);
    /** Round their arm as it comes past, and wound in under your own. */
    private static final Beats WRAP = Beats
            .from(BodyPose.torso(6, 26, 6).hips(-.3, .8).stand(1.4, -5.5, 1.4, 4.6).aim(1, 0))
            .to(2.5F, BodyPose.torso(16, -24, -8).hips(.6, .2).stand(1.8, -5.5, 1.8, 4.8).head(4, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(20, -40, -11).hips(.9, -.6).stand(2, -5.6, 2, 5).head(6, .1), Ease.SNAP)
            .to(13, BodyPose.torso(3, -8, -2).stand(1.2, -4.4, 1.2, 3.8), Ease.SMOOTH);
    /** Two armfuls dragged together, crossed over, and pulled tight. */
    private static final Beats KNOT = Beats
            .from(BodyPose.torso(-10, 0, 0).hips(0, -.4).stand(2.6, -4, 2.6, 4).head(-6, .1))
            .to(5, BodyPose.torso(18, 22, 4).hips(-.3, .8).stand(3, -4.4, 3, 4.4).head(6, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(26, -22, -4).hips(.3, .6).stand(3.2, -4.4, 3.2, 4.4).head(10, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(-14, 0, 0).hips(0, -1.2).stand(3.4, -5, 3.4, 4.6).head(-4, .1), Ease.DRIVE)
            .to(21, BodyPose.torso(-3, 0, 0).stand(1.8, -4, 1.8, 3.6), Ease.SMOOTH);
    /** Onto the stem as it goes: one foot forward, sat back into the ride. */
    private static final Beats STEP_ON = Beats
            .from(BodyPose.torso(24, -12, 0).head(-8, .1))
            .to(4, BodyPose.torso(10, -26, -6).head(-4, .05), Ease.SNAP)
            .to(13, BodyPose.torso(12, -18, -4).head(-6, .05), Ease.SMOOTH);

    // ---- The bend

    /** A tree's place: scooped up out of the ground with one arm, the back straightening under it. */
    private static final Beats RAISE = Beats
            .from(BodyPose.torso(32, -24, -8).hips(.6, .4).stand(2.4, -5, 2.4, 5).head(-6, .1))
            .to(2.5F, BodyPose.torso(38, -26, -9).hips(.7, .3).stand(2.8, -5.4, 2.8, 5.4).head(-10, .1), Ease.SMOOTH)
            .to(7, BodyPose.torso(-16, 24, 7).hips(-.3, 1.2).lift(1).stand(1.8, -5.6, 1.8, 5).head(-10, .1), Ease.DRIVE)
            .to(16, BodyPose.torso(-4, 8, 2).stand(1.4, -4.4, 1.4, 4).head(-4, .1), Ease.SMOOTH);
    /** Running: an arm swept back along the way they came, and it comes up behind it. */
    private static final Beats TRAIL = Beats
            .from(BodyPose.torso(20, 16, 4).head(-10, .1))
            .to(4, BodyPose.torso(22, -34, -10).head(-10, .05), Ease.SNAP)
            .hold(16)
            .to(23, BodyPose.torso(6, -6, 0).head(-4, .1), Ease.SMOOTH);
    /** Ducked, and both arms drawn up and over: it closes above them. */
    private static final Beats BOWER = Beats
            .from(BodyPose.torso(24, 0, 0).stand(3.4, -3, 3.4, 3).head(14, .3))
            .to(3, BodyPose.torso(32, 0, 0).hips(0, -.4).stand(4.4, -3, 4.4, 3).head(16, .3), Ease.SMOOTH)
            .to(8, BodyPose.torso(8, 0, 0).hips(0, -.4).stand(5.2, -2, 5.2, 2).head(-12, .1), Ease.DRIVE)
            .to(19, BodyPose.torso(4, 0, 0).stand(3, -3, 3, 3).head(-6, .1), Ease.SMOOTH);
    /** One cane, whipped up between them out of a low turn. */
    private static final Beats CANE = Beats
            .from(BodyPose.torso(34, -28, -10).hips(.6, 0).stand(2.4, -4.5, 2.4, 5).head(-8, .1))
            .to(2, BodyPose.torso(-10, 30, 9).hips(-.4, 1).stand(1.8, -5.6, 1.8, 5).head(-4, .1), Ease.DRIVE)
            .to(4, BodyPose.torso(-18, 36, 10).hips(-.4, .6).stand(1.8, -5.8, 1.8, 5).head(-6, .1), Ease.SNAP)
            .to(13, BodyPose.torso(-2, 10, 2).stand(1.2, -4.4, 1.2, 3.8), Ease.SMOOTH);
    /** Drawn along like something heavy on wheels: leaning on the arm, the back foot pushing. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(26, 4, 0).hips(0, .6).stand(2, -5, 2, 5).head(-8, .1).aim(1, 1))
            .to(6, BodyPose.torso(12, 22, 6).hips(0, 1.8).stand(1.8, -7.6, 2, 7).head(-6, .1).aim(1, 1), Ease.SMOOTH);
    /** Wood shutting round them: arms in, chin down, small. */
    private static final Beats HOLLOW = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2.4, -2, 2.4, 2))
            .to(4, BodyPose.torso(26, -6, -3).hips(0, -.4).stand(.6, -2, .6, 2).head(18, .4), Ease.DRIVE)
            .to(17, BodyPose.torso(18, -4, -2).stand(.6, -1.6, .6, 1.6).head(12, .4), Ease.SMOOTH);
    /** Both hands swept down and up: whatever is in the ground there comes out of it. */
    private static final Beats HEAVE = Beats
            .from(BodyPose.torso(30, 16, 5).hips(0, .6).stand(2.6, -5, 2.6, 5).head(-4, .1))
            .to(1.6F, BodyPose.torso(48, 8, 3).hips(0, .4).stand(3.4, -6, 3.4, 6).head(-12, .1), Ease.SNAP)
            .to(4.5F, BodyPose.torso(-20, 0, 0).hips(0, 1.2).lift(1.4).stand(2, -5, 2, 5).head(-12, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(-15, 0, 0).hips(0, .8).lift(.6).stand(2, -5, 2, 5).head(-8, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(0, 0, 0).stand(1.4, -4, 1.4, 4), Ease.SMOOTH);
    /** Ridden up: knees giving, one hand on the bark. */
    private static final Beats RIDE_UP = Beats
            .from(BodyPose.torso(20, 10, 4).stand(3, -3, 3, 3).head(-6, .2))
            .to(4, BodyPose.torso(38, 14, 7).hips(0, -.8).stand(5, -3.4, 5, 3.4).head(-14, .2), Ease.SNAP)
            .to(GrowthGeometry.LIFT_TICKS, BodyPose.torso(26, 10, 5).hips(0, -.6).stand(4.2, -3.2, 4.2, 3.2).head(-6, .2), Ease.SMOOTH)
            .to(23, BodyPose.torso(-4, 0, 0).stand(2, -3, 2, 3), Ease.SNAP);
    /** Off the end of it: bent like the trunk was, then let go. */
    private static final Beats LEAP = Beats
            .from(BodyPose.torso(28, 0, 0).head(-14, .1))
            .to(3, BodyPose.torso(-26, 0, 0).head(-14, .2), Ease.SNAP)
            .to(17, BodyPose.torso(6, 0, 0).head(2, .1), Ease.SMOOTH);
    private static final Beats STOMP = Beats
            .from(BodyPose.torso(-16, 0, 0).head(12, .2))
            .to(3, BodyPose.torso(-24, 0, 0).head(20, .3), Ease.SNAP)
            .to(9, BodyPose.torso(18, 0, 0).head(16, .3), Ease.SMOOTH);
    private static final Beats LANDED = Beats
            .from(BodyPose.torso(44, 6, 4).hips(0, -.6).stand(5, -4.5, 5, 4.5).head(-8, .2))
            .to(2, BodyPose.torso(58, 10, 8).hips(0, -.6).stand(5, -6.5, 5, 6.5).head(-14, .2), Ease.SNAP)
            .to(6, BodyPose.torso(50, 8, 6).hips(0, -.6).stand(5, -6, 5, 6).head(-12, .2), Ease.SMOOTH)
            .to(14, BodyPose.torso(-3, 0, 0).stand(1.6, -3.6, 1.6, 3.4), Ease.SMOOTH);
    /** Hanging from the clock: long and loose under one hand. */
    private static final Beats DRIFT = Beats
            .from(BodyPose.torso(8, 6, 0).head(-6, .1))
            .to(6, BodyPose.torso(-9, 12, 9).head(-8, .2), Ease.SMOOTH);

    // ---- Willow style

    private static final Beats WHIP = Beats
            .from(BodyPose.torso(12, 34, 8).hips(-.6, .4).stand(1.4, -5.4, 1.6, 5).head(0, .1))
            .to(.7F, BodyPose.torso(14, 42, 10).hips(-.8, .2).stand(1.4, -5.4, 1.6, 5).head(0, .1), Ease.SNAP)
            .to(WHIPPED, BodyPose.torso(6, -30, -10).hips(.7, 1.4).stand(1.4, -6.6, 1.6, 5.6).head(-2, .1), Ease.DRIVE)
            .to(4, BodyPose.torso(2, -44, -13).hips(1, 1).stand(1.4, -6.6, 1.6, 5.6).head(-2, .1), Ease.SNAP)
            .to(10, BodyPose.torso(3, -20, -6).hips(.4, .4).stand(1.2, -5, 1.4, 4.4), Ease.SMOOTH);
    /** Back again, lower, out of where the first one left them. */
    private static final Beats WHIP_BACK = Beats
            .from(BodyPose.torso(20, -42, -12).hips(1, .4).stand(2.2, -5.6, 2.4, 5.4).head(-4, .1))
            .to(.7F, BodyPose.torso(26, -48, -13).hips(1.1, .2).stand(2.8, -5.8, 3, 5.6).head(-6, .1), Ease.SNAP)
            .to(WHIPPED, BodyPose.torso(30, 30, 9).hips(-.6, 1.6).stand(2.8, -6.8, 3, 6).head(-10, .1), Ease.DRIVE)
            .to(4, BodyPose.torso(26, 48, 12).hips(-1, 1.2).stand(2.8, -6.8, 3, 6).head(-8, .1), Ease.SNAP)
            .to(10, BodyPose.torso(10, 20, 4).hips(-.3, .4).stand(1.6, -5.2, 1.8, 4.6), Ease.SMOOTH);
    /** What the bend was holding: from right over backward to right over forward. */
    private static final Beats SNAP_BACK = Beats
            .from(BodyPose.torso(-34, -26, -10).hips(.6, -1).stand(1.8, -4, 1.8, 4.6).head(8, .1))
            .to(.8F, BodyPose.torso(-40, -32, -12).hips(.7, -1.2).stand(1.8, -4, 1.8, 4.6).head(10, .1), Ease.SNAP)
            .to(2.4F, BodyPose.torso(30, 34, 10).hips(-.4, 2.4).stand(1.4, -8, 1.6, 7).head(-12, .1), Ease.DRIVE)
            .to(5, BodyPose.torso(38, 48, 12).hips(-.7, 2.6).stand(1.4, -8.4, 1.6, 7.4).head(-14, .1), Ease.SNAP)
            .to(14, BodyPose.torso(5, 14, 3).stand(1.2, -4.8, 1.4, 4.2), Ease.SMOOTH);
    /** The low turn: the renderer takes the whole body round; here it is folded down over the front knee. */
    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(30, -20, -8).hips(0, -.4).stand(3, -5, 3.6, 5).head(-10, .1))
            .to(2, BodyPose.torso(44, 10, 10).hips(0, -.4).stand(3.6, -6.4, 4.4, 6.4).head(-16, .1), Ease.SNAP)
            .to(8, BodyPose.torso(38, 16, 10).hips(0, -.4).stand(3.6, -6, 4.4, 6).head(-14, .1), Ease.SMOOTH)
            .to(13, BodyPose.torso(4, 4, 0).stand(1.4, -4, 1.4, 4), Ease.SMOOTH);
    /** Over backward, flat: the blow goes by above. Then upright, past upright, and still. */
    private static final Beats SWAY = Beats
            .from(BodyPose.torso(-30, 0, 0).hips(0, 1).stand(2, -4, 2, 5).head(10, .1))
            .to(FLAT, BodyPose.torso(-64, 8, 6).hips(0, 2.4).stand(2.8, -5, 2.8, 6.5).head(24, .1), Ease.SNAP)
            .to(5.5F, BodyPose.torso(-60, 8, 6).hips(0, 2.2).stand(2.8, -5, 2.8, 6.5).head(24, .1), Ease.SMOOTH)
            .to(SPRUNG, BodyPose.torso(16, 0, 0).hips(0, .6).stand(1.6, -5, 1.6, 4.4).head(-6, .1), Ease.DRIVE)
            .to(12, BodyPose.torso(0, 0, 0).stand(1.2, -4, 1.2, 3.6), Ease.SMOOTH);
    /** The same to one side (the main one): the ear nearly on the shoulder, the far hand over the top. */
    private static final Beats SWAY_SIDE = Beats
            .from(BodyPose.torso(10, 4, 26).hips(1, 0).stand(3, 0, 1.4, 0).head(0, .1))
            .to(FLAT, BodyPose.torso(14, 10, 62).hips(1.8, 0).stand(5.4, -1.6, 2, 1.6).head(-2, .1), Ease.SNAP)
            .to(5.5F, BodyPose.torso(14, 10, 58).hips(1.7, 0).stand(5.4, -1.6, 2, 1.6).head(-2, .1), Ease.SMOOTH)
            .to(SPRUNG, BodyPose.torso(2, 0, -14).hips(-.5, 0).stand(2, -3, 2, 3), Ease.DRIVE)
            .to(12, BodyPose.torso(0, 0, 0).stand(1.2, -4, 1.2, 3.6), Ease.SMOOTH);
    /** Thrown up and back out of the bend. */
    private static final Beats BACKBEND = Beats
            .from(BodyPose.torso(18, 0, 0).head(-4, .1))
            .to(2.5F, BodyPose.torso(-56, 0, 0).head(16, .1), Ease.SNAP)
            .to(7, BodyPose.torso(-38, 0, 0).head(10, .1), Ease.SMOOTH)
            .to(13, BodyPose.torso(18, 0, 0).head(-4, .1), Ease.DRIVE);

    // ---- The pick

    private static final Beats GATHER = Beats
            .from(BodyPose.torso(20, 0, 0).stand(2, -3.4, 2, 3.4).head(4, .2))
            .to(4, BodyPose.torso(34, 0, 0).hips(0, -.6).stand(3, -4, 3, 4).head(0, .2), Ease.SNAP)
            .to(11, BodyPose.torso(31, 0, 0).hips(0, -.6).stand(3, -4, 3, 4).head(0, .2), Ease.SMOOTH);
    /** Held: spring running out from the feet, and the body drawn slowly up by it. */
    private static final Beats SPRING = Beats
            .from(BodyPose.torso(34, 0, 0).hips(0, -.6).stand(3, -4, 3, 4).head(0, .2))
            .to(8, BodyPose.torso(26, 0, 0).hips(0, -.6).stand(4.4, -3, 4.4, 3).head(2, .2), Ease.SMOOTH)
            .to(60, BodyPose.torso(2, 0, 0).hips(0, -.2).stand(4, -2.6, 4, 2.6).head(-8, .1), Ease.SMOOTH);
    private static final Beats PICK = Beats
            .from(BodyPose.torso(32, 0, 0).hips(0, .4).stand(3, -4, 3, 4).head(6, .2))
            .to(CLOSED, BodyPose.torso(38, 0, 0).hips(0, .4).stand(3.4, -4.4, 3.4, 4.4).head(8, .2), Ease.SNAP)
            .to(PULLED, BodyPose.torso(-20, 0, 0).hips(0, -1).lift(1).stand(2.4, -4.4, 2.4, 4).head(-14, 0), Ease.DRIVE)
            .to(8, BodyPose.torso(-15, 0, 0).hips(0, -.8).stand(2.4, -4.4, 2.4, 4).head(-10, 0), Ease.SMOOTH)
            .to(15, BodyPose.torso(0, 0, 0).stand(1.4, -3.6, 1.4, 3.4), Ease.SMOOTH);
    /** One stem, one hand, a twist and a tug. */
    private static final Beats PLUCK = Beats
            .from(BodyPose.torso(12, 24, 5).hips(0, .8).stand(1.2, -5.4, 1.2, 4.6).aim(1, 0))
            .to(CLOSED, BodyPose.torso(16, 28, 6).hips(0, 1).stand(1.2, -5.8, 1.2, 5).aim(1, 0), Ease.SNAP)
            .to(PULLED, BodyPose.torso(-10, -26, -7).hips(.3, -1.2).stand(1.4, -5.4, 1.6, 4.4).head(-6, .1), Ease.DRIVE)
            .to(13, BodyPose.torso(0, -6, 0).stand(1.2, -4, 1.2, 3.6), Ease.SMOOTH);
    /** Running through it with both arms low and open, and up as each one goes. */
    private static final Beats PASS = Beats
            .from(BodyPose.torso(24, 0, 0).head(-10, .1))
            .to(4, BodyPose.torso(8, 14, 5).head(-10, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(16, -14, -5).head(-10, .1), Ease.SMOOTH)
            .to(15, BodyPose.torso(6, 0, 0).head(-4, .1), Ease.SMOOTH);
    /** Drawn in small, and every thorn at once. */
    private static final Beats QUILLS = Beats
            .from(BodyPose.torso(28, 0, 0).stand(1.6, -3, 1.6, 3).head(16, .4))
            .to(2, BodyPose.torso(36, 0, 0).hips(0, -.4).stand(1.8, -3, 1.8, 3).head(18, .4), Ease.SMOOTH)
            .to(3.6F, BodyPose.torso(-14, 0, 0).hips(0, .4).stand(4.4, -3, 4.4, 3).head(-8, 0), Ease.SNAP)
            .to(8, BodyPose.torso(-9, 0, 0).stand(4, -3, 4, 3).head(-6, 0), Ease.SMOOTH)
            .to(15, BodyPose.torso(0, 0, 0).stand(1.6, -3.4, 1.6, 3.2), Ease.SMOOTH);
    /** Gone wild: something comes up through them, from the feet to the fingertips. */
    private static final Beats WILD = Beats
            .from(BodyPose.torso(34, 0, 0).hips(0, -.6).stand(3, -3, 3, 3).head(20, .4))
            .to(5, BodyPose.torso(42, -8, -5).hips(0, -.8).stand(4, -3, 4, 3).head(22, .4), Ease.SMOOTH)
            .to(10, BodyPose.torso(-6, 10, 6).hips(0, .4).stand(4, -3, 4, 3).head(-4, .1), Ease.DRIVE)
            .to(14, BodyPose.torso(-26, 0, 0).hips(0, .8).lift(1.6).stand(3.4, -3, 3.4, 3).head(-18, 0), Ease.SNAP)
            .to(25, BodyPose.torso(-6, 0, 0).stand(2, -3, 2, 3).head(-6, 0), Ease.SMOOTH);
    private static final Beats BURST_OUT = Beats
            .from(BodyPose.torso(30, 0, 0).stand(2.4, -3, 2.4, 3).head(18, .4))
            .to(1.6F, BodyPose.torso(36, 0, 0).stand(2.4, -3, 2.4, 3).head(20, .4), Ease.SMOOTH)
            .to(3.4F, BodyPose.torso(-28, 0, 0).hips(0, .8).lift(1.4).stand(5, -3, 5, 3).head(-18, 0), Ease.SNAP)
            .to(8, BodyPose.torso(-18, 0, 0).hips(0, .4).stand(4.6, -3, 4.6, 3).head(-12, 0), Ease.SMOOTH)
            .to(17, BodyPose.torso(8, 0, 0).stand(2, -3, 2, 3).head(4, .1), Ease.SMOOTH);
    /** Caught as the wood closed: one arm still going up, bent like a trunk bends. It never breathes. */
    private static final Beats WOODEN = Beats
            .from(BodyPose.torso(8, 0, 0).stand(2, -3, 2, 3))
            .to(8, BodyPose.torso(-10, 16, 13).hips(.6, 0).stand(2.6, -2.4, 2.6, 2.4).head(-10, .1), Ease.SMOOTH);
    /** Out of the split trunk, stiff, onto a leg that has forgotten how. */
    private static final Beats STEP_OUT = Beats
            .from(BodyPose.torso(-10, 14, 10).stand(2.6, -2.4, 2.6, 2.4).head(-8, .1))
            .to(4, BodyPose.torso(36, 4, 8).hips(.4, 1.6).stand(2, -8, 2, 5).head(12, .3), Ease.DRIVE)
            .to(9, BodyPose.torso(28, -4, -4).hips(-.2, .8).stand(2, -6.6, 2, 5).head(12, .3), Ease.SMOOTH)
            .to(17, BodyPose.torso(3, 0, 0).stand(1.4, -4, 1.4, 3.6), Ease.SMOOTH);

    // ---- The signatures, the Supers, the awakening

    /** Both palms on the ground, and they stay there while the year goes by. */
    private static final Beats PALMS = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, .4).stand(3, -4, 3, 4))
            .to(3, BodyPose.torso(72, 8, 4).stand(2.4, -8, 2.4, 8).head(-20, .1), Ease.DRIVE)
            .hold(30)
            .to(39, BodyPose.torso(-4, 0, 0).stand(2, -4, 2, 4).head(-4, .1), Ease.SMOOTH);
    /** Something enormous by the scruff in each hand, and up: it comes slowly, then all at once. */
    private static final Beats ARISE = Beats
            .from(BodyPose.torso(44, 0, 0).hips(0, -.6).stand(4.6, -4, 4.6, 4).head(4, .2))
            .to(5, BodyPose.torso(52, 0, 0).hips(0, -.8).stand(5, -4, 5, 4).head(4, .2), Ease.SMOOTH)
            .to(13, BodyPose.torso(22, 0, 0).hips(0, -.4).stand(4.6, -4, 4.6, 4).head(-6, .1), Ease.SMOOTH)
            .to(GrowthGeometry.WALK_UP, BodyPose.torso(-22, 0, 0).hips(0, .6).lift(1).stand(3.6, -4, 3.6, 4).head(-14, 0), Ease.DRIVE)
            .to(29, BodyPose.torso(-6, 0, 0).stand(2, -4, 2, 4).head(-6, 0), Ease.SMOOTH);
    /** Two arms laid open on the ground, then shut like a book, and held shut. */
    private static final Beats TRAP = Beats
            .from(BodyPose.torso(26, 0, 0).hips(0, .4).stand(3.4, -4, 3.4, 4).head(-6, .1))
            .to(5, BodyPose.torso(36, 0, 0).hips(0, .2).stand(4, -4.6, 4, 4.6).head(-12, .1), Ease.SMOOTH)
            .to(GrowthGeometry.TRAP_SHUTS - 1, BodyPose.torso(34, 0, 0).hips(0, .2).stand(4, -4.6, 4, 4.6).head(-12, .1), Ease.SMOOTH)
            .to(GrowthGeometry.TRAP_SHUTS + 1, BodyPose.torso(8, 0, 0).hips(0, 1.6).stand(3, -6.4, 3, 5.6).head(-4, .1), Ease.DRIVE)
            .to(GrowthGeometry.TRAP_SHUTS + 7, BodyPose.torso(12, 0, 0).hips(0, 1).stand(3, -6, 3, 5.4).head(-4, .1), Ease.SMOOTH);
    /** From the roots: down for it, a long rise, and the arms go on opening after the back is straight. */
    private static final Beats CALL_UP = Beats
            .from(BodyPose.torso(30, 0, 0).hips(0, -.4).stand(3.4, -3, 3.4, 3).head(14, .3))
            .to(6, BodyPose.torso(40, 0, 0).hips(0, -.6).stand(4, -3, 4, 3).head(16, .3), Ease.SMOOTH)
            .to(18, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-20, 0), Ease.SMOOTH)
            .to(29, BodyPose.torso(-8, 0, 0).stand(2.4, -3, 2.4, 3).head(-10, 0), Ease.SMOOTH);
    /** Down in the ash on one knee, looking at the one hand; then up out of it with everything else. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(40, 12, 8).stand(3, -6, 3.4, 6).head(20, .3))
            .to(8, BodyPose.torso(48, 16, 12).hips(.4, -.4).stand(3.2, -6.6, 3.6, 6.6).head(24, .3), Ease.SMOOTH)
            .to(OvergrowthWakes.SHOOTS + 9, BodyPose.torso(36, 12, 8).hips(.4, -.4).stand(3.2, -6.4, 3.6, 6.4).head(14, .3), Ease.SMOOTH)
            .to(AWAKENED - 3, BodyPose.torso(42, 14, 10).hips(.4, -.4).stand(3.2, -6.4, 3.6, 6.4).head(20, .3), Ease.SMOOTH)
            .to(AWAKENED + 3, BodyPose.torso(-24, 0, 0).hips(0, .8).lift(1.4).stand(3, -3.4, 3, 3.4).head(-18, 0), Ease.DRIVE)
            .to(AWAKENED + 12, BodyPose.torso(-15, 0, 0).stand(3, -3.4, 3, 3.4).head(-14, 0), Ease.SMOOTH)
            .to(AWAKENED + 28, BodyPose.torso(3, 0, 0).stand(1.6, -3.4, 1.6, 3.2).head(8, .3), Ease.SMOOTH);

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case OG_SOW -> SOW.at(age);
            case OG_FEED -> breathe(FEED, age, 8, 16, 1.2);
            case OG_SOW_THROW -> SOW_THROW.at(age);
            case OG_SCATTER -> SCATTER.at(age);
            // Shrugged from side to side while they come off.
            case OG_SHAKE -> SHAKE.at(age).sway(0, 16 * Math.sin(age * 1.15) * Beats.settled(age, 1) * (1 - Beats.move(age, 14, 20, Ease.SMOOTH)), 0, 0, 0);
            case OG_SLAP -> SLAP.at(age);
            case OG_PRESS -> PRESS.at(age);
            case OG_MAST -> MAST.at(age);
            case OG_REACH -> REACH.at(age);
            case OG_HAUL -> HAUL.at(age);
            case OG_COIL -> COIL.at(age);
            case OG_TRIP -> TRIP.at(age);
            case OG_BEND_DOWN -> BEND_DOWN.at(age);
            case OG_WRAP -> WRAP.at(age);
            case OG_KNOT -> KNOT.at(age);
            case OG_STEP_ON -> STEP_ON.at(age);
            case OG_RAISE -> RAISE.at(age);
            case OG_TRAIL -> TRAIL.at(age);
            case OG_BOWER -> BOWER.at(age);
            case OG_CANE -> CANE.at(age);
            case OG_DRAW -> breathe(DRAW, age, 6, 22, 1.6);
            case OG_HOLLOW -> HOLLOW.at(age);
            case OG_HEAVE -> HEAVE.at(age);
            case OG_RIDE_UP -> RIDE_UP.at(age);
            case OG_LEAP -> LEAP.at(age);
            case OG_STOMP -> STOMP.at(age);
            case OG_LANDED -> LANDED.at(age);
            // Swinging a little under the clock, as anything on one string does.
            case OG_DRIFT -> DRIFT.at(age).sway(Beats.wave(age, 46, 5) * Beats.settled(age, 6), 0, Beats.wave(age + 9, 58, 5) * Beats.settled(age, 6), 0, 0);
            case OG_WHIP -> WHIP.at(age);
            case OG_WHIP_BACK -> WHIP_BACK.at(age);
            case OG_SNAP_BACK -> SNAP_BACK.at(age);
            case OG_SWEEP -> SWEEP.at(age);
            case OG_SWAY -> SWAY.at(age);
            case OG_SWAY_RIGHT -> SWAY_SIDE.at(age);
            case OG_SWAY_LEFT -> SWAY_SIDE.at(age).mirrored();
            case OG_BACKBEND -> BACKBEND.at(age);
            case OG_GATHER -> GATHER.at(age);
            case OG_SPRING -> breathe(SPRING, age, 8, 14, 1.4);
            case OG_PICK -> PICK.at(age);
            case OG_PLUCK -> PLUCK.at(age);
            case OG_PASS -> PASS.at(age);
            case OG_QUILLS -> QUILLS.at(age);
            case OG_WILD -> WILD.at(age);
            case OG_BURST_OUT -> BURST_OUT.at(age);
            case OG_WOODEN -> WOODEN.at(age);
            case OG_STEP_OUT -> STEP_OUT.at(age);
            case OG_PALMS -> PALMS.at(age);
            case OG_ARISE -> ARISE.at(age);
            case OG_TRAP -> TRAP.at(age);
            case OG_CALL_UP -> CALL_UP.at(age);
            case OG_AWAKEN -> AWAKEN.at(age).sway(0, 0, Beats.wave(age, 3, .8) * (1 - Beats.move(age, AWAKENED - 4, AWAKENED, Ease.SMOOTH)), 0, 0);
            default -> BodyPose.NONE;
        };
    }

    /** Held: it goes on moving a little, as if there were wind. */
    private static BodyPose breathe(Beats held, float age, float from, float period, double size) {
        double k = Beats.settled(age, from);
        return held.at(age).sway(Beats.wave(age, period, size) * k, 0, Beats.wave(age + period * .3F, period * 1.4F, size * .8) * k, 0, 0);
    }
}
