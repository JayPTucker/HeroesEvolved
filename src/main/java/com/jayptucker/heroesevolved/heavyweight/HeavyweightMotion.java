package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.newpower.Press;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;

/**
 * How a Heavyweight's body moves: like somebody who has carried things all their life. The hips go under first and the
 * load comes up last; nothing is done with the arms that the legs could do. Four families. <b>Under</b> (grab, heave,
 * scoop, slab, set, the rug, buckled): low, wide, back flat, then up through the legs. <b>Carry</b> (one shoulder, both,
 * overhead, the roof, the house): still above, all of the work in planted feet, tipped away from the load. <b>Drive</b>
 * (barge, push, forearm, ribs, come down): one shoulder in front and the back foot behind it. <b>Let go</b> (throw, spin
 * out, over the hip, over we go): the whole body round, and a beat with nothing on it. Arms: {@code client/HeavyweightPoses}.
 */
public final class HeavyweightMotion {
    /** The charge of the awakening: it comes down, the hands go up, and by here it is held. */
    public static final int AWAKENED = 30;
    /** The held pull, from when it starts to show: until something comes loose. */
    public static final int LOOSE = STRAINS - Press.HOLD, UP = LOOSE + HEAVES;

    // Under.

    private static final BodyPose DEEP = BodyPose.torso(50, 0, 0).hips(0, -2).stand(4.2, -3, 4.2, 4).head(-20, .2);
    private static final BodyPose SHOULDERED = BodyPose.torso(3, 6, 5).hips(1, 0).stand(2.2, -2, 2.2, 2.4);

    /** Under it and up: hips down behind the hands, then the legs straighten and the shoulder arrives beneath. */
    private static final Beats GRAB = Beats.from(BodyPose.torso(34, 10, -4).hips(0, -1).stand(3, -4, 3, 5).head(-10, .2))
            .to(2, DEEP, Ease.SNAP).hold(GRIPS)
            .to(LIFTS + 1, BodyPose.torso(16, -12, -8).hips(-1.2, 1).stand(3.4, -3, 3.4, 4).head(-4, .3), Ease.DRIVE)
            .to(RISES, BodyPose.torso(-6, 4, 6).hips(1.2, 0).lift(1).stand(2.4, -2.4, 2.4, 3).head(4, .2), Ease.SNAP)
            .to(14, SHOULDERED, Ease.SMOOTH);
    /** The long pull: everything in the legs and nothing moving; then it comes, all at once, and goes up over the head. */
    private static final Beats HEAVE = Beats.from(BodyPose.torso(52, 0, 0).hips(0, -2.4).stand(5, -3.4, 5, 4.4).head(-22, .2))
            .to(LOOSE - 1, BodyPose.torso(42, 0, 0).hips(0, -3.2).stand(5.4, -3.6, 5.4, 4.8).head(-34, .2), Ease.SMOOTH)
            .to(LOOSE + 3, BodyPose.torso(8, 0, 0).hips(0, 1.6).stand(4.4, -3, 4.4, 4).head(-14, .2), Ease.DRIVE)
            .to(LOOSE + 6, BodyPose.torso(20, 0, 0).hips(0, -1).stand(5, -3, 5, 4).head(-10, .2), Ease.SMOOTH)
            .to(UP, BodyPose.torso(-8, 0, 0).hips(0, .6).lift(.8).stand(3.2, -3, 3.2, 3.4).head(-12, .2), Ease.DRIVE)
            .to(UP + 7, BodyPose.torso(0, 0, 0).stand(3, -2.6, 3, 3), Ease.SMOOTH);
    /** Out of the air: up on the toes after it, and folded round it as it comes in. */
    private static final Beats SNATCH = Beats.from(BodyPose.torso(-16, 34, 8).lift(1.6).head(-14, .2))
            .to(1.5F, BodyPose.torso(-20, 44, 10).lift(2).head(-16, .2), Ease.SNAP)
            .to(4, BodyPose.torso(26, -18, -10).hips(-1, -.4).stand(2.6, -4, 2.6, 4).head(6, .3), Ease.DRIVE)
            .to(8, BodyPose.torso(-3, 6, 6).hips(1, 0).stand(2.2, -2.6, 2.2, 2.6), Ease.SNAP)
            .to(14, SHOULDERED, Ease.SMOOTH);
    /** On the run: one shoulder down to the knee and through, without a step lost. */
    private static final Beats SCOOP = Beats.from(BodyPose.torso(46, -34, -18).hips(0, 1.6).head(-14, .1))
            .to(1.5F, BodyPose.torso(62, -42, -22).hips(0, 2).head(-24, .1), Ease.SNAP)
            .to(5, BodyPose.torso(16, 12, 8).hips(1, .4).head(-4, .2), Ease.DRIVE)
            .to(9, BodyPose.torso(-4, 4, 7).hips(1, 0), Ease.SNAP)
            .to(16, BodyPose.torso(3, 6, 5).hips(1, 0), Ease.SMOOTH);
    /** For a friend: down on a knee with the back offered, waiting, and up slowly. */
    private static final Beats GENTLE = Beats.from(BodyPose.torso(20, 0, 0).stand(2.6, -4, 2.6, 5).head(0, .2))
            .to(5, BodyPose.torso(38, 0, 0).hips(0, -1).stand(2.6, -8, 2.6, 7).head(-6, .3), Ease.SMOOTH).hold(9)
            .to(18, BodyPose.torso(4, 0, 0).stand(2.4, -2.4, 2.4, 2.8), Ease.SMOOTH);
    /** The arm that swung, taken and turned: a half step in, the hip against theirs. */
    private static final Beats ARMLOCK = Beats.from(BodyPose.torso(4, 26, 4).hips(.6, .6).stand(1.6, -4, 1.6, 4).aim(1, 0))
            .to(2, BodyPose.torso(10, 40, 6).hips(.8, 1.2).stand(1.8, -5.4, 1.8, 5).aim(1, 0), Ease.SNAP)
            .to(5, BodyPose.torso(16, -30, -8).hips(-1, .4).stand(3.4, -4, 3.4, 4).head(4, .2), Ease.DRIVE)
            .to(18, BodyPose.torso(12, -24, -6).hips(-.8, .2).stand(3.2, -3.6, 3.2, 3.6).head(2, .2), Ease.SMOOTH);
    /** The ground itself: fingers down either side of it, the back straight, up in two pulls. */
    private static final Beats SLAB = Beats.from(BodyPose.torso(72, 0, 0).hips(0, -1).stand(5, -4, 5, 5).head(-26, .1))
            .to(3, BodyPose.torso(76, 0, 0).hips(0, -1.6).stand(5.4, -4.6, 5.4, 5.4).head(-30, .1), Ease.SNAP)
            .to(6, BodyPose.torso(46, 0, 0).hips(0, -2.4).stand(5, -4, 5, 5).head(-26, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(50, 0, 0).hips(0, -2).stand(5, -4, 5, 5).head(-24, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(-10, 0, 0).hips(0, .8).lift(1).stand(3.6, -3, 3.6, 3.4).head(-10, .2), Ease.DRIVE)
            .to(22, BodyPose.torso(0, 0, 0).stand(3, -2.6, 3, 3), Ease.SMOOTH);
    /** One in each hand, wide; and together. */
    private static final Beats TWO = Beats.from(BodyPose.torso(18, 0, 0).stand(3.4, -3, 3.4, 3).head(4, .2))
            .to(4, BodyPose.torso(-16, 0, 0).hips(0, -.6).stand(4.4, -3.4, 4.4, 3.4).head(-6, .2), Ease.SMOOTH)
            .to(6, BodyPose.torso(22, 0, 0).hips(0, 1).stand(4, -3.6, 4, 3.6).head(10, .2), Ease.DRIVE).hold(9)
            .to(18, BodyPose.torso(2, 0, 0).stand(2.6, -2.4, 2.6, 2.6), Ease.SMOOTH);
    /** Down again the way it came up. */
    private static final Beats SET = Beats.from(BodyPose.torso(2, 4, 3).stand(2.6, -2.6, 2.6, 3))
            .to(6, BodyPose.torso(48, 0, 0).hips(0, -2).stand(4, -3, 4, 4).head(-12, .2), Ease.SMOOTH).hold(9)
            .to(18, BodyPose.torso(2, 0, 0).stand(1.4, -1.6, 1.4, 2), Ease.SMOOTH);

    // Let go.

    /** Off the shoulder: the front foot plants, the hips turn, and it leaves flat and hard. */
    private static final Beats THROW = Beats.from(BodyPose.torso(-8, -34, -10).hips(-.4, -.8).stand(1.6, -5.4, 1.6, 4.6))
            .to(1.2F, BodyPose.torso(-10, -42, -12).hips(-.6, -1).stand(1.8, -5.8, 1.8, 4.8), Ease.SNAP)
            .to(THROWS, BodyPose.torso(24, 34, 10).hips(.6, 2).stand(1.4, -6.6, 1.4, 5.6).head(-4, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(34, 48, 12).hips(.8, 2.2).stand(1.4, -7, 1.4, 6).head(-10, .1), Ease.SNAP)
            .to(16, BodyPose.torso(2, 8, 0).stand(1, -3, 1, 2.6), Ease.SMOOTH);
    /** With both hands, from as high as they reach and as far back as they bend. */
    private static final Beats THROW_BIG = Beats.from(BodyPose.torso(-14, 0, 0).hips(0, -1.4).stand(3, -4.4, 3, 3.6).head(-6, .2))
            .to(3, BodyPose.torso(-26, 0, 0).hips(0, -2.4).lift(.6).stand(3, -5, 3, 3.6).head(4, .2), Ease.SMOOTH)
            .to(THROWS_BIG, BodyPose.torso(38, 0, 0).hips(0, 2.4).stand(2.6, -7, 2.6, 5.6).head(-22, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(56, 0, 0).hips(0, 2).stand(2.6, -7.4, 2.6, 6).head(-30, .1), Ease.SNAP)
            .to(20, BodyPose.torso(4, 0, 0).stand(1.8, -3, 1.8, 3), Ease.SMOOTH);
    private static final Beats SHOVE = Beats.from(BodyPose.torso(4, 0, 0).hips(0, -1).stand(1.4, -4, 1.4, 3.6).head(-4, 0).aim(1, 1))
            .to(SHOVES, BodyPose.torso(16, 0, 0).hips(0, 2.4).stand(1.2, -6.4, 1.2, 5).head(-14, 0).aim(1, 1), Ease.DRIVE).hold(5)
            .to(14, BodyPose.torso(2, 0, 0).stand(1, -3, 1, 2.6).aim(1, 1), Ease.SMOOTH);
    /** Leaning right back against what is going round. The whole body's turn is the renderer's. */
    private static final BodyPose SPUN = BodyPose.torso(-22, 0, 0).hips(0, -2.2).head(10, .2);
    private static final Beats SPIN_OUT = Beats.from(SPUN)
            .to(2, BodyPose.torso(12, 40, 14).hips(.6, 2.4).stand(2, -6, 2, 5).head(-8, .1), Ease.DRIVE)
            .to(5, BodyPose.torso(8, 62, 18).hips(.8, 2).stand(2, -6.4, 2, 5).head(-6, 0), Ease.SNAP)
            .to(18, BodyPose.torso(0, 10, 2).stand(1.2, -3, 1.2, 2.6), Ease.SMOOTH);
    /** Straight down: up onto the toes with it, then everything at the ground. */
    private static final Beats SPIKE = Beats.from(BodyPose.torso(-18, 0, 0).lift(2).head(-6, .2))
            .to(2, BodyPose.torso(-26, 0, 0).lift(2.6).head(0, .2), Ease.SNAP)
            .to(4, BodyPose.torso(64, 6, 0).hips(0, -1).stand(4.4, -3.4, 4.4, 3.8).head(-10, .2), Ease.DRIVE).hold(8)
            .to(18, BodyPose.torso(6, 0, 0).stand(2, -2.4, 2, 2.4), Ease.SMOOTH);
    /** Bowled: one knee nearly down, the arm swung through low. */
    private static final Beats ROLL_OUT = Beats.from(BodyPose.torso(22, -36, -10).hips(0, -1).stand(1.4, -6, 1.4, 5))
            .to(THROWS, BodyPose.torso(56, 22, 8).hips(.4, 1.6).stand(1.4, -8, 1.4, 7.4).head(-26, .1), Ease.DRIVE)
            .to(7, BodyPose.torso(50, 38, 10).hips(.6, 1.8).stand(1.4, -8.4, 1.4, 7.6).head(-28, .1), Ease.SNAP)
            .to(18, BodyPose.torso(4, 8, 0).stand(1.2, -3, 1.2, 2.6), Ease.SMOOTH);
    /** Over the hip, behind: the turn goes the wrong way for a throw, which is why nobody expects it. */
    private static final Beats HIP = Beats.from(BodyPose.torso(20, 30, 12).hips(1.4, 0).stand(3.2, -3, 3.2, 3))
            .to(2, BodyPose.torso(40, 20, 18).hips(2, .6).stand(3.8, -3.4, 3.8, 3.4).head(2, .3), Ease.SNAP)
            .to(5, BodyPose.torso(-20, -64, -18).hips(-1.6, -.8).stand(4, -3.4, 4, 3.4).head(6, .6), Ease.DRIVE)
            .to(18, BodyPose.torso(0, -12, -2).stand(1.6, -2.6, 1.6, 2.6), Ease.SMOOTH);

    // Come Down.

    private static final Beats SINK = Beats.from(BodyPose.torso(16, 0, 0).stand(2.6, -3, 2.6, 3.4).head(-6, .2))
            .to(SINKS, BodyPose.torso(44, 0, 0).hips(0, -1.6).stand(4.4, -5, 4.4, 6).head(-30, .1), Ease.SMOOTH)
            .to(SINK_FULL, BodyPose.torso(58, 0, 0).hips(0, -2.6).stand(5.6, -6.4, 5.6, 7.4).head(-42, .1), Ease.SMOOTH);
    /** Off both feet, long and open, the load left hanging behind for a moment. */
    private static final Beats LEAP = Beats.from(BodyPose.torso(20, 0, 0).lift(1).head(-20, .1))
            .to(2, BodyPose.torso(-22, 8, 0).lift(3).head(-14, .2), Ease.SNAP)
            .to(12, BodyPose.torso(-12, 4, 0).head(-4, .2), Ease.SMOOTH)
            .to(20, BodyPose.torso(20, 0, 0).head(6, .2), Ease.SMOOTH);
    /** Coming down: folded over the ground they have picked. */
    private static final Beats FALL = Beats.from(BodyPose.torso(-10, 0, 0).head(8, .2)).to(6, BodyPose.torso(34, 0, 0).head(-4, .2), Ease.SMOOTH);
    /** One fist, one knee; and a beat before they stand up into it. */
    private static final Beats LAND = Beats.from(BodyPose.torso(60, 32, 12).stand(2.4, -8.4, 2.4, 8).head(6, .3)).hold(5)
            .to(8, BodyPose.torso(54, 26, 10).stand(2.4, -8, 2.4, 7.6).head(-20, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(4, 4, 0).stand(1.6, -2.8, 1.6, 2.8), Ease.SMOOTH);
    private static final Beats KNEES = Beats.from(BodyPose.torso(-14, 0, 0).head(6, .2)).to(4, BodyPose.torso(-26, 0, 0).hips(0, 1.4).head(24, .2), Ease.SNAP);
    /** All along one side, elbow leading: it comes down as a line. */
    private static final Beats ELBOW = Beats.from(BodyPose.torso(-10, -20, -10).lift(2).head(0, .2))
            .to(3, BodyPose.torso(-18, -44, -24).lift(2).head(6, .4), Ease.SMOOTH)
            .to(7, BodyPose.torso(40, 50, 34).hips(1, 0).stand(3, -7, 3, 7).head(10, .4), Ease.DRIVE).hold(12)
            .to(24, BodyPose.torso(6, 6, 2).stand(1.8, -3, 1.8, 3), Ease.SMOOTH);
    private static final BodyPose PINNED = BodyPose.torso(48, 14, 4).hips(0, .4).stand(3, -7.4, 3, 7).head(8, .4);

    // Barge.

    private static final Beats BARGE = Beats.from(BodyPose.torso(20, -10, -4).hips(0, 0).head(-4, .1))
            .to(3, BodyPose.torso(42, -34, -12).hips(0, 1.6).head(-20, 0), Ease.SNAP);
    private static final Beats BARGE_END = Beats.from(BodyPose.torso(34, -30, -10).hips(0, 1.6).stand(1.6, -5, 1.6, 6).head(-14, 0))
            .to(3, BodyPose.torso(26, 24, 8).hips(.4, 2.4).stand(1.6, -7.6, 1.6, 6.4).head(-10, .1), Ease.DRIVE)
            .to(16, BodyPose.torso(2, 6, 0).stand(1.2, -3, 1.2, 3), Ease.SMOOTH);
    /** The whole length of the body one straight line into the wall. */
    private static final Beats PUSH = Beats.from(BodyPose.torso(18, 0, 0).hips(0, .6).stand(1.4, -3, 1.4, 5).head(-4, 0).aim(1, 1))
            .to(4, BodyPose.torso(34, 0, 0).hips(0, 2.6).stand(1.6, -5, 1.6, 8.6).head(18, 0).aim(1, 1), Ease.SNAP)
            .to(PUSHES, BodyPose.torso(40, 0, 0).hips(0, 3.2).stand(1.8, -6.4, 1.8, 9.4).head(24, 0).aim(1, 1), Ease.SMOOTH);
    private static final Beats UNDER_ARM = Beats.from(BodyPose.torso(54, -30, -16).hips(0, 1).head(-16, .2))
            .to(3, BodyPose.torso(66, 10, 12).hips(.6, 1.6).head(-20, .2), Ease.SNAP)
            .to(8, BodyPose.torso(8, 30, 8).hips(.6, .4).stand(2.2, -4, 2.2, 4), Ease.DRIVE);

    // Got It.

    private static final Beats READY = Beats.from(BodyPose.torso(8, 0, 0).stand(2.4, -3, 2.4, 3).head(0, .2).aim(1, 1))
            .to(2, BodyPose.torso(18, 0, 0).hips(0, -1).stand(3.6, -4.4, 3.6, 4).head(-6, .1).aim(1, 1), Ease.SNAP);
    /** Taken in the hands and sunk with: the ground has it, not the arms. */
    private static final Beats CAUGHT = Beats.from(BodyPose.torso(-10, 6, 2).hips(0, -1.4).stand(3.4, -4.4, 3.4, 4.6).aim(1, 1))
            .to(3, BodyPose.torso(24, -6, -2).hips(0, -2.2).stand(4.2, -4.8, 4.2, 5.4).head(-10, .1).aim(1, 0), Ease.SNAP)
            .to(14, BodyPose.torso(4, 0, 0).stand(2.2, -3, 2.2, 3), Ease.SMOOTH);
    private static final Beats SHIELD = Beats.from(BodyPose.torso(6, 0, 0).stand(2.6, -3, 2.6, 3))
            .to(3, BodyPose.torso(20, 26, 8).hips(.4, .6).stand(3.2, -5.6, 3.2, 5.4).head(8, .1), Ease.SNAP);
    private static final Beats PLOUGH = Beats.from(BodyPose.torso(16, 0, 0).hips(0, .6).head(0, .1)).to(3, BodyPose.torso(36, 0, 0).hips(0, 2).head(-22, 0), Ease.SNAP);
    /** On one knee, straight up under it. */
    private static final Beats ROOF = Beats.from(BodyPose.torso(10, 0, 0).stand(3, -3, 3, 4))
            .to(4, BodyPose.torso(-4, 0, 0).hips(0, -.6).stand(3.2, -8, 3.2, 8).head(-10, .2), Ease.SNAP);
    /** Their fist in one hand; down they go to it. */
    private static final Beats SQUEEZE = Beats.from(BodyPose.torso(-4, 20, 2).stand(1.8, -4, 1.8, 4).aim(1, 0))
            .to(3, BodyPose.torso(2, 28, 4).hips(.4, .6).stand(2, -4.6, 2, 4.6).head(4, 0).aim(1, 0), Ease.SNAP)
            .to(16, BodyPose.torso(16, 30, 6).hips(.4, 1).stand(2.2, -5, 2.2, 5).head(12, 0), Ease.SMOOTH)
            .to(22, BodyPose.torso(2, 8, 0).stand(1.4, -3, 1.4, 3), Ease.SMOOTH);

    // Grappler.

    /** The forearm, like a bar: from the far hip, and the front foot lands with it. */
    private static final Beats FOREARM = Beats.from(BodyPose.torso(6, -12, -3).hips(0, 0).stand(1, -4, 1.4, 4))
            .to(1.5F, BodyPose.torso(16, 34, 7).hips(.4, 1.6).stand(1, -6.2, 1.2, 5.4).head(0, 0), Ease.DRIVE).hold(3)
            .to(10, BodyPose.torso(4, 10, 2).stand(1, -4, 1.2, 3.6), Ease.SMOOTH);
    /** A shoulder up under the ribs: from low, and it lifts. */
    private static final Beats RIBS = Beats.from(BodyPose.torso(46, -20, -16).hips(0, 1).stand(2.4, -5.6, 2.4, 5).head(-14, .1))
            .to(2, BodyPose.torso(14, -40, -20).hips(-.6, 2.4).lift(.6).stand(1.8, -5.6, 1.8, 4.4).head(-6, .1), Ease.DRIVE).hold(4)
            .to(11, BodyPose.torso(4, -6, -2).stand(1.2, -3.6, 1.2, 3.4), Ease.SMOOTH);
    /** Both arms round them, and all the way over backwards. */
    private static final Beats OVER_IT = Beats.from(BodyPose.torso(30, 0, 0).hips(0, 1.6).stand(2.6, -5, 2.6, 4).head(0, .2))
            .to(2, BodyPose.torso(20, 0, 0).hips(0, 2.2).stand(3, -5, 3, 4).head(-4, .2), Ease.SNAP)
            .to(7, BodyPose.torso(-46, 0, 0).hips(0, 1).lift(1.6).stand(3, -5, 3, 3).head(-20, .2), Ease.DRIVE).hold(10)
            .to(18, BodyPose.torso(0, 0, 0).stand(1.6, -3, 1.6, 3), Ease.SMOOTH);
    /** What they are carrying, swung: the weight goes first and the body is dragged round after it. */
    private static final Beats CLUB = Beats.from(BodyPose.torso(2, -52, -12).hips(-.8, -.6).stand(2.4, -4.4, 2.4, 4.4))
            .to(3, BodyPose.torso(22, 48, 12).hips(.8, 1.8).stand(2, -6.4, 2, 5.6).head(0, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(16, 66, 14).hips(1, 1.4).stand(2.2, -6.4, 2.2, 5.6).head(2, 0), Ease.SNAP)
            .to(12, BodyPose.torso(6, 30, 6).stand(1.8, -4, 1.8, 4), Ease.SMOOTH);
    private static final Beats CLUB_BACK = Beats.from(BodyPose.torso(10, 58, 12).hips(.8, .4).stand(2.2, -4.6, 2.2, 4.6))
            .to(3, BodyPose.torso(18, -44, -12).hips(-.8, 1.8).stand(2, -5.6, 2, 6.4).head(0, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(10, -60, -14).hips(-1, 1.4).stand(2.2, -5.6, 2.2, 6.4).head(2, 0), Ease.SNAP)
            .to(12, BodyPose.torso(4, -16, -4).stand(1.8, -4, 1.8, 4), Ease.SMOOTH);
    /** The flat of a boot, with everything they are holding sat back over the other leg. */
    private static final Beats BOOT = Beats.from(BodyPose.torso(-6, 16, -6).hips(-1, -.6).stand(0, 6, 1, -1))
            .to(1.8F, BodyPose.torso(-24, 22, -10).hips(-1.2, -.8).stand(0, 12.5, 1.2, -1).head(8, .1), Ease.DRIVE).hold(4)
            .to(13, BodyPose.torso(2, 6, 0).stand(1.2, -3, 1.2, 3), Ease.SMOOTH);
    /** Slip Under: a drop and a slide, nose to their knees. */
    private static final Beats SLIP = Beats.from(BodyPose.torso(34, 0, 0).hips(0, -1).head(-10, .2))
            .to(3, BodyPose.torso(68, 0, 0).hips(0, 1).head(-30, .2), Ease.SNAP)
            .to(12, BodyPose.torso(6, 0, 0), Ease.SMOOTH);
    private static final Beats TUCK = Beats.from(BodyPose.torso(50, 20, 10).head(30, .3)).to(3, BodyPose.torso(86, 26, 14).head(40, .4), Ease.SNAP).hold(8).to(14, BodyPose.torso(8, 0, 0), Ease.SMOOTH);
    /** With all that on them they don't get out of the way: they lean in and take it. */
    private static final Beats LEAN = Beats.from(BodyPose.torso(10, 0, 0).stand(3, -3.4, 3, 3.6))
            .to(2, BodyPose.torso(26, -30, -14).hips(-.8, 1.2).stand(4, -5, 4, 6).head(18, .3), Ease.SNAP).hold(8)
            .to(14, BodyPose.torso(4, 0, 0).stand(2.4, -3, 2.4, 3), Ease.SMOOTH);
    private static final Beats SUPLEX = Beats.from(BodyPose.torso(40, 0, 0).hips(0, 2).stand(3, -4.6, 3, 4).head(6, .2))
            .to(3, BodyPose.torso(26, 0, 0).hips(0, 2.6).stand(3.4, -4.6, 3.4, 4).head(0, .2), Ease.SNAP)
            .to(9, BodyPose.torso(-58, 0, 0).hips(0, 1.6).lift(2).stand(3.4, -5, 3.4, 2.6).head(-24, .2), Ease.DRIVE).hold(13)
            .to(22, BodyPose.torso(0, 0, 0).stand(1.6, -3, 1.6, 3), Ease.SMOOTH);

    // The tree's.

    private static final Beats GIVE = Beats.from(BodyPose.torso(-4, -16, -4).stand(1.8, -4, 1.8, 4))
            .to(4, BodyPose.torso(26, 10, 2).hips(0, 2).stand(1.6, -5.8, 1.6, 5).head(-8, .1), Ease.DRIVE).hold(7)
            .to(16, BodyPose.torso(-4, 0, 0).hips(0, -.6).stand(1.2, -2.6, 1.2, 2.6), Ease.SMOOTH);
    private static final Beats PUNT = Beats.from(BodyPose.torso(14, -18, -6).hips(-.6, 0).stand(.6, -7, 1, 1))
            .to(2.5F, BodyPose.torso(20, -26, -8).hips(-.8, .4).stand(.6, -10, 1, 1).head(4, .1), Ease.SMOOTH)
            .to(4.5F, BodyPose.torso(-22, 24, 4).hips(-.8, 1).lift(.8).stand(.4, 14, 1, -1).head(6, .1), Ease.DRIVE)
            .to(8, BodyPose.torso(-28, 28, 6).hips(-.8, .8).lift(1).stand(.4, 15, 1, -1).head(10, .1), Ease.SNAP)
            .to(18, BodyPose.torso(2, 4, 0).stand(1.2, -3, 1.2, 3), Ease.SMOOTH);
    /** A hand down to somebody, and up: the shoulders do none of it. */
    private static final Beats HAUL = Beats.from(BodyPose.torso(40, 26, 10).hips(0, .6).stand(2.6, -6, 2.6, 5).head(0, .3))
            .to(4, BodyPose.torso(54, 34, 14).hips(.4, .8).stand(2.8, -6.6, 2.8, 5.6).head(-4, .3), Ease.SMOOTH)
            .to(9, BodyPose.torso(-14, -24, -8).hips(-.6, -1.4).stand(3, -4, 3, 5).head(4, .2), Ease.DRIVE)
            .to(20, BodyPose.torso(2, 0, 0).stand(1.4, -2.6, 1.4, 2.6), Ease.SMOOTH);
    /** Fingers under the edge of the ground; sat back on their heels with it; and the whip, right up off their feet and down. */
    private static final Beats RUG = Beats.from(BodyPose.torso(70, 0, 0).stand(4.6, -5, 4.6, 5).head(-26, .1))
            .to(RUG_PULLS - 3, BodyPose.torso(78, 0, 0).hips(0, -.6).stand(5, -5.4, 5, 5.4).head(-34, .1), Ease.SMOOTH)
            .to(RUG_PULLS, BodyPose.torso(4, 0, 0).hips(0, -3.4).stand(4.4, -7.4, 4.4, 4).head(-6, .1), Ease.DRIVE)
            .to(RUG_WHIPS - 4, BodyPose.torso(-24, 0, 0).hips(0, -1.4).lift(2.4).stand(3.4, -4, 3.4, 3).head(4, .1), Ease.SMOOTH)
            .to(RUG_WHIPS, BodyPose.torso(66, 0, 0).hips(0, 1.6).stand(4.4, -8, 4.4, 6.4).head(-36, .1), Ease.DRIVE)
            .to(RUG_WHIPS + 10, BodyPose.torso(58, 0, 0).hips(0, 1.6).stand(4.4, -7.6, 4.4, 6).head(-34, .1), Ease.SMOOTH)
            .to(RUG_TICKS + 2, BodyPose.torso(4, 0, 0).stand(1.6, -3, 1.6, 3), Ease.SMOOTH);
    private static final Beats CLAP = Beats.from(BodyPose.torso(-12, 0, 0).stand(2, -3, 2, 3).head(2, .1))
            .to(2.5F, BodyPose.torso(16, 0, 0).hips(0, 1).stand(2.2, -4, 2.2, 3.6).head(2, .1), Ease.DRIVE).hold(6)
            .to(14, BodyPose.torso(0, 0, 0).stand(1, -2, 1, 2), Ease.SMOOTH);
    private static final BodyPose HOUSE = BodyPose.torso(14, 0, 0).hips(0, -.6).head(20, .2);
    /** Flat to the wall, one shoulder higher than the other, changing over. */
    private static BodyPose climb(float age) { float s = (float) Beats.wave(age, 14, 1); return BodyPose.torso(-4, 14 * s, 8 * s).hips(.8 * s, .6).head(-10, .2); }
    private static BodyPose ride(float age) { return BodyPose.torso(18 + Beats.wave(age, 9, 4), 24, 6 + Beats.wave(age, 13, 3)).hips(0, -.6).head(-10, .2); }

    // One More, buckled, shrugged off, the heap.

    /** It should be too much. The knees go, and stop; and they straighten up under it. */
    private static final Beats ONE_MORE = Beats.from(BodyPose.torso(26, 0, 0).hips(0, -1).stand(4, -3.6, 4, 4).head(20, .3))
            .to(7, BodyPose.torso(40, 0, 0).hips(0, -1.6).stand(5.4, -5, 5.4, 5.6).head(26, .3), Ease.SMOOTH).hold(9)
            .to(13, BodyPose.torso(-12, 0, 0).lift(1).stand(3.4, -3, 3.4, 3.2).head(-12, .2), Ease.DRIVE)
            .to(22, BodyPose.torso(0, 0, 0).stand(3, -2.6, 3, 2.8), Ease.SMOOTH);
    private static BodyPose buckled(float age) {
        float k = Beats.move(age, 0, 5, Ease.DRIVE);
        return BodyPose.torso(20, 0, 0).stand(3, -3, 3, 4).to(BodyPose.torso(64 + Beats.wave(age, 34, 3), 10, 4).hips(0, -.4).stand(3, -8, 3, 7.6).head(20, .4), k);
    }
    private static final Beats SHRUG = Beats.from(BodyPose.torso(42, 0, 0).stand(4.4, -4.4, 4.4, 5).head(24, .3))
            .to(5, BodyPose.torso(54, 0, 0).hips(0, -1).stand(5, -5, 5, 5.6).head(28, .3), Ease.SMOOTH)
            .to(8, BodyPose.torso(-20, 0, 0).lift(2).stand(3.6, -3.6, 3.6, 3.6).head(-16, .2), Ease.DRIVE)
            .to(26, BodyPose.torso(-2, 0, 0).stand(1.6, -2.4, 1.6, 2.4), Ease.SMOOTH);
    private static final Beats HEAP = Beats.from(BodyPose.torso(58, 20, 8).stand(3.4, -7, 3.4, 6.4).head(4, .3))
            .to(8, BodyPose.torso(70, 26, 10).stand(3.8, -7.8, 3.8, 7).head(16, .4), Ease.SMOOTH)
            .to(HEAP_CLOSES, BodyPose.torso(82, 0, 0).stand(4.4, -7.4, 4.4, 7).head(30, .4), Ease.SMOOTH).hold(HEAP_STANDS - 2)
            .to(HEAP_THROWS - 2, BodyPose.torso(-18, 0, 0).hips(0, -1).lift(1).stand(4, -4.4, 4, 4).head(-10, .2), Ease.DRIVE)
            .to(HEAP_THROWS + 1, BodyPose.torso(48, 0, 0).hips(0, 2.2).stand(3.4, -7.4, 3.4, 6).head(-26, .1), Ease.DRIVE)
            .to(HEAP_THROWS + 14, BodyPose.torso(4, 0, 0).stand(1.6, -3, 1.6, 3), Ease.SMOOTH);

    // The Supers.

    private static final Beats SWING = Beats.from(BodyPose.torso(56, 0, 0).hips(0, -2).stand(5, -4, 5, 5).head(-22, .1))
            .to(12, BodyPose.torso(40, 0, 0).hips(0, -3).stand(5.4, -4.4, 5.4, 5.4).head(-32, .1), Ease.SMOOTH)
            .to(SWING_LIFTS - 2, BodyPose.torso(-6, -20, -6).hips(0, -1).stand(4, -4, 4, 4).head(-4, .2), Ease.DRIVE)
            // Leaning right out against it all the way round.
            .to(SWING_LIFTS + 4, BodyPose.torso(-26, 0, 0).hips(0, -2.6).stand(4, -5.4, 4, 3).head(12, .1), Ease.SMOOTH)
            .to(SWING_LIFTS + SWING_ROUND, BodyPose.torso(-22, 0, 0).hips(0, -2.2).stand(4, -5, 4, 3).head(10, .1), Ease.SMOOTH)
            .to(SWING_LANDS - 8, BodyPose.torso(-26, 0, 0).hips(0, -1.8).lift(2.4).stand(3.4, -4, 3.4, 3).head(2, .2), Ease.SMOOTH)
            .to(SWING_LANDS, BodyPose.torso(64, 0, 0).hips(0, 2).stand(4, -8, 4, 6.4).head(-34, .1), Ease.DRIVE).hold(SWING_LANDS + 6)
            .to(SWING_LANDS + 18, BodyPose.torso(8, 0, 0).stand(2, -3, 2, 3), Ease.SMOOTH);
    private static BodyPose sky(float age) {
        if (age < SKY_LIFTS + 4) return SKY_UP.at(age);
        if (age > SKY_TICKS + 4) return SKY_GO.at(age - SKY_TICKS - 4);
        return BodyPose.torso(2 + Beats.wave(age, 31, 1.6), Beats.wave(age, 47, 1.5), 0).stand(4, -3.6, 4, 3.8).head(-16, .2);
    }
    private static final Beats SKY_UP = Beats.from(BodyPose.torso(70, 0, 0).stand(5, -4.4, 5, 5).head(-24, .1))
            .to(8, BodyPose.torso(62, 0, 0).hips(0, -2.4).stand(5.6, -5, 5.6, 5.6).head(-30, .1), Ease.SMOOTH)
            .to(SKY_LIFTS, BodyPose.torso(-8, 0, 0).lift(1).stand(4.2, -3.8, 4.2, 4).head(-20, .2), Ease.DRIVE)
            .to(SKY_LIFTS + 4, BodyPose.torso(2, 0, 0).stand(4, -3.6, 4, 3.8).head(-16, .2), Ease.SMOOTH);
    private static final Beats SKY_GO = Beats.from(BodyPose.torso(2, 0, 0).stand(4, -3.6, 4, 3.8).head(-16, .2))
            .to(6, BodyPose.torso(-26, 0, 0).hips(0, -2).stand(4, -5, 4, 3.6).head(0, .2), Ease.SMOOTH)
            .to(10, BodyPose.torso(48, 0, 0).hips(0, 2.4).stand(3.6, -7.4, 3.6, 6).head(-28, .1), Ease.DRIVE)
            .to(20, BodyPose.torso(6, 0, 0).stand(1.6, -3, 1.6, 3), Ease.SMOOTH);
    private static final Beats HANDS = Beats.from(BodyPose.torso(-6, 0, 0).stand(2.4, -3, 2.4, 3).head(4, .1))
            .to(HANDS_CLAP - 3, BodyPose.torso(-22, 0, 0).hips(0, -1).lift(1).stand(3, -4, 3, 3).head(0, .1), Ease.SMOOTH)
            .to(HANDS_CLAP, BodyPose.torso(20, 0, 0).hips(0, 1.6).stand(3, -5, 3, 4.6).head(-4, .1), Ease.DRIVE).hold(HANDS_CLAP + 4)
            .to(34, BodyPose.torso(-4, 0, 0).stand(1.6, -2.4, 1.6, 2.4).head(-4, .1), Ease.SMOOTH);

    /** Something is coming down on them. The hands go up; it lands in them; the knees go halfway, and hold. */
    private static final Beats AWAKEN = Beats.from(BodyPose.torso(20, 10, 4).stand(2, -4, 2, 4).head(-20, .1))
            .to(5, BodyPose.torso(-10, 0, 0).lift(1).stand(2.6, -3, 2.6, 3).head(-26, .1), Ease.SNAP)
            .to(10, BodyPose.torso(30, 0, 0).hips(0, -1.6).stand(5, -5, 5, 6).head(14, .2), Ease.DRIVE)
            .to(24, BodyPose.torso(36, 0, 0).hips(0, -2).stand(5.4, -5.4, 5.4, 6.4).head(16, .2), Ease.SMOOTH)
            .to(AWAKENED + 2, BodyPose.torso(-10, 0, 0).lift(1.2).stand(3.6, -3.4, 3.6, 3.4).head(-22, .1), Ease.DRIVE)
            .to(AWAKENED + 12, BodyPose.torso(-4, 0, 0).stand(3.2, -3, 3.2, 3).head(-14, .1), Ease.SMOOTH)
            .to(AWAKENED + 28, BodyPose.torso(0, 0, 0).stand(1.6, -2, 1.6, 2), Ease.SMOOTH);

    private HeavyweightMotion() {}

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case HEAVY_GRAB -> GRAB.at(age);
            case HEAVY_HEAVE -> age < LOOSE ? HEAVE.at(age).sway(Beats.wave(age, 3, 1.2), 0, 0, 0, 0) : HEAVE.at(age);
            case HEAVY_SNATCH -> SNATCH.at(age);
            case HEAVY_SCOOP -> SCOOP.at(age);
            case HEAVY_GENTLE -> GENTLE.at(age);
            case HEAVY_ARMLOCK -> ARMLOCK.at(age);
            case HEAVY_SLAB -> SLAB.at(age);
            case HEAVY_TWO -> TWO.at(age);
            // Tipped away from what is on the free hand's shoulder, breathing under it.
            case HEAVY_CARRY_ONE -> BodyPose.torso(5 + Beats.wave(age, 52, 1.2), 6, 6 + Beats.wave(age, 104, .8)).hips(1, 0).stand(1.8, -1.4, 1.8, 2).head(0, .2);
            case HEAVY_CARRY_BOTH -> BodyPose.torso(11 + Beats.wave(age, 48, 1.4), 0, 0).hips(0, -.6).stand(2.6, -1.8, 2.6, 2.4).head(-3, .2);
            case HEAVY_CARRY_OVER -> BodyPose.torso(2 + Beats.wave(age, 44, 1.2), 0, Beats.wave(age, 88, 1)).stand(3, -2.2, 3, 2.8).head(-3, .2);
            case HEAVY_THROW -> THROW.at(age);
            case HEAVY_THROW_BIG -> THROW_BIG.at(age);
            case HEAVY_SHOVE -> SHOVE.at(age);
            case HEAVY_SPIN -> BodyPose.torso(20, 0, 0).stand(2, -2, 2, 3).to(SPUN, Beats.move(age, 0, 8, Ease.SMOOTH)).sway(Beats.wave(age, 10, 3), 0, 0, 0, 0);
            case HEAVY_SPIN_OUT -> SPIN_OUT.at(age);
            case HEAVY_SPIKE -> SPIKE.at(age);
            case HEAVY_ROLL_OUT -> ROLL_OUT.at(age);
            case HEAVY_SET -> SET.at(age);
            case HEAVY_HIP -> HIP.at(age);
            case HEAVY_SINK -> SINK.at(age).sway(age > SINKS ? Beats.wave(age, 4, .6) : 0, 0, 0, 0, 0);
            case HEAVY_LEAP -> LEAP.at(age);
            case HEAVY_FALL -> FALL.at(age).sway(Beats.wave(age, 9, 2), 0, Beats.wave(age, 13, 2), 0, 0);
            case HEAVY_LAND -> LAND.at(age);
            case HEAVY_KNEES -> KNEES.at(age);
            case HEAVY_ELBOW -> ELBOW.at(age);
            case HEAVY_PIN -> PINNED.sway(Beats.wave(age, 16, 3), Beats.wave(age, 23, 3), 0, 0, 0);
            case HEAVY_BARGE -> BARGE.at(age).sway(Beats.wave(age, 5, 2), 0, Beats.wave(age, 10, 2), 0, 0);
            case HEAVY_BARGE_END -> BARGE_END.at(age);
            case HEAVY_PUSH -> PUSH.at(age).sway(Beats.wave(age, 3, .8), 0, 0, 0, 0);
            case HEAVY_UNDER_ARM -> UNDER_ARM.at(age);
            case HEAVY_READY -> READY.at(age);
            case HEAVY_CAUGHT -> CAUGHT.at(age);
            case HEAVY_SHIELD -> SHIELD.at(age).sway(Beats.wave(age, 40, 1), 0, 0, 0, 0);
            case HEAVY_PLOUGH -> PLOUGH.at(age).sway(Beats.wave(age, 6, 1.6), 0, 0, 0, 0);
            case HEAVY_ROOF -> ROOF.at(age).sway(Beats.wave(age, 36, 1.4), 0, 0, 0, 0);
            case HEAVY_SQUEEZE -> SQUEEZE.at(age);
            case HEAVY_FOREARM -> FOREARM.at(age);
            case HEAVY_RIBS -> RIBS.at(age);
            case HEAVY_OVER -> OVER_IT.at(age);
            case HEAVY_CLUB -> CLUB.at(age);
            case HEAVY_CLUB_BACK -> CLUB_BACK.at(age);
            case HEAVY_BOOT -> BOOT.at(age);
            case HEAVY_SLIP -> SLIP.at(age);
            case HEAVY_TUCK -> TUCK.at(age);
            case HEAVY_LEAN -> LEAN.at(age);
            case HEAVY_SUPLEX -> SUPLEX.at(age);
            case HEAVY_GIVE -> GIVE.at(age);
            case HEAVY_PUNT -> PUNT.at(age);
            case HEAVY_HAUL -> HAUL.at(age);
            case HEAVY_RUG -> RUG.at(age);
            case HEAVY_CLAP -> CLAP.at(age);
            case HEAVY_HOUSE -> HOUSE.sway(Beats.wave(age, 30, 1.6), 0, Beats.wave(age, 60, 1), 0, 0);
            case HEAVY_CLIMB -> climb(age);
            case HEAVY_RIDE -> ride(age);
            case HEAVY_ONE_MORE -> ONE_MORE.at(age);
            case HEAVY_BUCKLED -> buckled(age);
            case HEAVY_SHRUG -> SHRUG.at(age);
            case HEAVY_HEAP -> HEAP.at(age);
            case HEAVY_ULT_SWING -> SWING.at(age);
            case HEAVY_ULT_SKY -> sky(age);
            case HEAVY_ULT_HANDS -> HANDS.at(age);
            case HEAVY_AWAKEN -> AWAKEN.at(age);
            default -> BodyPose.NONE;
        };
    }
    /** How far round the whole body has turned, in degrees to its right: with what it swings, and over in a roll. */
    public static float round(ArmPose pose, float age) {
        return switch (pose) {
            case HEAVY_SPIN -> (float) Math.toDegrees(whirl(age));
            case HEAVY_ULT_SWING -> (float) -Math.toDegrees(swing(age));
            default -> 0;
        };
    }
}
