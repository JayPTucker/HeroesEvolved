package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.PartingGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;
import static com.jayptucker.heroesevolved.endgame.UndoneMotion.*;

/**
 * The arms (and the legs, off the ground) in the ending that is undone, in third person (from {@code PowerArmPoses}): its film
 * shows everyone from outside from first to last, so there is no first person of it. The timing is
 * {@link com.jayptucker.heroesevolved.endgame.UndoneMotion}'s, which bends the body under these.
 */
public final class UndonePoses {
    private UndonePoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) { case END_ONSET, END_HURLED, END_BRACED, END_WITNESS, END_STAYS, END_BACKSTAB, END_PARTING -> true; default -> false; };
    }

    /**
     * Where the limbs are at ages in ticks: for the arm that holds a weapon and then the other, how far it is raised ahead
     * (below 0; over the head past -2.6), how far it is turned in across the body, and how far out to its side; and for the leg
     * under each, how far it is raised ahead and out. Without legs, they are the stance's.
     */
    static final class Limbs {
        private record Key(float age, float[] at, Ease ease) {}
        private final List<Key> keys = new ArrayList<>();

        static Limbs from(double... at) { Limbs l = new Limbs(); return l.to(0, Ease.SMOOTH, at); }

        Limbs to(double age, Ease ease, double... at) {
            float[] v = new float[10];
            for (int i = 0; i < 10; i++) v[i] = i < at.length ? (float) at[i] : i < 6 ? 0 : Float.NaN;
            keys.add(new Key((float) age, v, ease));
            return this;
        }
        Limbs hold(double age) { Key last = keys.getLast(); keys.add(new Key((float) age, last.at, Ease.SMOOTH)); return this; }

        float[] at(float age) {
            for (int i = 1; i < keys.size(); i++) {
                Key b = keys.get(i), a = keys.get(i - 1);
                if (age >= b.age) continue;
                float k = Beats.move(age, a.age, b.age, b.ease);
                float[] out = new float[10];
                // (A leg that only one end says anything about is the stance's from the start.)
                for (int j = 0; j < 10; j++) out[j] = Mth.lerp(k, a.at[j], b.at[j]);
                return out;
            }
            return keys.getLast().at.clone();
        }
    }

    private static final double[] READY = {-.95, .25, .2, -.8, .35, .15};
    private static final Limbs ONSET = Limbs.from(READY)
            .to(LANDS - 2.4, Ease.SMOOTH, -2.75, -.1, .35, -.7, .3, .3)
            .to(LANDS, Ease.SNAP, -.75, .35, .05, .45, 0, .4)
            .to(BLOW + LANDS - 2.6, Ease.SMOOTH, -.6, .5, .1, -1.3, .9, -.1)
            .to(BLOW + LANDS, Ease.SNAP, .4, 0, .45, -1.45, -.35, .35)
            .to(2 * BLOW + LANDS - 2.4, Ease.SMOOTH, .75, -.1, .45, -1.05, .3, .1)
            .to(2 * BLOW + LANDS, Ease.SNAP, -1.6, .15, .02, .55, 0, .4)
            .to(ROUND, Ease.SMOOTH, READY);

    private static final Limbs HURLED = Limbs
            // Everything left behind the middle of them, out toward him.
            .from(-1.9, .1, .1, -1.7, .1, .15, -1.05, .1, -.95, .15)
            .to(3, Ease.SMOOTH, -1.7, .1, .15, -1.95, .1, .2, -1.15, .1, -.85, .2)
            .to(7, Ease.SNAP, -2.7, 0, .7, -2.2, 0, .95, -.25, .25, .2, .3)
            .to(AIR - 6, Ease.SMOOTH, -2.3, 0, 1.0, -2.6, 0, .75, -.6, .2, -.1, .3)
            // An arm under them, and in; then thrown out again by every turn.
            .to(AIR, Ease.DRIVE, -1.5, .5, .3, -2.4, .2, .3, -.9, .1, -.5, .15)
            .to(AIR + 6, Ease.SMOOTH, -.9, .7, .1, -1.5, .5, .3, -1.35, .1, -1.1, .1)
            .to(AIR + 12, Ease.SMOOTH, -1.9, .1, .9, -.7, .5, .2, -.6, .3, -1.2, .1)
            .to(AIR + 18, Ease.SMOOTH, -.7, .5, .3, -1.8, .1, 1.0, -1.0, .1, -.3, .35)
            .to(LIES - 6, Ease.SMOOTH, -2.1, .1, .7, -1.2, .2, .8, -.2, .2, -.15, .15)
            .to(LIES, Ease.SMOOTH, -2.35, .2, .45, -1.1, .3, .75, .05, .12, .02, .2);

    private static final double[] DOWN = {-2.35, .2, .45, -1.1, .3, .75, .05, .12, .02, .2}, UNDER = {-1.35, .1, .15, -1.5, .1, .2, .1, .1, -.35, .12};
    private static final Limbs BRACED = Limbs.from(DOWN)
            .to(HANDS, Ease.SMOOTH, UNDER)
            .to(KNEE, Ease.SMOOTH, -.75, .4, .05, -.5, 0, .2)
            .hold(KNEE + 9)
            .to(FEET, Ease.SMOOTH, -.35, .1, .15, -.15, 0, .3)
            .hold(LEANS - 6)
            .to(LEANS + 4, Ease.DRIVE, -1.85, .85, 0, .3, 0, .45)
            .hold(BURNING)
            .to(BURNING + 8, Ease.SMOOTH, -1.35, .1, .5, -.35, 0, .7)
            .to(BONE, Ease.SMOOTH, -.95, -.1, 1.05, -.8, -.1, 1.1);

    private static final Limbs WITNESS = Limbs.from(DOWN)
            .to(HANDS, Ease.SMOOTH, UNDER)
            .to(KNEE, Ease.SMOOTH, -.5, 0, .12, -.8, .45, .05)
            .hold(SHIELDS)
            .to(SHIELDS + 9, Ease.SMOOTH, -.5, 0, .14, -1.95, .75, 0)
            .hold(FLASH)
            .to(FLASH + 2, Ease.SNAP, -1.6, .9, 0, -2.0, .95, 0)
            .to(SEES + 1, Ease.SMOOTH, -.7, .3, .1, -1.5, .5, .1)
            // A hand out to them.
            .to(REACHES + 2, Ease.SMOOTH, -1.62, -.05, .02, -.55, .1, .25)
            .to(COMES + 6, Ease.SMOOTH, -1.3, 0, .2, -.9, .1, .3);

    private static final float STOPS = THROWS_UP;
    private static final Limbs STAYS = Limbs.from(-1.3, 0, .2, -.9, .1, .3)
            .to(5, Ease.SMOOTH, -.7, .2, .35, -.6, .2, .4)
            .to(STOPS, Ease.SNAP, -1.72, .06, .12, -1.62, .06, .14)
            .hold(LOWERS)
            .to(LOWERS + 12, Ease.SMOOTH, -.7, .05, .16, -.95, .1, .16)
            .to(STANDING, Ease.SMOOTH, -.04, 0, .1, -.06, 0, .12)
            .hold(DREW - 13)
            // The blade out before them, low; back over the shoulder in both hands; and down through all of it.
            .to(DREW, Ease.SMOOTH, -.75, .1, .25, -.1, 0, .22)
            .hold(RAISED - 9)
            .to(RAISED, Ease.SMOOTH, -2.85, .3, .1, -2.5, .75, 0)
            .to(CUTS, Ease.SNAP, -.45, .55, 0, -.4, .6, 0);

    /** The sword in the hand, down by their side; and the other hand. */
    private static final double[] LOW = {-.2, .05, .12, -.06, 0, .12};
    /** (Once it is in him the fists are put on the grip itself: BodyMotion.hold.) */
    private static final Limbs BACKSTAB = Limbs.from(-.15, .35, .3, -.55, .75, 0)
            .to(IN - 2, Ease.SMOOTH, .1, .3, .35, -.35, .8, 0)
            .to(IN, Ease.DRIVE, -.78, .23, 0, -.62, .5, 0)
            .hold(GO + 1)
            .to(GO + 5, Ease.SNAP, -.62, .35, .05, -.56, .5, .02)
            // Out, and low behind them, the other hand between them and him.
            .to(OUT + 5, Ease.SMOOTH, .15, .25, .42, -.72, .15, .12)
            .to(OUT + 14, Ease.SMOOTH, LOW)
            .hold(LIGHT)
            .to(LIGHT + 3, Ease.SNAP, .1, .2, .5, -2.05, .95, 0)
            .hold(LIGHT + 38)
            .to(LIGHT + 60, Ease.SMOOTH, LOW);

    private static final Limbs PARTING = Limbs.from(LOW)
            .hold(PartingGeometry.ASKS + 20)
            .to(PartingGeometry.ASKS + 40, Ease.SMOOTH, -.08, 0, .1, .02, 0, .1)
            .hold(PartingGeometry.HEARS)
            // A hand half out to him, open, with nothing in it; and down, with nothing said; and a little way out again as it is.
            .to(PartingGeometry.HEARS + 12, Ease.SMOOTH, -.12, 0, .12, -.92, .02, .16)
            .hold(PartingGeometry.HEARS + 16)
            .to(PartingGeometry.HEARS + 30, Ease.SMOOTH, -.06, 0, .1, -.1, 0, .1)
            .hold(PartingGeometry.SORRY - 2)
            .to(PartingGeometry.SORRY + 9, Ease.SMOOTH, -.24, .05, .1, -.42, .05, .2)
            .hold(PartingGeometry.LAUGHS + 8)
            .to(PartingGeometry.GOES - 4, Ease.SMOOTH, LOW)
            // It is going.
            .to(PartingGeometry.GOES + 7, Ease.SMOOTH, -.2, .05, .12, -1.28, .42, .02)
            .hold(PartingGeometry.GOES + 15)
            .to(PartingGeometry.GOES + 29, Ease.SMOOTH, -.12, 0, .2, -.2, 0, .24);

    private static Limbs of(ArmPose pose) {
        return switch (pose) { case END_ONSET -> ONSET; case END_HURLED -> HURLED; case END_BRACED -> BRACED; case END_WITNESS -> WITNESS; case END_STAYS -> STAYS; case END_BACKSTAB -> BACKSTAB; case END_PARTING -> PARTING; default -> throw new IllegalArgumentException(pose.name()); };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, ModelPart main, ModelPart off, float inward) {
        limbs(model, pose, ClientArmPoseState.ageTicks(id), main, off, inward);
    }

    /** The same at an {@code age} of the caller's own (tools/cut-stills.py draws these with no game running). Nothing here runs on any other clock: it all has to run backwards. */
    public static void limbs(PlayerModel<?> model, ArmPose pose, float age, ModelPart main, ModelPart off, float inward) {
        float[] v = of(pose).at(pose == ArmPose.END_ONSET ? Mth.positiveModulo(age, ROUND) : age);
        switch (pose) {
            case END_HURLED -> {
                // Off the ground nothing about them is still.
                float loose = Beats.between(age, 5, 8) * (1 - Beats.between(age, LIES - 12, LIES - 3));
                v[0] += .2F * loose * Mth.sin(age * 1.05F);
                v[3] -= .22F * loose * Mth.sin(age * .93F + 1);
                v[6] += .24F * loose * Mth.sin(age * .8F);
                v[8] -= .24F * loose * Mth.sin(age * .8F + .7F);
            }
            case END_BRACED -> {
                float in = Beats.between(age, LEANS, LEANS + 6), burns = Beats.between(age, BURNING, BURNING + 4);
                v[0] += in * (1 - burns) * .12F * jolted(age) + .05F * burns * Mth.sin(age * 2.9F);
                v[3] += in * (1 - burns) * .2F * jolted(age) + .05F * burns * Mth.sin(age * 2.6F + 1);
            }
            case END_WITNESS -> { if (age < FLASH) v[3] += .14F * jolted(age) * Beats.between(age, SHIELDS, SHIELDS + 9); }
            case END_STAYS -> {
                // All of it, held off at the end of two arms.
                float strain = Beats.between(age, STOPS - 1, STOPS) * (1 - Beats.between(age, LOWERS, LOWERS + 8));
                v[0] += .03F * strain * Mth.sin(age * 2.7F);
                v[3] += .03F * strain * Mth.sin(age * 3.1F + 1);
            }
            default -> { }
        }
        put(model, v, main, off, inward);
    }

    /** The limbs as {@code v} has them ({@link Limbs}). */
    static void put(PlayerModel<?> model, float[] v, ModelPart main, ModelPart off, float inward) {
        set(main, v[0], inward * v[1], -inward * v[2]);
        set(off, v[3], -inward * v[4], inward * v[5]);
        if (Float.isNaN(v[6]) || Float.isNaN(v[8])) return;
        ModelPart mainLeg = main == model.rightArm ? model.rightLeg : model.leftLeg, offLeg = mainLeg == model.rightLeg ? model.leftLeg : model.rightLeg;
        set(mainLeg, v[6], 0, -inward * v[7]);
        set(offLeg, v[8], 0, inward * v[9]);
    }

    private static float jolted(float age) { return Beats.jolt(Mth.positiveModulo(age, UndoneGeometry.EVERY), 0, UndoneGeometry.EVERY * .8F); }

    private static void set(ModelPart part, float x, float y, float z) { part.xRot = x; part.yRot = y; part.zRot = z; }
}
