package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a sonic's body moves: a singer, whose sound comes from the chest. A breath lifts the ribs, the chest opens and the
 * head comes up as the voice goes out, and she leans into the sound and rides its pulses. She stands tall on a narrow,
 * singer's stance where Quake lunges low on a wide one, and her voice can throw her back. Her arms are in
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below; the voice leaves the mouth the body
 * carries ({@link SonicGeometry#mouth}). How to design one is in the animation skill.
 *
 * <p>Every move acts on the key press, so none winds up: the voice is already out and the drama is in what it does to her
 * after. The gestures fall into four families that share a shape and differ in degree: the loud voice (Cry, Scream,
 * Howl, Crescendo, Sing), the quiet head (Cup, Listen, Hum, Hush), the hand (Pluck, Snap, Clench, Conduct) and the whole
 * body (Wall, Shove, Vault, Dive).
 */
public final class SonicMotion {
    /** A cry: out until here, thrown back by her own voice by here, steady by here. */
    public static final float VOICE = 1.2F, THROWN = 3, STEADY = 7;
    /** A held scream rides a pulse this many ticks long, and the body trembles this fast under it. */
    public static final float PULSE = 5, TREMOR = 1.3F;
    /** The Crescendo builds for this long, then everything goes out. */
    public static final float BUILT = SonicService.CRESCENDO_TICKS, OUT = 1.5F;
    /** A hand-led move: the hand arrives here. */
    public static final float FLICKED = 1;
    /** A shove: drawn in until here, driven home by here. */
    public static final float DRAWN = .5F, DRIVEN = 2;
    /** The conductor: hands up by here, then a downbeat every {@code BEAT} ticks until {@code LAST_BEAT}. */
    public static final float RAISED = 4, BEAT = 4, LAST_BEAT = 20;
    /** Her song sways this slowly. */
    public static final float SWAY = 25;

    /** The narrow stance a singer stands on: one foot a little ahead. */
    private static BodyPose singer(double fold, double turn, double tilt) {
        return BodyPose.torso(fold, turn, tilt).stand(.5, -2.5, .5, 2.5);
    }

    // The loud voice: the chest drives the sound out and the head comes up; then it acts on her.

    private static final Beats CRY = Beats
            .from(BodyPose.torso(9, 6, 0).hips(0, 1).stand(.5, -3, .5, 3).head(-10, 0))
            .hold(VOICE)
            .to(THROWN, BodyPose.torso(-12, 2, 0).hips(0, -1.2).stand(.5, -3.5, .5, 2).head(-4, 0), Ease.SNAP)
            .to(STEADY, BodyPose.torso(3, 3, 0).hips(0, -.3).stand(.5, -3, .5, 2.5).head(0, 0), Ease.SMOOTH);

    private static final Beats SCREAM = Beats
            .from(BodyPose.torso(6, 4, 0).hips(0, .5).stand(1.2, -4, 1.2, 3).head(-8, 0))
            .to(4, BodyPose.torso(14, 5, 0).hips(0, 1.2).stand(1.5, -4.5, 1.5, 3.5).head(-12, 0), Ease.SMOOTH);

    private static final Beats HOWL = Beats
            .from(BodyPose.torso(-8, 0, 0).stand(2.5, -3, 2.5, 3).head(-16, 0))
            .hold(1.5F)
            .to(8, BodyPose.torso(-4, 0, 0).stand(2.5, -3, 2.5, 3).head(-10, 0), Ease.SMOOTH);

    /** A breath in that lifts the chest, then curling round the sound and sinking lower as it builds. */
    private static final Beats GATHER = Beats
            .from(singer(-8, 0, 0).head(4, 0))
            .to(8, BodyPose.torso(-4, 0, 0).hips(0, -.5).stand(1.5, -3, 1.5, 3).head(6, 0), Ease.SMOOTH)
            .to(BUILT, BodyPose.torso(16, 0, 0).hips(0, -1).stand(3, -4, 3, 3.5).head(10, 0), Ease.SMOOTH);

    /** Everything goes out at once: thrown open and arched, head back; then spent. */
    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(-16, 0, 0).hips(0, .5).stand(1.5, -3.5, 1.5, 3).head(-14, 0))
            .hold(OUT)
            .to(5, BodyPose.torso(-6, 0, 0).stand(1.5, -3.5, 1.5, 3).head(-6, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(4, 0, 0).stand(1, -3, 1, 2.5).head(2, 0), Ease.SMOOTH);

    /** Her awakening: the noise builds until here (the awakening's charge, in ticks), then the first scream. */
    public static final int AWAKENED = 45;

    /** Hunched round her ears as the world gets too loud; then thrown open by her own first scream. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1, -2, 1, 2).head(10, .3))
            .to(AWAKENED - 4, BodyPose.torso(26, 0, 0).hips(0, -.5).stand(2, -3, 2, 3).head(20, .4), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 1.5F, BodyPose.torso(-17, 0, 0).hips(0, .5).stand(2, -3.5, 2, 3).head(-16, 0), Ease.SNAP)
            .to(AWAKENED + 10, BodyPose.torso(-6, 0, 0).stand(2, -3.5, 2, 3).head(-8, 0), Ease.SMOOTH)
            .to(AWAKENED + 25, BodyPose.torso(6, 0, 0).stand(1.5, -3, 1.5, 2.5).head(4, 0), Ease.SMOOTH);

    private static final Beats SING = Beats
            .from(singer(-4, 0, 0).head(-4, 0))
            .to(5, singer(-9, 0, 0).head(-10, 0), Ease.SMOOTH);

    // The quiet head: small, exact, and still.

    /** Leaning in after the one point the whole voice goes through. */
    private static final Beats CUP = Beats
            .from(BodyPose.torso(10, -14, 0).hips(0, 1).stand(.5, -3.5, .5, 3.5).head(-4, 0))
            .hold(VOICE)
            .to(4, BodyPose.torso(13, -10, 0).hips(0, 1.2).stand(.5, -4, .5, 3.8).head(-6, 0), Ease.SNAP)
            .to(10, BodyPose.torso(6, -6, 0).hips(0, .5).stand(.5, -3.5, .5, 3).head(-2, 0), Ease.SMOOTH);

    /** The head and shoulders tip toward the listening ear, the weight onto that foot. */
    private static final Beats LISTEN = Beats
            .from(BodyPose.torso(2, -6, 4).hips(.6, 0).stand(.3, 0, .3, 0).head(6, 0))
            .to(5, BodyPose.torso(4, -14, 8).hips(1.2, 0).stand(.3, 0, .3, 0).head(10, 0), Ease.SMOOTH);

    private static final Beats HUM = Beats
            .from(BodyPose.torso(6, 0, 0).stand(.8, -2.5, .8, 2.5).head(8, 0))
            .to(4, BodyPose.torso(10, 0, 0).hips(0, -.3).stand(1, -2.5, 1, 2.5).head(12, 0), Ease.SMOOTH);

    private static final Beats HUSH = Beats
            .from(BodyPose.torso(4, -8, 0).head(4, 0))
            .to(4, BodyPose.torso(8, -10, 0).hips(0, .4).stand(.3, -2, .3, 2).head(6, 0), Ease.SMOOTH);

    // The hand: the shoulder snaps with it and the body follows through.

    private static final Beats PLUCK = Beats
            .from(BodyPose.torso(2, 14, 4).hips(.4, .6).stand(.5, -3, .5, 3).aim(1, 0))
            .hold(FLICKED)
            .to(4, BodyPose.torso(-4, -4, 0).hips(0, -.3).stand(.5, -3, .5, 3).head(-2, 0).aim(1, 0), Ease.SNAP)
            .to(9, BodyPose.torso(1, 4, 0).stand(.5, -3, .5, 3).aim(1, 0), Ease.SMOOTH);

    private static final Beats SNAP = Beats
            .from(BodyPose.torso(-3, -6, 0).head(-2, 0).aim(1, 0))
            .to(FLICKED, BodyPose.torso(5, 14, 2).hips(0, .6).stand(.4, -2.5, .4, 2.5).aim(1, 0), Ease.DRIVE)
            .to(4, BodyPose.torso(6, 16, 2).hips(0, .8).stand(.4, -2.5, .4, 2.5).aim(1, 0), Ease.SNAP)
            .to(10, BodyPose.torso(2, 8, 0).stand(.4, -2.5, .4, 2.5).aim(1, 0), Ease.SMOOTH);

    /** The fist closes on the Note and she pulls back from it as it breaks. */
    private static final Beats CLENCH = Beats
            .from(BodyPose.torso(-4, -6, 0).hips(0, -.6).stand(.5, -3, .5, 2.5).aim(1, 0))
            .hold(1)
            .to(3, BodyPose.torso(-10, -14, -2).hips(0, -1.4).stand(.5, -3.5, .5, 2).head(-4, 0).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(-2, -6, 0).hips(0, -.5).stand(.5, -3, .5, 2.5).aim(1, 0), Ease.SMOOTH);

    /** Drawn up tall to conduct, then held there for the burst. Each downbeat is {@link #downbeat}. */
    private static final Beats CONDUCT = Beats
            .from(BodyPose.torso(-6, 0, 0).stand(.8, -2.5, .8, 2.5).head(-8, 0))
            .to(RAISED, BodyPose.torso(-10, 0, 0).stand(.8, -2.5, .8, 2.5).head(-12, 0), Ease.SMOOTH);

    // The whole body.

    private static final Beats WALL = Beats
            .from(BodyPose.torso(4, 0, 0).hips(0, .6).stand(1.2, -4, 1.2, 3).aim(1, 1))
            .hold(1)
            .to(4, BodyPose.torso(9, 0, 0).hips(0, 1).stand(1.4, -4.5, 1.4, 3.2).head(-2, 0).aim(1, 1), Ease.SMOOTH);

    /**
     * Weight back with the hands drawn in, then a short step and a shove from the chest, which stays upright with the
     * head up: Quake's palm is a long, low lunge.
     */
    private static final Beats SHOVE = Beats
            .from(BodyPose.torso(-4, 0, 0).hips(0, -.8).stand(.8, -3.5, .8, 2.5).aim(1, 1))
            .hold(DRAWN)
            .to(DRIVEN, BodyPose.torso(7, 0, 0).hips(0, 1.6).stand(.8, -4.5, .8, 3.8).head(-8, 0).aim(1, 1), Ease.DRIVE)
            .to(DRIVEN + 1, BodyPose.torso(8, 0, 0).hips(0, 1.8).stand(.8, -4.6, .8, 4).head(-9, 0).aim(1, 1), Ease.SNAP)
            .to(10, BodyPose.torso(3, 0, 0).hips(0, .5).stand(.8, -4, .8, 3).head(-2, 0).aim(1, 1), Ease.SMOOTH);

    /** Thrown up and away by the cry at the ground, chest first; tucked by the time she comes down. The legs are the fall's. */
    private static final Beats VAULT = Beats
            .from(BodyPose.torso(-18, 0, 0).head(-12, 0))
            .hold(2)
            .to(8, BodyPose.torso(8, 0, 0).head(6, 0), Ease.SMOOTH);

    /** Head first and streamlined, the chest leading the plunge. */
    private static final BodyPose DIVE = BodyPose.torso(22, 0, 0).head(-8, 0);

    private SonicMotion() {}

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SONIC_CRY -> CRY.at(age);
            // Leaning into it, riding each pulse of the voice, the whole body trembling with the force going out of it.
            case SONIC_SCREAM -> {
                float held = Beats.settled(age, 2);
                yield SCREAM.at(age).sway((Beats.wave(age, PULSE, 1.5) + Beats.wave(age, TREMOR, .9)) * held,
                        Beats.wave(age, TREMOR * 1.3F, .7) * held, Beats.wave(age, TREMOR * .85F, .6) * held, 0,
                        Beats.wave(age, PULSE, .3) * held);
            }
            case SONIC_HOWL -> HOWL.at(age).sway(Beats.wave(age, 3, 1.5) * Beats.settled(age, 1), 0, Beats.wave(age, 7, 1.5), 0, 0);
            case SONIC_GATHER -> {
                // The longer she holds it, the more it shakes her.
                float built = Beats.between(age, 0, BUILT);
                yield GATHER.at(age).sway(Beats.wave(age, 3, 1.4 * built), 0, Beats.wave(age, 5, .8 * built), 0, 0);
            }
            case SONIC_RELEASE -> RELEASE.at(age);
            // Her weight sways from foot to foot with the song, and she breathes with it.
            case SONIC_SING -> SING.at(age).sway(Beats.wave(age, SWAY * 2, 1.5), 0, Beats.wave(age, SWAY, 2) * Beats.settled(age, 1),
                    Beats.wave(age, SWAY, .8) * Beats.settled(age, 1), 0);
            case SONIC_CUP -> CUP.at(age);
            // Shaking harder as the noise builds, then still: the scream is out.
            case SONIC_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 2.6F, .3 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, 0, 0, 0);
            case SONIC_LISTEN -> LISTEN.at(age).sway(Beats.wave(age, 40, .8), 0, 0, 0, 0);
            case SONIC_HUM -> HUM.at(age).sway(Beats.wave(age, 18, 1.5), 0, 0, 0, 0);
            case SONIC_HUSH -> HUSH.at(age).sway(Beats.wave(age, 40, .6), 0, 0, 0, 0);
            case SONIC_PLUCK -> PLUCK.at(age);
            case SONIC_SNAP -> SNAP.at(age);
            case SONIC_CLENCH -> CLENCH.at(age);
            case SONIC_CONDUCT -> {
                float beat = downbeat(age);
                yield CONDUCT.at(age).sway(7 * beat, 0, 0, 0, .5 * beat);
            }
            case SONIC_WALL -> WALL.at(age).sway(Beats.wave(age - 4, 16, 1) * Beats.settled(age, 4), 0, 0, 0, 0);
            case SONIC_SHOVE -> SHOVE.at(age);
            case SONIC_VAULT -> VAULT.at(age);
            case SONIC_DIVE -> DIVE.sway(Beats.wave(age, 6, 1.2), 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }

    /** How far into a conductor's downbeat the hands are, 0 to 1 and back, once every {@link #BEAT} ticks. */
    public static float downbeat(float age) {
        if (age < RAISED || age > LAST_BEAT) return 0;
        return (float) Math.sin((age - RAISED) % BEAT / BEAT * Math.PI);
    }
}
