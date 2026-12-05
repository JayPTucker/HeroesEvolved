package com.jayptucker.heroesevolved.amplify;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How an amplifier moves: someone nervous giving away more than they should. The charge comes to the hands and the body
 * tries to contain it: the shoulders hunch round the sparks and the whole body trembles. When the hands let it go it
 * pulls the body after it, and the body is left off balance (a stumble forward, or knocked back by its own beam) before
 * it recovers. Electrokinesis enjoys its lightning and stays loose; an amplifier is tense and tries to keep it in.
 * Families: holding (cup, show, temples, raise, the awakening) and giving it away (zap, throw, beam, palm). The arms
 * are in {@code client/AmpPoses} on the beats below; those arms leave the legs alone, so these set {@code stand}.
 * Shapes come from the animation skill's references/shapes.md.
 */
public final class AmpMotion {
    /** Zap: the hand reaches the ally by here; the body, pulled after it, recovers between these. */
    public static final float REACHED = 3, RECOVERING = 6, RECOVERED = 11;
    /** Cup: the palms close round the ball by here. */
    public static final float CUPPED = 5;
    /** Throw: cocked back by here, whipped out by {@code WHIPPED}; the stumble recovers between these. */
    public static final float COCKED = 1, WHIPPED = 4, STUMBLED = 6, STEADIED = 11;
    /** Beam: the palms are driven out by here; the kick has worn off by {@code KICKED}. */
    public static final float PUSHED = 2, KICKED = 7;
    /** Temples: the fingertips reach them by here; the jolt runs between {@code LIFTED} and {@code JOLTED}. */
    public static final float LIFTED = 4, JOLTED = 7;
    /** Palm: laid on by here. */
    public static final float LAID = 4;
    /** Raise and show: up (or open) by here. */
    public static final float RAISED = 6, OPENED = 6;
    /** The awakening: hunched round the sparks for its charge (in ticks), then thrown up and away. */
    public static final int AWAKENED = 30;
    /** The awakening's release: thrown up by here, off balance until {@code AWAKE_REELING}, recovered by {@code AWAKE_STEADY}. */
    public static final float AWAKE_THROWN = AWAKENED + 3, AWAKE_REELING = AWAKENED + 8, AWAKE_STEADY = AWAKENED + 18;

    private AmpMotion() {}

    /** Shoulders hunched round the hands, chin tucked: the shape it keeps coming back to. */
    private static final BodyPose HUNCHED = BodyPose.torso(14, -4, 0).hips(0, -.3).head(10, .2).stand(1, -1, 1, 1);
    /** Where it settles: still a little hunched, never quite at ease. */
    private static final BodyPose WARY = BodyPose.torso(6, -2, 0).head(4, .2).stand(1, -1, 1, 1);

    // Holding: trying to keep it in.

    /** Palms cupped round the growing ball: hunched over it, head down to it. */
    private static final Beats CUP = Beats
            .from(WARY)
            .to(CUPPED, BodyPose.torso(18, 0, 0).hips(0, -.4).head(14, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH);

    /** Hands up and open before the chest: bowed over them, watching the sparks, uneasy. */
    private static final Beats SHOW = Beats
            .from(WARY)
            .to(OPENED, BodyPose.torso(10, 0, 0).head(16, 0).stand(1, -1, 1, 1), Ease.SMOOTH);

    /** Fingertips to the temples (the chin stays level, or the hands cross the face): the shoulders come up; the jolt snaps it back. */
    private static final Beats TEMPLES = Beats
            .from(WARY)
            .to(LIFTED, BodyPose.torso(12, 0, 0).head(2, 0).stand(1, -1, 1, 1), Ease.SMOOTH)
            .to(LIFTED + 1, BodyPose.torso(-6, 0, 0).head(-12, 0).stand(1, -1, 1, 1), Ease.SNAP)
            .to(JOLTED + 4, BodyPose.torso(8, 0, 0).head(0, 0).stand(1, -1, 1, 1), Ease.SMOOTH);

    /** Both arms raised with what gathers overhead: rising up under it, the back arched, the chin up, unsure. */
    private static final Beats RAISE = Beats
            .from(HUNCHED)
            .to(RAISED, BodyPose.torso(-10, 0, 0).hips(0, .3).head(-16, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH);

    /**
     * The first time: hunched tighter and tighter round sparks it can't stop, shaking harder, until it can't hold them;
     * then they are thrown up and away, they pull the body up after them, and it reels before it finds its feet.
     */
    private static final Beats AWAKEN = Beats
            .from(WARY)
            .to(AWAKENED * .6F, BodyPose.torso(22, 0, 0).hips(0, -.5).head(16, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKE_THROWN, BodyPose.torso(-16, 0, 0).hips(0, .5).head(-22, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SNAP)
            .to(AWAKE_REELING, BodyPose.torso(-8, 10, -6).hips(-.8, -.6).head(-6, .3).stand(.5, -3, 2.5, 1), Ease.SMOOTH)
            .to(AWAKE_STEADY, WARY, Ease.SMOOTH);

    // Giving it away: the hands let go and the body goes after them.

    /** A hand thrust at the ally: the shoulder goes after it, the body stumbles a little forward, then pulls back. */
    private static final Beats ZAP = Beats
            .from(HUNCHED)
            .to(REACHED, BodyPose.torso(16, 18, 2).hips(0, .8).head(-4, .3).stand(1, -4, 1, 3.5).aim(1, 0), Ease.SNAP)
            .hold(RECOVERING)
            .to(RECOVERED, BodyPose.torso(8, 4, 0).head(4, .2).stand(1, -2, 1, 2).aim(1, 0), Ease.SMOOTH);

    /** Cocked back by the ear, turned away; then whipped out, and the throw drags the body forward off balance. */
    private static final Beats THROW = Beats
            .from(HUNCHED)
            .to(COCKED, BodyPose.torso(-6, -24, -3).hips(0, -.4).head(-4, .5).stand(1, -3, 1, 3), Ease.SMOOTH)
            .to(WHIPPED, BodyPose.torso(22, 26, 4).hips(0, 1).head(-8, .3).stand(1, -5, 1, 4).aim(1, 0), Ease.SNAP)
            .to(STUMBLED, BodyPose.torso(26, 20, 4).hips(0, 1.2).head(-10, .3).stand(1, -5.5, 1, 4.5).aim(1, 0), Ease.SMOOTH)
            .to(STEADIED, BodyPose.torso(8, 4, 0).head(4, .2).stand(1, -2, 1, 2).aim(1, 0), Ease.SMOOTH);

    /** Both palms driven out; the beam kicks the body back on its heels, and it braces and leans back in. */
    private static final Beats BEAM = Beats
            .from(HUNCHED)
            .to(PUSHED, BodyPose.torso(-10, 0, 0).hips(0, -.8).head(-6, 0).stand(1.5, -4.5, 1.5, 3).aim(1, 1), Ease.SNAP)
            .to(KICKED, BodyPose.torso(6, 0, 0).hips(0, .2).head(0, 0).stand(1.5, -4, 1.5, 3).aim(1, 1), Ease.SMOOTH);

    /** A palm laid on a block or a chest: leaning in over it, trembling as the current runs out of it. */
    private static final Beats PALM = Beats
            .from(HUNCHED)
            .to(LAID, BodyPose.torso(20, 10, 0).hips(0, .6).head(6, .3).stand(1, -3.5, 1, 3).aim(1, 0), Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            // Holding it in trembles, and the longer it is held the harder.
            case AMP_CUP -> CUP.at(age).sway(Beats.wave(age, 2.1F, .4 + Math.min(1.4, age * .03)), 0, 0, 0, 0);
            case AMP_SHOW -> SHOW.at(age).sway(Beats.wave(age, 21, 1.5) * Beats.settled(age, OPENED), Beats.wave(age, 33, 3), 0, 0, 0);
            case AMP_TEMPLES -> TEMPLES.at(age);
            case AMP_RAISE -> RAISE.at(age).sway(Beats.wave(age, 2.2F, .8) * Beats.settled(age, RAISED - 2), 0, 0, 0, 0);
            case AMP_ZAP -> ZAP.at(age).sway(Beats.wave(age, 1.9F, .5), 0, 0, 0, 0);
            case AMP_THROW -> THROW.at(age);
            case AMP_BEAM -> BEAM.at(age).sway(Beats.wave(age, 1.7F, .6) * Beats.settled(age, PUSHED), 0, 0, 0, 0);
            case AMP_PALM -> PALM.at(age).sway(Beats.wave(age, 2.0F, .6) * Beats.settled(age, LAID - 2), 0, 0, 0, 0);
            case AMP_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                double shake = (.3 + 1.6 * Beats.between(age, 0, AWAKENED)) * Beats.settled(age, 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 1.8F, shake), Beats.wave(age, 2.9F, shake * 1.5), 0, 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
