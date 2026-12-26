package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.UndonePoses.Limbs;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;
import static com.jayptucker.heroesevolved.endgame.TriesMotion.*;

/**
 * The arms (and the legs, sat down) of everyone they were every other time they tried, in third person (from {@code PowerArmPoses}): the
 * film shows them from outside from first to last. The timing is {@link com.jayptucker.heroesevolved.endgame.TriesMotion}'s, which
 * bends the body under these; the numbers are {@link UndonePoses}'s kind ({@link Limbs}).
 */
public final class TriesPoses {
    private TriesPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) { case END_COMES, END_GOES, END_TELLS, END_HEARS, END_SITS, END_MARKS, END_RAGES, END_LAST -> true; default -> false; };
    }

    // The sword in their hand, down by their side; and the other hand.
    private static final double[] EASY = {-.22, .05, .1, -.06, 0, .12};

    private static final Limbs COMES = Limbs.from(-1.5, .1, .5, -1.7, .1, .55)
            // On the sword and a fist.
            .to(DOWN, Ease.DRIVE, -.62, .2, .15, -.3, .05, .12)
            .hold(9)
            .to(SEES, Ease.SMOOTH, -.7, .25, .1, -.85, .3, .05)
            .to(UP - 5, Ease.DRIVE, -.45, .1, .15, -.75, .15, .1)
            .to(UP, Ease.SMOOTH, EASY);

    private static final Limbs GOES = Limbs.from(EASY)
            .to(BACK, Ease.SMOOTH, -2.85, .3, .1, -2.5, .75, 0)
            .to(GO - 1, Ease.SNAP, -.45, .55, 0, -.4, .6, 0);

    private static final Limbs TELLS = Limbs.from(EASY)
            // The other hand out to the side, back at it; the sword up between the two of them, to be looked at, and that hand at it, twice; and
            // both of them up and away from it.
            .to(THERE, Ease.SMOOTH, -.3, .1, .16, -1.35, -.95, .1)
            .hold(THERE + 5)
            .to(HERE, Ease.SMOOTH, -1.36, .12, .06, -1.45, .15, .05)
            .to(CHOPS, Ease.SNAP, -1.3, .12, .06, -.92, .3, .02)
            .to(CHOPS + 3, Ease.SMOOTH, -1.36, .12, .06, -1.45, .2, .05)
            .to(AGAIN, Ease.SNAP, -1.28, .12, .06, -.9, .3, .02)
            .to(NO_USE, Ease.SMOOTH, -.7, -.1, .5, -.75, -.15, .75)
            .hold(NO_USE + 6)
            .to(TOLD, Ease.SMOOTH, EASY);

    private static final Limbs HEARS = Limbs.from(-.18, .05, .1, -.1, .1, .14)
            // The hand to the brow, and down off it again.
            .to(22, Ease.SMOOTH, -.2, .05, .1, -2.25, .62, 0)
            .hold(30)
            .to(42, Ease.SMOOTH, -.16, 0, .14, -.3, .3, .1)
            .hold(50)
            .to(HEARD, Ease.SMOOTH, -.18, .05, .1, -.1, .1, .14);

    /** The legs straight out before them, a little apart; the sword across them, the other arm over it. */
    private static final double[] SAT = {-.82, .42, 0, -.95, .5, 0, -1.42, .12, -1.5, .2};

    private static final double[] SCRATCHES = {-.42, .1, .05, -.5, .1, .16};

    private static final Limbs RAGES = Limbs.from(-.6, .3, .1, -.7, .3, .1)
            .to(DRAWN, Ease.SMOOTH, -.9, .75, 0, -1.1, .8, 0)
            .to(FLUNG, Ease.SNAP, -.55, -.2, 1.15, -.7, -.2, 1.2)
            .hold(SPENT - 7)
            .to(SPENT, Ease.SMOOTH, -.5, .1, .1, -2.35, .6, 0)
            .hold(RAGED - 8)
            .to(RAGED, Ease.SMOOTH, -.6, .3, .1, -.7, .3, .1);

    /** The blade upright before their eyes, and two fingers of the other hand along it. */
    private static final double[] REGARDED = {-1.34, .42, 0, -1.46, .62, 0};
    private static final Limbs LAST = Limbs.from(-.3, .05, .14, -.05, 0, .12)
            .hold(RAISES)
            .to(SEEN, Ease.SMOOTH, REGARDED)
            .hold(IN)
            .to(OUT, Ease.SMOOTH, -1.42, .4, 0, -1.55, .58, 0)
            .to(SUNK, Ease.SMOOTH, -1.2, .4, 0, -.42, .3, .06)
            .hold(SINKS)
            .to(SINKS + 11, Ease.SMOOTH, -.4, .12, .12, -.1, .05, .12)
            .hold(SWORE)
            .to(SWORE + 4, Ease.DRIVE, -.34, .1, .14, -.2, .1, .16)
            .hold(SET)
            .to(LIFTS, Ease.SMOOTH, -.7, .2, .2, -.5, .5, .1)
            .to(HIGH, Ease.SMOOTH, -2.85, .3, .1, -2.5, .75, 0)
            .to(CUTS, Ease.SNAP, -.45, .55, 0, -.4, .6, 0);

    public static void third(PlayerModel<?> model, ArmPose pose, int id, ModelPart main, ModelPart off, float inward) {
        limbs(model, pose, ClientArmPoseState.ageTicks(id), main, off, inward);
    }

    /** The same at an {@code age} of the caller's own. */
    public static void limbs(PlayerModel<?> model, ArmPose pose, float age, ModelPart main, ModelPart off, float inward) {
        float[] v = switch (pose) {
            case END_COMES -> COMES.at(age);
            case END_GOES -> GOES.at(age);
            case END_TELLS -> TELLS.at(Mth.positiveModulo(age, TOLD));
            case END_HEARS -> HEARS.at(Mth.positiveModulo(age, HEARD));
            case END_SITS -> Limbs.from(SAT).at(age);
            case END_MARKS -> Limbs.from(SCRATCHES).at(age);
            case END_RAGES -> RAGES.at(Mth.positiveModulo(age, RAGED));
            case END_LAST -> LAST.at(age);
            default -> throw new IllegalArgumentException(pose.name());
        };
        switch (pose) {
            case END_SITS -> { v[0] += .03F * Mth.sin(age * .18F); v[3] += .03F * Mth.sin(age * .18F + .6F); }
            case END_MARKS -> {
                // Drawn toward them, and lifted back out to where the next one starts.
                float at = Mth.positiveModulo(age, STROKE) / STROKE, along = at < .6F ? at / .6F : 1 - Beats.ease(Ease.SMOOTH, (at - .6F) / .4F);
                v[0] += -.24F + .46F * along - (at < .6F ? 0 : .16F * Mth.sin((at - .6F) / .4F * Mth.PI));
                v[1] += .16F * along;
            }
            case END_RAGES -> {
                float at = Mth.positiveModulo(age, RAGED), out = Beats.between(at, FLUNG - 1, FLUNG) * (1 - Beats.between(at, SPENT - 7, SPENT - 3));
                v[0] += .05F * out * Mth.sin(age * 2.9F);
                v[3] += .05F * out * Mth.sin(age * 2.6F + 1);
            }
            default -> { }
        }
        UndonePoses.put(model, v, main, off, inward);
    }
}
