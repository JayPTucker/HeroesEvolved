package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a waterbender moves: in circles that never quite stop, from the waist. The waist winds before the arm and
 * follows through after it, the body folds into a blow and rises out of it, and a held move keeps turning slowly round
 * its middle instead of standing still (Cryokinesis stops dead; water curves). The legs are
 * {@code PowerArmPoses.waterbend}'s, so these set no stance. Four families: the whip (whip, snare, lash, backhand,
 * daggers), the wave (heave, raise, push, call, burst, the awakening), the current (octopus, wheel, surf, flow, vault,
 * leap) and healing. The arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below.
 * Shapes come from the animation skill's references/shapes.md.
 */
public final class HydroMotion {
    /** Whip: wound up by here, cracked down between this and {@code CRACKED}, followed through by {@code FOLLOWED}. */
    public static final float WOUND = 2, CRACKED = 3.6F, FOLLOWED = 7;
    /** Whip and daggers come back to ready between these. */
    public static final float SETTLING = 7, SETTLED = 10;
    /** Snare: thrown out by here, hauled back between these. */
    public static final float THROWN = 1.5F, HAULING = 4, HAULED = 8;
    /** Heave: scooped low by here, heaved up by {@code HEAVED}. */
    public static final float SCOOPED = 2.5F, HEAVED = 5.5F;
    /** Lash and backhand: the flick is out by here, back between these. */
    public static final float FLICKED = 1.3F, RETURNING = 4, RETURNED = 8;
    /** Daggers: drawn back by here, thrown by {@code THROWN_OUT}. */
    public static final float DRAWN = 2, THROWN_OUT = 3.5F;
    /** Burst: flung out by here, settled between these. */
    public static final float FLUNG = 1.5F, BURST_SETTLING = 7, BURST_SETTLED = 12;
    /** Held moves (octopus, surf, call, push) are set by here. */
    public static final float SET = 4;
    /** Raise: lifting until here, then lowered between these. */
    public static final float RAISED = 6, LOWERING = 12, LOWERED = 18;
    /** Heal: cupped by here, pressed out between these, lowered between these. */
    public static final float CUPPED = 3, PRESSING = 6, PRESSED = 10, HEAL_SETTLING = 15, HEAL_SETTLED = 20;
    /** The awakening: calling the water up, shaking harder, until here (its charge, in ticks), then it bursts out. */
    public static final int AWAKENED = 30;

    /** Where the fighting moves come back to: a little side-on, soft at the waist. */
    private static final BodyPose READY = BodyPose.torso(4, -8, 0).head(0, .2);

    // The whip: the waist winds before the arm and follows through after it.

    private static final Beats WHIP = Beats
            .from(READY)
            .to(WOUND, BodyPose.torso(-6, -22, -4).head(-4, .3), Ease.SMOOTH)
            .to(CRACKED, BodyPose.torso(14, 22, 5).hips(0, .5).head(-2, .3).aim(1, 0), Ease.SNAP)
            .to(FOLLOWED, BodyPose.torso(18, 32, 6).hips(0, .6).head(0, .4), Ease.SMOOTH)
            .to(SETTLED, READY, Ease.SMOOTH);

    /** Flung out after the hand, then hauled back hand over fist, leaning back against the pull. */
    private static final Beats SNARE = Beats
            .from(READY)
            .to(THROWN, BodyPose.torso(10, 18, 4).hips(0, .5).head(-2, .3).aim(1, 0), Ease.SNAP)
            .hold(HAULING)
            .to(HAULED, BodyPose.torso(-10, -14, -2).hips(0, -.4).head(-6, .3), Ease.SMOOTH)
            .to(13, READY, Ease.SMOOTH);

    /** The lead hand flicks up and out: the waist turns behind it the other way and comes back. */
    private static final Beats LASH = Beats
            .from(READY)
            .to(FLICKED, BodyPose.torso(8, -24, -5).head(-2, .3), Ease.SNAP)
            .hold(RETURNING)
            .to(RETURNED, READY, Ease.SMOOTH);

    /** The rear hand sweeps out from across the chest: the waist unwinds through it. */
    private static final Beats BACKHAND = Beats
            .from(BodyPose.torso(4, -18, -3).head(0, .3))
            .to(FLICKED, BodyPose.torso(10, 26, 5).hips(0, .4).head(-2, .3).aim(1, 0), Ease.SNAP)
            .hold(RETURNING + .5F)
            .to(RETURNED + .5F, READY, Ease.SMOOTH);

    /** Both hands drawn back to the shoulders, the chest opening; then thrown together, folding in behind them. */
    private static final Beats DAGGERS = Beats
            .from(READY)
            .to(DRAWN, BodyPose.torso(-8, -6, 0).hips(0, -.3).head(-4, .2), Ease.SMOOTH)
            .to(THROWN_OUT, BodyPose.torso(14, 6, 0).hips(0, .6).head(-4, .2).aim(1, 1), Ease.SNAP)
            .hold(SETTLING)
            .to(12, READY, Ease.SMOOTH);

    // The wave: down with it, then up with it.

    /** Scooped low and back, folding over it; then heaved up and forward, rising and arching behind the wave. */
    private static final Beats HEAVE = Beats
            .from(READY)
            .to(SCOOPED, BodyPose.torso(22, 0, 0).hips(0, -.3).head(8, 0), Ease.SMOOTH)
            .to(HEAVED, BodyPose.torso(-10, 0, 0).hips(0, .5).head(-12, 0), Ease.SNAP)
            .hold(9)
            .to(14, READY, Ease.SMOOTH);

    /** Palms turned up and lifted: rising out of a fold with the water, the chin up. */
    private static final Beats RAISE = Beats
            .from(BodyPose.torso(16, 0, 0).head(8, 0))
            .to(RAISED, BodyPose.torso(-6, 0, 0).head(-12, 0), Ease.SMOOTH)
            .hold(LOWERING)
            .to(LOWERED, READY, Ease.SMOOTH);

    /** Both palms pushed out together and held against the pressure: leaning in behind them. */
    private static final Beats PUSH = Beats
            .from(READY)
            .to(SET - 1, BodyPose.torso(12, 0, 0).hips(0, .6).head(-4, .1).aim(1, 1), Ease.SMOOTH);

    /** Both arms raised high and circling: the back arched, the chin up, calling. */
    private static final Beats CALL = Beats
            .from(READY)
            .to(SET + 1, BodyPose.torso(-10, 0, 0).head(-14, 0), Ease.SMOOTH);

    /** Every arm thrown out at once: the chest thrown open, then back to ready. */
    private static final Beats BURST = Beats
            .from(BodyPose.torso(8, 0, 0).head(4, 0))
            .to(FLUNG, BodyPose.torso(-14, 0, 0).head(-12, 0), Ease.SNAP)
            .hold(BURST_SETTLING)
            .to(BURST_SETTLED, READY, Ease.SMOOTH);

    /**
     * The first time: arms rising and circling, calling the water up, the body swaying round its middle harder and
     * harder until the charge is full; then it bursts out round them, the chest thrown open, and held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(8, 0))
            .to(AWAKENED * .5F, BodyPose.torso(-6, 0, 0).head(-10, 0), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-16, 0, 0).hips(0, .3).head(-16, 0), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-6, 0, 0).head(-8, 0), Ease.SMOOTH);

    // The current: moving with the water. The spins, flips and the surfer's side-on turn are the renderer's.

    /** Arms out at the sides turning circles: upright, soft. */
    private static final Beats OCTOPUS = Beats
            .from(READY)
            .to(SET, BodyPose.torso(4, 0, 0).head(-2, 0), Ease.SMOOTH);

    /** Low as the body turns round: folded over the ring of water. */
    private static final Beats WHEEL = Beats
            .from(READY)
            .to(2, BodyPose.torso(16, 0, 0).head(-6, 0), Ease.SMOOTH)
            .hold(10)
            .to(14, READY, Ease.SMOOTH);

    /** The surfer's crouch on the wave, the head up on where it goes. */
    private static final Beats SURF = Beats
            .from(READY)
            .to(SET, BodyPose.torso(14, 0, 0).head(-10, .1), Ease.SMOOTH);

    /** Skating on water: leaning into the push. */
    private static final Beats FLOW = Beats
            .from(READY)
            .to(1.5F, BodyPose.torso(12, 0, 0).head(-6, .2), Ease.SNAP)
            .hold(5)
            .to(10, READY, Ease.SMOOTH);

    /** Thrown off the crest: arched with the arms up, tucked at the top, folding to land. */
    private static final Beats LEAP = Beats
            .from(READY)
            .to(2, BodyPose.torso(-10, 0, 0).head(-10, 0), Ease.SNAP)
            .to(7, BodyPose.torso(18, 0, 0).head(4, 0), Ease.SMOOTH)
            .to(14, BodyPose.torso(10, 0, 0).head(-4, 0), Ease.SMOOTH);

    /** Thrown over backward by the geyser: arched with it, tucked through the flip, out of it to land. */
    private static final Beats VAULT = Beats
            .from(READY)
            .to(2.5F, BodyPose.torso(-8, 0, 0).head(-10, 0), Ease.SNAP)
            .to(6, BodyPose.torso(20, 0, 0).head(6, 0), Ease.SMOOTH)
            .to(14, READY, Ease.SMOOTH);

    /** Hands cupped at the chest, bowed over them; then pressed gently out toward the one being healed. */
    private static final Beats HEAL = Beats
            .from(READY)
            .to(CUPPED, BodyPose.torso(8, 0, 0).head(12, 0), Ease.SMOOTH)
            .hold(PRESSING)
            .to(PRESSED, BodyPose.torso(12, 6, 0).hips(0, .4).head(-2, .4).aim(1, 1), Ease.SMOOTH)
            .hold(HEAL_SETTLING)
            .to(HEAL_SETTLED, READY, Ease.SMOOTH);

    private HydroMotion() {}

    /** The slow turn round the middle every held water move keeps. */
    private static BodyPose circling(BodyPose shape, float age, float period, double size, float from) {
        double on = Beats.settled(age, from);
        return shape.sway(Beats.wave(age + period / 4, period, size * .4) * on, Beats.wave(age, period, size) * on,
                0, 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case WATER_WHIP -> WHIP.at(age);
            case WATER_SNARE -> SNARE.at(age);
            case WATER_LASH -> LASH.at(age);
            case WATER_BACKHAND -> BACKHAND.at(age);
            case WATER_DAGGERS -> DAGGERS.at(age);
            case WATER_HEAVE -> HEAVE.at(age);
            case WATER_RAISE -> RAISE.at(age);
            case WATER_PUSH -> PUSH.at(age).sway(Beats.wave(age, 2.7F, .6) * Beats.settled(age, SET - 1), 0, 0, 0, 0);
            case WATER_CALL -> circling(CALL.at(age), age, 31, 6, SET + 1);
            case WATER_BURST -> BURST.at(age);
            case WATER_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                double grow = .4 + 1.6 * Beats.between(age, 0, AWAKENED);
                yield circling(AWAKEN.at(age), age, 14, 5 * grow, 0)
                        .sway(Beats.wave(age, 2.3F, .5 * grow), 0, 0, 0, 0);
            }
            case WATER_OCTOPUS -> circling(OCTOPUS.at(age), age, 39, 8, SET);
            case WATER_WHEEL -> WHEEL.at(age);
            case WATER_SURF -> SURF.at(age).sway(0, 0, Beats.wave(age, 30, 3) * Beats.settled(age, SET), 0, 0);
            case WATER_FLOW -> FLOW.at(age);
            case WATER_LEAP -> LEAP.at(age);
            case WATER_VAULT -> VAULT.at(age);
            case WATER_HEAL -> HEAL.at(age);
            default -> BodyPose.NONE;
        };
    }
}
