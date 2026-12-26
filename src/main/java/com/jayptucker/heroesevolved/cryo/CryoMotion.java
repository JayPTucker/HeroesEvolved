package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a cryokinetic's body moves: a skater. Long lines, a slow turn away with a trailing leg, one sweep through, then
 * perfectly still on the last shape: her holds never breathe (only the awakening shivers). Four families: ice that keeps
 * the moment (breath, crack, turn, toe-pick; their arms are in {@code CryoPoses}), the edge
 * (jab, cross, uppercut, a palm on the ground, the spin and the skate), forging in the hands (lance, sculpt, loom,
 * weave, whiteout) and closing the cold round something (prison, snap, shatter, guard, shelter, stars). Her arms are in
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's
 * references/shapes.md.
 */
public final class CryoMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.2F;
    /** The lance: drawn back by here, held, and thrown on the tick the server lets it go. */
    public static final float DRAWN = 10, THROWN = FrostWheel.FORGE;
    /** Flash Freeze: hands pulled up by here, snapped down by here. */
    public static final float PULLED = 4, SNAPPED = 8;
    /** Absolute Zero's whiteout has risen by here. */
    public static final float ROSE = 35;
    /** Her awakening: hunched round the cold until here (the awakening's charge, in ticks), then thrown open. */
    public static final int AWAKENED = 60;

    // The edge: a slow turn away, one line through, then still.

    /** The rear hand thrown along the look: the whole line of the body behind it. */
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(12, 30, 5).hips(0, .8).stand(.5, -5.5, 1.5, 6.5).aim(1, 0))
            .hold(ARRIVED)
            .to(8, BodyPose.torso(4, 12, 1).stand(1, -5, 1, 5).aim(1, 0), Ease.SMOOTH);


    /** Both palms pressed to the ice: down on one long lunge, head up, still while the frost spreads. */
    private static final Beats GROUND = Beats
            .from(BodyPose.torso(20, 20, 6).stand(1.5, -6, 2, 6))
            .to(1.5F, BodyPose.torso(62, 30, 12).stand(1.5, -8, 2.5, 8).head(-22, .1).aim(1, 1), Ease.SNAP)
            .hold(10)
            .to(14, BodyPose.torso(8, 10, 0).stand(1.5, -5, 1.5, 4), Ease.SMOOTH);

    /** Turned once on the strip (the turn itself is the renderer's): arched back, arms out. The legs are the glide's. */
    private static final BodyPose SPIN = BodyPose.torso(-10, 0, 0).head(-8, .1);

    /** A skater's push: low, leaning into the glide. The legs are the glide's. */
    private static final BodyPose SURF = BodyPose.torso(22, -16, -6).head(-18, .15);

    // Forging in the hands.

    /** Drawn back and turned away while the lance grows, then thrown through on the tick it leaves. */
    private static final Beats LANCE = Beats
            .from(BodyPose.torso(2, -8, -2).stand(1.5, -5, 1.5, 4).aim(0, 1))
            .to(DRAWN, BodyPose.torso(-6, -34, -8).hips(0, -1).stand(1.5, -6, 1.5, 5).aim(0, 1), Ease.SMOOTH)
            .hold(THROWN - 1)
            .to(THROWN + .5F, BodyPose.torso(18, 32, 6).hips(0, 1.4).stand(.5, -7, 1.5, 6.5).aim(1, 1), Ease.DRIVE)
            .to(THROWN + 8, BodyPose.torso(8, 16, 2).stand(1, -5, 1, 4).aim(1, 1), Ease.SMOOTH);

    /** Bent over the ice taking shape, then drawn up with it. */
    private static final Beats SCULPT = Beats
            .from(BodyPose.torso(14, 0, 0).stand(2, -3, 2, 3).head(10, .3))
            .to(18, BodyPose.torso(-6, 0, 0).lift(.6).stand(2, -3, 2, 3).head(-6, .1), Ease.SMOOTH);

    /** Weaving the icicles overhead: the shoulders turn with the hands, the feet stay. */
    private static final BodyPose LOOM = BodyPose.torso(10, 0, 0).stand(2, -4, 2, 3);

    /** Both palms on the stream, leaning into it, and no more motion than the stream has. */
    private static final Beats WEAVE = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.5, -5, 1.5, 4).aim(1, 1))
            .to(3, BodyPose.torso(20, 9, 2).hips(0, .6).stand(1.5, -7.5, 1.5, 7).aim(1, 1), Ease.SMOOTH);

    /** Rising onto the toes as the whiteout rises, chest open to it. */
    private static final Beats WHITEOUT = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2.5, -3, 2.5, 3))
            .to(ROSE, BodyPose.torso(-16, 0, 0).lift(1).stand(3.5, -3, 3.5, 3).head(-14, 0), Ease.SMOOTH);

    // Closing the cold round something.

    /** Both hands closing on the foe: leaning in over them until the ice is shut. */
    private static final Beats PRISON = Beats
            .from(BodyPose.torso(2, 6, 0).stand(1.5, -4, 1.5, 3).aim(1, 1))
            .to(14, BodyPose.torso(16, 14, 3).hips(0, .8).stand(1.5, -6, 1.5, 5).aim(1, 1), Ease.SMOOTH);

    /** Hands drawn up, then snapped down: the whole body drops with them and stays down. */
    private static final Beats SNAP = Beats
            .from(BodyPose.torso(0, 0, 0).stand(2.5, -3, 2.5, 3))
            .to(PULLED, BodyPose.torso(-10, 0, 0).lift(.8).stand(2.5, -3, 2.5, 3).head(-8, 0), Ease.SMOOTH)
            .to(SNAPPED, BodyPose.torso(22, 0, 0).stand(3.5, -4, 3.5, 4).head(10, .3), Ease.SNAP);

    /** The armour bursting outward: thrown open on the hit, then still. */
    private static final Beats SHATTER = Beats
            .from(BodyPose.torso(8, 0, 0).stand(2, -3, 2, 3))
            .to(ARRIVED, BodyPose.torso(-14, 0, 0).stand(2.5, -3, 2.5, 3).head(-8, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-4, 0, 0).stand(2.5, -3, 2.5, 3), Ease.SMOOTH);

    /** Folded behind crossed forearms while the plates form, then opened out wearing them. */
    private static final Beats GUARD = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2.5, -3, 2.5, 3))
            .to(8, BodyPose.torso(20, 0, 0).stand(3, -4, 3, 4).head(10, .3), Ease.SMOOTH)
            .to(16, BodyPose.torso(-8, 0, 0).stand(3, -3, 3, 3).head(-6, 0), Ease.SMOOTH);

    /** Bent low over the one she shelters, cradling them. */
    private static final Beats SHELTER = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2, -3, 2, 3))
            .to(12, BodyPose.torso(24, 0, 0).stand(3, -5, 3, 5).head(14, .4), Ease.SMOOTH);

    /** Hands opened up and out as the stars fan above her, rising onto the toes. */
    private static final Beats STARS = Beats
            .from(BodyPose.torso(2, 0, 0).stand(2, -3, 2, 3).aim(1, 1))
            .to(14, BodyPose.torso(-12, 0, 0).lift(.6).stand(2.5, -3, 2.5, 3).head(-10, .1).aim(1, 1), Ease.SMOOTH);

    /**
     * Her first cold: hunched and hugging herself, shivering harder and harder as the frost climbs; then thrown open
     * all at once, arms flung low and wide as the dome breaks out of her, and frozen still on that shape.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5))
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-18, 0, 0).hips(0, .4).stand(3, -3, 3, 3).head(-14, 0), Ease.SNAP);

    // Ice keeps the moment: the breath, the crack, the turn, the toe-pick. All at once, and then nothing.

    /** The breath: two fingers are out by here, still until here, and down by here. */
    public static final float POINTED = 1.8F, BREATHED = 10, BREATH_DONE = 16;
    /** The crack: a knuckle drawn back by here, and through. */
    public static final float COCKED = 1.4F, KNOCKED = 3, CRACK_DONE = 10;
    /** The turn: both hands on it, and round by here. */
    public static final float SWUNG = 7, TURN_DONE = 17;
    /** The toe-pick: stopped dead by here, and stands until here. */
    public static final float STOPPED = 1.6F, STANDS = 9, TOE_DONE = 15;

    /** Shoulders up, chin down, one hip pushed at them. */
    private static final Beats BREATH = Beats
            .from(BodyPose.torso(-4, -22, -3).lift(.5).stand(1.5, -4, 1.5, 4).aim(1, 0))
            .to(POINTED, BodyPose.torso(9, 24, 3).hips(0, .9).stand(1, -6, 1.5, 6).head(8, .1).aim(1, 0), Ease.SNAP)
            .hold(BREATHED)
            .to(BREATH_DONE, BodyPose.torso(2, 6, 0).stand(1, -3, 1, 3), Ease.SMOOTH);
    /** Hardly a move at all. You don't hit ice hard: you hit it in the right place. */
    private static final Beats CRACK = Beats
            .from(BodyPose.torso(0, 0, 0).stand(1, -3, 1, 3).aim(1, 0))
            .to(COCKED, BodyPose.torso(-2, -16, -2).stand(1, -4, 1.5, 4).aim(1, 0), Ease.SMOOTH)
            .to(KNOCKED, BodyPose.torso(8, 20, 3).hips(0, .5).stand(1, -5.5, 1.5, 5.5).aim(1, 0), Ease.SNAP)
            .hold(KNOCKED + 2)
            .to(CRACK_DONE, BodyPose.torso(2, 6, 0).stand(1, -3, 1, 3), Ease.SMOOTH);
    /** Low against it, and round from the heels. */
    private static final Beats TURN = Beats
            .from(BodyPose.torso(16, -34, -4).stand(2.5, -5, 2.5, 4))
            .to(SWUNG, BodyPose.torso(14, 40, 5).hips(0, .6).stand(3, 4, 3, -5), Ease.DRIVE)
            .hold(SWUNG + 4)
            .to(TURN_DONE, BodyPose.torso(2, 8, 0).stand(1.5, -3, 1.5, 3), Ease.SMOOTH);
    /** Everything that was moving goes into the hand: bolt upright on one toe. */
    private static final Beats TOEPICK = Beats
            .from(BodyPose.torso(20, -18, -5).stand(1, -6, 1, 6).aim(1, 0))
            .to(STOPPED, BodyPose.torso(-9, 14, 2).lift(1).stand(.5, -1.5, .5, 1).head(-4, 0).aim(1, 0), Ease.SNAP)
            .hold(STANDS)
            .to(TOE_DONE, BodyPose.torso(2, 6, 0).stand(1, -3, 1, 3), Ease.SMOOTH);

    private CryoMotion() {}

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case CRYO_CROSS -> CROSS.at(age);
            case CRYO_JAB -> CROSS.at(age).mirrored();
            case CRYO_GROUND -> GROUND.at(age);
            case CRYO_SPIN -> SPIN;
            case CRYO_SURF -> SURF;
            case CRYO_LANCE -> LANCE.at(age);
            case CRYO_SCULPT -> SCULPT.at(age);
            // The one hold that moves: the shoulders turn with the weaving hands, like a skater's edge.
            case CRYO_LOOM -> LOOM.sway(0, 6 * Math.sin(age * .45), 0, 0, 0);
            case CRYO_WEAVE -> WEAVE.at(age);
            case CRYO_WHITEOUT -> WHITEOUT.at(age);
            case CRYO_PRISON -> PRISON.at(age);
            case CRYO_SNAP -> SNAP.at(age);
            case CRYO_SHATTER -> SHATTER.at(age);
            case CRYO_GUARD -> GUARD.at(age);
            case CRYO_SHELTER -> SHELTER.at(age);
            case CRYO_STARS -> STARS.at(age);
            // Shivering harder as the cold climbs, then perfectly still.
            case CRYO_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3, .3 + 1.4 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, 0, 0, 0);
            case CRYO_BREATH -> BREATH.at(age);
            case CRYO_CRACK -> CRACK.at(age);
            case CRYO_TURN -> TURN.at(age);
            case CRYO_TOEPICK -> TOEPICK.at(age);
            default -> BodyPose.NONE;
        };
    }
}
