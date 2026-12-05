package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How an earthbender moves, after Hung Gar: rooted, with the power rising from the planted feet. The body never steps
 * and never leaves its wide, low footing (the legs are {@code PowerArmPoses.earthbend}'s and the renderer keeps it low);
 * every strike rises from the legs through the hips and the torso, then the body settles back into the footing. The
 * ground moves, not the bender. Four families: striking (strike, cross, claw, gauntlet, shove, hammer), raising and
 * lowering the earth (lift, raise, wall, tent, heave, slam, stomp, crush, the awakening), feeling it (stance, listen,
 * surf, slide, sink) and density (brace, burst, press, close, grasp). The arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's references/shapes.md.
 */
public final class GeoMotion {
    /** A strike from the footing lands by here (the key press). */
    public static final float STRUCK = 1.5F;
    /** Strikes settle back into the footing between these. */
    public static final float SETTLING = 5, SETTLED = 10;
    /** Shove: drawn in by {@code STRUCK}, then driven out by here. */
    public static final float SHOVED = 3;
    /** Stomp: the knee raised by here, then stamped by here; settled between {@code STAMP_SETTLING} and +5. */
    public static final float RAISED = 2.5F, STAMPED = 4, STAMP_SETTLING = 9;
    /** Raise: sunk by {@code STRUCK}, then driven up by here. */
    public static final float RISEN = 4;
    /** Wall: forearms up between these. */
    public static final float WALL_RISING = 1, WALLED = 3.5F;
    /** Slam: over the head by here, then down by here. */
    public static final float OVER = 1.2F, SLAMMED = 3;
    /** Lift, heave, listen and the stance: settled into the shape by here. */
    public static final float LIFTED = 5;
    /** Tent: up by here, then apart by here. */
    public static final float TENT_UP = 3, TENT_APART = 8;
    /** Crush: the fist raised by here, then clenched between these. */
    public static final float CLENCHING = 2, CLENCHED = 4;
    /** Hammer (the borrowed {@code STYLE_HAMMER}): over the head until here, then down by here. */
    public static final float HAMMER_DOWN = 3, HAMMERED = 5;
    /** Density: brace and burst arrive by these. */
    public static final float BRACED = 3, BURST = 2;
    /** Density press and close: pressing down between these. */
    public static final float PRESSING = 1, PRESSED = 5, CLOSE_RISEN = 3, CLOSED = 7;
    /** Grasp: the hand thrust up by here. */
    public static final float GRASPED = 2;
    /** The awakening: sinking into the ground, shaking harder until here (its charge, in ticks), then it rises up. */
    public static final int AWAKENED = 40;

    /** The footing every move settles back into: low, square, the head up. */
    private static final BodyPose FOOTING = BodyPose.torso(6, -8, 0).head(0, .2);

    // Striking: the turn comes up from the hips, then it settles.

    private static final Beats STRIKE = Beats
            .from(FOOTING)
            .to(STRUCK, BodyPose.torso(8, 24, 4).hips(0, .5).head(-2, .3).aim(1, 0), Ease.SNAP)
            .hold(SETTLING)
            .to(SETTLED, FOOTING, Ease.SMOOTH);

    /** The rear fist across: the hips turn further than for a strike. */
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(6, -14, -2).head(0, .2))
            .to(STRUCK, BodyPose.torso(10, 30, 6).hips(0, .7).head(-2, .3).aim(1, 0), Ease.SNAP)
            .hold(SETTLING)
            .to(SETTLED, FOOTING, Ease.SMOOTH);

    /** The tiger claw raked across with the other hand: the body turns the other way behind it. */
    private static final Beats CLAW = Beats
            .from(FOOTING)
            .to(1.8F, BodyPose.torso(10, -26, -5).hips(0, .5).head(-2, .3), Ease.SNAP)
            .hold(SETTLING)
            .to(9, FOOTING, Ease.SMOOTH);

    /** Both palms driven forward from the chest, the body leaning in behind them. */
    private static final Beats SHOVE = Beats
            .from(FOOTING)
            .to(STRUCK, BodyPose.torso(2, -6, 0).hips(0, -.3).head(0, .2), Ease.SMOOTH)
            .to(SHOVED, BodyPose.torso(16, 4, 0).hips(0, .9).head(-6, .2).aim(1, 1), Ease.SNAP)
            .hold(7)
            .to(12, FOOTING, Ease.SMOOTH);

    /** Both fists raised over the head, then brought down: the whole body folds behind them. */
    private static final Beats HAMMER = Beats
            .from(FOOTING)
            .to(HAMMER_DOWN, BodyPose.torso(2, 0, 0).head(10, 0), Ease.SMOOTH)
            .to(HAMMERED, BodyPose.torso(28, 4, 0).hips(0, .4).head(-14, .1), Ease.SNAP)
            .hold(8)
            .to(12, FOOTING, Ease.SMOOTH);

    // Raising and lowering the earth: the body goes down with it, then up with it.

    /** Palms rising from low to the chest, the body rising from a fold with them. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(18, 0, 0).head(10, 0))
            .to(LIFTED, BodyPose.torso(-2, 0, 0).head(-8, 0), Ease.SMOOTH);

    /** Sunk low, then palms thrust up with the pillar, the chest and chin up after it. */
    private static final Beats RAISE = Beats
            .from(FOOTING)
            .to(STRUCK, BodyPose.torso(18, 0, 0).head(8, 0), Ease.SMOOTH)
            .to(RISEN, BodyPose.torso(-12, 0, 0).head(-16, 0), Ease.SNAP)
            .hold(9)
            .to(14, FOOTING, Ease.SMOOTH);

    /** Forearms brought up edge-on: the body straightens behind them, the head between them. */
    private static final Beats WALL = Beats
            .from(FOOTING)
            .hold(WALL_RISING)
            .to(WALLED, BodyPose.torso(-2, 0, 0).head(-4, 0), Ease.SNAP)
            .hold(10)
            .to(15, FOOTING, Ease.SMOOTH);

    /** Arms swept up and apart: the chest opens, the chin follows. */
    private static final Beats TENT = Beats
            .from(FOOTING)
            .to(TENT_UP, BodyPose.torso(2, 0, 0).head(-8, 0), Ease.SMOOTH)
            .to(TENT_APART, BodyPose.torso(-10, 0, 0).head(-14, 0), Ease.SMOOTH);

    /** Arms straining overhead to hold a mountain up: the back arched, the chin up under it. */
    private static final Beats HEAVE = Beats
            .from(FOOTING)
            .to(LIFTED - 1, BodyPose.torso(-10, 0, 0).head(-18, 0), Ease.SMOOTH);

    /** Fists over the head, then down: folded hard over them into the ground. */
    private static final Beats SLAM = Beats
            .from(FOOTING)
            .to(OVER, BodyPose.torso(-10, 0, 0).head(-12, 0), Ease.SMOOTH)
            .to(SLAMMED, BodyPose.torso(30, 0, 0).hips(0, -.4).head(-12, 0), Ease.SNAP)
            .hold(8)
            .to(13, FOOTING, Ease.SMOOTH);

    /** The knee raised (the body rising and leaning back a little), then stamped and folded over it. */
    private static final Beats STOMP = Beats
            .from(FOOTING)
            .to(RAISED, BodyPose.torso(-4, 0, -4).head(-4, 0), Ease.SMOOTH)
            .to(STAMPED, BodyPose.torso(18, 0, 2).hips(0, .3).head(-8, 0), Ease.SNAP)
            .hold(STAMP_SETTLING)
            .to(STAMP_SETTLING + 5, FOOTING, Ease.SMOOTH);

    /** A raised fist clenched on what it holds: turned behind it, the head on the fist. */
    private static final Beats CRUSH = Beats
            .from(FOOTING)
            .to(STRUCK, BodyPose.torso(2, 12, 0).head(-10, .4), Ease.SMOOTH)
            .hold(CLENCHING)
            .to(CLENCHED, BodyPose.torso(10, 16, 2).hips(0, .3).head(-6, .4), Ease.SNAP);

    /**
     * The first time: sinking into the ground with both palms pressed toward it, folding lower and shaking harder until
     * the charge is full; then the earth comes up and the body rises with it, chest open and chin up, holding the rocks
     * up round it; and when they are thrown ({@link EarthGeometry#AWAKEN_THROW} after the release) it drops into a wide
     * low stance and drives them out, chest forward, before settling.
     */
    static final int THROWN = AWAKENED + EarthGeometry.AWAKEN_THROW;
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(8, 0))
            .to(AWAKENED * .6F, BodyPose.torso(26, 0, 0).hips(0, -.3).head(14, 0), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 3, BodyPose.torso(-12, 0, 0).hips(0, .3).head(-16, 0), Ease.SNAP)
            .to(THROWN - 3, BodyPose.torso(-16, 0, 0).hips(0, .4).head(-18, 0), Ease.SMOOTH)
            .to(THROWN + 1, BodyPose.torso(18, 0, 0).hips(0, -.35).head(4, 0), Ease.SNAP)
            .hold(THROWN + 5)
            .to(THROWN + 14, BodyPose.torso(2, -8, 0).head(-4, .2), Ease.SMOOTH);

    // Feeling the earth: low and still.

    /** The bridge arm out, the other fist chambered: side-on, the head on the foe. */
    private static final Beats STANCE = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(LIFTED, BodyPose.torso(6, -14, -2).head(0, .3), Ease.SMOOTH);

    /** Palms laid flat over the ground: folded low over them, head bowed, listening. */
    private static final Beats LISTEN = Beats
            .from(FOOTING)
            .to(LIFTED, BodyPose.torso(26, 0, 0).hips(0, -.3).head(14, 0), Ease.SMOOTH);

    /** A surfer's crouch over the rock: bent low, the head up on where it goes. The side-on turn is the renderer's. */
    private static final Beats SURF = Beats
            .from(FOOTING)
            .to(LIFTED - 1, BodyPose.torso(16, 0, 0).head(-10, .1), Ease.SMOOTH);

    /** Carried sideways by the ground: braced low over the palm, the head up. The lean is the renderer's. */
    private static final Beats SLIDE = Beats
            .from(FOOTING)
            .to(STRUCK, BodyPose.torso(14, 0, 0).head(-4, .2), Ease.SNAP)
            .hold(8)
            .to(13, FOOTING, Ease.SMOOTH);

    /** Down into the floor: folded, arms out, head bowed, then up again where it comes out. */
    private static final Beats SINK = Beats
            .from(FOOTING)
            .to(2, BodyPose.torso(20, 0, 0).head(12, 0), Ease.SNAP)
            .hold(6)
            .to(10, FOOTING, Ease.SMOOTH);

    // Density: the weight held in the body, then let go.

    /** Fists clenched low at the sides: hunched over the held weight, shaking with it. */
    private static final Beats BRACE = Beats
            .from(FOOTING)
            .to(BRACED, BodyPose.torso(14, 0, 0).hips(0, -.2).head(8, 0), Ease.SMOOTH);

    /** The weight let go: the chest thrown open and the head back, then settled. */
    private static final Beats BURST_OUT = Beats
            .from(BodyPose.torso(14, 0, 0).head(8, 0))
            .to(BURST, BodyPose.torso(-14, 0, 0).head(-14, 0), Ease.SNAP)
            .hold(5)
            .to(10, FOOTING, Ease.SMOOTH);

    /** Raised, then a palm pressed down at the far point: leaning out over it. */
    private static final Beats PRESS = Beats
            .from(BodyPose.torso(-4, -6, 0).head(-6, .3))
            .hold(PRESSING)
            .to(PRESSED, BodyPose.torso(20, 12, 2).hips(0, .4).head(-8, .5).aim(1, 0), Ease.SMOOTH)
            .hold(10)
            .to(14, FOOTING, Ease.SMOOTH);

    /** Both hands raised, then pressed down and closed like a lid: folded down over them. */
    private static final Beats CLOSE = Beats
            .from(FOOTING)
            .to(CLOSE_RISEN, BodyPose.torso(-6, 0, 0).head(-10, 0), Ease.SMOOTH)
            .to(CLOSED, BodyPose.torso(22, 0, 0).hips(0, -.2).head(4, 0), Ease.SNAP)
            .hold(10)
            .to(14, FOOTING, Ease.SMOOTH);

    /** A hand thrust straight up through the rock: reaching up after it, the head up on it. */
    private static final Beats GRASP = Beats
            .from(FOOTING)
            .to(GRASPED, BodyPose.torso(-8, 6, -6).head(-20, .3), Ease.SNAP)
            .hold(8)
            .to(12, FOOTING, Ease.SMOOTH);

    private GeoMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case EARTH_STRIKE, EARTH_GAUNTLET -> STRIKE.at(age);
            case EARTH_CROSS -> CROSS.at(age);
            case EARTH_CLAW -> CLAW.at(age);
            case EARTH_SHOVE -> SHOVE.at(age);
            case EARTH_HAMMER -> HAMMER.at(age);
            case EARTH_LIFT -> LIFT.at(age);
            case EARTH_RAISE -> RAISE.at(age);
            case EARTH_WALL -> WALL.at(age);
            case EARTH_TENT -> TENT.at(age);
            // Straining under the weight: a slow, heavy tremor once it is up.
            case EARTH_HEAVE -> HEAVE.at(age).sway(Beats.wave(age, 3.1F, 1.2) * Beats.settled(age, LIFTED - 1), 0, 0, 0, 0);
            case EARTH_SLAM -> SLAM.at(age);
            case EARTH_STOMP -> STOMP.at(age);
            case EARTH_CRUSH -> CRUSH.at(age);
            case EARTH_AWAKEN -> {
                if (age >= AWAKENED) yield AWAKEN.at(age);
                double shake = (.3 + 1.5 * Beats.between(age, 0, AWAKENED)) * Beats.settled(age, 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 1.9F, shake), 0, Beats.wave(age, 2.7F, shake * .6), 0, 0);
            }
            // Rooted and breathing slowly in the stance; nothing else moves.
            case EARTH_STANCE -> STANCE.at(age).sway(Beats.wave(age, 52, 1.5) * Beats.settled(age, LIFTED), 0, 0, 0, 0);
            case EARTH_LISTEN -> LISTEN.at(age).sway(Beats.wave(age, 60, 1.5) * Beats.settled(age, LIFTED), 0, 0, 0, 0);
            case EARTH_SURF -> SURF.at(age).sway(Beats.wave(age, 25, 2) * Beats.settled(age, LIFTED - 1), 0, 0, 0, 0);
            case EARTH_SLIDE_LEFT, EARTH_SLIDE_RIGHT -> SLIDE.at(age);
            case EARTH_SINK -> SINK.at(age);
            case DENSITY_BRACE -> BRACE.at(age).sway(Beats.wave(age, 2.4F, .8) * Beats.settled(age, BRACED), 0, 0, 0, 0);
            case DENSITY_BURST -> BURST_OUT.at(age);
            case DENSITY_PRESS -> PRESS.at(age);
            case DENSITY_CLOSE -> CLOSE.at(age);
            case DENSITY_GRASP -> GRASP.at(age);
            default -> BodyPose.NONE;
        };
    }
}
