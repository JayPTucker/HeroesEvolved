package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;

/**
 * How an empath moves: somebody who can't help doing what you do, and is as surprised as you are when it works.
 *
 * <p>Four families. <b>The watching</b>: the head tips over to one side, and the weight shifts just before yours does. <b>The copy</b>: yours, exactly, a
 * shade late; what they copy is shown with its owner's own gesture, and in what's left, one hand does a thing and the other one does it after. <b>The
 * mirror</b>: yours, the wrong way round. <b>The two of you</b>: one move with two people in it, on the same foot. What's nobody's but theirs starts with
 * a hand over the heart. They never go first, and they never strike a pose: every shape they make was somebody else's a moment ago, and once it's
 * done they stand there with their head on one side to see what you'll do next. The arms are {@code client/MimicPoses}', on the same ticks.
 */
public final class MimicMotion {
    /** The other hand does it too, this much after the first. */
    public static final float ECHO = 2;
    /** A hand's on somebody by here; the heart's been reached for by here. */
    public static final float REACHED = 3, HEART = 3;
    /** Absorb: still reaching until here, then drawn in to the chest by here. */
    public static final float HOLDING = 5, PULLED = 13;
    /** A shift: gone in over the heart by here, and somebody else by here. */
    public static final float IN = 3.5F, OTHER = 6;
    /** The surge goes out on each of these. Calm's all the way down by here. */
    public static final float BEAT_ONE = 4, BEAT_TWO = 10, PRESSED = 18;
    /** Opening to everybody: both hands at the heart until here, and out by here. */
    public static final float GATHERED = 3, SPREAD = 7;
    /** All of them, one after another: the first hand's out as it's shown, and the second by here. */
    public static final float SECOND = 3.6F;
    /** The first time: everybody's feelings pour in until here (its charge, in ticks), and then it all goes back out, half a beat late. */
    public static final int AWAKENED = 50;
    public static final float LATE = 1;

    private static final Map<ArmPose, Beats> BODIES = new EnumMap<>(ArmPose.class);
    private MimicMotion() {}

    /** Stood with the feet close and the weight on the front one, head over to one side. */
    private static BodyPose watch(double fold, double turn) { return BodyPose.torso(fold, turn, -2).hips(.6, .2).stand(.8, -2.6, 1.8, 2).cock(-11); }
    private static final BodyPose REST = watch(1, 5);

    private static void put(ArmPose pose, Beats beats) { BODIES.put(pose, beats); }

    static {
        // ---- The watching
        // Both hands turned over and looked at. Nothing. Oh well.
        put(MIMIC_NOTHING, Beats.from(BodyPose.torso(6, 0, 0).stand(1.2, -1.4, 1.2, 1.4).head(10, 0)).to(3, BodyPose.torso(13, 0, 0).hips(0, -.4).stand(1.4, -1.4, 1.4, 1.4).head(21, 0), Ease.SMOOTH).hold(7)
                .to(9, BodyPose.torso(-4, 0, 3).lift(.3).stand(1.2, -1.4, 1.2, 1.4).head(-3, 0).cock(16), Ease.SNAP).hold(12).to(16, REST, Ease.SMOOTH));
        put(MIMIC_LISTEN, Beats.from(watch(3, 0)).to(6, BodyPose.torso(10, 0, -3).hips(0, -.4).stand(2, -2, 2, 2).head(17, 0).cock(-12), Ease.SMOOTH));
        // It came past, and they weren't there. They'd gone before it was thrown.
        put(MIMIC_KNEW, Beats.from(BodyPose.torso(-3, -22, -9).hips(-1.2, 0).stand(1, -1.4, 2.8, 1.4).cock(8)).to(2, BodyPose.torso(-7, -36, -15).hips(-2, -.4).stand(1, -1.2, 4, 1.8).head(2, .15).cock(12), Ease.SNAP)
                .hold(7).to(14, REST, Ease.SMOOTH));
        put(MIMIC_SENSE, Beats.from(BodyPose.torso(2, 0, 0).stand(1.5, -3, 1.5, 2.6)).to(5, BodyPose.torso(7, -10, -8).hips(-.4, 0).stand(1.8, -3, 2.2, 3).head(10, .1).cock(-14), Ease.SMOOTH));
        // Eyes shut. What was it, that thing they did?
        put(MIMIC_REMEMBER, Beats.from(watch(4, 0)).to(5, BodyPose.torso(9, -8, 3).hips(.3, -.2).stand(1.2, -2.2, 1.8, 2).head(15, .1).cock(9), Ease.SMOOTH).hold(14)
                // That's it.
                .to(17, BodyPose.torso(-5, 6, 0).lift(.3).stand(1.2, -2.2, 1.8, 2).head(-7, 0), Ease.SNAP).hold(20).to(25, REST, Ease.SMOOTH));
        // Whatever they'd be doing if they were you, and they are doing it.
        put(MIMIC_FOLDED, Beats.from(watch(-2, 0)).to(5, BodyPose.torso(-6, 7, 0).hips(.8, -.3).stand(1, -.8, 2, 2.6).head(3, 0).cock(-9), Ease.SMOOTH));
        put(MIMIC_SPOT, Beats.from(BodyPose.torso(0, 0, 0)));

        // ---- The copy: what a creature does, done by somebody who's never done it
        // There's no bow. It goes anyway.
        put(MIMIC_BOW, Beats.from(BodyPose.torso(-3, -38, -2).stand(1.2, 4.4, 1, -5).aim(0, 1)).to(1.6F, BodyPose.torso(-7, -46, -3).hips(0, -.4).stand(1.2, 4.6, 1, -5).aim(0, 1), Ease.SNAP).hold(7).to(9, BodyPose.torso(-2, -30, 0).stand(1.2, 3, 1, -3).cock(-14), Ease.SMOOTH)
                .to(16, REST, Ease.SMOOTH));
        put(MIMIC_LOB, Beats.from(BodyPose.torso(-13, -22, -5).hips(0, -1).stand(1.2, -4, 1.6, 4)).to(2.4F, BodyPose.torso(17, 24, 6).hips(.2, 1.4).stand(.8, -5.4, 1.2, 4.6).head(-6, 0), Ease.DRIVE).to(6, BodyPose.torso(20, 32, 6).hips(.2, 1.2).stand(.8, -5, 1.2, 4), Ease.SMOOTH)
                .to(16, REST, Ease.SMOOTH));
        // One, two, three, off the ends of the fingers.
        put(MIMIC_THREE, Beats.from(BodyPose.torso(4, 26, 3).hips(.2, .6).stand(1, -4, 1.2, 3.4).aim(1, 0)).to(3, BodyPose.torso(-2, 12, 0).stand(1, -4, 1.2, 3.4).aim(1, 0), Ease.SMOOTH).to(5, BodyPose.torso(5, 27, 3).hips(.2, .8).stand(1, -4, 1.2, 3.4).aim(1, 0), Ease.SNAP)
                .to(8, BodyPose.torso(-2, 12, 0).stand(1, -4, 1.2, 3.4).aim(1, 0), Ease.SMOOTH).to(10, BodyPose.torso(8, 30, 4).hips(.2, 1).stand(1, -4.4, 1.2, 3.8).aim(1, 0), Ease.SNAP).hold(12).to(18, REST, Ease.SMOOTH));
        // And they look as if they'd rather not have.
        put(MIMIC_SPIT, Beats.from(BodyPose.torso(-17, 0, 0).hips(0, -.8).stand(1.4, -2, 1.4, 2.6).head(-15, 0)).to(1.8F, BodyPose.torso(21, 0, 0).hips(0, .8).stand(1.4, -3, 1.4, 3).head(4, 0), Ease.SNAP).hold(5).to(8, BodyPose.torso(4, 0, 0).stand(1.4, -2.4, 1.4, 2.4).head(-3, 0).cock(15), Ease.SMOOTH)
                .to(16, REST, Ease.SMOOTH));
        // One hand up out of the ground, and then the other.
        put(MIMIC_FANGS, Beats.from(BodyPose.torso(30, -14, 0).hips(0, -1).stand(2.6, -3.6, 2.6, 3.4).head(-12, 0)).to(3, BodyPose.torso(8, 14, -3).stand(2.4, -3.6, 2.4, 3.4).head(-7, 0), Ease.DRIVE).to(3 + ECHO, BodyPose.torso(-8, -10, 3).lift(.3).stand(2.2, -3.2, 2.2, 3).head(-6, 0), Ease.DRIVE)
                .hold(10).to(17, REST, Ease.SMOOTH));
        put(MIMIC_BURST, Beats.from(BodyPose.torso(34, 0, 0).hips(0, -.8).stand(2.4, -2.2, 2.4, 2.2).head(26, 0)).hold(.6F).to(2.4F, BodyPose.torso(-19, 0, 0).lift(1.1).stand(2.6, -2.4, 2.6, 2.4).head(-17, 0), Ease.SNAP).hold(5)
                .to(9, BodyPose.torso(7, 0, 0).hips(0, -.4).stand(2.2, -2.2, 2.2, 2.2).head(7, 0).cock(9), Ease.SMOOTH).to(17, REST, Ease.SMOOTH));
        // Long arms, and a head that doesn't sit quite right.
        put(MIMIC_ELSEWHERE, Beats.from(BodyPose.torso(-9, 0, 0).lift(1).stand(.4, -.6, .4, .6).head(-4, 0).cock(-24)).hold(3).to(7, BodyPose.torso(-3, 0, 0).lift(.4).stand(.6, -1, .8, 1).cock(-20), Ease.SMOOTH).to(14, REST, Ease.SMOOTH));
        put(MIMIC_CLIMB, Beats.from(BodyPose.torso(-6, 14, 5).head(-17, 0)).to(4, BodyPose.torso(4, -14, -5).head(-17, 0), Ease.DRIVE).to(8, BodyPose.torso(-6, 14, 5).head(-17, 0), Ease.DRIVE).to(12, BodyPose.torso(4, -12, -4).head(-14, 0), Ease.DRIVE).to(16, BodyPose.torso(0, 0, 0), Ease.SMOOTH));
        put(MIMIC_ROAR, Beats.from(BodyPose.torso(-15, 0, 0).hips(0, -1).stand(3, -2.4, 3, 2.4).head(-12, 0)).to(1.8F, BodyPose.torso(29, 0, 0).hips(0, .8).stand(3.6, -3.6, 3.6, 3).head(-25, 0), Ease.SNAP).hold(9).to(17, REST, Ease.SMOOTH));
        put(MIMIC_RAM, Beats.from(BodyPose.torso(29, 0, 0).hips(0, 1).stand(1.2, -4.6, 1.2, 5).head(20, 0)).to(3, BodyPose.torso(38, 0, 0).hips(0, 2.2).stand(1.2, -6, 1.2, 6.6).head(27, 0), Ease.DRIVE).hold(6).to(9, BodyPose.torso(-5, 0, 0).hips(0, -.4).stand(1.6, -2, 1.6, 2).head(5, 0).cock(13), Ease.SMOOTH)
                .to(16, REST, Ease.SMOOTH));
        // It was somebody's hand, and now it's their hands as well: what a move looks like when nobody's shown them one.
        put(MIMIC_PUSH, Beats.from(BodyPose.torso(10, 25, 3).hips(.2, 1.7).stand(.9, -5.8, 1.1, 4.8).aim(1, 0)).hold(1.4F).to(4, BodyPose.torso(-4, 14, 0).hips(0, -.2).stand(1, -4.6, 1.2, 3.8).aim(1, 0), Ease.SNAP).to(12, REST, Ease.SMOOTH));
        // Kept: closed on in front, and put away.
        put(MIMIC_KEEP, Beats.from(BodyPose.torso(7, 20, 2).hips(.1, .9).stand(1, -4.6, 1.2, 3.8).aim(1, 0)).hold(1.5F).to(6, BodyPose.torso(9, -9, -2).stand(1.2, -2.6, 1.6, 2.4).head(17, 0), Ease.SMOOTH).hold(11).to(17, REST, Ease.SMOOTH));

        // ---- The heart
        put(MIMIC_THREAD, Beats.from(BodyPose.torso(8, -12, -3).stand(1.2, -3, 1.4, 2.8).head(6, 0)).to(3.4F, BodyPose.torso(9, 22, 3).hips(.1, .9).stand(1, -4.8, 1.2, 4).cock(-9).aim(1, 0), Ease.SMOOTH).hold(9).to(15, REST, Ease.SMOOTH));
        // In at somebody's side, and it stays there.
        put(MIMIC_TOUCH, Beats.from(BodyPose.torso(5, 6, 2).hips(0, .5).stand(1, -4, 1.2, 3.4).aim(1, 0)).to(REACHED, BodyPose.torso(12, 25, 4).hips(.1, 1.4).stand(.7, -6, 1.1, 5).cock(-8).aim(1, 0), Ease.SMOOTH).to(REACHED + 4, BodyPose.torso(15, 27, 5).hips(.1, 1.7).stand(.7, -6, 1.1, 5).head(7, .1).cock(-10).aim(1, 0), Ease.SMOOTH));
        // Everybody down there.
        put(MIMIC_BELOW, Beats.from(BodyPose.torso(-10, 0, 0).head(4, 0)).to(3, BodyPose.torso(28, 0, 0).head(16, 0), Ease.SNAP).hold(9).to(16, BodyPose.torso(2, 0, 0), Ease.SMOOTH));
        put(MIMIC_BRUSH, Beats.from(BodyPose.torso(7, 12, 3)).to(4, BodyPose.torso(8, -10, 6).head(-2, .3), Ease.SMOOTH).hold(18).to(26, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        put(MIMIC_LEND, Beats.from(BodyPose.torso(9, 0, 0).stand(1.2, -2.4, 1.2, 2.4).head(13, 0)).to(5, BodyPose.torso(13, 0, 0).hips(0, .9).stand(1.1, -4, 1.1, 3.4).head(4, 0).cock(-10), Ease.SMOOTH).hold(11).to(17, REST, Ease.SMOOTH));
        // In over the heart, and up out of it somebody else. It goes through the shoulders on the way.
        put(MIMIC_SHIFT, Beats.from(BodyPose.torso(8, -6, -2).stand(1.2, -2.6, 1.4, 2.4).head(8, .2)).to(IN, BodyPose.torso(21, -15, -5).hips(0, -.5).stand(1.2, -2.8, 1.4, 2.6).head(18, .3), Ease.SMOOTH)
                .to(OTHER, BodyPose.torso(-9, 12, 4).hips(.5, .3).lift(.4).stand(2.4, -3.4, 2.2, 3.2).head(-8, .1), Ease.SNAP).to(9, BodyPose.torso(-2, 6, 2).hips(.3, .2).stand(2, -3, 2, 2.8), Ease.SMOOTH).to(14, REST, Ease.SMOOTH));
        // From the heart, all the way out, and across them.
        put(MIMIC_LASH, Beats.from(BodyPose.torso(7, -28, -6).hips(-.3, -.6).stand(1.4, -4.4, 1.4, 4).head(4, .1)).hold(.8F).to(MimicGeometry.LASH_HIT, BodyPose.torso(13, 32, 7).hips(.4, 1.5).stand(1, -6.6, 1, 5.2).head(-4, .1), Ease.DRIVE)
                .to(6, BodyPose.torso(11, 42, 8).hips(.4, 1.2).stand(1, -6, 1, 5), Ease.SMOOTH).to(14, REST, Ease.SMOOTH));
        put(MIMIC_SURGE, Beats.from(BodyPose.torso(17, 0, 0).stand(2, -3, 2, 3).head(13, .2)).hold(1).to(BEAT_ONE, BodyPose.torso(-10, 0, 0).lift(.4).stand(2.6, -3.2, 2.6, 3).head(-8, 0), Ease.SNAP).to(BEAT_TWO - 3, BodyPose.torso(9, 0, 0).stand(2.4, -3.2, 2.4, 3).head(4, 0), Ease.SMOOTH)
                .to(BEAT_TWO, BodyPose.torso(-15, 0, 0).hips(0, .3).lift(.8).stand(3, -3.4, 3, 3.2).head(-12, 0), Ease.SNAP).hold(13).to(21, REST, Ease.SMOOTH));
        put(MIMIC_CALM, Beats.from(BodyPose.torso(-3, 4, 0).stand(2, -3.2, 2, 3)).to(PRESSED, BodyPose.torso(15, 7, 2).hips(0, -.4).stand(3, -3.4, 3, 3.2).head(13, .2), Ease.SMOOTH).to(27, watch(4, 5), Ease.SMOOTH));
        put(MIMIC_ABSORB, Beats.from(BodyPose.torso(8, 0, 0).hips(0, .4).stand(1.4, -4, 1.4, 3.2).aim(1, 1)).to(REACHED, BodyPose.torso(17, 0, 0).hips(0, 1.2).stand(1, -6, 1, 5).aim(1, 1), Ease.SMOOTH).hold(HOLDING)
                .to(PULLED, BodyPose.torso(26, 0, 0).hips(0, -1).stand(2.2, -3, 2.2, 3.2).head(20, .2), Ease.SMOOTH).to(20, BodyPose.torso(10, 0, 0).hips(0, -.4).stand(2, -2.8, 2, 2.8).head(9, 0), Ease.SMOOTH));
        put(MIMIC_OPEN, Beats.from(BodyPose.torso(14, 0, 0).stand(1.6, -3.2, 1.6, 3).head(12, .2)).hold(GATHERED).to(SPREAD, BodyPose.torso(-14, 0, 0).hips(0, .3).lift(.7).stand(2.6, -3, 2.6, 3).head(-12, 0), Ease.SMOOTH));
        // Everybody they ever met, all in the one body, all at once: it goes off in them like a shout.
        put(MIMIC_EVERYONE, Beats.from(BodyPose.torso(24, -8, -4).hips(0, -.6).stand(2.6, -2.8, 2.6, 2.8).head(22, .2)).hold(1).to(3.4F, BodyPose.torso(-23, 0, 0).lift(1.2).stand(3.2, -3, 3.2, 3).head(-20, 0), Ease.SNAP).to(9, BodyPose.torso(-15, 16, 5).lift(.7).stand(3, -3, 3, 3).head(-10, 0), Ease.SMOOTH)
                .to(14, BodyPose.torso(-12, -16, -5).lift(.6).stand(3, -3, 3, 3).head(-8, 0), Ease.SMOOTH).to(27, watch(2, 5), Ease.SMOOTH));
        // And then nobody. Holding on to the one person who's left.
        put(MIMIC_QUIET, Beats.from(BodyPose.torso(8, 0, 0).stand(1.6, -1.6, 1.6, 1.6).head(12, 0)).to(7, BodyPose.torso(17, 0, 0).hips(0, -.8).stand(1.2, -1, 1.2, 1.4).head(24, 0).cock(6), Ease.SMOOTH));
        // Watch me.
        put(MIMIC_SIMON, Beats.from(BodyPose.torso(3, -10, 0).stand(1.4, -2, 1.6, 2)).to(3, BodyPose.torso(-7, 14, 0).lift(.5).hips(.3, 0).stand(1, -2.2, 1.6, 2).head(3, 0), Ease.SNAP).hold(11).to(14, BodyPose.torso(8, 24, 3).hips(.2, .8).stand(1, -4, 1.4, 3.2).aim(1, 0).cock(-13), Ease.SNAP).hold(16)
                .to(21, REST, Ease.SMOOTH));
        // In at one hand, and across, and out at the other.
        put(MIMIC_PASS, Beats.from(BodyPose.torso(6, -28, -4).hips(-.4, .7).stand(1.2, 3.4, 1, -4.6).aim(0, 1)).hold(3).to(8, BodyPose.torso(-6, 0, 0).stand(2.4, -.6, 2.4, .6).head(3, 0), Ease.SMOOTH).to(12, BodyPose.torso(8, 30, 5).hips(.4, .9).stand(1, -5, 1.2, 4).aim(1, 0), Ease.DRIVE).hold(16).to(23, REST, Ease.SMOOTH));

        // ---- The two of you
        // You. And me.
        put(MIMIC_PICK, Beats.from(BodyPose.torso(2, 6, 0).stand(1, -2.6, 1.6, 2.2).aim(1, 0)).to(1.6F, BodyPose.torso(7, 22, 3).hips(.2, .8).stand(.8, -4.2, 1.2, 3.4).cock(-12).aim(1, 0), Ease.SNAP).hold(6).to(9, BodyPose.torso(-4, -8, 0).stand(1, -2.4, 1.6, 2).cock(-12), Ease.SMOOTH).hold(12)
                .to(17, REST, Ease.SMOOTH));
        put(MIMIC_WITH, Beats.from(BodyPose.torso(3, 0, 0).stand(1.6, -1.2, 1.6, 1.2)).to(5, BodyPose.torso(5, 0, 0).hips(0, -.3).stand(2, -1.2, 2, 1.2), Ease.SMOOTH));
        // Up there on the same breath, knees drawn up, looking across.
        put(MIMIC_COMES_DOWN, Beats.from(BodyPose.torso(14, 0, 0).head(-6, 0)).to(3, BodyPose.torso(-13, 8, 3).head(-3, .3), Ease.SNAP).to(12, BodyPose.torso(-3, 5, 0).head(12, 0), Ease.SMOOTH).to(24, BodyPose.torso(12, 0, 0).head(16, 0), Ease.SMOOTH));
        put(MIMIC_LANDED, Beats.from(BodyPose.torso(50, 24, 9).stand(2.4, -7.4, 2.4, 7).head(-8, .2)).to(1.4F, BodyPose.torso(56, 28, 10).stand(2.6, -8, 2.6, 7.6).head(-6, .2), Ease.SNAP).hold(4).to(10, BodyPose.torso(8, 6, 0).stand(1.4, -3.2, 1.6, 2.8).cock(-14), Ease.SMOOTH).to(15, REST, Ease.SMOOTH));
        // Running, and a look across to see how you're doing it.
        put(MIMIC_KEEPS_UP, Beats.from(BodyPose.torso(7, -8, 0)).to(3, BodyPose.torso(9, -25, 3).head(-2, .9).cock(-9), Ease.SMOOTH).hold(8).to(13, BodyPose.torso(7, 0, 0), Ease.SMOOTH));
        put(MIMIC_ROUND, Beats.from(BodyPose.torso(3, -46, -9).hips(-.6, 0).stand(1.4, 1.6, .4, -1.8)).to(3.4F, BodyPose.torso(2, 40, 9).hips(.6, 0).stand(.4, -1.8, 1.8, 2), Ease.DRIVE).to(6, BodyPose.torso(-4, 26, 4).hips(.5, 0).stand(.7, -2.2, 1.8, 2).cock(-15), Ease.SMOOTH).hold(9).to(15, REST, Ease.SMOOTH));
        put(MIMIC_SLAP, Beats.from(BodyPose.torso(3, -30, -4).hips(-.2, -.3).stand(1.2, -2.4, 1.2, 2.4)).to(2, BodyPose.torso(3, 24, 5).hips(.3, .6).lift(.4).stand(1, -3.4, 1.2, 2.8).head(-5, .2), Ease.DRIVE).to(5, BodyPose.torso(0, 40, 6).hips(.3, .3).stand(1, -3, 1.2, 2.6).head(-4, .5), Ease.SMOOTH).to(13, REST, Ease.SMOOTH));
        // You both said it. Neither of you can say anything now.
        put(MIMIC_JINX, Beats.from(BodyPose.torso(-7, 0, 0).hips(0, -.4).lift(.3).stand(1.4, -1.4, 1.4, 1.8).head(-5, 0)).to(3, BodyPose.torso(3, 0, 0).stand(1.4, -1.4, 1.4, 1.6).head(4, 0).cock(13), Ease.SMOOTH).hold(18).to(25, REST, Ease.SMOOTH));
        put(MIMIC_BELL, Beats.from(BodyPose.torso(0, 0, 0).stand(2, -1.4, 2, 1.4)).to(24, BodyPose.torso(0, 0, 0).stand(1.4, -1.4, 1.6, 1.6), Ease.SMOOTH));
        put(MIMIC_WORK, Beats.from(BodyPose.torso(8, 0, 0).stand(1.6, -2, 1.6, 2).head(8, 0)).to(4, BodyPose.torso(16, 6, 0).hips(0, .3).stand(1.8, -2.4, 1.8, 2.4).head(13, 0), Ease.SMOOTH));
        // It gets everybody.
        put(MIMIC_YAWN, Beats.from(BodyPose.torso(7, 0, 0).stand(1.2, -1.4, 1.4, 1.4).head(9, 0)).to(14, BodyPose.torso(-16, 7, 3).lift(.6).hips(0, .2).stand(1.6, -1.4, 1.8, 1.4).head(-19, 0), Ease.SMOOTH).hold(23).to(31, BodyPose.torso(9, 0, 0).hips(0, -.4).stand(1.4, -1.6, 1.6, 1.6).head(12, 0), Ease.SMOOTH)
                .to(40, REST, Ease.SMOOTH));

        // ---- Likewise
        // The first hand's theirs. The one behind it's in case.
        put(MIMIC_GUARD, Beats.from(BodyPose.torso(9, 14, 2).hips(.1, .6).stand(1.2, -5, 1.4, 4).aim(1, 1)).to(4, BodyPose.torso(7, 21, 2).hips(0, -.5).stand(1.4, -5.4, 1.9, 4.8).cock(-9).aim(1, 1), Ease.SMOOTH));
        put(MIMIC_BOTH_ARMS, Beats.from(BodyPose.torso(17, 0, 0).hips(0, -.8).stand(2.2, -3, 2.2, 3).head(4, 0)).to(3, BodyPose.torso(21, -6, 0).hips(0, -1).stand(2.6, -3.4, 2.6, 3.8).head(2, 0), Ease.SNAP));
        // Have it back.
        put(MIMIC_RETURN, Beats.from(BodyPose.torso(-8, -18, -3).hips(0, -1).stand(1.4, -5, 1.8, 4.2)).to(1.8F, BodyPose.torso(11, 33, 5).hips(.2, 1.7).stand(.9, -6.4, 1.1, 5.2).aim(1, 0), Ease.SNAP).to(5, BodyPose.torso(3, 24, 3).hips(.1, .6).stand(1, -5, 1.2, 4.2).aim(1, 0), Ease.SMOOTH).to(12, REST, Ease.SMOOTH));

        // ---- All together: one hand, and then the other, and then everybody
        put(MIMIC_EACH, Beats.from(BodyPose.torso(8, 28, 4).hips(.3, 1).stand(1.2, -5, 1.4, 4.2).aim(1, 0)).hold(1.4F).to(SECOND, BodyPose.torso(9, -28, -4).hips(-.3, 1).stand(1.2, -5, 1.4, 4.2).aim(0, 1), Ease.DRIVE).hold(6).to(15, REST, Ease.SMOOTH));
        put(MIMIC_AT_ONCE, Beats.from(BodyPose.torso(20, 0, 0).hips(0, -.8).stand(2, -3.6, 2, 3.6).head(14, 0)).hold(.6F).to(2.4F, BodyPose.torso(-6, 0, 0).hips(0, 1.7).stand(1.4, -5.8, 1.4, 5).head(-5, 0), Ease.SNAP).hold(8).to(17, REST, Ease.SMOOTH));
        put(MIMIC_DOWN, Beats.from(BodyPose.torso(-19, 8, 2).head(-4, 0)).to(2, BodyPose.torso(17, 14, 5).head(9, 0), Ease.DRIVE).to(2 + ECHO, BodyPose.torso(35, -10, -5).head(9, 0), Ease.DRIVE).hold(9).to(16, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        put(MIMIC_AHEAD, Beats.from(BodyPose.torso(6, -18, -2).head(-3, 0).aim(1, 1)).to(2, BodyPose.torso(14, 22, 4).head(-8, 0).aim(1, 1), Ease.SNAP).hold(8).to(16, BodyPose.torso(5, 0, 0), Ease.SMOOTH));

        // ---- Same as You
        put(MIMIC_THEIRS, Beats.from(BodyPose.torso(3, -22, -3).hips(-.1, -.4).stand(1.1, -3.4, 1.4, 3.2)).hold(1).to(MimicGeometry.STRIKE_HIT, BodyPose.torso(12, 32, 5).hips(.2, 1.3).stand(.6, -5.4, 1.2, 5).aim(1, 0), Ease.DRIVE).to(5, BodyPose.torso(8, 26, 3).hips(.1, .8).stand(.8, -4.6, 1.2, 4).aim(1, 0), Ease.SMOOTH)
                .to(11, REST, Ease.SMOOTH));
        // Both hands to the heart first. And then it's right in under theirs, flat, and it isn't anybody's but this one's.
        put(MIMIC_OWN, Beats.from(BodyPose.torso(14, -14, -3).hips(0, -1.2).stand(1.6, -3.6, 1.6, 3.6).head(10, .1)).hold(1.4F).to(MimicGeometry.PALM_HIT, BodyPose.torso(9, 27, 3).hips(.1, 2.3).stand(.7, -7, 1, 6.2).head(-3, 0).aim(1, 0), Ease.DRIVE).hold(9).to(16, REST, Ease.SMOOTH));
        // Just where you were about to put yours.
        put(MIMIC_STEPS, Beats.from(BodyPose.torso(-6, 14, 2).hips(0, -.6).stand(.6, -5, 1.4, 2.6).head(9, 0)).to(MimicGeometry.STEP_HIT, BodyPose.torso(7, 26, 4).hips(.2, 2).stand(.4, -7.8, 1.6, 4.6).head(14, 0), Ease.DRIVE).hold(7).to(14, REST, Ease.SMOOTH));
        put(MIMIC_MIRROR_STEP, Beats.from(BodyPose.torso(7, 26, 10).hips(1.4, 0).stand(3.4, -1.8, .8, 1.4)).to(2, BodyPose.torso(5, 44, 15).hips(2, .2).stand(4.8, -1.4, .8, 1.8).head(0, .1), Ease.SNAP).to(6, BodyPose.torso(3, -30, -5).hips(.4, 0).stand(1.4, -2.2, 1.8, 2.2).cock(-13), Ease.SMOOTH).to(12, REST, Ease.SMOOTH));
        put(MIMIC_AWAY, Beats.from(BodyPose.torso(-10, 6, 0).hips(0, -1).stand(1.2, -5, 1.4, 1.6)).to(2, BodyPose.torso(-17, 8, 0).hips(0, -1.9).stand(1.3, -6, 1.5, 2.6).head(6, 0), Ease.SNAP).hold(4).to(12, REST, Ease.SMOOTH));
        put(MIMIC_AFTER_YOU, Beats.from(BodyPose.torso(15, 10, 6).hips(.6, .5).stand(1.2, -4.4, 1.4, 4).head(-3, 0)).to(2, BodyPose.torso(21, 40, 11).hips(.9, 2).stand(.9, -6.8, 1.5, 5.8).head(-6, .1), Ease.SNAP).hold(5).to(12, REST, Ease.SMOOTH));

        // ---- The supers' own
        // Everybody's threads, hand over hand, back over one shoulder.
        put(MIMIC_PLAIT, Beats.from(BodyPose.torso(14, 12, 0).hips(0, .4).stand(2, -4.4, 2, 4).head(6, 0)).to(14, BodyPose.torso(-13, -38, -8).hips(-.3, -1.8).stand(2.6, -5, 2.8, 5.4).head(0, 0), Ease.SMOOTH).hold(16));
        put(MIMIC_DRIVE, Beats.from(BodyPose.torso(-9, -36, -7).hips(-.3, -1.4).stand(2.2, -5, 2.4, 5)).to(1.8F, BodyPose.torso(18, 38, 7).hips(.4, 2.6).stand(1, -7.6, 1.2, 7).head(-6, 0).aim(1, 0), Ease.DRIVE).to(5, BodyPose.torso(20, 42, 7).hips(.4, 2.8).stand(1, -7.6, 1.2, 7).head(-6, 0).aim(1, 0), Ease.SMOOTH).hold(8)
                .to(14, REST, Ease.SMOOTH));
        put(MIMIC_SOUL, Beats.from(BodyPose.torso(8, 0, 0).hips(0, .8).stand(1.6, -4, 1.6, 3.4).aim(1, 1)).to(4, BodyPose.torso(-4, 0, 0).hips(0, -.6).stand(1.8, -4.2, 1.8, 3.8).cock(-8).aim(1, 1), Ease.SMOOTH));

        // The first time. They're everybody in the street, one after another, and they can't stop: somebody with their arms folded, somebody asking for
        // something, somebody waving to a friend, somebody ready for a fight. Then it's all of them, and they go down over it; and then, half a beat
        // late, it all goes back out.
        put(MIMIC_AWAKEN, Beats.from(BodyPose.torso(7, 0, 0).stand(1.4, -2, 1.4, 2).head(12, .2)).hold(5).to(7, BodyPose.torso(-8, 8, 0).hips(.8, -.4).stand(1, -.8, 2, 2.6).head(-2, 0).cock(-7), Ease.SNAP).hold(13)
                .to(15, BodyPose.torso(20, 18, 3).hips(0, .6).stand(1.4, -4, 1.4, 3.4).head(-12, 0), Ease.SNAP).hold(21).to(23, BodyPose.torso(-7, -12, -6).lift(.6).hips(-.4, 0).stand(1, -1.4, 1.6, 1.4).head(-9, 0), Ease.SNAP).hold(29)
                .to(31, BodyPose.torso(14, -30, 0).hips(0, -.6).stand(1.6, 3.6, 1.6, -4.4).head(5, 0), Ease.SNAP).hold(36).to(42, BodyPose.torso(31, -10, -5).hips(0, -.8).stand(3.2, -3, 3.2, 3).head(24, .4), Ease.SMOOTH).hold(AWAKENED + LATE)
                .to(AWAKENED + LATE + 3, BodyPose.torso(-22, 0, 0).hips(0, .4).lift(1.3).stand(2.8, -3, 2.8, 3).head(-18, 0), Ease.SNAP).to(AWAKENED + 14, BodyPose.torso(-15, 0, 0).hips(0, .2).lift(.8).stand(2.6, -3, 2.6, 3).head(-13, 0), Ease.SMOOTH)
                .to(AWAKENED + 32, watch(-4, 5), Ease.SMOOTH));
    }

    /** One heartbeat's push, at full strength on the beat and gone three ticks either side. */
    public static float heartbeat(float age) { return Math.max(0, 1 - Math.abs(age - BEAT_ONE) / 3F) + Math.max(0, 1 - Math.abs(age - BEAT_TWO) / 3F); }
    /** Swung from the waist: how far over they are, -1 to 1, and it dies away. The arms hang and go the other way. */
    public static float tolls(float age) { return (float) Math.sin(age * Math.PI * 2 / 11) * Math.max(0, 1 - age / 25) * Beats.settled(age, 0); }
    /** The hammer that isn't there: 0 up, 1 down. */
    public static float hammers(float age) { float t = (age % 9) / 9; return t < .62F ? 1 - Beats.move(t, 0, .62F, Ease.SMOOTH) : Beats.move(t, .62F, .82F, Ease.DRIVE); }

    /** The body for one of their gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        Beats beats = BODIES.get(pose);
        if (beats == null) return BodyPose.NONE;
        BodyPose at = beats.at(age);
        return switch (pose) {
            // One foot, and then the other: whoever's beside them is doing it as well.
            case MIMIC_WITH -> at.sway(0, Beats.wave(age, 22, 6) * Beats.settled(age, 3), Beats.wave(age, 22, 5) * Beats.settled(age, 3), Beats.wave(age, 22, 1.1) * Beats.settled(age, 3), 0);
            case MIMIC_LISTEN -> at.sway(Beats.wave(age, 34, 1.3) * Beats.settled(age, 6), Beats.wave(age, 58, 5) * Beats.settled(age, 6), 0, 0, 0);
            case MIMIC_SENSE -> at.sway(0, Beats.wave(age, 44, 7) * Beats.settled(age, 5), Beats.wave(age, 40, 1.5) * Beats.settled(age, 5), 0, 0);
            case MIMIC_CALM -> at.sway(Beats.wave(age, 21, 1.5) * Beats.settled(age, 2), 0, 0, 0, 0);
            case MIMIC_FOLDED -> at.sway(Beats.wave(age, 40, 1) * Beats.settled(age, 5), 0, 0, Beats.wave(age, 74, .5) * Beats.settled(age, 5), 0);
            case MIMIC_QUIET -> at.sway(Beats.wave(age, 36, 1.8) * Beats.settled(age, 7), Beats.wave(age, 62, 3) * Beats.settled(age, 7), 0, 0, 0);
            case MIMIC_GUARD, MIMIC_SOUL -> at.sway(Beats.wave(age, 30, 1.1) * Beats.settled(age, 4), 0, 0, 0, Beats.wave(age, 30, .3) * Beats.settled(age, 4));
            case MIMIC_BOTH_ARMS -> at.sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, 3), Beats.wave(age, 41, 2) * Beats.settled(age, 3), 0, 0, 0);
            case MIMIC_SURGE -> at.sway(-3 * heartbeat(age), 0, 0, 0, .3 * heartbeat(age));
            case MIMIC_BRUSH -> at.sway(0, Beats.wave(age, 9, 4) * Beats.settled(age, 4), 0, 0, 0);
            case MIMIC_BELL -> at.sway(0, 0, 26 * tolls(age), -1.3 * tolls(age), 0);
            case MIMIC_WORK -> at.sway(5 * hammers(age), 6 * hammers(age), 0, 0, 0);
            case MIMIC_EVERYONE -> at.sway(Beats.wave(age, 2.4F, 1.6 * Math.max(0, 1 - age / 18)), Beats.wave(age, 3.7F, 2.4 * Math.max(0, 1 - age / 18)), 0, 0, 0);
            case MIMIC_PLAIT -> at.sway(0, Beats.wave(age, 5, 5) * Beats.settled(age, 1), 0, 0, 0);
            case MIMIC_JINX -> at.sway(Beats.wave(age, 2.7F, .9) * Beats.settled(age, 4), 0, 0, 0, 0);
            // Shaking harder and harder, once it's all of them.
            case MIMIC_AWAKEN -> age < AWAKENED + LATE ? at.sway(Beats.wave(age, 1.8F, .2 + 1.7 * Beats.between(age, 34, AWAKENED)), 0, Beats.wave(age, 2.6F, 1.1 * Beats.between(age, 34, AWAKENED)), 0, 0) : at;
            default -> at;
        };
    }
}
