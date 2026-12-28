package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.regeneration.RegenGeometry;
import com.jayptucker.heroesevolved.regeneration.RegenMotion;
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

/**
 * Regeneration's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). An arm's something to spend: it goes out first to be hit, gets held
 * up and looked at while it closes, and comes back round from behind the hip. The timing is {@link RegenMotion}'s, which bends the body
 * under them.
 */
public final class RegenPoses {
    private RegenPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static final Arms EASY = both(-.04, 0, .12);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED,
            UP = FirstHand.UP, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP;
    /** Held up where they can see it, the back of it to them: is that all right? It is. */
    private static final FirstHand LOOK = OPEN.by(-.1, .1, .02).turned(-22, 14);
    /** Hands on something under them. */
    private static final FirstHand DOWN = AHEAD.by(0, -.2, .06).turned(26, 0);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }
    private static final float HIT = RegenGeometry.HIT;

    static {
        // ---- The knit
        score(REGEN_MEND, 0).arms(0, both(-1.0, .75, .05), null).arms(1.5, arms(-1.15, .95, 0, -.95, .9, .05), Ease.SNAP).arms(RegenMotion.CLOSING, arms(-1.2, 1.0, 0, -.98, .95, .05), Ease.SMOOTH)
                .arms(RegenMotion.CLOSED, arms(-1.55, -.35, .2, .1, 0, .7), Ease.SNAP).arms(10, arms(-1.45, -.2, .2, .05, 0, .35), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.5, CHEST.by(-.08, .06, .02), CHEST.by(-.08, -.02, .04), Ease.SNAP).hands(RegenMotion.CLOSING, CHEST.by(-.09, .05, .03), CHEST.by(-.09, -.02, .05), Ease.SMOOTH)
                .hands(RegenMotion.CLOSED, LOOK, LOW, Ease.SNAP).hands(10, LOOK.turned(-30, -10), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(REGEN_KNITTING, 0).arms(0, both(-.5, .4, .1), null).arms(4, arms(-.95, .92, .02, -1.12, .8, .02), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(4, CHEST.by(-.04, .02, 0), CHEST.by(-.06, .08, 0), Ease.SMOOTH);
        // The forearm up, and the other hand round it.
        score(REGEN_KNIT_ARM, 0).arms(0, arms(-1.5, .1, .1, -.3, 0, .3), null).arms(3, arms(-1.5, .62, .05, -1.3, .85, 0), Ease.SNAP).arms(6, arms(-1.56, .6, .05, -1.34, .88, 0), Ease.SMOOTH).arms(9, arms(-1.7, .1, .1, -.3, .1, .2), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, AHEAD, LOW, null).hands(3, LOOK.by(-.06, -.06, .04), CHEST.by(-.1, .14, -.06), Ease.SNAP).hands(6, LOOK.by(-.06, -.07, .05), CHEST.by(-.1, .13, -.05), Ease.SMOOTH).hands(9, LOOK, LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(REGEN_PUSH_OUT, 0).arms(0, both(-.8, .8, .05), null).arms(3, both(-.75, 1.05, 0), Ease.SMOOTH).arms(5, both(-.45, -.1, 1.3), Ease.DRIVE).arms(9, both(-.35, 0, 1.05), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, CHEST.by(-.08, -.06, .06), CHEST.by(-.08, -.08, .06), Ease.SMOOTH).hands(5, OPEN.by(.24, .06, -.04), OPEN.by(.24, .04, -.02), Ease.DRIVE).hands(9, OPEN.by(.2, 0, .02), OPEN.by(.2, -.02, .02), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(REGEN_HARDEN, 0).arms(0, both(-.9, .6, .1), null).arms(6, both(-1.05, .95, 0), Ease.SMOOTH).arms(9, both(-.75, -.25, 1.15), Ease.SNAP).arms(20, both(-.1, 0, .35), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(6, CHEST.by(-.08, .02, .05), CHEST.by(-.08, 0, .05), Ease.SMOOTH).hands(9, OPEN.by(.12, .1, -.02), OPEN.by(.12, .08, 0), Ease.SNAP).hands(20, LOW, LOW, Ease.SMOOTH);
        score(REGEN_AWAKEN, 0).arms(0, arms(-.9, .7, .05, -.3, .1, .1), null).arms(22, arms(-1.0, .9, 0, -.7, .8, .05), Ease.SMOOTH).arms(RegenMotion.AWAKENED - 5, arms(-1.05, 1.0, 0, -.2, 0, .12), Ease.SMOOTH).arms(RegenMotion.AWAKENED, arms(-1.05, 1.0, 0, -.2, 0, .12), Ease.SMOOTH)
                .arms(RegenMotion.AWAKENED + 2.5, both(-.5, -.1, 1.25), Ease.SNAP).arms(RegenMotion.AWAKENED + 12, both(-.3, 0, .8), Ease.SMOOTH).arms(RegenMotion.AWAKENED + 24, arms(-1.45, .15, .1, -1.35, .3, .1), Ease.SMOOTH).arms(RegenMotion.AWAKENED + 38, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(22, CHEST.by(-.06, .02, .04), CHEST.by(-.06, -.04, .04), Ease.SMOOTH).hands(RegenMotion.AWAKENED, CHEST.by(-.08, -.06, .06), CHEST.by(-.06, -.1, .05), Ease.SMOOTH)
                .hands(RegenMotion.AWAKENED + 2.5, OPEN.by(.2, .06, -.02), OPEN.by(.2, .04, 0), Ease.SNAP).hands(RegenMotion.AWAKENED + 12, OPEN.by(.16, 0, 0), OPEN.by(.16, -.02, .02), Ease.SMOOTH).hands(RegenMotion.AWAKENED + 24, LOOK, LOOK.by(0, -.06, .03), Ease.SMOOTH).hands(RegenMotion.AWAKENED + 38, LOW, LOW, Ease.SMOOTH);

        // ---- The hand that gives it: palm up, and the other hand's round that wrist
        score(REGEN_OFFER, 1).arms(0, arms(-1.0, .1, .1, -.7, .6, .05), null).arms(2.5, arms(-1.42, -.02, .05, -1.15, .75, 0), Ease.SNAP).arms(8, arms(-1.36, 0, .05, -1.1, .75, 0), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(2.5, AHEAD.by(-.02, .02, -.08).turned(-10, 0), CHEST.by(-.1, .08, -.08), Ease.SNAP).hands(8, AHEAD.by(-.02, 0, -.05).turned(-14, 0), CHEST.by(-.1, .06, -.06), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(REGEN_STREAM, 1).arms(0, arms(-1.4, 0, .05, -1.15, .75, 0), null).arms(40, arms(-1.22, .06, .05, -1.05, .85, 0), Ease.SMOOTH)
                .hands(0, AHEAD.by(-.02, .02, -.08).turned(-10, 0), CHEST.by(-.1, .08, -.08), null).hands(40, AHEAD.by(-.02, -.05, -.04).turned(-16, 0), CHEST.by(-.1, .02, -.04), Ease.SMOOTH);
        score(REGEN_BOTTLE, 0).arms(0, both(-.7, .2, .1), null).arms(4, arms(-1.5, .42, .05, -.95, .5, 0), Ease.SMOOTH).arms(10, arms(-1.52, .45, .05, -.95, .52, 0), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(4, AHEAD.by(-.12, .1, .04), OPEN.by(-.24, -.14, .02), Ease.SMOOTH).hands(10, AHEAD.by(-.13, .08, .05), OPEN.by(-.24, -.14, .02), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(REGEN_FLING, .6).arms(0, arms(-1.15, .95, .05, .1, 0, .4), null).arms(2.5, arms(-1.45, -.35, .15, .2, 0, .55), Ease.SNAP).arms(6, arms(-1.2, -.75, .4, .15, 0, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.24, .06, 0), GONE, null).hands(2.5, AHEAD.by(.1, .05, -.06), GONE, Ease.SNAP).hands(6, WIDE.by(-.14, .12, 0), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_EYES, 1).arms(0, arms(-.55, .2, .1, -.4, .1, .1), null).arms(1.5, arms(-1.75, .05, .05, -.4, .2, .1), Ease.SNAP).arms(5, arms(-1.55, -.2, .1, -.3, .1, .1), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, HIP, GONE, null).hands(1.5, AHEAD.by(0, .12, -.08).turned(-14, 0), GONE, Ease.SNAP).hands(5, AHEAD.by(.1, .08, 0).turned(-24, -8), GONE, Ease.SMOOTH).hands(12, LOW, GONE, Ease.SMOOTH);
        score(REGEN_SLAP, 0).arms(0, arms(-.8, 0, .3, -.4, .2, .1), null).arms(3, arms(-1.5, -.7, .35, -.5, .3, .1), Ease.SNAP)
                .hands(0, LOW, LOW, null).hands(3, RAISED.by(.05, -.02, -.06), LOW, Ease.SNAP);
        // Open to all of them; and then it's all in there with them.
        score(REGEN_EMBRACE, 0).arms(0, both(-1.2, -.5, .3), null).arms(4, both(-1.38, -1.0, .2), Ease.SMOOTH).arms(10, arms(-1.05, .85, 0, -.9, .95, 0), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, OPEN.by(.22, .08, 0), OPEN.by(.22, .06, .02), Ease.SMOOTH).hands(10, CHEST.by(-.06, .04, .02), CHEST.by(-.06, -.04, .04), Ease.SMOOTH);
        score(REGEN_DRAW, 1).arms(0, arms(-1.45, .02, .04, -.3, .1, .1), null).arms(RegenMotion.DRAWN_FROM, arms(-1.45, .02, .04, -.4, .2, .1), Ease.SMOOTH).arms(RegenMotion.DRAWN, arms(-1.05, 1.0, 0, -.95, .85, 0), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, AHEAD, GONE, null).hands(RegenMotion.DRAWN_FROM, AHEAD.by(0, 0, -.03), LOW, Ease.SMOOTH).hands(RegenMotion.DRAWN, CHEST.by(-.08, 0, .04), CHEST.by(-.08, -.06, .05), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(REGEN_INJECT, 1).arms(0, arms(-.4, .1, .2, -.6, .5, .1), null).arms(2, arms(-1.42, .04, .02, -.2, 0, .5), Ease.DRIVE).arms(5, arms(-1.42, .04, .02, -.1, 0, .45), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, HIP, LOW, null).hands(2, AHEAD.by(-.06, .03, -.14), GONE, Ease.DRIVE).hands(5, AHEAD.by(-.06, .02, -.13), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(REGEN_TOUCH, 1).arms(0, arms(-.7, .2, .1, -.2, 0, .2), null).arms(3, arms(-1.45, .02, .03, -.1, 0, .25), Ease.SMOOTH).arms(8, arms(-1.42, .02, .03, -.1, 0, .25), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST, GONE, null).hands(3, AHEAD.by(-.03, .05, -.08).turned(-20, 0), GONE, Ease.SMOOTH).hands(8, AHEAD.by(-.03, .04, -.09).turned(-20, 0), GONE, Ease.SMOOTH).hands(15, LOW, GONE, Ease.SMOOTH);

        // ---- The offer
        score(REGEN_BRACE, 0).arms(0, both(-1.1, .1, .3), null).arms(4, both(-1.45, .3, .12), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, AHEAD.by(.02, .06, .02).turned(-20, 0), AHEAD.by(.04, .02, .04).turned(-20, 0), Ease.SMOOTH);
        score(REGEN_STAND, 0).arms(0, both(-.4, 0, .5), null).arms(5, arms(-.55, -.2, 1.1, -.45, -.1, 1.2), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, OPEN.by(.2, .02, 0), OPEN.by(.22, 0, .02), Ease.SMOOTH);
        // Two fingers: come on.
        score(REGEN_DEFY, .6).arms(0, arms(-.8, 0, .2, -.1, 0, .4), null).arms(4, arms(-1.35, -.1, .15, .1, 0, .6), Ease.SMOOTH).arms(8, arms(-1.6, .05, .12, .1, 0, .6), Ease.SMOOTH).arms(11, arms(-1.35, -.1, .15, .1, 0, .6), Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(4, OPEN.by(-.04, 0, -.04), GONE, Ease.SMOOTH).hands(8, OPEN.by(-.04, .06, .06).turned(-30, 0), GONE, Ease.SMOOTH).hands(11, OPEN.by(-.04, 0, -.04), GONE, Ease.SMOOTH);
        // The forearm out across, for them to have. It doesn't stay up.
        score(REGEN_GUARD_LEFT, 1).arms(0, arms(.1, 0, .35, -1.3, .5, .05), null).arms(2, arms(.2, 0, .4, -1.5, .62, .05), Ease.SNAP).arms(8, arms(.1, 0, .5, -1.05, .75, .25), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, GONE, OPEN.by(-.14, 0, 0), null).hands(2, GONE, LOOK.by(-.12, .02, -.08), Ease.SNAP).hands(8, LOW, CHEST.by(-.04, .06, .04), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(REGEN_GUARD_RIGHT, 1).arms(0, arms(-1.3, .5, .05, .1, 0, .35), null).arms(2, arms(-1.5, .62, .05, .2, 0, .4), Ease.SNAP).arms(8, arms(-1.05, .75, .25, .1, 0, .5), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(-.14, 0, 0), GONE, null).hands(2, LOOK.by(-.12, .02, -.08), GONE, Ease.SNAP).hands(8, CHEST.by(-.04, .06, .04), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(REGEN_GUARD_LEG, 0).arms(0, both(-.4, 0, .4), null).arms(2, arms(-.7, -.1, .75, -.9, -.1, .6), Ease.SNAP).arms(6, arms(-.65, -.1, .7, -.85, -.1, .55), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, OPEN.by(.22, -.04, 0), OPEN.by(.2, .02, 0), Ease.SNAP).hands(6, OPEN.by(.2, -.06, 0), OPEN.by(.18, 0, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(REGEN_GUARD, 0).arms(0, both(-.2, 0, .6), null).arms(2, arms(-.1, 0, .95, .05, 0, .85), Ease.SNAP).arms(8, both(-.8, .5, .3), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, OPEN.by(.24, -.08, 0), OPEN.by(.24, -.1, .02), Ease.SNAP).hands(8, CHEST.by(0, .02, 0), CHEST.by(0, -.02, .02), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);

        // ---- The give
        score(REGEN_LIMP, 0).arms(0, both(-1.6, -.2, .5), null).arms(5, arms(-2.0, -.1, .55, -1.65, -.15, .8), Ease.SMOOTH)
                .hands(0, RAISED, RAISED, null).hands(5, RAISED.by(.04, .02, 0), RAISED.by(.02, -.06, .02), Ease.SMOOTH);
        score(REGEN_LOOSE, 0).arms(0, both(-.7, .8, .05), null).arms(2.5, arms(-.6, -.4, 1.2, -1.2, .6, .1), Ease.DRIVE).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2.5, OPEN.by(.24, .06, 0), CHEST.by(-.04, .08, -.06), Ease.DRIVE).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_DROP, 0).arms(0, arms(-1.05, .9, 0, -.6, -.1, .7), null).arms(4, arms(-2.55, .1, .4, -.1, 0, .45), Ease.DRIVE)
                .hands(0, CHEST, OPEN.by(.2, .04, 0), null).hands(4, LOW, GONE, Ease.DRIVE);
        score(REGEN_CATCH, 0).arms(0, both(-1.6, .1, .15), null).arms(4, both(-2.35, .12, .22), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, RAISED.by(-.06, .06, -.04), RAISED.by(-.06, .03, -.02), Ease.SMOOTH);
        score(REGEN_LEAP, 0).arms(0, both(-.4, 0, .5), null).arms(4, arms(-.7, -.1, 1.15, -.5, -.1, 1.3), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(4, OPEN.by(.24, .02, 0), OPEN.by(.24, .04, 0), Ease.SMOOTH);
        score(REGEN_LAND, 0).arms(0, arms(-.1, 0, .15, .1, 0, .6), null).arms(3, arms(-.12, 0, .16, .05, 0, .55), Ease.SMOOTH).arms(8, arms(-.6, .3, .1, -.2, 0, .3), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, DOWN, GONE, null).hands(3, DOWN.by(0, -.03, .02), GONE, Ease.SMOOTH).hands(8, CHEST, LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(REGEN_RISE, 0).arms(0, arms(-.1, 0, .12, -.9, .3, .1), null).arms(5, arms(-.3, .1, .1, -.95, .35, .05), Ease.SMOOTH).arms(9, arms(-.1, 0, .35, -.1, 0, .35), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, DOWN, LOW, null).hands(5, DOWN.by(.04, -.06, .02), CHEST, Ease.SMOOTH).hands(9, LOW, LOW, Ease.SMOOTH);
        SCORES.put(REGEN_COMPRESS, new Score(0).arms(0, both(-.5, .42, 0), null).hands(0, DOWN.by(-.2, .02, 0), DOWN.by(-.18, .05, -.02), null));
        // Hand on the shoulder; pull; and put it down.
        score(REGEN_LEAVE, 0).arms(0, arms(-1.2, 1.05, 0, -.2, 0, .1), null).arms(2, arms(-1.0, -.5, .5, .1, 0, .3), Ease.DRIVE).arms(7, arms(-.75, .1, .1, .1, 0, .25), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.14, .08, 0), GONE, null).hands(2, OPEN.by(.1, 0, -.02), GONE, Ease.DRIVE).hands(7, DOWN, GONE, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);

        // ---- The swing
        score(REGEN_PUMP, 0).arms(0, arms(-1.1, -.2, .3, -.3, 0, .2), null).arms(2, arms(-1.05, 1.02, 0, .15, 0, .6), Ease.DRIVE).arms(4, arms(-1.15, .8, .05, .15, 0, .6), Ease.SMOOTH).arms(6, arms(-1.05, 1.02, 0, .1, 0, .5), Ease.DRIVE).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, GONE, null).hands(2, CHEST.by(-.1, .06, .02), GONE, Ease.DRIVE).hands(4, CHEST.by(-.06, .12, -.06), GONE, Ease.SMOOTH).hands(6, CHEST.by(-.1, .06, .02), GONE, Ease.DRIVE).hands(14, LOW, LOW, Ease.SMOOTH);
        score(REGEN_STRIKE, 1).arms(0, arms(.6, 0, .3, -1.0, .2, .1), null).arms(1.2, arms(.75, 0, .35, -1.15, .1, .1), Ease.SMOOTH).arms(HIT, arms(-1.5, .1, .05, .3, 0, .4), Ease.DRIVE).arms(6, arms(-1.15, .85, .05, .4, 0, .35), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, HIP, LOW, null).hands(1.2, HIP.by(.08, -.12, .1), CHEST, Ease.SMOOTH).hands(HIT, AHEAD.by(-.06, .06, -.16), GONE, Ease.DRIVE).hands(6, CHEST.by(-.26, .06, -.1), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_STRIKE_LEFT, 1).arms(0, arms(-1.0, .2, .1, .6, 0, .3), null).arms(1.2, arms(-1.15, .1, .1, .75, 0, .35), Ease.SMOOTH).arms(HIT, arms(.3, 0, .4, -1.5, .1, .05), Ease.DRIVE).arms(6, arms(.4, 0, .35, -1.15, .85, .05), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, HIP, null).hands(1.2, CHEST, HIP.by(.08, -.12, .1), Ease.SMOOTH).hands(HIT, GONE, AHEAD.by(-.06, .06, -.16), Ease.DRIVE).hands(6, GONE, CHEST.by(-.26, .06, -.1), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_KICK, 0).arms(0, both(-.6, .1, .3), null).arms(HIT, arms(.35, 0, .8, -1.0, -.1, .55), Ease.DRIVE).arms(6, arms(.2, 0, .6, -.8, 0, .4), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(HIT, GONE, OPEN.by(.14, .02, 0), Ease.DRIVE).hands(6, LOW, OPEN.by(.14, -.06, .02), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_BARGE, 0).arms(0, both(-.4, 0, .4), null).arms(HIT, arms(.35, 0, .75, .3, 0, .85), Ease.DRIVE).arms(7, both(-.1, 0, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(HIT, WIDE, WIDE, Ease.DRIVE).hands(7, LOW, LOW, Ease.SMOOTH);
        score(REGEN_CHARGE, 0).arms(0, both(-.6, .2, .2), null).arms(2.5, arms(-1.05, .95, .05, .45, 0, .35), Ease.SNAP)
                .hands(0, LOW, LOW, null).hands(2.5, CHEST.by(-.1, .1, -.06), GONE, Ease.SNAP);
        score(REGEN_HAYMAKER, 1).arms(0, arms(.55, 0, .7, -1.2, .05, .15), null).arms(RegenMotion.ARRIVED, arms(-1.5, .25, .05, .35, 0, .5), Ease.DRIVE).arms(5, arms(-1.05, 1.05, .05, .5, 0, .4), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, HIP.by(.12, -.04, .02), OPEN, null).hands(RegenMotion.ARRIVED, AHEAD.by(-.1, .08, -.16), GONE, Ease.DRIVE).hands(5, CHEST.by(-.3, .02, -.08), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(REGEN_HOOK, 1).arms(0, arms(-.8, .3, .1, -.6, -.6, .6), null).arms(RegenMotion.ARRIVED, arms(.2, 0, .4, -1.52, .5, .05), Ease.DRIVE).arms(4.5, arms(.2, 0, .4, -1.3, 1.05, .05), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, LOW, OPEN.by(.18, -.04, 0), null).hands(RegenMotion.ARRIVED, GONE, AHEAD.by(-.14, .08, -.1), Ease.DRIVE).hands(4.5, GONE, CHEST.by(-.28, .08, -.06), Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(REGEN_HEADBUTT, 0).arms(0, both(-1.2, .1, .2), null).arms(RegenMotion.BUTTED, both(.45, 0, .35), Ease.DRIVE).arms(5, both(.2, 0, .35), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(RegenMotion.BUTTED, HIP.by(.1, -.1, .08), HIP.by(.1, -.12, .08), Ease.DRIVE).hands(5, LOW, LOW, Ease.SMOOTH);
        score(REGEN_TACKLE, 0).arms(0, both(-.7, .3, .2), null).arms(RegenMotion.ARRIVED, arms(-1.05, 1.0, .05, .35, 0, .4), Ease.SNAP).arms(7, arms(-1.05, 1.0, .05, .3, 0, .4), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(RegenMotion.ARRIVED, CHEST.by(-.12, .1, -.06), GONE, Ease.SNAP).hands(7, CHEST.by(-.12, .1, -.05), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(REGEN_STAMP, 0).arms(0, both(-.7, -.1, .8), null).arms(RegenMotion.ARRIVED, both(.1, 0, .45), Ease.DRIVE).arms(5, both(-.1, 0, .5), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .04, 0), OPEN.by(.2, .02, 0), null).hands(RegenMotion.ARRIVED, LOW, LOW, Ease.DRIVE);
        score(REGEN_PAYBACK, 1).arms(0, arms(.4, 0, .8, -1.1, .1, .15), null).arms(RegenMotion.PULLED, arms(.7, 0, .85, -1.3, 0, .15), Ease.SMOOTH).arms(RegenMotion.FLUNG, arms(-1.5, .2, .05, .4, 0, .5), Ease.DRIVE).arms(7, arms(-1.0, 1.1, .05, .5, 0, .4), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, HIP, OPEN, null).hands(RegenMotion.PULLED, HIP.by(.14, -.12, .1), OPEN.by(0, .04, -.04), Ease.SMOOTH).hands(RegenMotion.FLUNG, AHEAD.by(-.1, .1, -.18), GONE, Ease.DRIVE).hands(7, CHEST.by(-.32, 0, -.06), GONE, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(REGEN_THROW, .8).arms(0, arms(-2.9, .1, .3, -1.2, .1, .1), null).arms(1, arms(-3.0, .1, .3, -1.25, .05, .1), Ease.SMOOTH).arms(3, arms(-1.4, .1, .05, .2, 0, .4), Ease.DRIVE).arms(6, arms(-.7, .6, .05, .3, 0, .4), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, RAISED, LOW, null).hands(1, RAISED.by(.02, .04, .04), LOW, Ease.SMOOTH).hands(3, AHEAD.by(-.04, .1, -.12), GONE, Ease.DRIVE).hands(6, CHEST.by(-.14, -.06, -.04), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(REGEN_BURSTS, 0).arms(0, both(-1.0, .95, 0), null).arms(1, both(-1.02, 1.0, 0), Ease.SMOOTH).arms(3, arms(-.6, -.2, 1.25, -.45, -.1, 1.35), Ease.SNAP).arms(8, both(-.45, -.1, 1.05), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1, CHEST.by(-.06, 0, .04), CHEST.by(-.06, -.04, .04), Ease.SMOOTH).hands(3, OPEN.by(.24, .08, -.04), OPEN.by(.24, .06, -.02), Ease.SNAP).hands(8, OPEN.by(.2, 0, 0), OPEN.by(.2, -.02, .02), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, work(pose, age, ageInTicks));
        if (pose == REGEN_COMPRESS) { float push = .22F * RegenMotion.pressed(age); main.xRot += push; off.xRot += push; }
        legs(model, pose, age, ageInTicks, main == model.rightArm);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double push = pose == REGEN_COMPRESS ? -.09 * RegenMotion.pressed(age) : work(pose, age, time) * (main ? .3 : -.3);
        (main ? h.main() : h.off()).by(0, push, 0).apply(stack, side);
    }

    /** It hurts: it shakes while it's shutting. Everywhere else it's only breath. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case REGEN_MEND -> age < RegenMotion.CLOSING ? .05F * Mth.sin(time * 3.4F) : 0;
            case REGEN_KNITTING -> .025F * Mth.sin(time * 2.4F);
            case REGEN_HARDEN, REGEN_PUSH_OUT -> age < 5 ? .04F * Mth.sin(time * 3.1F) : 0;
            case REGEN_KNIT_ARM, REGEN_BOTTLE -> age > 2 && age < 10 ? .03F * Mth.sin(time * 2.8F) : 0;
            case REGEN_AWAKEN -> age < RegenMotion.AWAKENED ? .05F * Beats.between(age, 0, RegenMotion.AWAKENED) * Mth.sin(time * 2.6F) : 0;
            case REGEN_LIMP -> .25F * Mth.sin(time * .45F);
            case REGEN_LEAP -> .06F * Mth.sin(time * .3F);
            case REGEN_COMPRESS -> 0;
            default -> .012F * Mth.sin(time * .2F);
        };
    }

    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time, boolean rightHanded) {
        ModelPart main = rightHanded ? model.rightLeg : model.leftLeg, off = rightHanded ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // Loose at the hip, and nothing's holding them.
            case REGEN_LIMP -> { main.xRot = -.35F + .4F * Mth.sin(time * .4F); off.xRot = .15F + .4F * Mth.sin(time * .4F + 2); main.zRot = .14F; off.zRot = -.14F; }
            case REGEN_LEAP -> { main.xRot = -.5F + .08F * Mth.sin(time * .3F); off.xRot = .35F + .08F * Mth.sin(time * .3F + 1); }
            case REGEN_GUARD_LEG -> main.xRot = Mth.lerp(Beats.move(age, 0, 2, Ease.SNAP) * (1 - Beats.move(age, 6, 12, Ease.SMOOTH)), main.xRot, -1.2F);
            case REGEN_KICK -> main.xRot = age < 1.2F ? Mth.lerp(Beats.move(age, 0, 1.2F, Ease.SMOOTH), main.xRot, -.7F) : Mth.lerp(Beats.move(age, 6, 11, Ease.SMOOTH), Mth.lerp(Beats.move(age, 1.2F, HIT, Ease.DRIVE), -.7F, -1.6F), 0);
            case REGEN_STAMP -> main.xRot = Mth.lerp(Beats.move(age, 0, RegenMotion.ARRIVED, Ease.DRIVE), -1.35F, main.xRot);
            default -> { return; }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
