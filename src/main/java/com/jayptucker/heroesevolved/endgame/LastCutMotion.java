package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How bodies move in Sylar's death (docs/the-living-seal.md, "His death and the black hole"): the last cut, which runs
 * him through face to face the way he ran Peter through from behind, the burst that throws its striker off the blade,
 * the wound, and everyone's fight against the hole's inrush until it sweeps them off their feet. The arms are in
 * {@code client/CutPoses}; whole-body turns (the throw, the tumble) in {@code render/FightingStylePoseRenderer}. Every
 * beat is a tick of {@link LastCutGeometry} or {@link HoleGeometry}, counted from when the gesture is shown, so the body
 * lands on the server's beats. Shapes come from the animation skill's references/shapes.md.
 */
public final class LastCutMotion {
    private LastCutMotion() {}

    // The stab: shown as the striker appears before him (LastCutGeometry.BLINK_IN).

    /** Driven in by here (the thrust lands), settled behind the blade by the next. */
    public static final float DRIVEN = LastCutGeometry.THRUST - LastCutGeometry.BLINK_IN, SETTLED = DRIVEN + 8;
    /** He takes hold of the blade here; it heats from the next; it bursts at the last. */
    public static final float GRIPPED = LastCutGeometry.GRAB - LastCutGeometry.BLINK_IN,
            HEATING = LastCutGeometry.HEAT - LastCutGeometry.BLINK_IN, BURST = LastCutGeometry.BLAST - LastCutGeometry.BLINK_IN;
    /** Straining hardest against him by here, as it heats in his hands. */
    public static final float STRAINING = HEATING + 14;

    // The throw: shown at the burst, on the film's own clock (its slow motion too), until they get up.

    /** Folded round the blast until here; opened out by the second; over backward by the third. */
    public static final float FOLDED = 2.2F, OPEN = 5, OVER = 11;
    /** Shoulders first onto the ground; the legs slapped down after them; slid to a stop; the head lifted to look. */
    public static final float LANDED = LastCutGeometry.AIRBORNE, FLAT = LANDED + 4, STOPPED = LastCutGeometry.SLID, LOOKS = STOPPED + 4, LOOKING = LOOKS + 7;

    // Getting up: shown at LastCutGeometry.rises.

    /** Sat up by here, with the legs still out along the ground; up on one knee by the second. */
    public static final float SAT = 11, KNELT = LastCutGeometry.RISEN;

    // Whoever runs to them.

    /** Down on both knees by here; the hands on them by the second. */
    public static final float DROPPED = 4, HANDS = 7;

    // The inrush: shown as the hole turns them (HoleGeometry.INRUSH_FROM).

    /** Turned and braced by here; a jolt back every {@link HoleGeometry#JOLT_EVERY} after. */
    public static final float BRACED = 6;

    /** Coiled behind the blade as they appear: turned in, low, the weight back. */
    private static final BodyPose COILED = BodyPose.torso(4, -24, 0).hips(0, -1).stand(1.5, -3, 1.5, 3.5).head(-4, .6);
    /** Driven in: the whole body behind the blade, square to him (two hands on it), hips through, the lead foot far ahead. */
    private static final BodyPose DRIVE = BodyPose.torso(18, 8, 0).hips(0, 2.6).stand(1.5, -6.5, 1.5, 5).head(-6, .3).aim(1, 0);
    /** Leaning into the blade as he holds it, both hands still on the grip: the weight forward, the chin down, shaking. */
    private static final BodyPose STRAIN = BodyPose.torso(22, 6, 0).hips(0, 2.8).stand(1.8, -7, 1.8, 5.5).head(8, .3).aim(1, 0);

    private static final Beats STAB = Beats
            .from(COILED)
            .to(DRIVEN, DRIVE, Ease.DRIVE)
            .to(SETTLED, BodyPose.torso(14, 6, 0).hips(0, 2.2).stand(1.5, -6.5, 1.5, 5).head(4, .3).aim(1, 0), Ease.SMOOTH)
            .hold(GRIPPED)
            // He has it: a start, the head up.
            .to(GRIPPED + 3, BodyPose.torso(10, 6, 0).hips(0, 1.8).stand(1.5, -6.5, 1.5, 5).head(-8, .3).aim(1, 0), Ease.SNAP)
            .hold(HEATING)
            .to(STRAINING, STRAIN, Ease.SMOOTH)
            .hold(BURST);

    /** Folded over the shards on one knee (the back knee down: a long stance with the hips dropped to it). */
    private static final BodyPose ON_KNEE = BodyPose.torso(30, -6, 0).hips(0, -.5).stand(2, -9.5, 2, 8).head(16, .3);
    /** Hit in the chest: bent double round it, the middle thrown back first and everything else left behind. */
    private static final BodyPose STRUCK = BodyPose.torso(42, -6, 4).hips(0, -3).head(14, .5);
    /** Then whipped open: arched right back, the head thrown back. */
    private static final BodyPose FLUNG = BodyPose.torso(-32, 8, -5).head(-34, .6);
    /** Lying there, the head lifted off the ground to look at what is in their chest. */
    private static final BodyPose LYING = BodyPose.torso(10, 4, 4).head(34, 1);

    private static final Beats THROWN = Beats
            .from(STRUCK)
            .hold(FOLDED)
            .to(OPEN, FLUNG, Ease.SNAP)
            .hold(OVER - 1)
            // The chin tucked in as the ground comes up; the shoulders hit; the head and the hips thrown up off it.
            .to(LANDED, BodyPose.torso(8, 10, -8).head(20, .6), Ease.DRIVE)
            .to(LANDED + 2, BodyPose.torso(20, 16, -12).head(30, .8), Ease.SNAP)
            // Flat, on one shoulder, dragging.
            .to(FLAT + 1, BodyPose.torso(-4, 18, -10).head(-14, .6), Ease.SMOOTH)
            .to(STOPPED, BodyPose.torso(0, 6, 0).head(-4, .6), Ease.SMOOTH)
            .hold(LOOKS)
            .to(LOOKING, LYING, Ease.SMOOTH);

    private static final Beats RISE = Beats
            .from(LYING)
            // Sat up, folded over it, the legs still flat out in front.
            .to(SAT, BodyPose.torso(70, -8, 4).head(6, 1), Ease.SMOOTH)
            // A knee under them, and up onto it.
            .to(KNELT - 8, BodyPose.torso(58, -14, 6).hips(0, -1).stand(2, -4, 2, 9).head(-6, .7), Ease.SMOOTH)
            .to(KNELT, ON_KNEE, Ease.SMOOTH);

    /** Flat out toward them: low, the shoulders thrown from side to side by the arms. */
    private static final BodyPose RUSHING = BodyPose.torso(24, 0, 0).hips(0, 1).head(-12, .1);
    /** On both knees by them, bent over them. */
    private static final BodyPose OVER_THEM = BodyPose.torso(36, -10, 4).hips(0, 1.5).stand(1.6, -10.4, 1.6, -9.2).head(10, .3);
    private static final Beats TEND = Beats
            // The run thrown away under them, down onto their knees.
            .from(BodyPose.torso(-10, 6, 0).hips(0, 2).stand(1.6, -6, 1.6, 2).head(6, .2))
            .to(DROPPED, BodyPose.torso(14, -4, 0).hips(0, 1.5).stand(1.6, -10.4, 1.6, -9.2).head(16, .3), Ease.DRIVE)
            .to(HANDS + 1, OVER_THEM, Ease.SNAP);

    /** Holding them up: one knee under them, close in. */
    private static final BodyPose HOLDING = BodyPose.torso(18, -14, 2).hips(0, 1).stand(1.8, -9.8, 1.8, 7.5).head(4, .3);
    private static final Beats STEADY = Beats
            .from(OVER_THEM)
            // The heave that gets them up, off the back leg.
            .to(8, BodyPose.torso(42, -4, 6).hips(0, 1).stand(1.8, -10, 1.8, 4).head(8, .3), Ease.SMOOTH)
            .to(20, BodyPose.torso(8, -10, 0).hips(0, .5).stand(1.8, -9.8, 1.8, 7.5).head(8, .3), Ease.DRIVE)
            .to(KNELT, HOLDING, Ease.SMOOTH);

    /** Pulled up short, then bent over to see, hands on their knees. */
    private static final Beats STAND_BY = Beats
            .from(BodyPose.torso(-12, 0, 0).hips(0, 1.5).stand(1.5, -2, 1.5, 5).head(8, .3))
            .to(5, BodyPose.torso(6, 0, 0).stand(1.8, -2.5, 1.8, 3.5).head(12, .3), Ease.SNAP)
            .to(16, BodyPose.torso(30, 0, 0).hips(0, -1.5).stand(2, -2, 2, 2.8).head(4, .3), Ease.SMOOTH);

    /** An arm across the face, turned from the burst, the weight thrown back off the lead foot. */
    private static final Beats FLINCH = Beats
            .from(BodyPose.NONE)
            .to(2, BodyPose.torso(-8, -30, 4).hips(0, -1.2).stand(2, -4, 2, 3).head(-6, .6), Ease.SNAP)
            .hold(10)
            .to(18, BodyPose.torso(4, -12, 0).hips(0, -.4).stand(1.5, -3, 1.5, 2.5).head(4, .4), Ease.SMOOTH);

    /** Leaning hard away from the hole behind them, the back foot braced far behind, the head down. */
    private static final BodyPose LEANING = BodyPose.torso(30, 8, 0).hips(0, -2.2).stand(2, -8, 2, 7).head(18, .1);

    private static final Beats RESIST = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.5, -3, 1.5, 3).head(-10, .2))
            .to(BRACED, LEANING, Ease.SNAP);

    // The rest of them in it, each their own way.

    /** A whole step of the limp away from it: the good leg out, the weight over it, the bad one dragged up after (two of its jolts). */
    public static final float LIMP = 2 * HoleGeometry.JOLT_EVERY;
    /** Thrown down flat by here; and how far past level the pull has their legs up off the ground, hanging on, in degrees. */
    public static final float FLUNG_DOWN = 8, STREAMING = 26;

    /** Folded over the wound, twisted round it, going anyway. */
    private static final BodyPose HURT = BodyPose.torso(40, -18, 13).hips(-.8, .6).head(-24, .2);
    /** Down on one knee, side on to the wind, all the weight on the hand that is dug in. */
    private static final BodyPose DUG = BodyPose.torso(60, 24, 8).hips(0, 1.5).stand(2.2, -10.2, 2.6, 7.5).head(-6, .1);
    private static final Beats DIG_IN = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.5, -3, 1.5, 3).head(-10, .2))
            // Thrown forward by the first yank, and down onto it.
            .to(4, BodyPose.torso(-12, -8, 0).hips(0, -2).stand(1.8, -5, 1.8, 5).head(-20, .3), Ease.SNAP)
            .to(9, DUG, Ease.DRIVE);
    /** Flat out, the back arched up from the hands as the pull has the rest of them. */
    private static final BodyPose HANGING_ON = BodyPose.torso(-14, 0, 0).head(-72, .2);

    /** On both knees with nothing left, looking at the hand it went out of. */
    private static final BodyPose SPENT = BodyPose.torso(26, 10, 4).hips(0, 1).stand(1.6, -10.4, 1.6, -10).head(20, .6);
    private static final Beats HALT = Beats
            .from(HURT.stand(1.6, 3, 1.6, -4))
            // Round to face it, the feet set wide, wound up...
            .to(HaltGeometry.TURNED, BodyPose.torso(16, -34, 4).hips(0, -1.6).stand(2, -5, 2, 3).head(-26, .2), Ease.SMOOTH)
            // ...and the hand thrown out at it, everything behind it.
            .to(HaltGeometry.REACH, BodyPose.torso(14, 22, 0).hips(0, 1.6).stand(2, -5.5, 2, 4).head(-30, .1), Ease.DRIVE)
            .to(HaltGeometry.DRAWN, BodyPose.torso(8, 16, 0).hips(0, .6).stand(2, -5.5, 2, 4).head(-32, .1), Ease.SMOOTH)
            .hold(HaltGeometry.TEAR)
            // It has hold of the power: dragged up and forward by the chest, against everything they have.
            .to(HaltGeometry.FAILS, BodyPose.torso(-16, 6, 0).hips(0, 1.8).stand(2, -6.5, 2, 2.5).head(-20, .2), Ease.SMOOTH)
            .hold(HaltGeometry.BREAK - 3)
            // The last of it goes: flung open after it, and let drop.
            .to(HaltGeometry.BREAK, BodyPose.torso(-34, -10, -6).hips(0, 3.4).stand(2, -7, 2, 1).head(-46, .4), Ease.SNAP)
            .to(HaltGeometry.DOWN, BodyPose.torso(44, 6, 6).hips(0, 1.4).stand(1.6, -10.4, 1.6, -10).head(34, .5), Ease.DRIVE)
            .to(HaltGeometry.DOWN + 10, SPENT, Ease.SMOOTH);

    /** Off the feet: arched back, the head thrown back (the tumble is the renderer's). */
    private static final BodyPose OFF = BodyPose.torso(-20, 0, 0).head(-14, .2);

    /** Ticks to a whole stride, both feet, of the run to them. */
    public static final float STRIDE = 7.5F;

    /**
     * The whole body's turn, thrown and getting up (render/FightingStylePoseRenderer): its pitch, roll and twist in
     * degrees, and how far it is dropped, in blocks. Turned over backward about its middle until the shoulders hit
     * first, the legs slapped down after them, skewed round by the arm it slides on; then up again, once sat up.
     * {@code mirrored}: skewed round the other way, so their face comes to the lens whichever side of them it keeps to.
     */
    public static float[] whole(ArmPose pose, float age, boolean mirrored) {
        float[] turn = whole(pose, age);
        if (mirrored) { turn[1] = -turn[1]; turn[2] = -turn[2]; }
        return turn;
    }

    private static float[] whole(ArmPose pose, float age) {
        if (pose == ArmPose.END_THROWN) {
            float over = Beats.between(age, FOLDED, LANDED), slap = Beats.move(age, LANDED, FLAT, Ease.DRIVE), bent = Beats.move(age, 0, FOLDED, Ease.SNAP);
            float drag = Beats.move(age, LANDED, STOPPED, Ease.SNAP);
            float pitch = 8 * bent * (1 - over) - TIPPED * (float) Math.pow(over, 1.25) + (TIPPED - 90) * slap;
            float drop = .4F * Beats.move(age, OVER - 3, LANDED, Ease.SMOOTH) + (LAID - .4F) * slap;
            float roll = 13 * (float) Math.sin(Math.PI * Beats.between(age, LANDED, STOPPED - 5));
            return new float[]{pitch, roll, SKEWED * drag, drop};
        }
        if (pose == ArmPose.END_RISE) {
            float up = Beats.move(age, SAT, KNELT - 2, Ease.SMOOTH), round = Beats.move(age, 2, KNELT - 6, Ease.SMOOTH);
            return new float[]{-90 * (1 - up), 0, SKEWED * (1 - round), LAID * (1 - up)};
        }
        if (pose == ArmPose.END_CLING) {
            // Over onto their front, then their legs lifted off the ground toward it, higher each time it yanks.
            float down = Beats.move(age, 1, FLUNG_DOWN, Ease.DRIVE), off = Beats.move(age, FLUNG_DOWN, FLUNG_DOWN + 6, Ease.SMOOTH);
            float up = off * (STREAMING + (float) Beats.wave(age, 13, 5) + 15 * yank(age));
            // Their hands stay on the ground: so far down the body from its middle, whichever way it hangs.
            float drop = down * (.9F - .14F - HELD_BY * (float) Math.sin(Math.toRadians(up))) + .12F * off * yank(age);
            return new float[]{90 * down + up, 9 * off * (float) Beats.wave(age, 17, 1), 0, drop};
        }
        return new float[4];
    }

    /** From the middle of a body lying flat to the fingers it hangs on by, in blocks. */
    private static final float HELD_BY = 1.12F;

    /** The hole's own yanks, as the body has them: 1 as one takes hold, gone before the next. */
    public static float yank(float age) { return age < BRACED ? 0 : Beats.jolt((age - BRACED) % HoleGeometry.JOLT_EVERY, 0, HoleGeometry.JOLT_EVERY * .8F); }

    /** The limp's step at {@code age}, 0 to 1: skidded back by a yank as it begins, out, over, and the bad leg dragged up. */
    public static float step(float age) { return age < BRACED ? 0 : (age - BRACED) % LIMP / LIMP; }

    /** How far past flat on their back they are turned over as they hit, how far round the slide skews them, and how far down a body lying flat is. */
    private static final float TIPPED = 116, SKEWED = -24, LAID = .76F;

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case END_STAB -> {
                // Straining as the blade heats in his hands: a shake that grows to the burst.
                double shake = 1.4 * Beats.between(age, HEATING, BURST);
                yield STAB.at(age).sway(Beats.wave(age, 1.6F, shake), Beats.wave(age, 2.2F, shake * .6), 0, 0, 0);
            }
            // (Lying there: short of breath, and a wince that runs through them now and then.)
            case END_THROWN -> THROWN.at(age).sway(age < LOOKS ? 0 : Beats.wave(age - LOOKS, 17, 2.4) + Beats.wave(age, 2.7F, 1.1 * Math.max(0, Math.sin((age - LOOKS) * .19))), 0, 0, 0, 0);
            case END_RISE -> RISE.at(age);
            case END_RUSH -> RUSHING.sway(0, Beats.wave(age, STRIDE, 16), Beats.wave(age, STRIDE, 3), 0, 0);
            // Looking them over, from the shards to their face and back; then breathing, close by.
            case END_TEND -> TEND.at(age).sway(Beats.wave(age, 23, 1.6), Beats.wave(age, 41, 4), 0, 0, 0);
            case END_STEADY -> STEADY.at(age).sway(Beats.wave(age, 34, 1.4), 0, 0, 0, 0);
            case END_STAND_BY -> STAND_BY.at(age).sway(Beats.wave(age, 27, 1.8), 0, 0, 0, 0);
            // Breathing hard over the wound, a shudder now and then.
            case END_WOUNDED -> ON_KNEE.sway(Beats.wave(age, 36, 2.5) + Beats.wave(age, 3.1F, .8 * Math.max(0, Math.sin(age * .13))),
                    Beats.wave(age, 53, 2), 0, 0, 0);
            case END_FLINCH -> FLINCH.at(age);
            case END_RESIST -> {
                // Every jolt yanks them back and up out of the lean; they throw their weight forward into it again.
                float jolt = age < BRACED ? 0 : Beats.jolt((age - BRACED) % HoleGeometry.JOLT_EVERY, 0, HoleGeometry.JOLT_EVERY * .8F);
                yield RESIST.at(age).sway(-22 * jolt + Beats.wave(age, 2.3F, 1.2), Beats.wave(age, 3.7F, 3), Beats.wave(age, 2.9F, 2),
                        0, 1.6 * jolt);
            }
            case END_LIMP -> {
                float s = step(age), in = Beats.move(age, 0, BRACED, Ease.SMOOTH), jolt = yank(age) * (s < .5F ? 1 : .45F);
                float out = Beats.move(s, .2F, .42F, Ease.SMOOTH), over = Beats.move(s, .42F, .68F, Ease.SMOOTH), drag = Beats.move(s, .68F, .97F, Ease.SMOOTH);
                // The good foot out ahead and the body over it; the other left behind, then dragged up.
                double good = 1 + 6.5 * out - 6 * over - .5 * drag, bad = -4.5 - 5 * over + 5 * drag;
                yield BodyPose.torso(10, 0, 0).to(HURT, in).stand(1.5, in * good, 1.8, in * bad)
                        .sway(9 * over * (1 - drag) - 18 * jolt, Beats.wave(age, LIMP, 5), 6 * over * (1 - drag), 0, -1.5 * jolt);
            }
            case END_CLING -> {
                float loose = Beats.move(age, FLUNG_DOWN, FLUNG_DOWN + 5, Ease.SMOOTH);
                yield BodyPose.NONE.to(HANGING_ON, Beats.move(age, 2, FLUNG_DOWN, Ease.SMOOTH))
                        .sway(loose * (Beats.wave(age, 9, 5) - 8 * yank(age)), loose * Beats.wave(age, 14, 7), loose * Beats.wave(age, 11, 5), 0, 0);
            }
            case END_DIG_IN -> {
                float jolt = yank(age) * Beats.move(age, 9, 12, Ease.SMOOTH);
                yield DIG_IN.at(age).sway(-13 * jolt + Beats.wave(age, 2.6F, 1), Beats.wave(age, 19, 3), Beats.wave(age, 3.1F, 1.4), 0, -1.6 * jolt);
            }
            case END_HALT -> {
                // Shaking with it, more and more, until it goes; then only breath.
                double shake = age < HaltGeometry.BREAK ? .5 + 2 * Beats.between(age, HaltGeometry.REACH, HaltGeometry.BREAK) : 0;
                yield HALT.at(age).sway(Beats.wave(age, 1.7F, shake) + (age > HaltGeometry.DOWN ? Beats.wave(age, 24, 3) : 0), Beats.wave(age, 2.3F, shake * .7), 0, 0, 0);
            }
            case END_SWEPT -> OFF.sway(Beats.wave(age, 5, 8), 0, Beats.wave(age, 7, 10), 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
