package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How an electrokinetic's body moves: playful, sharp, showing off. Every strong move is the same three silhouettes:
 * an <b>unhurried lean back</b> with the weight on one hip and the main shoulder drawn right back ({@link #LOADED}),
 * a <b>fast snap from the front shoulder</b> through along the aim ({@link #SNAPPED}), then <b>off-centre</b> on the
 * hip with a little shake-out, as if the current is still in them ({@link #OFF}). Dodges are pulled along by the bolt,
 * not run. Four families: sparks (jab, cross, clap, slam, the step and the Flashback, the two-finger flick), the bolt
 * from the hand (draw, cast, the tether, Arc Lance, calling the strike, the orb slung sidearm, the rod to the ground),
 * current through the body (coil, release, overcharge, the palm on a conductor, riding the bolt, the awakening) and
 * metal on a line (Counterweight, Winchline). The beats below are the ones the drawing keeps too: the bolt's return
 * stroke lands on {@code ElectroGeometry.LEADER_TICKS} as the arm arrives, the orb leaves the hand on
 * {@link #SLUNG}, the strike falls on {@link #CALLED}. Her arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry}, on these beats. Shapes come from the animation skill's references/shapes.md.
 */
public final class ElectroMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.2F;
    /** The draw: the hand drawn back past the hip and loaded by here, the tap's length (a longer hold becomes the tether). */
    public static final float DRAWN = ElectroService.TAP_TICKS - 1;
    /** Calling the strike: two fingers up at the sky by here, whipped down at the spot as the bolt lands on the server's tick. */
    public static final float RAISED = 9, CALLED = ElectroGeometry.STRIKE_DELAY, CALL_SETTLED = CALLED + 8;
    /** Ball lightning: cocked low behind the hip until here, slung through by {@code SLUNG} (when the orb leaves the hand). */
    public static final float COCKED = 2, SLUNG = ElectroGeometry.SLING, CUP_SETTLED = 14;
    /** Surge and Blackout: the charge drawn up out of the floor and gathered at the chest by here. */
    public static final float COILED = 18;
    /** Overcharge: the current floods in until here, then she flexes it out. */
    public static final float FLOODED = 10;
    /** The rod: raised, then driven palm-first at the ground between these. */
    public static final float DRIVE = 2, DRIVEN = 5;
    /** Her awakening: hunched round the current until here (the awakening's charge, in ticks), then thrown up at the sky. */
    public static final int AWAKENED = 50;

    // Her three silhouettes, and the guard between them.

    /** Easy: the weight sat back on one hip, the main shoulder a little back, before anything. */
    private static final BodyPose EASY = BodyPose.torso(-4, -8, -3).hips(1, -.4).stand(1.5, -4, 2, 3.5).head(-2, .2);
    /** Loaded: the unhurried lean back, deep, the main shoulder drawn right back and the hand behind the hip. */
    private static final BodyPose LOADED = BodyPose.torso(-10, -28, -7).hips(1.4, -.8).stand(1.5, -4, 2.5, 4).head(-4, .3);
    /** Snapped: the strike from the front shoulder, through along the aim (shapes.md's strike). */
    private static final BodyPose SNAPPED = BodyPose.torso(11, 32, 5).hips(.3, .9).stand(0, -5.5, 1, 6).head(-6, .3).aim(1, 0);
    /** Off-centre: settled back on the hip with the shoulders still a little through, enjoying it. */
    private static final BodyPose OFF = BodyPose.torso(2, 8, 4).hips(1, 0).stand(1.5, -4, 1.5, 3.5).head(-2, .2);
    /** The boxer's guard, loose: a little side-on, up on the toes, the head up. */
    private static final BodyPose GUARD = BodyPose.torso(6, -14, -2).hips(.8, .2).stand(1.8, -4, 1.8, 3).head(4, .1);

    // Sparks: the boxer who enjoys it.

    /** The rear fist snapped out from the front shoulder, then back to a high guard, off-centre on the hip. */
    private static final Beats CROSS = Beats
            .from(GUARD)
            .to(ARRIVED, SNAPPED, Ease.SNAP)
            .hold(3.5F)
            .to(8, BodyPose.torso(5, -6, 2).hips(.8, .1).stand(1.8, -4, 1.8, 3).head(4, .1), Ease.SMOOTH);

    /** Arms thrown wide on a lean back with the chest open, then folded into the clap in front of it. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-12, 0, -4).hips(1, -.5).stand(2, -4, 2, 3.5).head(-8, 0))
            .to(2, BodyPose.torso(16, 0, 2).hips(0, 1).stand(2, -5.5, 2, 4.5).head(-4, 0), Ease.SNAP)
            .hold(7)
            .to(12, OFF, Ease.SMOOTH);

    /** Dropped onto the rear fist on the floor in front (shapes.md's fist on the ground), head up on the foe. */
    private static final Beats SLAM = Beats
            .from(EASY.lift(.5))
            .to(2, BodyPose.torso(62, 40, 14).hips(0, -.4).stand(1, -8, 1, 8).head(-22, .1).aim(1, 0), Ease.SNAP)
            .hold(10)
            .to(14, OFF, Ease.SMOOTH);

    /** Pulled sideways by the bolt (the lean along it is the renderer's): folded after the hands, shoulders twisted along it. */
    private static final Beats STEP = Beats
            .from(BodyPose.torso(0, 0, 0))
            .to(ARRIVED, BodyPose.torso(14, 12, 6).head(-10, .1), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(2, 2, 1), Ease.SMOOTH);

    /** Flashback: yanked backward by the bolt, chest first, head left behind. The legs are the dodge's. */
    private static final Beats FLASH = Beats
            .from(BodyPose.torso(0, 0, 0))
            .to(ARRIVED, BodyPose.torso(-20, -6, -3).head(12, .1), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(-2, 0, 0), Ease.SMOOTH);

    /** Two fingers flicked at the surface, the hip popped out and the other hand on it. */
    private static final Beats POINT = Beats
            .from(EASY)
            .to(2, BodyPose.torso(-6, 20, -5).hips(1.4, -.4).stand(1.5, -4, 2.5, 3.5).head(-4, .2).aim(1, 0), Ease.SNAP);

    // The bolt from the hand.

    /** The unhurried lean back on one hip while the hand, drawn back past it, loads. */
    private static final Beats DRAW = Beats
            .from(EASY)
            .to(DRAWN, LOADED, Ease.SMOOTH);

    /** The snap from the front shoulder as the leader leaves (the stroke lands as the arm arrives), then off-centre. */
    private static final Beats CAST = Beats
            .from(LOADED)
            .to(ARRIVED, SNAPPED, Ease.SNAP)
            .hold(4)
            .to(10, OFF, Ease.SMOOTH);

    /** The tether: leaning back against it on one hip with the arm out straight, loose, ridden by the crackle. */
    private static final Beats STREAM = Beats
            .from(LOADED)
            .to(3, BodyPose.torso(-6, 18, 4).hips(1.2, -.6).stand(1.5, -4, 2.5, 4.5).head(-4, .2).aim(1, 0), Ease.SMOOTH);

    /** Arc Lance: one straight, braced shot thrown on the press, knocked back by it, then braced. */
    private static final Beats LANCE = Beats
            .from(BodyPose.torso(4, 20, 3).stand(1, -6, 1.5, 5.5).aim(1, 1))
            .to(ARRIVED, BodyPose.torso(11, 32, 5).hips(0, .8).stand(0, -5.5, 1, 6).aim(1, 1), Ease.SNAP)
            .to(3, BodyPose.torso(-13, 10, 2).hips(0, -1.6).stand(1, -8, 1, 4).aim(1, 1), Ease.SMOOTH)
            .to(6.5F, BodyPose.torso(6, 15, 3).hips(0, -.5).stand(1, -7, 1, 5).aim(1, 1), Ease.SMOOTH);

    /** Calling the strike: leaning right back on a hip, two fingers up at the sky, then whipped down at the spot as it lands. */
    private static final Beats CALL = Beats
            .from(EASY)
            .to(RAISED, BodyPose.torso(-16, -14, -7).hips(1.4, -.5).lift(.8).stand(1.5, -3.5, 2.5, 3).head(-20, .2), Ease.SMOOTH)
            .hold(CALLED - 1)
            .to(CALLED + 1, BodyPose.torso(16, 18, 4).hips(.4, 1).stand(1.2, -5.5, 2, 4.5).head(-2, .1).aim(1, 0), Ease.SNAP)
            .to(CALL_SETTLED, OFF, Ease.SMOOTH);

    /** The orb slung sidearm: cocked low behind the hip on a lean back, whipped through with the hips behind it, then off-centre. */
    private static final Beats CUP = Beats
            .from(BodyPose.torso(-6, -30, -6).hips(1.2, -.6).stand(1, -5, 1, 4).head(0, .4))
            .hold(COCKED)
            .to(SLUNG, BodyPose.torso(14, 30, 6).hips(.2, 1.4).stand(.5, -6, 1.5, 5.5).head(-6, .1).aim(1, 0), Ease.DRIVE)
            .hold(SLUNG + 2)
            .to(CUP_SETTLED, OFF, Ease.SMOOTH);

    /** The rod: up on the toes with the hand overhead, then the palm driven at the ground on one long fold. */
    private static final Beats GROUND = Beats
            .from(BodyPose.torso(-10, -10, -4).hips(.8, -.4).lift(.6).stand(1.5, -3.5, 2, 3).head(-12, .2))
            .hold(DRIVE)
            .to(DRIVEN, BodyPose.torso(62, 36, 12).stand(1, -8, 1.5, 8).head(-22, .1).aim(1, 1), Ease.SNAP)
            .hold(9)
            .to(13, OFF, Ease.SMOOTH);

    // Current through the body.

    /** Drawing the charge up out of the floor: hands low and wide, then folded round it at the chest on the back hip. */
    private static final Beats COIL = Beats
            .from(BodyPose.torso(4, 0, 0).hips(0, -.3).stand(2.5, -3.5, 2.5, 3).head(6, .2))
            .to(COILED, BodyPose.torso(18, -12, -4).hips(-.8, -.5).stand(2.5, -3.5, 2.5, 3).head(12, .4), Ease.SMOOTH);

    /** Thrown open as the charge goes out of her (shapes.md's release), then let down off-centre. */
    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(16, 0, 0).stand(2.5, -3.5, 2.5, 3).head(10, .3))
            .to(ARRIVED, BodyPose.torso(-20, 0, 0).hips(0, .4).lift(1.2).stand(2.5, -3, 2.5, 3).head(-14, 0), Ease.SNAP)
            .hold(4)
            .to(12, BodyPose.torso(-4, 0, 2).hips(.8, 0).stand(2, -3.5, 2, 3), Ease.SMOOTH);

    /** Riding the bolt: thrown forward after her own arms, the legs the bolt's. */
    private static final Beats RIDE = Beats
            .from(BodyPose.torso(6, 0, 0))
            .to(1.5F, BodyPose.torso(30, 0, 0).head(-16, .15), Ease.SNAP)
            .hold(8)
            .to(12, BodyPose.torso(6, 0, 0), Ease.SMOOTH);

    /** A flat palm on the conductor, from the easy lean back into her weight on it while the current runs into the metal. */
    private static final Beats TOUCH = Beats
            .from(EASY)
            .to(4, BodyPose.torso(14, 20, 4).hips(.4, .8).stand(1, -6, 1.5, 5).aim(1, 0), Ease.SMOOTH);

    /** Locked and shaking as the current floods in, then flexed out, chest up on the toes. */
    private static final Beats OVERCHARGE = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2.5, -3, 2.5, 3))
            .to(FLOODED, BodyPose.torso(12, 0, 0).hips(0, -.3).stand(3, -3.5, 3, 3.5).head(10, .3), Ease.SMOOTH)
            .to(FLOODED + 3, BodyPose.torso(-18, 0, 0).lift(1.2).stand(3, -3, 3, 3).head(-12, 0), Ease.SNAP);

    /**
     * Her first current: hunched round her fists while it builds, jittering harder as it climbs; then thrown up at the
     * sky on her toes as the lightning answers, and held there.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5))
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(1.4).stand(2.5, -3, 2.5, 3).head(-18, .2), Ease.SNAP);

    // Metal on a line.

    /** Counterweight: the arm thrown dead straight at the metal from the easy lean, the body following it in (shapes.md's lunge). */
    private static final Beats HAUL = Beats
            .from(EASY)
            .to(3, BodyPose.torso(18, 28, 4).hips(0, 1.6).stand(.5, -7, .5, 6).head(-6, 0).aim(1, 0), Ease.DRIVE)
            .hold(8)
            .to(12, BodyPose.torso(6, 14, 2).hips(.6, 0).stand(1.5, -4.5, 1.5, 4), Ease.SMOOTH);

    /** Winchline: the fist yanked back to the shoulder, the whole body thrown back on the line. */
    private static final Beats REEL = Beats
            .from(BodyPose.torso(10, 20, 4).hips(0, .8).stand(1, -5.5, 1.5, 5).aim(1, 0))
            .to(3, BodyPose.torso(-10, -26, -6).hips(.6, -1.2).stand(1.5, -6, 1.5, 4.5).head(-6, .2), Ease.SNAP)
            .to(10, BodyPose.torso(-2, -8, -2).hips(.8, -.2).stand(1.5, -4, 1.5, 3.5), Ease.SMOOTH);

    private ElectroMotion() {}

    /** The little shake-out after a snap: the current still in her, gone within four ticks. */
    private static BodyPose shaken(BodyPose shape, float age, float at) {
        float left = Beats.jolt(age, at, 4);
        return left <= 0 ? shape : shape.sway(0, Beats.wave(age, 1.6F, 2.5 * left), Beats.wave(age, 2.2F, 3 * left), 0, 0);
    }

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case ELECTRO_CROSS -> shaken(CROSS.at(age), age, 3.5F);
            case ELECTRO_JAB -> shaken(CROSS.at(age).mirrored(), age, 3.5F);
            case ELECTRO_CLAP -> shaken(CLAP.at(age), age, 2.5F);
            case ELECTRO_SLAM -> SLAM.at(age);
            case ELECTRO_STEP -> STEP.at(age);
            case ELECTRO_FLASH -> FLASH.at(age);
            case ELECTRO_POINT -> shaken(POINT.at(age), age, 2);
            case ELECTRO_DRAW -> DRAW.at(age);
            case ELECTRO_CAST -> shaken(CAST.at(age), age, ARRIVED);
            // Loose on the tether: the shoulders and hips ride the crackle, and every pulse down the line tugs her.
            case ELECTRO_STREAM -> STREAM.at(age).sway(Beats.wave(age, 4, .8) * Beats.settled(age, 3),
                    Beats.wave(age, 9, 2) * Beats.settled(age, 3), Beats.wave(age, 5, 1.5) * Beats.settled(age, 3), 0, 0);
            case ELECTRO_LANCE -> LANCE.at(age);
            case ELECTRO_CALL -> shaken(CALL.at(age), age, CALLED + 1);
            case ELECTRO_CUP -> shaken(CUP.at(age), age, SLUNG);
            case ELECTRO_GROUND -> GROUND.at(age);
            // The charge jitters harder as it gathers.
            case ELECTRO_COIL -> COIL.at(age).sway(0, 0, Beats.wave(age, 1.4F, .3 + 1.2 * Beats.between(age, 0, COILED)), 0, 0);
            case ELECTRO_RELEASE -> shaken(RELEASE.at(age), age, ARRIVED);
            case ELECTRO_RIDE -> RIDE.at(age);
            // Trembling as the current runs into the metal.
            case ELECTRO_TOUCH -> TOUCH.at(age).sway(0, 0, Beats.wave(age, 1.4F, .8) * Beats.settled(age, 4), 0, 0);
            case ELECTRO_OVERCHARGE -> {
                BodyPose shape = OVERCHARGE.at(age);
                yield age < FLOODED ? shape.sway(Beats.wave(age, 1.2F, .4 + 1.2 * Beats.between(age, 0, FLOODED)), 0, 0, 0, 0)
                        : shaken(shape, age, FLOODED + 3);
            }
            case ELECTRO_HAUL -> HAUL.at(age);
            case ELECTRO_REEL -> REEL.at(age);
            // Jittering harder as the current climbs, then still, thrown up at the sky.
            case ELECTRO_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 1.6F, .3 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, age < AWAKENED ? Beats.wave(age, 2.3F, .8 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
