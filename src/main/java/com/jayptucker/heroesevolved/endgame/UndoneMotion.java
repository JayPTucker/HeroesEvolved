package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import net.minecraft.util.Mth;

import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;

/**
 * How the players' bodies move in the ending that is undone ({@link UndoneGeometry}): all of them on him, blow after blow;
 * thrown off him, over and over along the ground; getting up out of it to see what he is about to do; burnt where they
 * stand; and the one who sees all of it, stops it with the fire a step away, and goes back. And that one again, later, with
 * the sword through his back. The arms are in {@code client/UndonePoses}, whole-body turns come from {@link #whole}, and
 * {@code client/hole/UndoneFilm} says who is doing which of them, and how far into it they are: nothing else ever does.
 */
public final class UndoneMotion {
    private UndoneMotion() {}

    // Blow after blow: over the top, back across with the other side of them, and straight in with everything behind it.

    /** One round of it, three blows. */
    public static final float ROUND = 3 * BLOW;
    private static final BodyPose LEFT_IT = BodyPose.torso(6, -4, 0).hips(0, .2).stand(1.6, -3.6, 1.6, 3).head(2, .3);
    private static final Beats ONSET = Beats
            .from(LEFT_IT)
            .to(LANDS - 2.4F, BodyPose.torso(-15, -30, 5).hips(0, -1.3).stand(1.7, -4, 1.7, 2.6).head(-6, .4), Ease.SMOOTH)
            .to(LANDS, BodyPose.torso(33, 26, -3).hips(0, 2.6).stand(1.7, -6.2, 1.7, 4.8).head(-10, .2), Ease.SNAP)
            .to(BLOW + LANDS - 2.6F, BodyPose.torso(12, 38, -7).hips(.5, .2).stand(1.7, -4.4, 1.7, 3.4).head(-2, .3), Ease.SMOOTH)
            .to(BLOW + LANDS, BodyPose.torso(14, -36, 8).hips(-.5, 2).stand(1.7, -5.2, 1.7, 4.6).head(-4, .2), Ease.SNAP)
            .to(2 * BLOW + LANDS - 2.4F, BodyPose.torso(16, -42, 2).hips(0, -1.8).stand(1.8, -5, 1.8, 2.2).head(-4, .4), Ease.SMOOTH)
            .to(2 * BLOW + LANDS, BodyPose.torso(23, 24, 0).hips(0, 3.1).stand(1.6, -7.6, 1.6, 6).head(-12, .2), Ease.SNAP)
            .to(ROUND, LEFT_IT, Ease.SMOOTH);

    // Thrown: in the air until the first, and rolling until the second, however long either really takes them (UndoneFilm).

    public static final float AIR = 20, LIES = 50;
    /** Folded round what threw them; wide open; and tucked for the ground. */
    private static final Beats HURLED = Beats
            .from(BodyPose.torso(46, 0, 0).hips(0, -3).head(16, .4))
            .to(2.4F, BodyPose.torso(38, -8, 4).hips(0, -2.6).head(20, .4), Ease.SMOOTH)
            .to(6.5F, BodyPose.torso(-30, 12, -7).head(-32, .5), Ease.SNAP)
            .to(AIR - 5, BodyPose.torso(-20, -10, 8).head(-20, .5), Ease.SMOOTH)
            .to(AIR, BodyPose.torso(26, 6, -4).head(30, .6), Ease.DRIVE)
            .to(AIR + 5, BodyPose.torso(52, -12, 9).head(34, .6), Ease.SMOOTH)
            .to(AIR + 14, BodyPose.torso(30, 16, -12).head(20, .6), Ease.SMOOTH)
            .to(LIES - 9, BodyPose.torso(16, -14, 9).head(8, .5), Ease.SMOOTH)
            .to(LIES, BodyPose.torso(2, 0, 0).head(-4, .3), Ease.SMOOTH);

    // Off the ground again, from lying on their front: on their hands; on a knee.

    public static final float HANDS = 13, KNEE = 27;
    private static final BodyPose KNELT = BodyPose.torso(34, -12, 5).hips(-.3, 1).stand(2, -10, 2.2, 9).head(-26, .25);
    private static final BodyPose PUSHED = BodyPose.torso(-26, 8, 6).hips(0, 0).head(-34, .3);

    // Everybody else: up on their feet by the first, leaning into the waves off him from the next, an arm up; then burnt.

    public static final float FEET = 56, LEANS = 104;
    /** The fire has reached them; and there is nothing left of them but bone. */
    public static final float BURNING = 200, BONE = 220;
    private static final BodyPose BRACING = BodyPose.torso(26, -16, 3).hips(0, -1.4).stand(2, -7, 2.2, 5.6).head(12, .2);
    private static final Beats BRACED = Beats
            .from(BodyPose.torso(2, 0, 0).head(-4, .3))
            .to(HANDS, PUSHED, Ease.SMOOTH)
            .to(KNEE, KNELT, Ease.SMOOTH)
            .hold(KNEE + 9)
            .to(FEET, BodyPose.torso(20, 10, -3).hips(0, .8).stand(1.8, -4.4, 1.8, 3.6).head(-14, .3), Ease.SMOOTH)
            .hold(LEANS - 6)
            .to(LEANS + 4, BRACING, Ease.DRIVE)
            .hold(BURNING)
            // It has them: the arm that kept it off goes, and the rest of them after it, open to it from the chest.
            .to(BURNING + 7, BodyPose.torso(-6, 8, -3).hips(0, -1.8).stand(1.9, -6, 2, 4).head(-14, .3), Ease.SMOOTH)
            .to(BONE, BodyPose.torso(-25, 4, 2).hips(0, .6).stand(1.8, -5, 1.8, 3).head(-34, .3), Ease.SMOOTH);

    // The one who sees it. On a knee from the first; an arm up from the second; he goes, and it is thrown across their eyes; then
    // what they can see over it; and a hand out to them, that is nowhere near.

    public static final float SHIELDS = 96, FLASH = 1000, SEES = FLASH + 5, REACHES = FLASH + 11, COMES = FLASH + 19;
    private static final BodyPose SHIELDED = BodyPose.torso(40, -26, 7).hips(-.4, 0).stand(2, -10, 2.4, 9.4).head(16, .2);
    private static final Beats WITNESS = Beats
            .from(BodyPose.torso(2, 0, 0).head(-4, .3))
            .to(HANDS, PUSHED, Ease.SMOOTH)
            .to(KNEE, KNELT, Ease.SMOOTH)
            .hold(SHIELDS)
            .to(SHIELDS + 9, BodyPose.torso(30, -18, 5).hips(-.4, .4).stand(2, -10, 2.4, 9.4).head(-10, .2), Ease.SMOOTH)
            .hold(FLASH)
            .to(FLASH + 2, SHIELDED, Ease.SNAP)
            .to(SEES, BodyPose.torso(26, -16, 5).hips(-.3, .8).stand(2, -10, 2.4, 9.4).head(-12, .2), Ease.SMOOTH)
            .to(REACHES, BodyPose.torso(20, 18, -3).hips(0, 2.4).stand(2, -10, 2.4, 9.4).head(-20, .1), Ease.SMOOTH)
            .to(COMES + 6, BodyPose.torso(4, 6, 0).hips(0, -.6).stand(2, -10, 2.4, 9.4).head(-24, .1), Ease.SMOOTH);

    // It stops. Both hands out at it, up off the knee behind them; what is left of the strength going out of them as they look;
    // the sword; and the cut that takes them back. (Ages from THROWS_UP before it stops: UndoneFilm.)

    public static final int THROWS_UP = 11;
    private static final float STOPS = THROWS_UP, AT = -STOP + THROWS_UP;
    public static final float LOWERS = STOPS + 15, STANDING = STOPS + 36, SAID = SAYS + AT, DREW = DRAWS + 12 + AT, RAISED = TriesGeometry.FIRST - 7 + AT, CUTS = TriesGeometry.FIRST - 1 + AT;
    private static final Beats STAYS = Beats
            .from(BodyPose.torso(8, 8, 0).hips(0, -.4).stand(2, -10, 2.4, 9.4).head(-24, .1))
            .to(5, BodyPose.torso(-10, -14, 0).hips(0, -2).stand(2, -9, 2.4, 8).head(-10, .2), Ease.SMOOTH)
            .to(STOPS, BodyPose.torso(24, 0, 0).hips(0, 2.2).stand(2.2, -7.8, 2.2, 6.6).head(-22, .1), Ease.SNAP)
            .to(STOPS + 9, BodyPose.torso(18, 0, 0).hips(0, 1.2).stand(2.2, -7.4, 2.2, 6).head(-20, .1), Ease.SMOOTH)
            .hold(LOWERS)
            // They look at it: the back straightens, and then all of it sinks.
            .to(LOWERS + 9, BodyPose.torso(2, -4, 0).hips(0, 0).stand(1.8, -4.6, 1.8, 3.6).head(-14, .2), Ease.SMOOTH)
            .to(STANDING, BodyPose.torso(16, 4, 2).hips(0, .4).stand(1.4, -1.8, 1.4, 1.6).head(20, .2), Ease.SMOOTH)
            .hold(SAID + 15)
            // It isn't how it ends.
            .to(DREW - 13, BodyPose.torso(0, 0, 0).hips(0, 0).stand(1.6, -2.4, 1.6, 2).head(-6, .2), Ease.SMOOTH)
            .to(DREW, BodyPose.torso(8, 14, 0).hips(0, .6).stand(1.8, -4, 1.8, 3.4).head(2, .2), Ease.SMOOTH)
            .hold(RAISED - 9)
            .to(RAISED, BodyPose.torso(-16, -26, 3).hips(0, -1.4).stand(1.9, -5, 1.9, 3).head(4, .3), Ease.SMOOTH)
            .to(CUTS, BodyPose.torso(38, 30, -3).hips(0, 2.6).stand(1.9, -7, 1.9, 5.6).head(-8, .2), Ease.SNAP);

    // Behind him: coiled as they arrive; through him; close against his back; past his shoulder, to the one they were; the blade wrenched out of him with
    // all their weight going back; round behind him, the eyes never off him; and an arm across them as he goes up in light (from there on the burst's
    // slow motion holds them where it has them).

    public static final float IN = STABS - ARRIVES, CALL = CALLS - ARRIVES, GO = PULLS - ARRIVES, OUT = CLEAR - ARRIVES, THERE = LEAD + LastCutGeometry.BLINK_IN + 2 - ARRIVES, LIGHT = LEAD + LastCutGeometry.BLAST - ARRIVES;
    private static final BodyPose WORN = BodyPose.torso(9, -4, 2).hips(.4, -.3).stand(1.6, -2.2, 1.7, 2).head(6, .2);
    private static final BodyPose AGAINST = BodyPose.torso(17, 5, 0).hips(0, 2.4).stand(1.6, -7, 1.6, 5.4).head(4, .2).aim(1, 0);
    private static final Beats BACKSTAB = Beats
            .from(BodyPose.torso(8, -26, 0).hips(0, -1.4).stand(1.7, -4, 1.7, 3.6).head(-4, .5))
            .to(IN - 2, BodyPose.torso(6, -30, 0).hips(0, -1.8).stand(1.7, -4.4, 1.7, 3.6).head(-4, .5), Ease.SMOOTH)
            .to(IN, BodyPose.torso(22, 9, 0).hips(0, 3).stand(1.6, -7.4, 1.6, 5.8).head(-6, .3).aim(1, 0), Ease.DRIVE)
            .to(IN + 9, AGAINST, Ease.SMOOTH)
            .hold(CALL - 5)
            .to(CALL, BodyPose.torso(6, 4, -5).hips(0, 1.6).stand(1.6, -7, 1.6, 5.4).head(-14, .1).aim(1, 0), Ease.SMOOTH)
            .to(CALL + 3, BodyPose.torso(22, 5, -6).hips(0, 2.6).stand(1.6, -7, 1.6, 5.4).head(-14, .1).aim(1, 0), Ease.SNAP)
            .to(CALL + 14, BodyPose.torso(12, 4, -4).hips(0, 2).stand(1.6, -7, 1.6, 5.4).head(-8, .1).aim(1, 0), Ease.SMOOTH)
            .hold(GO - 5)
            .to(GO + 1, BodyPose.torso(25, 9, 0).hips(0, 3).stand(1.6, -7.4, 1.6, 5.6).head(2, .1).aim(1, 0), Ease.SMOOTH)
            .to(GO + 5, BodyPose.torso(-13, -15, 0).hips(0, -2.6).stand(1.7, 4, 1.8, -5).head(8, .2).aim(1, 0), Ease.SNAP)
            .to(OUT + 5, BodyPose.torso(8, -18, 3).hips(0, -.8).stand(1.9, 3, 1.9, -4).head(-4, .2), Ease.SMOOTH)
            .to(OUT + 13, BodyPose.torso(7, -8, 0).hips(0, .2).stand(1.2, 0, 1.2, 0).head(-2, .2), Ease.SMOOTH)
            .hold(THERE - 4)
            .to(THERE + 6, BodyPose.torso(6, -10, 1).hips(.3, 0).stand(1.7, -2.8, 1.7, 2.6).head(0, .2), Ease.SMOOTH)
            .hold(LIGHT)
            .to(LIGHT + 3, BodyPose.torso(17, -30, 6).hips(-.3, -2).stand(2, -6, 2.2, 5.4).head(15, .2), Ease.SNAP)
            .hold(LIGHT + 38)
            .to(LIGHT + 62, WORN, Ease.SMOOTH);

    // The parting (ages from when it begins: PartingGeometry). In past him; the eyes off the one they were, for Peter; what he asks, going in; what there
    // is to say to it, which is nothing, and nothing again; and then to his face; back to the one they were; a hand up to see it go; and that will do.

    private static final BodyPose HEAVY = BodyPose.torso(12, 7, 3).hips(.5, -.6).stand(1.5, -2, 1.7, 1.9).head(21, .3);
    private static final Beats PARTING = Beats
            .from(WORN)
            .to(PartingGeometry.WALKS + 6, BodyPose.torso(6, -4, 0).hips(0, .3).stand(1.1, 0, 1.1, 0).head(-2, .2), Ease.SMOOTH)
            .hold(PartingGeometry.STANDS - 6)
            .to(PartingGeometry.STANDS + 3, BodyPose.torso(5, -5, 1).hips(.4, -.2).stand(1.5, -2, 1.6, 1.8).head(3, .2), Ease.SMOOTH)
            .hold(PartingGeometry.REGARDS)
            .to(PartingGeometry.REGARDS + 12, BodyPose.torso(1, 5, 0).hips(0, 0).stand(1.5, -2, 1.6, 1.8).head(-3, .3), Ease.SMOOTH)
            .hold(PartingGeometry.ASKS + 20)
            .to(PartingGeometry.ASKS + 40, HEAVY, Ease.SMOOTH)
            .hold(PartingGeometry.HEARS - 1)
            // Up, with a breath to say it on; and it doesn't come, and they are down over it again.
            .to(PartingGeometry.HEARS + 9, BodyPose.torso(-2, 6, 1).hips(.2, 0).stand(1.5, -2, 1.6, 1.8).head(3, .3), Ease.SMOOTH)
            .hold(PartingGeometry.HEARS + 14)
            .to(PartingGeometry.HEARS + 27, BodyPose.torso(11, 9, 3).hips(.4, -.4).stand(1.5, -2, 1.7, 1.9).head(19, .3), Ease.SMOOTH)
            .hold(PartingGeometry.SORRY - 3)
            .to(PartingGeometry.SORRY + 7, BodyPose.torso(1, 4, 0).hips(.1, .5).stand(1.5, -2.2, 1.6, 2).head(-8, .2), Ease.SMOOTH)
            .hold(PartingGeometry.LAUGHS + 8)
            .to(PartingGeometry.GOES - 4, BodyPose.torso(4, -3, 0).hips(.2, 0).stand(1.5, -2, 1.6, 1.8).head(2, .2), Ease.SMOOTH)
            .to(PartingGeometry.GOES + 7, BodyPose.torso(7, 5, 1).hips(.2, -.1).stand(1.5, -2, 1.6, 1.8).head(20, .3), Ease.SMOOTH)
            .hold(PartingGeometry.GOES + 15)
            .to(PartingGeometry.GOES + 27, BodyPose.torso(-3, 0, 0).hips(0, .1).stand(1.4, -1.6, 1.5, 1.4).head(-9, .2), Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case END_ONSET -> ONSET.at(Mth.positiveModulo(age, ROUND));
            case END_HURLED -> HURLED.at(age);
            case END_BRACED -> {
                float out = 1 - Beats.between(age, BURNING, BURNING + 4), leans = Beats.between(age, LEANS, LEANS + 6) * out, stands = Beats.between(age, KNEE, FEET) * out;
                // (Winded, then shoved at by every wave; and shaking, as it takes them.)
                yield BRACED.at(age).sway(Beats.wave(age, 27, 2.4 * stands) + 9 * shoved(age) * leans, Beats.wave(age, 41, 2 * stands), Beats.wave(age, 2.3F, 1.1 * (1 - out)), 0, -1.4 * shoved(age) * leans);
            }
            case END_WITNESS -> {
                float kneels = Beats.between(age, KNEE - 6, KNEE), up = Beats.between(age, SHIELDS, SHIELDS + 9) * (age < FLASH ? 1 : 0);
                yield WITNESS.at(age).sway((age < FLASH ? Beats.wave(age, 25, 3.2 * kneels) : 0) + 10 * shoved(age) * up, Beats.wave(age, 39, 2 * kneels), 0, 0, 0);
            }
            case END_STAYS -> {
                // Holding all of it still, with everything they have; then only breathing.
                float strain = Beats.between(age, STOPS - 1, STOPS) * (1 - Beats.between(age, LOWERS, LOWERS + 8)), calm = Beats.between(age, LOWERS, STANDING) * (1 - Beats.between(age, RAISED - 9, RAISED));
                // "No...": the head goes from side to side over it, once and back.
                float no = Beats.jolt(age, SAID, 26);
                yield STAYS.at(age).sway(Beats.wave(age, 2.1F, 1.3 * strain) + Beats.wave(age, 33, 2 * calm), Beats.wave(age, 2.9F, .9 * strain) + 7 * no * Math.sin((age - SAID) * .42), 0, 0, 0);
            }
            case END_BACKSTAB -> {
                float holds = Beats.between(age, IN, IN + 4) * (1 - Beats.between(age, GO, GO + 6)), breathes = Beats.between(age, OUT + 5, OUT + 15) * (1 - Beats.between(age, LIGHT - 2, LIGHT)) + Beats.between(age, LIGHT + 40, LIGHT + 60);
                yield BACKSTAB.at(age).sway(Beats.wave(age, 19, 1.6 * holds) + Beats.wave(age, 24, 2.4 * breathes), Beats.wave(age, 2.4F, .6 * holds), 0, 0, 0);
            }
            case END_PARTING -> {
                // Every breath of it costs them; and the last of them comes easy.
                float hard = 1 - Beats.between(age, PartingGeometry.GOES + 10, PartingGeometry.GOES + 27), no = Beats.jolt(age, PartingGeometry.HEARS + 14, 30);
                yield PARTING.at(age).sway(Beats.wave(age, 31, .8 + 1.5 * hard), Beats.wave(age, 57, 1.2) + 5 * no * Math.sin((age - PartingGeometry.HEARS - 14) * .4), 0, 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }

    /** Each wave off him, as it goes through whoever is there: 0 to 1 and gone before the next. */
    static float shoved(float age) { return Beats.jolt(Mth.positiveModulo(age, EVERY), 0, EVERY * .8F); }

    /**
     * The whole body's turn ({@code render/FightingStylePoseRenderer}): its pitch, roll and twist in degrees, and how far it is
     * dropped, in blocks. Thrown, over on their back in the air with their feet to him; then over and over along the ground
     * ({@code turns} whole times and a half), and still, on their front, their head to him. Then up onto a knee from there.
     */
    public static float[] whole(ArmPose pose, float age, int turns) {
        if (pose == ArmPose.END_HURLED) {
            float back = Beats.move(age, 1.5F, AIR, Ease.SMOOTH), over = Beats.between(age, AIR, LIES), rolls = 1 - (float) Math.pow(1 - over, 1.9);
            float last = -270 - 360 * turns, pitch = age < AIR ? 10 * Beats.jolt(age, 0, 5) - 104 * back : Mth.lerp(rolls, -104, last);
            float tucked = Beats.move(age, AIR - 4, AIR + 1, Ease.SMOOTH), flat = Beats.move(age, LIES - 10, LIES, Ease.SMOOTH);
            // (Rolling, the middle of them is as far off the ground as a body tucked up is deep; at either end, as a flat one.)
            float standing = Mth.abs(Mth.cos(pitch * Mth.DEG_TO_RAD));
            float drop = (.62F - .22F * standing) * tucked + (.76F - .62F + .22F * standing) * flat;
            float loose = tucked * (1 - flat);
            // (Turned round once more is the same body: only what is left of a turn is carried into the next gesture.)
            return new float[]{Mth.wrapDegrees(pitch), 26 * loose * Mth.sin(age * .37F) + 20 * back * (1 - tucked), 30 * loose * Mth.sin(age * .29F + 1), drop};
        }
        if (pose == ArmPose.END_BRACED || pose == ArmPose.END_WITNESS) {
            float hands = Beats.move(age, 3, HANDS, Ease.SMOOTH), knee = Beats.move(age, HANDS, KNEE - 3, Ease.SMOOTH);
            return new float[]{Mth.lerp(knee, Mth.lerp(hands, 90, 62), 0), 0, 0, Mth.lerp(knee, Mth.lerp(hands, .76F, .56F), 0)};
        }
        return new float[4];
    }
}
