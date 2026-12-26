package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a waterbender moves: the weight goes from one foot to the other and never quite stops, and the arm is always the last thing to
 * arrive. Four families, and every gesture is one of them. <b>The send</b> goes from the back foot through the hips and off the ends of
 * the fingers (whip, lash, backhand, send, heave). <b>The call</b> reaches out low with both hands, closes, and draws in to the hip as
 * the body sinks and leans away from what is coming (gather, daggers). <b>The lift</b> is knees first, palms up from the floor as if
 * there were a table on them, on the toes at the end (lift, raise, tide). <b>The catch</b> gives with it: half a turn, one step back.
 * The rest are carried by it. Arms are in {@code client/HydroPoses} on the beats below; the whole-body spin, flip and the surfer's
 * side-on turn are {@code FightingStylePoseRenderer}'s.
 */
public final class HydroMotion {
    /** The whip: wound low behind the hip by here, off the fingers by {@code CRACKED}, trailing after until {@code FOLLOWED}. */
    public static final float WOUND = 1.4F, CRACKED = 3.4F, FOLLOWED = 6.5F, SETTLED = 11;
    /** A flick is out by here, and lets go between these. */
    public static final float FLICKED = 1.5F, RETURNING = 4, RETURNED = 9;
    /** Sent: coiled over the back foot by here, gone by {@code SENT}, the hands still going until {@code TRAILED}. */
    public static final float COILED = 2.5F, SENT = 5, TRAILED = 9, SEND_DONE = 16;
    /** Called: the hands reach out low by here, are shut by {@code SHUT}, and are home at the hip by {@code DRAWN}. */
    public static final float REACHED = 4, SHUT = 7, DRAWN = 13, GATHER_DONE = 21;
    /** Daggers: the same, quick: out by here, home as it goes through them. */
    public static final float OUT = 1.2F, HAULED = HydroGeometry.DAGGER_FLIGHT, DAGGERS_DONE = 13;
    /** Lifted: sunk by here, up on the toes by {@code UP}. */
    public static final float SUNK = 2.2F, UP = 7, LIFT_DONE = 16;
    /** Laid: the hands up by here, flat by {@code FLAT}. */
    public static final float OVER = 2, FLAT = 5.5F, LAY_RISING = 10, LAID = 15;
    /** Caught: turned with it by here, wound round by {@code ROUND}. */
    public static final float TURNED = 3, ROUND = 9, CATCH_DONE = 14;
    /** Everything thrown open by here. Held shapes are set by {@code SET}. */
    public static final float FLUNG = 1.5F, BURST_SETTLING = 7, BURST_SETTLED = 13, SET = 5;
    /** Healing: cupped by here, given between these. */
    public static final float CUPPED = 4, GIVING = 6, GIVEN = 11, HEAL_DONE = 18;
    /** High Tide: all of the ground coming up with the hands, there by here (held). Low Tide: slumped by here (held). */
    public static final float RISEN = 22, SLUMPED = 8;
    /** The awakening: calling the water up, shaking harder, until here (its charge, in ticks), then it bursts out. */
    public static final int AWAKENED = 30;

    /** At rest between moves: soft at the knees, a little side-on. */
    private static final BodyPose READY = BodyPose.torso(5, -8, 0).head(-1, .3).stand(1, -2, 1, 2);
    /** The end of a send: long, the back heel up behind it, the chest after the hand. */
    private static final BodyPose LONG = BodyPose.torso(15, 24, 5).hips(0, 1.2).head(-6, .4).stand(1.5, -5, 1, 4.5).aim(1, 0);
    /** Sunk over the back foot with the hands at the hip. */
    private static final BodyPose HOME = BodyPose.torso(8, -26, -5).hips(.4, -1.2).head(-2, .7).stand(2, -3.5, 1.5, 4.5);

    // The send.
    private static final Beats WHIP = Beats.from(READY)
            .to(WOUND, BodyPose.torso(4, -30, -6).hips(.4, -1).head(-2, .8).stand(1.5, -3.5, 1, 3.5), Ease.SMOOTH)
            .to(CRACKED, LONG, Ease.SNAP)
            .to(FOLLOWED, BodyPose.torso(19, 36, 8).hips(0, 1.4).head(-4, .6).stand(1.5, -5, 1, 4.5), Ease.SMOOTH)
            .to(SETTLED, READY, Ease.SMOOTH);
    /** The lead hand, past them: the weight rolls onto the front foot and the shoulder opens after it. */
    private static final Beats LASH = Beats.from(BodyPose.torso(4, 12, 3).head(-2, .4).stand(1.5, -3, 1, 3))
            .to(FLICKED, BodyPose.torso(12, -30, -8).hips(-.3, .9).head(-4, .6).stand(1.5, -4, 1, 4).aim(0, 1), Ease.SNAP)
            .to(RETURNING, BodyPose.torso(14, -38, -9).hips(-.3, 1).head(-3, .7).stand(1.5, -4, 1, 4), Ease.SMOOTH)
            .to(RETURNED, READY, Ease.SMOOTH);
    /** The other hand curls it round behind them: the waist winds the other way, and the head stays on them. */
    private static final Beats BACKHAND = Beats.from(BodyPose.torso(8, -34, -8).head(-3, .7).stand(1.5, -4, 1, 4))
            .to(FLICKED + .5F, BodyPose.torso(10, 32, 9).hips(.4, .5).head(-4, .6).stand(2, -3.5, 1.5, 3.5).aim(1, 0), Ease.SNAP)
            .to(RETURNING + 1, BodyPose.torso(8, 44, 10).hips(.5, .2).head(-3, .8).stand(2, -3.5, 1.5, 3.5), Ease.SMOOTH)
            .to(RETURNED + .5F, READY, Ease.SMOOTH);
    private static final Beats SEND = Beats.from(READY)
            .to(COILED, HOME, Ease.SMOOTH)
            .to(SENT, LONG, Ease.SNAP)
            .to(TRAILED, BodyPose.torso(10, 30, 4).hips(0, 1.3).head(-8, .5).stand(1.5, -5, 1, 4.5), Ease.SMOOTH)
            .to(SEND_DONE, READY, Ease.SMOOTH);
    /** Put into the back of a wave: both hands and everything behind them. */
    private static final Beats HEAVE = Beats.from(BodyPose.torso(-6, 0, 0).hips(0, -.9).head(-6, 0).lift(.5))
            .to(1.5F, BodyPose.torso(-10, -10, 0).hips(0, -1.3).head(-4, .3).stand(1.5, -4, 1.5, 3), Ease.SMOOTH)
            .to(4, BodyPose.torso(26, 6, 0).hips(0, 1.6).head(-18, .2).stand(1.5, -6, 1.5, 5).aim(1, 1), Ease.DRIVE)
            .hold(8)
            .to(14, READY, Ease.SMOOTH);
    /** The palms kept on it while it pushes back. */
    private static final Beats PUSH = Beats.from(READY)
            .to(SET, BodyPose.torso(20, 0, 0).hips(0, 1).head(-12, 0).stand(1.5, -5.5, 1.5, 4).aim(1, 1), Ease.DRIVE);

    // The call.
    private static final Beats GATHER = Beats.from(READY)
            .to(REACHED, BodyPose.torso(26, 0, 0).hips(0, .6).head(-18, 0).stand(2, -3, 2, 4).aim(.5, .5), Ease.SMOOTH)
            .hold(SHUT)
            .to(DRAWN, BodyPose.torso(-6, -32, -7).hips(.6, -1.6).head(-2, .8).stand(2.5, -3.5, 2, 5), Ease.DRIVE)
            .hold(DRAWN + 3)
            .to(GATHER_DONE, READY, Ease.SMOOTH);
    private static final Beats DAGGERS = Beats.from(BodyPose.torso(8, 36, 8).head(-3, .7).stand(2, -3.5, 1.5, 3.5))
            .to(OUT, BodyPose.torso(18, 6, 0).hips(0, .8).head(-10, .3).stand(2, -4, 1.5, 4).aim(1, 1), Ease.SNAP)
            .to(HAULED, BodyPose.torso(-4, -34, -8).hips(.6, -1.5).head(-2, .8).stand(2.5, -3.5, 2, 4.5), Ease.DRIVE)
            .hold(HAULED + 3)
            .to(DAGGERS_DONE, READY, Ease.SMOOTH);

    // The lift.
    private static final Beats LIFT = Beats.from(READY)
            .to(SUNK, BodyPose.torso(30, 0, 0).hips(0, -.5).head(-10, 0).lift(-1).stand(3, -2.5, 3, 2.5), Ease.SMOOTH)
            .to(UP, BodyPose.torso(-10, 0, 0).hips(0, .2).head(-10, 0).lift(.9), Ease.DRIVE)
            .hold(UP + 3)
            .to(LIFT_DONE, READY, Ease.SMOOTH);
    /** One hand draws it up and the other keeps the ground down. */
    private static final Beats RAISE = Beats.from(READY)
            .to(SUNK, BodyPose.torso(24, 18, 4).hips(0, -.3).head(-6, .3).stand(2.5, -2.5, 2, 3), Ease.SMOOTH)
            .to(UP + 1, BodyPose.torso(-8, -16, -9).hips(.3, .2).head(-14, .4).lift(.6), Ease.DRIVE)
            .hold(UP + 6)
            .to(LIFT_DONE + 3, READY, Ease.SMOOTH);
    /** All of the ground, so slowly that it is a held breath; up on the toes with it. */
    private static final Beats TIDE = Beats.from(READY)
            .to(5, BodyPose.torso(42, 0, 0).hips(0, -.8).head(-14, 0).lift(-2).stand(3.5, -2, 3.5, 2), Ease.SMOOTH)
            .to(RISEN, BodyPose.torso(-16, 0, 0).hips(0, .5).head(-18, 0).lift(1), Ease.DRIVE);
    private static final Beats AWAKEN = Beats.from(BodyPose.torso(10, 0, 0).head(8, 0))
            .to(AWAKENED * .5F, BodyPose.torso(-6, 0, 0).head(-10, 0), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-16, 0, 0).hips(0, .3).head(-16, 0), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-6, 0, 0).head(-8, 0), Ease.SMOOTH);

    // The catch, and what is put down.
    private static final Beats CATCH = Beats.from(BodyPose.torso(10, 14, 0).hips(0, .5).head(-4, .3).stand(1, -2, 1.5, 3))
            .to(TURNED, BodyPose.torso(-8, -52, -8).hips(.8, -1.6).head(0, 1).stand(2, -5, 1.5, 3), Ease.SNAP)
            .to(ROUND, BodyPose.torso(6, 22, 5).hips(-.3, -.4).head(-2, .5).stand(1.5, -3, 1.5, 2.5), Ease.SMOOTH)
            .to(CATCH_DONE, READY, Ease.SMOOTH);
    private static final Beats LAY = Beats.from(READY)
            .to(OVER, BodyPose.torso(-6, 0, 0).hips(0, -.3).head(4, 0).lift(.5), Ease.SMOOTH)
            .to(FLAT, BodyPose.torso(34, 0, 0).hips(0, -.4).head(-6, 0).lift(-1.5).stand(3, -2.5, 3, 3), Ease.DRIVE)
            .hold(LAY_RISING)
            .to(LAID, READY, Ease.SMOOTH);
    private static final Beats HEAL = Beats.from(READY)
            .to(CUPPED, BodyPose.torso(14, -10, 0).hips(0, -.3).head(16, .3).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .hold(GIVING)
            .to(GIVEN, BodyPose.torso(18, 8, 0).hips(0, .8).head(-4, .4).stand(1.5, -3.5, 1.5, 3.5).aim(1, 1), Ease.SMOOTH)
            .hold(GIVEN + 2)
            .to(HEAL_DONE, READY, Ease.SMOOTH);

    // Everything open, and what turns and turns.
    private static final Beats BURST = Beats.from(BodyPose.torso(22, 0, 0).hips(0, -.4).head(8, 0).stand(2, -2, 2, 2))
            .to(FLUNG, BodyPose.torso(-16, 0, 0).hips(0, .5).head(-14, 0).stand(3, -4, 3, 4), Ease.SNAP)
            .hold(BURST_SETTLING)
            .to(BURST_SETTLED, READY, Ease.SMOOTH);
    private static final Beats STIR = Beats.from(READY)
            .to(SET, BodyPose.torso(14, 0, 0).hips(0, .2).head(-6, 0).stand(3, -2.5, 3, 3), Ease.SMOOTH);
    private static final Beats WORN = Beats.from(READY)
            .to(SET, BodyPose.torso(10, 0, 0).hips(0, -.2).head(-8, 0).stand(3, -2, 3, 2.5), Ease.SMOOTH);
    private static final Beats WHEEL = Beats.from(READY)
            .to(2, BodyPose.torso(26, 22, 8).hips(0, -.4).head(-14, .4).stand(3.5, -3, 3, 3), Ease.SNAP)
            .hold(8)
            .to(14, READY, Ease.SMOOTH);

    // Carried by it.
    private static final Beats SURF = Beats.from(READY)
            .to(SET, BodyPose.torso(16, 0, 0).hips(0, -.6).head(-10, .1), Ease.SMOOTH);
    private static final Beats LEAP = Beats.from(BodyPose.torso(24, 0, 0).head(-10, 0))
            .to(2.5F, BodyPose.torso(-18, 0, 0).head(-14, 0), Ease.SNAP)
            .to(8, BodyPose.torso(20, 10, 0).head(6, .2), Ease.SMOOTH)
            .to(16, BodyPose.torso(10, 0, 0).head(2, 0), Ease.SMOOTH);
    private static final Beats FLOW = Beats.from(READY)
            .to(1.5F, BodyPose.torso(14, -14, -6).hips(-.4, 0).head(-8, .5), Ease.SNAP)
            .hold(5)
            .to(10, READY, Ease.SMOOTH);
    private static final Beats VAULT = Beats.from(READY)
            .to(2.5F, BodyPose.torso(-12, 0, 0).head(-12, 0), Ease.SNAP)
            .to(6, BodyPose.torso(26, 0, 0).head(12, 0), Ease.SMOOTH)
            .to(14, READY, Ease.SMOOTH);
    /** Taken round the middle: folded over it, everything else left behind. */
    private static final Beats OFF = Beats.from(BodyPose.torso(-10, 0, 0).head(-6, 0))
            .to(2.5F, BodyPose.torso(40, 8, 10).head(-22, .2), Ease.SNAP)
            .hold(11)
            .to(18, BodyPose.torso(12, 0, 0).head(0, 0), Ease.SMOOTH);
    /** Behind something faster than they are: leaning back off a straight arm. */
    private static final Beats TOWED = Beats.from(BodyPose.torso(14, 20, 0).head(-6, .3))
            .to(2, BodyPose.torso(-24, 34, 6).hips(0, -1.4).head(10, .7).aim(1, 0), Ease.SNAP)
            .hold(13)
            .to(20, BodyPose.torso(6, 0, 0).head(0, 0), Ease.SMOOTH);
    /** Carried by eight of them, and not a bit surprised. */
    private static final Beats LEGS = Beats.from(READY)
            .to(SET, BodyPose.torso(12, 0, 0).hips(0, .2).head(-8, 0), Ease.SMOOTH);
    private static final Beats SLUMP = Beats.from(READY)
            .to(SLUMPED, BodyPose.torso(36, 0, 4).hips(0, -.8).head(24, 0).lift(-1).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH);

    private HydroMotion() {}

    /** The slow turn round the middle that every held move keeps: the weight from one foot to the other. */
    private static BodyPose circling(BodyPose shape, float age, float period, double size, float from) {
        double on = Beats.settled(age, from);
        return shape.sway(Beats.wave(age + period / 4, period, size * .4) * on, Beats.wave(age, period, size) * on, Beats.wave(age, period, size * .3) * on,
                Beats.wave(age, period, size * .08) * on, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case WATER_WHIP -> WHIP.at(age);
            case WATER_LASH -> LASH.at(age);
            case WATER_BACKHAND -> BACKHAND.at(age);
            case WATER_DAGGERS -> DAGGERS.at(age);
            case WATER_SEND -> SEND.at(age);
            case WATER_HEAVE -> HEAVE.at(age);
            case WATER_PUSH -> PUSH.at(age).sway(Beats.wave(age, 2.7F, .6) * Beats.settled(age, SET - 1), 0, 0, 0, 0);
            case WATER_GATHER -> GATHER.at(age);
            case WATER_LIFT -> LIFT.at(age);
            case WATER_RAISE -> RAISE.at(age);
            case WATER_TIDE -> TIDE.at(age).sway(0, Beats.wave(age, 40, 4) * Beats.settled(age, RISEN), 0, 0, 0);
            case WATER_CATCH -> CATCH.at(age);
            case WATER_LAY -> LAY.at(age);
            case WATER_HEAL -> HEAL.at(age);
            case WATER_BURST -> BURST.at(age);
            case WATER_CALL -> circling(STIR.at(age), age, 20, 14, SET - 2);
            case WATER_OCTOPUS -> circling(WORN.at(age), age, 39, 10, SET);
            case WATER_WHEEL -> WHEEL.at(age);
            case WATER_SURF -> SURF.at(age).sway(0, 0, Beats.wave(age, 30, 4) * Beats.settled(age, SET), 0, 0);
            case WATER_FLOW -> FLOW.at(age);
            case WATER_LEAP -> LEAP.at(age);
            case WATER_VAULT -> VAULT.at(age);
            case WATER_FLUNG -> OFF.at(age);
            case WATER_TOWED -> TOWED.at(age);
            case WATER_LEGS -> LEGS.at(age).sway(Beats.wave(age, 9, 1.5), Beats.wave(age, 18, 4), Beats.wave(age, 9, 2), 0, 0);
            case WATER_LOW -> SLUMP.at(age).sway(Beats.wave(age, 22, 3) * Beats.settled(age, SLUMPED), 0, 0, 0, 0);
            case WATER_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                double grow = .4 + 1.6 * Beats.between(age, 0, AWAKENED);
                yield circling(AWAKEN.at(age), age, 14, 5 * grow, 0).sway(Beats.wave(age, 2.3F, .5 * grow), 0, 0, 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
