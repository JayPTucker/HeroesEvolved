package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import net.minecraft.util.Mth;

import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;

/**
 * How the bodies move while they try again and again ({@link TriesGeometry}): somebody who has done all of this before, and knows how
 * it ends. Nothing they do is quick but the cut that takes them away, and even that has no heart in it: they are thrown back onto a
 * knee and get up off it as one gets up for work; they sit; they scratch another mark in the ground; they tell each other what
 * doesn't work with the one hand that isn't holding the sword; they shout at the fire, and it isn't listening. They fall asleep on
 * the hilt with the point still in the ground; they beat it out of their own head; they reach up for a hand, and close theirs on nothing. And
 * the last of them, who looks at the sword, lets all their breath go, and says it. The arms are in {@code client/TriesPoses}, on the same beats.
 */
public final class TriesMotion {
    private TriesMotion() {}

    private static final BodyPose EASY = BodyPose.torso(3, -4, 0).hips(.3, 0).stand(1.5, -2.2, 1.6, 2).head(4, .2);

    // Thrown back into it.

    /** The knee is down; the head comes up; and they are on their feet. */
    public static final float DOWN = 4, SEES = 13, UP = 23;
    private static final BodyPose KNELT = BodyPose.torso(50, -16, 8).hips(-.5, 1.8).stand(2.2, -10.2, 2.4, 9.6).head(12, .3);
    private static final Beats COMES = Beats
            .from(BodyPose.torso(24, 16, -8).hips(0, 2.4).stand(1.8, -7.4, 1.8, 6).head(22, .5))
            .to(DOWN, KNELT, Ease.DRIVE)
            .hold(9)
            .to(SEES, BodyPose.torso(38, -8, 4).hips(-.2, 1.6).stand(2.2, -9.6, 2.4, 9).head(-34, .2), Ease.SMOOTH)
            .to(UP - 5, BodyPose.torso(26, 6, -4).hips(0, 1.6).stand(1.9, -5.4, 1.9, 4.6).head(-16, .3), Ease.DRIVE)
            .to(UP, BodyPose.torso(5, 2, 0).hips(.2, 0).stand(1.6, -2.6, 1.6, 2.2).head(-4, .2), Ease.SMOOTH);

    // And away again: back over the shoulder, and down through all of it.

    public static final float BACK = 4.6F, GO = 8;
    private static final BodyPose OVER = BodyPose.torso(-16, -26, 3).hips(0, -1.4).stand(1.9, -5, 1.9, 3).head(4, .3), THROUGH = BodyPose.torso(38, 30, -3).hips(0, 2.6).stand(1.9, -7, 1.9, 5.6).head(-8, .2);
    private static final Beats GOES = Beats.from(EASY).to(BACK, OVER, Ease.SMOOTH).to(GO - 1, THROUGH, Ease.SNAP);

    // Telling another of them how it went: back there; so; and so; it's no use.

    public static final float TOLD = 52, THERE = 7, HERE = 18, CHOPS = 24, AGAIN = 30, NO_USE = 40;
    private static final BodyPose LEANS_IN = BodyPose.torso(15, 12, -2).hips(.2, 1.4).stand(1.5, -4.4, 1.6, 3.6).head(-8, .2);
    private static final Beats TELLS = Beats
            .from(EASY)
            .to(THERE, BodyPose.torso(-3, -26, -4).hips(-.6, -.6).stand(1.6, -3, 1.6, 3).head(-2, .1), Ease.SMOOTH)
            .hold(THERE + 5)
            .to(HERE, LEANS_IN, Ease.SMOOTH)
            .to(CHOPS, BodyPose.torso(21, 16, -3).hips(.2, 1.8).stand(1.5, -4.4, 1.6, 3.6).head(-2, .2), Ease.SNAP)
            .to(CHOPS + 3, LEANS_IN, Ease.SMOOTH)
            .to(AGAIN, BodyPose.torso(22, 16, -3).hips(.2, 1.8).stand(1.5, -4.4, 1.6, 3.6).head(-2, .2), Ease.SNAP)
            .to(NO_USE, BodyPose.torso(-7, -4, 5).hips(.4, -.8).stand(1.6, -2.4, 1.6, 2.4).head(10, .5), Ease.SMOOTH)
            .hold(NO_USE + 6)
            .to(TOLD, EASY, Ease.SMOOTH);

    // Being told: the weight on one leg, and the head going down under it.

    public static final float HEARD = 64;
    private static final BodyPose ONE_LEG = BodyPose.torso(4, 8, -5).hips(1.5, 0).stand(.9, -.8, 2.2, 3).head(6, .2);
    private static final Beats HEARS = Beats
            .from(ONE_LEG)
            .to(22, BodyPose.torso(7, 4, -4).hips(1.3, -.2).stand(.9, -.8, 2.2, 3).head(20, .3), Ease.SMOOTH)
            .hold(30)
            .to(42, BodyPose.torso(-3, -2, 3).hips(-.8, -.2).stand(1.6, -1.4, 1.4, 2.4).head(-12, .2), Ease.SMOOTH)
            .hold(50)
            .to(HEARD, ONE_LEG, Ease.SMOOTH);

    /** Sat on the ground. */
    private static final BodyPose SAT = BodyPose.torso(26, -6, 3).head(22, .4);

    // Scratching another mark: down on both knees over it, and one stroke after another.

    public static final float STROKE = 9;
    private static final BodyPose OVER_IT = BodyPose.torso(58, 18, 9).hips(0, 1).stand(2.3, -8, 2.7, 8).head(2, .1);

    // At the fire: drawn in, and all of it thrown at it; and then the fists to the head.

    public static final float RAGED = 46, DRAWN = 8, FLUNG = 12, SPENT = 26;
    private static final Beats RAGES = Beats
            .from(BodyPose.torso(18, 0, 0).hips(0, 0).stand(2, -4, 2, 3).head(14, .3))
            .to(DRAWN, BodyPose.torso(26, -12, -3).hips(0, -1).stand(2.2, -4.4, 2.2, 3.4).head(20, .3), Ease.SMOOTH)
            .to(FLUNG, BodyPose.torso(-16, 8, 2).hips(0, 1.6).stand(2.4, -6, 2.4, 4.6).head(-22, .1), Ease.SNAP)
            .hold(SPENT - 7)
            .to(SPENT, BodyPose.torso(36, 4, 4).hips(0, -.6).stand(2.2, -4.6, 2.2, 3.4).head(18, .4), Ease.SMOOTH)
            .hold(RAGED - 8)
            .to(RAGED, BodyPose.torso(18, 0, 0).hips(0, 0).stand(2, -4, 2, 3).head(14, .3), Ease.SMOOTH);

    // At the marks (ages from TALLY): the weight over it, dragged across with the shoulder; sunk back on the hilt; what they say, to the
    // mark; the head going, a little and then all the way; and somebody's voice.

    public static final float IN = SCORES - TALLY, OVER_WITH = SCORED - TALLY, SAGS = TIRED - TALLY - 6, DROPS_OFF = NODS - TALLY, OUT_COLD = DROPS_OFF + 15, WAKES = ASKS - TALLY + 1;
    private static final BodyPose LEANT = BodyPose.torso(34, 0, 0).hips(0, 1.2).stand(2.4, -10, 2.6, 9.4).head(-3, .2);
    private static final Beats TALLIES = Beats
            .from(BodyPose.torso(38, -10, -2).hips(0, 1).stand(2.4, -10, 2.6, 9.4).head(26, .2))
            .to(IN, BodyPose.torso(46, -13, -3).hips(-.2, 1.6).stand(2.4, -10, 2.6, 9.4).head(20, .2), Ease.SMOOTH)
            .to(OVER_WITH, BodyPose.torso(48, 13, 4).hips(.4, 1.8).stand(2.4, -10, 2.6, 9.4).head(18, .2), Ease.SMOOTH)
            .hold(OVER_WITH + 4)
            .to(SAGS, LEANT, Ease.SMOOTH)
            .hold(DROPS_OFF - 2)
            .to(DROPS_OFF + 6, BodyPose.torso(40, 2, 3).hips(.2, 1.2).stand(2.4, -10, 2.6, 9.4).head(30, .3), Ease.SMOOTH)
            // (Nearly had it.)
            .to(DROPS_OFF + 8, BodyPose.torso(38, 1, 2).hips(.1, 1.2).stand(2.4, -10, 2.6, 9.4).head(20, .3), Ease.DRIVE)
            .to(OUT_COLD, BodyPose.torso(52, 5, 9).hips(.6, 1.2).stand(2.4, -10, 2.6, 9.4).head(46, .5), Ease.SMOOTH)
            .hold(WAKES)
            .to(WAKES + 3, BodyPose.torso(22, 10, -3).hips(-.2, .6).stand(2.4, -10, 2.6, 9.4).head(-10, .1), Ease.SNAP);

    // An idea (ages from IDEA): all of them after it, the first in a long time; more, and more; and then what they are told, and nothing left holding them up.

    public static final float HAS_IT = 7, MORE = 30, TOLD_NO = ANSWERS - IDEA + 14, SLUMPS = TOLD_NO + 13;
    private static final Beats HOPES = Beats
            .from(BodyPose.torso(17, -8, 3).hips(0, -.4).stand(1.7, -3, 1.7, 2.6).head(-4, .2))
            .to(HAS_IT, BodyPose.torso(15, 14, -3).hips(.2, 1.6).stand(1.6, -5, 1.6, 4).head(-8, .1), Ease.DRIVE)
            .hold(HAS_IT + 8)
            .to(MORE, BodyPose.torso(23, 17, -3).hips(.3, 2.2).stand(1.6, -5.4, 1.6, 4.4).head(-6, .1), Ease.SMOOTH)
            .hold(TOLD_NO)
            .to(SLUMPS, BodyPose.torso(22, -4, 7).hips(.6, -1).stand(1.6, -4, 1.6, 3).head(34, .5), Ease.SMOOTH);

    // At their own head (ages from THINK): up and down, bent under it; stood there; the heel of a hand; drawn back further, and both of them; shaking
    // with it, bent double; and slowly up out of that, to look for whoever was there a moment ago.

    public static final float STANDS = 44, HIT = HITS - THINK + 2, HIT_AGAIN = HITS_AGAIN - THINK + 2, ALONE_AGAIN = CLEARS - THINK;
    private static final Beats THINKS = Beats
            .from(BodyPose.torso(15, 0, 3).head(20, .3))
            .hold(STANDS - 6)
            .to(STANDS, BodyPose.torso(20, -4, 2).hips(0, 0).stand(1.8, -2.6, 1.8, 2.2).head(20, .3), Ease.SMOOTH)
            .to(HIT - 3, BodyPose.torso(5, -10, -3).hips(0, -.6).stand(1.9, -3, 1.9, 2.4).head(0, .2), Ease.SMOOTH)
            .to(HIT, BodyPose.torso(27, 5, 3).hips(0, .4).stand(1.9, -3.4, 1.9, 2.6).head(26, .3), Ease.SNAP)
            .to(HIT + 8, BodyPose.torso(20, 2, 2).hips(0, 0).stand(1.9, -3.2, 1.9, 2.6).head(18, .3), Ease.SMOOTH)
            .to(HIT_AGAIN - 4, BodyPose.torso(-9, -6, -4).hips(0, -1).stand(2.1, -4, 2.1, 3).head(-12, .2), Ease.SMOOTH)
            .to(HIT_AGAIN, BodyPose.torso(43, 4, 4).hips(0, -.6).stand(2.6, -6, 2.6, 4.6).head(34, .3), Ease.SNAP)
            .hold(ALONE_AGAIN + 4)
            .to(ALONE_AGAIN + 20, BodyPose.torso(16, -3, 2).hips(0, -.4).stand(2, -4, 2, 3).head(-2, .2), Ease.SMOOTH);

    // Done (ages from BREAKS): swaying; the knee; the fist, and everything on it; there is somebody; up, to them; it closes on nothing, and there was
    // all of them behind it; and it is held there, and looked at.

    public static final float GIVES = 5, KNEE = 11, FIST = 15, HEARS_IT = OFFERS - BREAKS + 8, REACHES = NOTHING_THERE - BREAKS - 8, SHUTS = NOTHING_THERE - BREAKS + 2, LOOKS_AT_IT = SHUTS + 12;
    private static final Beats BREAKS_DOWN = Beats
            .from(BodyPose.torso(16, -3, 2).hips(0, -.4).stand(2, -4, 2, 3).head(10, .2))
            .to(GIVES, BodyPose.torso(2, 6, -9).hips(-1.2, -1.4).stand(1.8, -4, 1.8, 4).head(-6, .4), Ease.SMOOTH)
            .to(KNEE, BodyPose.torso(20, -4, 2).hips(0, .4).stand(2.2, -10.2, 2.4, 9.6).head(12, .4), Ease.DRIVE)
            .to(FIST, BodyPose.torso(66, -20, 11).hips(-.6, 2.2).stand(2.2, -10.2, 2.4, 9.6).head(26, .4), Ease.DRIVE)
            .to(FIST + 9, BodyPose.torso(56, -16, 8).hips(-.5, 1.8).stand(2.2, -10.2, 2.4, 9.6).head(16, .25), Ease.SMOOTH)
            .hold(HEARS_IT)
            .to(HEARS_IT + 9, BodyPose.torso(44, -12, 5).hips(-.3, 1.6).stand(2.2, -10.2, 2.4, 9.6).head(-34, .2), Ease.SMOOTH)
            .to(REACHES, BodyPose.torso(26, -22, 3).hips(-.2, 1.8).stand(2.2, -10.2, 2.4, 9.6).head(-26, .1), Ease.SMOOTH)
            .hold(SHUTS - 2)
            .to(SHUTS + 2, BodyPose.torso(37, -27, 5).hips(-.2, 2.6).stand(2.2, -10.2, 2.4, 9.6).head(-18, .1), Ease.DRIVE)
            .hold(SHUTS + 7)
            .to(LOOKS_AT_IT + 6, BodyPose.torso(50, -18, 8).hips(-.4, 1.8).stand(2.2, -10.2, 2.4, 9.6).head(14, .2), Ease.SMOOTH);

    /** Bent down to somebody on the ground, the hand that isn't holding the sword held out to them. */
    private static final BodyPose OFFERED = BodyPose.torso(27, -22, 2).hips(0, .6).stand(1.5, -3.6, 1.6, 3.8).head(8, .1);

    // The last of them (ages from ALL). What they see over the sword; the sword; all their breath, in and out; what they say, to it; up,
    // at the fire; and that they have to.

    private static final float FROM = -ALL;
    public static final float RAISES = LOOKS + FROM - 3, SEEN = LOOKS + FROM + 9, FILLS = SIGHS + FROM - 6, OUT = SIGHS + FROM, SUNK = SIGHS + FROM + 15,
            SINKS = TURNS + FROM - 13, FACES = TURNS + FROM + 3, SWORE = SWEARS + FROM, SET = SWEARS + FROM + 21, LIFTS = UndoneGeometry.LEAVES + FROM - 15, HIGH = UndoneGeometry.LEAVES + FROM - 7, CUTS_BACK = UndoneGeometry.LEAVES + FROM - 1;
    private static final BodyPose REGARDS = BodyPose.torso(5, 20, 2).hips(.4, .2).stand(1.6, -2.8, 1.7, 2.6).head(13, .12), SIGHED = BodyPose.torso(17, 17, 4).hips(.5, -.4).stand(1.7, -3.2, 1.8, 3).head(25, .15);
    private static final Beats LAST = Beats
            .from(BodyPose.torso(2, -6, 0).hips(.3, 0).stand(1.6, -2.4, 1.6, 2.2).head(-9, .2))
            .hold(ALONE + FROM)
            .to(ALONE + FROM + 9, BodyPose.torso(7, -6, 1).hips(.4, -.2).stand(1.6, -2.4, 1.6, 2.2).head(14, .2), Ease.SMOOTH)
            .to(SEEN, REGARDS, Ease.SMOOTH)
            .hold(FILLS)
            .to(OUT, BodyPose.torso(-4, 19, 1).hips(.3, .2).stand(1.6, -2.6, 1.7, 2.4).head(4, .12), Ease.SMOOTH)
            .to(SUNK, SIGHED, Ease.SMOOTH)
            .hold(SINKS)
            // The sword goes down, and the eyes stay where it was; then up, at what there is to do about it.
            .to(SINKS + 11, BodyPose.torso(12, 4, 2).hips(.4, -.2).stand(1.7, -3, 1.8, 2.8).head(18, .2), Ease.SMOOTH)
            .to(FACES + 3, BodyPose.torso(1, -4, 0).hips(.2, 0).stand(1.6, -2.6, 1.7, 2.4).head(-12, .2), Ease.SMOOTH)
            .hold(SWORE - 1)
            .to(SWORE + 3, BodyPose.torso(12, 3, -5).hips(-.3, -.2).stand(1.7, -3, 1.8, 2.8).head(24, .4), Ease.DRIVE)
            .hold(SWORE + 12)
            .to(SET, BodyPose.torso(0, 0, 0).hips(0, 0).stand(1.7, -2.8, 1.7, 2.6).head(-7, .2), Ease.SMOOTH)
            .hold(LIFTS)
            .to(HIGH, OVER, Ease.SMOOTH)
            .to(CUTS_BACK, THROUGH, Ease.SNAP);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case END_COMES -> COMES.at(age).sway(Beats.wave(age, 9, 1.6 * Beats.between(age, DOWN, DOWN + 3) * (1 - Beats.between(age, UP - 5, UP))), 0, 0, 0, 0);
            case END_GOES -> GOES.at(age);
            case END_TELLS -> TELLS.at(Mth.positiveModulo(age, TOLD)).sway(Beats.wave(age, 21, 1), Beats.wave(age, 33, 1.4), 0, 0, 0);
            case END_HEARS -> HEARS.at(Mth.positiveModulo(age, HEARD)).sway(Beats.wave(age, 27, 1.5), Beats.wave(age, 43, 1.2), 0, 0, 0);
            case END_SITS -> SAT.sway(Beats.wave(age, 34, 2.4), Beats.wave(age, 71, 2), 0, 0, 0);
            case END_MARKS -> OVER_IT.sway(Beats.wave(age, STROKE, 2.4), Beats.wave(age, STROKE, 4), 0, 0, 0);
            case END_RAGES -> {
                float at = Mth.positiveModulo(age, RAGED), out = Beats.between(at, FLUNG - 1, FLUNG) * (1 - Beats.between(at, SPENT - 7, SPENT - 3));
                yield RAGES.at(at).sway(Beats.wave(age, 2.3F, 1.2 * out), Beats.wave(age, 3.1F, 1 * out), 0, 0, 0);
            }
            case END_TALLY -> {
                // (Asleep, every breath goes all through them; awake, it is short.)
                float slept = Beats.between(age, DROPS_OFF, OUT_COLD) * (1 - Beats.between(age, WAKES - 1, WAKES)), drags = Beats.between(age, IN, IN + 2) * (1 - Beats.between(age, OVER_WITH - 1, OVER_WITH + 1));
                float at = age - COUNTS + TALLY - 14, no = Beats.jolt(at, 0, 16);
                yield TALLIES.at(age).sway(Beats.wave(age, slept > 0 ? 30 : 17, 1.4 + .8 * slept) + Beats.wave(age, 2.6F, .7 * drags), Beats.wave(age, 3.4F, .8 * drags) + 4 * no * Math.sin(at * .5), 0, 0, 0);
            }
            case END_HOPES -> {
                float keen = Beats.between(age, HAS_IT, HAS_IT + 4) * (1 - Beats.between(age, TOLD_NO, TOLD_NO + 6));
                yield HOPES.at(age).sway(Beats.wave(age, 5.3F, 1.1 * keen) + Beats.wave(age, 24, 1), Beats.wave(age, 7.1F, 1.6 * keen), 0, 0, 0);
            }
            case END_THINKS -> {
                // Muttering, as they go; the shaking after each blow; and then only breath.
                float mutters = 1 - Beats.between(age, HIT - 6, HIT - 3), shakes = Beats.between(age, HIT_AGAIN, HIT_AGAIN + 1) * (1 - Beats.between(age, ALONE_AGAIN, ALONE_AGAIN + 9)) + .4F * Beats.jolt(age, HIT, 10), breath = Beats.between(age, ALONE_AGAIN, ALONE_AGAIN + 8);
                yield THINKS.at(age).sway(Beats.wave(age, 2.3F, 1.8 * shakes) + Beats.wave(age, 15, 3 * breath), Beats.wave(age, 9, 3.4 * mutters) + Beats.wave(age, 3.1F, 1.8 * shakes), Beats.wave(age, 22, 2 * mutters), 0, 0);
            }
            case END_BREAKS -> {
                float hard = Beats.between(age, FIST, FIST + 6) * (1 - .6F * Beats.between(age, HEARS_IT, HEARS_IT + 8)), b = SpentMotion.breath(age - FIST) * hard;
                yield BREAKS_DOWN.at(age).sway(-8 * b, 1.6 * b + Beats.wave(age, 3.7F, .7 * Beats.between(age, REACHES - 8, REACHES) * (1 - Beats.between(age, SHUTS + 8, SHUTS + 14))), 0, 0, 0);
            }
            case END_OFFERS -> OFFERED.sway(Beats.wave(age, 31, 1.2), Beats.wave(age, 47, 1), 0, 0, 0);
            case END_LAST -> {
                float calm = 1 - Beats.between(age, LIFTS, LIFTS + 3), quiet = 1 - Beats.between(age, FILLS - 4, FILLS) * (1 - Beats.between(age, SUNK, SUNK + 14));
                // "Only one..": the head goes from side to side over it, once and back, and hardly at all.
                float no = Beats.jolt(age, ONLY + FROM + 5, 30);
                yield LAST.at(age).sway(Beats.wave(age, 36, 1.7 * calm * quiet), Beats.wave(age, 61, 1.3 * calm) + 6 * no * Math.sin((age - ONLY - FROM - 5) * .4), 0, 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }

    /** How far the whole body is dropped, in blocks ({@code render/FightingStylePoseRenderer}): sat on the ground, by the length of their legs. */
    public static float drop(ArmPose pose) { return pose == ArmPose.END_SITS ? .6F : 0; }
}
