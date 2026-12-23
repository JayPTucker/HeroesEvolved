package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;

/**
 * What Volume Two, Chapter One's scenes do with a player's body. The arms are {@code client/RebornPoses}'.
 * <ul>
 *   <li><b>The tracker</b>: how the two of them reach for it, and what it does to them: one gesture on {@link BeamGeometry}'s
 *   beats, for whoever reaches with their main hand, with the other one, or, alone, with both.</li>
 *   <li><b>The iron door</b> ({@link IronDoor}): one gesture for each thing somebody does there, on {@link TowerGeometry}'s
 *   beats. Each begins on the film's tick its constant says, and its clock is the film's from there.</li>
 * </ul>
 */
public final class RebornMotion {
    private RebornMotion() {}

    /** The film's tick the gesture starts on. */
    public static final int STARTS = REACH - 6;
    /** When, by the gesture's own clock: their hands meet, they try to let go, it goes off, it lets go of them, everybody looks. */
    public static final float ON = MEET - STARTS, PULL = HELD - STARTS, FIRES = OFF - STARTS, FREE = SPENT - 6 - STARTS, STILL = LOOKS - STARTS;
    public static final int LASTS = END - STARTS;

    /** Leaning in over the table; hauling back on an arm that won't come; blown against it, and held there; let go of, and looking. */
    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(0, 0, 0).stand(.6, 0, .6, 0))
            .to(ON, BodyPose.torso(17, 13, 2).hips(0, 1.6).stand(1.1, 1.4, 1.2, -2.2).head(-4, .1).aim(1, 1), Ease.SMOOTH)
            .to(PULL, BodyPose.torso(15, 12, 2).hips(0, 1.4).stand(1.1, 1.4, 1.2, -2.2).head(-2, .1).aim(1, 1), Ease.SMOOTH)
            .to(PULL + 6, BodyPose.torso(-3, 20, 5).hips(-.4, -1.5).stand(1.6, 2.6, 1.8, -3.6).head(6, 0).aim(1, 1), Ease.SNAP)
            .to(FIRES - 1, BodyPose.torso(4, 17, 4).hips(-.2, -.6).stand(1.6, 2.6, 1.8, -3.6).head(5, 0).aim(1, 1), Ease.SMOOTH)
            .to(FIRES + 3, BodyPose.torso(-15, 9, 3).hips(0, -2).stand(1.9, 3.4, 2.1, -5.2).head(9, 0).aim(1, 1), Ease.SNAP)
            .to(FREE, BodyPose.torso(-9, 10, 2).hips(0, -1.2).stand(1.9, 3.2, 2.1, -4.8).head(4, 0).aim(1, 1), Ease.SMOOTH)
            .to(FREE + 5, BodyPose.torso(-5, -12, -2).hips(0, -1.4).stand(1.2, .4, 1.4, -2.2).head(3, .2), Ease.SNAP)
            .to(FREE + 20, BodyPose.torso(6, 2, 0).stand(.9, .2, 1, -.8).head(9, .2), Ease.SMOOTH)
            .to(STILL, BodyPose.torso(3, 0, 0).stand(.7, 0, .7, -.4).head(4, 0), Ease.SMOOTH);

    // ---- the iron door

    /** The blows on it, in ticks after the first; and how long after somebody has hold of them they are off it. */
    static final int[] HAMMERS = {0, 13, 25, 36, 46};
    static final int TORN_OFF = 36;
    /** Too late, by its own clock (it starts as the light goes out of them): the first blow, a palm on her window, hauled off it. */
    public static final float STRIKES = TowerGeometry.HITS - TowerGeometry.DIMS, LAYS = TowerGeometry.WINDOW_AT - TowerGeometry.DIMS, TORN = TowerGeometry.DRAGGED - TowerGeometry.DIMS;
    /** The scarf, by its own clock (from {@code CATCHES - 9}): in the hand, and looked at. The shield's (from {@code CURTAINS - 4}): the blast on it, and done. */
    public static final float CAUGHT = 9, BLOWS = TowerGeometry.GONE - TowerGeometry.CURTAINS + 4, EASES = TowerGeometry.BURNS_OUT - TowerGeometry.CURTAINS + 4, DROPS = TowerGeometry.CLOSES - TowerGeometry.CURTAINS + 4;
    /** Lending it the sun, by its own clock (from {@code JOINED - 8}): the blast. Down against it (from {@code WHITE - 14}). */
    public static final float LENT = 9, LENT_BLOWS = TowerGeometry.GONE - TowerGeometry.JOINED + 8;

    /** How far a fist is into its blow: 1 on the iron, 0 drawn back. */
    public static float hammers(float age) {
        float on = 1;
        for (int h : HAMMERS) if (h > 0 && age > STRIKES + h - 8 && age < STRIKES + h + 1) on = 1 - Beats.move(age, STRIKES + h - 8, STRIKES + h - 2.5F, Ease.SMOOTH) + Beats.move(age, STRIKES + h - 2, STRIKES + h, Ease.DRIVE);
        return on;
    }

    private static final BodyPose AT_GLASS = BodyPose.torso(17, 0, 0).hips(0, 1).stand(1.2, -2.4, 1, .8).head(-7, 0), AT_DOOR = BodyPose.torso(11, 0, 0).hips(0, 1.6).stand(1.5, -4.4, 1.3, 2).head(-4, 0);
    private static final Beats GLASS = Beats.from(BodyPose.torso(8, 0, 0)).to(6, AT_GLASS, Ease.SMOOTH),
            CATCH = Beats.from(BodyPose.torso(2, 0, 0)).to(CAUGHT - 2, BodyPose.torso(-7, 20, 4).hips(.3, .4).stand(1.2, .6, 1, -1.6).head(-6, 0), Ease.SMOOTH)
                    .to(CAUGHT + 3, BodyPose.torso(3, 4, 0).stand(1, .2, 1, -1).head(2, 0), Ease.SNAP).to(CAUGHT + 20, BodyPose.torso(6, 0, 0).stand(.8, 0, .8, -.6).head(12, 0), Ease.SMOOTH)
                    .hold(CAUGHT + 36).to(CAUGHT + 48, BodyPose.torso(4, 0, 0).stand(.8, 0, .8, -.6).head(-3, 0), Ease.SMOOTH),
            SLOW = Beats.from(BodyPose.torso(10, 0, 0)).to(8, BodyPose.torso(25, -8, 0).hips(0, 1.6).head(-19, 0), Ease.SNAP),
            TOO_LATE = Beats.from(BodyPose.torso(25, -10, 0).hips(0, 1.6).head(-19, 0)).to(STRIKES - 3, BodyPose.torso(28, 24, 2).hips(0, 2).head(-20, 0), Ease.SMOOTH)
                    .to(STRIKES, BodyPose.torso(8, 4, 0).hips(0, 2.6).stand(1.5, -4.4, 1.3, 2).head(-6, 0), Ease.SNAP).to(STRIKES + 5, AT_DOOR, Ease.SMOOTH).hold(LAYS - 10)
                    .to(LAYS + 4, BodyPose.torso(15, 5, 0).hips(0, 1.8).stand(1.3, -3.4, 1.1, .6).head(-3, 0), Ease.SMOOTH).hold(TORN - 1)
                    .to(TORN + 5, BodyPose.torso(-13, 30, 7).hips(.4, -2).stand(1.6, 4.6, 1.8, -1.4).head(5, -.1), Ease.SNAP).to(TORN + TORN_OFF, BodyPose.torso(-6, 20, 3).hips(0, -1).stand(1.4, 2.4, 1.4, -1).head(3, 0), Ease.SMOOTH),
            DRAG = Beats.from(BodyPose.torso(10, 0, 0)).to(4, BodyPose.torso(24, 0, 0).hips(0, 1.8).head(-10, 0), Ease.DRIVE)
                    .to(9, BodyPose.torso(-15, 0, 4).hips(0, -2.2).stand(1.8, 4.8, 1.6, -1).head(8, 0), Ease.SNAP).to(4 + TORN_OFF, BodyPose.torso(-8, 0, 2).hips(0, -1.4).stand(1.6, 3, 1.4, -1).head(4, 0), Ease.SMOOTH),
            SHIELD = Beats.from(BodyPose.torso(6, 0, 0)).to(5, BodyPose.torso(13, 0, 0).hips(0, 1).stand(1.8, -5, 1.6, 3.4).head(-9, 0), Ease.SNAP).hold(BLOWS - 1)
                    .to(BLOWS + 3, BodyPose.torso(-10, 0, 0).hips(0, -1.8).stand(1.9, -6.6, 1.7, 3).head(8, 0), Ease.SNAP).to(BLOWS + 16, BodyPose.torso(29, 0, 0).hips(0, 1.8).stand(2.1, -7.6, 1.9, 4.4).head(-19, 0), Ease.SMOOTH)
                    .hold(EASES).to(DROPS, BodyPose.torso(14, 0, 0).hips(0, .6).stand(1.8, -4.4, 1.6, 2.4).head(-6, 0), Ease.SMOOTH).to(DROPS + 14, BodyPose.torso(32, 4, 0).hips(0, -.6).stand(1.8, -1.6, 1.6, 1.2).head(12, 0), Ease.SMOOTH),
            LEND = Beats.from(BodyPose.torso(10, 0, 0)).to(LENT, BodyPose.torso(15, 14, 0).hips(0, 1.2).stand(1.4, -3.6, 1.2, 2.2).head(-6, 0), Ease.SMOOTH).hold(LENT_BLOWS - 1)
                    .to(LENT_BLOWS + 3, BodyPose.torso(-4, 18, 3).hips(0, -.8).stand(1.7, -4.6, 1.5, 2.6).head(6, .1), Ease.SNAP).to(LENT_BLOWS + 18, BodyPose.torso(23, 17, 0).hips(0, 1.6).stand(1.9, -6, 1.7, 3.6).head(-8, .1), Ease.SMOOTH),
            COVER = Beats.from(BodyPose.torso(8, 0, 0)).to(8, BodyPose.torso(20, -14, 0).stand(1.6, -1.6, 1.6, 2.6).head(6, .2), Ease.SMOOTH)
                    .to(26, BodyPose.torso(47, -22, 0).hips(0, -1.6).stand(3.4, -4.4, 3.4, 4.6).head(16, .3), Ease.SNAP),
            SCARF = Beats.from(BodyPose.torso(10, 0, 0)).to(16, BodyPose.torso(13, 0, 0).stand(.8, 0, .8, -.6).head(21, 0), Ease.SMOOTH).hold(36).to(46, BodyPose.torso(8, 0, 0).stand(.8, 0, .8, -.6).head(3, 0), Ease.SMOOTH)
                    .hold(92).to(112, BodyPose.torso(15, 0, 0).stand(.8, 0, .8, -.6).head(20, 0), Ease.SMOOTH);

    /** How hard the blast leans on whoever holds it back, 0 to 1. */
    public static float strains(float since) { return Beats.settled(since, 0) * (1 - Beats.move(since, EASES - BLOWS, DROPS - BLOWS, Ease.SMOOTH)); }

    /** How hard it shakes them at {@code age}: more and more until it goes off, and all the while it does. */
    public static float shakes(float age) {
        return Beats.settled(age, PULL) * .35F + .65F * Beats.move(age, PULL + 6, FIRES + 2, Ease.SMOOTH) - (age > FREE ? 1 : 0) * (.35F * Beats.settled(age, PULL) + .65F);
    }

    public static BodyPose body(ArmPose pose, float age) {
        return pose.name().startsWith("RB_TOUCH") ? touch(pose, age) : switch (pose) {
            case RB_GLASS -> GLASS.at(age).sway(Beats.wave(age, 9, 2), Beats.wave(age, 13, 5), 0, Beats.wave(age, 13, .4), 0);
            case RB_CATCH -> CATCH.at(age).sway(Beats.wave(age, 46, .8), 0, 0, 0, 0);
            case RB_SLOW -> SLOW.at(age).sway(0, Beats.wave(age, 40, 11), 0, 0, 0);
            case RB_TOO_LATE -> {
                float back = age > STRIKES ? 1 - hammers(age) : 0, late = Beats.settled(age, STRIKES + 50) * (1 - Beats.move(age, TORN - 2, TORN, Ease.SMOOTH));
                // Each blow is thrown from the hips; and by the window they are only breathing hard.
                yield TOO_LATE.at(age).sway(-15 * back + 2.2 * late * Math.sin(age * .55), 9 * back, 0, 0, -1.6 * back);
            }
            case RB_DRAG -> DRAG.at(age).sway(0, Beats.wave(age, 10, 4), 0, 0, 0);
            case RB_SHIELD -> SHIELD.at(age).sway(Beats.wave(age, 2.7F, 1.6) * strains(age - BLOWS), Beats.wave(age, 3.7F, 1.3) * strains(age - BLOWS), 0, 0, 0);
            case RB_LEND -> LEND.at(age).sway(Beats.wave(age, 3.1F, 1.4) * strains(age - LENT_BLOWS), 0, 0, 0, 0);
            case RB_COVER -> COVER.at(age).sway(Beats.wave(age, 3.3F, 1.2) * strains(age - 24), 0, 0, 0, 0);
            case RB_SCARF -> SCARF.at(age).sway(Beats.wave(age, 38, 1.1), 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
    private static BodyPose touch(ArmPose pose, float age) {
        BodyPose touch = TOUCH.at(age).sway(Beats.wave(age, 2.3F, 1.3) * shakes(age), Beats.wave(age, 3.1F, 1.1) * shakes(age), 0, 0, 0);
        return switch (pose) {
            // The same reached for with the other hand: turned the other way.
            case RB_TOUCH_OFF -> new BodyPose(touch.fold(), -touch.turn(), -touch.tilt(), -touch.side(), touch.rise(), touch.ahead(), touch.feet(), touch.offOut(), touch.offAhead(),
                    touch.mainOut(), touch.mainAhead(), touch.nod(), touch.follow(), touch.offAim(), touch.mainAim());
            case RB_TOUCH_BOTH -> new BodyPose(touch.fold(), touch.turn() * .15F, 0, 0, touch.rise(), touch.ahead(), touch.feet(), touch.mainOut(), touch.mainAhead(),
                    touch.offOut(), touch.offAhead(), touch.nod(), touch.follow(), 1, 1);
            default -> touch;
        };
    }
}
