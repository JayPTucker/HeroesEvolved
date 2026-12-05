package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a man who is a reactor moves: holding back something that wants out. The core sits at the chest, so the body
 * folds tight round the heat and trembles while it holds it; when it lets go the chest is thrown open and the head goes
 * back, and afterwards the body sags forward, spent. Families: holding (cup, raise, the awakening), letting go (palms,
 * flare, point, grip) and the leap (launch, dive). The arms are in {@code client/RadiationPoses} on the beats below; the
 * legs are set here ({@code stand}), as those arms leave them alone. Shapes come from the animation skill's
 * references/shapes.md.
 */
public final class RadMotion {
    /** Cup: the hands close round the core by here. */
    public static final float CUPPED = 4;
    /** Palms: driven out along the aim by here; a long hold leans into it, then sags between these. */
    public static final float DRIVEN = 2.5F, SAGGING = 8, SAGGED = 12;
    /** Flare: flung open by here, held open until {@code OPEN}, then sagging forward, spent, by {@code SPENT}. */
    public static final float FLUNG = 3, OPEN = 7, SPENT = 14;
    /** Grip: the fist reaches the collar by here and hauls it in by {@code HAULED}. */
    public static final float GRIPPED = 2.5F, HAULED = 6;
    /** Raise: the core rises overhead by here. */
    public static final float RAISED = 6;
    /** Point: the two fingers flick out by here and are back by {@code FLICKED}. */
    public static final float POINTED = 2, FLICKED = 4;
    /** Launch: the crouch is driven out of by here. */
    public static final float LAUNCHED = 2.5F;
    /** Dive: tucked over the fists by here. */
    public static final float DIVING = 3;
    /** The awakening: its charge in ticks (thirty seconds of a core nobody taught to stop). */
    public static final int AWAKENED = 600;
    /** The awakening folds tighter until here, then is thrown open just as the core goes. */
    public static final float BREAKING = AWAKENED - 14;

    private RadMotion() {}

    /** Hunched round the heat: the shape every held move comes back to. */
    private static final BodyPose HUNCHED = BodyPose.torso(14, 0, 0).hips(0, -.4).head(8, 0).stand(1, -1.5, 1, 1.5);

    // Holding: folded round the core.

    /** Hands closing round the core at the chest: folding over it, head bowed to it. */
    private static final Beats CUP = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1, -1, 1, 1))
            .to(CUPPED, HUNCHED, Ease.SMOOTH);

    /** The core raised overhead: rising out of the hunch, the back arched and the chin up after it. */
    private static final Beats RAISE = Beats
            .from(HUNCHED)
            .to(RAISED * .4F, BodyPose.torso(18, 0, 0).hips(0, -.6).head(10, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .to(RAISED, BodyPose.torso(-4, 0, 0).hips(0, .2).head(-6, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /**
     * The first time: folding tighter and tighter round a core that will not stop, shaking harder, until it breaks
     * out; then the chest is thrown open and the head back as it goes.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(6, 0).stand(1, -1, 1, 1))
            .to(AWAKENED * .5F, BodyPose.torso(26, 0, 0).hips(0, -.6).head(14, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .to(BREAKING, BodyPose.torso(36, 0, 0).hips(0, -.8).head(18, 0).stand(2, -2.5, 2, 2.5), Ease.SMOOTH)
            .to(AWAKENED, BodyPose.torso(-22, 0, 0).hips(0, .5).head(-26, 0).stand(2, -2, 2, 2), Ease.SNAP);

    // Letting go: the heat leaves along the aim, and the body pays for it.

    /** Both palms thrust along the aim, braced behind them; a long hold sags into it. */
    private static final Beats PALMS = Beats
            .from(HUNCHED)
            .to(DRIVEN, BodyPose.torso(10, 0, 0).hips(0, .6).head(-4, 0).stand(1, -4, 1, 3).aim(1, 1), Ease.SNAP)
            .hold(SAGGING)
            .to(SAGGED, BodyPose.torso(16, 0, 0).hips(0, .4).head(4, 0).stand(1, -4, 1, 3).aim(1, 1), Ease.SMOOTH);

    /** Thrown open, chest out and head back, as the core lets go; then sagging forward, spent. */
    private static final Beats FLARE = Beats
            .from(HUNCHED)
            .to(FLUNG, BodyPose.torso(-18, 0, 0).hips(0, .5).head(-22, 0).stand(2, -1.5, 2, 1.5), Ease.SNAP)
            .hold(OPEN)
            .to(SPENT, BodyPose.torso(20, 0, 0).hips(0, -.3).head(12, 0).stand(1.5, -1.5, 1.5, 1.5), Ease.SMOOTH);

    /** Two fingers flicked at the target: the shoulders turn into it and back. */
    private static final Beats POINT = Beats
            .from(BodyPose.torso(4, -6, 0).stand(1, -2, 1, 2))
            .to(POINTED, BodyPose.torso(6, 14, 0).head(0, .3).stand(1, -3, 1, 2.5).aim(1, 0), Ease.SNAP)
            .to(FLICKED + 4, BodyPose.torso(4, 4, 0).head(0, .2).stand(1, -2, 1, 2).aim(1, 0), Ease.SMOOTH);

    /** The fist reaches out and takes the collar, the body behind it; then it hauls the foe in, leaning back. */
    private static final Beats GRIP = Beats
            .from(BodyPose.torso(6, -10, 0).stand(1, -2, 1, 2))
            .to(GRIPPED, BodyPose.torso(14, 22, 2).hips(0, .7).head(-4, .3).stand(1, -5, 1, 3).aim(1, 0), Ease.SNAP)
            .to(HAULED, BodyPose.torso(-6, -6, 0).hips(0, -.4).head(-8, .3).stand(1, -3, 1, 3).aim(1, 0), Ease.SMOOTH);

    // The leap: blown off the ground by your own core, and driven back into it.

    /** Crouched over the blast, then thrown up out of it, arched, arms flung down behind. */
    private static final Beats LAUNCH = Beats
            .from(BodyPose.torso(30, 0, 0).hips(0, -.6).head(-10, 0).stand(2, -2, 2, 2))
            .to(LAUNCHED, BodyPose.torso(-16, 0, 0).hips(0, .4).head(-12, 0).stand(1, -3, 1, 2), Ease.SNAP);

    /** Diving down along the aim: folded over both fists, legs drawn up behind. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(-8, 0, 0).stand(1, -2, 1, 2))
            .to(DIVING, BodyPose.torso(34, 0, 0).hips(0, .3).head(-18, 0).stand(1.5, -4, 1.5, -2), Ease.SNAP);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            // A core held at the chest trembles; the tremble grows with how long it has been held.
            case RAD_CUP -> CUP.at(age).sway(Beats.wave(age, 2.2F, .6) * Beats.settled(age, CUPPED), 0, 0, 0, 0);
            case RAD_RAISE -> RAISE.at(age).sway(Beats.wave(age, 2.2F, .5) * Beats.settled(age, RAISED), 0, 0, 0, 0);
            case RAD_PALMS -> PALMS.at(age).sway(Beats.wave(age, 1.9F, .5) * Beats.settled(age, DRIVEN), 0, 0, 0, 0);
            case RAD_FLARE -> FLARE.at(age);
            case RAD_POINT -> POINT.at(age);
            case RAD_GRIP -> GRIP.at(age);
            case RAD_LAUNCH -> LAUNCH.at(age);
            case RAD_DIVE -> DIVE.at(age);
            case RAD_AWAKEN -> {
                if (age >= BREAKING) yield AWAKEN.at(age);
                double shake = (.3 + 1.7 * Beats.between(age, 0, BREAKING)) * Beats.settled(age, 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 1.7F, shake), 0, Beats.wave(age, 2.6F, shake * .5), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
