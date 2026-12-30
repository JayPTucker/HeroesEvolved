package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How somebody moves who hears everything a moment before anybody else does, and whose voice is a good deal bigger than they are. Four
 * families: <b>the breath</b>, before anything, the ribs up and the shoulders back; <b>the note</b>, out of the chest, the chin coming up
 * after it and the hands opening at their sides (they never point); <b>the push</b>, their own voice moves them, the heels slide, and they
 * lean into it; and <b>the hush</b>, small and still, a hand to the ear. Between times they keep time. Everything's on the key press, so a
 * breath is where a note starts, and not a wait before it. The arms are {@code client/SonicPoses}', on the same beats.
 */
public final class SonicMotion {
    /** The voice is all out by here; it's pushed them back as far as it's going to by here; they've got their feet again by here. */
    public static final float VOICE = 1.2F, PUSHED = 3.5F, STEADY = 9;
    /** A held scream comes in pulses this many ticks long. */
    public static final float PULSE = 5;
    /** Crescendo's built for this long. */
    public static final float BUILT = SonicGeometry.BUILD;
    /** A hand gets where it's going by here; a foot's down by here. */
    public static final float THERE = 1.5F, DOWN = 2;
    /** Hands up by here, then a beat every {@code BEAT} ticks until {@code LAST_BEAT}. */
    public static final float RAISED = 4, BEAT = 4, LAST_BEAT = 20;
    /** A song sways this slowly. */
    public static final float SWAY = 25;
    /** The awakening: hands over their ears for its charge (in ticks), and then the first note they ever sang. */
    public static final int AWAKENED = 45;

    private SonicMotion() {}

    /** Keeping time: loose, one hip out, the chin a little up. Where everything comes back to. */
    private static final BodyPose TIME = BodyPose.torso(0, 5, 3).hips(.6, 0).stand(.4, -1.5, .4, 1.8).head(-3, .3);
    /** All the breath they've got: the ribs up, the shoulders back. */
    private static final BodyPose BREATH = BodyPose.torso(-13, 0, 0).hips(0, -.4).lift(.5).stand(.3, -2, .3, 2.5).head(4, 0);

    // ---- The note
    /** Out of the ribs, and then it shoves them back on their heels. */
    private static final Beats CRY = Beats
            .from(BREATH)
            .to(VOICE, BodyPose.torso(17, -8, 0).hips(0, 1.8).stand(1.2, 4, 1.2, -3).head(-20, 0), Ease.SNAP)
            .to(PUSHED, BodyPose.torso(-9, -4, 0).hips(0, -2.2).stand(1, 3.5, 1.8, -3.5).head(-6, 0), Ease.SMOOTH)
            .to(STEADY, TIME, Ease.SMOOTH);
    /** The same with both feet nailed down: the sound goes, and they don't. */
    private static final Beats BRACED = Beats
            .from(BodyPose.torso(-15, 0, 0).hips(0, -.8).stand(2, -4, 2, 4).head(6, 0))
            .to(VOICE, BodyPose.torso(24, 0, 0).hips(0, 1.6).stand(3.2, 5, 3.2, -4.5).head(-28, 0), Ease.SNAP)
            .hold(5)
            .to(12, TIME, Ease.SMOOTH);
    /** Sung on in front of them as they run: the chest goes first. */
    private static final Beats AHEAD = Beats
            .from(BodyPose.torso(-8, 0, 0).head(2, 0))
            .to(VOICE, BodyPose.torso(-17, 9, 0).hips(0, 1).head(-14, 0), Ease.SNAP)
            .to(5, BodyPose.torso(-5, 4, 0).head(-6, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(4, 0, 0), Ease.SMOOTH);
    /** Nose to nose, and right in it. */
    private static final Beats FACE = Beats
            .from(BodyPose.torso(-10, 22, 6).hips(.4, -.6).stand(1, -3, 1, 3).head(2, .1))
            .to(VOICE, BodyPose.torso(33, -12, -4).hips(0, 3).stand(2, 6, 1.6, -4.5).head(-34, 0), Ease.DRIVE)
            .hold(5)
            .to(14, TIME, Ease.SMOOTH);
    /** The fighting's last word. */
    private static final Beats SHOUT = Beats
            .from(BodyPose.torso(-16, 14, 3).hips(0, -1).stand(1.4, -3.5, 1.4, 3.5).head(6, .1))
            .to(VOICE, BodyPose.torso(28, -10, 0).hips(0, 2.6).stand(2.2, 5.5, 2, -4.5).head(-30, 0), Ease.SNAP)
            .to(5, BodyPose.torso(20, -8, 0).hips(0, 1.6).stand(2, 5, 2, -4.5).head(-22, 0), Ease.SMOOTH)
            .to(14, TIME, Ease.SMOOTH);
    /** Leaning in after the one thin note the whole of it's gone into. */
    private static final Beats CUP = Beats
            .from(BodyPose.torso(-8, 10, 0).hips(0, -.5).stand(.6, -3, .6, 3).head(4, .1))
            .to(VOICE, BodyPose.torso(20, -4, 0).hips(0, 2).stand(1, 4.5, 1.2, -4).head(-18, 0), Ease.SNAP)
            .hold(5)
            .to(13, TIME, Ease.SMOOTH);
    /** Low, wide, and ugly. */
    private static final Beats HOWL = Beats
            .from(BodyPose.torso(-12, 0, 6).stand(1.5, -3, 1.5, 3).head(6, 0))
            .to(2, BodyPose.torso(26, 0, -6).hips(0, .4).stand(4, -3.5, 4, 4).head(-36, 0), Ease.SNAP)
            .hold(8)
            .to(15, TIME, Ease.SMOOTH);
    /** Every one of them, again: opened right out, and up on their toes. */
    private static final Beats ENCORE = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -.6).stand(3, -3, 3, 3).head(14, 0))
            .to(5, BodyPose.torso(26, 0, 0).hips(0, -.8).stand(3.6, -3, 3.6, 3).head(18, 0), Ease.SMOOTH)
            .to(7, BodyPose.torso(-22, 0, 0).hips(0, 1).lift(1).stand(.2, -3.5, .2, 3.5).head(-20, 0), Ease.SNAP)
            .hold(12)
            .to(22, TIME, Ease.SMOOTH);
    /** Everything goes out at once: arched, the head right back; and then there's nothing left in them. */
    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(20, 0, 0).hips(0, -1).stand(3, -4, 3, 3.5).head(12, 0))
            .to(1.5F, BodyPose.torso(-22, 0, 0).hips(0, 1.4).stand(1.4, 3.5, 1.4, -3.5).head(-18, 0), Ease.SNAP)
            .to(5, BodyPose.torso(-16, 0, 0).hips(0, -.6).stand(1.4, 3.5, 1.8, -3.5).head(-12, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(9, 0, 3).hips(.4, -.4).stand(1.2, 2, 1.2, -2).head(8, 0), Ease.SMOOTH)
            .to(18, TIME, Ease.SMOOTH);
    private static final Beats SING = Beats
            .from(BREATH)
            .to(5, BodyPose.torso(-10, 0, 0).hips(0, .3).stand(.5, -2.5, .5, 2.5).head(-11, 0), Ease.SMOOTH);

    // ---- The breath, and the push
    /** In, and in, and in, folding up round it. */
    private static final Beats GATHER = Beats
            .from(BodyPose.torso(-6, 0, 0).head(2, 0))
            .to(6, BodyPose.torso(-15, 0, 0).hips(0, -.6).lift(.6).stand(.8, -3, .8, 3).head(4, 0), Ease.SMOOTH)
            .to(BUILT, BodyPose.torso(21, 0, 0).hips(0, -1).stand(3.6, -4, 3.6, 4).head(8, 0), Ease.SMOOTH);
    /** Leaning into it, one foot behind, being slowly pushed over. */
    private static final Beats SCREAM = Beats
            .from(BodyPose.torso(10, -6, 0).hips(0, 1).stand(1.4, 4, 1.4, -4).head(-14, 0))
            .to(4, BodyPose.torso(22, -10, 0).hips(0, 1.6).stand(2.2, 4.5, 2.6, -5).head(-24, 0), Ease.SMOOTH);
    /** Straight down between their own feet, and off they go. */
    private static final Beats VAULT = Beats
            .from(BodyPose.torso(34, 0, 0).hips(0, -.6).head(10, 0))
            .to(2, BodyPose.torso(-14, 8, 0).hips(0, 1.6).head(20, 0), Ease.SNAP)
            .to(8, BodyPose.torso(-6, 4, 4).hips(0, .6).head(10, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(6, 0, 0).head(6, 0), Ease.SMOOTH);
    /** Head first after their own voice. */
    private static final Beats DIVE = Beats
            .from(BodyPose.torso(16, 0, 0).head(4, 0))
            .to(4, BodyPose.torso(46, 0, 0).hips(0, -1).head(-14, 0), Ease.SMOOTH);
    private static final Beats LANDED = Beats
            .from(BodyPose.torso(36, 0, 0).hips(0, -.8).stand(4, -2, 4, 2).head(-8, 0))
            .to(2, BodyPose.torso(52, -12, 0).hips(0, -1.4).stand(5.6, 2, 5.6, -3).head(-30, 0), Ease.SNAP)
            .hold(5)
            .to(14, TIME, Ease.SMOOTH);
    /** Palms flat to it, the heels already going. */
    private static final Beats WALL = Beats
            .from(BodyPose.torso(-10, 0, 0).hips(0, -.6).stand(1, -3, 1, 3).head(2, 0))
            .to(THERE, BodyPose.torso(10, 0, 0).hips(0, 1.6).stand(1.8, 4.5, 1.8, -4).head(-8, 0), Ease.SNAP)
            .to(8, BodyPose.torso(6, 0, 0).hips(0, .6).stand(1.6, 4, 1.8, -4).head(-6, 0), Ease.SMOOTH)
            .to(16, TIME, Ease.SMOOTH);
    /** From the back foot, all of it. */
    private static final Beats SHOVE = Beats
            .from(BodyPose.torso(-8, 16, 0).hips(0, -1.8).stand(2.2, -4, 2.2, 3.5).head(2, .1))
            .to(DOWN, BodyPose.torso(29, -6, 0).hips(0, 3.2).stand(2.4, 6, 2, -5).head(-22, 0), Ease.DRIVE)
            .hold(5)
            .to(12, TIME, Ease.SMOOTH);
    /** Both palms pressed down on nothing, until it holds. */
    private static final Beats PRESS = Beats
            .from(BodyPose.torso(-6, 0, 0).head(8, 0))
            .to(2, BodyPose.torso(24, 0, 0).hips(0, -1).stand(3, -2, 3, 2).head(10, 0), Ease.SNAP)
            .to(8, BodyPose.torso(14, 0, 0).hips(0, -.4).stand(2, -2, 2, 2).head(6, 0), Ease.SMOOTH)
            .to(14, TIME, Ease.SMOOTH);
    /** Side-on and low, letting it take them. */
    private static final Beats RIDE = Beats
            .from(BodyPose.torso(6, 30, 0).stand(2, 3, 2, -3).head(0, .1))
            .to(3, BodyPose.torso(14, 52, -8).hips(0, -.6).stand(3.8, 4.5, 3.8, -4.5).head(-4, .05), Ease.SNAP);
    /** One heel. */
    private static final Beats STAMP = Beats
            .from(BodyPose.torso(-10, -6, -6).hips(-.8, -.6).lift(.6).stand(0, 0, .8, -2).head(8, 0))
            .to(DOWN, BodyPose.torso(27, 8, 5).hips(.6, 2).stand(3, 4.5, 2.6, -3.5).head(-4, .1), Ease.DRIVE)
            .hold(5)
            .to(14, TIME, Ease.SMOOTH);

    // ---- A hand
    /** One of them turned up between finger and thumb, the ear going after it. */
    private static final Beats PLUCK = Beats
            .from(TIME)
            .to(THERE, BodyPose.torso(5, 14, 9).hips(.8, .8).stand(.6, 2.5, .8, -2).head(0, .3), Ease.SNAP)
            .to(12, TIME, Ease.SMOOTH);
    private static final Beats TURN = Beats
            .from(BodyPose.torso(3, -10, -5).head(0, .3))
            .to(THERE + .5F, BodyPose.torso(8, 22, 10).hips(.8, 1).stand(.8, 3, 1, -2.5).head(-2, .2), Ease.SNAP)
            .to(7, BodyPose.torso(4, 26, 12).hips(1, .6).stand(.8, 3, 1, -2.5).head(-2, .3), Ease.SMOOTH)
            .to(14, TIME, Ease.SMOOTH);
    /** All of them, from down here to up there. */
    private static final Beats TURN_UP = Beats
            .from(BodyPose.torso(18, 0, 0).hips(0, -.4).stand(2.4, -2.5, 2.4, 2.5).head(-6, 0))
            .to(4, BodyPose.torso(-13, 0, 0).hips(0, .6).lift(.8).stand(.2, -3, .2, 3).head(-12, 0), Ease.SNAP)
            .hold(8)
            .to(16, TIME, Ease.SMOOTH);
    /** On tiptoe, or off the ground altogether: up as high as they can reach. */
    private static final Beats HANG = Beats
            .from(BodyPose.torso(6, 0, 0).head(-4, 0))
            .to(THERE + .5F, BodyPose.torso(-10, -18, 14).hips(-.6, .4).head(-26, .1), Ease.SNAP)
            .to(8, BodyPose.torso(-6, -12, 9).head(-18, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(4, 0, 0), Ease.SMOOTH);
    /** Come on, you: over the shoulder. */
    private static final Beats SHOULDER = Beats
            .from(BodyPose.torso(8, -14, 0).head(0, .2))
            .to(2, BodyPose.torso(4, 28, 8).head(0, .7), Ease.SNAP)
            .to(12, BodyPose.torso(4, 0, 0), Ease.SMOOTH);
    /** Three fingers spread, given to somebody. */
    private static final Beats CHORD = Beats
            .from(BodyPose.torso(14, 0, 0).hips(0, -.4).stand(2.4, -2, 2.4, 2.5).head(6, 0))
            .to(4, BodyPose.torso(8, 10, 6).hips(.6, .4).stand(2, -2, 2, 2.5).head(-6, .3), Ease.SMOOTH)
            .hold(10)
            .to(18, TIME, Ease.SMOOTH);
    /** Rung like a bell with it, and it goes back where it came from. */
    private static final Beats ANSWER = Beats
            .from(BodyPose.torso(-10, 24, 0).hips(0, -1.4).stand(1.6, -3, 2, 3).head(0, .1))
            .to(2, BodyPose.torso(16, -20, 0).hips(0, 1.8).stand(1.6, 4.5, 1.6, -4).head(-14, 0), Ease.SNAP)
            .hold(4)
            .to(12, TIME, Ease.SMOOTH);
    /** Hands up, everybody watching, and then the beat ({@link #downbeat}). */
    private static final Beats CONDUCT = Beats
            .from(TIME)
            .to(RAISED, BodyPose.torso(-8, 0, 0).hips(0, .3).stand(.4, -2.5, .4, 2.5).head(-8, 0), Ease.SMOOTH);

    // ---- The hush
    /** The whole of them goes over to that ear. */
    private static final Beats LISTEN = Beats
            .from(TIME)
            .to(3, BodyPose.torso(6, 18, 13).hips(1.2, .2).stand(1.4, -1, .4, 2.5).head(6, .8), Ease.SMOOTH)
            .hold(10)
            .to(24, BodyPose.torso(2, 10, 7).hips(.8, 0).stand(.8, -1, .4, 2).head(2, .6), Ease.SMOOTH);
    private static final Beats LISTENING = Beats
            .from(TIME)
            .to(6, BodyPose.torso(3, 10, 9).hips(1, 0).stand(.8, -1, .4, 2).head(8, .8), Ease.SMOOTH);
    private static final Beats HUM = Beats
            .from(BodyPose.torso(2, 0, 0).stand(.6, -2, .6, 2.5).head(4, 0))
            .to(5, BodyPose.torso(10, 0, 0).hips(0, -.3).stand(1.4, -2, 1.4, 2.5).head(12, 0), Ease.SMOOTH);
    private static final Beats HUSH = Beats
            .from(TIME)
            .to(3, BodyPose.torso(13, 8, 4).hips(.2, .3).stand(2, -2, 2, 2.5).head(-6, .2), Ease.SMOOTH)
            .hold(16)
            .to(26, TIME, Ease.SMOOTH);
    /** On the balls of their feet, and nobody's any the wiser. */
    private static final Beats SOFT = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(13, 0, 4).hips(0, -.3).head(-8, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(3, 0, 0), Ease.SMOOTH);
    /** Heard it coming: the head goes, and the rest of them after it. */
    private static final Beats OFFBEAT = Beats
            .from(BodyPose.torso(-6, 24, 24).hips(2, -.5).stand(1.6, -2, .4, 3).head(4, .1))
            .to(2, BodyPose.torso(-10, 34, 32).hips(3, -.8).stand(2.6, -2, .4, 3.5).head(8, .1), Ease.SNAP)
            .to(10, TIME, Ease.SMOOTH);
    /** A hand at the throat, bent over it, and there's nothing there. */
    private static final Beats HOARSE = Beats
            .from(BodyPose.torso(8, 0, 0).head(6, 0))
            .to(5, BodyPose.torso(26, 4, 6).hips(.4, -.6).stand(2.6, -2, 2.6, 2.5).head(16, .2), Ease.SMOOTH);

    // ---- Call and Answer
    /** Rocked in after both hands. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-6, 0, -5).hips(0, .4).stand(.8, -2, .8, 2).head(2, 0))
            .to(THERE, BodyPose.torso(15, 0, 6).hips(.3, 2.4).stand(1, 4.5, 1, -3.5).head(-8, 0), Ease.SNAP)
            .to(4, BodyPose.torso(9, 0, 4).hips(.3, 1.6).stand(1, 4, 1, -3.5).head(-4, 0), Ease.SMOOTH)
            .to(10, TIME, Ease.SMOOTH);
    /** A knee up, and the whole of them down on it. */
    private static final Beats STOMP = Beats
            .from(BodyPose.torso(-12, 8, 6).hips(.8, -.4).lift(.8).stand(.8, -2, 0, 0).head(8, 0))
            .to(DOWN, BodyPose.torso(20, -14, -6).hips(-.4, 2.6).stand(2.8, -4, 3.2, 5).head(-10, 0), Ease.DRIVE)
            .to(5, BodyPose.torso(15, -12, -5).hips(-.4, 2.2).stand(2.4, -4, 2.8, 5).head(-6, 0), Ease.SMOOTH)
            .to(11, TIME, Ease.SMOOTH);
    /** Right down, and a flat hand on it. */
    private static final Beats SLAP = Beats
            .from(BodyPose.torso(10, -18, 0).stand(3, -2, 3, 2).head(0, .2))
            .to(THERE + .5F, BodyPose.torso(56, 14, 6).hips(.2, -.4).stand(5, 2.5, 5, -3.5).head(-34, 0), Ease.DRIVE)
            .hold(5)
            .to(13, TIME, Ease.SMOOTH);
    /** One short note at the ground, and it's thrown them. */
    private static final Beats BACK = Beats
            .from(BodyPose.torso(22, 0, 0).hips(0, -1).head(4, 0))
            .to(2, BodyPose.torso(-18, 0, 0).hips(0, -1.6).head(10, 0), Ease.SNAP)
            .to(7, BodyPose.torso(4, 0, 0).hips(0, -1).stand(2.6, 3, 2.6, -3).head(-4, 0), Ease.SMOOTH)
            .to(13, TIME, Ease.SMOOTH);
    /** Nothing, and nothing, and then half a step, from the hip. */
    private static final Beats LATE = Beats
            .from(TIME)
            .to(2, BodyPose.torso(-4, -14, -26).hips(-3, 0).stand(.6, 0, 2.6, 0).head(4, .2), Ease.SNAP)
            .to(10, TIME, Ease.SMOOTH);

    /** Hunched round their ears while it all gets too loud; and then it's all let out. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1, -2, 1, 2).head(10, .3))
            .to(AWAKENED - 5, BodyPose.torso(30, 0, 5).hips(0, -.6).stand(3, -3, 3, 3).head(22, .4), Ease.SMOOTH)
            .to(AWAKENED, BodyPose.torso(20, 0, 0).hips(0, -.4).stand(2.4, -3, 2.4, 3).head(14, .2), Ease.SMOOTH)
            .to(AWAKENED + 1.5F, BodyPose.torso(-23, 0, 0).hips(0, 1).lift(.5).stand(1.2, 3.5, 1.2, -3).head(-20, 0), Ease.SNAP)
            .to(AWAKENED + 11, BodyPose.torso(-12, 0, 0).hips(0, -.4).stand(1.2, 3.5, 1.4, -3).head(-12, 0), Ease.SMOOTH)
            .to(AWAKENED + 25, BodyPose.torso(2, 5, 4).hips(.6, 0).stand(.6, 1.5, .6, -1.5).head(4, .3), Ease.SMOOTH);

    /** How far down a beat is: it drops, and comes up again more slowly. */
    public static float downbeat(float age) {
        if (age < RAISED || age >= LAST_BEAT) return 0;
        float in = (age - RAISED) % BEAT;
        return Beats.move(in, 0, 1, Ease.SNAP) * (1 - Beats.move(in, 1.2F, BEAT, Ease.SMOOTH));
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SONIC_CRY -> CRY.at(age);
            case SONIC_BRACED -> BRACED.at(age).sway(0, 0, 0, 0, Beats.wave(age, 1.6F, 1.6) * Beats.between(age, 1, 2) * (1 - Beats.between(age, 5, 8)));
            case SONIC_AHEAD -> AHEAD.at(age);
            case SONIC_FACE -> FACE.at(age).sway(0, 0, 0, 0, Beats.wave(age, 1.7F, 2) * Beats.between(age, 1, 2) * (1 - Beats.between(age, 5, 8)));
            case SONIC_SHOUT -> SHOUT.at(age);
            case SONIC_CUP -> CUP.at(age);
            case SONIC_HOWL -> HOWL.at(age).sway(0, Beats.wave(age, 3.1F, 5) * Beats.between(age, 2, 3) * (1 - Beats.between(age, 8, 12)), 0, 0, 0);
            case SONIC_ENCORE -> ENCORE.at(age);
            case SONIC_RELEASE -> RELEASE.at(age).sway(0, 0, 0, 0, Beats.wave(age, 1.7F, 1.8) * Beats.between(age, 1, 2) * (1 - Beats.between(age, 5, 9)));
            case SONIC_SING -> SING.at(age).sway(0, Beats.wave(age, SWAY, 6), Beats.wave(age, SWAY, 4), Beats.wave(age, SWAY, .8), 0);
            // It comes on harder the longer it's been, a pulse at a time.
            case SONIC_GATHER -> GATHER.at(age).sway(Beats.wave(age, 10, 2.5) * Beats.between(age, 4, 12), 0, Beats.wave(age, 2.3F, 1.8) * Beats.between(age, 20, BUILT), 0, 0);
            case SONIC_SCREAM -> SCREAM.at(age).sway(Beats.wave(age, PULSE, 3) * Beats.settled(age, 2), Beats.wave(age, 17, 3), 0, 0, Beats.wave(age, 1.6F, 1.3));
            case SONIC_VAULT -> VAULT.at(age);
            case SONIC_DIVE -> DIVE.at(age).sway(0, 0, Beats.wave(age, 5, 2), 0, 0);
            case SONIC_LANDED -> LANDED.at(age);
            case SONIC_WALL -> WALL.at(age).sway(0, 0, 0, 0, Beats.wave(age, 2, 1) * (1 - Beats.between(age, 4, 9)));
            case SONIC_SHOVE -> SHOVE.at(age);
            case SONIC_PRESS -> PRESS.at(age);
            case SONIC_RIDE -> RIDE.at(age).sway(Beats.wave(age, 6, 2.5), 0, Beats.wave(age, 9, 4), 0, 0);
            case SONIC_STAMP -> STAMP.at(age);
            case SONIC_PLUCK -> PLUCK.at(age);
            case SONIC_TURN -> TURN.at(age);
            case SONIC_TURN_UP -> TURN_UP.at(age);
            case SONIC_HANG -> HANG.at(age);
            case SONIC_SHOULDER -> SHOULDER.at(age);
            case SONIC_CHORD -> CHORD.at(age);
            case SONIC_ANSWER -> ANSWER.at(age);
            // Each beat goes down through the chest and nods the head.
            case SONIC_CONDUCT -> CONDUCT.at(age).sway(13 * downbeat(age), 0, 0, 0, 7 * downbeat(age - .5F));
            case SONIC_LISTEN -> LISTEN.at(age);
            case SONIC_LISTENING -> LISTENING.at(age).sway(0, Beats.wave(age, 47, 9), Beats.wave(age, 47, 2), 0, Beats.wave(age, 31, 3));
            case SONIC_HUM -> HUM.at(age).sway(0, Beats.wave(age, SWAY, 4), Beats.wave(age, SWAY, 5), Beats.wave(age, SWAY, 1), 0);
            case SONIC_HUSH -> HUSH.at(age);
            case SONIC_SOFT -> SOFT.at(age);
            case SONIC_OFFBEAT -> OFFBEAT.at(age);
            case SONIC_HOARSE -> HOARSE.at(age).sway(Beats.wave(age, 9, 3), 0, 0, 0, Beats.wave(age, 9, 2));
            case SONIC_CLAP -> CLAP.at(age);
            case SONIC_STOMP -> STOMP.at(age);
            case SONIC_SLAP -> SLAP.at(age);
            case SONIC_BACK -> BACK.at(age);
            case SONIC_LATE -> LATE.at(age);
            case SONIC_LATE_RIGHT -> LATE.at(age).mirrored();
            case SONIC_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 2.6F, 2.2 * Beats.between(age, 0, AWAKENED)) : 0, 0, age < AWAKENED ? Beats.wave(age, 11, 3) : 0, 0,
                    Beats.wave(age, 1.7F, 2) * Beats.between(age, AWAKENED, AWAKENED + 1) * (1 - Beats.between(age, AWAKENED + 8, AWAKENED + 14)));
            default -> BodyPose.NONE;
        };
    }
}
