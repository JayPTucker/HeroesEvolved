package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How an electrokinetic's body moves. Current has to go somewhere, so every move is a body at one end of a live wire: it
 * throws the line, shuts it, holds it, or goes down it. Four families:
 *
 * <p><b>The throw</b> ({@code DRAW}, {@code CAST}, {@code STREAM}, {@code CUP}, {@code POINT}, {@code JAB}, {@code CROSS},
 * {@code LANCE}, {@code CALL}): an easy lean back on one hip with the hand behind it ({@link #LOADED}), a snap from the
 * shoulder ({@link #SNAPPED}), then the weight dropped back on the hip with the current still in them ({@link #OFF}).
 * The stroke lands as the arm gets there. <b>The close</b> ({@code SHORT}, {@code GROUND}, {@code SLAM}, {@code CLAP}):
 * straight down, palm flat, head still up and watching. <b>The hold</b> ({@code KEEP}, {@code DRINK}, {@code FEED},
 * {@code FLASH_ON}, {@code COIL}, {@code RELEASE}, {@code JUMP}): arms wide, leaning back against it like somebody with a big
 * dog on each hand, pulled now by one and now by the other. <b>The ride</b> ({@code RIDE}, {@code BECOME}, {@code REFORM}, {@code WIRE},
 * {@code TRAIL}, {@code STEP}, {@code FLASH}): thin and straight along the line, then feet first and side-on, still sliding.
 *
 * <p>The beats below are the ones the server and the drawing keep too. Arms: {@code client/ElectroPoses}.
 */
public final class ElectroMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.2F;
    /** The draw: the hand drawn back past the hip and loaded by here, just before the press becomes a hold. */
    public static final float DRAWN = com.jayptucker.heroesevolved.newpower.Press.HOLD - 1;
    /** Calling the strike: two fingers up at the sky by here, whipped down at the spot as the bolt lands on the server's tick. */
    public static final float RAISED = 9, CALLED = ElectroGeometry.STRIKE_DELAY, CALL_SETTLED = CALLED + 8;
    /** Ball lightning: cocked low behind the hip until here, slung through by {@code SLUNG} (when the orb leaves the hand). */
    public static final float COCKED = 2, SLUNG = ElectroGeometry.SLING, CUP_SETTLED = 14;
    /** Blackout, and the glass spear called down: gathered at the chest by here. */
    public static final float COILED = 18;
    /** Circuit Breaker: the current floods in until here, then it is flexed out. */
    public static final float FLOODED = 10;
    /** Down out of the air, and the rod: raised, then driven palm-first at the ground between these. */
    public static final float DRIVE = 2, DRIVEN = 5;
    /** Dead Short: the palm is flat on the floor by here (the server closes the circuit on that tick), and lifts here. */
    public static final float SHUT = ElectroGeometry.PALM_DOWN, LIFTS = 11;
    /** Drink It Home: three hauls, hand over hand, ending on these; then the last of it goes down. */
    public static final float HAUL_ONE = 4, HAUL_TWO = 8, HAUL_THREE = 12, SWALLOWED = 17;
    /** Arc Flash: the palms brought together until here, then pulled apart with the arc standing between them. */
    public static final float STRUCK = 4, APART = 9;
    /** Jump Start: the palms rubbed together, set down on the friend, and the jolt on the server's tick. */
    public static final float RUBBED = 5, JOLTED = 9;
    /** Riding the line: thin until here, then swung round feet first and side-on by {@code SLID}. */
    public static final float THIN = 4, SLID = 8;
    /** The awakening: hunched round the current until here (the awakening's charge, in ticks), then thrown up at the sky. */
    public static final int AWAKENED = 50;

    // ---- The silhouettes

    /** Easy: the weight sat back on one hip, the main shoulder a little back, before anything. */
    private static final BodyPose EASY = BodyPose.torso(-5, -10, -4).hips(1.2, -.5).stand(1.5, -4, 2.2, 3.5).head(-2, .2);
    /** Loaded: right back on the hip, the main shoulder drawn past it and the hand behind, the front foot nearly light. */
    private static final BodyPose LOADED = BodyPose.torso(-15, -36, -9).hips(1.6, -1.3).stand(1.2, -4.6, 2.8, 4.6).head(-2, .2);
    /** Snapped: thrown from the shoulder, right through along the aim onto the front foot. */
    private static final BodyPose SNAPPED = BodyPose.torso(17, 38, 7).hips(.2, 1.7).stand(.4, -6.6, 1, 6.4).head(-6, .1).aim(1, 0);
    /** The kick of it, straight after: the shoulders thrown back off the hand. */
    private static final BodyPose KICKED = BodyPose.torso(-9, 18, 3).hips(.6, -1).stand(1, -6.4, 1.4, 4.8).head(-2, .2).aim(1, 0);
    /** Off-centre: dropped back on the hip, shoulders still a little through, enjoying it. */
    private static final BodyPose OFF = BodyPose.torso(1, 10, 5).hips(1.4, -.2).stand(1.6, -4, 1.8, 3.6).head(-2, .2);
    /** The guard, loose: a little side-on, up on the toes, the head up. */
    private static final BodyPose GUARD = BodyPose.torso(8, -18, -2).hips(.8, .2).stand(1.8, -4.2, 1.8, 3.2).head(4, .1);
    /** Down: one long fold behind a palm flat on the floor, and the head up, watching them. */
    private static final BodyPose DOWN = BodyPose.torso(62, 34, 13).stand(1.4, -8, 2.2, 8).head(-34, .05).aim(1, 0);
    /** Leaning back against two pulls: the chest open, heels dug in ahead. */
    private static final BodyPose HAULING = BodyPose.torso(-20, 0, 0).hips(0, -2.2).stand(3.4, -6.4, 3.4, 2.6).head(14, 0);

    // ---- The throw

    /** The unhurried lean back while the hand, drawn back past the hip, loads. */
    private static final Beats DRAW = Beats
            .from(EASY)
            .to(DRAWN, LOADED, Ease.SMOOTH);

    /** The snap as the leader leaves (the stroke lands as the arm arrives), the kick, then off-centre. */
    private static final Beats CAST = Beats
            .from(LOADED)
            .to(ARRIVED, SNAPPED, Ease.SNAP)
            .hold(2.4F)
            .to(4.4F, KICKED, Ease.SNAP)
            .to(10, OFF, Ease.SMOOTH);

    /** Winding: sat right back against the line with the arm out straight on it. */
    private static final Beats STREAM = Beats
            .from(LOADED)
            .to(2, SNAPPED, Ease.SNAP)
            .to(7, BodyPose.torso(-13, 22, 5).hips(1, -1.7).stand(1.4, -6, 2.6, 3.6).head(8, .1).aim(1, 0), Ease.SMOOTH);

    /** The orb slung sidearm: cocked low behind the hip, whipped round it with the hips behind, then off-centre. */
    private static final Beats CUP = Beats
            .from(BodyPose.torso(2, -40, -12).hips(1.4, -.9).stand(1, -5, 1.6, 4.4).head(0, .2))
            .hold(COCKED)
            .to(SLUNG, BodyPose.torso(20, 36, 10).hips(-.2, 1.7).stand(.5, -6.6, 1.8, 6).head(-8, .1).aim(1, 0), Ease.DRIVE)
            .hold(SLUNG + 1.6F)
            .to(CUP_SETTLED, OFF, Ease.SMOOTH);

    /** Two fingers flicked at it, the hip popped out and the other hand on it. */
    private static final Beats POINT = Beats
            .from(EASY)
            .to(2, BodyPose.torso(-7, 24, -6).hips(1.7, -.4).stand(1.5, -4, 2.6, 3.4).head(-4, .2).aim(1, 0), Ease.SNAP);

    /** One straight, braced shot, knocked back by it, then braced (the combos' and Meteor Strikes'). */
    private static final Beats LANCE = Beats
            .from(BodyPose.torso(5, 24, 3).stand(1, -6, 1.5, 5.5).aim(1, 1))
            .to(ARRIVED, BodyPose.torso(14, 34, 5).hips(0, 1).stand(0, -6, 1, 6.2).aim(1, 1), Ease.SNAP)
            .to(3, BodyPose.torso(-14, 10, 2).hips(0, -1.8).stand(1, -8, 1, 4).aim(1, 1), Ease.SMOOTH)
            .to(6.5F, BodyPose.torso(6, 15, 3).hips(0, -.5).stand(1, -7, 1, 5).aim(1, 1), Ease.SMOOTH);

    /** Calling the strike: right back on a hip with two fingers up at the sky, then the whole body whipped down after them. */
    private static final Beats CALL = Beats
            .from(EASY)
            .to(RAISED, BodyPose.torso(-20, -18, -9).hips(1.8, -.6).lift(1).stand(1.4, -3.4, 2.6, 3).head(-24, .2), Ease.SMOOTH)
            .hold(CALLED - 1)
            .to(CALLED + 1, BodyPose.torso(26, 26, 6).hips(.2, 1.4).stand(1, -6.4, 2, 5.6).head(-8, .1).aim(1, 0), Ease.SNAP)
            .hold(CALLED + 3)
            .to(CALL_SETTLED, OFF, Ease.SMOOTH);

    /** The rear fist snapped out from the shoulder, straight back to a loose guard. */
    private static final Beats CROSS = Beats
            .from(GUARD)
            .to(ARRIVED, BodyPose.torso(14, 36, 6).hips(.3, 1.3).stand(.2, -6, 1, 6).head(-6, .2).aim(1, 0), Ease.SNAP)
            .hold(3)
            .to(8, BodyPose.torso(6, -8, 1).hips(.9, .1).stand(1.8, -4.2, 1.8, 3.2).head(4, .1), Ease.SMOOTH);

    // ---- The close

    /** Straight down behind the palm, held there with the head up while it runs, then pushed back up off it. */
    private static final Beats SHORT = Beats
            .from(BodyPose.torso(-8, -14, -6).hips(.6, -.4).lift(1).stand(1.4, -3.4, 2, 3).head(-6, .1))
            .to(SHUT, DOWN, Ease.DRIVE)
            .hold(LIFTS)
            .to(16, OFF, Ease.SMOOTH);

    /** Out of the air: arched with the hand overhead, then the palm driven down on one long fold. */
    private static final Beats GROUND = Beats
            .from(BodyPose.torso(-16, -14, -5).hips(.8, -.4).lift(.8).stand(1.5, -3.5, 2, 3).head(-14, .2))
            .hold(DRIVE)
            .to(DRIVEN, DOWN.aim(1, 1), Ease.SNAP)
            .hold(9)
            .to(13, OFF, Ease.SMOOTH);

    /** Dropped onto the rear fist on the floor in front, head up on the foe. */
    private static final Beats SLAM = Beats
            .from(BodyPose.torso(-6, -16, -4).lift(1.2).stand(1.4, -3.6, 2, 3.2))
            .to(2, BodyPose.torso(62, 40, 14).hips(0, -.4).stand(1, -8, 1, 8).head(-30, .05).aim(1, 0), Ease.DRIVE)
            .hold(10)
            .to(14, OFF, Ease.SMOOTH);

    /** Arms thrown wide on a lean back with the chest open, then the whole body folded shut on the foe. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-18, 0, -5).hips(1, -.9).stand(2.4, -4.4, 2.4, 3.8).head(-2, 0))
            .to(2, BodyPose.torso(24, 0, 2).hips(0, 1.7).stand(1.6, -6.4, 1.8, 5.4).head(-10, 0), Ease.SNAP)
            .hold(6)
            .to(12, OFF, Ease.SMOOTH);

    // ---- The hold

    /** Up off the palm, and back against it: a line in each hand, heels sliding. */
    private static final Beats KEEP = Beats
            .from(DOWN.aim(0, 0))
            .to(5, HAULING, Ease.SNAP);

    /** Hand over hand, a shoulder to each haul, then bent round the last of it, and the head thrown back as it goes down. */
    private static final Beats DRINK = Beats
            .from(BodyPose.torso(6, 22, 4).hips(.4, .8).stand(1.4, -6, 1.8, 4.4).head(-4, .1))
            .to(HAUL_ONE, BodyPose.torso(-14, -28, -7).hips(.8, -1.6).stand(1.6, -6.2, 2.2, 3.4).head(4, .1), Ease.DRIVE)
            .to(HAUL_TWO, BodyPose.torso(-14, 28, 7).hips(-.8, -1.6).stand(1.6, -6.2, 2.2, 3.4).head(4, .1), Ease.DRIVE)
            .to(HAUL_THREE, BodyPose.torso(22, -10, -4).hips(.4, -.6).stand(2.6, -3.8, 2.6, 3.2).head(18, .4), Ease.DRIVE)
            .to(SWALLOWED, BodyPose.torso(-20, 0, 0).hips(0, .5).lift(1.2).stand(2.6, -3, 2.6, 3).head(-24, 0), Ease.SNAP)
            .to(23, OFF, Ease.SMOOTH);

    /** Both palms on the metal, weight right in behind them. */
    private static final Beats FEED = Beats
            .from(EASY)
            .to(4, BodyPose.torso(26, 6, 2).hips(0, 1.8).stand(1.5, -5, 1.8, 7.4).head(-8, .1).aim(1, 1), Ease.DRIVE);

    /** Bent round a gap no wider than a coin; it catches; then hauled open against it onto the toes. */
    private static final Beats FLASH_ON = Beats
            .from(BodyPose.torso(26, -8, -4).hips(0, -.4).stand(2.4, -3.4, 2.4, 3.2).head(18, .4))
            .hold(STRUCK)
            .to(APART, BodyPose.torso(-17, 0, 0).hips(0, .5).lift(1.4).stand(3, -3.2, 3, 3.2).head(4, 0), Ease.SNAP)
            .hold(17)
            .to(23, OFF, Ease.SMOOTH);

    /** Drawing it in: hands low and wide, then folded round it at the chest on the back hip. */
    private static final Beats COIL = Beats
            .from(BodyPose.torso(6, 0, 0).hips(0, -.3).stand(2.5, -3.5, 2.5, 3).head(6, .2))
            .to(COILED, BodyPose.torso(22, -16, -5).hips(-.8, -.6).stand(2.8, -3.8, 2.8, 3.2).head(14, .4), Ease.SMOOTH);

    /** Thrown open as it goes out of them, then let down off-centre. */
    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(20, 0, 0).stand(2.5, -3.5, 2.5, 3).head(10, .3))
            .to(ARRIVED, BodyPose.torso(-24, 0, 0).hips(0, .5).lift(1.4).stand(2.8, -3, 2.8, 3).head(-16, 0), Ease.SNAP)
            .hold(4)
            .to(12, OFF, Ease.SMOOTH);

    /** Knelt over whoever it is: the palms rubbed, set down, and the jolt throwing them back off their hands. */
    private static final Beats JUMP = Beats
            .from(BodyPose.torso(34, 0, 0).stand(3, -6, 3, 6).head(6, .3))
            .to(RUBBED, BodyPose.torso(40, 0, 0).stand(3, -6, 3, 6).head(12, .4), Ease.SMOOTH)
            .to(JOLTED - 1, BodyPose.torso(60, 0, 0).stand(3, -7, 3, 7).head(-6, .1), Ease.DRIVE)
            .to(JOLTED + 1, BodyPose.torso(4, 0, 0).hips(0, -1.6).stand(3, -6, 3, 4.6).head(4, .1), Ease.SNAP)
            .to(19, BodyPose.torso(18, 0, 0).stand(2.6, -4.6, 2.6, 4).head(10, .3), Ease.SMOOTH);

    /** A flat palm on the conductor, weight into it, while the current runs into the metal. */
    /** Locked and shaking as the current floods in, then flexed out, chest up on the toes. */
    private static final Beats OVERCHARGE = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2.5, -3, 2.5, 3))
            .to(FLOODED, BodyPose.torso(16, 0, 0).hips(0, -.4).stand(3.2, -3.6, 3.2, 3.6).head(12, .3), Ease.SMOOTH)
            .to(FLOODED + 3, BodyPose.torso(-20, 0, 0).lift(1.4).stand(3, -3, 3, 3).head(-14, 0), Ease.SNAP);

    /** The arm thrown dead straight at the metal, the body following it in. */
    private static final Beats HAUL = Beats
            .from(EASY)
            .to(3, BodyPose.torso(18, 28, 4).hips(0, 1.6).stand(.5, -7, .5, 6).head(-6, 0).aim(1, 0), Ease.DRIVE)
            .hold(8)
            .to(12, OFF, Ease.SMOOTH);

    /** The fist yanked back to the shoulder, the whole body thrown back on the line. */
    private static final Beats REEL = Beats
            .from(BodyPose.torso(10, 24, 4).hips(0, .9).stand(1, -5.5, 1.5, 5).aim(1, 0))
            .to(3, BodyPose.torso(-16, -30, -7).hips(.6, -1.6).stand(1.5, -6.4, 1.5, 4).head(-2, .2), Ease.SNAP)
            .to(10, OFF, Ease.SMOOTH);

    // ---- The ride

    /** Thin and straight after their own hands, then swung round side-on with the feet ahead, still sliding. */
    private static final Beats RIDE = Beats
            .from(BodyPose.torso(20, 0, 0).head(-10, .1))
            .to(ARRIVED, BodyPose.torso(42, 0, 0).head(-30, .1), Ease.SNAP)
            .hold(THIN)
            .to(SLID, BodyPose.torso(-15, -46, -12).hips(0, -1.4).stand(2.2, -7, 1.6, 4).head(2, 0), Ease.SNAP);

    /** Coming apart: down and in round the chest while it takes them, then up onto the toes and long, already going after it. */
    private static final Beats BECOME = Beats
            .from(EASY)
            .to(3.2F, BodyPose.torso(30, -30, -9).hips(.7, -1.2).stand(1.6, -4.8, 3, 4.6).head(-16, .1), Ease.SMOOTH)
            .to(DRAWN + .6F, BodyPose.torso(26, 18, 4).hips(0, 1.8).lift(1.3).stand(.4, -5.4, .6, 7.4).head(-22, .05).aim(1, 0), Ease.DRIVE);

    /** Out of it feet first, down low and side-on with a hand to the ground, still sliding; then up, back on a hip, shaking the hand out. */
    private static final Beats REFORM = Beats
            .from(BodyPose.torso(10, -50, -14).hips(0, -1.8).stand(1.6, -7.6, 2.6, 5).head(-6, 0))
            .to(2, BodyPose.torso(44, -40, -16).hips(.4, -.8).stand(1.8, -8, 3, 7.4).head(-30, .05), Ease.SNAP)
            .hold(ElectroGeometry.REFORMED - 1)
            .to(15, BodyPose.torso(-9, -8, -5).hips(1.4, -.6).stand(1.5, -4.2, 2.2, 3.6).head(0, .2), Ease.SMOOTH)
            .to(20, OFF, Ease.SMOOTH);

    /** One foot before the other on a wire no wider than a finger, knees loose, everything above it going from side to side. */
    private static final Beats WIRE = Beats
            .from(BodyPose.torso(10, -20, 0).lift(1).head(4, .1))
            .to(4, BodyPose.torso(4, -34, 0).stand(-1.6, -4.4, -1.6, 4.4).head(4, 0), Ease.SMOOTH);

    /** A line laid behind them: low, side-on, one hand dragged along the floor after them. */
    private static final Beats TRAIL = Beats
            .from(BodyPose.torso(10, -10, 0).hips(0, .6))
            .to(2, BodyPose.torso(36, -40, -16).hips(0, 1).stand(1, -6.6, 2.4, 6).head(-16, 0), Ease.SNAP)
            .hold(7)
            .to(12, BodyPose.torso(6, -10, -2).stand(1.4, -4.4, 1.6, 3.8), Ease.SMOOTH);

    /** Pulled sideways by the bolt (the lean along it is the renderer's): folded after the hands, shoulders twisted along it. */
    private static final Beats STEP = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(ARRIVED, BodyPose.torso(20, 20, 9).head(-14, .05), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(2, 4, 1), Ease.SMOOTH);

    /** Flashback: yanked backward by the bolt, chest first, head left behind. The legs are the arms' ({@code ElectroPoses}). */
    private static final Beats FLASH = Beats
            .from(BodyPose.torso(0, 0, 0))
            .to(ARRIVED, BodyPose.torso(-26, -8, -4).head(16, .1), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(-2, 0, 0), Ease.SMOOTH);

    /** The first current: hunched round the fists while it builds; then thrown up at the sky as the lightning answers. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5))
            .to(AWAKENED * .7F, BodyPose.torso(34, -14, -7).hips(0, -.5).stand(3.4, -3.8, 3.4, 3.6).head(26, .5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-22, 0, 0).hips(0, .4).lift(1.6).stand(2.6, -3, 2.6, 3).head(-22, .2), Ease.SNAP);

    private ElectroMotion() {}

    /** The little shake-out after a snap: the current still in them, gone within four ticks. */
    private static BodyPose shaken(BodyPose shape, float age, float at) {
        float left = Beats.jolt(age, at, 4);
        return left <= 0 ? shape : shape.sway(0, Beats.wave(age, 1.6F, 2.5 * left), Beats.wave(age, 2.2F, 3 * left), 0, 0);
    }

    /** Which side the line pulls from now, from -1 to 1: a tug, a give, then the other hand's turn. The arms ask it too. */
    public static float tug(float age) {
        double turn = Math.sin(age * 2 * Math.PI / 17);
        return (float) (Math.signum(turn) * Math.pow(Math.abs(turn), .6)) * Beats.settled(age, 4);
    }

    /** Which way they are tipping on the wire, from -1 to 1: slow, with a sudden catch in it. The arms ask it too. */
    public static float teeter(float age) {
        return (float) (.75 * Math.sin(age * 2 * Math.PI / 31) + .35 * Math.sin(age * 2 * Math.PI / 11.5)) * Beats.settled(age, 2);
    }

    /** The body for one of its gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case ELECTRO_DRAW -> DRAW.at(age).sway(0, 0, Beats.wave(age, 2.1F, .6 * Beats.between(age, 2, DRAWN)), 0, 0);
            case ELECTRO_CAST -> shaken(CAST.at(age), age, 4.4F);
            // Sat back on the line: every turn wound down it gives a little, then takes it back.
            case ELECTRO_STREAM -> STREAM.at(age).sway(Beats.wave(age, 10, 2.2) * Beats.settled(age, 7), Beats.wave(age, 10, 4) * Beats.settled(age, 7),
                    Beats.wave(age, 5, 1.2) * Beats.settled(age, 7), 0, Beats.wave(age, 10, .5) * Beats.settled(age, 7));
            case ELECTRO_CUP -> shaken(CUP.at(age), age, SLUNG);
            case ELECTRO_POINT -> shaken(POINT.at(age), age, 2);
            case ELECTRO_LANCE -> LANCE.at(age);
            case ELECTRO_CALL -> shaken(CALL.at(age), age, CALLED + 1);
            case ELECTRO_CROSS -> shaken(CROSS.at(age), age, 3);
            case ELECTRO_JAB -> shaken(CROSS.at(age).mirrored(), age, 3);

            case ELECTRO_SHORT -> SHORT.at(age);
            case ELECTRO_GROUND -> GROUND.at(age);
            case ELECTRO_SLAM -> SLAM.at(age);
            case ELECTRO_CLAP -> shaken(CLAP.at(age), age, 2.5F);

            // Pulled round by one side, then by the other; it gets harder.
            case ELECTRO_KEEP -> {
                float pull = tug(age), hard = .7F + .5F * Beats.between(age, 10, 60);
                yield KEEP.at(age).sway(-2 * Math.abs(pull) * hard, 13 * pull * hard, 5 * pull * hard, 1.3 * pull * hard, -.4 * Math.abs(pull));
            }
            case ELECTRO_DRINK -> shaken(DRINK.at(age), age, SWALLOWED);
            case ELECTRO_FEED -> FEED.at(age).sway(Beats.wave(age, 8, 1.6) * Beats.settled(age, 4), Beats.wave(age, 16, 5) * Beats.settled(age, 4), 0, 0, Beats.wave(age, 8, .4) * Beats.settled(age, 4));
            case ELECTRO_FLASH_ON -> {
                BodyPose shape = FLASH_ON.at(age);
                yield age < STRUCK ? shape.sway(Beats.wave(age, 1.3F, .9), 0, 0, 0, 0) : shaken(shape, age, STRUCK);
            }
            case ELECTRO_COIL -> COIL.at(age).sway(0, 0, Beats.wave(age, 1.4F, .3 + 1.2 * Beats.between(age, 0, COILED)), 0, 0);
            case ELECTRO_RELEASE -> shaken(RELEASE.at(age), age, ARRIVED);
            case ELECTRO_JUMP -> shaken(JUMP.at(age), age, JOLTED);
            case ELECTRO_OVERCHARGE -> {
                BodyPose shape = OVERCHARGE.at(age);
                yield age < FLOODED ? shape.sway(Beats.wave(age, 1.2F, .4 + 1.2 * Beats.between(age, 0, FLOODED)), 0, 0, 0, 0)
                        : shaken(shape, age, FLOODED + 3);
            }
            case ELECTRO_HAUL -> HAUL.at(age);
            case ELECTRO_REEL -> REEL.at(age);

            // Carving a little, once they are round.
            case ELECTRO_RIDE -> RIDE.at(age).sway(0, Beats.wave(age, 19, 5) * Beats.settled(age, SLID), Beats.wave(age, 19, 4) * Beats.settled(age, SLID), 0, 0);
            case ELECTRO_BECOME -> BECOME.at(age).sway(Beats.wave(age, 1.3F, .4 + 1.6 * Beats.between(age, 0, DRAWN)), 0, 0, 0, 0);
            case ELECTRO_REFORM -> REFORM.at(age);
            case ELECTRO_WIRE -> WIRE.at(age).sway(2 * Math.abs(teeter(age)), 5 * teeter(age), 11 * teeter(age), -1.2 * teeter(age), 0);
            case ELECTRO_TRAIL -> TRAIL.at(age);
            case ELECTRO_STEP -> STEP.at(age);
            case ELECTRO_FLASH -> FLASH.at(age);

            // Jittering harder as the current climbs, then still, thrown up at the sky.
            case ELECTRO_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 1.6F, .3 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, age < AWAKENED ? Beats.wave(age, 2.3F, .8 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
