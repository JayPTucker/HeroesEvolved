package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;
import static com.jayptucker.heroesevolved.mimicry.MimicMotion.*;

/**
 * Empathic Mimicry's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). Everything they copy is shown with its owner's gesture; these are the rest. One hand
 * does a thing, and then the other one does it. What's their own comes out from over the heart, so the off hand's often still there. The timing is
 * {@link com.jayptucker.heroesevolved.mimicry.MimicMotion}'s.
 */
public final class MimicPoses {
    private MimicPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Hanging, and not sure what to do with themselves. */
    private static final Arms EASY = arms(-.12, 0, .1, -.05, 0, .08);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP, TOGETHER = FirstHand.TOGETHER;
    /** Laid over the heart; a palm held out; out in front, turned up; out past the edge at the side. */
    private static final FirstHand HEARTS = CHEST.by(-.07, .06, -.04), PALM = AHEAD.by(.01, .02, -.07), PALM_UP = AHEAD.by(.03, -.06, -.03).turned(-10, 0), ASIDE = OPEN.by(.24, .02, .02).turned(0, -22);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }
    /** Back to hanging by here. */
    private static void rests(Score s, double age) { s.arms(age, EASY, Ease.SMOOTH).hands(age, LOW, LOW, Ease.SMOOTH); }

    static {
        // ---- The watching
        rests(score(MIMIC_NOTHING, 0).arms(0, both(-.5, .1, .06), null).arms(3, arms(-1.12, .12, .04, -1.02, .12, .04), Ease.SMOOTH).arms(7, arms(-1.05, .02, .12, -1.0, .02, .12), Ease.SMOOTH).arms(9, arms(-.72, -.55, .42, -.62, -.6, .42), Ease.SNAP).arms(12, arms(-.66, -.5, .4, -.58, -.55, .4), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, OPEN.by(-.04, -.05, -.02).turned(-8, 2), OPEN.by(-.04, -.08, 0).turned(-8, 2), Ease.SMOOTH).hands(7, OPEN.by(-.02, -.05, -.02).turned(-14, -4), OPEN.by(-.02, -.08, 0).turned(-14, -4), Ease.SMOOTH)
                .hands(9, OPEN.by(.13, .01, 0).turned(-12, -16), OPEN.by(.15, -.02, .02).turned(-12, -16), Ease.SNAP).hands(12, OPEN.by(.13, -.02, 0).turned(-12, -16), OPEN.by(.15, -.05, .02).turned(-12, -16), Ease.SMOOTH), 16);
        // Low, and a little out, the way you'd stand in the sea.
        score(MIMIC_LISTEN, 0).arms(0, EASY, null).arms(6, arms(-.42, -.24, .34, -.32, -.24, .4), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(6, OPEN.by(.16, -.13, .02).turned(6, -14), OPEN.by(.18, -.16, .03).turned(6, -14), Ease.SMOOTH);
        // Both up out of the way of it, like somebody in a narrow corridor.
        rests(score(MIMIC_KNEW, 0).arms(0, arms(-.8, .3, .1, -.5, .3, .1), null).arms(2, arms(-1.5, .72, .02, -1.0, .8, 0), Ease.SNAP).arms(7, arms(-1.38, .7, .04, -.9, .8, .02), Ease.SMOOTH)
                .hands(0, OPEN, CHEST, null).hands(2, AHEAD.by(-.1, .06, .02).turned(6, 8), CHEST.by(-.04, .04, -.02), Ease.SNAP).hands(7, AHEAD.by(-.08, .03, .03).turned(6, 8), CHEST.by(-.04, .02, -.02), Ease.SMOOTH), 14);
        score(MIMIC_SENSE, 0).arms(0, arms(-.7, .5, .02, -.2, 0, .1), null).arms(5, arms(-1.12, .78, 0, -.62, -.42, .42), Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(5, HEARTS, OPEN.by(.2, -.1, .02).turned(2, -18), Ease.SMOOTH);
        // Two fingers at the temple; and the finger comes away.
        rests(score(MIMIC_REMEMBER, 0).arms(0, arms(-1.4, .3, .1, -.1, 0, .1), null).arms(5, arms(-2.36, .5, -.06, -.62, .86, .02), Ease.SMOOTH).arms(14, arms(-2.32, .52, -.05, -.62, .88, .02), Ease.SMOOTH).arms(17, arms(-2.3, -.14, .08, -.2, .2, .1), Ease.SNAP).arms(20, arms(-2.15, -.14, .1, -.15, .1, .1), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(5, RAISED.by(.06, -.02, .08), LOW, Ease.SMOOTH).hands(14, RAISED.by(.06, -.03, .08), LOW, Ease.SMOOTH).hands(17, RAISED.by(-.06, .02, -.06).turned(-10, 4), LOW, Ease.SNAP).hands(20, RAISED.by(-.05, 0, -.04).turned(-10, 4), LOW, Ease.SMOOTH), 25);
        score(MIMIC_FOLDED, 0).arms(0, both(-.7, .5, .02), null).arms(5, arms(-1.04, .98, 0, -.84, .98, 0), Ease.SMOOTH)
                .hands(0, CHEST.by(0, -.1, 0), CHEST.by(0, -.1, 0), null).hands(5, CHEST.by(-.05, -.05, -.02).turned(0, 10), CHEST.by(-.03, -.12, 0).turned(0, 10), Ease.SMOOTH);
        score(MIMIC_SPOT, 0).arms(0, both(0, 0, .04), null).hands(0, LOW, GONE, null);

        // ---- What a creature does
        // The off hand's out, holding it. The other's back by the ear, and then it's open.
        rests(score(MIMIC_BOW, 1).arms(0, arms(-1.55, .62, .02, -1.57, -.02, .02), null).arms(1.6F, arms(-1.5, -.72, .3, -1.6, .02, .02), Ease.SNAP).arms(7, arms(-1.4, -.78, .36, -1.5, .02, .02), Ease.SMOOTH).arms(9, arms(-1.0, -.4, .3, -1.0, 0, .06), Ease.SMOOTH)
                .hands(0, CHEST.by(-.02, .14, -.06), AHEAD.by(-.02, .02, -.08), null).hands(1.6F, OPEN.by(.18, .06, .04).turned(-4, -16), AHEAD.by(-.03, .03, -.1), Ease.SNAP).hands(7, OPEN.by(.2, .02, .04).turned(-4, -18), AHEAD.by(-.02, .01, -.08), Ease.SMOOTH)
                .hands(9, OPEN.by(.18, -.1, .04).turned(-4, -18), OPEN.by(0, -.08, 0), Ease.SMOOTH), 16);
        rests(score(MIMIC_LOB, .3).arms(0, arms(-3.05, .1, .02, -.9, .2, .08), null).arms(2.4F, arms(-1.35, .12, .04, .35, 0, .22), Ease.DRIVE).arms(6, arms(-.62, .3, .04, .4, 0, .2), Ease.SMOOTH)
                .hands(0, RAISED.by(-.04, .1, .04), OPEN.by(0, -.1, 0), null).hands(2.4F, AHEAD.by(-.02, .08, -.12), LOW, Ease.DRIVE).hands(6, OPEN.by(-.08, -.14, -.05).turned(20, 6), LOW, Ease.SMOOTH), 16);
        // Off the ends of the fingers: that's one, that's two, that's three.
        rests(score(MIMIC_THREE, 1).arms(0, arms(-1.62, -.12, .04, -.2, 0, .12), null).arms(3, arms(-1.42, .55, 0, -.2, 0, .12), Ease.SMOOTH).arms(5, arms(-1.64, -.2, .06, -.15, 0, .12), Ease.SNAP).arms(8, arms(-1.42, .55, 0, -.2, 0, .12), Ease.SMOOTH).arms(10, arms(-1.7, -.3, .08, 0, 0, .16), Ease.SNAP)
                .arms(12, arms(-1.6, -.32, .1, 0, 0, .16), Ease.SMOOTH)
                .hands(0, OPEN.by(.03, .04, -.1).turned(0, -8), LOW, null).hands(3, AHEAD.by(-.1, 0, .02).turned(2, 8), LOW, Ease.SMOOTH).hands(5, OPEN.by(.05, .05, -.1).turned(0, -10), LOW, Ease.SNAP).hands(8, AHEAD.by(-.1, 0, .02).turned(2, 8), LOW, Ease.SMOOTH)
                .hands(10, OPEN.by(.08, .07, -.11).turned(0, -13), LOW, Ease.SNAP).hands(12, OPEN.by(.09, .05, -.09).turned(0, -14), LOW, Ease.SMOOTH), 18);
        // Hands on the knees for it; and then a wrist across the mouth.
        rests(score(MIMIC_SPIT, 0).arms(0, both(.25, 0, .26), null).arms(1.8F, arms(-.42, .06, .14, -.34, .06, .16), Ease.SNAP).arms(5, arms(-.45, .06, .14, -.36, .06, .16), Ease.SMOOTH).arms(8, arms(-1.95, .66, .02, -.2, 0, .1), Ease.SMOOTH).arms(11, arms(-1.9, .1, .1, -.1, 0, .1), Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(1.8F, OPEN.by(.03, -.24, .02).turned(18, 0), OPEN.by(.03, -.26, .02).turned(18, 0), Ease.SNAP).hands(5, OPEN.by(.03, -.25, .02).turned(18, 0), OPEN.by(.03, -.27, .02).turned(18, 0), Ease.SMOOTH)
                .hands(8, CHEST.by(-.1, .12, -.06).turned(4, 12), LOW, Ease.SMOOTH).hands(11, OPEN.by(.02, .02, -.02), LOW, Ease.SMOOTH), 16);
        rests(score(MIMIC_FANGS, 0).arms(0, both(-.45, .02, .1), null).arms(3, arms(-1.92, .02, .04, -.5, .04, .12), Ease.DRIVE).arms(3 + ECHO, arms(-2.06, -.06, .06, -1.94, -.04, .05), Ease.DRIVE).arms(10, arms(-1.95, -.08, .08, -1.86, -.06, .08), Ease.SMOOTH)
                .hands(0, OPEN.by(0, -.24, 0).turned(22, 0), OPEN.by(0, -.25, 0).turned(22, 0), null).hands(3, RAISED.by(-.04, -.04, -.06).turned(-10, 2), OPEN.by(0, -.24, 0).turned(22, 0), Ease.DRIVE).hands(3 + ECHO, RAISED.by(0, .02, -.03), RAISED.by(-.03, -.02, -.05).turned(-8, 2), Ease.DRIVE)
                .hands(10, RAISED.by(.01, 0, -.02), RAISED.by(-.01, -.03, -.04).turned(-6, 2), Ease.SMOOTH), 17);
        // Everything tucked in; and then everything's as far out as it goes.
        rests(score(MIMIC_BURST, 0).arms(0, both(-.95, .9, 0), null).arms(.6F, both(-.98, .94, 0), Ease.SMOOTH).arms(2.4F, arms(-.62, -.3, 1.42, -.5, -.3, 1.46), Ease.SNAP).arms(5, arms(-.5, -.3, 1.24, -.4, -.3, 1.3), Ease.SMOOTH).arms(9, arms(-.6, .1, .2, -.5, .1, .2), Ease.SMOOTH)
                .hands(0, CHEST.by(-.05, .02, 0), CHEST.by(-.05, -.02, .02), null).hands(.6F, CHEST.by(-.06, .02, 0), CHEST.by(-.06, -.02, .02), Ease.SMOOTH).hands(2.4F, WIDE.by(-.06, .16, 0), WIDE.by(-.06, .16, 0), Ease.SNAP).hands(5, WIDE, WIDE, Ease.SMOOTH).hands(9, OPEN.by(.02, -.12, 0), OPEN.by(.02, -.14, 0), Ease.SMOOTH), 17);
        // They hang, and they hang further down than they did.
        rests(score(MIMIC_ELSEWHERE, 0).arms(0, arms(-.02, .04, -.02, .03, .04, -.02), null).arms(3, arms(-.04, .04, -.02, .02, .04, -.02), Ease.SMOOTH).arms(7, arms(-.1, .02, .02, -.02, .02, .02), Ease.SMOOTH)
                .hands(0, OPEN.by(.04, -.26, .02).turned(20, 0), OPEN.by(.04, -.28, .02).turned(20, 0), null).hands(3, OPEN.by(.04, -.26, .02).turned(20, 0), OPEN.by(.04, -.28, .02).turned(20, 0), Ease.SMOOTH).hands(7, LOW, LOW, Ease.SMOOTH), 14);
        score(MIMIC_CLIMB, 0).arms(0, arms(-2.75, .06, .02, -1.5, .1, .04), null).arms(4, arms(-1.45, .1, .04, -2.75, .06, .02), Ease.DRIVE).arms(8, arms(-2.75, .06, .02, -1.5, .1, .04), Ease.DRIVE).arms(12, arms(-1.45, .1, .04, -2.7, .06, .02), Ease.DRIVE).arms(16, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(-.06, .08, -.06), OPEN.by(.02, -.06, 0), null).hands(4, OPEN.by(.02, -.08, .02), RAISED.by(-.06, .08, -.06), Ease.DRIVE).hands(8, RAISED.by(-.06, .08, -.06), OPEN.by(.02, -.06, 0), Ease.DRIVE).hands(12, OPEN.by(.02, -.08, .02), RAISED.by(-.06, .06, -.06), Ease.DRIVE).hands(16, LOW, LOW, Ease.SMOOTH);
        // Fists shoved down behind, and the head shoved forward.
        rests(score(MIMIC_ROAR, 0).arms(0, both(-1.25, -.65, .3), null).arms(1.8F, arms(.34, -.1, .5, .28, -.1, .54), Ease.SNAP).arms(9, arms(.28, -.1, .44, .22, -.1, .48), Ease.SMOOTH)
                .hands(0, OPEN.by(.14, .02, 0).turned(0, -12), OPEN.by(.14, .02, 0).turned(0, -12), null).hands(1.8F, WIDE.by(-.12, .02, .02), WIDE.by(-.12, 0, .02), Ease.SNAP).hands(9, WIDE.by(-.1, -.04, .02), WIDE.by(-.1, -.06, .02), Ease.SMOOTH), 17);
        // Behind them, like somebody being pulled along by the ears. Then a hand to the forehead.
        rests(score(MIMIC_RAM, 0).arms(0, both(.35, 0, .24), null).arms(3, arms(.6, 0, .3, .56, 0, .34), Ease.DRIVE).arms(6, both(.5, 0, .28), Ease.SMOOTH).arms(9, arms(-2.2, .52, -.02, -.1, 0, .1), Ease.SMOOTH).arms(12, arms(-2.14, .52, -.02, -.1, 0, .1), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, GONE, GONE, Ease.SNAP).hands(6, GONE, GONE, Ease.SMOOTH).hands(9, RAISED.by(.04, -.08, .06), LOW, Ease.SMOOTH).hands(12, RAISED.by(.04, -.08, .06), LOW, Ease.SMOOTH), 16);
        rests(score(MIMIC_PUSH, 1).arms(0, arms(-1.57, 0, .02, -.9, .7, 0), null).arms(1.4F, arms(-1.57, 0, .02, -.9, .7, 0), Ease.SMOOTH).arms(4, arms(-1.74, .04, .04, -.75, .6, .02), Ease.SNAP).arms(7, arms(-1.35, .06, .05, -.5, .45, .04), Ease.SMOOTH)
                .hands(0, PALM.by(0, 0, -.05), HEARTS, null).hands(1.4F, PALM.by(0, 0, -.05), HEARTS, Ease.SMOOTH).hands(4, FirstHand.KICKED, HEARTS.by(0, -.04, .02), Ease.SNAP).hands(7, OPEN.by(0, -.02, 0), CHEST.by(0, -.1, .02), Ease.SMOOTH), 12);
        rests(score(MIMIC_KEEP, .8).arms(0, arms(-1.55, .1, .02, -.2, .1, .08), null).arms(1.5F, arms(-1.55, .12, .02, -.3, .2, .06), Ease.SMOOTH).arms(6, arms(-1.12, .82, 0, -.7, .5, .02), Ease.SMOOTH).arms(6 + ECHO, arms(-1.12, .84, 0, -1.02, .86, 0), Ease.SMOOTH).arms(11, arms(-1.1, .84, 0, -1.0, .88, 0), Ease.SMOOTH)
                .hands(0, PALM, LOW, null).hands(1.5F, PALM.by(-.01, 0, -.02), LOW, Ease.SMOOTH).hands(6, HEARTS, CHEST.by(0, -.1, 0), Ease.SMOOTH).hands(6 + ECHO, HEARTS, HEARTS.by(.02, -.05, -.03), Ease.SMOOTH).hands(11, HEARTS.by(0, -.01, 0), HEARTS.by(.02, -.06, -.03), Ease.SMOOTH), 17);

        // ---- The heart
        // Out from under the other hand, and there's a thread on the end of it.
        rests(score(MIMIC_THREAD, 1).arms(0, arms(-1.08, .82, 0, -.98, .8, 0), null).arms(3.4F, arms(-1.5, -.04, .05, -1.04, .84, 0), Ease.SMOOTH).arms(9, arms(-1.45, -.08, .07, -1.0, .84, 0), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.05, -.02), null).hands(3.4F, PALM_UP.by(0, .02, -.04), HEARTS, Ease.SMOOTH).hands(9, PALM_UP.by(.01, 0, -.02), HEARTS.by(0, -.01, 0), Ease.SMOOTH), 15);
        score(MIMIC_TOUCH, 1).arms(0, arms(-1.2, .16, .02, -.1, 0, .1), null).arms(REACHED, arms(-1.52, .04, .02, -.3, .1, .1), Ease.SMOOTH).arms(REACHED + 4, arms(-1.44, .06, .02, -.8, .5, .02), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(REACHED, PALM.by(0, -.02, -.04), LOW, Ease.SMOOTH).hands(REACHED + 4, PALM.by(0, -.03, -.05), CHEST.by(0, -.06, 0), Ease.SMOOTH);
        // Dropped to all of them, and spread.
        rests(score(MIMIC_BELOW, 0).arms(0, both(-1.0, .5, .02), null).arms(3, arms(-.6, -.26, .26, -.5, -.26, .3), Ease.SNAP).arms(9, arms(-.55, -.28, .3, -.46, -.28, .34), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS, null).hands(3, OPEN.by(.08, -.14, -.05).turned(20, -10), OPEN.by(.08, -.16, -.04).turned(20, -10), Ease.SNAP).hands(9, OPEN.by(.1, -.15, -.04).turned(20, -12), OPEN.by(.1, -.17, -.03).turned(20, -12), Ease.SMOOTH), 16);
        // Trailed along the lot of them as they go by, like a stick along railings.
        rests(score(MIMIC_BRUSH, 0).arms(0, arms(-1.1, -.5, .3, .1, 0, .12), null).arms(4, arms(-.74, -.62, .72, -.2, 0, .12), Ease.SMOOTH).arms(18, arms(-.52, -.6, .84, -.1, 0, .12), Ease.SMOOTH)
                .hands(0, OPEN.by(.08, -.02, -.02).turned(0, -10), LOW, null).hands(4, OPEN.by(.2, -.05, 0).turned(4, -22), LOW, Ease.SMOOTH).hands(18, OPEN.by(.24, -.08, .02).turned(4, -26), LOW, Ease.SMOOTH), 26);
        // Both of them, cupped, and there's something in them.
        rests(score(MIMIC_LEND, .7).arms(0, both(-1.0, .78, 0), null).arms(5, arms(-1.3, .3, .02, -1.22, .32, .02), Ease.SMOOTH).arms(11, arms(-1.24, .28, .03, -1.16, .3, .03), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.05, -.02), null).hands(5, TOGETHER.by(.02, -.06, -.04).turned(-8, 0), TOGETHER.by(.02, -.08, -.02).turned(-8, 0), Ease.SMOOTH).hands(11, TOGETHER.by(.03, -.07, -.03).turned(-8, 0), TOGETHER.by(.03, -.09, -.01).turned(-8, 0), Ease.SMOOTH), 17);
        // Whoever that was is shaken off the ends of the fingers.
        rests(score(MIMIC_SHIFT, 0).arms(0, arms(-.7, .5, .02, -.4, .3, .04), null).arms(IN, arms(-1.14, .86, 0, -1.0, .88, 0), Ease.SMOOTH).arms(OTHER, arms(-.42, -.2, .62, -.34, -.2, .68), Ease.SNAP).arms(9, arms(-.24, -.05, .34, -.18, -.05, .36), Ease.SMOOTH)
                .hands(0, CHEST, CHEST.by(.04, -.1, 0), null).hands(IN, HEARTS, HEARTS.by(.02, -.06, -.02), Ease.SMOOTH).hands(OTHER, WIDE.by(-.12, .1, -.02), WIDE.by(-.12, .08, -.02), Ease.SNAP).hands(9, OPEN.by(.1, -.18, .02).turned(8, -14), OPEN.by(.12, -.2, .02).turned(8, -14), Ease.SMOOTH), 14);
        rests(score(MIMIC_LASH, .9).arms(0, arms(-1.12, .92, 0, -.98, .82, 0), null).arms(.8F, arms(-1.12, .94, 0, -.98, .82, 0), Ease.SMOOTH).arms(MimicGeometry.LASH_HIT, arms(-1.62, -.06, .04, -.6, .5, .04), Ease.DRIVE).arms(6, arms(-1.42, -.72, .16, -.2, .1, .12), Ease.SMOOTH)
                .hands(0, HEARTS.by(-.05, .02, 0), HEARTS, null).hands(.8F, HEARTS.by(-.06, .02, 0), HEARTS, Ease.SMOOTH).hands(MimicGeometry.LASH_HIT, AHEAD.by(.02, .06, -.13), CHEST.by(0, -.08, 0), Ease.DRIVE).hands(6, OPEN.by(.17, .04, -.06).turned(0, -20), LOW, Ease.SMOOTH), 14);
        // In on the breath, out on the beat, twice.
        rests(score(MIMIC_SURGE, 0).arms(0, both(-1.0, .82, 0), null).arms(1, both(-1.02, .84, 0), Ease.SMOOTH).arms(BEAT_ONE, arms(-1.36, -.62, .16, -1.28, -.62, .16), Ease.SNAP).arms(BEAT_TWO - 3, arms(-1.1, .4, .04, -1.05, .4, .04), Ease.SMOOTH).arms(BEAT_TWO, arms(-1.45, -1.05, .2, -1.36, -1.08, .2), Ease.SNAP)
                .arms(13, arms(-1.35, -1.0, .24, -1.26, -1.02, .24), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.04, -.02), null).hands(1, HEARTS, HEARTS.by(.02, -.04, -.02), Ease.SMOOTH).hands(BEAT_ONE, OPEN.by(.13, .02, -.04).turned(-2, -14), OPEN.by(.13, 0, -.03).turned(-2, -14), Ease.SNAP).hands(BEAT_TWO - 3, CHEST.by(.02, .06, -.06), CHEST.by(.02, .04, -.05), Ease.SMOOTH)
                .hands(BEAT_TWO, ASIDE.by(.02, .04, 0), ASIDE.by(.02, .02, 0), Ease.SNAP).hands(13, ASIDE, ASIDE.by(0, -.02, 0), Ease.SMOOTH), 21);
        // One hand on it, and the other telling everybody it's all right.
        rests(score(MIMIC_CALM, .3).arms(0, arms(-1.72, -.04, .04, -.9, .7, .02), null).arms(PRESSED, arms(-.74, .02, .08, -1.04, .84, 0), Ease.SMOOTH).arms(22, arms(-.6, 0, .1, -1.0, .82, .01), Ease.SMOOTH)
                .hands(0, AHEAD.by(.05, .08, -.02).turned(8, -2), CHEST, null).hands(PRESSED, OPEN.by(0, -.14, -.05).turned(22, 0), HEARTS, Ease.SMOOTH).hands(22, OPEN.by(.02, -.17, -.03).turned(22, 0), HEARTS.by(0, -.02, 0), Ease.SMOOTH), 27);
        rests(score(MIMIC_ABSORB, .9).arms(0, both(-1.3, .1, .02), null).arms(REACHED, arms(-1.52, -.02, .04, -1.46, -.02, .04), Ease.SMOOTH).arms(HOLDING, arms(-1.5, -.02, .05, -1.44, -.02, .05), Ease.SMOOTH).arms(PULLED, arms(-1.06, .84, 0, -.96, .86, 0), Ease.SMOOTH).arms(17, arms(-1.02, .84, 0, -.92, .86, 0), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(REACHED, PALM.by(.03, 0, 0), PALM.by(.03, -.02, .02), Ease.SMOOTH).hands(HOLDING, PALM.by(.03, 0, 0), PALM.by(.03, -.02, .02), Ease.SMOOTH).hands(PULLED, HEARTS, HEARTS.by(.02, -.06, -.02), Ease.SMOOTH).hands(17, HEARTS.by(0, -.02, 0), HEARTS.by(.02, -.08, -.02), Ease.SMOOTH), 24);
        score(MIMIC_OPEN, 0).arms(0, both(-1.0, .84, 0), null).arms(GATHERED, both(-1.02, .86, 0), Ease.SMOOTH).arms(SPREAD, arms(-1.75, -.92, -.1, -1.66, -.95, -.1), Ease.SMOOTH).arms(20, arms(-1.62, -.98, -.02, -1.54, -1.0, -.02), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.04, -.02), null).hands(GATHERED, HEARTS, HEARTS.by(.02, -.04, -.02), Ease.SMOOTH).hands(SPREAD, OPEN.by(.2, .14, 0).turned(8, -16), OPEN.by(.2, .12, 0).turned(8, -16), Ease.SMOOTH).hands(20, OPEN.by(.22, .1, 0).turned(8, -18), OPEN.by(.22, .08, 0).turned(8, -18), Ease.SMOOTH);
        // It goes off in them like a shout: down and out from the sides, and they can't keep hold of it.
        rests(score(MIMIC_EVERYONE, 0).arms(0, both(-1.1, .8, 0), null).arms(1, both(-1.12, .84, 0), Ease.SMOOTH).arms(3.4F, arms(-.3, -.3, 1.22, -.2, -.3, 1.3), Ease.SNAP).arms(9, arms(-.7, -.42, .9, -.3, -.3, 1.0), Ease.SMOOTH).arms(14, arms(-.34, -.3, .86, -.74, -.42, .8), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.04, -.02), null).hands(1, HEARTS, HEARTS.by(.02, -.04, -.02), Ease.SMOOTH).hands(3.4F, WIDE.by(-.1, .14, 0), WIDE.by(-.1, .14, 0), Ease.SNAP).hands(9, OPEN.by(.22, -.02, .02).turned(4, -20), WIDE.by(-.08, .06, 0), Ease.SMOOTH).hands(14, WIDE.by(-.08, .06, 0), OPEN.by(.22, -.04, .02).turned(4, -20), Ease.SMOOTH), 27);
        // Both round themselves, and held on to.
        score(MIMIC_QUIET, 0).arms(0, both(-.6, .5, .02), null).arms(7, arms(-1.12, 1.08, 0, -.94, 1.06, 0), Ease.SMOOTH)
                .hands(0, CHEST.by(.02, -.12, 0), CHEST.by(.02, -.12, 0), null).hands(7, CHEST.by(-.1, .02, -.02).turned(0, 14), CHEST.by(-.08, -.06, .01).turned(0, 14), Ease.SMOOTH);
        // Up, one finger; and then it's pointing at them.
        rests(score(MIMIC_SIMON, .4).arms(0, arms(-1.3, .2, .02, -.1, 0, .1), null).arms(3, arms(-2.72, .06, .03, .1, 0, .2), Ease.SNAP).arms(11, arms(-2.64, .06, .04, .06, 0, .18), Ease.SMOOTH).arms(14, arms(-1.6, -.02, .02, .1, 0, .16), Ease.SNAP).arms(16, arms(-1.54, -.02, .03, .08, 0, .14), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(3, RAISED.by(-.05, .1, -.05).turned(-12, 2), LOW, Ease.SNAP).hands(11, RAISED.by(-.04, .08, -.04).turned(-12, 2), LOW, Ease.SMOOTH).hands(14, AHEAD.by(-.01, .05, -.11), LOW, Ease.SNAP).hands(16, AHEAD.by(0, .03, -.08), LOW, Ease.SMOOTH), 21);
        // The off hand takes it. It crosses the shoulders. The other one gives it.
        rests(score(MIMIC_PASS, .8).arms(0, arms(-.1, 0, .14, -1.5, -.04, .04), null).arms(3, arms(-.1, 0, .16, -1.52, .04, .03), Ease.SMOOTH).arms(8, arms(-.5, -.1, .8, -.6, -.1, .8), Ease.SMOOTH).arms(12, arms(-1.57, -.04, .04, -.12, 0, .2), Ease.DRIVE).arms(16, arms(-1.48, -.06, .06, -.1, 0, .16), Ease.SMOOTH)
                .hands(0, LOW, PALM, null).hands(3, LOW, PALM.by(-.01, 0, -.02), Ease.SMOOTH).hands(8, OPEN.by(.2, -.08, .02).turned(2, -20), OPEN.by(.2, -.08, .02).turned(2, -20), Ease.SMOOTH).hands(12, PALM_UP.by(0, .06, -.07), LOW, Ease.DRIVE).hands(16, PALM_UP.by(.01, .03, -.05), LOW, Ease.SMOOTH), 23);

        // ---- The two of you
        rests(score(MIMIC_PICK, 1).arms(0, arms(-1.3, .16, .02, -.1, 0, .1), null).arms(1.6F, arms(-1.6, .02, .02, -.05, 0, .12), Ease.SNAP).arms(6, arms(-1.5, .02, .03, -.05, 0, .1), Ease.SMOOTH).arms(9, arms(-1.12, .8, 0, -.05, 0, .1), Ease.SMOOTH).arms(12, arms(-1.06, .8, .01, -.05, 0, .1), Ease.SMOOTH)
                .hands(0, OPEN.by(-.02, -.02, 0), LOW, null).hands(1.6F, AHEAD.by(-.02, .04, -.11), LOW, Ease.SNAP).hands(6, AHEAD.by(-.01, .01, -.07), LOW, Ease.SMOOTH).hands(9, HEARTS, LOW, Ease.SMOOTH).hands(12, HEARTS.by(.01, -.02, 0), LOW, Ease.SMOOTH), 17);
        score(MIMIC_WITH, 0).arms(0, EASY, null).arms(5, arms(-.32, .05, .2, -.32, .05, .2), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, OPEN.by(.08, -.18, .02).turned(12, -6), OPEN.by(.08, -.18, .02).turned(12, -6), Ease.SMOOTH);
        // Up, and out, and one of them's for you.
        score(MIMIC_COMES_DOWN, 0).arms(0, both(.3, 0, .24), null).arms(3, arms(-2.5, -.1, -.42, -.6, -.4, .8), Ease.SNAP).arms(12, arms(-2.2, -.1, -.3, -.5, -.4, .9), Ease.SMOOTH).arms(24, arms(-1.2, -.3, .3, -.6, -.3, .6), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, RAISED.by(.08, .08, 0), WIDE.by(-.14, .12, 0), Ease.SNAP).hands(12, RAISED.by(.08, .03, 0), WIDE.by(-.12, .08, 0), Ease.SMOOTH).hands(24, OPEN.by(.12, -.06, 0).turned(6, -12), OPEN.by(.18, -.1, .02).turned(6, -18), Ease.SMOOTH);
        rests(score(MIMIC_LANDED, 0).arms(0, arms(-.3, .06, .06, .5, 0, .3), null).arms(1.4F, arms(-.16, .04, .06, .3, 0, .62), Ease.SNAP).arms(4, arms(-.16, .04, .06, .25, 0, .56), Ease.SMOOTH).arms(10, arms(-.3, 0, .14, 0, 0, .16), Ease.SMOOTH)
                .hands(0, OPEN.by(-.04, -.18, -.04).turned(26, 2), WIDE.by(-.06, 0, 0), null).hands(1.4F, OPEN.by(-.04, -.24, -.04).turned(30, 2), WIDE, Ease.SNAP).hands(4, OPEN.by(-.04, -.24, -.03).turned(30, 2), WIDE.by(0, -.06, 0), Ease.SMOOTH).hands(10, OPEN.by(.06, -.22, 0).turned(14, 0), LOW, Ease.SMOOTH), 15);
        // Elbows in. It's how you run, so it's how they run.
        rests(score(MIMIC_KEEPS_UP, 0).arms(0, arms(-.9, .3, .05, .3, .1, .08), null).arms(3, arms(.32, .1, .1, -.95, .32, .04), Ease.SMOOTH).arms(8, arms(-.9, .3, .05, .28, .1, .1), Ease.SMOOTH)
                .hands(0, CHEST.by(.04, .02, -.02), LOW, null).hands(3, LOW, CHEST.by(.04, .02, -.02), Ease.SMOOTH).hands(8, CHEST.by(.04, .02, -.02), LOW, Ease.SMOOTH), 13);
        // Out for balance, and one of them's still going round after the rest has stopped.
        rests(score(MIMIC_ROUND, 0).arms(0, arms(-.7, .5, .1, -.3, -.2, .8), null).arms(3.4F, arms(-.5, -.4, .95, -.8, .4, .2), Ease.DRIVE).arms(6, arms(-.4, -.4, .66, -.5, .3, .1), Ease.SMOOTH).arms(9, arms(-.3, -.2, .4, -.3, .1, .1), Ease.SMOOTH)
                .hands(0, CHEST.by(-.04, -.04, 0), WIDE.by(-.1, .06, 0), null).hands(3.4F, WIDE.by(-.12, .12, 0), CHEST.by(-.04, -.02, 0), Ease.DRIVE).hands(6, OPEN.by(.2, -.12, .02).turned(4, -20), CHEST.by(.02, -.12, .02), Ease.SMOOTH).hands(9, OPEN.by(.14, -.18, .02).turned(8, -14), LOW, Ease.SMOOTH), 15);
        rests(score(MIMIC_SLAP, 0).arms(0, arms(.62, 0, .26, -.4, .1, .1), null).arms(2, arms(-1.86, -.16, .06, .3, 0, .18), Ease.DRIVE).arms(5, arms(-2.35, .3, .02, .25, 0, .16), Ease.SMOOTH)
                .hands(0, GONE, LOW, null).hands(2, OPEN.by(.08, .1, -.08).turned(6, -8), LOW, Ease.DRIVE).hands(5, RAISED.by(-.14, .04, -.05).turned(-12, 8), LOW, Ease.SMOOTH), 13);
        // One hand, and then the other one on top of it.
        rests(score(MIMIC_JINX, 0).arms(0, arms(-1.5, .1, .1, -1.2, 0, .2), null).arms(3, arms(-2.02, .66, 0, -.9, .4, .06), Ease.SNAP).arms(3 + ECHO, arms(-2.02, .68, 0, -1.92, .7, 0), Ease.SMOOTH).arms(18, arms(-1.98, .68, 0, -1.88, .7, 0), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, CHEST.by(-.1, .13, -.04).turned(4, 12), CHEST, Ease.SNAP).hands(3 + ECHO, CHEST.by(-.1, .13, -.04).turned(4, 12), CHEST.by(-.08, .06, -.02).turned(4, 12), Ease.SMOOTH).hands(18, CHEST.by(-.1, .12, -.04).turned(4, 12), CHEST.by(-.08, .05, -.02).turned(4, 12), Ease.SMOOTH), 25);
        score(MIMIC_BELL, 0).arms(0, both(-.04, 0, .06), null).hands(0, LOW, LOW, null);
        score(MIMIC_WORK, 0).arms(0, both(-.8, .2, .04), null).arms(4, arms(-1.45, .16, .02, -1.0, .42, .02), Ease.SMOOTH)
                .hands(0, OPEN.by(0, -.12, 0), OPEN.by(0, -.14, 0), null).hands(4, OPEN.by(-.02, .02, -.02), OPEN.by(-.1, -.12, -.03).turned(14, 6), Ease.SMOOTH);
        // As far up as it'll go; and the other one remembers its manners.
        rests(score(MIMIC_YAWN, 0).arms(0, both(-.5, .1, .1), null).arms(14, arms(-2.9, -.02, -.12, -2.08, .66, 0), Ease.SMOOTH).arms(23, arms(-3.02, -.04, -.18, -2.04, .66, 0), Ease.SMOOTH).arms(31, arms(-.5, 0, .3, -.4, .1, .14), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(14, RAISED.by(.05, .12, .04), CHEST.by(-.1, .12, -.04).turned(4, 12), Ease.SMOOTH).hands(23, RAISED.by(.06, .15, .04), CHEST.by(-.1, .11, -.04).turned(4, 12), Ease.SMOOTH).hands(31, OPEN.by(.1, -.2, .02).turned(10, -8), LOW, Ease.SMOOTH), 40);

        // ---- Likewise
        score(MIMIC_GUARD, 1).arms(0, both(-1.3, .2, .02), null).arms(4, arms(-1.66, -.02, .02, -1.42, .42, .01), Ease.SMOOTH)
                .hands(0, OPEN, CHEST, null).hands(4, AHEAD.by(.03, .05, -.08), AHEAD.by(-.08, -.03, .03).turned(2, 6), Ease.SMOOTH);
        // Forearms, one across the other, and their face behind them.
        score(MIMIC_BOTH_ARMS, 0).arms(0, both(-1.4, .3, .04), null).arms(3, arms(-1.96, .72, 0, -1.72, .66, 0), Ease.SNAP)
                .hands(0, OPEN, OPEN, null).hands(3, AHEAD.by(-.12, .06, .02).turned(12, 12), AHEAD.by(-.1, -.03, .06).turned(12, 12), Ease.SNAP);
        // Off the back of the first hand; and the other goes after it.
        rests(score(MIMIC_RETURN, 1).arms(0, arms(-1.6, .78, 0, -1.2, .6, 0), null).arms(1.8F, arms(-1.58, -.12, .04, -1.0, .6, 0), Ease.SNAP).arms(1.8F + ECHO, arms(-1.5, -.3, .1, -1.5, -.06, .04), Ease.SNAP).arms(7, arms(-1.2, -.35, .16, -1.2, -.06, .06), Ease.SMOOTH)
                .hands(0, AHEAD.by(-.14, .04, .02).turned(2, 10), CHEST, null).hands(1.8F, AHEAD.by(.03, .05, -.12), CHEST, Ease.SNAP).hands(1.8F + ECHO, OPEN.by(.08, .04, -.06).turned(0, -10), AHEAD.by(.02, .02, -.09), Ease.SNAP).hands(7, OPEN.by(.1, -.04, 0).turned(0, -12), OPEN.by(0, -.06, 0), Ease.SMOOTH), 12);

        // ---- All together
        rests(score(MIMIC_EACH, .9).arms(0, arms(-1.6, -.06, .04, -.5, .5, .04), null).arms(1.4F, arms(-1.6, -.06, .04, -.5, .5, .04), Ease.SMOOTH).arms(SECOND, arms(-.62, -.3, .3, -1.6, -.06, .04), Ease.DRIVE).arms(6, arms(-.5, -.3, .3, -1.55, -.1, .06), Ease.SMOOTH)
                .hands(0, AHEAD.by(.02, .05, -.12), CHEST, null).hands(1.4F, AHEAD.by(.02, .05, -.12), CHEST, Ease.SMOOTH).hands(SECOND, OPEN.by(.14, -.14, .02).turned(6, -12), AHEAD.by(.02, .05, -.12), Ease.DRIVE).hands(6, OPEN.by(.14, -.18, .02).turned(6, -12), AHEAD.by(.03, .02, -.09), Ease.SMOOTH), 15);
        rests(score(MIMIC_AT_ONCE, .6).arms(0, both(-1.1, .92, 0), null).arms(.6F, both(-1.12, .94, 0), Ease.SMOOTH).arms(2.4F, arms(-1.62, -.34, .06, -1.54, -.36, .06), Ease.SNAP).arms(8, arms(-1.5, -.4, .1, -1.42, -.42, .1), Ease.SMOOTH)
                .hands(0, HEARTS.by(-.04, .02, 0), HEARTS.by(-.02, -.04, -.02), null).hands(.6F, HEARTS.by(-.04, .02, 0), HEARTS.by(-.02, -.04, -.02), Ease.SMOOTH).hands(2.4F, OPEN.by(.07, .07, -.12).turned(0, -8), OPEN.by(.07, .05, -.11).turned(0, -8), Ease.SNAP).hands(8, OPEN.by(.09, .03, -.08).turned(0, -10), OPEN.by(.09, .01, -.07).turned(0, -10), Ease.SMOOTH), 17);
        // One, and the other, and they follow the second one down.
        rests(score(MIMIC_DOWN, .2).arms(0, arms(-3.0, .08, 0, -2.8, .08, 0), null).arms(2, arms(-.7, .06, .06, -2.9, .08, 0), Ease.DRIVE).arms(2 + ECHO, arms(-.3, 0, .3, -.6, .06, .06), Ease.DRIVE).arms(9, arms(-.2, 0, .36, -.5, .06, .1), Ease.SMOOTH)
                .hands(0, RAISED.by(-.06, .1, -.02), RAISED.by(-.06, .08, -.02), null).hands(2, OPEN.by(-.04, -.12, -.06).turned(22, 2), RAISED.by(-.06, .1, -.02), Ease.DRIVE).hands(2 + ECHO, OPEN.by(.08, -.2, 0).turned(20, -6), OPEN.by(-.04, -.12, -.06).turned(22, 2), Ease.DRIVE)
                .hands(9, OPEN.by(.1, -.22, 0).turned(20, -8), OPEN.by(-.02, -.16, -.04).turned(22, 0), Ease.SMOOTH), 16);
        rests(score(MIMIC_AHEAD, 1).arms(0, arms(-.7, .7, .02, -1.5, .1, .02), null).arms(2, arms(-1.64, 0, .02, .5, 0, .22), Ease.SNAP).arms(8, arms(-1.55, 0, .03, .42, 0, .2), Ease.SMOOTH)
                .hands(0, CHEST, OPEN, null).hands(2, AHEAD.by(-.01, .06, -.13), LOW, Ease.SNAP).hands(8, AHEAD.by(0, .03, -.1), LOW, Ease.SMOOTH), 16);

        // ---- Same as You
        rests(score(MIMIC_THEIRS, 1).arms(0, arms(-.62, .1, .16, -1.25, .4, .02), null).arms(1, arms(-.5, .1, .2, -1.25, .4, .02), Ease.SMOOTH).arms(MimicGeometry.STRIKE_HIT, arms(-1.6, .06, .02, -.7, .5, .06), Ease.DRIVE).arms(5, arms(-1.4, .1, .03, -.7, .45, .06), Ease.SMOOTH)
                .hands(0, HIP, OPEN.by(-.02, -.02, 0), null).hands(1, HIP.by(.02, -.02, .04), OPEN.by(-.02, -.02, 0), Ease.SMOOTH).hands(MimicGeometry.STRIKE_HIT, AHEAD.by(-.04, .05, -.13), CHEST.by(0, -.02, 0), Ease.DRIVE).hands(5, AHEAD.by(-.02, 0, -.05), CHEST.by(0, -.04, 0), Ease.SMOOTH), 11);
        rests(score(MIMIC_OWN, .9).arms(0, both(-1.04, .86, 0), null).arms(1.4F, both(-1.02, .9, 0), Ease.SMOOTH).arms(MimicGeometry.PALM_HIT, arms(-1.52, .06, .01, -1.04, .86, 0), Ease.DRIVE).arms(9, arms(-1.46, .06, .02, -1.0, .86, 0), Ease.SMOOTH)
                .hands(0, HEARTS, HEARTS.by(.02, -.05, -.02), null).hands(1.4F, HEARTS.by(0, -.01, .02), HEARTS.by(.02, -.06, 0), Ease.SMOOTH).hands(MimicGeometry.PALM_HIT, AHEAD.by(-.04, .03, -.14).turned(8, 0), HEARTS, Ease.DRIVE).hands(9, AHEAD.by(-.03, .01, -.11).turned(8, 0), HEARTS.by(0, -.01, 0), Ease.SMOOTH), 16);
        rests(score(MIMIC_STEPS, 0).arms(0, both(-.4, 0, .24), null).arms(MimicGeometry.STEP_HIT, arms(-.1, -.1, .5, -.62, .1, .34), Ease.DRIVE).arms(7, arms(-.1, -.1, .44, -.55, .1, .3), Ease.SMOOTH)
                .hands(0, OPEN.by(.06, -.16, 0).turned(8, -4), OPEN.by(.06, -.16, 0).turned(8, -4), null).hands(MimicGeometry.STEP_HIT, WIDE.by(-.1, 0, 0), OPEN.by(.08, -.12, -.02).turned(8, -8), Ease.DRIVE).hands(7, WIDE.by(-.08, -.03, 0), OPEN.by(.08, -.15, -.01).turned(8, -8), Ease.SMOOTH), 14);
        // Chest to chest, going by, with their hands out of your way.
        rests(score(MIMIC_MIRROR_STEP, 0).arms(0, arms(-1.0, .3, .06, -.5, 0, .3), null).arms(2, arms(-1.45, .8, .01, .2, 0, .42), Ease.SNAP).arms(6, arms(-.7, .3, .08, -.4, -.2, .4), Ease.SMOOTH)
                .hands(0, OPEN.by(-.04, 0, 0), LOW, null).hands(2, CHEST.by(-.08, .1, -.06).turned(2, 10), GONE, Ease.SNAP).hands(6, CHEST.by(.04, -.08, 0), LOW, Ease.SMOOTH), 12);
        // Whoa.
        rests(score(MIMIC_AWAY, .3).arms(0, both(-1.0, -.1, .1), null).arms(2, arms(-1.5, -.24, .12, -1.36, -.24, .14), Ease.SNAP).arms(4, arms(-1.4, -.24, .14, -1.28, -.24, .16), Ease.SMOOTH)
                .hands(0, OPEN.by(.02, -.04, 0), OPEN.by(.02, -.06, 0), null).hands(2, OPEN.by(.05, .06, -.05).turned(8, -8), OPEN.by(.05, .03, -.04).turned(8, -8), Ease.SNAP).hands(4, OPEN.by(.05, .04, -.04).turned(8, -8), OPEN.by(.05, .01, -.03).turned(8, -8), Ease.SMOOTH), 12);
        // The off arm's gone up the inside of yours. The other one's yours.
        rests(score(MIMIC_AFTER_YOU, .7).arms(0, arms(-.6, .1, .2, -1.6, .3, .02), null).arms(2, arms(-1.66, .12, .02, -2.25, -.42, .06), Ease.SNAP).arms(5, arms(-1.55, .3, .02, -2.1, -.46, .1), Ease.SMOOTH)
                .hands(0, HIP, OPEN.by(-.04, .04, 0), null).hands(2, AHEAD.by(-.06, .05, -.13), RAISED.by(-.02, -.04, -.08).turned(-12, -6), Ease.SNAP).hands(5, AHEAD.by(-.09, .02, -.08), RAISED.by(0, -.06, -.06).turned(-12, -6), Ease.SMOOTH), 12);

        // ---- The supers' own
        score(MIMIC_PLAIT, 0).arms(0, arms(-1.5, .1, .02, -1.4, .3, .02), null).arms(14, arms(-1.7, -1.1, .5, -1.5, .92, 0), Ease.SMOOTH)
                .hands(0, AHEAD, AHEAD.by(-.04, -.04, 0), null).hands(14, OPEN.by(.2, .1, .05).turned(-6, -18), CHEST.by(-.1, .1, -.04).turned(0, 12), Ease.SMOOTH);
        rests(score(MIMIC_DRIVE, 1).arms(0, arms(-1.7, -1.05, .5, -1.5, .9, 0), null).arms(1.8F, arms(-1.6, .02, .02, -1.4, .5, .01), Ease.DRIVE).arms(1.8F + ECHO, arms(-1.58, .04, .02, -1.56, .28, .01), Ease.SNAP).arms(9, arms(-1.5, .04, .03, -1.45, .3, .02), Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .1, .05).turned(-6, -18), CHEST.by(-.1, .1, -.04).turned(0, 12), null).hands(1.8F, AHEAD.by(-.02, .05, -.13), OPEN.by(-.08, 0, -.02), Ease.DRIVE).hands(1.8F + ECHO, AHEAD.by(-.03, .04, -.12), AHEAD.by(-.05, .01, -.1), Ease.SNAP).hands(9, AHEAD.by(-.02, .02, -.09), AHEAD.by(-.04, -.02, -.07), Ease.SMOOTH), 14);
        score(MIMIC_SOUL, 1).arms(0, both(-1.3, .1, .02), null).arms(4, arms(-1.66, -.12, .04, -1.5, -.12, .05), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, AHEAD.by(.05, .06, -.06).turned(8, -2), AHEAD.by(.05, 0, -.04).turned(8, -2), Ease.SMOOTH);

        // Whoever's walking past: folded arms; a hand held out; a great big wave; both fists up. Then it's everybody, and it's too much; and then it goes back out.
        score(MIMIC_AWAKEN, 0).arms(0, arms(-1.08, .82, 0, -.1, 0, .1), null).arms(5, arms(-1.08, .82, 0, -.1, 0, .1), Ease.SMOOTH).arms(7, arms(-1.04, .98, 0, -.84, .98, 0), Ease.SNAP).arms(13, arms(-1.04, .98, 0, -.84, .98, 0), Ease.SMOOTH)
                .arms(15, arms(-1.45, .02, .04, -1.1, .4, .02), Ease.SNAP).arms(21, arms(-1.4, 0, .05, -1.06, .4, .02), Ease.SMOOTH).arms(23, arms(-2.75, -.1, -.24, .1, 0, .14), Ease.SNAP).arms(29, arms(-2.7, -.1, -.2, .1, 0, .14), Ease.SMOOTH)
                .arms(31, arms(-1.5, .7, .02, -1.7, .24, .02), Ease.SNAP).arms(36, arms(-1.46, .7, .02, -1.66, .24, .02), Ease.SMOOTH).arms(42, arms(-1.08, .86, 0, -.96, .88, 0), Ease.SMOOTH).arms(AWAKENED + LATE, arms(-1.1, .9, 0, -.98, .92, 0), Ease.SMOOTH)
                .arms(AWAKENED + LATE + 3, arms(-1.7, -1.02, -.1, -1.6, -1.05, -.1), Ease.SNAP).arms(AWAKENED + 14, arms(-1.5, -1.0, .06, -1.42, -1.02, .06), Ease.SMOOTH).arms(AWAKENED + 32, arms(-.5, -.2, .2, -.42, -.2, .2), Ease.SMOOTH)
                .hands(0, HEARTS, LOW, null).hands(5, HEARTS, LOW, Ease.SMOOTH).hands(7, CHEST.by(-.05, -.02, -.02).turned(0, 10), CHEST.by(-.03, -.1, 0).turned(0, 10), Ease.SNAP).hands(13, CHEST.by(-.05, -.02, -.02).turned(0, 10), CHEST.by(-.03, -.1, 0).turned(0, 10), Ease.SMOOTH)
                .hands(15, PALM_UP.by(0, .02, -.05), OPEN.by(-.06, -.1, 0), Ease.SNAP).hands(21, PALM_UP.by(0, 0, -.04), OPEN.by(-.06, -.12, 0), Ease.SMOOTH).hands(23, RAISED.by(.02, .1, -.04), LOW, Ease.SNAP).hands(29, RAISED.by(.02, .08, -.04), LOW, Ease.SMOOTH)
                .hands(31, CHEST.by(-.02, .12, -.04), AHEAD.by(-.02, .02, 0), Ease.SNAP).hands(36, CHEST.by(-.02, .11, -.04), AHEAD.by(-.02, .01, 0), Ease.SMOOTH).hands(42, HEARTS, HEARTS.by(.02, -.05, -.02), Ease.SMOOTH).hands(AWAKENED + LATE, HEARTS, HEARTS.by(.02, -.05, -.02), Ease.SMOOTH)
                .hands(AWAKENED + LATE + 3, ASIDE.by(0, .1, 0), ASIDE.by(0, .08, 0), Ease.SNAP).hands(AWAKENED + 14, ASIDE.by(0, .04, 0), ASIDE.by(0, .02, 0), Ease.SMOOTH).hands(AWAKENED + 32, OPEN.by(.1, -.2, .02).turned(8, -10), OPEN.by(.1, -.22, .02).turned(8, -10), Ease.SMOOTH);
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, 0);
        alive(pose, age, ageInTicks, main, true, inward);
        alive(pose, age, ageInTicks, off, false, -inward);
        model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
    }
    /** What the hands do besides: a wave, a hammer, a breath. {@code in} is toward the middle for this arm. */
    private static void alive(ArmPose pose, float age, float time, ModelPart arm, boolean main, float in) {
        switch (pose) {
            case MIMIC_LISTEN, MIMIC_SENSE -> { if (pose == MIMIC_LISTEN || !main) { arm.xRot += Mth.sin(time * .13F + (main ? 0 : 1.7F)) * .06F; arm.yRot -= in * Mth.sin(time * .1F + (main ? 1 : 0)) * .05F; } }
            // Swinging with the weight, both the same way.
            case MIMIC_WITH -> arm.xRot += Beats.wave(age, 22, .42) * (main ? 1 : -1) * Beats.settled(age, 3);
            case MIMIC_BELL -> { arm.zRot -= in * (main ? 1 : -1) * .75F * tolls(age); arm.xRot -= .1F * Math.abs(tolls(age)); }
            case MIMIC_WORK -> { if (main) arm.xRot += hammers(age) * .95F - .35F; else arm.yRot += in * Mth.sin(age * .35F) * .05F; }
            case MIMIC_BRUSH -> { if (main) arm.xRot += Math.abs(Mth.sin(age * .9F)) * .1F; }
            case MIMIC_FOLDED, MIMIC_QUIET, MIMIC_GUARD, MIMIC_SOUL, MIMIC_BOTH_ARMS -> arm.xRot += Mth.sin(time * .17F + (main ? 0 : .6F)) * .025F;
            case MIMIC_CALM -> { if (main) arm.xRot += Mth.sin(time * .3F) * .03F; }
            case MIMIC_SURGE -> arm.xRot -= heartbeat(age) * .1F;
            case MIMIC_EVERYONE -> arm.xRot += Mth.sin(time * 2.3F + (main ? 0 : 1.9F)) * .06F * Math.max(0, 1 - age / 18);
            // Over, and over, and over.
            case MIMIC_PLAIT -> { float k = Beats.settled(age, 1) * Beats.between(16 - age, 0, 4), t = age * 1.15F + (main ? 0 : Mth.PI); arm.xRot += Mth.sin(t) * .3F * k; arm.yRot += in * Mth.cos(t) * .24F * k; }
            case MIMIC_AWAKEN -> {
                if (main && age > 22 && age < 30) arm.zRot += Mth.sin((age - 23) * 1.4F) * .3F * Beats.settled(age, 21);
                float shake = Beats.between(age, 34, AWAKENED) * (age < AWAKENED + LATE ? 1 : 0);
                arm.xRot += Mth.sin(time * 3.1F + (main ? 0 : 1.3F)) * .05F * shake;
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double out = 0, up = 0, turn = 0;
        switch (pose) {
            case MIMIC_LISTEN, MIMIC_SENSE -> { if (pose == MIMIC_LISTEN || !main) up = Mth.sin(time * .13F + (main ? 0 : 1.7F)) * .012F; }
            case MIMIC_WITH -> up = Beats.wave(age, 22, .05) * (main ? 1 : -1) * Beats.settled(age, 3);
            case MIMIC_WORK -> { if (main) { float k = hammers(age); up = .1 - .18 * k; turn = 10 * k; } else out = Mth.sin(age * .35F) * .012F; }
            case MIMIC_BRUSH -> { if (main) up = -Math.abs(Mth.sin(age * .9F)) * .02F; }
            case MIMIC_FOLDED, MIMIC_QUIET, MIMIC_GUARD, MIMIC_SOUL, MIMIC_BOTH_ARMS -> up = Mth.sin(time * .17F + (main ? 0 : .6F)) * .007F;
            case MIMIC_SURGE -> up = heartbeat(age) * .02F;
            case MIMIC_EVERYONE -> out = Mth.sin(time * 2.3F + (main ? 0 : 1.9F)) * .012F * Math.max(0, 1 - age / 18);
            case MIMIC_PLAIT -> { float k = Beats.settled(age, 1) * Beats.between(16 - age, 0, 4), t = age * 1.15F + (main ? 0 : Mth.PI); up = Mth.sin(t) * .06 * k; out = Mth.cos(t) * .05 * k; }
            case MIMIC_AWAKEN -> {
                if (main && age > 22 && age < 30) out = Mth.sin((age - 23) * 1.4F) * .06 * Beats.settled(age, 21);
                if (age < AWAKENED + LATE) up = Mth.sin(time * 3.1F + (main ? 0 : 1.3F)) * .01F * Beats.between(age, 34, AWAKENED);
            }
            default -> { }
        }
        (main ? h.main() : h.off()).by(out, up, 0).turned(turn, 0).apply(stack, side);
    }
}
