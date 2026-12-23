package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Redshift's body moves: a runner's, leaned so far there is nothing left to stand on, and then dead still. Moves start
 * in the hips going forward and the hands only touch things on the way past; the stop is the loudest thing they do. Four
 * families. <b>The pass</b> ({@link #strides}: palm, elbow, shoulder, line, swing, lunge, carry, meet): the legs keep the
 * run's own stride under them ({@code client/RedshiftRunPose}), the torso turns into the hand that touches. <b>The
 * stop</b> (stop, lean, brace, late, take): everything arrives in a tick and a half and nothing moves after. <b>Low
 * and round</b> (sweep, low, under, over, fling, curl, escape): the whole body turns ({@link #whole}). <b>The light</b>
 * (hold, resume, push, let go, open, stand, clap, wave on, past red, the awakening): the hands press or let go of
 * something heavy. Arms: {@code client/RedshiftPoses}.
 */
public final class RedshiftMotion {
    /** The awakening's charge: their light falls further and further behind, and here they leave it. */
    public static final int AWAKENED = 34;
    /** The touch of a pass: out by here, held past them until here, back in the stride by here. */
    public static final float OUT = 2, PAST = 8, BACK = 13;
    /** Stopped dead by here. */
    public static final float STOPPED = 1.6F;
    /** A sweep: down by here, once round by here. */
    public static final float DOWN = RedshiftGeometry.SWEEP_HITS - 1, ROUND = RedshiftGeometry.SWEEP_TICKS;
    /** The laps on the spot before the climb. */
    public static final int LAPS = 11;

    private RedshiftMotion() {}

    /** Made at a run: the legs keep their stride and the whole body its lean, while there is ground going by. */
    public static boolean strides(ArmPose pose) {
        return switch (pose) {
            case RS_FLYBY, RS_ELBOW, RS_LINE, RS_SWING_RIGHT, RS_SWING_LEFT, RS_MEET, RS_WAKE, RS_LUNGE, RS_THROW, RS_CARRY, RS_PALM, RS_SHOULDER,
                    RS_COUNTER, RS_CARRYING, RS_PAST_RED, RS_AWAY, RS_RING, RS_CRADLE -> true;
            default -> false;
        };
    }

    // The pass.

    private static final Beats FLYBY = Beats
            .from(BodyPose.torso(30, -16, -4).hips(0, 1).head(-10, .1).aim(1, 0))
            .to(OUT, BodyPose.torso(22, 30, 9).hips(.6, 1.2).head(-8, .1).aim(1, 0), Ease.SNAP)
            .hold(PAST)
            .to(BACK, BodyPose.torso(20, 4, 0).hips(0, .6).head(-6, 0), Ease.SMOOTH);

    /** Off the heel and back the way they came, the elbow first. */
    private static final Beats ELBOW = Beats
            .from(BodyPose.torso(26, -34, -8).hips(-.6, .8).head(-6, .2))
            .to(OUT, BodyPose.torso(18, 40, 10).hips(1, .8).head(-4, .1), Ease.SNAP)
            .hold(PAST - 1)
            .to(BACK, BodyPose.torso(20, 6, 0).hips(0, .6), Ease.SMOOTH);

    /** Straight as an arrow, everything drawn back. */
    private static final Beats LINE = Beats
            .from(BodyPose.torso(14, 0, 0).head(-6, 0))
            .to(3, BodyPose.torso(38, 0, 0).hips(0, 2).head(-20, 0), Ease.SNAP);

    /** Round something held at arm's length: the body hangs away from the hand. */
    private static final Beats SWING = Beats
            .from(BodyPose.torso(24, 6, -2).hips(0, .8).head(-8, .1))
            .to(OUT, BodyPose.torso(16, 26, 18).hips(-1.6, .6).head(-6, .35), Ease.SNAP);

    /** Chest up, arms open: they run into their own light. */
    private static final Beats MEET = Beats
            .from(BodyPose.torso(26, 0, 0).head(-10, 0))
            .to(3, BodyPose.torso(2, 0, 0).hips(0, 1.6).head(-8, 0), Ease.SNAP)
            .hold(10)
            .to(16, BodyPose.torso(8, 0, 0), Ease.SMOOTH);

    /** One hand trailed behind, and a look back along it. */
    private static final Beats WAKE = Beats
            .from(BodyPose.torso(24, 10, 0).head(-6, 0))
            .to(3, BodyPose.torso(22, -34, -8).hips(.8, 1).head(-4, .35), Ease.SNAP)
            .hold(8)
            .to(13, BodyPose.torso(22, -6, 0), Ease.SMOOTH);

    /** Hands on it, and it is behind them. */
    private static final Beats LUNGE = Beats
            .from(BodyPose.torso(30, 8, 0).hips(0, 2).head(-10, 0).aim(1, 1))
            .hold(1)
            .to(4, BodyPose.torso(16, -30, -10).hips(-1, 1).head(-4, .2), Ease.DRIVE)
            .to(12, BodyPose.torso(20, 0, 0), Ease.SMOOTH);

    /** What they are carrying, thrown off their hands without breaking stride. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(8, -10, 0).hips(0, -.6).aim(1, 1))
            .to(2.5F, BodyPose.torso(34, 6, 0).hips(0, 2.2).head(-14, 0).aim(1, 1), Ease.DRIVE)
            .to(11, BodyPose.torso(20, 0, 0), Ease.SMOOTH);

    /** Shoulders down behind it. */
    private static final Beats CARRY = Beats
            .from(BodyPose.torso(20, 0, 0).aim(1, 1))
            .to(5, BodyPose.torso(32, 0, 0).hips(0, 1.6).head(-14, 0).aim(1, 1), Ease.SMOOTH);

    /** Down to get their arms under somebody, and up straight again with the weight of them held close. */
    private static final Beats CRADLE = Beats
            .from(BodyPose.torso(30, 0, 0).hips(0, 1.4).head(-12, 0))
            .to(3, BodyPose.torso(26, 0, 0).hips(0, 1.8).head(-10, 0), Ease.SNAP)
            .to(10, BodyPose.torso(3, 0, 0).hips(0, -.4).head(0, 0), Ease.SMOOTH);

    private static final Beats PALM = Beats
            .from(BodyPose.torso(24, -22, -4).hips(0, .6).head(-8, .1).aim(1, 0))
            .to(1.6F, BodyPose.torso(18, 34, 8).hips(.8, 1.6).head(-6, .1).aim(1, 0), Ease.SNAP)
            .hold(6)
            .to(11, BodyPose.torso(18, 4, 0), Ease.SMOOTH);

    /** Straight through, the whole side of them. */
    private static final Beats SHOULDER = Beats
            .from(BodyPose.torso(20, 10, 0).head(-6, .1))
            .to(1.6F, BodyPose.torso(32, 58, 12).hips(1.4, 2).head(-4, .15), Ease.SNAP)
            .hold(7)
            .to(13, BodyPose.torso(8, 10, 0), Ease.SMOOTH);

    /** Back through whoever swung: a hand laid on them going in, and flung off them going out. */
    private static final Beats COUNTER = Beats
            .from(BodyPose.torso(24, 24, 6).hips(.4, 1).head(-8, .1))
            .to(4, BodyPose.torso(22, -40, -12).hips(-.8, 1.2).head(-6, .3), Ease.DRIVE)
            .to(12, BodyPose.torso(16, 0, 0), Ease.SMOOTH);

    /** Somebody by the hand behind them. */
    private static final Beats CARRYING = Beats
            .from(BodyPose.torso(20, 12, 0).head(-6, 0))
            .to(3, BodyPose.torso(26, 24, 6).hips(.6, 1.6).head(-10, 0), Ease.SNAP);

    /** Through the ring: thrown open, then nothing but the line. */
    private static final Beats PAST_RED = Beats
            .from(BodyPose.torso(34, 0, 0).head(-12, 0))
            .to(3, BodyPose.torso(-8, 0, 0).hips(0, 2).head(4, 0), Ease.SNAP)
            .to(11, BodyPose.torso(38, 0, 0).hips(0, 2).head(-16, 0), Ease.DRIVE);

    /** One look at them over the shoulder, and gone. */
    private static final Beats AWAY = Beats
            .from(BodyPose.torso(4, 40, 0).head(0, .5))
            .hold(4)
            .to(8, BodyPose.torso(38, 0, 0).hips(0, 2).head(-18, 0), Ease.SNAP);

    /** The ring run: folded into the bend and staying there. */
    private static final Beats RING = Beats
            .from(BodyPose.torso(20, 0, 0).head(-6, 0))
            .to(6, BodyPose.torso(30, 20, 20).hips(-1.4, 1.4).head(-10, .3), Ease.SMOOTH);

    // The stop.

    /** From a full run to standing in a tick and a half; then there is only the weight settling. */
    private static final Beats STOP = Beats
            .from(BodyPose.torso(28, 0, 0).stand(1.6, 5, 1, -5).head(-8, 0))
            .to(STOPPED, BodyPose.torso(-7, 6, 0).hips(0, -.8).stand(1.8, -3.5, 1.6, 3).head(5, .1), Ease.SNAP)
            .to(6, BodyPose.torso(0, 5, 0).stand(1.1, -1, 1.1, 1).head(2, .1), Ease.SMOOTH);

    /** Leaning into it, the front foot already there. */
    private static final Beats LEAN = Beats
            .from(BodyPose.torso(2, 8, 0).stand(1, -1, 1, 1))
            .to(4, BodyPose.torso(20, 22, 5).hips(.6, 1.8).stand(1.4, -6.5, 1.4, 6).head(-6, .1), Ease.SNAP);

    /** On the marks. */
    private static final Beats BRACE = Beats
            .from(BodyPose.torso(16, 0, 0).stand(1, -4, 1, 4))
            .to(4, BodyPose.torso(56, 0, 0).hips(0, 1.6).stand(1, -7.5, 1, 7).head(-34, 0), Ease.SNAP)
            .to(12, BodyPose.torso(50, 0, 0).hips(0, 2.4).stand(1, -7.5, 1, 7.5).head(-32, 0), Ease.SMOOTH);

    /** Hung by nothing, loose. */
    private static final BodyPose HANG = BodyPose.torso(-10, 8, 4).head(8, .2);

    /** Out from under a blow: the whole body has gone sideways and only just got there. */
    private static final Beats LATE = Beats
            .from(BodyPose.torso(6, -38, -14).hips(-2, 0).stand(1, 2, 4, -1).head(-2, .4))
            .to(2, BodyPose.torso(-6, 28, 10).hips(1.4, -.8).stand(3, -2, 1, 2.5).head(2, .2), Ease.SNAP)
            .to(9, BodyPose.torso(0, 14, 2).stand(1.2, -2.5, 1.2, 2), Ease.SMOOTH);

    /** Reached for, closed on, and it is theirs: the arm comes back and the body rocks with what it took. */
    private static final Beats TAKE = Beats
            .from(BodyPose.torso(12, 34, 4).hips(.4, 1.4).stand(1, -6, 1.2, 5).aim(1, 0))
            .hold(3)
            .to(6, BodyPose.torso(-8, -24, -4).hips(0, -1.4).stand(1.4, -5, 1.4, 5).head(2, .1), Ease.SNAP)
            .to(12, BodyPose.torso(0, 0, 0).stand(1, -2, 1, 2), Ease.SMOOTH);

    // Low, and round.

    /** One hand down, the leg out, and round it. */
    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(20, 10, 0).stand(1.6, -4, 1.6, 4))
            .to(DOWN, BodyPose.torso(58, -14, -14).hips(-1.6, 0).stand(8.6, -2, 2, 2).head(-26, .1), Ease.SNAP)
            .hold(ROUND)
            .to(ROUND + 7, BodyPose.torso(6, 6, 0).stand(1.2, -2.5, 1.2, 2), Ease.SMOOTH);

    /** Flat back under it, boots first. */
    private static final Beats UNDER = Beats
            .from(BodyPose.torso(20, 0, 0).head(0, 0))
            .to(OUT, BodyPose.torso(-44, 10, 0).hips(0, 2).lift(-6.5).head(34, 0), Ease.SNAP)
            .hold(PAST - 1)
            .to(BACK, BodyPose.torso(18, 0, 0).head(-4, 0), Ease.SNAP);

    /** Over the top, tucked round the hand that is on them. */
    private static final Beats OVER = Beats
            .from(BodyPose.torso(16, 0, 0))
            .to(2, BodyPose.torso(46, 0, 0).head(14, 0), Ease.SNAP)
            .hold(6)
            .to(10, BodyPose.torso(10, 0, 0), Ease.SNAP);

    /** Leaned right back against what they are swinging, then the arms thrown after it. */
    private static final Beats FLING = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, 1).stand(1.4, -4, 1.4, 4))
            .to(4, BodyPose.torso(-24, 0, 0).hips(0, -2.4).stand(2.2, -5.5, 2.2, 3).head(12, 0), Ease.SNAP)
            .hold(12)
            .to(14, BodyPose.torso(26, 14, 0).hips(0, 2).stand(1.6, -7, 1.6, 5).head(-8, .1), Ease.SNAP)
            .to(22, BodyPose.torso(2, 4, 0).stand(1.1, -2.5, 1.1, 2), Ease.SMOOTH);

    private static final Beats CURL = Beats
            .from(BodyPose.torso(18, -18, -6).stand(1.4, -3, 1.4, 3))
            .to(8, BodyPose.torso(-4, 22, 10).hips(.8, 0).stand(1.6, -2, 1.6, 2).head(4, .2), Ease.DRIVE)
            .to(16, BodyPose.torso(0, 6, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /** A hand down and a heel round, quick. */
    private static final Beats LOW = Beats
            .from(BodyPose.torso(30, 8, 0).stand(1.4, -4, 1.4, 4))
            .to(2, BodyPose.torso(50, -16, -12).hips(-1.4, 0).stand(8, -2, 2, 2).head(-22, .1), Ease.SNAP)
            .hold(8)
            .to(13, BodyPose.torso(8, 6, 0).stand(1.2, -3, 1.2, 2.5), Ease.SMOOTH);

    private static final Beats ESCAPE = Beats
            .from(BodyPose.torso(26, 16, 16).hips(-1, 0).head(-6, .2))
            .hold(LAPS - 1.5F)
            .to(LAPS + 1, BodyPose.torso(-8, 0, 0).head(-16, 0), Ease.SNAP)
            .hold(LAPS + 9)
            .to(LAPS + 18, BodyPose.torso(6, 0, 0), Ease.SMOOTH);

    // The light.

    /** One hand reached back for it, as if it were on a rope, and leaned against. */
    private static final Beats HOLD = Beats
            .from(BodyPose.torso(6, 10, 0).head(0, .1))
            .to(3, BodyPose.torso(14, -46, -10).hips(-1, 1).head(-2, .45), Ease.SNAP)
            .hold(10)
            .to(15, BodyPose.torso(8, -10, -2), Ease.SMOOTH);

    /** And let go of, past them. */
    private static final Beats RESUME = Beats
            .from(BodyPose.torso(10, -46, -10).stand(1.4, -3, 1.4, 4).head(0, .4))
            .to(4, BodyPose.torso(14, 34, 6).hips(.6, 1.6).stand(1.2, -5.5, 1.2, 5).head(-4, .1), Ease.DRIVE)
            .to(13, BodyPose.torso(0, 8, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /** The road laid down behind: both hands from the chest to the ground at their sides. */
    private static final Beats OPEN = Beats
            .from(BodyPose.torso(22, 0, 0).stand(1.6, -4, 1.6, 4).head(-4, 0))
            .to(5, BodyPose.torso(-12, 0, 0).hips(0, -1).stand(2.6, -3, 2.6, 3).head(4, 0), Ease.DRIVE)
            .to(15, BodyPose.torso(-2, 0, 0).stand(1.4, -1.5, 1.4, 1.5), Ease.SMOOTH);

    /** Both palms on it, and the back foot set. */
    private static final Beats PUSH = Beats
            .from(BodyPose.torso(2, 0, 0).hips(0, -1).stand(1.4, 4, 1.4, -4).aim(1, 1))
            .to(6, BodyPose.torso(20, 0, 0).hips(0, 1.6).stand(1.6, 7, 1.6, -6.5).head(-4, 0).aim(1, 1), Ease.SMOOTH);

    private static final Beats LET_GO = Beats
            .from(BodyPose.torso(26, 0, 0).hips(0, 2.4).stand(1.6, 7.5, 1.6, -7).head(-6, 0).aim(1, 1))
            .hold(1)
            .to(4, BodyPose.torso(-12, 0, 0).hips(0, -2).stand(1.8, 6, 1.8, -4).head(0, 0).aim(1, 1), Ease.SNAP)
            .to(13, BodyPose.torso(0, 4, 0).stand(1.1, 2, 1.1, -2), Ease.SMOOTH);

    /** Arched back overhead in the air, then all of it straight down; low until it has gone out. */
    private static final Beats SLAM = Beats
            .from(BodyPose.torso(-6, 0, 0).head(0, 0))
            .to(6, BodyPose.torso(-26, 0, 0).head(16, 0), Ease.SNAP)
            .hold(RedshiftGeometry.SLAM_WARNS - 1.5F)
            .to(RedshiftGeometry.SLAM_WARNS + 1, BodyPose.torso(52, 0, 0).hips(0, 1).stand(4.6, -5.5, 4.6, 4).head(-24, 0), Ease.SNAP)
            .hold(RedshiftGeometry.SLAM_WARNS + 9)
            .to(RedshiftGeometry.SLAM_WARNS + 19, BodyPose.torso(2, 0, 0).stand(1.2, -1.5, 1.2, 1.5), Ease.SMOOTH);

    /** Set down in front of them like a door, a palm left on it a moment to be sure. */
    private static final Beats STAND = Beats
            .from(BodyPose.torso(-4, -10, 0).stand(1.4, 3, 1.4, -3).aim(1, 0))
            .to(4, BodyPose.torso(12, 24, 2).hips(.4, 1.4).stand(1.2, -5, 1.2, 4).head(-2, .1).aim(1, 0), Ease.DRIVE)
            .hold(8)
            .to(15, BodyPose.torso(-2, 6, 0).stand(1.1, -1.5, 1.1, 1.5), Ease.SMOOTH);

    /** Two fingers to the temple, the chin round. */
    private static final Beats DOPPLER = Beats
            .from(BodyPose.torso(6, -10, 0).stand(1.2, -2, 1.2, 2))
            .to(4, BodyPose.torso(8, 18, 4).hips(.8, 0).stand(1.2, -3.5, 1.2, 3).head(4, .1), Ease.SNAP)
            .to(15, BodyPose.torso(2, 6, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /** Turned edge-on, and there is nothing left to see. */
    private static final Beats VANISH = Beats
            .from(BodyPose.torso(10, 0, 0))
            .to(3, BodyPose.torso(16, 64, 4).hips(0, 1).head(6, .3), Ease.SNAP);

    /** Framed between two hands, then the shutter. */
    private static final Beats EXPOSE = Beats
            .from(BodyPose.torso(4, 6, 0).stand(1.2, -3, 1.2, 3).aim(1, 1))
            .to(4, BodyPose.torso(8, 0, 0).hips(0, .8).stand(1.4, -5, 1.4, 4).head(0, 0).aim(1, 1), Ease.SMOOTH)
            .to(8, BodyPose.torso(-10, 0, 0).hips(0, -1).stand(1.6, -5, 1.6, 4).head(4, 0), Ease.SNAP);

    /** Wide, and together. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-10, 0, 0).hips(0, -1).stand(1.8, -2, 1.8, 3).head(2, 0))
            .hold(3)
            .to(5, BodyPose.torso(18, 0, 0).hips(0, 1).stand(1.8, -5, 1.8, 4).head(-6, 0), Ease.SNAP)
            .hold(11)
            .to(20, BodyPose.torso(0, 0, 0).stand(1.1, -1.5, 1.1, 1.5), Ease.SMOOTH);

    /** Come on, all of you: one great wave past the shoulder, turned half back to them. */
    private static final Beats WAVE_ON = Beats
            .from(BodyPose.torso(-6, -44, -8).hips(-.6, -.6).stand(1.4, 3, 1.4, -3).head(-2, .5))
            .hold(4)
            .to(8, BodyPose.torso(22, 36, 6).hips(.6, 2).stand(1.2, -6.5, 1.2, 6).head(-6, .1), Ease.DRIVE)
            .to(14, BodyPose.torso(-2, -30, -6).stand(1.4, 2, 1.4, -2).head(-2, .4), Ease.SMOOTH)
            .to(18, BodyPose.torso(24, 34, 6).hips(.6, 2).stand(1.2, -6.5, 1.2, 6).head(-6, .1), Ease.DRIVE)
            .to(25, BodyPose.torso(8, 8, 0).stand(1, -3, 1, 3), Ease.SMOOTH);

    /** They reach for something and see their own hand arrive late; it gets worse; then they are gone from under it. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.1, -1.5, 1.1, 1.5).head(14, 0))
            .to(12, BodyPose.torso(16, 8, 2).stand(1.4, -2.5, 1.4, 2.5).head(20, .1), Ease.SMOOTH)
            .to(AWAKENED - 1.5F, BodyPose.torso(42, 0, 0).hips(0, 1).stand(1.6, -6.5, 1.6, 6).head(-10, 0), Ease.SMOOTH)
            .to(AWAKENED + 1, BodyPose.torso(-16, 0, 0).hips(0, 1).stand(1.6, -5, 1.6, 4).head(-4, 0), Ease.SNAP)
            .to(AWAKENED + 14, BodyPose.torso(0, 4, 0).stand(1.1, -1.5, 1.1, 1.5).head(4, 0), Ease.SMOOTH);

    /** Back off it onto the heels, the shoulder turned in under the arm. */
    private static final Beats LOOK_UP = Beats
            .from(BodyPose.torso(3, 0, 0).head(0, 0))
            .to(2.5F, BodyPose.torso(-13, -14, -5).hips(-.4F, -1.4F).stand(1.7F, -3, 1.6F, 5).head(-7, -.1F), Ease.SNAP)
            .to(9, BodyPose.torso(-8, -10, -3).hips(-.3F, -1).stand(1.6F, -2.6F, 1.5F, 4.4F).head(-5, 0), Ease.SMOOTH);

    /** Drawn back a breath, and then everything they have thrown after the one word. */
    private static final Beats NO = Beats
            .from(BodyPose.torso(-10, 12, 3).hips(0, -1.2F).stand(1.6F, -2.5F, 1.6F, 4))
            .to(3.5F, BodyPose.torso(27, -17, -3).hips(0, 2).stand(1.9F, -6.4F, 1.7F, 5.6F).head(-19, 0), Ease.SNAP);

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case RS_FLYBY -> FLYBY.at(age);
            case RS_ELBOW -> ELBOW.at(age);
            case RS_LINE -> LINE.at(age).sway(Beats.wave(age, 5, 1.2), Beats.wave(age, 9, 3), 0, 0, 0);
            case RS_SWING_RIGHT -> SWING.at(age);
            case RS_SWING_LEFT -> SWING.at(age).mirrored();
            case RS_MEET -> MEET.at(age);
            case RS_WAKE -> WAKE.at(age);
            case RS_LUNGE -> LUNGE.at(age);
            case RS_THROW -> THROW.at(age);
            case RS_CARRY -> CARRY.at(age).sway(Beats.wave(age, 6, 1), 0, Beats.wave(age, 12, 1.6), 0, 0);
            case RS_CRADLE -> CRADLE.at(age).sway(Beats.wave(age, 11, .9), Beats.wave(age, 22, 2.2), 0, 0, 0);
            case RS_PALM -> PALM.at(age);
            case RS_SHOULDER -> SHOULDER.at(age);
            case RS_COUNTER -> COUNTER.at(age);
            case RS_CARRYING -> CARRYING.at(age).sway(0, Beats.wave(age, 9, 4), 0, 0, 0);
            case RS_PAST_RED -> PAST_RED.at(age);
            case RS_AWAY -> AWAY.at(age);
            case RS_RING -> RING.at(age);
            case RS_STOP -> STOP.at(age);
            case RS_LEAN -> LEAN.at(age);
            case RS_BRACE -> BRACE.at(age);
            case RS_LOOK_UP -> LOOK_UP.at(age).sway(Beats.wave(age, 17, 1.2) * Beats.settled(age, 9), 0, 0, 0, 0);
            case RS_NO -> NO.at(age).sway(Beats.wave(age, 2.6F, 1.1) * Beats.settled(age, 4), 0, 0, 0, 0);
            case RS_HANG -> HANG.sway(Beats.wave(age, 40, 2.5), Beats.wave(age, 58, 5), Beats.wave(age, 47, 2), 0, 0);
            case RS_LATE -> LATE.at(age);
            case RS_TAKE -> TAKE.at(age);
            case RS_SWEEP -> SWEEP.at(age);
            case RS_UNDER -> UNDER.at(age);
            case RS_OVER -> OVER.at(age);
            case RS_FLING_RIGHT, RS_FLING_LEFT -> FLING.at(age);
            case RS_CURL -> CURL.at(age);
            case RS_LOW -> LOW.at(age);
            case RS_ESCAPE -> ESCAPE.at(age);
            case RS_HOLD -> HOLD.at(age);
            case RS_RESUME -> RESUME.at(age);
            case RS_OPEN -> OPEN.at(age);
            case RS_PUSH -> PUSH.at(age).sway(Beats.wave(age, 3.4F, .6) * Beats.settled(age, 6), 0, 0, 0, 0);
            case RS_LET_GO -> LET_GO.at(age);
            case RS_SLAM -> SLAM.at(age);
            case RS_STAND -> STAND.at(age);
            case RS_DOPPLER -> DOPPLER.at(age);
            case RS_VANISH -> VANISH.at(age);
            case RS_EXPOSE -> EXPOSE.at(age);
            case RS_CLAP -> CLAP.at(age);
            case RS_WAVE_ON -> WAVE_ON.at(age);
            case RS_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3.2F, .2 + 1.4 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }

    /**
     * The whole body's own turn: degrees round (toward the main hand) and head over heels forward, both ending where they
     * began. Null for a gesture that has none.
     */
    public static float[] whole(ArmPose pose, float age) {
        return switch (pose) {
            // The leg is where the drawing's edge is, and where the server has got to ({@code Orbit.Sweep}).
            case RS_SWEEP -> new float[]{360 * Beats.between(age, DOWN, ROUND), 0};
            case RS_LOW -> new float[]{360 * Beats.between(age, DOWN, ROUND), 0};
            case RS_OVER -> new float[]{0, 360 * Beats.move(age, 0, 9, Ease.SMOOTH)};
            case RS_CURL -> new float[]{360 * Beats.move(age, 1, 10, Ease.DRIVE), 0};
            case RS_ESCAPE -> new float[]{1080 * (float) Math.pow(Beats.between(age, 0, LAPS), 1.6), 0};
            default -> null;
        };
    }
}
