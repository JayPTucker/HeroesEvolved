package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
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
 * Superspeed's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). The hands are blades: straight, close to the line they're going along,
 * and one of them's always behind, because that's where everything is. Whatever has a left and a right is written for the side they lie
 * over to, and turned round for the other. The timing is {@link SpeedMotion}'s, and the legs under the ones that go somewhere are here too.
 */
public final class SpeedPoses {
    private SpeedPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Never quite still: one a bit ahead of the other. */
    private static final Arms EASY = arms(-.12, 0, .12, .1, 0, .14);
    /** Swept back out of the way, flat to the wind. */
    private static final Arms BLADES = arms(.85, 0, .16, .95, 0, .2);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP;
    /** Straight out down the line they went; flat to the ground. */
    private static final FirstHand BLADE = AHEAD.by(-.05, -.02, -.12).turned(-6, 0), DOWN = AHEAD.by(0, -.2, .06).turned(26, 0);
    private static final float THERE = SpeedMotion.THERE, CAUGHT_UP = SpeedMotion.CAUGHT_UP, LOOSE = SpeedMotion.LOOSE;

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // ---- The lean
        // Pumping, quicker and quicker: the swing itself is put on in stride().
        score(SPEED_WIND, 0).arms(0, both(-.4, .1, .1), null).hands(0, LOW.by(-.06, .06, 0), LOW.by(-.06, .06, 0), null);
        // The one that's ahead and the one that's behind, and then the other way round.
        score(SPEED_OFF, 0).arms(0, arms(-2.0, .3, 0, 1.15, 0, .15), null).arms(3, arms(1.1, 0, .15, -1.7, .3, 0), Ease.SMOOTH).arms(6, arms(-1.3, .3, 0, .9, 0, .15), Ease.SMOOTH).arms(LOOSE, arms(.3, 0, .12, .1, 0, .12), Ease.SMOOTH)
                .hands(0, BLADE, GONE, null).hands(3, GONE, BLADE.by(.02, -.08, .04), Ease.SMOOTH).hands(6, AHEAD.by(.06, -.12, 0), GONE, Ease.SMOOTH).hands(LOOSE, LOW, LOW, Ease.SMOOTH);
        score(SPEED_KICK_OFF, 0).arms(0, arms(-.9, .2, .2, -.7, .2, .3), null).arms(THERE, arms(-2.7, .06, .06, .95, 0, .3), Ease.SNAP).arms(5, arms(-2.4, .06, .1, .8, 0, .35), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(THERE, RAISED.by(-.1, .06, -.08), GONE, Ease.SNAP).hands(5, RAISED.by(-.06, 0, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // Nothing sticking out for anybody to get hold of.
        score(SPEED_GONE, 0).arms(0, arms(.7, .1, .05, -.8, .7, 0), null).arms(CAUGHT_UP, arms(-.7, -.1, .5, .3, 0, .5), Ease.SNAP).arms(LOOSE, EASY, Ease.SMOOTH)
                .hands(0, GONE, CHEST.by(.02, -.04, 0), null).hands(CAUGHT_UP, OPEN.by(.16, -.04, 0), LOW, Ease.SNAP).hands(LOOSE, LOW, LOW, Ease.SMOOTH);
        score(SPEED_HUSH, 0).arms(0, both(-.3, .1, .1), null).arms(3, arms(-1.1, .15, .16, -.75, .1, .22), Ease.SMOOTH).arms(8, arms(-1.0, .15, .2, -.7, .1, .24), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, OPEN.by(-.02, -.06, .04).turned(-14, 0), OPEN.by(.02, -.12, .06).turned(-14, 0), Ease.SMOOTH).hands(8, OPEN.by(0, -.07, .04).turned(-14, 0), OPEN.by(.04, -.13, .06).turned(-14, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Both together, out in front: it's the point that does it.
        SCORES.put(SPEED_WEDGE, new Score(.6).arms(0, both(-1.1, .3, .1), null).arms(2, arms(-1.66, .3, 0, -1.6, .34, 0), Ease.SNAP).hands(0, CHEST, CHEST, null).hands(2, AHEAD.by(-.12, .04, -.1).turned(-4, 14), AHEAD.by(-.12, .01, -.08).turned(-4, 14), Ease.SNAP));
        // Round and round, for something to hold on to.
        score(SPEED_CANT_STOP, 0).arms(0, both(-.4, 0, .5), null).arms(3, arms(-1.9, -.4, .9, -1.5, -.4, 1.1), Ease.SNAP).arms(9, arms(-1.4, -.4, 1.1, -2.0, -.4, .9), Ease.SMOOTH).arms(14, BLADES, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, RAISED.by(.12, .04, 0), OPEN.by(.24, .04, 0), Ease.SNAP).hands(9, OPEN.by(.24, .04, 0), RAISED.by(.12, .04, 0), Ease.SMOOTH).hands(11.5F, GONE.by(.15, -.25, 0), GONE.by(.15, -.25, 0), Ease.DRIVE);

        // ---- The stride
        // Tucked in behind the shoulder that's doing it.
        score(SPEED_THROUGH, 0).arms(0, arms(-1.0, 1.0, 0, 1.1, 0, .22), null).arms(THERE, arms(-.95, .95, 0, 1.15, 0, .25), Ease.SNAP).arms(CAUGHT_UP, arms(-.6, -.1, .7, .3, 0, .6), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.1, .06, -.06), GONE, null).hands(THERE, CHEST.by(-.1, .05, -.06), GONE, Ease.SNAP).hands(CAUGHT_UP, OPEN.by(.2, -.02, 0), LOW, Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SPEED_LINE, 0).arms(0, arms(1.1, 0, .22, -1.0, 1.0, 0), null).arms(THERE, arms(1.15, 0, .25, -.95, .95, 0), Ease.SNAP).arms(CAUGHT_UP, arms(.3, 0, .6, -.6, -.1, .7), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, GONE, CHEST.by(-.1, .06, -.06), null).hands(THERE, GONE, CHEST.by(-.1, .05, -.06), Ease.SNAP).hands(CAUGHT_UP, LOW, OPEN.by(.2, -.02, 0), Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        // Straight down their own sides, and then a hand flat on the floor.
        score(SPEED_DIVE, 0).arms(0, both(.35, 0, .16), null).arms(2, arms(-.35, .05, .1, .75, 0, .8), Ease.DRIVE).arms(6, arms(-.3, .05, .1, .65, 0, .75), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(2, DOWN.by(-.02, 0, 0), WIDE, Ease.DRIVE).hands(6, DOWN.by(-.02, .02, 0), WIDE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SPEED_SHOULDER, 0).arms(0, arms(-.85, 1.05, 0, .95, 0, .2), null).arms(3, arms(-.8, 1.0, 0, .9, 0, .2), Ease.SMOOTH).arms(LOOSE, BLADES, Ease.SMOOTH)
                .hands(0, CHEST.by(-.08, .08, -.06), GONE, null).hands(3, CHEST.by(-.08, .06, -.06), GONE, Ease.SMOOTH).hands(LOOSE, GONE, GONE, Ease.SMOOTH);
        // Out to the side as they go by, and in again with something in it.
        score(SPEED_SNATCH, 0).arms(0, arms(-.95, -.75, .5, .7, 0, .2), null).arms(THERE, arms(-.8, -.95, .6, .7, 0, .2), Ease.SNAP).arms(CAUGHT_UP, arms(-1.2, .85, 0, .2, 0, .2), Ease.SNAP).arms(8, arms(-1.15, .85, 0, .1, 0, .2), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .02, -.08), GONE, null).hands(THERE, WIDE.by(-.08, .12, -.04), GONE, Ease.SNAP).hands(CAUGHT_UP, CHEST.by(-.06, .06, -.02), GONE, Ease.SNAP).hands(8, CHEST.by(-.06, .04, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SPEED_RESCUE, 0).arms(0, arms(-1.3, .1, .3, -1.05, .1, .3), null).arms(3, arms(-1.25, .62, .1, -.95, .66, .1), Ease.SNAP).arms(8, arms(-1.2, .6, .1, -.92, .64, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, .02, -.06), OPEN.by(.06, -.04, -.04), null).hands(3, CHEST.by(-.02, .06, -.06), CHEST.by(-.02, -.02, -.04), Ease.SNAP).hands(8, CHEST.by(-.02, .05, -.05), CHEST.by(-.02, -.03, -.03), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SPEED_PASS_ON, 0).arms(0, arms(-.6, .2, .1, .3, 0, .15), null).arms(THERE, arms(1.05, 0, .1, -1.1, .3, 0), Ease.SNAP).arms(5, arms(1.0, 0, .12, -1.0, .3, 0), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, HIP, LOW, null).hands(THERE, GONE, AHEAD.by(0, -.1, 0), Ease.SNAP).hands(5, GONE, AHEAD.by(.02, -.12, .02), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);

        // ---- The swing: the first arm's the inside one
        for (ArmPose p : new ArmPose[]{SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT})
            score(p, 0).arms(0, arms(-.25, 0, .5, -.5, -.2, 1.4), null).arms(3, arms(-.2, 0, .42, -.4, -.2, 1.5), Ease.SMOOTH).arms(7, arms(.5, 0, .3, -.7, .1, .6), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                    .hands(0, DOWN.by(.16, .02, 0), WIDE.by(-.06, .16, 0), null).hands(3, DOWN.by(.18, 0, 0), WIDE.by(-.06, .16, 0), Ease.SMOOTH).hands(7, LOW, OPEN.by(.18, -.04, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SPEED_HAIRPIN, 0).arms(0, arms(-.5, 0, .4, -.6, -.3, 1.3), null).arms(1.5, arms(-.32, .05, .3, .2, 0, 1.75), Ease.SNAP).arms(6, arms(-.3, .05, .3, .25, 0, 1.6), Ease.SMOOTH).arms(10, arms(.7, 0, .2, -1.0, .3, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, DOWN.by(.06, 0, 0), WIDE, null).hands(1.5, DOWN.by(.08, -.02, 0), WIDE.by(-.04, .18, 0), Ease.SNAP).hands(6, DOWN.by(.1, -.02, 0), WIDE.by(-.04, .16, 0), Ease.SMOOTH).hands(10, GONE, HIP, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // A hand on it, or near enough, all the way round.
        score(SPEED_ROUND, 0).arms(0, arms(-1.35, -.3, .3, .5, 0, .7), null).arms(5, arms(-1.3, -.4, .35, .35, 0, .8), Ease.SMOOTH).arms(LOOSE, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.1, .04, -.04), GONE, null).hands(5, OPEN.by(.14, .02, -.02), GONE, Ease.SMOOTH).hands(LOOSE, LOW, LOW, Ease.SMOOTH);
        SCORES.put(SPEED_CIRCLING, new Score(0).arms(0, arms(-1.2, -.5, .5, .7, 0, .25), null).hands(0, OPEN.by(.16, .02, -.02), GONE, null));
        SCORES.put(SPEED_TIGHT, new Score(0).arms(0, arms(-1.35, -.3, .4, .85, 0, .3), null).hands(0, OPEN.by(.1, .04, -.04), GONE, null));
        score(SPEED_UP_TOP, 0).arms(0, both(-.5, .4, 0), null).arms(3, both(-3.05, .02, .02), Ease.SNAP).arms(12, both(-3.05, .02, .02), Ease.SMOOTH).arms(15, arms(-.3, 0, 1.45, -.4, 0, 1.35), Ease.SNAP).arms(24, both(-.2, 0, .5), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, RAISED.by(-.04, .3, 0), RAISED.by(-.04, .28, 0), Ease.SNAP).hands(12, RAISED.by(-.04, .28, 0), RAISED.by(-.04, .26, 0), Ease.SMOOTH).hands(15, WIDE.by(-.04, .14, 0), WIDE.by(-.04, .12, 0), Ease.SNAP).hands(24, LOW, LOW, Ease.SMOOTH);
        // From right out at the sides, along the floor, and up with an armful.
        score(SPEED_SWEEP_IN, 0).arms(0, both(-.6, -.5, .9), null).arms(6, both(-.85, .1, .5), Ease.SMOOTH).arms(12, arms(-1.35, .7, .05, -1.15, .75, .05), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.28, -.04, 0), OPEN.by(.28, -.04, 0), null).hands(6, DOWN.by(.12, -.02, -.02), DOWN.by(.12, -.04, -.02), Ease.SMOOTH).hands(12, CHEST.by(-.04, .08, -.04), CHEST.by(-.04, .02, -.02), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);

        // ---- The stop: the far hand's the one that's dragging, and the near one's where they're looking
        score(SPEED_STOP, 0).arms(0, arms(.5, 0, .5, -.6, 0, .5), null).arms(2, arms(.35, 0, .42, -.55, -.3, 1.25), Ease.SNAP).arms(8, arms(.32, 0, .42, -.5, -.3, 1.2), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, GONE, OPEN.by(.14, -.02, 0), null).hands(2, GONE, OPEN.by(.18, .02, -.06), Ease.SNAP).hands(8, GONE, OPEN.by(.2, 0, -.04), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        SCORES.put(SPEED_SKID_STOP, SCORES.get(SPEED_STOP));
        SCORES.put(SPEED_SKIDDING, new Score(0).arms(0, arms(.35, 0, .42, -.55, -.3, 1.25), null).arms(8, arms(.3, 0, .52, -.45, -.3, 1.45), Ease.SMOOTH).hands(0, GONE, OPEN.by(.18, .02, -.06), null).hands(8, GONE, OPEN.by(.24, .04, -.04), Ease.SMOOTH));
        // Everything out of both hands at once.
        score(SPEED_DROP, 0).arms(0, both(-1.6, .1, .2), null).arms(3, both(-.35, -.05, .55), Ease.DRIVE).arms(14, both(-.25, 0, .8), Ease.SMOOTH).arms(20, both(-.15, 0, .3), Ease.SMOOTH)
                .hands(0, AHEAD, AHEAD, null).hands(3, DOWN.by(.12, -.04, 0), DOWN.by(.12, -.05, 0), Ease.DRIVE).hands(14, DOWN.by(.2, .02, 0), DOWN.by(.2, 0, 0), Ease.SMOOTH).hands(20, LOW, LOW, Ease.SMOOTH);
        score(SPEED_EASE, 0).arms(0, both(-1.0, 0, .3), null).arms(4, both(-.62, -.1, .55), Ease.SMOOTH).arms(8, both(-.45, -.1, .5), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, DOWN.by(.12, .02, 0), DOWN.by(.13, .01, 0), Ease.SMOOTH).hands(8, DOWN.by(.13, -.02, 0), DOWN.by(.14, -.03, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SPEED_BEHIND, .6).arms(0, arms(-.7, .3, .3, -.3, 0, .4), null).arms(2, arms(-1.56, .06, .04, .7, 0, .35), Ease.DRIVE).arms(5, arms(-1.5, .06, .05, .6, 0, .35), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(.06, 0, .06), LOW, null).hands(2, AHEAD.by(-.02, .02, -.14).turned(-10, 0), GONE, Ease.DRIVE).hands(5, AHEAD.by(0, .01, -.12).turned(-10, 0), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SPEED_CLAP, .6).arms(0, both(-1.4, -1.15, .1), null).arms(2, both(-1.58, .4, 0), Ease.DRIVE).arms(5, both(-1.5, .3, .02), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, WIDE.by(-.02, .24, 0), WIDE.by(-.02, .24, 0), null).hands(2, AHEAD.by(-.2, .04, -.1), AHEAD.by(-.2, .02, -.08), Ease.DRIVE).hands(5, AHEAD.by(-.12, .02, -.06), AHEAD.by(-.12, 0, -.04), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SPEED_BLOWBACK, 0).arms(0, arms(-1.3, 1.15, 0, .3, 0, .2), null).arms(2, arms(-1.35, -.95, .15, .2, 0, .5), Ease.DRIVE).arms(5, arms(-1.25, -1.1, .2, .2, 0, .5), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.18, .1, -.04), GONE, null).hands(2, WIDE.by(-.1, .24, -.04), GONE, Ease.DRIVE).hands(5, WIDE.by(-.04, .22, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SPEED_ALL_OF_IT, 1).arms(0, arms(.7, 0, .3, -1.3, .1, .1), null).arms(THERE, arms(-1.57, .03, 0, .95, 0, .3), Ease.DRIVE).arms(7, arms(-1.5, .05, 0, 1.0, 0, .3), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, HIP, AHEAD, null).hands(THERE, BLADE.by(-.02, .02, -.08), GONE, Ease.DRIVE).hands(7, BLADE.by(-.01, 0, -.04), GONE, Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        score(SPEED_TOUCH, 1).arms(0, arms(-1.5, .04, 0, .1, 0, .2), null).arms(3, arms(-1.52, .1, 0, .1, 0, .2), Ease.SMOOTH).arms(8, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(-.02, .02, -.1), GONE, null).hands(3, AHEAD.by(-.06, .02, -.08), GONE, Ease.SMOOTH).hands(8, LOW, LOW, Ease.SMOOTH);
        // Round their own knees, and then wherever they end up.
        score(SPEED_TUMBLE, 0).arms(0, both(-1.2, .3, .1), null).arms(SpeedMotion.OVER - 1, both(-1.1, .2, .3), Ease.SMOOTH).arms(SpeedMotion.OVER + 1.5, arms(-.1, 0, 1.45, -.2, 0, 1.2), Ease.SNAP)
                .hands(0, CHEST, CHEST, null).hands(SpeedMotion.OVER - 1, OPEN.by(.1, 0, 0), OPEN.by(.1, 0, 0), Ease.SMOOTH).hands(SpeedMotion.OVER + 1.5, WIDE.by(-.06, .08, 0), WIDE.by(-.06, .04, 0), Ease.SNAP);

        // ---- Blur Boxing
        SCORES.put(SPEED_JABS, new Score(1).arms(0, arms(-1.5, .6, 0, -1.2, .4, 0), null).hands(0, CHEST.by(.04, .06, 0), CHEST.by(.06, .06, -.02), null));
        // An elbow in the ear on the way past; the first arm's the near one.
        for (ArmPose p : new ArmPose[]{SPEED_PASS_LEFT, SPEED_PASS_RIGHT})
            score(p, 0).arms(0, arms(.9, 0, .2, -1.35, .9, .1), null).arms(2, arms(1.0, 0, .25, -1.3, .3, .3), Ease.SNAP).arms(6, arms(-.4, 0, .4, .6, 0, .5), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                    .hands(0, GONE, CHEST.by(-.1, .1, -.04), null).hands(2, GONE, OPEN.by(-.04, .06, -.08), Ease.SNAP).hands(6, LOW, GONE, Ease.SMOOTH).hands(11, LOW, LOW, Ease.SMOOTH);
        score(SPEED_SKID_BLOW, .6).arms(0, arms(.8, 0, .3, -.4, 0, .6), null).arms(2, arms(-1.6, .1, .05, .35, 0, .5), Ease.DRIVE).arms(5, arms(-1.45, -.15, .1, .3, 0, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, HIP, LOW, null).hands(2, BLADE.by(0, .02, -.04), GONE, Ease.DRIVE).hands(5, AHEAD.by(.06, .02, -.04), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // Reaching back over their own shoulder for whatever's coming down.
        score(SPEED_UNDER, 0).arms(0, arms(-2.0, -.1, .3, .4, 0, .5), null).arms(7, arms(-2.5, -.1, .25, .45, 0, .55), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(.02, .02, 0), GONE, null).hands(7, RAISED.by(-.02, .1, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // There's no watch. They look at it anyway.
        SCORES.put(SPEED_TOO_SLOW, new Score(0).arms(0, arms(.1, 0, .2, -.9, .6, .1), null).arms(3, arms(-.65, .75, .05, -1.3, .72, .05), Ease.SMOOTH).hands(0, LOW, CHEST, null).hands(3, LOW.by(-.1, .06, 0), CHEST.by(-.02, .1, -.02), Ease.SMOOTH));

        // ---- What they had already
        // One hand up, one hand down, and never the same one for long.
        SCORES.put(SPEED_GUARD, new Score(0).arms(0, arms(-1.05, .35, .05, -1.45, .4, .05), null).hands(0, CHEST.by(.06, .02, 0), CHEST.by(.02, .1, -.04), null));
        score(SPEED_LUNGE, 1).arms(0, arms(-1.57, .03, 0, 1.05, 0, .22), null).arms(THERE, arms(-1.55, .03, 0, 1.1, 0, .25), Ease.SNAP).arms(CAUGHT_UP, arms(-1.4, .1, .05, .4, 0, .6), Ease.SNAP).arms(LOOSE, EASY, Ease.SMOOTH)
                .hands(0, BLADE, GONE, null).hands(THERE, BLADE.by(0, .02, -.04), GONE, Ease.SNAP).hands(CAUGHT_UP, AHEAD, GONE, Ease.SNAP).hands(LOOSE, LOW, LOW, Ease.SMOOTH);
        score(SPEED_SPLIT, 0).arms(0, arms(-.5, -.1, .9, -.7, -.1, .75), null).arms(6, both(-.35, 0, .7), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.22, .02, 0), OPEN.by(.2, .05, 0), null).hands(6, OPEN.by(.24, -.04, .02), OPEN.by(.24, -.05, .02), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SPEED_THROW, .8).arms(0, arms(-2.9, .1, .35, -1.35, .1, .1), null).arms(SpeedMotion.COCKED, arms(-3.0, .1, .35, -1.35, .1, .1), Ease.SNAP).arms(SpeedMotion.WHIPPED, arms(-1.45, .1, 0, .7, 0, .3), Ease.DRIVE).arms(SpeedMotion.WHIPPED + 2, arms(-.8, .5, 0, .8, 0, .3), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(.06, .16, .04), AHEAD.by(.02, -.06, 0), null).hands(SpeedMotion.WHIPPED, BLADE, GONE, Ease.DRIVE).hands(SpeedMotion.WHIPPED + 2, AHEAD.by(-.12, -.2, 0), GONE, Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        SCORES.put(SPEED_ESCORT, new Score(0).arms(0, arms(-1.1, -.35, .5, .7, 0, .15), null).hands(0, OPEN.by(.22, -.02, 0), GONE, null));
        SCORES.put(SPEED_STILL, new Score(0).arms(0, arms(-.15, 0, .14, -.75, .3, .1), null).arms(4, arms(-.08, 0, .16, -.9, .35, .1), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(4, LOW, OPEN.by(.02, -.12, .06), Ease.SMOOTH));
        SCORES.put(SPEED_FLURRY, new Score(1).arms(0, both(-1.5, .3, 0), null).hands(0, CHEST.by(.06, .1, -.06), CHEST.by(.06, .1, -.06), null));
        // Thrown back with both hands still in front; then one of them's on the floor.
        score(SPEED_SKID_BACK, 0).arms(0, both(-1.4, .1, .1), null).arms(3, arms(.85, 0, .55, -.62, -.05, .3), Ease.SNAP).arms(12, arms(.8, 0, .5, -.6, -.05, .3), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, AHEAD, AHEAD, null).hands(3, GONE, DOWN.by(.04, -.02, 0), Ease.SNAP).hands(12, GONE, DOWN.by(.04, 0, 0), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        for (ArmPose p : new ArmPose[]{SPEED_SKID_LEFT, SPEED_SKID_RIGHT})
            score(p, 0).arms(0, arms(-.7, 0, .7, -.6, 0, .5), null).arms(2.5, arms(-.45, -.1, 1.45, -.38, 0, .62), Ease.SNAP).arms(9, arms(-.4, -.1, 1.4, -.36, 0, .6), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                    .hands(0, OPEN.by(.16, 0, 0), OPEN.by(.1, -.04, 0), null).hands(2.5, WIDE.by(-.06, .16, 0), DOWN.by(.16, -.02, 0), Ease.SNAP).hands(9, WIDE.by(-.06, .14, 0), DOWN.by(.16, 0, 0), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);

        // On their fingertips, and gone, and there they are; and they look at their hands.
        float go = SpeedMotion.AWAKENED;
        score(SPEED_AWAKEN, 0).arms(0, both(-.2, 0, .15), null).arms(go - 4, both(-.7, .05, .12), Ease.SMOOTH).arms(go, both(-.7, .05, .12), Ease.SMOOTH).arms(go + 1.5, arms(-1.9, .3, 0, 1.2, 0, .2), Ease.SNAP).arms(go + 5, arms(-.6, -.2, .9, .2, 0, 1.0), Ease.SNAP)
                .arms(go + 12, arms(-1.05, .2, .1, -.95, .2, .1), Ease.SMOOTH).arms(go + 18, arms(-1.0, .2, .1, -.9, .2, .1), Ease.SMOOTH).arms(go + 24, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(go - 8, LOW, LOW, Ease.SMOOTH).hands(go - 5, GONE, GONE, Ease.DRIVE).hands(go, GONE, GONE, Ease.SMOOTH).hands(go + 1.5, BLADE, GONE, Ease.SNAP).hands(go + 5, OPEN.by(.24, 0, 0), WIDE, Ease.SNAP)
                .hands(go + 12, OPEN.by(-.04, .02, -.02).turned(-10, 0), OPEN.by(-.02, -.02, 0).turned(-10, 0), Ease.SMOOTH).hands(go + 18, OPEN.by(-.04, 0, 0).turned(-10, 0), OPEN.by(-.02, -.03, .02).turned(-10, 0), Ease.SMOOTH).hands(go + 24, LOW, LOW, Ease.SMOOTH);

        // ---- Walls: the limbs are wall()'s
        SCORES.put(SPEED_WALL_RUN, new Score(0).arms(0, EASY, null).hands(0, GONE, GONE, null));
        SCORES.put(SPEED_WALL_VAULT, new Score(0).arms(0, EASY, null).hands(0, GONE, GONE, null).hands(SpeedMotion.PLANTED, DOWN.by(-.02, -.02, 0), GONE, Ease.SNAP).hands(SpeedMotion.THROUGH + 1, GONE, GONE, Ease.SMOOTH));
        SCORES.put(SPEED_WALL_FLIP, new Score(0).arms(0, EASY, null).hands(0, GONE, GONE, null));
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }
    /** Whether it's written the other way round: the hand that matters is the one on their left. */
    private static boolean leftward(ArmPose pose) { return pose == SPEED_SWERVE_LEFT || pose == SPEED_PASS_LEFT || pose == SPEED_SKID_LEFT; }
    private static boolean sided(ArmPose pose) { return leftward(pose) || pose == SPEED_SWERVE_RIGHT || pose == SPEED_PASS_RIGHT || pose == SPEED_SKID_RIGHT; }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean run = SpeedRunPose.under(model, pose, id, ageInTicks);
        if (sided(pose)) { main = leftward(pose) ? model.leftArm : model.rightArm; off = leftward(pose) ? model.rightArm : model.leftArm; inward = leftward(pose) ? 1 : -1; }
        ModelPart leg = main == model.rightArm ? model.rightLeg : model.leftLeg, other = main == model.rightArm ? model.leftLeg : model.rightLeg;
        if (pose == SPEED_WALL_RUN || pose == SPEED_WALL_VAULT || pose == SPEED_WALL_FLIP) { wall(pose, main, off, leg, other, inward, age); clothes(model); return; }
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, work(pose, age, ageInTicks));
        stride(pose, age, aimX, aimY, main, off, inward);
        if (!run) legs(pose, age, ageInTicks, leg, other, inward);
        // The whole of them's turned side on; their eyes aren't.
        float[] whole = side(pose) ? SpeedMotion.whole(pose, age, -inward) : null;
        if (whole != null) { model.head.yRot = Mth.clamp(model.head.yRot + whole[0] * .8F * Mth.DEG_TO_RAD * -1, -1.3F, 1.3F); model.hat.copyFrom(model.head); }
        clothes(model);
    }
    private static void clothes(PlayerModel<?> m) { m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg); m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm); }
    private static boolean side(ArmPose pose) { return pose == SPEED_STOP || pose == SPEED_SKIDDING || pose == SPEED_SKID_STOP || pose == SPEED_SKID_BLOW || pose == SPEED_SKID_BACK; }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = sided(pose) ? (arm == HumanoidArm.LEFT) == leftward(pose) : player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double push = work(pose, age, time) * (main ? .3 : -.3), out = 0;
        float swing = 0;
        switch (pose) {
            case SPEED_WIND -> push += .1 * (main ? 1 : -1) * SpeedMotion.windStride(age);
            case SPEED_GUARD -> push += Beats.wave(age, SpeedMotion.BOUNCE, .014) + (main ? 1 : -1) * Beats.wave(age, SpeedMotion.BOUNCE * 2, .02);
            case SPEED_JABS -> { if (!main) swing = SpeedMotion.jab(age); }
            case SPEED_FLURRY -> swing = .5F + .5F * Mth.sin(age * 3.1F + (main ? 0 : Mth.PI));
            case SPEED_SPLIT -> out = age < 9 ? Mth.sin(time * 6.5F) * .05F * (1 - age / 9) : 0;
            default -> { }
        }
        FirstHand hand = main ? h.main() : h.off();
        if (swing > 0) hand = hand.to(BLADE.by(-.04, .04, 0), swing);
        hand.by(out, push, 0).apply(stack, side);
    }

    /** Whatever goes through the hands as well: the wind, and what it costs to hold still. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case SPEED_SKIDDING -> .05F * Mth.sin(time * 3.7F);
            case SPEED_STOP, SPEED_SKID_STOP -> .05F * Mth.sin(time * 3.7F) * (1 - Beats.between(age, 5, 10));
            case SPEED_WEDGE, SPEED_CIRCLING, SPEED_TIGHT -> .035F * Mth.sin(time * 3.1F);
            case SPEED_CANT_STOP -> .22F * Mth.sin(time * 1.3F);
            case SPEED_DROP -> .05F * Mth.sin(time * .5F);
            case SPEED_STILL -> 0;
            default -> .014F * Mth.sin(time * .3F);
        };
    }
    /** The ones that go on doing it for as long as it lasts. */
    private static void stride(ArmPose pose, float age, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        switch (pose) {
            case SPEED_WIND -> { float k = SpeedMotion.windStride(age), far = 1.0F + .3F * Beats.between(age, 0, 16); main.xRot = -.25F - far * k; off.xRot = -.25F + far * k; }
            case SPEED_JABS -> { float k = SpeedMotion.jab(age); off.xRot = Mth.lerp(k, off.xRot, aimX + .04F); off.yRot = Mth.lerp(k, off.yRot, aimY - in * .06F); }
            case SPEED_FLURRY -> {
                float on = Beats.move(age, 0, 1, Ease.SMOOTH), a = (.5F + .5F * Mth.sin(age * 3.1F)) * on, b = (.5F + .5F * Mth.sin(age * 3.1F + Mth.PI)) * on;
                main.setRotation(Mth.lerp(a, -1.25F, aimX), Mth.lerp(a, in * .55F, aimY + in * .08F), 0);
                off.setRotation(Mth.lerp(b, -1.25F, aimX), Mth.lerp(b, -in * .55F, aimY - in * .08F), 0);
            }
            case SPEED_GUARD -> { float k = (float) Beats.wave(age, SpeedMotion.BOUNCE * 2, .12); main.xRot += k; off.xRot -= k; }
            default -> { }
        }
    }

    /** The legs of whatever goes somewhere all at once, or isn't on its feet. */
    private static void legs(ArmPose pose, float age, float time, ModelPart main, ModelPart off, float in) {
        switch (pose) {
            case SPEED_WIND -> { float k = SpeedMotion.windStride(age); set(main, -.35F + .95F * k, 0, 0); set(off, -.35F - .95F * k, 0, 0); }
            // The first of them's the longest they'll ever take.
            case SPEED_OFF -> { float a = Beats.move(age, 0, 3, Ease.SMOOTH), b = Beats.move(age, 3, 6, Ease.SMOOTH), c = Beats.move(age, 6, 10, Ease.SMOOTH);
                float k = Mth.lerp(c, Mth.lerp(b, Mth.lerp(a, 1.15F, -1.0F), .7F), 0); set(main, k - .1F, 0, 0); set(off, -k - .1F, 0, 0); }
            case SPEED_KICK_OFF -> { float on = Beats.move(age, -1, 1, Ease.SNAP) * (1 - Beats.move(age, 6, 12, Ease.SMOOTH)); set(main, -1.3F * on, 0, 0); set(off, .75F * on, 0, 0); }
            case SPEED_DIVE -> { float fell = 1 - Beats.move(age, 0, 2, Ease.DRIVE); if (fell > 0) { set(main, main.xRot * (1 - fell) + .12F * fell, 0, 0); set(off, off.xRot * (1 - fell) - .1F * fell, 0, 0); } }
            case SPEED_UP_TOP -> { float open = Beats.move(age, 12, 15, Ease.SNAP) * (1 - Beats.move(age, 18, 24, Ease.SMOOTH)); set(main, -.7F * open, 0, 0); set(off, .4F * open, 0, 0); }
            case SPEED_DROP -> { float on = Beats.move(age, 0, 3, Ease.SNAP) * (1 - Beats.move(age, 14, 20, Ease.SMOOTH)); set(main, -.85F * on + .06F * Mth.sin(time * .5F), 0, -in * .1F * on); set(off, .3F * on - .06F * Mth.sin(time * .5F), 0, in * .1F * on); }
            // One leg out straight, the other folded under.
            case SPEED_STOP, SPEED_SKID_STOP, SPEED_SKID_BLOW -> down(main, off, in, Beats.move(age, 0, 1.8F, Ease.SNAP) * (1 - Beats.move(age, pose == SPEED_SKID_BLOW ? 6 : 9, pose == SPEED_SKID_BLOW ? 12 : 15, Ease.SMOOTH)), .62F, 1.0F);
            case SPEED_SKIDDING -> down(main, off, in, 1, .72F, 1.15F);
            case SPEED_HAIRPIN -> { float on = Beats.move(age, -1, 1, Ease.SNAP) * (1 - Beats.move(age, 6, 12, Ease.SMOOTH)); set(off, -.2F * on, 0, in * .85F * on); set(main, -1.1F * on, 0, -in * .08F * on); }
            case SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT -> { float on = Beats.move(age, -1, .6F, Ease.SNAP) * (1 - Beats.move(age, 5, 12, Ease.SMOOTH)); set(off, .25F * on, 0, in * .5F * on); set(main, -.75F * on, 0, -in * .05F * on); }
            case SPEED_SKID_LEFT, SPEED_SKID_RIGHT -> { float on = Beats.move(age, 0, 1.5F, Ease.SNAP) * (1 - Beats.move(age, 9, 15, Ease.SMOOTH)); set(main, -.1F * on, 0, -in * .65F * on); set(off, -.95F * on, 0, in * .16F * on); }
            case SPEED_SKID_BACK -> { float on = Beats.move(age, .5F, 3, Ease.SNAP) * (1 - Beats.move(age, 12, 18, Ease.SMOOTH)); set(off, -1.35F * on, 0, in * .1F * on); set(main, .85F * on, 0, -in * .12F * on); }
            case SPEED_UNDER -> { float on = Beats.move(age, -1, 1.5F, Ease.SNAP) * (1 - Beats.move(age, 7, 12, Ease.SMOOTH)); set(off, -1.0F * on, 0, in * .1F * on); set(main, -.2F * on, 0, -in * .3F * on); }
            case SPEED_TUMBLE -> { float tuck = 1 - Beats.move(age, SpeedMotion.OVER - 2, SpeedMotion.OVER + 1, Ease.SMOOTH); set(main, -1.5F * tuck - .1F, 0, -in * .14F * (1 - tuck)); set(off, -1.3F * tuck - .5F * (1 - tuck), 0, in * .2F * (1 - tuck)); }
            default -> { }
        }
    }
    private static void down(ModelPart main, ModelPart off, float in, float on, float wide, float folded) { set(off, -.12F * on, 0, in * wide * on); set(main, -folded * on, 0, -in * .14F * on); }

    /**
     * A wall run's limbs (speed/WallRun; the lean out from the wall is FightingStylePoseRenderer's). Up the wall: legs and fists pumping a
     * blur against each other, each foot driven high to strike the face and pushed long down it. Over the top: the main hand slapped down
     * on the lip, the other flung back, the legs tucked and swung through. Off the wall: the arms thrown up by the kick, then hugging the
     * shins round the flip, then out to land.
     */
    private static void wall(ArmPose pose, ModelPart main, ModelPart off, ModelPart mainLeg, ModelPart offLeg, float in, float age) {
        switch (pose) {
            case SPEED_WALL_RUN -> {
                float s = SpeedMotion.wallStride(age);
                set(mainLeg, -.4F - .85F * s, 0, -in * .05F);
                set(offLeg, -.4F + .85F * s, 0, in * .05F);
                set(main, -.35F + .95F * s, 0, -in * .14F);
                set(off, -.35F - .95F * s, 0, in * .14F);
            }
            case SPEED_WALL_VAULT -> {
                float plant = Beats.move(age, -.8F, SpeedMotion.PLANTED, Ease.SNAP);
                float lift = Beats.move(age, SpeedMotion.PLANTED + .5F, SpeedMotion.LANDED, Ease.SMOOTH);
                float tuck = Beats.move(age, -.8F, SpeedMotion.PLANTED + 1, Ease.SNAP) * (1 - Beats.move(age, SpeedMotion.THROUGH, SpeedMotion.LANDED, Ease.SMOOTH));
                set(main, Mth.lerp(lift, Mth.lerp(plant, -.35F, -1.25F), -.3F), 0, -in * (.12F - .08F * plant));
                set(off, Mth.lerp(lift, Mth.lerp(plant, -.35F, .75F), 0), 0, in * (.14F + .3F * plant * (1 - lift)));
                set(mainLeg, -1.5F * tuck, 0, -in * .06F * tuck);
                set(offLeg, -1.2F * tuck + .15F * (1 - tuck) * plant, 0, in * .06F * tuck);
            }
            case SPEED_WALL_FLIP -> {
                float kick = 1 - Beats.move(age, 0, SpeedMotion.TUCKED, Ease.SNAP);
                float tuck = Beats.move(age, .5F, SpeedMotion.TUCKED, Ease.SNAP) * (1 - Beats.move(age, SpeedMotion.FLIPPED - 1, SpeedMotion.FLIPPED + 3, Ease.SMOOTH));
                float arm = Mth.lerp(kick, -1.05F * tuck, -2.7F);
                set(main, arm, 0, -in * (.2F + .15F * kick));
                set(off, arm, 0, in * (.2F + .15F * kick));
                set(mainLeg, .35F * kick - 1.75F * tuck, 0, -in * .08F);
                set(offLeg, .25F * kick - 1.6F * tuck, 0, in * .08F);
            }
            default -> { }
        }
    }
    private static void set(ModelPart part, float x, float y, float z) { part.setRotation(x, y, z); }
}
