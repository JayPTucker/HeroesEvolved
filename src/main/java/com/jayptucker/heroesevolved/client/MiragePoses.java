package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;
import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageMotion.*;

/**
 * Mirage's arms on {@code MirageMotion}'s beats: a storyteller's. The open hand goes to where they are meant to look, the
 * other keeps out of it; flat palms find walls that aren't there; and a clap says it's so. Never a fist but round the
 * handle of a hammer nobody has.
 */
public final class MiragePoses {
    private MiragePoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("MIRAGE_"); }

    /** Off the sides, open: at ease. */
    private static final Arms EASY = both(-.04, 0, .1);
    /** Flung open, raised to the front, for everybody to look along. */
    private static final double WIDE_X = -1.42, WIDE_Y = -1.05;
    /** Both palms flat ahead on something. */
    private static final Arms FLAT_ON = both(-1.62, .1, 0);
    private static final Arms TOGETHER = both(-1.5, .42, 0), APART = both(-1.42, -.95, 0);

    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, WIDE = FirstHand.WIDE, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, HIP = FirstHand.HIP;
    /** Held out to the side of the view, palm up: look at that. */
    private static final FirstHand SHOWS = OPEN.by(.2, .02, -.06).turned(0, -16);
    /** Flat against something in front, fingers up. */
    private static final FirstHand PALM = AHEAD.by(.02, .06, -.02).turned(-20, 0);
    /** Palm to palm, in the middle. */
    private static final FirstHand MEETS = AHEAD.by(-.17, .02, .02).turned(0, 14);
    private static final FirstHand PARTS = OPEN.by(.26, .04, 0).turned(0, -14);
    /** Along the ground in front. */
    private static final FirstHand DOWN = AHEAD.by(.04, -.24, .06).turned(28, 0);
    /** Over the eyes. */
    private static final FirstHand COVERS = AHEAD.by(-.1, .14, .16).turned(-30, 18);

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // The show.
        score(MIRAGE_SHOW, .5).arms(0, arms(-1.05, .75, 0, -.3, .2, .1), null).arms(OUT, arms(WIDE_X, WIDE_Y, 0, -.2, 0, .34), Ease.SNAP).arms(SHOW_ENDS, arms(-1.32, -.95, 0, -.16, 0, .3), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, GONE, null).hands(OUT, SHOWS, GONE, Ease.SNAP).hands(SHOW_ENDS, SHOWS.by(.02, -.02, 0), GONE, Ease.SMOOTH).hands(16, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_SKY, 0).arms(0, arms(-3.3, 0, .2, .3, 0, .3), null).arms(6, arms(-1.5, .35, 0, .5, 0, .34), Ease.DRIVE).arms(11, arms(-1.1, .6, 0, .3, 0, .3), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, FirstHand.UP, GONE, null).hands(3, RAISED.by(0, .06, 0), GONE, Ease.SMOOTH).hands(7, AHEAD.by(-.2, 0, -.04).turned(0, 22), GONE, Ease.DRIVE).hands(18, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_HERD, 0).arms(0, both(-1.2, .5, 0), null).arms(3, both(-1.4, -1.2, 0), Ease.SNAP).arms(14, both(-1.3, -1.1, 0), Ease.SMOOTH).arms(20, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, PARTS, PARTS, Ease.SNAP).hands(14, PARTS.by(.02, -.02, 0), PARTS.by(.02, -.02, 0), Ease.SMOOTH).hands(20, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_TALL, 0).arms(0, arms(-.95, -.1, .1, .3, 0, .3), null).arms(1.5, arms(-.9, -.1, .1, .3, 0, .3), Ease.SMOOTH).arms(6, arms(-3.05, 0, .12, .1, 0, .4), Ease.SNAP).arms(11, arms(-2.95, 0, .12, .1, 0, .36), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, DOWN, GONE, null).hands(1.5, DOWN.by(0, .01, 0), GONE, Ease.SMOOTH).hands(6, RAISED.by(-.06, .1, 0), GONE, Ease.SNAP).hands(11, RAISED.by(-.06, .08, 0), GONE, Ease.SMOOTH).hands(18, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_DRIVE, 1).arms(0, arms(-1.3, -.5, 0, -.9, -.7, .1), null).arms(5, arms(-1.57, 0, 0, -1.0, -.95, .1), Ease.SMOOTH)
                .hands(0, SHOWS, PARTS.by(0, -.1, 0), null).hands(5, AHEAD.by(.06, .02, -.04), PARTS.by(.02, -.12, 0), Ease.SMOOTH);
        score(MIRAGE_LEAD, 0).arms(0, arms(-2.4, 0, .1, -.2, 0, .3), null).arms(6, arms(-2.85, -.1, .2, -.1, 0, .22), Ease.SMOOTH).hands(0, RAISED.by(.04, -.1, 0), GONE, null).hands(6, RAISED.by(.08, .06, 0), GONE, Ease.SMOOTH);

        // The look.
        score(MIRAGE_HUSH, 0).arms(0, arms(-1.3, .4, 0, -.3, 0, .2), null).arms(3, arms(-1.98, .62, 0, -.75, .1, .3), Ease.SNAP).arms(9, arms(-1.95, .6, 0, -.6, .1, .3), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(3, CHEST.by(-.08, .16, -.02).turned(-34, 0), LOW.by(-.1, .06, -.04), Ease.SNAP).hands(9, CHEST.by(-.08, .15, -.02).turned(-34, 0), LOW, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_POINT, 1).arms(0, arms(-1.3, .1, 0, -.1, 0, .2), null).arms(2, arms(-1.57, -.05, 0, -.15, 0, .55), Ease.SNAP).arms(9, arms(-1.52, -.05, 0, -.12, 0, .5), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, HIP, GONE, null).hands(2, AHEAD.by(.06, .03, -.1), GONE, Ease.SNAP).hands(9, AHEAD.by(.07, .02, -.08), GONE, Ease.SMOOTH).hands(15, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_BOTH, .4).arms(0, arms(-1.2, .85, 0, -1.05, .85, 0), null).arms(2.5, both(-1.45, -1.05, 0), Ease.SNAP).arms(9, both(-1.38, -1.0, 0), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.06, .06, 0), CHEST, null).hands(2.5, PARTS, PARTS, Ease.SNAP).hands(9, PARTS.by(.01, -.02, 0), PARTS.by(.01, -.02, 0), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_STIR, 0).arms(0, both(-.8, .1, .1), null).arms(4, both(-1.6, -.2, .1), Ease.SNAP).hands(0, LOW, LOW, null).hands(4, OPEN.by(.04, .02, 0), OPEN.by(.04, .02, 0), Ease.SNAP);

        // The mime.
        score(MIRAGE_FRONT, .3).arms(0, both(-1.2, .5, 0), null).arms(1.5, FLAT_ON, Ease.SNAP).arms(7, both(-1.6, -.85, 0), Ease.SMOOTH).arms(9, both(-1.55, -.85, 0), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.5, PALM.by(-.08, 0, 0), PALM.by(-.08, 0, 0), Ease.SNAP).hands(7, PALM.by(.26, 0, 0), PALM.by(.26, 0, 0), Ease.SMOOTH).hands(9, PALM.by(.26, -.02, .02), PALM.by(.26, -.02, .02), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_HOUSE, 0).arms(0, both(-2.95, .1, -.28), null).arms(5, both(-2.3, .05, .5), Ease.SMOOTH).arms(12, both(-1.9, -.2, .3), Ease.SMOOTH)
                .hands(0, RAISED.by(-.22, .06, 0), RAISED.by(-.22, .06, 0), null).hands(5, RAISED.by(.02, -.04, 0), RAISED.by(.02, -.04, 0), Ease.SMOOTH).hands(12, PALM.by(.24, .02, .02), PALM.by(.24, .02, .02), Ease.SMOOTH);
        score(MIRAGE_PAINT, 0).arms(0, arms(-.95, .6, 0, .3, 0, .3), null).arms(3.5, arms(-2.65, .1, 0, .2, 0, .4), Ease.SNAP).arms(7, arms(-1.0, -.7, 0, .3, 0, .3), Ease.DRIVE).arms(14, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(-.2, 0, 0), GONE, null).hands(3.5, PALM.by(-.02, .16, 0), GONE, Ease.SNAP).hands(7, DOWN.by(.03, 0, 0), GONE, Ease.DRIVE).hands(14, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_PIT, 0).arms(0, arms(-1.15, .8, 0, .1, 0, .3), null).arms(5, arms(-1.05, -.75, 0, -.3, 0, .4), Ease.SNAP).arms(10, arms(-1.0, -.7, 0, -.3, 0, .36), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(-.24, 0, 0).turned(0, 20), GONE, null).hands(5, DOWN.by(.02, .03, 0).turned(0, -8), GONE, Ease.SNAP).hands(10, DOWN.by(.03, .02, 0), GONE, Ease.SMOOTH).hands(18, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_TAKE, 1).arms(0, arms(-1.5, 0, 0, .1, 0, .2), null).arms(2, arms(-1.57, 0, 0, .1, 0, .2), Ease.SMOOTH).arms(6, arms(-.9, .8, 0, -.05, 0, .16), Ease.SNAP).arms(13, EASY, Ease.SMOOTH)
                .hands(0, AHEAD, GONE, null).hands(2, AHEAD.by(-.01, .01, -.04), GONE, Ease.SMOOTH).hands(6, CHEST.by(0, -.06, .02), GONE, Ease.SNAP).hands(13, LOW, GONE, Ease.SMOOTH);

        // The clap.
        score(MIRAGE_CLAP, .3).arms(0, APART, null).arms(CLAPPED, TOGETHER, Ease.DRIVE).arms(4, both(-1.42, .39, 0), Ease.SNAP).arms(OPENS, both(-1.42, .4, 0), Ease.SMOOTH).arms(OPENS + 2, both(-1.25, -.4, .1), Ease.SNAP).arms(17, EASY, Ease.SMOOTH)
                .hands(0, PARTS, PARTS, null).hands(CLAPPED, MEETS, MEETS, Ease.DRIVE).hands(4, MEETS.by(.01, -.02, .03), MEETS.by(.01, -.02, .03), Ease.SNAP).hands(OPENS, MEETS.by(.01, -.02, .03), MEETS.by(.01, -.02, .03), null).hands(OPENS + 2, OPEN, OPEN, Ease.SNAP).hands(17, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_CLAP_RUN, .2).arms(0, both(-1.3, -.6, 0), null).arms(CLAPPED, both(-1.4, .42, 0), Ease.DRIVE).arms(6, both(-1.2, .3, 0), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, PARTS, PARTS, null).hands(CLAPPED, MEETS.by(0, -.04, .02), MEETS.by(0, -.04, .02), Ease.DRIVE).hands(6, OPEN.by(-.06, -.04, 0), OPEN.by(-.06, -.04, 0), Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_PRESS, .2).arms(0, TOGETHER, null).arms(6, both(-1.3, .44, 0), Ease.SMOOTH).hands(0, MEETS, MEETS, null).hands(6, MEETS.by(0, -.06, .05), MEETS.by(0, -.06, .05), Ease.SMOOTH);

        // Misdirection. The off hand is the lie; the main one is the truth.
        score(MIRAGE_JAB, 1).arms(0, arms(-.6, .3, .1, -1.75, .1, 0), null).arms(FEINTED, arms(-.4, .2, .1, -1.85, .1, 0), Ease.SMOOTH).arms(STRUCK, arms(-1.15, .35, 0, -.7, -.3, .2), Ease.DRIVE).arms(5, arms(-1.05, .3, 0, -.4, 0, .2), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, GONE, AHEAD.by(-.02, .1, -.06), null).hands(FEINTED, GONE, AHEAD.by(-.02, .12, -.08), Ease.SMOOTH).hands(STRUCK, AHEAD.by(-.02, -.1, -.14).turned(10, 0), AHEAD.by(.24, -.04, .1), Ease.DRIVE).hands(5, AHEAD.by(0, -.1, -.08).turned(10, 0), GONE, Ease.SNAP).hands(10, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_LOOK, 1).arms(0, arms(-1.95, -.3, 0, -.5, .3, .1), null).arms(2, arms(-2.0, -.35, 0, -.4, .3, .1), Ease.SMOOTH).arms(4, arms(-1.6, -.7, 0, -1.55, .5, 0), Ease.DRIVE).arms(6.5, arms(-1.0, -.5, .1, -1.45, .8, 0), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(.12, .16, -.1).turned(-14, 0), GONE, null).hands(2, AHEAD.by(.12, .17, -.12).turned(-14, 0), GONE, Ease.SMOOTH).hands(4, AHEAD.by(.24, .1, 0), AHEAD.by(-.1, .02, -.12), Ease.DRIVE).hands(6.5, WIDE, AHEAD.by(-.22, .02, -.04).turned(0, 20), Ease.SNAP).hands(12, GONE, LOW, Ease.SMOOTH);
        score(MIRAGE_HAMMER, 0).arms(0, both(-1.2, .5, 0), null).arms(HAMMER_UP, both(-3.15, .14, .06), Ease.SNAP).arms(HAMMER_DOWN, both(-.72, .3, 0), Ease.DRIVE).arms(9, both(-.76, .3, 0), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.06, .04, -.04), CHEST.by(-.06, .04, -.04), null).hands(HAMMER_UP, RAISED.by(-.02, .02, 0), RAISED.by(-.02, .02, 0), Ease.SNAP).hands(HAMMER_DOWN, DOWN.by(-.12, 0, 0), DOWN.by(-.12, 0, 0), Ease.DRIVE).hands(9, DOWN.by(-.12, .01, 0), DOWN.by(-.12, .01, 0), Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_LOW, .5).arms(0, arms(-1.8, -.3, 0, -.2, 0, .4), null).arms(STRUCK, arms(-2.2, -.5, .1, .2, 0, .7), Ease.SNAP).arms(5, arms(-2.0, -.5, .1, .2, 0, .6), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.02, .06, 0), GONE, null).hands(STRUCK, OPEN.by(.12, .16, -.02), GONE, Ease.SNAP).hands(5, OPEN.by(.12, .14, 0), GONE, Ease.SMOOTH).hands(11, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_DODGE, 0).arms(0, both(-.2, 0, .3), null).arms(2, both(.5, .1, .02), Ease.SNAP).arms(7, both(.45, .1, .02), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH).hands(0, LOW, LOW, null).hands(2, GONE, GONE, Ease.SNAP).hands(7, GONE, GONE, null).hands(12, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_COUNTER, 1).arms(0, arms(-1.0, .3, 0, .3, 0, .1), null).arms(2, arms(-1.57, .04, 0, .45, 0, .1), Ease.DRIVE).arms(6, arms(-1.52, .04, 0, .4, 0, .1), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, HIP, GONE, null).hands(2, AHEAD.by(-.08, .03, -.18), GONE, Ease.DRIVE).hands(6, AHEAD.by(-.07, .02, -.14), GONE, Ease.SMOOTH).hands(13, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_IDLE, 0).arms(0, arms(-.75, .25, .1, .12, 0, .16), null).arms(4, arms(-.85, .1, .16, .12, 0, .16), Ease.SMOOTH).arms(18, arms(-.8, .1, .16, .12, 0, .16), Ease.SMOOTH).arms(24, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, -.12, 0), GONE, null).hands(18, OPEN.by(.04, -.14, 0), GONE, Ease.SMOOTH).hands(24, LOW, GONE, Ease.SMOOTH);

        // The tree's, and the price.
        score(MIRAGE_DARE, 0).arms(0, both(-.9, .3, .1), null).arms(3, both(-.35, 0, 1.1), Ease.SNAP).arms(8, both(-.6, 0, .95), Ease.SMOOTH).arms(11, both(-.3, 0, 1.1), Ease.SNAP).arms(14, both(-.35, 0, 1.0), Ease.SMOOTH).arms(20, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, OPEN.by(.14, -.08, 0), OPEN.by(.14, -.08, 0), Ease.SNAP).hands(8, OPEN.by(.12, .02, .06), OPEN.by(.12, .02, .06), Ease.SMOOTH).hands(11, OPEN.by(.14, -.08, 0), OPEN.by(.14, -.08, 0), Ease.SNAP).hands(20, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_FACE, 0).arms(0, both(-.4, .3, .05), null).arms(5, both(-.62, .52, 0), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(5, CHEST.by(-.08, -.14, .02), CHEST.by(-.08, -.14, .02), Ease.SMOOTH);
        score(MIRAGE_HEAT, 0).arms(0, both(-.7, 0, .2), null).arms(13, both(-1.75, .1, .06), Ease.SMOOTH).arms(16, both(-2.6, 0, -.55), Ease.SNAP).arms(26, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(.06, 0, 0), DOWN.by(.06, 0, 0), null).hands(13, OPEN.by(-.04, .06, 0), OPEN.by(-.04, .06, 0), Ease.SMOOTH).hands(16, RAISED.by(.1, .1, 0), RAISED.by(.1, .1, 0), Ease.SNAP).hands(26, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_LIGHT, 0).arms(0, both(-.7, .2, 0), null).arms(6, arms(-1.3, .35, 0, -1.15, .3, 0), Ease.SMOOTH).arms(20, arms(-1.2, .3, 0, -1.35, .4, 0), Ease.SMOOTH).arms(30, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(6, OPEN.by(-.08, -.02, .06), OPEN.by(-.06, -.08, .08), Ease.SMOOTH).hands(20, OPEN.by(-.08, -.06, .06), OPEN.by(-.08, 0, .06), Ease.SMOOTH).hands(30, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_LAVA, 0).arms(0, both(-1.05, .6, 0), null).arms(5, both(-.95, -.8, .1), Ease.SNAP).arms(8, both(-2.5, 0, -.5), Ease.SNAP).arms(17, both(-2.3, 0, -.5), Ease.SMOOTH).arms(26, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(-.2, 0, 0), DOWN.by(-.2, 0, 0), null).hands(5, DOWN.by(.03, .02, 0), DOWN.by(.03, .02, 0), Ease.SNAP).hands(8, RAISED.by(.06, .02, 0), RAISED.by(.06, .02, 0), Ease.SNAP).hands(17, RAISED.by(.06, 0, 0), RAISED.by(.06, 0, 0), Ease.SMOOTH).hands(26, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_FATA, 0).arms(0, both(-.9, -.1, .2), null).arms(7, both(-.95, -.1, .2), Ease.SMOOTH).arms(24, both(-2.9, 0, -.2), Ease.SMOOTH).arms(32, both(-2.95, 0, -.22), Ease.SMOOTH).arms(40, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(.14, 0, 0), DOWN.by(.14, 0, 0), null).hands(7, DOWN.by(.14, .03, 0), DOWN.by(.14, .03, 0), Ease.SMOOTH).hands(24, RAISED.by(.04, .08, 0), RAISED.by(.04, .08, 0), Ease.SMOOTH).hands(32, RAISED.by(.05, .1, 0), RAISED.by(.05, .1, 0), Ease.SMOOTH).hands(40, LOW, LOW, Ease.SMOOTH);

        // The Supers.
        score(MIRAGE_NOTHING, 1).arms(0, arms(-1.3, .2, 0, .1, 0, .2), null).arms(4, arms(-1.62, 0, 0, .3, 0, .06), Ease.SMOOTH).arms(9, arms(-1.65, 0, 0, .35, 0, .06), Ease.SMOOTH).arms(NOTHING_AT, arms(-.78, .1, 0, .35, 0, .06), Ease.SMOOTH).arms(NOTHING_AT + 7, arms(-.74, .1, 0, .3, 0, .1), Ease.SMOOTH).arms(NOTHING_AT + 14, EASY, Ease.SMOOTH)
                .hands(0, HIP, GONE, null).hands(4, AHEAD.by(-.04, .06, -.12), GONE, Ease.SMOOTH).hands(9, AHEAD.by(-.04, .07, -.12), GONE, Ease.SMOOTH).hands(NOTHING_AT, DOWN.by(-.04, .02, -.1), GONE, Ease.SMOOTH).hands(NOTHING_AT + 7, DOWN.by(-.04, 0, -.1), GONE, Ease.SMOOTH).hands(NOTHING_AT + 14, LOW, GONE, Ease.SMOOTH);
        score(MIRAGE_SAFE, 0).arms(0, both(-1.0, .3, 0), null).arms(6, both(-3.0, .1, -.3), Ease.SMOOTH).arms(HOUSE_AT - 3, both(-1.55, .45, 0), Ease.SMOOTH).arms(HOUSE_AT, both(-1.5, -1.3, 0), Ease.DRIVE).arms(HOUSE_AT + 14, both(-1.42, -1.25, 0), Ease.SMOOTH).arms(HOUSE_AT + 24, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(6, RAISED.by(-.04, .02, 0), RAISED.by(-.04, .02, 0), Ease.SMOOTH).hands(HOUSE_AT - 3, MEETS, MEETS, Ease.SMOOTH).hands(HOUSE_AT, PALM.by(.34, .02, 0), PALM.by(.34, .02, 0), Ease.DRIVE).hands(HOUSE_AT + 14, PALM.by(.35, 0, 0), PALM.by(.35, 0, 0), Ease.SMOOTH).hands(HOUSE_AT + 24, LOW, LOW, Ease.SMOOTH);
        score(MIRAGE_FINE, 0).arms(0, both(-1.7, -.1, .1), null).arms(8, both(-1.15, -.15, .1), Ease.SMOOTH).arms(14, both(-1.0, -.2, .12), Ease.SMOOTH).arms(19, arms(-1.35, -.55, 0, -.9, .85, 0), Ease.SNAP).arms(34, arms(-1.28, -.6, 0, -.88, .83, 0), Ease.SMOOTH).arms(44, EASY, Ease.SMOOTH)
                .hands(0, PALM.by(.1, .04, 0), PALM.by(.1, .04, 0), null).hands(8, OPEN.by(.02, -.06, 0), OPEN.by(.02, -.06, 0), Ease.SMOOTH).hands(14, OPEN.by(.04, -.12, 0), OPEN.by(.04, -.12, 0), Ease.SMOOTH).hands(19, SHOWS, CHEST, Ease.SNAP).hands(34, SHOWS.by(.02, -.02, 0), CHEST, Ease.SMOOTH).hands(44, LOW, LOW, Ease.SMOOTH);

        // The awakening.
        score(MIRAGE_AWAKEN, 0).arms(0, both(-.9, .1, .2), null).arms(COVERED, arms(-2.15, .62, 0, -2.0, .75, 0), Ease.SNAP).arms(AWAKENED - 8, arms(-2.1, .62, 0, -1.95, .75, 0), Ease.SMOOTH).arms(AWAKENED + 4, arms(-1.0, .4, 0, -1.1, .5, 0), Ease.SMOOTH).arms(AWAKENED + 9, arms(-.8, .3, .05, -.9, .4, .05), Ease.SMOOTH)
                .arms(TOUCHES, arms(-1.45, .05, 0, -.4, .1, .1), Ease.SMOOTH).arms(TOUCHES + 3, arms(-1.47, .05, 0, -.4, .1, .1), Ease.SMOOTH).arms(THROUGH, arms(-1.55, 0, 0, .1, 0, .2), Ease.SMOOTH).arms(THROUGH + 12, arms(-1.05, .2, 0, -.05, 0, .14), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(COVERED, COVERS, COVERS.by(.02, -.03, .02), Ease.SNAP).hands(AWAKENED - 8, COVERS.by(0, -.01, 0), COVERS.by(.02, -.04, .02), Ease.SMOOTH).hands(AWAKENED + 4, OPEN.by(-.02, -.12, .02), OPEN.by(0, -.14, .02), Ease.SMOOTH).hands(AWAKENED + 9, LOW, LOW, Ease.SMOOTH)
                .hands(TOUCHES, PALM, GONE, Ease.SMOOTH).hands(TOUCHES + 3, PALM.by(0, .01, 0), GONE, Ease.SMOOTH).hands(THROUGH, PALM.by(-.06, 0, -.2).turned(6, 0), GONE, Ease.SMOOTH).hands(THROUGH + 12, OPEN.by(-.04, -.06, 0), GONE, Ease.SMOOTH);
    }

    /** Held poses: how the arms go on moving, against each other. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case MIRAGE_STIR -> .5F * (float) Beats.wave(age, 18, 1) * Beats.settled(age, 2);
            case MIRAGE_HERD -> .14F * (float) Beats.wave(age, 9, 1) * (1 - Beats.move(age, 14, 20, Ease.SMOOTH));
            case MIRAGE_LEAD -> .06F * (float) Beats.wave(age, 24, 1);
            case MIRAGE_PRESS -> .02F * Mth.sin(time * 2.6F) * (.4F + Beats.between(age, 10, HOLD_MOST));
            case MIRAGE_AWAKEN -> age < AWAKENED - 6 ? .03F * Mth.sin(time * 2.2F) : 0;
            case MIRAGE_FATA -> .03F * Mth.sin(time * .4F);
            case MIRAGE_FACE -> 0;
            default -> .012F * Mth.sin(time * .2F);
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        if (s != null) pose(s, s.arms(age), aimX, aimY, main, off, in, work(pose, age, time));
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Score s = SCORES.get(pose);
        if (s == null) { LOW.apply(stack, side); return; }
        Hands h = s.hands(age);
        (main ? h.main() : h.off()).by(0, work(pose, age, time) * (main ? .3 : -.3), 0).apply(stack, side);
    }
}
