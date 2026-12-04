package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Claire's body moves: reckless, unafraid of pain, led by the wound. The body folds over the hurt, straightens
 * through it, and squares up with the chest open. Four families: the wound (mend, harden, draw, rise, compress), the
 * giving hand (offer, stream, inject, fling, embrace), daring it (brace, defy, pump, payback) and the brawler (her
 * fighting style's blows, the leap and the crash). Her arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry}, on the beats below. How to design one is in the animation skill.
 */
public final class RegenMotion {
    /** A blow is through by here: her style's blows land on the press, so nothing winds up first. */
    public static final float ARRIVED = 1.5F;
    /** A headbutt lands sooner still: the head has the shortest way to go. */
    public static final float BUTTED = 1;
    /** Payback: pulled in until here, thrown open by here (a finisher's blow lands three ticks after it is shown). */
    public static final float PULLED = 3, FLUNG = 4.5F;
    /** A wound closes between these: folded over it until the first, straightened through it by the second. */
    public static final float CLOSING = 6, CLOSED = 10;
    /** Drawing a friend's wound in: her palm on it until here, the hurt in her chest by here. */
    public static final float DRAWN_FROM = 2, DRAWN = 10;
    /** Her hands pump on a friend's chest once every this many ticks. */
    public static final float PUMP = (float) (Math.PI / .9);
    /** Her awakening: dying until here (the awakening's charge, in ticks), then the wound closes and she stands. */
    public static final int AWAKENED = 50;

    // The wound: the body protects it, then ignores it.

    private static final Beats MEND = Beats
            .from(BodyPose.torso(30, -10, -8).hips(0, -.5).stand(1.5, -3, 1.5, 2).head(14, .4))
            .hold(CLOSING)
            .to(CLOSED, BodyPose.torso(-10, 4, 0).stand(2.5, -3, 2.5, 3).head(-8, .2), Ease.SNAP)
            .to(14, BodyPose.torso(-4, 2, 0).stand(2.5, -3, 2.5, 3).head(-2, .2), Ease.SMOOTH);

    /** Tensed and sunk into a wide stance while the body learns: the one shape of hers allowed to shake. */
    private static final Beats HARDEN = Beats
            .from(BodyPose.torso(14, 0, 0).stand(3.5, -3, 3.5, 3).head(8, .3))
            .to(4, BodyPose.torso(20, 0, 0).hips(0, -.3).stand(4.5, -3, 4.5, 3).head(10, .3), Ease.SMOOTH);

    /** Leaning in with a palm on their wound, then folding over her own chest as the hurt arrives in it. */
    private static final Beats DRAW = Beats
            .from(BodyPose.torso(14, 10, 2).hips(0, .6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(DRAWN_FROM)
            .to(DRAWN, BodyPose.torso(26, -4, -6).hips(0, -.8).stand(1.5, -4, 1.5, 3).head(14, .4), Ease.SMOOTH);

    /** Up off the ground: crouched with a hand pushing off it, looking up, then standing square. */
    private static final Beats RISE = Beats
            .from(BodyPose.torso(52, 8, 10).stand(3, -6, 3, 5).head(-12, .1).aim(1, 0))
            .to(6, BodyPose.torso(-6, 0, 0).stand(2, -3, 2, 3).head(-4, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(0, 0, 0).stand(2, -3, 2, 3).head(0, .1), Ease.SMOOTH);

    /** Kneeling over a friend, hands locked on their chest: the hips drive every compression. */
    private static final BodyPose COMPRESS = BodyPose.torso(56, 0, 0).stand(3, -6, 3, 6).head(12, .4).aim(1, 1);

    // The giving hand: she steps in to give it.

    private static final Beats OFFER = Beats
            .from(BodyPose.torso(6, 10, 2).stand(1, -5, 1, 4).head(0, .1).aim(1, 1))
            .to(3, BodyPose.torso(14, 14, 3).hips(0, 1).stand(1, -6.5, 1, 5).head(2, .1).aim(1, 1), Ease.SNAP);

    /** Still leaning in, and sinking a little more with every half second of blood it costs her. */
    private static final Beats STREAM = Beats
            .from(BodyPose.torso(14, 14, 3).hips(0, 1).stand(1.5, -6, 1.5, 5).head(2, .1).aim(1, 1))
            .to(40, BodyPose.torso(24, 12, 5).hips(0, .3).stand(2, -6.5, 2, 5.5).head(8, .2).aim(1, 1), Ease.SMOOTH);

    private static final Beats INJECT = Beats
            .from(BodyPose.torso(10, 18, 4).stand(1, -5, 1, 4).aim(1, 0))
            .to(2, BodyPose.torso(24, 26, 6).hips(0, 1.4).stand(.5, -7.5, .5, 6).head(4, .2).aim(1, 0), Ease.SNAP)
            .hold(8)
            .to(14, BodyPose.torso(12, 14, 3).hips(0, .4).stand(1, -6, 1, 5).aim(1, 0), Ease.SMOOTH);

    /** The cut palm swept across from the far side: the shoulders whip round with it. */
    private static final Beats FLING = Beats
            .from(BodyPose.torso(4, -24, -4).hips(-.6, 0).stand(2, -4, 2, 3))
            .to(3, BodyPose.torso(10, 30, 6).hips(.8, .4).stand(2, -4.5, 2, 3.5).head(-2, .2), Ease.SNAP)
            .to(12, BodyPose.torso(4, 10, 2).stand(2, -4, 2, 3), Ease.SMOOTH);

    /** Arms opened to her friends, then leaning in to them. */
    private static final Beats EMBRACE = Beats
            .from(BodyPose.torso(-8, 0, 0).stand(1.5, -3, 1.5, 3).head(-4, .1))
            .to(5, BodyPose.torso(4, 0, 0).hips(0, .6).stand(1.5, -4, 1.5, 3.5).head(2, .1), Ease.SMOOTH);

    // Daring it: the chest open, the chin up.

    private static final Beats BRACE = Beats
            .from(BodyPose.torso(-4, 0, 0).stand(2, -2, 2, 2))
            .to(4, BodyPose.torso(-14, 0, 0).stand(4, -2, 4, 2).head(-10, 0), Ease.SMOOTH);

    private static final Beats DEFY = Beats
            .from(BodyPose.torso(-2, 0, 0).stand(2, -3, 2, 3))
            .to(4, BodyPose.torso(-10, 0, 0).stand(2.5, -3, 2.5, 3).head(-10, 0), Ease.SMOOTH);

    private static final Beats PUMP_UP = Beats
            .from(BodyPose.torso(10, 0, 0).stand(2, -3, 2, 3).head(8, .2))
            .to(3, BodyPose.torso(-12, 0, 0).lift(.8).stand(2.5, -3, 2.5, 3).head(-12, 0), Ease.SNAP)
            .to(14, BodyPose.torso(-6, 0, 0).stand(2.5, -3, 2.5, 3).head(-6, 0), Ease.SMOOTH);

    /** Hunched round the hurt, then thrown open by it, chest first. */
    private static final Beats PAYBACK = Beats
            .from(BodyPose.torso(24, 0, 0).hips(0, -.5).stand(2, -3, 2, 3).head(14, .4))
            .hold(PULLED)
            .to(FLUNG, BodyPose.torso(-18, 0, 0).hips(0, .4).stand(3, -3.5, 3, 3).head(-14, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-4, 0, 0).stand(3, -3.5, 3, 3).head(-2, 0), Ease.SMOOTH);

    // The brawler: every blow thrown with everything, nothing held back for defence.

    /** The off fist round the side: the off shoulder comes through, the hips behind it. */
    private static final Beats HOOK = Beats
            .from(BodyPose.torso(6, 18, 4).hips(0, .4).stand(1, -4.5, 1, 4))
            .to(ARRIVED, BodyPose.torso(14, -30, -6).hips(-.6, .8).stand(1, -5, 1, 4.5).head(-2, .1), Ease.SNAP)
            .to(8, BodyPose.torso(4, -10, -2).stand(1, -4.5, 1, 4), Ease.SMOOTH);

    /** Turned away with the fist behind her, then everything through it. */
    private static final Beats HAYMAKER = Beats
            .from(BodyPose.torso(-4, -28, -6).hips(0, -.6).stand(1.5, -5, 1.5, 4).aim(1, 0))
            .to(ARRIVED, BodyPose.torso(24, 36, 8).hips(.4, 1.6).stand(1, -6.5, 1, 5).head(-4, .2).aim(1, 0), Ease.DRIVE)
            .to(9, BodyPose.torso(10, 16, 3).stand(1, -5, 1, 4).aim(1, 0), Ease.SMOOTH);

    private static final Beats HEADBUTT = Beats
            .from(BodyPose.torso(-14, 0, 0).hips(0, -.6).stand(1.5, -4, 1.5, 3).head(-10, .2))
            .to(BUTTED, BodyPose.torso(20, 0, 0).hips(0, 1.4).stand(1, -6, 1, 4.5).head(22, .6), Ease.DRIVE)
            .hold(3)
            .to(10, BodyPose.torso(4, 0, 0).stand(1, -5, 1, 4).head(2, .2), Ease.SMOOTH);

    /** Shoulder down and charging. The legs are the charge's. */
    private static final Beats TACKLE = Beats
            .from(BodyPose.torso(10, -10, 0).head(-4, .1))
            .to(1.5F, BodyPose.torso(34, -26, -6).hips(0, 1).head(-10, .1), Ease.SNAP)
            .hold(8)
            .to(12, BodyPose.torso(6, -6, 0), Ease.SMOOTH);

    /** Forearms crossed in front of the face, sunk wide: she doesn't dodge, she takes it. */
    private static final Beats GUARD = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2.5, -3, 2.5, 3).head(6, .2))
            .to(1.5F, BodyPose.torso(16, 0, 0).hips(0, -.4).stand(4, -3, 4, 3).head(12, .3), Ease.SNAP);

    /** Throwing herself up and forward off the edge, arched. The legs are the fall's. */
    private static final BodyPose LEAP = BodyPose.torso(-20, 0, 0).head(-14, .2);

    /** The crash: folded over both fists in the crater, then standing up out of it, chest out. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(70, 0, 0).stand(2, -8, 2, 8).head(16, .5).aim(1, 1))
            .hold(3)
            .to(10, BodyPose.torso(-6, 0, 0).stand(3, -4, 3, 4).head(-6, .1), Ease.SMOOTH);

    /** Doubled over the wound and sinking to one side as she dies; then it closes, she straightens through it and stands. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(20, -10, -8).stand(1.5, -3, 1.5, 2).head(16, .4))
            .to(AWAKENED - 6, BodyPose.torso(44, -16, -14).hips(-.8, -.4).stand(2.5, -4, 2, 3).head(22, .5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 3, BodyPose.torso(-20, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-16, 0), Ease.SNAP)
            .to(AWAKENED + 10, BodyPose.torso(-8, 0, 0).stand(3, -3, 3, 3).head(-6, 0), Ease.SMOOTH)
            .to(AWAKENED + 25, BodyPose.torso(0, 0, 0).stand(2.5, -3, 2.5, 3).head(0, 0), Ease.SMOOTH);

    private RegenMotion() {}

    /** How far her hands have pressed down on a friend's chest, from 0 to 1. */
    public static float pressed(float age) { return Math.abs((float) Math.sin(age * .9F)); }

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case REGEN_MEND -> MEND.at(age);
            case REGEN_HARDEN -> HARDEN.at(age).sway(Beats.wave(age, 2.4F, .8), 0, Beats.wave(age, 3.1F, .6), 0, 0);
            case REGEN_DRAW -> DRAW.at(age);
            case REGEN_RISE -> RISE.at(age);
            case REGEN_COMPRESS -> COMPRESS.sway(6 * pressed(age), 0, 0, 0, .6 * pressed(age));
            case REGEN_OFFER -> OFFER.at(age);
            case REGEN_STREAM -> STREAM.at(age).sway(Beats.wave(age, 10, 1.2) * Beats.settled(age, 2), 0, 0, 0, 0);
            case REGEN_INJECT -> INJECT.at(age);
            case REGEN_FLING -> FLING.at(age);
            case REGEN_EMBRACE -> EMBRACE.at(age).sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, 5), 0, 0, 0, 0);
            // Breathing through it: chest up on every breath, daring the next blow.
            case REGEN_BRACE -> BRACE.at(age).sway(Beats.wave(age, 22, 2) * Beats.settled(age, 4), 0, 0, 0, 0);
            case REGEN_DEFY -> DEFY.at(age);
            case REGEN_PUMP -> PUMP_UP.at(age).lift(Math.max(0, Beats.wave(age, 6, .5)) * Beats.settled(age, 3));
            case REGEN_PAYBACK -> PAYBACK.at(age);
            case REGEN_HOOK -> HOOK.at(age);
            case REGEN_HAYMAKER -> HAYMAKER.at(age);
            case REGEN_HEADBUTT -> HEADBUTT.at(age);
            case REGEN_TACKLE -> TACKLE.at(age);
            case REGEN_GUARD -> GUARD.at(age);
            case REGEN_LEAP -> LEAP;
            case REGEN_LAND -> LAND.at(age);
            // Dying: it shakes her more and more, and then not at all.
            case REGEN_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3, .4 + 1.8 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
