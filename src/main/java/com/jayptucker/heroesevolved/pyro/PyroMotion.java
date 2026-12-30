package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a firebender moves: breath and power from the hips. Every move breathes in first (the chest lifts, the body
 * sinks), drives from the back foot (the hips go forward and the shoulders turn after them), and lands in a deep
 * stance with the breath let out (folded a little forward, the head up on the target). The fighting moves (jab, cross,
 * kick, sweep, jet-step, backflip, Dragon Coil) set their own legs in {@code PowerArmPoses.firebend}, so they set no
 * {@code stand}; the whole-body spin, flip, roll and drop stay in {@code FightingStylePoseRenderer}. The casts leave
 * the legs alone and set {@code stand}. Arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry} on the
 * beats below. Shapes come from the animation skill's references/shapes.md.
 */
public final class PyroMotion {
    /** A jab or cross is out by here, held until {@code RETURNING}, back on guard by {@code RETURNED}. */
    public static final float PUNCHED = 1.5F, RETURNING = 4, RETURNED = 8;
    /** The roundhouse: chambered by here, swung through by {@code SWUNG}, the leg down by {@code KICK_DOWN}. */
    public static final float CHAMBERED = 2.5F, SWUNG = 5.5F, KICK_RECOVERING = 7, KICK_DOWN = 12;
    /** The sweep, the jet-step and Dragon Coil drop or jet in by here. */
    public static final float DROPPED = 2, STEPPED = 1.5F;
    /** The sweep rises from {@code RISING} to {@code RISEN}; the jet-step settles from 5 to 10; Dragon Coil from 11 to 15. */
    public static final float RISING = 10, RISEN = 14, STEP_SETTLING = 5, STEP_SETTLED = 10, COIL_RISING = 11, COIL_RISEN = 15;
    /** The backflip: arms thrown up by here, tucked through the turn, landing from {@code LANDING}. */
    public static final float THROWN = 2.5F, TUCKED = 6, LANDING = 9, LANDED = 13;
    /** Fire Lash: wound back by here, snapped through by {@code SNAPPED}, recovered between 10 and 16. */
    public static final float WOUND = 5, SNAPPED = 8, LASH_RECOVERING = 10, LASH_RECOVERED = 16;
    /** Forge: the fire gathered between the hands by here (it is held for as long as it is sent). */
    public static final float GATHERED = 12;
    /** Release: driven out at once, held until {@code HELD_OUT}, drawn back to the stance by {@code DRAWN}. */
    public static final float DRIVEN = 1.5F, HELD_OUT = 4, DRAWN = 12;
    /** Breath: leaned into it by here. */
    public static final float BLOWN = 3;
    /** Cauterize: bowed over the wound until here, opened up by {@code SEALED}. */
    public static final float BOWED = 6, SEALED = 20;
    /** The sun: lifted overhead by here (it is held for as long as it is sent). */
    public static final float LIFTED = 45;
    /** Sweep: the arms swept open by here. */
    public static final float SWEPT = 12;
    /** Flame Flight's dive: tucked by here, plunging between {@code PLUNGING} and {@code PLUNGED}. */
    public static final float DIVE_TUCKED = 5, PLUNGING = 6, PLUNGED = 10;
    /** Phoenix: thrown up by here, held until {@code RISE_HOLD}, eased down by {@code RISE_DOWN}. */
    public static final float RISEN_UP = 3, RISE_HOLD = 10, RISE_DOWN = 16;
    /** The awakening: breathing in deeper and deeper for its charge (in ticks), then the fire breaks out of it. */
    public static final int AWAKENED = 50;
    /** The awakening's release: thrown open by here, let out into the deep stance by {@code AWAKE_SETTLED}. */
    public static final float AWAKE_OPEN = AWAKENED + 3, AWAKE_HELD = AWAKENED + 14, AWAKE_SETTLED = AWAKENED + 26;

    // The breath itself (arms in client/PyroPoses): in, out, held, and thrown by what it does.

    /** The long breath in is full by here (it is held for as long as it is sent); a puff is out by here. */
    public static final float FILLED = 12, BLOWN_OUT = 1.5F;
    /** An ember is pushed into the ground by here; the lid is shut by here; a fire is caught, and home at the hip. */
    public static final float SNUFFED = 5, LIDDED = PyroGeometry.LID, CAUGHT = 2, HOME = 6;
    /** Flashover: held crossed until here, flung wide by {@code WIDE_OPEN}, which is when they go. */
    public static final float WIDE_HELD = PyroGeometry.FLASHOVER_WARNING - 3, WIDE_OPEN = PyroGeometry.FLASHOVER_WARNING;
    /** Thrown by a burst: curled by here, uncurling from the top, open by {@code UNCURLED}. */
    public static final float CURLED = 2, UNCURLS = 11, UNCURLED = 18;
    /** Runaway breaks out of them here. Out of Puff, they're bent over by here (held). */
    public static final float BURSTS = 7, BENT = 6;

    private PyroMotion() {}

    /** The fighting guard: side-on, the lead shoulder forward, a little sunk, the head up on the foe. */
    private static final BodyPose GUARD = BodyPose.torso(6, -12, 0).hips(0, -.3).head(-2, .2);
    /** Breathing in before a cast: the chest lifts, the weight sits back. */
    private static final BodyPose INHALE = BodyPose.torso(-6, 0, 0).hips(0, -.4).head(-4, 0).stand(1.5, -3.5, 1.5, 3);
    /** A cast let out: the deep stance, folded a little forward over the breath, the head up. */
    private static final BodyPose EXHALED = BodyPose.torso(8, 4, 0).hips(0, .3).head(-4, .2).stand(2, -4.5, 2, 4);

    // Fighting: from the back foot, through the hips.

    /** The rear fist: the hips drive forward and the shoulders turn after them into the punch. */
    private static final Beats CROSS = Beats
            .from(GUARD)
            .to(PUNCHED, BodyPose.torso(12, 26, 3).hips(0, .9).head(-6, .3).aim(1, 0), Ease.SNAP)
            .hold(PUNCHED + 1)
            // Hauled back harder than it went, with the fire in it.
            .to(RETURNING + .5F, BodyPose.torso(-7, -24, -4).hips(0, -.9).head(-4, .5).aim(1, 0), Ease.DRIVE)
            .to(RETURNED, BodyPose.torso(6, -6, 0).hips(0, -.1).head(-2, .2), Ease.SMOOTH);

    /** The lead fist: a short turn from the front shoulder, the weight staying back. */
    private static final Beats JAB = Beats
            .from(GUARD)
            .to(PUNCHED, BodyPose.torso(10, -22, -2).hips(0, .5).head(-6, .3).aim(0, 1), Ease.SNAP)
            .hold(RETURNING)
            .to(RETURNED, BodyPose.torso(6, -12, 0).hips(0, -.2).head(-2, .2), Ease.SMOOTH);

    /** The roundhouse (the whole body's turn is the renderer's): leaning back off the kick, the head on the foe. */
    private static final Beats KICK = Beats
            .from(GUARD)
            .to(CHAMBERED, BodyPose.torso(-6, 0, 4).head(2, .1), Ease.SMOOTH)
            .to(SWUNG, BodyPose.torso(-16, -10, 12).hips(0, -.3).head(-8, .3), Ease.SNAP)
            .hold(KICK_RECOVERING)
            .to(KICK_DOWN, BodyPose.torso(6, -8, 0).head(-2, .2), Ease.SMOOTH);

    /** The sweep (the spin and drop are the renderer's): folded low over the planted hands, the head up. */
    private static final Beats SWEEP_KICK = Beats
            .from(GUARD)
            .to(DROPPED, BodyPose.torso(34, 0, 0).hips(0, -.4).head(-24, .1), Ease.SNAP)
            .hold(RISING)
            .to(RISEN, BodyPose.torso(6, -10, 0).head(-2, .2), Ease.SMOOTH);

    /** The jet-step (the lean along it is the renderer's): folded after the pushing palm. */
    private static final Beats STEP = Beats
            .from(GUARD)
            .to(STEPPED, BodyPose.torso(12, 0, 0).head(-8, .1), Ease.SNAP)
            .hold(STEP_SETTLING)
            .to(STEP_SETTLED, BodyPose.torso(6, -8, 0).head(-2, .2), Ease.SMOOTH);

    /** The backflip (the turn over is the renderer's): arched back as the arms go up, tucked tight, opened to land. */
    private static final Beats FLIP = Beats
            .from(GUARD)
            .to(THROWN, BodyPose.torso(-18, 0, 0).hips(0, .3).head(-14, 0), Ease.SMOOTH)
            .to(TUCKED, BodyPose.torso(30, 0, 0).head(12, 0), Ease.SNAP)
            .hold(LANDING)
            .to(LANDED, BodyPose.torso(10, -6, 0).hips(0, -.3).head(-4, .2), Ease.SMOOTH);

    /** The fire palm (Thermal Shock; the drop is the renderer's): turned into the thrust palm over the horse stance. */
    private static final Beats DRAGON = Beats
            .from(GUARD)
            .to(DROPPED, BodyPose.torso(10, 18, 0).hips(0, .4).head(-8, .3).aim(1, 0), Ease.SNAP)
            .hold(COIL_RISING)
            .to(COIL_RISEN, BodyPose.torso(4, -6, 0).head(-2, .2), Ease.SMOOTH);

    // Casts: breathe in, drive from the back foot, let it out.

    /** Fire Lash: wound away on the in-breath, then whipped through from the hips, the shoulder last. */
    private static final Beats LASH = Beats
            .from(INHALE)
            .to(WOUND, BodyPose.torso(-4, -30, -4).hips(0, -.5).head(0, .6).stand(1.5, -4, 1.5, 3.5), Ease.SMOOTH)
            .to(SNAPPED, BodyPose.torso(16, 28, 4).hips(0, 1).head(-6, .3).stand(1.5, -5, 1.5, 4).aim(1, 0), Ease.SNAP)
            .hold(LASH_RECOVERING)
            .to(LASH_RECOVERED, EXHALED, Ease.SMOOTH);

    /** Forge: sunk low over the fire between the hands, the head bowed to it. */
    private static final Beats FORGE = Beats
            .from(INHALE)
            .to(GATHERED, BodyPose.torso(12, -4, 0).hips(0, -.6).head(10, .1).stand(2, -3, 2, 3), Ease.SMOOTH);

    /** Release: a palm driven out from the back foot, the hips first; then the breath let out into the stance. */
    private static final Beats RELEASE = Beats
            .from(INHALE)
            .to(DRIVEN, BodyPose.torso(14, 24, 2).hips(0, 1).head(-6, .3).stand(1.5, -5, 1.5, 4.5).aim(1, 0), Ease.SNAP)
            .hold(HELD_OUT)
            .to(DRAWN, EXHALED, Ease.SMOOTH);

    /** Breath of fire: leaned into the stream, the weight on the front foot. */
    private static final Beats BREATH = Beats
            .from(INHALE)
            .to(BLOWN, BodyPose.torso(14, 0, 0).hips(0, .5).head(-6, 0).stand(1.5, -4.5, 1.5, 4).aim(1, 1), Ease.SMOOTH);

    /** Shepherd: the stance the hands turn in, one then the other. */
    private static final Beats SHEPHERD = Beats
            .from(INHALE)
            .to(3, BodyPose.torso(8, 0, 0).hips(0, .1).head(-2, 0).stand(2, -3.5, 2, 3), Ease.SMOOTH);

    /** Cauterize: bowed over the wound, then opened up as the heat seals it. */
    private static final Beats CAUTERIZE = Beats
            .from(INHALE)
            .to(BOWED, BodyPose.torso(18, 0, 0).hips(0, -.3).head(14, 0).stand(1.5, -3, 1.5, 3), Ease.SMOOTH)
            .to(SEALED, BodyPose.torso(-6, 0, 0).hips(0, .2).head(-8, 0).stand(1.5, -3, 1.5, 3), Ease.SMOOTH);

    /** The sun: sunk deep with the hands low, then rising under it as it is lifted overhead. */
    private static final Beats SUN = Beats
            .from(BodyPose.torso(12, 0, 0).hips(0, -.6).head(8, 0).stand(2, -3, 2, 3))
            .to(LIFTED, BodyPose.torso(-14, 0, 0).hips(0, .3).head(-20, 0).stand(1.5, -3, 1.5, 3), Ease.SMOOTH);

    /** Sweep: crouched with the hands low, then rising and opening the chest as the arms sweep wide. */
    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -.5).head(-10, 0).stand(2, -3.5, 2, 3.5))
            .to(SWEPT, BodyPose.torso(-8, 0, 0).hips(0, .3).head(-6, 0).stand(2, -4, 2, 3.5), Ease.SMOOTH);

    /** Flame Flight's dive: tucked over the hands, then thrown head-first down after them. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(DIVE_TUCKED, BodyPose.torso(20, 0, 0).head(-10, 0), Ease.SMOOTH)
            .to(PLUNGED, BodyPose.torso(36, 0, 0).head(-26, 0), Ease.SNAP);

    /** Phoenix: crouched, then thrown up with the bird, the back arched and the chin up; eased down. */
    private static final Beats RISE = Beats
            .from(BodyPose.torso(14, 0, 0).hips(0, -.4).head(8, 0).stand(2, -3, 2, 3))
            .to(RISEN_UP, BodyPose.torso(-16, 0, 0).hips(0, .4).head(-22, 0).stand(1.5, -2, 1.5, 2), Ease.SNAP)
            .hold(RISE_HOLD)
            .to(RISE_DOWN, BodyPose.torso(-2, 0, 0).head(-6, 0).stand(1.5, -3, 1.5, 3), Ease.SMOOTH);

    /**
     * The first time: breathing in deeper and deeper, sinking lower over the fists, until it can't be held; then it
     * breaks out, the chest thrown open and the head back, and the breath is let out into a deep stance.
     */
    private static final Beats AWAKEN = Beats
            .from(INHALE)
            .to(AWAKENED * .8F, BodyPose.torso(20, 0, 0).hips(0, -.7).head(12, 0).stand(2.5, -3, 2.5, 3), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKE_OPEN, BodyPose.torso(-18, 0, 0).hips(0, .5).head(-22, 0).stand(2.5, -4, 2.5, 4), Ease.SNAP)
            .hold(AWAKE_HELD)
            .to(AWAKE_SETTLED, EXHALED, Ease.SMOOTH);

    // The breath.

    /** In: the chest up, the weight back on the rear foot, the chin lifting; held as long as there is room. */
    private static final Beats IN = Beats
            .from(BodyPose.torso(10, 0, 0).hips(0, .3).head(-4, 0).stand(1.5, -3, 1.5, 3.5))
            .to(FILLED, BodyPose.torso(-13, 0, 0).hips(0, -.9).head(-10, 0).stand(1.5, -5, 1.5, 3.5), Ease.SMOOTH);
    /** Out: from the back heel through the hips to the palm; the chest empties, and stays low a moment. */
    private static final Beats PUFF = Beats
            .from(INHALE)
            .to(BLOWN_OUT, BodyPose.torso(17, 14, 0).hips(0, .9).head(-10, .3).stand(1.5, -4.5, 1.5, 4.5).aim(1, 0), Ease.SNAP)
            .hold(5)
            .to(12, EXHALED, Ease.SMOOTH);
    /** The hold: very still, sunk over a shut fist. */
    private static final Beats HOLD = Beats
            .from(INHALE)
            .to(5, BodyPose.torso(9, -8, 0).hips(0, -.4).head(-2, .4).stand(2, -3, 2, 3.5), Ease.SMOOTH);
    /** Down on it with the flat of one hand. */
    private static final Beats SNUFF = Beats
            .from(INHALE)
            .to(SNUFFED, BodyPose.torso(38, 10, 4).hips(0, -.4).head(-6, .2).lift(-3).stand(2, -4.5, 2, 4), Ease.DRIVE)
            .hold(10)
            .to(16, EXHALED, Ease.SMOOTH);
    /** The lid: up on the toes, then all the weight down after the hands. */
    private static final Beats LIDS = Beats
            .from(INHALE)
            .to(3, BodyPose.torso(-10, 0, 0).hips(0, -.2).head(-6, 0).lift(.6), Ease.SNAP)
            .to(LIDDED, BodyPose.torso(27, 0, 0).hips(0, .2).head(-14, 0).lift(-2).stand(2.5, -3.5, 2.5, 3.5), Ease.DRIVE)
            .hold(12)
            .to(18, EXHALED, Ease.SMOOTH);
    /** Flashover: shut in over it, then thrown open from the breastbone. */
    private static final Beats WIDE = Beats
            .from(INHALE)
            .to(WIDE_HELD - 2, BodyPose.torso(20, 0, 0).hips(0, -.5).head(6, 0).stand(2, -3, 2, 3), Ease.SMOOTH)
            .hold(WIDE_HELD)
            .to(WIDE_OPEN, BodyPose.torso(-15, 0, 0).hips(0, .5).head(-10, 0).stand(2, -4, 2, 4), Ease.SNAP)
            .hold(WIDE_OPEN + 5)
            .to(WIDE_OPEN + 11, EXHALED, Ease.SMOOTH);
    /** Snatched out of the air, and hauled home round the hips. */
    private static final Beats SNATCH = Beats
            .from(INHALE)
            .to(CAUGHT, BodyPose.torso(13, 26, 0).hips(0, .9).head(-6, .3).stand(1.5, -4.5, 1.5, 4).aim(1, 0), Ease.SNAP)
            .hold(CAUGHT + 1)
            .to(HOME, BodyPose.torso(-6, -30, -3).hips(0, -.8).head(-2, .7).stand(1.5, -4, 1.5, 4), Ease.DRIVE)
            .to(14, BodyPose.torso(5, -8, 0).head(-2, .3).stand(1.5, -3, 1.5, 3), Ease.SMOOTH);
    /** The low run: a skier going straight down, low over a long stride with the chin up. (Folded much further, it reads as somebody sneaking.) */
    private static final Beats LOW = Beats
            .from(BodyPose.torso(12, 0, 0))
            .to(3, BodyPose.torso(30, 0, 0).hips(0, .4).head(-24, 0).lift(-2.5), Ease.SNAP);
    /** Thrown: curled tight, then opened at the top to look for the ground. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(10, 0, 0))
            .to(CURLED, BodyPose.torso(34, 0, 0).head(16, 0), Ease.SNAP)
            .hold(UNCURLS)
            .to(UNCURLED, BodyPose.torso(14, 10, 6).head(16, .3), Ease.SMOOTH);
    /** Runaway: doubled over ribs that won't hold it; then it is out, and they are thrown open by it. */
    private static final Beats RUNAWAY = Beats
            .from(INHALE)
            .to(BURSTS - 1, BodyPose.torso(26, 0, 0).hips(0, -.6).head(12, 0).stand(2, -2.5, 2, 2.5), Ease.SMOOTH)
            .hold(BURSTS)
            .to(BURSTS + 2.5F, BodyPose.torso(-20, 0, 0).hips(0, .6).head(-24, 0).stand(2.5, -4, 2.5, 4), Ease.SNAP)
            .hold(18)
            .to(26, EXHALED, Ease.SMOOTH);
    /** Out of puff: hands on knees, the back heaving. */
    private static final Beats PUFFED = Beats
            .from(EXHALED)
            .to(BENT, BodyPose.torso(52, 0, 0).hips(0, -1.4).head(-8, 0).lift(-1.5).stand(1.5, -1, 1.5, 1), Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case FIRE_JAB -> JAB.at(age);
            case FIRE_CROSS -> CROSS.at(age);
            case FIRE_KICK -> KICK.at(age);
            case FIRE_SWEEP_KICK -> SWEEP_KICK.at(age);
            case FIRE_STEP -> STEP.at(age);
            case FIRE_FLIP -> FLIP.at(age);
            case FIRE_PALM -> DRAGON.at(age);
            case FIRE_LASH -> LASH.at(age);
            // Held casts breathe: a slow fold in and out, the size of the breath.
            case FIRE_FORGE -> FORGE.at(age).sway(Beats.wave(age, 21, 2) * Beats.settled(age, 2), 0, 0, 0, 0);
            case FIRE_RELEASE -> RELEASE.at(age);
            case FIRE_BREATH -> BREATH.at(age).sway(Beats.wave(age, 10.5F, 1.5) * Beats.settled(age, BLOWN - 2), 0, 0, 0, 0);
            case FIRE_SHEPHERD -> SHEPHERD.at(age).sway(0, Beats.wave(age, 21, 8), 0, 0, 0);
            case FIRE_CAUTERIZE -> CAUTERIZE.at(age);
            case FIRE_SUN -> SUN.at(age).sway(Beats.wave(age, 26, 2), 0, 0, 0, 0);
            case FIRE_SWEEP -> SWEEP.at(age);
            case FIRE_DIVE -> DIVE.at(age);
            case FIRE_RISE -> RISE.at(age);
            case FIRE_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                // Deeper breaths as it builds, with heat shaking through them.
                double breath = 1 + 3 * Beats.between(age, 0, AWAKENED);
                double shake = .8 * Beats.between(age, AWAKENED * .5F, AWAKENED);
                yield AWAKEN.at(age).sway(Beats.wave(age, 24, breath) + Beats.wave(age, 1.9F, shake),
                        Beats.wave(age, 2.7F, shake), 0, 0, 0);
            }
            case PYRO_INHALE -> IN.at(age).sway(Beats.wave(age, 9, 1) * Beats.settled(age, FILLED), 0, 0, 0, 0);
            case PYRO_PUFF -> PUFF.at(age);
            case PYRO_HOLD -> HOLD.at(age);
            case PYRO_SNUFF -> SNUFF.at(age);
            case PYRO_LID -> LIDS.at(age);
            case PYRO_WIDE -> WIDE.at(age);
            case PYRO_SNATCH -> SNATCH.at(age);
            case PYRO_LOWRUN -> LOW.at(age).sway(0, Beats.wave(age, 7, 3), Beats.wave(age, 7, 3), 0, 0);
            case PYRO_THROWN -> THROW.at(age);
            case PYRO_RUNAWAY -> RUNAWAY.at(age).sway(Beats.wave(age, 1.9F, 1.5 * Beats.between(age, 0, BURSTS)), 0, 0, 0, 0);
            case PYRO_PUFFED -> PUFFED.at(age).sway(Beats.wave(age, 13, 5) * Beats.settled(age, BENT), 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
