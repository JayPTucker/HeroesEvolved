package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import org.jetbrains.annotations.Nullable;

/**
 * How somebody moves who's never once been able to stand still. Four families: <b>the lean</b>, before the feet do anything the whole of
 * them goes forward, further than they could stand; <b>the stride</b>, long and low, the hands like blades, and the head never moves;
 * <b>the swing</b>, on a corner they lie over on the inside with a hand near the floor and look back at what's coming round; and <b>the
 * stop</b>, side on, a knee down, one hand dragging, already looking at where it's going. They lean from the feet ({@link #whole}), and
 * never fold at the waist to run. There's no wind-up to anything: the first shape is the move, and what follows is them catching up with
 * it. The arms are {@code client/SpeedPoses}', and the run itself is {@code client/SpeedRunPose}'s.
 *
 * <p>Wind Arms is shared with Flight's Ultimate, whose wind is made the same way: braced, leaning into it.
 */
public final class SpeedMotion {
    /** They're there by here; it's caught up with them by here; they're loose again by here. */
    public static final float THERE = 1.2F, CAUGHT_UP = 4, LOOSE = 10;
    /** A throw: cocked until here, whipped through by here (Lightning Throw leaves on the press). */
    public static final float COCKED = .4F, WHIPPED = 2;
    /** At rest they bounce on their toes once every this many ticks. */
    public static final float BOUNCE = 7;
    /** Their fists pump once every this many ticks in a flurry (both arms and the shoulders read it). */
    public static final float PUMP = (float) (2 * Math.PI / 3.1);
    /** Three from the one shoulder, one every this many ticks. */
    public static final float JAB = 1.8F;
    /** The awakening: set and still until here (the awakening's charge, in ticks), then already gone. */
    public static final int AWAKENED = 16;
    /** Wind Arms' hands go round once every this many ticks. */
    public static final float CIRCLE = 3.3F;
    /** Up a wall (speed/WallRun): the legs and fists go round once every this many ticks, a footfall each half. */
    public static final float WALL_STRIDE = 4;
    /** How far the whole body leans out from the wall it runs up, feet on the face (degrees; drawn by
     *  {@code FightingStylePoseRenderer}, which keeps the feet on the wall). */
    public static final float WALL_LEAN = 50;
    /** Over the top: the hand is on the lip by here, the legs swung through by here, running again by here. */
    public static final float PLANTED = 2, THROUGH = 4.5F, LANDED = 8;
    /** Off the wall: thrown back, tucked by here, round and opening by here. */
    public static final float TUCKED = 2.5F, FLIPPED = 9;
    /** Head over heels for this long, and then flat on their back. */
    public static final float OVER = 9;

    private SpeedMotion() {}

    /** Loose, on one hip, never quite square to anything. Where everything comes back to. */
    private static final BodyPose EASY = BodyPose.torso(2, -7, -3).hips(-.5, .2).stand(.8, -1.8, .8, 2.2).head(-2, .2);

    // ---- The lean
    /** Down on their toes, all of it behind the front foot. */
    private static final Beats WIND = Beats
            .from(BodyPose.torso(4, 0, 0).head(-4, 0))
            .to(3, BodyPose.torso(11, 0, 0).hips(0, -.5).head(-13, 0), Ease.SNAP)
            .to(20, BodyPose.torso(15, 0, 0).hips(0, -.9).head(-25, 0), Ease.SMOOTH);
    /** The first two strides, each shoulder going after its own hand. */
    private static final Beats OFF = Beats
            .from(BodyPose.torso(12, 30, 4).hips(0, 1.4).head(-22, 0))
            .to(3, BodyPose.torso(11, -26, -4).hips(0, 1.6).head(-18, 0), Ease.SMOOTH)
            .to(6, BodyPose.torso(9, 20, 2).hips(0, 1).head(-12, 0), Ease.SMOOTH)
            .to(LOOSE, BodyPose.torso(7, 0, 0).head(-6, 0), Ease.SMOOTH);
    private static final Beats KICK_OFF = Beats
            .from(BodyPose.torso(16, -18, -5).hips(0, -1).head(-8, 0))
            .to(THERE, BodyPose.torso(-7, 10, 3).hips(0, 1.8).head(-22, 0), Ease.SNAP)
            .to(12, BodyPose.torso(5, 0, 0).head(-6, 0), Ease.SMOOTH);
    /** Edge on to whatever it was, and then not there. */
    private static final Beats GONE = Beats
            .from(BodyPose.torso(8, -58, -10).hips(-1.6, 1).stand(1.2, 5, .4, -6).head(-10, .1))
            .to(CAUGHT_UP, BodyPose.torso(-6, 24, 5).hips(.8, -.8).stand(1.6, -4, 1.2, 3.5).head(-2, .1), Ease.SNAP)
            .to(LOOSE, EASY, Ease.SMOOTH);
    /** Up on the balls of their feet, elbows in. */
    private static final Beats HUSH = Beats
            .from(BodyPose.torso(6, 0, 0).head(4, 0))
            .to(3, BodyPose.torso(9, 10, 0).hips(0, .3).lift(1).stand(-.2, -2.5, -.2, 2.5).head(-2, .2), Ease.SMOOTH)
            .hold(8)
            .to(14, EASY, Ease.SMOOTH);
    /** Behind the point of their own two hands. */
    private static final BodyPose WEDGE = BodyPose.torso(14, 0, 0).hips(0, 1).head(-18, 0);
    /** It's got them: they're sat back against it, and it isn't stopping. */
    private static final Beats CANT_STOP = Beats
            .from(BodyPose.torso(8, 0, 0).head(-6, 0))
            .to(3, BodyPose.torso(-17, 8, 0).hips(0, 2).head(4, 0), Ease.SNAP)
            .to(9, BodyPose.torso(-13, -8, 0).hips(0, 1.6).head(2, 0), Ease.SMOOTH)
            .to(14, BodyPose.torso(-4, 0, 0).head(-4, 0), Ease.SMOOTH);

    // ---- The stride
    /** A shoulder first, and out of the other side of it; and then a look back over the other one. */
    private static final Beats THROUGH_IT = Beats
            .from(BodyPose.torso(13, 58, 9).hips(.8, 2).stand(.4, -8.5, .4, 8).head(-10, .05))
            .hold(THERE)
            .to(CAUGHT_UP, BodyPose.torso(-6, 40, 4).hips(.3, -.8).stand(1.4, -6, 1.6, 4.5).head(2, .15), Ease.SNAP)
            .to(8, BodyPose.torso(-2, -30, -4).hips(-.4, 0).stand(1, -4, 1.2, 3).head(-2, .7), Ease.SMOOTH)
            .to(12, EASY, Ease.SMOOTH);
    /** Down on it, and straight on into the crouch. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(-8, 0, 0).head(-20, 0))
            .to(THERE, BodyPose.torso(34, -14, -4).hips(0, -.8).stand(3.6, -5, 3.6, 5).head(-10, .2), Ease.DRIVE)
            .to(3, BodyPose.torso(48, -20, -6).hips(0, -1).stand(4.4, -5.5, 4.4, 5.5).head(-26, .2), Ease.SMOOTH)
            .hold(6)
            .to(13, EASY, Ease.SMOOTH);
    private static final Beats SHOULDER = Beats
            .from(BodyPose.torso(15, 66, 12).hips(1.6, 2.2).head(-8, .05))
            .hold(2)
            .to(5, BodyPose.torso(10, 30, 6).hips(.6, 1).head(-8, .05), Ease.SMOOTH)
            .to(LOOSE, BodyPose.torso(7, 0, 0).head(-6, 0), Ease.SMOOTH);
    /** A hand out to one side as they go by, and then whatever it was is against their chest. */
    private static final Beats SNATCH = Beats
            .from(BodyPose.torso(12, 34, 18).hips(1.2, 1.4).head(-6, .2))
            .hold(THERE)
            .to(CAUGHT_UP, BodyPose.torso(6, -26, -6).hips(-.6, .6).head(-2, .3), Ease.SNAP)
            .to(12, EASY, Ease.SMOOTH);
    /** Both arms full, and leaning back to carry it. */
    private static final Beats RESCUE = Beats
            .from(BodyPose.torso(15, 0, 0).hips(0, 1.6).stand(1.4, -7, 1.4, 6).head(-10, 0))
            .to(3, BodyPose.torso(-9, 0, 0).hips(0, .8).stand(2, -4.5, 2, 3).head(8, 0), Ease.SNAP)
            .hold(8)
            .to(14, EASY, Ease.SMOOTH);
    /** Reached back with it, eyes front, the way a baton goes. */
    private static final Beats PASS_ON = Beats
            .from(BodyPose.torso(8, -8, 0).head(-6, 0))
            .to(THERE, BodyPose.torso(10, -46, -8).hips(-.6, 1.2).head(-8, .05), Ease.SNAP)
            .hold(5)
            .to(12, BodyPose.torso(6, 0, 0).head(-4, 0), Ease.SMOOTH);

    // ---- The swing
    /** Over on the inside. The one for the other side's the same thing the other way round. */
    private static final Beats SWERVE = Beats
            .from(BodyPose.torso(9, 24, 14).hips(2, .6).head(-6, .2))
            .hold(3)
            .to(7, BodyPose.torso(8, -10, -4).hips(-.6, .6).head(-6, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(6, 0, 0).head(-4, 0), Ease.SMOOTH);
    /** Right down over the hand they're going round on. */
    private static final Beats HAIRPIN = Beats
            .from(BodyPose.torso(26, 34, 20).hips(1.4, .4).head(-8, .3))
            .to(CAUGHT_UP, BodyPose.torso(22, 12, 16).hips(1, 0).head(-10, .3), Ease.SMOOTH)
            .to(8, BodyPose.torso(12, -14, 2).hips(0, 1.4).head(-12, .1), Ease.SNAP)
            .to(14, BodyPose.torso(6, 0, 0).head(-4, 0), Ease.SMOOTH);
    /** Leaning in at the middle, all the way round, and never taking their eyes off it. */
    private static final Beats ROUND = Beats
            .from(BodyPose.torso(10, 40, 12).hips(1.2, 1).stand(1, -6, 2, 6).head(-6, .1))
            .to(5, BodyPose.torso(6, 50, 10).hips(1, .4).stand(1.4, -5, 2.2, 5).head(-2, .1), Ease.SMOOTH)
            .to(LOOSE, EASY, Ease.SMOOTH);
    private static final BodyPose CIRCLING = BodyPose.torso(10, 26, 14).hips(1.4, .8).head(-6, .2);
    private static final BodyPose TIGHT = BodyPose.torso(14, 36, 20).hips(1.8, .6).head(-8, .2);
    /** Up out of the top of it, one long line; and then all the way open. */
    private static final Beats UP_TOP = Beats
            .from(BodyPose.torso(24, -20, 0).hips(0, -1).head(10, 0))
            .to(3, BodyPose.torso(-6, 0, 0).hips(0, .4).head(-24, 0), Ease.SNAP)
            .hold(12)
            .to(15, BodyPose.torso(-15, 0, 0).head(16, 0), Ease.SNAP)
            .to(24, BodyPose.torso(6, 0, 0).head(8, 0), Ease.SMOOTH);
    /** The whole of the floor, gathered up in both arms. */
    private static final Beats SWEEP_IN = Beats
            .from(BodyPose.torso(8, 0, 0).hips(0, -.4).stand(2.4, -2, 2.4, 2).head(6, 0))
            .to(6, BodyPose.torso(38, 0, 0).hips(0, -1.4).stand(3.6, -2.5, 3.6, 2.5).head(-14, .2), Ease.SMOOTH)
            .to(12, BodyPose.torso(-6, 0, 0).hips(0, -.2).stand(2, -2, 2, 2).head(12, 0), Ease.SMOOTH)
            .to(18, EASY, Ease.SMOOTH);

    // ---- The stop
    /** Sat back on the far foot, a hand down behind, and watching it all go. The turn side on is {@link #whole}'s. */
    private static final Beats STOP = Beats
            .from(BodyPose.torso(-8, 14, 6).hips(-.6, -1).head(4, .2))
            .to(2, BodyPose.torso(17, -14, -14).hips(-1.2, -.4).head(-12, .4), Ease.SNAP)
            .hold(8)
            .to(15, EASY, Ease.SMOOTH);
    private static final Beats SKIDDING = Beats
            .from(BodyPose.torso(17, -14, -14).hips(-1.2, -.4).head(-12, .4))
            .to(8, BodyPose.torso(24, -20, -19).hips(-1.6, -.6).head(-16, .4), Ease.SMOOTH);
    /** Let go of all of it, and there they still are. */
    private static final Beats DROP = Beats
            .from(BodyPose.torso(-16, 0, 0).head(20, 0))
            .to(3, BodyPose.torso(24, 0, 0).hips(0, -.8).head(22, .2), Ease.SNAP)
            .to(14, BodyPose.torso(18, 8, 0).hips(0, -.4).head(24, .2), Ease.SMOOTH)
            .to(20, BodyPose.torso(6, 0, 0).head(8, 0), Ease.SMOOTH);
    /** Back on their heels, everything going past them and settling. */
    private static final Beats EASE = Beats
            .from(BodyPose.torso(6, 0, 0).head(-2, 0))
            .to(4, BodyPose.torso(-12, 6, 0).hips(0, -1.6).stand(1.2, -5, 1.2, -3).head(6, 0), Ease.SMOOTH)
            .hold(8)
            .to(16, EASY, Ease.SMOOTH);
    /** Already behind you: one palm in the small of the back. */
    private static final Beats BEHIND = Beats
            .from(BodyPose.torso(-4, -34, -6).hips(-.6, -1).stand(1.2, -4, 1.2, 4).head(0, .1))
            .to(2, BodyPose.torso(15, 38, 7).hips(.4, 2.4).stand(1, -7.5, 1.2, 6.5).head(-8, .05).aim(1, 0), Ease.DRIVE)
            .hold(5)
            .to(14, EASY, Ease.SMOOTH);
    /** Out of the shoulders, and everything they've got left over goes with it. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-14, 0, 0).hips(0, -1).stand(1.6, -4.5, 1.6, 4).head(4, 0))
            .to(2, BodyPose.torso(15, 0, 0).hips(0, 2.2).stand(1.6, -7, 1.6, 6).head(-10, 0).aim(1, 1), Ease.DRIVE)
            .hold(5)
            .to(14, EASY, Ease.SMOOTH);
    /** The back of the arm, right across. */
    private static final Beats BLOWBACK = Beats
            .from(BodyPose.torso(6, -48, -6).hips(-.6, -.6).stand(1.2, 4, 1.4, -4.5).head(-2, .05))
            .to(2, BodyPose.torso(-4, 44, 8).hips(.6, 1).stand(1.6, -6, 1.6, 4.5).head(-2, .05), Ease.DRIVE)
            .to(5, BodyPose.torso(-6, 50, 9).hips(.6, .8).stand(1.6, -6, 1.6, 4.5).head(-2, .05), Ease.SMOOTH)
            .to(12, EASY, Ease.SMOOTH);
    /** One punch. They don't pull it, and nor does anybody behind them. */
    private static final Beats ALL_OF_IT = Beats
            .from(BodyPose.torso(-6, -46, -8).hips(-.6, -1.6).stand(1.2, -4, 1.4, 5).head(0, .05))
            .to(THERE, BodyPose.torso(15, 52, 9).hips(.6, 3).stand(1, -9, 1.2, 8).head(-8, .05).aim(1, 0), Ease.DRIVE)
            .to(7, BodyPose.torso(17, 58, 10).hips(.6, 3).stand(1, -9, 1.2, 8).head(-8, .05).aim(1, 0), Ease.SMOOTH)
            .to(18, EASY, Ease.SMOOTH);
    /** One finger. */
    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(3, 26, 3).hips(.2, 1).stand(.8, -4.5, .8, 3.5).head(2, .1).aim(1, 0))
            .hold(3)
            .to(8, EASY, Ease.SMOOTH);
    /** Over and over, and then the sky. */
    private static final Beats TUMBLE = Beats
            .from(BodyPose.torso(40, 0, 0).head(30, 0))
            .hold(OVER - 2)
            .to(OVER + 1, BodyPose.torso(-4, 0, 0).head(-4, 0), Ease.SNAP);

    // ---- Blur Boxing
    /** It's all in the one shoulder; the rest of them's busy looking somewhere else. */
    private static final BodyPose JABS = BodyPose.torso(8, -30, -4).hips(-.4, 1).stand(1, 4.5, .6, -5.5).head(-2, .05).aim(0, 1);
    private static final Beats PASS = Beats
            .from(BodyPose.torso(13, 48, 14).hips(1.2, 1.6).stand(.6, -7.5, 1, 7).head(-6, .1))
            .hold(2)
            .to(6, BodyPose.torso(4, -34, -6).hips(-.6, .6).stand(1, 3, 1, -3.5).head(-2, .7), Ease.SNAP)
            .to(11, EASY, Ease.SMOOTH);
    /** They've stopped. The arm's what's left of it. */
    private static final Beats SKID_BLOW = Beats
            .from(BodyPose.torso(-4, -30, -10).hips(-.8, -1).head(0, .1))
            .to(2, BodyPose.torso(14, 34, -8).hips(-.6, .6).head(-6, .2), Ease.DRIVE)
            .hold(5)
            .to(13, EASY, Ease.SMOOTH);
    private static final Beats UNDER = Beats
            .from(BodyPose.torso(-14, 22, 0).head(22, .3))
            .to(7, BodyPose.torso(-22, 26, 0).head(30, .3), Ease.SMOOTH)
            .to(12, BodyPose.torso(6, 0, 0).head(0, 0), Ease.SMOOTH);
    /** Weight on the back foot, and all the time in the world. */
    private static final Beats TOO_SLOW = Beats
            .from(BodyPose.torso(-3, -16, -5).hips(-1, -.4).stand(.8, -3, .4, 1.4).head(6, .2))
            .to(3, BodyPose.torso(-6, -20, -7).hips(-1.4, -.4).stand(1, -4, .2, 1.2).head(14, .3), Ease.SMOOTH);

    // ---- What they had already
    /** A foot goes, and they roll their neck: as near as they get to standing still. */
    private static final BodyPose GUARD = BodyPose.torso(9, -20, -4).hips(-.3, .5).stand(1.4, 3.4, 1.4, -4.4).head(-2, .1);
    /** From there to there: long as they'll go, and then hard back against their own stop. */
    private static final Beats LUNGE = Beats
            .from(BodyPose.torso(14, 38, 6).hips(.2, 2.6).stand(.5, -9, .5, 8).head(-10, .05).aim(1, 0))
            .hold(THERE)
            .to(CAUGHT_UP, BodyPose.torso(-5, 24, 3).hips(0, -1).stand(1, -7, 1, 5.5).head(0, .05).aim(1, 0), Ease.SNAP)
            .to(LOOSE, EASY, Ease.SMOOTH);
    /** More than one of them, for a moment. */
    private static final Beats SPLIT = Beats
            .from(BodyPose.torso(-9, 0, 0).hips(0, -.4).stand(2.2, -3, 2.2, 3).head(-6, 0))
            .to(6, BodyPose.torso(4, 0, 0).stand(1.5, -2, 1.5, 2).head(2, 0), Ease.SMOOTH)
            .to(14, EASY, Ease.SMOOTH);
    /** Cocked back over the shoulder and turned away, then the whole body whips through under the arm. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-8, -40, -8).hips(-.2, -1).stand(1, -5, 1, 4.5).aim(1, 0))
            .hold(COCKED)
            .to(WHIPPED, BodyPose.torso(16, 40, 8).hips(.2, 2).stand(1, -7, 1, 6).head(-6, 0).aim(1, 0), Ease.DRIVE)
            .to(WHIPPED + 2, BodyPose.torso(22, 48, 10).hips(.2, 2.2).stand(1, -7.2, 1, 6.2).head(-8, 0).aim(1, 0), Ease.SNAP)
            .to(12, EASY, Ease.SMOOTH);
    /** Leaning into the run, toward the passenger their arm is round. The legs are the run's. */
    private static final BodyPose ESCORT = BodyPose.torso(10, 0, 7).hips(.6, .4).head(-8, 0);
    /** Perfectly still while the world crawls: no breath, no sway. */
    private static final BodyPose STILL = BodyPose.torso(0, -14, -3).hips(-.6, 0).stand(.6, -2.4, .4, 2).head(3, .3);
    /** Braced and leaning into the wind their hands are making. */
    private static final BodyPose ARMS = BodyPose.torso(10, 0, 0).hips(0, .6).stand(2, -4.5, 2, 3.5).head(-2, 0).aim(1, 1);
    /** Low and square behind the fists; the shoulders snap round with each one, so the hips drive the blows. */
    private static final BodyPose FLURRY = BodyPose.torso(12, 0, 0).hips(0, 1).stand(1.8, -5, 1.8, 4.5).head(-4, 0);
    /** Off backward and down onto the back knee, over the hand that's dragging in front. */
    private static final Beats SKID_BACK = Beats
            .from(BodyPose.torso(16, 0, 0).hips(0, -2).head(-10, 0))
            .to(3, BodyPose.torso(28, -16, 0).hips(0, -1.2).head(-30, .2), Ease.SNAP)
            .hold(12)
            .to(18, EASY, Ease.SMOOTH);
    private static final Beats SKID_SIDE = Beats
            .from(BodyPose.torso(8, 0, -8).hips(1.6, 0).head(-4, .1))
            .to(2.5F, BodyPose.torso(20, 8, -20).hips(2, 0).head(-14, .3), Ease.SNAP)
            .hold(9)
            .to(15, EASY, Ease.SMOOTH);

    /** A sprinter's set, perfectly still; then stretched long and already gone; then side on, hard against the stop, and looking at their own hands. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(0, 0))
            .to(AWAKENED - 4, BodyPose.torso(40, 0, 0).hips(0, -.8).stand(1.5, -7.5, 1.5, 5.5).head(-20, .15), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 1.5F, BodyPose.torso(15, 34, 4).hips(0, 3).stand(.5, -9, .5, 8).head(-14, .05), Ease.SNAP)
            .to(AWAKENED + 5, BodyPose.torso(-14, -20, -5).hips(0, -1.8).stand(1.4, -7, 1.4, 5).head(4, .1), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-2, -8, -2).hips(-.3, -.4).stand(1, -4, 1, 3.5).head(16, .2), Ease.SMOOTH)
            .to(AWAKENED + 24, EASY, Ease.SMOOTH);

    // ---- Walls (speed/WallRun)
    /** Folded at the waist into the climb over legs that lean out from the wall, the chin up. */
    private static final BodyPose WALL = BodyPose.torso(24, 0, 0).head(-6, 0);
    /** Over the top: bent hard over the hand slapped on the lip, turned toward it, then up and running. */
    private static final Beats VAULT = Beats
            .from(BodyPose.torso(24, 0, 0).head(-6, 0))
            .to(PLANTED, BodyPose.torso(40, 16, 6).head(-26, .2), Ease.SNAP)
            .to(THROUGH, BodyPose.torso(22, 8, 2).head(-12, .1), Ease.SMOOTH)
            .to(LANDED, BodyPose.torso(8, 0, 0).head(-2, 0), Ease.SMOOTH);
    /** Off the wall: thrown open by the kick, tucked tight round the flip, opened out to land. */
    private static final Beats FLIP = Beats
            .from(BodyPose.torso(-14, 0, 0).head(-18, 0))
            .to(TUCKED, BodyPose.torso(36, 0, 0).head(24, .3), Ease.SNAP)
            .to(FLIPPED - 1, BodyPose.torso(30, 0, 0).head(18, .3), Ease.SMOOTH)
            .to(FLIPPED + 4, BodyPose.torso(6, 0, 0).head(2, 0), Ease.SMOOTH);

    /** How far through its stride a wall run is: -1 to 1, the main leg up (and the main fist back) at 1. */
    public static float wallStride(float age) { return (float) Beats.wave(age, WALL_STRIDE, 1); }
    /** Running on the spot: how far the main leg's up (-1 to 1), quicker and quicker. */
    public static float windStride(float age) { return (float) Math.sin(.9 * age + .045 * age * age); }
    /** How far out the jabbing arm is, three times. */
    public static float jab(float age) {
        float k = (age + .4F) % JAB / JAB;
        return age > JAB * 3 ? 0 : k < .4F ? Beats.move(k, 0, .4F, Ease.SNAP) : 1 - Beats.move(k, .4F, 1, Ease.SMOOTH) * .75F;
    }

    /** Made on the way, over the run's own legs and lean. */
    public static boolean strides(ArmPose pose) {
        return switch (pose) {
            case SPEED_SHOULDER, SPEED_SNATCH, SPEED_PASS_ON, SPEED_WEDGE, SPEED_CANT_STOP, SPEED_ESCORT, SPEED_CLAP -> true;
            default -> false;
        };
    }

    /**
     * How the whole of them's turned about the hip: twist, pitch (forward), roll (over to their right) in degrees, and how far down they
     * are in blocks. {@code hand} is 1 for a right-handed body. Null if they're upright on their own two feet.
     */
    public static float @Nullable [] whole(ArmPose pose, float age, float hand) {
        return switch (pose) {
            // Further than they could stand.
            case SPEED_WIND -> turn(0, 10 + 15 * Beats.move(age, 1, 20, Ease.SMOOTH), 0, .06F * Beats.move(age, 0, 3, Ease.SMOOTH));
            case SPEED_OFF -> turn(0, 34 - 28 * Beats.move(age, 0, LOOSE, Ease.SMOOTH), 0, .08F * (1 - Beats.move(age, 3, LOOSE, Ease.SMOOTH)));
            case SPEED_KICK_OFF -> turn(0, 30 * out(age, 0, 1, 4, 12), 0, 0);
            case SPEED_GONE -> turn(0, 22 * out(age, -1, 0, 1.2F, 5), -13 * hand * out(age, -1, 0, 1, 5), 0);
            case SPEED_WEDGE -> turn(0, 15, 0, .04F);
            case SPEED_CANT_STOP -> turn(0, -9 * out(age, 0, 3, 8, 14), 7 * hand * (float) Math.sin(age * .8F), 0);
            case SPEED_THROUGH, SPEED_LINE -> turn(0, 22 * out(age, -1, 0, THERE, 5), 0, .06F * out(age, -1, 0, THERE, 5));
            case SPEED_DIVE -> turn(0, 74 * (1 - Beats.move(age, 0, 2, Ease.DRIVE)), 0, .34F * out(age, .5F, 2, 6, 12));
            case SPEED_SHOULDER -> turn(0, 16 * out(age, -1, 0, 4, 10), 9 * hand * out(age, -1, 0, 3, 8), 0);
            case SPEED_SNATCH -> turn(0, 12 * out(age, -1, 0, 2, 7), 15 * hand * out(age, -1, 0, 2, 6), 0);
            case SPEED_RESCUE -> turn(0, 12 * out(age, -1, 0, 1, 4), 0, 0);
            case SPEED_PASS_ON -> turn(0, 9 * out(age, 0, 2, 6, 12), 0, 0);
            // Over on the inside.
            case SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT -> { float on = out(age, -1, .6F, 5, 12); yield turn(0, 6 * on, (pose == ArmPose.SPEED_SWERVE_RIGHT ? 36 : -36) * on, .22F * on); }
            case SPEED_HAIRPIN -> { float on = out(age, -1, 1, 6, 12); yield turn(0, 8 * on, 38 * hand * on, .44F * on); }
            case SPEED_ROUND -> turn(0, 5 * out(age, 0, 1, 5, 11), 18 * hand * out(age, -1, 1, 6, 11), .08F * out(age, 0, 1, 6, 11));
            case SPEED_CIRCLING -> turn(0, 10, 24 * hand, .1F);
            case SPEED_TIGHT -> turn(0, 12, 36 * hand, .2F);
            case SPEED_UP_TOP -> turn(1080 * hand * Beats.move(age, 0, 15, Ease.SMOOTH), 0, 0, 0);
            // Side on, and a knee down.
            case SPEED_STOP -> { float on = out(age, -.5F, 2, 9, 15); yield turn(-58 * hand * on, 5 * on, 17 * hand * on, .4F * on); }
            case SPEED_SKIDDING -> { float on = 1 - Beats.move(age, 20, 24, Ease.SMOOTH); yield turn(-64 * hand * on, 6 * on, 23 * hand * on, .5F * on); }
            case SPEED_SKID_STOP -> { float on = out(age, 0, 1.5F, 9, 14); yield turn(-60 * hand * on, 4 * on, 21 * hand * on, .4F * on); }
            case SPEED_SKID_BLOW -> { float on = out(age, 0, 1.5F, 6, 12); yield turn(-34 * hand * on, 4 * on, 13 * hand * on, .3F * on); }
            case SPEED_SKID_BACK -> { float on = out(age, .5F, 3, 12, 17); yield turn(-34 * hand * on, 14 * on - 9 * out(age, -1, .5F, 1.5F, 4), 0, .46F * on); }
            case SPEED_SKID_LEFT, SPEED_SKID_RIGHT -> { float on = out(age, 0, 1.5F, 9, 14); yield turn(0, 7 * on, (pose == ArmPose.SPEED_SKID_RIGHT ? -24 : 24) * on, .42F * on); }
            case SPEED_EASE -> turn(0, -9 * out(age, 0, 4, 8, 15), 0, 0);
            case SPEED_CLAP -> turn(0, 7 * out(age, .5F, 2, 5, 12), 0, 0);
            case SPEED_ALL_OF_IT -> turn(0, 14 * out(age, 0, THERE, 7, 16), 0, .08F * out(age, 0, THERE, 7, 16));
            case SPEED_TUMBLE -> {
                float over = Math.min(1, age / OVER);
                yield turn(0, 270 + (over - 1) * 630, 0, .25F + .51F * over);
            }
            case SPEED_PASS_LEFT, SPEED_PASS_RIGHT -> { float on = out(age, -1, 0, 2, 7); yield turn(0, 13 * on, (pose == ArmPose.SPEED_PASS_RIGHT ? 15 : -15) * on, .06F * on); }
            case SPEED_UNDER -> { float on = out(age, 0, 1.5F, 7, 12); yield turn(0, -33 * on, 9 * hand * on, .58F * on); }
            case SPEED_LUNGE -> turn(0, 16 * out(age, -1, 0, THERE, 5), 0, 0);
            case SPEED_ESCORT -> turn(0, 11, 5 * hand, 0);
            case SPEED_AWAKEN -> turn(0, 24 * out(age, AWAKENED, AWAKENED + 1.5F, AWAKENED + 1.8F, AWAKENED + 5), 0, 0);
            default -> null;
        };
    }
    private static float[] turn(float twist, float pitch, float roll, float drop) { return new float[]{twist, pitch, roll, drop}; }
    /** In by {@code there}, held until {@code till}, and gone by {@code gone}. */
    private static float out(float age, float from, float there, float till, float gone) { return Beats.move(age, from, there, Ease.SNAP) * (1 - Beats.move(age, till, gone, Ease.SMOOTH)); }

    /** Their body for one of their gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SPEED_WIND -> WIND.at(age).sway(0, 12 * windStride(age), 0, 0, 0);
            case SPEED_OFF -> OFF.at(age);
            case SPEED_KICK_OFF -> KICK_OFF.at(age);
            case SPEED_GONE -> GONE.at(age);
            case SPEED_HUSH -> HUSH.at(age);
            case SPEED_WEDGE -> WEDGE.sway(Beats.wave(age, 3, .8), 0, 0, 0, 0);
            case SPEED_CANT_STOP -> CANT_STOP.at(age);
            case SPEED_THROUGH -> THROUGH_IT.at(age);
            case SPEED_LINE -> THROUGH_IT.at(age).mirrored();
            case SPEED_DIVE -> DIVE.at(age);
            case SPEED_SHOULDER -> SHOULDER.at(age);
            case SPEED_SNATCH -> SNATCH.at(age);
            case SPEED_RESCUE -> RESCUE.at(age);
            case SPEED_PASS_ON -> PASS_ON.at(age);
            case SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT -> SWERVE.at(age);
            case SPEED_HAIRPIN -> HAIRPIN.at(age);
            case SPEED_ROUND -> ROUND.at(age);
            case SPEED_CIRCLING -> CIRCLING.sway(0, Beats.wave(age, 5, 6), 0, 0, 0);
            case SPEED_TIGHT -> TIGHT.sway(0, Beats.wave(age, 4, 7), 0, 0, 0);
            case SPEED_UP_TOP -> UP_TOP.at(age);
            case SPEED_SWEEP_IN -> SWEEP_IN.at(age);
            case SPEED_STOP, SPEED_SKID_STOP -> STOP.at(age);
            case SPEED_SKIDDING -> SKIDDING.at(age).sway(Beats.wave(age, 2.4F, 1.2), 0, 0, 0, 0);
            case SPEED_DROP -> DROP.at(age);
            case SPEED_EASE -> EASE.at(age);
            case SPEED_BEHIND -> BEHIND.at(age);
            case SPEED_CLAP -> CLAP.at(age);
            case SPEED_BLOWBACK -> BLOWBACK.at(age);
            case SPEED_ALL_OF_IT -> ALL_OF_IT.at(age);
            case SPEED_TOUCH -> TOUCH.at(age);
            case SPEED_TUMBLE -> TUMBLE.at(age).sway(age > OVER ? Beats.wave(age, 9, 3) : 0, 0, 0, 0, 0);
            // The shoulder goes out after each of them.
            case SPEED_JABS -> JABS.sway(4 * jab(age), -14 * jab(age), 0, 0, .6 * jab(age));
            case SPEED_PASS_LEFT, SPEED_PASS_RIGHT -> PASS.at(age);
            case SPEED_SKID_BLOW -> SKID_BLOW.at(age);
            case SPEED_UNDER -> UNDER.at(age);
            case SPEED_TOO_SLOW -> TOO_SLOW.at(age);
            // They can't stand still: a foot goes, and then the other one.
            case SPEED_GUARD -> GUARD.lift(Math.max(0, Beats.wave(age, BOUNCE, .7))).sway(0, Beats.wave(age, BOUNCE * 2, 5), 0, 0, 0);
            case SPEED_LUNGE -> LUNGE.at(age);
            // One of them tearing loose: a flicker between turns faster than the eye.
            case SPEED_SPLIT -> SPLIT.at(age).sway(0, age < 9 ? Beats.wave(age, 1, 13) * (1 - age / 9) : 0, 0, 0, 0);
            case SPEED_THROW -> THROW.at(age);
            case SPEED_ESCORT -> ESCORT;
            case SPEED_STILL -> STILL;
            case WIND_ARMS -> ARMS.sway(Beats.wave(age, CIRCLE, 1), 0, 0, 0, 0);
            // In step with the arms: the main shoulder comes forward with the main fist.
            case SPEED_FLURRY -> FLURRY.sway(0, Beats.wave(age, PUMP, 16) * Beats.move(age, 0, 1, Ease.SMOOTH), 0, 0, 0);
            case SPEED_SKID_BACK -> SKID_BACK.at(age);
            case SPEED_SKID_LEFT, SPEED_SKID_RIGHT -> SKID_SIDE.at(age);
            case SPEED_AWAKEN -> AWAKEN.at(age);
            // The shoulders turn with the pumping fists, against the legs.
            case SPEED_WALL_RUN -> WALL.sway(0, -7 * wallStride(age), 0, 0, 0);
            case SPEED_WALL_VAULT -> VAULT.at(age);
            case SPEED_WALL_FLIP -> FLIP.at(age);
            default -> BodyPose.NONE;
        };
    }
}
