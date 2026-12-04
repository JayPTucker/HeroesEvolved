package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How an empath moves: feels first, then echoes. Everything starts at the heart (a hand there, the body drawn in over
 * it) and then opens toward the other person half a beat late, leaning in to them, and settles into a hint of the
 * borrowed power's wider stance. Three families: reaching for someone (touch, absorb, lash, every voice at once), the
 * heart (sense, calm, shift) and opening to everyone (surge, open, the awakening). The arms are in
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's
 * references/shapes.md.
 */
public final class MimicMotion {
    /** A hand laid on someone (or both reaching for them) has arrived by here. */
    public static final float REACHED = 3;
    /** Absorb: still reaching until here, then drawn in to the chest by here. */
    public static final float HOLDING = 5, PULLED = 13;
    /** A shift: drawn in to the heart by here, then opened out by here as the new power answers. */
    public static final float DRAWN = 5, OPENED = 10;
    /** The lash: the lead hand drawn to the heart until here, thrown at the foe by here, back from here to here. */
    public static final float COCKED = 1, LASHED = 3, LASH_BACK = 7, LASH_DONE = 12;
    /** The surge: flung open by here, and pushed out once more on each heartbeat (at these ticks). */
    public static final float SURGED = 4, BEAT_ONE = 4, BEAT_TWO = 10;
    /** Calm: the open hand has pressed all the way down by here. */
    public static final float PRESSED = 20;
    /** Sense: settled into listening by here. */
    public static final float SETTLED = 5;
    /** Opening to everyone: the hands at the heart until here, opened wide by here. */
    public static final float GATHERED = 3, SPREAD = 7;
    /** Every voice at once: clasped at the heart until here, driven out at the foes by here, back from here to here. */
    public static final float CLASPED = 2, LOOSED = 4, ALL_BACK = 8, ALL_DONE = 12;
    /** The awakening: hunched over the heart under everyone's feelings until here (its charge, in ticks), then opened. */
    public static final int AWAKENED = 50;
    /** ...half a beat late: still folded for this long after the charge ends. */
    public static final float LATE = 1;

    // Reaching for someone: lean in to them, the other hand kept at the heart.

    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(4, -6, 0).stand(1.5, -4, 1.5, 3))
            .to(REACHED, BodyPose.torso(14, 16, 3).hips(0, .9).stand(1, -6, 1, 5).head(0, .1).aim(1, 0), Ease.SMOOTH);

    private static final Beats ABSORB = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.5, -4, 1.5, 3))
            .to(REACHED, BodyPose.torso(16, 0, 0).hips(0, .9).stand(1, -6, 1, 5).head(0, .1).aim(1, 1), Ease.SMOOTH)
            .hold(HOLDING)
            .to(PULLED, BodyPose.torso(22, 0, 0).hips(0, -.6).stand(2, -3.5, 2, 3).head(16, .4), Ease.SMOOTH);

    /** The lead hand drawn in to the heart, then thrown open at the foe like a whip's crack. */
    private static final Beats LASH = Beats
            .from(BodyPose.torso(10, -20, -4).hips(-.3, -.3).stand(1.5, -5, 1.5, 4).head(6, .2))
            .hold(COCKED)
            .to(LASHED, BodyPose.torso(12, 26, 5).hips(.2, 1).stand(1, -6.5, 1, 5).head(-4, .1).aim(1, 0), Ease.SNAP)
            .hold(LASH_BACK)
            .to(LASH_DONE, BodyPose.torso(4, 6, 0).stand(1.5, -4.5, 1.5, 3.5), Ease.SMOOTH);

    /** Every voice at once: both hands clasped at the heart, then driven out at the foes with the hips behind them. */
    private static final Beats ALL = Beats
            .from(BodyPose.torso(12, 0, 0).hips(0, -.4).stand(1.5, -4.5, 1.5, 3.5).head(8, .3))
            .hold(CLASPED)
            .to(LOOSED, BodyPose.torso(7, 0, 0).hips(0, 1.6).stand(.8, -4.5, .8, 3.8).head(-8, 0).aim(1, 1), Ease.DRIVE)
            .hold(ALL_BACK)
            .to(ALL_DONE, BodyPose.torso(2, 0, 0).stand(1.5, -4, 1.5, 3), Ease.SMOOTH);

    // The heart: a hand on it, quiet, listening.

    /** Drawn in over the heart as the old power goes, then opened out into a wider stance as the new one answers. */
    private static final Beats SHIFT = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2, -4, 2, 3))
            .to(DRAWN, BodyPose.torso(20, -12, -4).hips(0, -.4).stand(1.5, -3.5, 1.5, 3).head(14, .4), Ease.SMOOTH)
            .hold(DRAWN + LATE)
            .to(OPENED, BodyPose.torso(-8, 10, 4).hips(.3, .5).stand(3, -5, 2.5, 4.5).head(-6, .1), Ease.SMOOTH);

    /** Sinking a little as the open hand presses the room down, the head bowed over the heart. */
    private static final Beats CALM = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2, -3.5, 2, 3).head(4, .2))
            .to(PRESSED, BodyPose.torso(14, 6, 2).hips(0, -.3).stand(3, -3.5, 3, 3).head(12, .3), Ease.SMOOTH);

    /** Leaning a little to one side, head tipped, still: listening for what everyone near feels. */
    private static final Beats SENSE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(SETTLED, BodyPose.torso(6, -8, -6).stand(2, -3.5, 2, 3).head(6, .1), Ease.SMOOTH);

    // Opening to everyone: drawn in, then thrown open, chest up.

    /** Both arms flung wide, chest up, and pushed out once more on each heartbeat. */
    private static final Beats SURGE = Beats
            .from(BodyPose.torso(14, 0, 0).stand(2, -3.5, 2, 3).head(10, .3))
            .to(SURGED, BodyPose.torso(-14, 0, 0).hips(0, .3).lift(.6).stand(3, -3, 3, 3).head(-10, 0), Ease.SNAP);

    /** Opened to everyone at once (a Chorus, the Ultimates): gathered at the heart, then opened wide, half a beat late. */
    private static final Beats OPEN = Beats
            .from(BodyPose.torso(12, 0, 0).stand(1.5, -3.5, 1.5, 3).head(10, .3))
            .hold(GATHERED)
            .to(SPREAD, BodyPose.torso(-14, 0, 0).hips(0, .3).lift(.6).stand(2.5, -3, 2.5, 3).head(-10, 0), Ease.SMOOTH);

    /**
     * The first time: hunched over the heart as everyone's feelings pour in, shaking harder and the head turning from
     * one of them to the next; then, half a beat late, thrown open as it echoes them all back, and held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5))
            .hold(AWAKENED + LATE)
            .to(AWAKENED + LATE + 3, BodyPose.torso(-20, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-14, 0), Ease.SNAP);

    private MimicMotion() {}

    /** One heartbeat's push, at full strength on the beat and gone three ticks either side. */
    public static float heartbeat(float age) {
        return Math.max(0, 1 - Math.abs(age - BEAT_ONE) / 3F) + Math.max(0, 1 - Math.abs(age - BEAT_TWO) / 3F);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case MIMIC_TOUCH -> TOUCH.at(age);
            case MIMIC_ABSORB -> ABSORB.at(age);
            case MIMIC_LASH -> LASH.at(age);
            case MIMIC_ALL -> ALL.at(age);
            case MIMIC_SHIFT -> SHIFT.at(age);
            // Breathing slowly, the one held shape of theirs that does.
            case MIMIC_CALM -> CALM.at(age).sway(Beats.wave(age, 21, 1.5) * Beats.settled(age, 2), 0, 0, 0, 0);
            case MIMIC_SENSE -> SENSE.at(age).sway(0, 0, Beats.wave(age, 40, 1.5) * Beats.settled(age, SETTLED), 0, 0);
            case MIMIC_SURGE -> SURGE.at(age).sway(-4 * heartbeat(age), 0, 0, 0, .3 * heartbeat(age));
            case MIMIC_OPEN -> OPEN.at(age);
            case MIMIC_AWAKEN -> {
                if (age >= AWAKENED + LATE) yield AWAKEN.at(age);
                float build = Beats.between(age, 0, AWAKENED);
                double shake = (.3 + 1.5 * build) * Beats.settled(age, 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 1.8F, shake), Beats.wave(age, 24, 10) * Beats.settled(age, 0),
                        Beats.wave(age, 2.6F, shake * .6), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
