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

    // ---- Remade: the build folds them round it, a vent opens them, a touch comes away fast, and after it they sag.

    /** Sweep and swallow: over by here, and shut by here. */
    public static final float SWEPT = RadiationGeometry.SWEEP_TICKS, SHUT = 8;

    /** It goes out of all of them: chest first, head after it, up onto the toes. */
    private static final Beats OUT = Beats.from(HUNCHED)
            .to(2, BodyPose.torso(-24, 4, 0).hips(0, .9).lift(1).head(-20, 0).stand(2, -2.5, 2, 2.5), Ease.SNAP)
            .to(6, BodyPose.torso(-18, 2, 0).hips(0, .6).head(-14, 0).stand(2, -2.5, 2, 2.5), Ease.SMOOTH)
            .to(16, BodyPose.torso(14, 0, 0).hips(0, -.3).head(12, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);
    /** Arms wrapped round it, every bit of them pulled in. */
    private static final Beats HOLD_IN = Beats.from(BodyPose.torso(6, 0, 0))
            .to(3, BodyPose.torso(30, -8, 4).hips(0, -1).lift(-1).head(20, 0).stand(1, -2, 1, 2), Ease.SNAP)
            .to(12, BodyPose.torso(36, -10, 5).hips(0, -1.2).lift(-1.4).head(24, 0).stand(1, -2, 1, 2), Ease.SMOOTH);
    /** One long breath out, and it goes all the way down to the knees. */
    private static final Beats SAG = Beats.from(BodyPose.torso(-8, 0, 0).head(-10, 0))
            .to(5, BodyPose.torso(28, 6, 6).hips(0, -.8).lift(-1).head(30, 0).stand(1, -2, 1, 1.5), Ease.SMOOTH)
            .to(10, BodyPose.torso(22, 4, 4).hips(0, -.6).lift(-.6).head(22, 0).stand(1, -2, 1, 1.5), Ease.SMOOTH)
            .to(16, BodyPose.torso(4, 0, 0).head(2, 0), Ease.SMOOTH);
    /** One arm, and the whole of them behind it: it's pushing back. */
    private static final Beats BEAM = Beats.from(BodyPose.torso(10, -26, 0).stand(1, -2, 1, 3).aim(1, 0))
            .to(2.5F, BodyPose.torso(12, 34, 6).hips(0, .9).head(-2, .4).stand(1, -5, 1.5, 6).aim(1, 0), Ease.SNAP)
            .to(12, BodyPose.torso(18, 32, 6).hips(0, 1.3).head(-4, .4).stand(1, -4.5, 1.5, 7).aim(1, 0), Ease.SMOOTH);
    /** Stood on their own two hands, in the air. */
    private static final Beats DOWN = Beats.from(BodyPose.torso(0, 0, 0))
            .to(3, BodyPose.torso(-10, 0, 0).lift(1).head(16, 0), Ease.SNAP);
    /** One finger, at arm's length, and as still as they can be. */
    private static final Beats FINGER = Beats.from(BodyPose.torso(4, 0, 0))
            .to(5, BodyPose.torso(14, 26, 4).hips(0, -.4).head(2, .5).stand(1, -2.5, 1, 2).aim(1, 0), Ease.SMOOTH);
    /** Down on top of it, right down. */
    private static final Beats COILING = Beats.from(BodyPose.torso(8, 0, 0))
            .to(4, BodyPose.torso(34, 0, 0).hips(0, -1.4).lift(-3).head(-14, 0).stand(2.5, -2.5, 2.5, 2), Ease.SNAP)
            .to(16, BodyPose.torso(44, 0, 0).hips(0, -1.8).lift(-4).head(-22, 0).stand(3, -3, 3, 2.5), Ease.SMOOTH);
    /** Low and long: the chest goes, and the legs are left behind. */
    private static final Beats BOUND = Beats.from(BodyPose.torso(26, 0, 0).stand(1, -3, 1, 4))
            .to(3, BodyPose.torso(38, 10, 6).lift(1).head(-26, 0), Ease.SNAP).to(16, BodyPose.torso(12, 4, 0).head(-8, 0), Ease.SMOOTH);
    /** Both hands on the ground, letting it go in. */
    private static final Beats LET_DOWN = Beats.from(BodyPose.torso(16, 0, 0))
            .to(6, BodyPose.torso(58, 0, 0).hips(0, -1.6).lift(-3.4).head(4, 0).stand(3, -5, 3, 4), Ease.SMOOTH);
    /** On both feet and one hand, and it all goes out sideways. */
    private static final Beats LANDS = Beats.from(BodyPose.torso(50, 10, 6).lift(-2).stand(3, -4, 3, 4))
            .to(1.5F, BodyPose.torso(62, 16, 8).hips(0, -1.4).lift(-4).head(-20, .2).stand(4, -6, 4, 5), Ease.DRIVE)
            .to(6, BodyPose.torso(54, 14, 7).hips(0, -1.2).lift(-3).head(-24, .2).stand(4, -6, 4, 5), Ease.SMOOTH)
            .to(14, BodyPose.torso(8, 2, 0).stand(1, -2, 1, 2), Ease.SMOOTH);
    /** Thrown open, and off the ground with it: it's gone out of one side of them. */
    private static final Beats THROW_OPEN = Beats.from(BodyPose.torso(18, 0, 0).lift(-1))
            .to(2, BodyPose.torso(-30, 8, -4).hips(0, 1.4).lift(2).head(-12, 0).stand(2.5, -4, 2, 3), Ease.SNAP)
            .to(8, BodyPose.torso(-10, 2, 0).head(-2, 0).stand(1.5, -2, 1.5, 2), Ease.SMOOTH).to(12, BodyPose.NONE, Ease.SMOOTH);
    /** Both hands over their head, and it all comes down together. */
    private static final Beats BELL = Beats.from(BodyPose.torso(-20, 0, 0).lift(1.5).head(-24, 0))
            .to(3, BodyPose.torso(-24, 0, 0).lift(2).head(-28, 0), Ease.SMOOTH).to(6, BodyPose.torso(34, 0, 0).lift(-1).head(16, 0), Ease.DRIVE)
            .to(16, BodyPose.torso(4, 0, 0), Ease.SMOOTH);
    /** Come on, give it here: an open hand, and it's being pulled out of them. */
    private static final Beats GIVE = Beats.from(BodyPose.torso(6, 10, 0).aim(1, 0))
            .to(4, BodyPose.torso(16, 30, 4).hips(0, .5).head(4, .3).stand(1, -4, 1, 3).aim(1, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(-4, -10, 0).hips(0, -.6).head(8, .2).stand(1, -3, 1, 3).aim(1, 0), Ease.SMOOTH)
            .to(26, BodyPose.torso(8, 0, 0), Ease.SMOOTH);
    /** From one shoulder, right round to the other. */
    private static final Beats SWEEP = Beats.from(BodyPose.torso(14, 50, 8).stand(1.5, -4, 1.5, 4).head(0, .5))
            .to(SWEPT, BodyPose.torso(14, -50, -8).stand(1.5, -4, 1.5, 4).head(0, -.3), Ease.SMOOTH)
            .to(SWEPT + 4, BodyPose.torso(4, -10, 0), Ease.SMOOTH);
    /** Two fingers, short, off the back foot; then they're looking at whoever's behind. */
    private static final Beats JAB = Beats.from(BodyPose.torso(8, -30, 0).hips(0, -.8).stand(1, -2, 1, 4).aim(1, 0))
            .to(1.5F, BodyPose.torso(20, 44, 8).hips(0, 1.6).head(-6, .5).stand(1.5, -7, 1.5, 6).aim(1, 0), Ease.DRIVE)
            .to(6, BodyPose.torso(16, 38, 6).hips(0, 1.2).head(-4, .5).stand(1.5, -6, 1.5, 5).aim(1, 0), Ease.SMOOTH).to(14, BodyPose.NONE, Ease.SMOOTH);
    /** One hand in their own chest, and it doesn't want to come. */
    private static final Beats REACH_IN = Beats.from(BodyPose.torso(8, 0, 0))
            .to(4, BodyPose.torso(26, -20, 6).hips(0, -.8).head(24, 0).stand(1.5, -2, 1.5, 2.5), Ease.SNAP)
            .to(8, BodyPose.torso(-14, 26, -4).hips(0, .6).head(-6, .3).stand(1.5, -3, 1.5, 4), Ease.DRIVE);
    /** Over the shoulder, from right back. */
    private static final Beats THROW = Beats.from(BodyPose.torso(-16, -44, 8).hips(0, -1).head(-4, .5).stand(1.5, -4, 1.5, 5))
            .to(2, BodyPose.torso(34, 40, 10).hips(0, 1.6).head(-10, .3).stand(1.5, -6, 1.5, 4), Ease.DRIVE)
            .to(10, BodyPose.torso(6, 6, 0).stand(1, -2, 1, 2), Ease.SMOOTH);
    /** Let go of, underneath them, with their feet pulled up out of the way. */
    private static final Beats DROP = Beats.from(BodyPose.torso(20, 0, 0)).to(2, BodyPose.torso(44, 0, 0).lift(2).head(24, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-10, 0, 0).head(-8, 0), Ease.SMOOTH);
    /** Behind them, underhand, without looking. */
    private static final Beats LEAVE = Beats.from(BodyPose.torso(16, -10, 0)).to(2.5F, BodyPose.torso(24, -44, -6).hips(0, .8).head(-14, .8), Ease.SNAP)
            .to(12, BodyPose.torso(10, 0, 0), Ease.SMOOTH);
    /** Everything open; then it's all in, and they shut on it. */
    private static final Beats SWALLOW = Beats.from(BodyPose.torso(4, 0, 0))
            .to(5, BodyPose.torso(-28, 0, 0).hips(0, .8).head(-26, 0).stand(2.5, -3, 2.5, 3), Ease.SMOOTH);
    /** One breath, both hands down, and it stays where it is. */
    private static final Beats STEADY = Beats.from(BodyPose.torso(20, 0, 0).head(10, 0))
            .to(8, BodyPose.torso(-8, 0, 0).lift(1).head(-6, 0).stand(1.5, -1, 1.5, 1), Ease.SMOOTH)
            .to(18, BodyPose.torso(2, 0, 0).head(4, 0).stand(1.5, -1, 1.5, 1), Ease.SMOOTH).to(24, BodyPose.NONE, Ease.SMOOTH);
    /** It's gone off in their hands. */
    private static final Beats KNEES = Beats.from(BodyPose.torso(-30, 0, 0).head(-30, 0))
            .to(5, BodyPose.torso(40, 8, 8).lift(-5).hips(0, -1).head(34, 0).stand(2, -1, 2, 5), Ease.SMOOTH);

    // Hot Hands: one flat hand, straight from the shoulder, and it comes away fast.
    private static final Beats PUSH = Beats.from(BodyPose.torso(4, -34, 0).hips(0, -.8).stand(1, -2, 1, 4).head(0, .5).aim(1, 0))
            .to(1.5F, BodyPose.torso(18, 40, 6).hips(0, 1.5).head(-2, .5).stand(1, -7, 1.5, 6).aim(1, 0), Ease.DRIVE)
            .to(4, BodyPose.torso(-4, -6, 0).hips(0, -.4).head(-6, .3).stand(1, -4, 1.5, 4).aim(1, 0), Ease.SNAP).to(10, BodyPose.NONE, Ease.SMOOTH);
    private static final Beats SLAP = Beats.from(BodyPose.torso(2, -48, -8).hips(0, -.4).stand(1.5, 2, 1.5, -3).head(0, .5))
            .to(1.5F, BodyPose.torso(14, 46, 14).hips(1, .9).head(2, .1).stand(1.5, 5, 1.5, -6), Ease.DRIVE)
            .to(4, BodyPose.torso(0, 26, 4).head(-2, .2).stand(1.5, 3, 1.5, -4), Ease.SNAP).to(10, BodyPose.NONE, Ease.SMOOTH);
    /** Right back onto the heels, and then all of their weight. */
    private static final Beats BOTH = Beats.from(BodyPose.torso(-22, 0, 0).hips(0, -1.6).head(-6, 0).stand(1.5, -3, 1.5, 4).aim(1, 1))
            .to(2.5F, BodyPose.torso(-26, 0, 0).hips(0, -2).head(-8, 0).stand(1.5, -3, 1.5, 5).aim(1, 1), Ease.SMOOTH)
            .to(4, BodyPose.torso(36, 0, 0).hips(0, 2.4).head(-22, 0).stand(1.5, -8, 1.5, 8).aim(1, 1), Ease.DRIVE)
            .to(8, BodyPose.torso(26, 0, 0).hips(0, 1.8).head(-14, 0).stand(1.5, -7, 1.5, 7).aim(1, 1), Ease.SMOOTH).to(14, BodyPose.torso(6, 0, 0), Ease.SMOOTH);
    private static final Beats SHIN = Beats.from(BodyPose.torso(26, -20, 6).lift(-2).stand(2, -3, 2, 4))
            .to(1.5F, BodyPose.torso(66, 30, 18).hips(1, -.6).lift(-3.6).head(-30, .3).stand(3, -7, 3, 7), Ease.DRIVE)
            .to(4, BodyPose.torso(48, 12, 10).lift(-2.4).head(-24, .3).stand(2.5, -5, 2.5, 5), Ease.SNAP).to(10, BodyPose.NONE, Ease.SMOOTH);
    /** One arm, straight out of the side, and they go the other way. */
    private static final Beats SIDE = Beats.from(BodyPose.torso(10, 0, -10))
            .to(1.5F, BodyPose.torso(8, 14, 32).hips(-1.6, 0).lift(1).head(0, .3).stand(3, -1, 2, 1), Ease.SNAP)
            .to(6, BodyPose.torso(8, 8, 18).hips(-.8, 0).head(0, .2).stand(3, -2, 2.5, 2), Ease.SMOOTH).to(10, BodyPose.NONE, Ease.SMOOTH);
    /** Their fist, in an open hand. Then they lean in, so it's all theirs. */
    private static final Beats TAKE = Beats.from(BodyPose.torso(-10, 20, 0).hips(0, -.8).stand(1, -2, 1, 4).aim(1, 0))
            .to(2, BodyPose.torso(-6, 26, -4).hips(0, -1).head(4, .3).stand(1, -3, 1.5, 5).aim(1, 0), Ease.SNAP)
            .to(5, BodyPose.torso(26, 36, 6).hips(0, 1.6).head(-14, .4).stand(1, -6, 1.5, 6).aim(1, 0), Ease.DRIVE).to(14, BodyPose.NONE, Ease.SMOOTH);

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
            case RAD_OPEN -> OUT.at(age);
            case RAD_HOLD_IN -> HOLD_IN.at(age).sway(shake(age, .9), 0, shake(age + 3, .6), 0, 0);
            case RAD_SAG -> SAG.at(age);
            case RAD_BEAM -> BEAM.at(age).sway(shake(age, .5), 0, 0, 0, 0);
            case RAD_DOWN -> DOWN.at(age).sway(Beats.wave(age, 9, 1.6), Beats.wave(age, 13, 2), 0, 0, 0);
            case RAD_FINGER -> FINGER.at(age);
            case RAD_COIL -> COILING.at(age).sway(shake(age, .3 + .07 * Math.min(age, 16)), 0, 0, 0, 0);
            case RAD_BOUND -> BOUND.at(age);
            case RAD_LET_DOWN -> LET_DOWN.at(age).sway(Beats.wave(age, 30, 1) * Beats.settled(age, 6), 0, 0, 0, 0);
            case RAD_LAND -> LANDS.at(age);
            case RAD_THROW_OPEN -> THROW_OPEN.at(age);
            case RAD_BELL -> BELL.at(age);
            case RAD_GIVE_HERE -> GIVE.at(age);
            case RAD_SWEEP -> SWEEP.at(age);
            case RAD_JAB -> JAB.at(age);
            case RAD_REACH_IN -> REACH_IN.at(age).sway(shake(age, .7) * Beats.settled(age, 8), 0, 0, 0, 0);
            case RAD_THROW -> THROW.at(age);
            case RAD_DROP -> DROP.at(age);
            case RAD_LEAVE -> LEAVE.at(age);
            case RAD_SWALLOW -> SWALLOW.at(age).sway(shake(age, .8), 0, 0, 0, 0);
            case RAD_STEADY -> STEADY.at(age);
            case RAD_KNEES -> KNEES.at(age).sway(Beats.wave(age, 14, 3) * Beats.settled(age, 5), 0, 0, 0, 0);
            case RAD_PUSH -> PUSH.at(age);
            case RAD_SLAP -> SLAP.at(age);
            case RAD_BOTH -> BOTH.at(age);
            case RAD_SHIN -> SHIN.at(age);
            case RAD_SIDE_LEFT -> SIDE.at(age);
            case RAD_SIDE_RIGHT -> SIDE.at(age).mirrored();
            case RAD_TAKE -> TAKE.at(age);
            default -> BodyPose.NONE;
        };
    }

    /** They can't quite hold it. */
    private static double shake(float age, double size) { return Beats.wave(age, 1.9F, size); }
}
