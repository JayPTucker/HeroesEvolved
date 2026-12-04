package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a telepath moves: in the head, nearly still, with very small and exact movements. The chin drops and the eyes
 * close as they reach for a mind, then the head lifts and fixes on it, and after that almost nothing moves but the
 * breath. Three families: reaching into a mind (read, listen, memory, the awakening), pressing on it (suggest,
 * persuade, command, nightmare) and holding minds (link, hive, puppet, weave). The arms are in {@code PowerArmPoses}
 * and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's references/shapes.md.
 */
public final class TeleMotion {
    /** Fingers reach the temple (or both temples) by here, the chin dropped with them. */
    public static final float LIFTED = 4;
    /** The head lifts and fixes on the mind by here. */
    public static final float FIXED = 10;
    /** Suggestion: the palm held out until here, then lowered slowly by here. */
    public static final float PRESSING = 3, PRESSED = 11;
    /** Link and Hive: raised by {@code LIFTED} or here, then opened out between these. */
    public static final float RAISED = 5, OPENING = 8, OPENED = 14;
    /** Nightmare: the hand drawn down over the face by here, then flung at the mind by here. */
    public static final float DRAWN = 6, FLUNG = 9;
    /** Command: two fingers raised by here, then a sharp point between these. */
    public static final float POINTING = 2, POINTED = 3.5F;
    /** Persuade: the palm out by here. */
    public static final float REACHED = 5;
    /** Memory: the palm passes before the eyes until here. */
    public static final float SWEPT = 18;
    /** The awakening: every voice at once until here (its charge, in ticks), then the head thrown back and the arms open. */
    public static final int AWAKENED = 60;
    /** A telepath breathes slowly: one breath every this many ticks. */
    public static final float BREATH = 40;

    // Reaching into a mind: the chin drops, then the head lifts and fixes.

    private static final Beats READ = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(LIFTED, BodyPose.torso(6, 4, 0).stand(1.5, -3.5, 1.5, 3).head(16, .1), Ease.SMOOTH)
            .to(FIXED, BodyPose.torso(4, 6, 0).stand(1.5, -4, 1.5, 3.5).head(-4, .6), Ease.SMOOTH);

    /** Fingers at both temples, chin down, eyes closed: listening, and staying there. */
    private static final Beats LISTEN = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(LIFTED, BodyPose.torso(6, 0, 0).stand(1.5, -3.5, 1.5, 3).head(18, 0), Ease.SMOOTH);

    /** A palm passed slowly before the eyes, the head turning with it, back through time. */
    private static final Beats MEMORY = Beats
            .from(BodyPose.torso(4, 10, 0).stand(1.5, -3.5, 1.5, 3).head(6, .2))
            .to(SWEPT, BodyPose.torso(4, -10, 0).stand(1.5, -3.5, 1.5, 3).head(6, .2), Ease.SMOOTH);

    // Pressing on a mind: a lean of an inch, never a step.

    private static final Beats SUGGEST = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(PRESSING, BodyPose.torso(6, 8, 0).hips(0, .3).stand(1.5, -4.5, 1.5, 3.5).head(-2, .6).aim(1, 0), Ease.SMOOTH)
            .to(PRESSED, BodyPose.torso(8, 6, 0).hips(0, .2).stand(1.5, -4.5, 1.5, 3.5).head(6, .6), Ease.SMOOTH);

    private static final Beats PERSUADE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(REACHED, BodyPose.torso(8, 10, 2).hips(0, .4).stand(1.5, -5, 1.5, 4).head(0, .5).aim(1, 0), Ease.SMOOTH);

    /** Two fingers raised beside the head, the head tipped to them; then a sharp point, the head fixed on the mind. */
    private static final Beats COMMAND = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(POINTING, BodyPose.torso(2, -6, 0).stand(1.5, -3.5, 1.5, 3).head(6, .3), Ease.SMOOTH)
            .to(POINTED, BodyPose.torso(6, 14, 3).hips(0, .4).stand(1.5, -5, 1.5, 4).head(-4, .6).aim(1, 0), Ease.SNAP)
            .hold(8)
            .to(12, BodyPose.torso(2, 4, 0).stand(1.5, -3.5, 1.5, 3), Ease.SMOOTH);

    /** The hand drawn down over the face, the chin dropping with it; then flung out at the mind, the head up on it. */
    private static final Beats NIGHTMARE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(DRAWN, BodyPose.torso(12, -6, 0).stand(1.5, -3.5, 1.5, 3).head(18, .1), Ease.SMOOTH)
            .to(FLUNG, BodyPose.torso(8, 20, 4).hips(0, .6).stand(1.5, -5.5, 1.5, 4.5).head(-6, .5).aim(1, 0), Ease.SNAP)
            .hold(14)
            .to(20, BodyPose.torso(2, 4, 0).stand(1.5, -3.5, 1.5, 3), Ease.SMOOTH);

    // Holding minds: the chest opens to them, the head stays still.

    /** Both hands to the temples with the chin down, then the chest opened to every mind around. */
    private static final Beats LINK = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(LIFTED, BodyPose.torso(6, 0, 0).stand(1.5, -3.5, 1.5, 3).head(16, 0), Ease.SMOOTH)
            .hold(OPENING)
            .to(OPENED, BodyPose.torso(-6, 0, 0).stand(2.5, -3, 2.5, 3).head(-8, 0), Ease.SMOOTH);

    /** Palms raised with the chin up, then pressed out to the friends being linked, the chest opening. */
    private static final Beats HIVE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(RAISED, BodyPose.torso(-4, 0, 0).stand(1.5, -3.5, 1.5, 3).head(-10, 0), Ease.SMOOTH)
            .hold(OPENING)
            .to(OPENED, BodyPose.torso(-10, 0, 0).stand(2.5, -3, 2.5, 3).head(-6, 0), Ease.SMOOTH);

    /** Hunched a little over the hands that hold the strings, the head fixed on the one they pull. */
    private static final Beats PUPPET = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(LIFTED, BodyPose.torso(10, 0, 0).stand(2, -4, 2, 3.5).head(2, .6), Ease.SMOOTH);

    /** Weaving a dream before the chest, the head bowed over the hands. */
    private static final Beats WEAVE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(LIFTED, BodyPose.torso(6, 0, 0).stand(1.5, -3.5, 1.5, 3).head(12, .2), Ease.SMOOTH);

    /**
     * The first time: every mind near at once, fingers at both temples, folding under the voices and shaking harder;
     * then the head thrown back and the arms flung open as it breaks through, and held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(8, 0, 0).stand(2, -3.5, 2, 3).head(14, 0))
            .to(20, BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(.8).stand(2.5, -3, 2.5, 3).head(-16, 0), Ease.SNAP);

    private TeleMotion() {}

    /** A slow breath (the only thing that moves once a telepath has fixed on a mind), faded in from {@code from}. */
    private static BodyPose breathing(BodyPose shape, float age, float from) {
        return shape.sway(Beats.wave(age, BREATH, 1.2) * Beats.settled(age, from), 0, 0, 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case TELE_READ -> breathing(READ.at(age), age, FIXED);
            case TELE_LISTEN -> breathing(LISTEN.at(age), age, LIFTED);
            case TELE_MEMORY -> MEMORY.at(age);
            case TELE_SUGGEST -> SUGGEST.at(age);
            case TELE_PERSUADE -> breathing(PERSUADE.at(age), age, REACHED);
            case TELE_COMMAND -> COMMAND.at(age);
            case TELE_NIGHTMARE -> NIGHTMARE.at(age);
            case TELE_LINK -> LINK.at(age);
            case TELE_HIVE -> HIVE.at(age);
            // The strings twitch the shoulders a little.
            case TELE_PUPPET -> PUPPET.at(age).sway(0, Beats.wave(age, 3.7F, 1.5) * Beats.settled(age, LIFTED), 0, 0, 0);
            // The hands circle and the shoulders follow them, just.
            case TELE_WEAVE -> WEAVE.at(age).sway(0, Beats.wave(age, 14, 3) * Beats.settled(age, LIFTED), 0, 0, 0);
            case TELE_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                double shake = (.3 + 1.4 * Beats.between(age, 0, AWAKENED)) * Beats.settled(age, 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 1.8F, shake), 0, Beats.wave(age, 2.6F, shake * .6), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
