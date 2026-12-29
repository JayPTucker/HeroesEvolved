package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.assembly.AssemblyMotion;
import com.jayptucker.heroesevolved.assembly.AssemblyUltimates;
import com.jayptucker.heroesevolved.assembly.ToolboxStyle;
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
import static com.jayptucker.heroesevolved.assembly.AssemblyMotion.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;
import static com.jayptucker.heroesevolved.motion.Beats.Ease.*;

/**
 * Matter Assembly's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). There's always something in their hands, or there's just been: both of
 * them under it, a thumb up beside it, a palm flat against the back of it. And when it's done they go on their hips. The timing is
 * {@link AssemblyMotion}'s, and so's whatever goes round, pats, or pulls.
 */
public final class AssemblyPoses {
    private AssemblyPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static final Arms EASY = arms(-.06, 0, .1, .04, 0, .12);
    /** On their hips, elbows out. And one of them at their chin, with the other holding it up. */
    private static final Arms HIPS = arms(.2, 0, .44, .26, 0, .48), CHIN = arms(-1.98, .62, -.06, -1.02, .86, 0);
    /** A thumb, at arm's length; the other's on a hip. */
    private static final Arms THUMB = arms(-1.57, -.02, 0, .24, 0, .5);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP, UP_TOP = FirstHand.UP;
    /** A thumb beside whatever it is; both hands under something; flat on it, and down; round a handle. */
    private static final FirstHand THUMBS = AHEAD.by(-.05, .08, -.1).turned(6, 0), UNDER = OPEN.by(-.02, -.08, -.02).turned(14, 6), FLAT = AHEAD.by(.03, -.16, -.02).turned(24, 0), HANDLE = AHEAD.by(-.02, -.06, .02);

    /** Both scores at once: where the arms are, and where your own hands are, by the same tick. */
    private static final class Act {
        final Score s;
        Act(ArmPose pose, double look) { s = new Score(look); SCORES.put(pose, s); }
        Act at(double age, Arms arms, FirstHand main, FirstHand off, Ease ease) { s.arms(age, arms, ease); s.hands(age, main, off, ease); return this; }
        Act at(double age, Arms arms, FirstHand main, FirstHand off) { return at(age, arms, main, off, SMOOTH); }
        /** Down, and nothing in them. */
        void done(double age) { at(age, EASY, LOW, LOW); }
        void hips(double age) { at(age, HIPS, LOW, LOW); }
    }
    private static Act act(ArmPose pose, double look) { return new Act(pose, look); }

    static {
        // ---- The measure
        act(MATTER_MEASURE, 1).at(0, arms(-.8, .1, .05, .1, 0, .2), OPEN.by(0, -.12, 0), LOW).at(SQUINTS, THUMB, THUMBS, LOW);
        act(MATTER_POINTS, 1).at(0, THUMB, THUMBS, LOW).at(SQUINTS, arms(-1.6, .04, 0, .3, 0, .36), AHEAD.by(-.08, .06, -.14).turned(-6, 2), LOW);
        // From here, to there.
        act(MATTER_LINE, .9).at(0, arms(-.5, .1, .1, -.5, .1, .1), LOW, LOW).at(4, arms(-1.62, 0, .02, -.34, -.06, .3), AHEAD.by(-.05, .05, -.12).turned(-6, 2), OPEN.by(.06, -.16, .02).turned(26, 0));
        // It's behind them, wherever it was. They've both palms up about it.
        act(MATTER_SEEN, .2).at(0, arms(-1.1, .1, .3, -.6, .1, .3), OPEN, LOW).at(2, arms(-1.5, -.34, .36, -1.1, -.2, .5), OPEN.by(.07, .06, -.04).turned(-4, -8), OPEN.by(.12, -.06, .02).turned(-4, -8), SNAP).at(7, arms(-1.4, -.34, .4, -1.0, -.2, .5), OPEN.by(.08, .03, -.02).turned(-4, -8), OPEN.by(.13, -.09, .02).turned(-4, -8)).done(14);
        // Two fingers from under the eye, and out to where it's to look.
        act(MATTER_LOOK_THERE, 1).at(0, arms(-2.15, .42, -.22, .1, 0, .14), RAISED.by(-.12, .04, .02), LOW).at(1, arms(-2.15, .42, -.22, .1, 0, .14), RAISED.by(-.12, .04, .02), LOW).at(3, arms(-1.6, -.06, .04, .3, 0, .26), AHEAD.by(-.04, .06, -.14).turned(-6, 2), LOW, SNAP).at(7, arms(-1.55, -.06, .04, .24, 0, .26), AHEAD.by(-.03, .04, -.12).turned(-6, 2), LOW).done(14);
        act(MATTER_TURN, .6).at(0, arms(-1.45, .5, 0, -1.3, -.34, .3), CHEST.by(.02, .1, -.12), OPEN.by(.12, .04, -.06)).at(5, arms(-1.4, -.4, .3, -1.35, .55, 0), OPEN.by(.14, .04, -.06), CHEST.by(0, .1, -.12), DRIVE).done(12);

        // ---- The fit
        act(MATTER_PLATE, .3).at(0, both(-.95, .16, .06), UNDER.by(0, -.1, -.04), UNDER.by(0, -.1, -.04)).at(1, both(-1.0, .16, .06), UNDER.by(0, -.09, -.05), UNDER.by(0, -.09, -.05)).at(UP, both(-2.32, .1, -.06), RAISED.by(-.06, .06, -.04), RAISED.by(-.06, .06, -.04), DRIVE).at(7, both(-2.28, .1, -.06), RAISED.by(-.05, .05, -.03), RAISED.by(-.05, .05, -.03)).hips(14);
        // Smoothed out away from them.
        act(MATTER_LAY, .3).at(0, arms(-.9, .3, 0, -.85, .3, 0), CHEST, CHEST).at(4, arms(-1.5, -.1, .14, -1.42, -.12, .16), FLAT.by(.03, .02, -.1), FLAT.by(.04, 0, -.08), DRIVE).at(7, arms(-1.4, -.3, .24, -1.32, -.32, .26), FLAT.by(.12, .01, -.08), FLAT.by(.13, -.01, -.06)).done(14);
        // Finger and thumb, and then all of the fingers off it at once.
        act(MATTER_PUT, .5).at(0, arms(-1.2, .1, .02, .2, 0, .3), AHEAD.by(.04, -.08, .06), LOW).at(3, arms(-1.3, .12, 0, .34, 0, .34), FLAT.by(-.06, .02, -.08), LOW).at(5, arms(-1.3, .12, 0, .34, 0, .34), FLAT.by(-.06, .02, -.08), LOW).at(8, arms(-1.62, -.12, .16, .24, 0, .36), OPEN.by(.04, .08, 0).turned(-6, -6), LOW, SNAP).hips(14);
        act(MATTER_SET, 0).at(0, arms(-.7, .2, .04, -.2, .1, .3), OPEN.by(-.04, -.16, 0).turned(26, 0), LOW).at(3, arms(-.88, .16, .04, .28, 0, .5), FLAT.by(-.04, -.08, .02).turned(8, 0), LOW, DRIVE).at(9, arms(-.86, .16, .04, .24, 0, .5), FLAT.by(-.04, -.08, .02).turned(8, 0), LOW).done(14);
        // In to them, and round, and a push off the hip.
        act(MATTER_LOCK, .3).at(0, arms(-1.45, -.1, .1, -1.4, -.1, .1), AHEAD, AHEAD).at(IN, arms(-1.05, .66, 0, -.95, .7, 0), CHEST.by(-.06, .04, 0), CHEST.by(-.06, -.02, 0)).at(HOME, arms(-1.3, .1, .06, -.1, 0, .72), AHEAD.by(.02, -.06, -.12), WIDE.by(-.1, .06, 0), SNAP).at(9, arms(-1.24, .1, .06, -.1, 0, .66), AHEAD.by(.02, -.08, -.1), WIDE.by(-.08, .04, 0)).at(14, HIPS, LOW, LOW).at(21, HIPS, LOW, LOW).done(28);
        // It's up there. They take their hands away from it as if it might notice.
        act(MATTER_HANG, .6).at(0, arms(-1.95, .16, 0, -.5, 0, .3), AHEAD.by(-.04, .16, -.1).turned(12, 0), LOW).at(2, arms(-1.95, .16, 0, -.5, 0, .3), AHEAD.by(-.04, .16, -.1).turned(12, 0), LOW).at(4, arms(-2.0, 0, .06, -.6, 0, .4), RAISED.by(-.06, .04, -.06), LOW).at(9, arms(-1.7, -.4, .4, -1.1, -.2, .5), RAISED.by(.06, -.04, 0), OPEN.by(.14, -.08, .02)).done(14);
        act(MATTER_UNDERFOOT, 0).at(0, arms(-1.3, .1, .4, -1.2, .1, .45), OPEN.by(.08, .04, 0), OPEN.by(.08, .04, 0)).at(2.5, arms(-.16, 0, .7, -.12, 0, .78), FLAT.by(.12, -.06, 0), FLAT.by(.13, -.07, 0), SNAP).at(5.5, arms(-.5, 0, .95, -.42, 0, 1.05), OPEN.by(.24, -.06, 0).turned(8, -14), OPEN.by(.24, -.08, 0).turned(8, -14)).done(14);
        act(MATTER_STEP, .3).at(0, arms(-1.25, .1, .02, .5, 0, .3), FLAT.by(-.02, .04, -.1), GONE).at(1, arms(-1.3, .1, .02, .5, 0, .3), FLAT.by(-.02, .04, -.12), GONE).at(4, arms(.5, 0, .36, -1.0, .2, .1), LOW, HIP, SNAP).done(14);
        // Forearms flat on the back of it.
        act(MATTER_SLAM, .3).at(0, arms(-1.0, -.5, .4, -.9, .2, .1), OPEN.by(.12, .02, 0), CHEST).at(2, arms(-1.5, .52, 0, -1.3, .42, 0), CHEST.by(-.02, .12, -.16).turned(-4, 14), CHEST.by(.02, .04, -.12).turned(-4, 10), DRIVE).at(8, arms(-1.42, .5, 0, -1.22, .42, 0), CHEST.by(-.02, .1, -.13).turned(-4, 14), CHEST.by(.02, .02, -.1).turned(-4, 10)).done(14);
        // Skimmed, like a stone.
        act(MATTER_UNDER, .2).at(0, arms(-.1, -.2, .9, -.2, 0, .5), WIDE.by(-.08, .08, 0), LOW).at(2.5, arms(-.92, .3, .04, .3, 0, .62), FLAT.by(-.08, -.02, -.08), GONE, SNAP).at(5, arms(-.86, .5, 0, .28, 0, .62), FLAT.by(-.14, -.03, -.06), GONE).done(14);
        // On the shoulder that isn't doing it, and a finger up at it.
        act(MATTER_SHOULDER, 0).at(0, arms(-1.3, .4, 0, .06, 0, .14), CHEST.by(0, .08, 0), LOW).at(3, arms(-2.02, .9, 0, -.16, 0, .2), CHEST.by(-.16, .2, -.02).turned(6, 22), LOW).at(6, arms(-2.0, .86, 0, -.16, 0, .2), CHEST.by(-.16, .18, -.02).turned(6, 22), LOW).at(8, arms(-1.75, .3, .02, -.1, 0, .2), RAISED.by(-.1, -.02, -.04), LOW, SNAP).at(10, arms(-1.72, .3, .02, -.1, 0, .2), RAISED.by(-.1, -.03, -.04), LOW).done(14);

        // ---- The throw
        act(MATTER_DISC, .5).at(0, arms(-1.12, 1.0, 0, .3, 0, .4), CHEST.by(-.22, .1, -.06).turned(0, 26), LOW).at(2, arms(-1.45, -.1, .12, .5, 0, .5), OPEN.by(-.02, .08, -.1), GONE, DRIVE).at(5, arms(-1.25, -.85, .4, .4, 0, .6), OPEN.by(.24, .06, -.02).turned(0, -20), GONE).done(14);
        act(MATTER_LONG, 1).at(0, arms(-2.75, .1, .3, -1.5, .1, .02), RAISED.by(.05, .1, .04), AHEAD.by(-.02, -.02, -.06)).at(1.8, arms(-1.5, .05, 0, .5, 0, .3), AHEAD.by(-.04, .04, -.16).turned(-6, 2), GONE, DRIVE).at(5, arms(-.75, .4, 0, .8, 0, .34), CHEST.by(-.06, -.1, -.04), GONE).at(8, arms(-.6, .36, .02, .6, 0, .3), CHEST.by(-.02, -.16, 0), GONE).done(16);
        act(MATTER_THREE, 0).at(0, arms(-1.1, .2, .1, -.5, 0, .9), AHEAD.by(.02, .04, 0), OPEN.by(.24, -.06, 0)).at(6, arms(-1.1, .2, .1, -.45, 0, .95), AHEAD.by(.02, .04, 0), OPEN.by(.24, -.08, 0)).done(14);
        // Edge up, the other hand behind the wrist.
        act(MATTER_PARRY, .4).at(0, arms(-1.0, .7, 0, -.8, .4, 0), CHEST, CHEST).at(1.3, arms(-1.72, .22, 0, -1.28, .56, 0), AHEAD.by(-.06, .1, -.02).turned(20, 6), CHEST.by(-.06, .08, -.08), SNAP).at(6, arms(-1.62, .22, 0, -1.2, .54, 0), AHEAD.by(-.05, .07, 0).turned(20, 6), CHEST.by(-.06, .05, -.07)).done(12);
        act(MATTER_FAN, .4).at(0, arms(-.6, .8, 0, -.5, .5, 0), CHEST.by(-.16, -.02, -.02), CHEST.by(0, -.08, 0)).at(2, arms(-1.75, -.5, .2, .3, 0, .7), RAISED.by(.02, 0, -.08).turned(-20, -10), WIDE, SNAP).at(5, arms(-1.65, -.72, .26, .24, 0, .66), RAISED.by(.1, -.02, -.05).turned(-20, -14), WIDE).done(14);
        // Both hands have got it, and then neither has.
        act(MATTER_BIG_DISC, .4).at(0, arms(-1.0, 1.0, 0, -.95, -.15, .3), CHEST.by(-.2, .06, -.08).turned(0, 24), OPEN.by(.06, .02, -.04)).at(2.4, arms(-1.5, -.2, .1, -1.35, .4, 0), OPEN.by(.02, .06, -.1), AHEAD.by(-.06, 0, -.08), DRIVE).at(6, arms(-.9, -.7, .8, -.7, .2, .5), WIDE.by(-.1, .16, 0), OPEN.by(.1, -.1, 0)).at(8, arms(-.8, -.6, .85, -.6, .1, .55), WIDE.by(-.1, .12, 0), OPEN.by(.12, -.13, 0)).done(16);
        // By their ear, and the other hand out along it.
        act(MATTER_DRAWN, 1).at(0, arms(-1.4, .2, 0, -1.0, .2, .1), AHEAD, OPEN).at(5, arms(-2.72, .1, .32, -1.52, .08, .02), RAISED.by(.07, .12, .02), AHEAD.by(-.03, 0, -.08));
        act(MATTER_LET_GO, .3).at(0, arms(-1.45, .34, 0, -1.35, .36, 0), AHEAD.by(-.04, -.02, -.04), AHEAD.by(-.04, -.05, -.02)).at(2.5, arms(-1.85, -.5, .35, -1.7, -.55, .4), RAISED.by(.06, .02, -.02), RAISED.by(.08, 0, -.02), SNAP).at(6, arms(-1.7, -.5, .4, -1.55, -.55, .45), RAISED.by(.08, -.02, 0), RAISED.by(.1, -.04, 0)).hips(14);
        act(MATTER_BOWL, .2).at(0, arms(.55, 0, .12, -.9, .1, .3), HIP.by(.04, -.04, .06), OPEN.by(.06, -.08, 0)).at(3, arms(-1.35, .12, 0, .4, 0, .7), FLAT.by(-.06, .12, -.12), GONE, DRIVE).at(6, arms(-1.95, .16, 0, .3, 0, .6), AHEAD.by(-.02, .16, -.08).turned(16, 0), GONE).done(12);
        act(MATTER_TOES, 0).at(0, arms(-.3, 0, .3, -.3, 0, .3), LOW, LOW).at(2, arms(-.3, -.1, 1.15, -.4, -.1, 1.0), OPEN.by(.24, .02, 0).turned(0, -18), OPEN.by(.24, 0, 0).turned(0, -18), SNAP).at(4, arms(-.28, -.1, 1.05, -.36, -.1, .92), OPEN.by(.24, 0, 0).turned(0, -18), OPEN.by(.24, -.02, 0).turned(0, -18)).done(12);

        // ---- The wind: turn() puts it round
        act(MATTER_WIND, .3).at(0, arms(-1.2, .2, .05, -.9, .3, 0), AHEAD, CHEST).at(4, arms(-1.32, .2, .04, -1.02, .5, 0), HANDLE, CHEST.by(-.02, .02, -.04));
        act(MATTER_BALLISTA, .2).at(0, both(-.8, .16, .04), UNDER.by(0, -.12, 0), UNDER.by(0, -.12, 0)).at(5, both(-2.3, .14, -.05), RAISED.by(-.06, .05, -.04), RAISED.by(-.06, .05, -.04), DRIVE).at(8, arms(-1.32, .2, .04, -1.3, .1, .1), HANDLE, AHEAD.by(.04, -.02, 0)).at(16, arms(-1.32, .2, .04, -1.3, .1, .1), HANDLE, AHEAD.by(.04, -.02, 0)).hips(20);
        act(MATTER_BOUNCED, 0).at(0, both(.3, 0, .4), LOW, LOW).at(3, arms(-2.6, 0, -.2, -2.5, 0, -.24), RAISED.by(.02, .14, 0), RAISED.by(.02, .12, 0), SNAP).at(8, arms(-1.2, -.1, .8, -1.1, -.1, .9), OPEN.by(.2, .02, 0).turned(0, -14), OPEN.by(.2, 0, 0).turned(0, -14)).done(14);
        act(MATTER_BOUND, 0).at(0, arms(.8, 0, .15, -1.4, .2, .05), GONE, AHEAD.by(0, -.06, 0)).at(2, arms(-2.0, .1, .06, .9, 0, .3), RAISED.by(-.08, 0, -.06), GONE, SNAP).at(12, arms(-1.5, 0, .3, .5, 0, .6), OPEN.by(.06, .02, -.02), LOW).at(20, arms(-.4, 0, .5, -.3, 0, .5), LOW, LOW);
        act(MATTER_SHOVE, 1).at(0, both(-1.0, .3, .05), CHEST.by(.05, 0, 0), CHEST.by(.05, 0, 0)).at(2.5, both(-1.57, .05, .02), AHEAD.by(-.02, .03, -.14).turned(-4, 0), AHEAD.by(-.02, .03, -.14).turned(-4, 0), DRIVE).at(5, both(-1.55, .05, .02), AHEAD.by(-.02, .02, -.12).turned(-4, 0), AHEAD.by(-.02, .02, -.12).turned(-4, 0)).done(12);
        // One up it, the other down it.
        act(MATTER_RAISES, 0).at(0, arms(-1.9, .2, 0, -.9, .2, .04), RAISED.by(-.12, .08, -.06), AHEAD.by(0, -.12, 0)).at(4, arms(-.75, .2, .06, -2.35, .2, -.06), HIP.by(-.06, .06, 0), RAISED.by(-.12, .1, -.06), DRIVE).at(8, arms(-2.4, .2, -.06, -.7, .2, .06), RAISED.by(-.12, .1, -.06), HIP.by(-.06, .06, 0), DRIVE).at(12, both(-2.75, .04, -.1), RAISED.by(-.03, .16, -.02), RAISED.by(-.03, .16, -.02), DRIVE).at(14, both(-2.7, .02, -.12), RAISED.by(-.02, .14, 0), RAISED.by(-.02, .14, 0)).done(18);
        act(MATTER_UNFOLDS, .2).at(0, both(-1.0, .34, 0), CHEST, CHEST).at(3, both(-2.85, .06, -.1), RAISED.by(-.04, .18, 0), RAISED.by(-.04, .18, 0)).at(5.5, both(-1.25, .04, .06), AHEAD.by(0, -.08, -.16), AHEAD.by(0, -.08, -.16), DRIVE).at(9, both(-1.2, .02, .08), AHEAD.by(.01, -.1, -.14), AHEAD.by(.01, -.1, -.14)).at(14, arms(-1.45, .02, .04, .2, 0, .46), AHEAD.by(-.02, -.02, -.12), LOW).done(22);

        // ---- On wheels
        act(MATTER_RIDE, 0).at(0, both(-.8, 0, .4), OPEN.by(.06, -.1, 0), OPEN.by(.06, -.1, 0)).at(4, arms(-.35, 0, 1.12, -.3, 0, 1.0), WIDE.by(-.1, .1, 0), WIDE.by(-.1, .08, 0));
        act(MATTER_CART, 0).at(0, both(-1.3, .1, .2), AHEAD.by(.08, -.12, 0), AHEAD.by(.08, -.12, 0)).at(4, both(-1.02, .06, .1), AHEAD.by(.1, -.2, .04), AHEAD.by(.1, -.2, .04));
        act(MATTER_SKATES, 0).at(0, arms(.7, 0, .2, -1.0, .1, .1), GONE, HIP).at(3, arms(-.1, 0, .34, -.1, 0, .34), LOW, LOW);
        act(MATTER_ROLLS_IN, 0).at(0, both(-1.6, -.2, .7), OPEN.by(.18, .08, 0), OPEN.by(.18, .08, 0)).at(4, both(-1.0, -.1, .9), OPEN.by(.22, 0, 0), OPEN.by(.22, -.02, 0)).at(12, arms(-.7, 0, .55, .5, 0, .8), FLAT.by(.1, 0, 0), WIDE).at(30, arms(-.2, 0, .4, -.1, 0, .4), LOW, LOW);

        // ---- What's for other people
        act(MATTER_HANDS_OVER, .5).at(0, both(-.95, .4, 0), CHEST, CHEST).at(4, both(-1.42, .16, 0), UNDER.by(-.02, .06, -.14), UNDER.by(-.02, .06, -.14)).at(8, both(-1.38, .14, 0), UNDER.by(-.02, .05, -.12), UNDER.by(-.02, .05, -.12)).at(10, both(-1.25, -.2, .2), OPEN.by(.08, -.04, 0), OPEN.by(.08, -.04, 0), SNAP).done(14);
        // In half; in half again; in it goes.
        act(MATTER_POCKET, 0).at(0, both(-1.0, -.12, .1), OPEN.by(.02, -.06, -.02), OPEN.by(.02, -.06, -.02)).at(3, both(-1.02, .44, 0), CHEST.by(-.02, .06, -.08), CHEST.by(-.02, .06, -.08)).at(4.5, both(-1.02, .1, .06), OPEN.by(-.04, -.06, 0), OPEN.by(-.04, -.06, 0)).at(6, both(-1.0, .46, 0), CHEST.by(-.02, .04, -.06), CHEST.by(-.02, .04, -.06)).at(9, arms(-.12, .12, .1, -.4, .2, .1), LOW.by(-.1, .04, .06).turned(10, 10), LOW, SNAP).at(12, arms(-.12, .12, .1, -.2, .1, .1), LOW.by(-.1, .04, .06).turned(10, 10), LOW).done(16);
        act(MATTER_DRAWINGS, 0).at(0, both(-1.1, .42, 0), CHEST, CHEST).at(4, arms(-1.98, 0, .06, -.92, 0, .1), RAISED.by(-.02, .02, -.08), OPEN.by(.02, -.14, -.06), SNAP).at(9, arms(-1.98, 0, .06, -.92, 0, .1), RAISED.by(-.02, .02, -.08), OPEN.by(.02, -.14, -.06)).at(13, arms(-1.85, 0, .08, -1.05, 0, .08), RAISED.by(-.02, -.02, -.08), OPEN.by(.02, -.1, -.06)).at(17, arms(-1.85, 0, .08, -1.05, 0, .08), RAISED.by(-.02, -.02, -.08), OPEN.by(.02, -.1, -.06))
                .at(20, arms(-1.5, -.6, .3, -1.4, -.6, .3), OPEN.by(.18, .06, -.04).turned(0, -14), OPEN.by(.18, .04, -.04).turned(0, -14), SNAP).hips(26);
        // The edge of a hand for each wall, and the tips of all of them for the roof.
        act(MATTER_HUT, 0).at(0, arms(-1.6, -.2, .3, -.4, .1, .1), RAISED, LOW).at(WALL, arms(-.95, -.3, .34, -.3, .1, .1), OPEN.by(.12, -.08, -.04), LOW, SNAP).at(3, arms(-.95, -.3, .34, -1.5, -.2, .3), OPEN.by(.12, -.08, -.04), RAISED).at(OTHER, arms(-.9, -.3, .34, -.95, -.3, .34), OPEN.by(.12, -.1, -.02), OPEN.by(.12, -.08, -.04), SNAP).at(LID, both(-2.62, .22, -.3), RAISED.by(-.1, .16, -.04), RAISED.by(-.1, .16, -.04), SNAP).at(13, both(-2.6, .2, -.28), RAISED.by(-.1, .14, -.04), RAISED.by(-.1, .14, -.04)).done(20);
        act(MATTER_CRADLE, 0).at(0, both(-2.0, -.1, .2), RAISED, RAISED).at(4, both(-1.1, -.12, .24), UNDER.by(.04, -.04, -.12), UNDER.by(.04, -.04, -.12), DRIVE).at(8, both(-1.15, -.12, .24), UNDER.by(.04, -.02, -.12), UNDER.by(.04, -.02, -.12)).at(12, both(-2.5, -.08, .1), RAISED.by(-.02, .12, -.02), RAISED.by(-.02, .12, -.02), SNAP).done(18);
        act(MATTER_DOORWAY, .7).at(0, arms(-1.0, -.24, .1, .2, 0, .34), OPEN.by(.08, -.1, -.08), LOW).at(2.5, arms(-2.1, -.24, .06, .2, 0, .34), OPEN.by(.08, .16, -.08).turned(12, 0), LOW).at(5, arms(-2.05, .5, 0, .2, 0, .34), CHEST.by(-.1, .24, -.14).turned(10, 14), LOW).at(DRAWN_ROUND, arms(-1.0, .5, 0, .2, 0, .34), CHEST.by(-.1, -.02, -.12).turned(0, 14), LOW).at(PUSHED, arms(-1.57, .02, 0, .4, 0, .4), AHEAD.by(-.05, .02, -.14).turned(-4, 2), LOW, DRIVE).at(11, arms(-1.52, .02, 0, .36, 0, .4), AHEAD.by(-.04, .01, -.12).turned(-4, 2), LOW).done(14);
        // slap() does it.
        act(MATTER_PLATES_ON, .7).at(0, both(-1.0, .3, .05), CHEST.by(.05, 0, 0), CHEST.by(.05, 0, 0)).at(2, both(-1.1, .2, .05), CHEST.by(.07, .02, -.02), CHEST.by(.07, .02, -.02)).at(10, both(-1.1, .2, .05), CHEST.by(.07, .02, -.02), CHEST.by(.07, .02, -.02)).hips(16);
        // Up at one eye with the one hand, and the other's out at the end of it.
        act(MATTER_KALEIDO, .8).at(0, arms(-1.2, .3, 0, -1.2, .1, .02), CHEST.by(.04, .06, 0), AHEAD.by(0, -.06, 0)).at(3, arms(-1.98, .36, -.12, -1.62, .2, 0), RAISED.by(-.12, .02, .06), AHEAD.by(-.06, .1, -.1).turned(4, 4)).at(9, arms(-1.98, .36, -.12, -1.62, .2, 0), RAISED.by(-.12, .02, .06), AHEAD.by(-.06, .1, -.1).turned(4, 4)).done(14);

        // ---- The Big Machine: they stay well away from the rest of it
        act(MATTER_GATHERS, 0).at(0, both(-.7, -.3, 1.2), WIDE.by(-.1, .2, 0), WIDE.by(-.1, .2, 0)).at(4, both(-.8, -.3, 1.35), WIDE.by(-.08, .24, 0), WIDE.by(-.08, .24, 0)).at(11, both(-1.1, .62, 0), CHEST.by(-.02, .06, -.02), CHEST.by(-.02, 0, 0)).at(14, both(-1.05, .7, 0), CHEST.by(-.05, .04, 0), CHEST.by(-.05, -.02, .02)).at(16, both(-.1, 0, .85), HIP.by(.12, .02, 0), HIP.by(.12, .02, 0), SNAP).at(24, both(-.16, 0, .55), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        Act fist = act(MATTER_FIST_RIGHT, 1).at(0, arms(-1.3, -.5, .6, -1.0, .1, .4), OPEN.by(.14, .02, .02), HIP).at(1.6, arms(-1.4, -.8, .7, -1.2, .1, .3), OPEN.by(.24, .06, .06), AHEAD.by(.06, -.08, 0)).at(4, arms(-1.57, .1, 0, .3, 0, .7), AHEAD.by(-.08, .05, -.16).turned(-4, 4), HIP, DRIVE).at(7, arms(-1.35, .5, 0, .35, 0, .7), CHEST.by(-.12, .06, -.14).turned(0, 14), HIP);
        fist.at(14, both(-.16, 0, .55), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        SCORES.put(MATTER_FIST_LEFT, SCORES.get(MATTER_FIST_RIGHT));
        act(MATTER_BIG_LEAP, 0).at(0, both(.5, 0, .5), HIP, HIP).at(2, both(-2.7, -.05, -.2), RAISED.by(.02, .18, 0), RAISED.by(.02, .18, 0), SNAP).at(DOWN - 2.5, both(-2.95, -.05, -.16), RAISED.by(0, .22, .02), RAISED.by(0, .22, .02)).at(DOWN, both(-.8, .1, .2), FLAT.by(.02, 0, -.08), FLAT.by(.02, 0, -.08), DRIVE).at(DOWN + 4, both(-.76, .1, .22), FLAT.by(.02, 0, -.06), FLAT.by(.02, 0, -.06)).at(26, both(-.16, 0, .55), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        act(MATTER_BIG_CHARGE, 0).at(0, arms(-1.1, .7, 0, .5, 0, .5), CHEST, HIP).at(2, arms(-1.25, .95, 0, .7, 0, .5), CHEST.by(-.14, .1, -.1).turned(0, 20), HIP.by(.04, -.06, .06), SNAP).at(14, arms(-1.2, .92, 0, .65, 0, .5), CHEST.by(-.14, .08, -.1).turned(0, 20), HIP.by(.04, -.06, .06)).at(20, both(-.16, 0, .55), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        act(MATTER_BIG_VOLLEY, 1).at(0, both(-.9, .1, .3), HIP, HIP).at(3, both(-1.57, -.06, .06), AHEAD.by(.04, .03, -.12), AHEAD.by(.04, .03, -.12), SNAP).at(22, both(-1.57, -.06, .06), AHEAD.by(.04, .03, -.12), AHEAD.by(.04, .03, -.12)).at(26, both(-.16, 0, .55), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        act(MATTER_BIG_WALK, 0).at(0, both(-.14, 0, .5), HIP.by(.08, 0, 0), HIP.by(.08, 0, 0));
        // Palm up, and over, and palm up. They look the same as ever.
        act(MATTER_FALLS_APART, 0).at(0, both(-.3, 0, .9), OPEN.by(.22, 0, 0), OPEN.by(.22, 0, 0)).at(4, arms(-.2, 0, .7, -.3, 0, .5), LOW, LOW, DRIVE).at(10, arms(-1.12, .14, .06, -.92, .12, .1), OPEN.by(-.04, .02, .02).turned(-6, 4), OPEN.by(-.02, -.06, .04).turned(-6, 4)).at(18, arms(-1.12, .14, .06, -.92, .12, .1), OPEN.by(-.04, .02, .02).turned(-6, 4), OPEN.by(-.02, -.06, .04).turned(-6, 4)).at(22, arms(-.92, .12, .1, -1.12, .14, .06), OPEN.by(-.02, -.06, .04).turned(-6, 4), OPEN.by(-.04, .02, .02).turned(-6, 4)).at(26, arms(-.92, .12, .1, -1.12, .14, .06), OPEN.by(-.02, -.06, .04).turned(-6, 4), OPEN.by(-.04, .02, .02).turned(-6, 4)).done(34);

        // ---- Toolbox
        float hit = ToolboxStyle.HAMMERS;
        act(MATTER_HAMMER, .4).at(0, arms(-2.35, .02, .1, -.7, .4, .05), RAISED.by(.02, .04, 0), LOW).at(1, arms(-2.5, .02, .12, -.75, .4, .05), RAISED.by(.03, .07, .02), LOW).at(hit, arms(-1.2, .1, .02, .35, 0, .3), AHEAD.by(-.04, -.02, -.1), LOW, DRIVE).at(hit + 1.5, arms(-1.42, .1, .02, .3, 0, .3), AHEAD.by(-.03, .04, -.06), LOW, SNAP).done(10);
        act(MATTER_SAW, .3).at(0, arms(-1.2, -.8, .5, -.6, .3, .1), OPEN.by(.24, .02, 0).turned(0, -18), LOW).at(ToolboxStyle.SAWS + .8, arms(-1.25, .6, 0, .2, 0, .5), CHEST.by(-.18, .1, -.12).turned(0, 22), LOW, DRIVE).at(3.5, arms(-1.25, .64, 0, .2, 0, .5), CHEST.by(-.2, .1, -.12).turned(0, 24), LOW).at(ToolboxStyle.SAWS_BACK + 1.4, arms(-1.25, -.75, .4, -.7, .4, .1), OPEN.by(.22, .02, -.02).turned(0, -18), CHEST.by(.04, -.06, 0), DRIVE).done(12);
        // Both on the handle; and all of them goes round it.
        act(MATTER_SPANNER, 0).at(0, arms(-1.0, .16, .02, -.9, .36, 0), AHEAD.by(-.04, -.12, 0), AHEAD.by(-.08, -.16, 0)).at(2, arms(-1.14, .12, .02, -1.05, .42, 0), FLAT.by(-.08, -.02, -.12), FLAT.by(-.12, -.05, -.08), DRIVE).at(ToolboxStyle.TURNS - 1, arms(-1.14, .12, .02, -1.05, .42, 0), FLAT.by(-.08, -.02, -.12), FLAT.by(-.12, -.05, -.08)).at(ToolboxStyle.TURNS + 2, arms(-1.15, -.5, .4, -1.2, .55, 0), OPEN.by(.16, -.02, 0), CHEST.by(-.14, .06, -.1).turned(0, 18), DRIVE).at(9, arms(-1.1, -.5, .42, -1.15, .55, 0), OPEN.by(.16, -.04, 0), CHEST.by(-.14, .04, -.08).turned(0, 18)).done(15);
        // Up at whatever's going by over their nose.
        act(MATTER_CREEPER, 0).at(0, arms(-1.5, .1, .05, -1.2, .2, .1), AHEAD.by(0, .1, 0).turned(20, 0), CHEST).at(4, arms(-1.75, .06, .04, -.9, .5, .05), RAISED.by(-.06, .06, -.04), CHEST).at(ToolboxStyle.UNDER_TICKS, arms(-1.6, .06, .04, -.9, .5, .05), RAISED.by(-.06, .02, -.02), CHEST).done(14);
        act(MATTER_SLIDING_DOOR, 0).at(0, arms(-1.2, -.2, .5, -.9, .3, .2), OPEN.by(.12, .02, 0), OPEN.by(-.04, -.06, 0)).at(4, arms(-1.45, -.1, .3, -1.3, -.1, .35), OPEN.by(.04, .06, -.06), OPEN.by(.06, .03, -.04)).at(7, arms(-1.35, -.1, .32, -1.2, -.1, .36), OPEN.by(.05, .03, -.04), OPEN.by(.07, 0, -.03)).done(13);
        // They can see it coming. That's the best of it.
        float back = ToolboxStyle.COMES_DOWN - 3;
        act(MATTER_JACK, 0).at(0, both(-.6, .1, .3), LOW, LOW).at(1.5, both(-.2, 0, .5), LOW, LOW, SNAP).at(back, arms(-2.95, .16, .06, -2.75, .34, -.04), RAISED.by(-.04, .24, .02), RAISED.by(-.08, .2, 0)).at(ToolboxStyle.COMES_DOWN, arms(-.95, .2, 0, -.9, .32, 0), FLAT.by(-.08, .02, -.12), FLAT.by(-.1, -.02, -.1), DRIVE).at(17, arms(-.85, .2, 0, -.8, .32, 0), FLAT.by(-.08, -.02, -.1), FLAT.by(-.1, -.06, -.08)).done(24);
        // Out they come, one in each hand, and there's nothing in either.
        act(MATTER_NOTHING, 0).at(0, both(.12, .1, .04), LOW.by(-.06, 0, .06), LOW.by(-.06, 0, .06)).at(1, both(.12, .1, .04), LOW.by(-.06, 0, .06), LOW.by(-.06, 0, .06)).at(3.5, both(-.24, -.2, .72), OPEN.by(.16, -.12, .04).turned(-14, -18), OPEN.by(.16, -.12, .04).turned(-14, -18), SNAP).at(12, both(-.24, -.2, .68), OPEN.by(.16, -.13, .04).turned(-14, -18), OPEN.by(.16, -.13, .04).turned(-14, -18)).done(18);

        // ---- The supers
        // Two corners of a picture, one high and one low, with them in it.
        float bars = AssemblyUltimates.GrandDesign.BAR;
        act(MATTER_FRAMES, 1).at(0, both(-1.0, .2, .1), CHEST, CHEST).at(4, arms(-1.85, .02, .04, -1.35, .02, .04), OPEN.by(-.02, .18, -.1).turned(14, 0), OPEN.by(-.02, -.06, -.1)).at(bars - 1, arms(-1.35, .02, .04, -1.85, .02, .04), OPEN.by(-.02, -.06, -.1), OPEN.by(-.02, .18, -.1).turned(14, 0)).at(bars + 2, both(-1.57, .34, 0), AHEAD.by(-.08, .02, -.12), AHEAD.by(-.08, .02, -.12), DRIVE).at(30, both(-1.55, .4, 0), AHEAD.by(-.1, .02, -.1), AHEAD.by(-.1, .02, -.1)).done(36);
        act(MATTER_HOISTS, 0).at(0, both(-2.4, .1, -.04), RAISED.by(-.06, .1, 0), RAISED.by(-.06, .1, 0)).at(3, both(-2.0, .22, -.02), RAISED.by(-.1, .02, 0), RAISED.by(-.1, .02, 0));
        act(MATTER_BRINGS_DOWN, 0).at(0, both(-2.6, .12, -.06), RAISED.by(-.06, .14, 0), RAISED.by(-.06, .14, 0)).at(FALLS - 3.5, both(-3.0, .14, -.04), RAISED.by(-.04, .26, .02), RAISED.by(-.04, .26, .02)).at(FALLS, both(-.8, .2, .02), FLAT.by(-.06, .02, -.12), FLAT.by(-.06, .02, -.12), DRIVE).at(12, both(-.72, .2, .04), FLAT.by(-.06, -.02, -.1), FLAT.by(-.06, -.02, -.1));
        // shut() sets them, one side and then the other.
        act(MATTER_SHELL, 0).at(0, both(-.7, .1, .3), UNDER.by(.04, -.1, 0), UNDER.by(.04, -.1, 0)).at(4, both(-1.2, -.2, .3), OPEN.by(.06, .02, -.02), OPEN.by(.06, .02, -.02), SNAP).at(17, both(-1.2, -.2, .3), OPEN.by(.06, .02, -.02), OPEN.by(.06, .02, -.02)).hips(22);
        float lid = AssemblyUltimates.FieldHospital.ROOF;
        act(MATTER_ROOF, 0).at(0, both(-.6, 0, .3), UNDER.by(.04, -.12, 0), UNDER.by(.04, -.12, 0)).at(lid - 3, both(-.6, 0, .3), UNDER.by(.04, -.1, 0), UNDER.by(.04, -.1, 0)).at(lid, both(-2.5, -.3, -.42), RAISED.by(.08, .14, 0), RAISED.by(.08, .14, 0), SNAP).at(24, both(-2.4, -.3, -.5), RAISED.by(.1, .1, 0), RAISED.by(.1, .1, 0));

        // ---- What they had already
        act(MATTER_FORM, .4).at(0, both(-1.05, .32, 0), CHEST.by(.02, .06, -.06), CHEST.by(.02, .06, -.06)).at(1, both(-1.1, .32, 0), CHEST.by(.02, .07, -.06), CHEST.by(.02, .07, -.06)).at(6, arms(-1.72, -.24, .22, -1.62, -.26, .24), OPEN.by(.08, .08, -.08), OPEN.by(.1, .05, -.08), DRIVE).at(12, arms(-1.62, -.2, .2, .22, 0, .46), OPEN.by(.07, .05, -.06), LOW);
        act(MATTER_FLICK, 1).at(0, arms(-1.35, .5, 0, .22, 0, .4), CHEST.by(.02, .06, -.06), LOW).at(1.3, arms(-1.6, -.06, .02, .4, 0, .36), AHEAD.by(-.04, .05, -.14).turned(-6, 0), LOW, SNAP).at(4, arms(-1.5, -.1, .05, .34, 0, .34), AHEAD.by(0, .02, -.08), LOW).done(10);
        act(MATTER_RAISE, 0).at(0, both(-.5, 0, .5), UNDER.by(.08, -.12, 0), UNDER.by(.08, -.12, 0)).at(9, arms(-2.6, -.1, -.24, -2.5, -.1, -.3), RAISED.by(.02, .16, 0), RAISED.by(.02, .13, 0));
        act(MATTER_STRIDE, 0).at(0, both(-.15, 0, .8), OPEN.by(.18, -.12, 0), OPEN.by(.18, -.12, 0)).at(3, arms(-.2, 0, 1.25, -.12, 0, 1.18), WIDE.by(-.1, .14, 0), WIDE.by(-.1, .12, 0));
        act(MATTER_CALL, .7).at(0, arms(-1.57, -.04, .02, .2, 0, .3), AHEAD.by(0, .04, -.14).turned(-6, 0), LOW).at(2.5, arms(-1.15, .74, 0, .1, 0, .2), CHEST.by(-.06, .06, 0), LOW, SNAP).at(4, arms(-1.1, .74, 0, .08, 0, .18), CHEST.by(-.06, .04, 0), LOW).done(8);
        // Both hands low and round it, trembling. Up with it, and pulled out to size. And then they put them on their hips.
        FirstHand low = OPEN.by(-.04, -.14, 0), wide = OPEN.by(.08, .06, -.06);
        act(MATTER_AWAKEN, 0).at(0, both(-.2, 0, .1), LOW, LOW).at(8, both(-.95, .22, .06), low, low).at(AWAKENED, both(-.95, .22, .06), low, low).at(AWAKE_RISEN, both(-1.75, -.24, .26), wide, wide).at(AWAKE_CHECKED, HIPS, LOW, LOW);
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        // The fists are drawn on the world's right and left, whichever hand they write with.
        if (AssemblyMotion.sided(pose)) { boolean right = pose == MATTER_FIST_RIGHT; main = right ? model.rightArm : model.leftArm; off = right ? model.leftArm : model.rightArm; inward = right ? -1 : 1; }
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, 0);
        alive(pose, age, ageInTicks, main, true, inward);
        alive(pose, age, ageInTicks, off, false, -inward);
        ModelPart leg = main == model.rightArm ? model.rightLeg : model.leftLeg, other = main == model.rightArm ? model.leftLeg : model.rightLeg;
        legs(pose, age, ageInTicks, leg, other, inward);
        model.rightPants.copyFrom(model.rightLeg); model.leftPants.copyFrom(model.leftLeg);
        model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
    }

    /** What the hands do besides: round, down, pat, pull. {@code in} is toward the middle for this arm. */
    private static void alive(ArmPose pose, float age, float time, ModelPart arm, boolean main, float in) {
        switch (pose) {
            case MATTER_MEASURE -> { if (main) arm.xRot += Mth.sin(time * .17F) * .012F; }
            // Along it, a bit at a time.
            case MATTER_POINTS -> { if (main) arm.yRot += Mth.sin(time * .2F) * .03F; }
            case MATTER_LINE -> { if (!main) arm.xRot += Mth.sin(time * .5F) * .08F; }
            case MATTER_SET -> { if (main) arm.xRot -= .32F * (1 - AssemblyMotion.pats(age)) * Beats.between(age, 3, 4) * (1 - Beats.between(age, 8, 9.5F)); }
            case MATTER_WIND -> { if (main) round(arm, AssemblyMotion.turned(age), Beats.settled(age, 2), in); }
            case MATTER_BALLISTA -> { if (main) round(arm, (age - 8) / CRANK * Mth.TWO_PI, Beats.between(age, 7, 9) * (1 - Beats.between(age, 15, 17)), in); }
            case MATTER_DRAWN -> arm.xRot += Mth.sin(time * 2.2F) * .02F * Beats.between(age, 6, 30);
            // Down, down, down: a wrist each.
            case MATTER_THREE -> { if (main) arm.xRot = Mth.lerp(AssemblyMotion.dealt(age), arm.xRot, -.12F); }
            case MATTER_HANG -> arm.xRot += Mth.sin(time * 1.1F) * .02F * Beats.between(age, 3, 5);
            case MATTER_RIDE, MATTER_STRIDE -> arm.zRot += -in * (float) (Beats.wave(age, 17, .22) * (main ? 1 : -1) + Beats.wave(age, 5.3F, .06));
            // Pushing off with one and then the other.
            case MATTER_SKATES -> arm.xRot += (main ? 1 : -1) * (float) Beats.wave(age, 18, .85) * Beats.settled(age, 2);
            case MATTER_POCKET -> { if (main) arm.xRot += .16F * (Beats.jolt(age, 9, 1.6F) + Beats.jolt(age, 11, 1.6F)); }
            case MATTER_PLATES_ON -> { float k = AssemblyMotion.slap(age) * (main ? 1 : -1); if (k > 0) { arm.xRot = Mth.lerp(k, arm.xRot, -1.6F); arm.yRot = Mth.lerp(k, arm.yRot, 0); } }
            case MATTER_KALEIDO -> arm.zRot += (float) Beats.wave(age - 3, 6, main ? .1 : .3) * Beats.between(age, 2, 4) * (1 - Beats.between(age, 9, 11));
            case MATTER_BIG_VOLLEY -> { if (age >= 3 && age < 23 && (((int) age - 3) / 2 % 2 == 0) == main) arm.xRot -= .24F * (1 - (age - 3) % 2 / 2); }
            // Great swinging things, with a fist on the end.
            case MATTER_BIG_WALK -> arm.xRot += (main ? -1 : 1) * .62F * AssemblyMotion.stomp(age);
            case MATTER_BIG_CHARGE -> { if (!main) arm.xRot += (float) Beats.wave(age, 10, .3); }
            case MATTER_NOTHING -> arm.yRot += -in * .5F * Beats.jolt(age, 3.5F, 5);
            // One hand up the rope as the other comes down it.
            case MATTER_HOISTS -> { float k = Mth.sin(age * Mth.PI / HAUL + (main ? 0 : Mth.PI)); arm.xRot += .72F * k * Beats.settled(age, 1); }
            case MATTER_SHELL -> { float k = shut(age) * (main ? 1 : -1); if (k > 0) { arm.xRot = Mth.lerp(k, arm.xRot, -1.5F); arm.yRot -= in * .7F * k; arm.zRot -= in * .3F * k; } }
            case MATTER_ROOF -> { float k = AssemblyMotion.posts(age) * (main ? 1 : -1); if (k > 0) { arm.xRot = Mth.lerp(k, arm.xRot, -2.3F); arm.yRot -= in * .4F * k; } }
            case MATTER_FRAMES -> { if (age > 14) arm.xRot += Mth.sin(time * 1.9F + (main ? 0 : 2)) * .02F; }
            case MATTER_AWAKEN -> { if (age < AWAKENED) { arm.xRot += Mth.sin(time * 2.2F + (main ? 0 : 1.4F)) * .035F * Beats.between(age, 10, AWAKENED); arm.yRot += in * .1F * (float) Beats.wave(age, 30, 1) * Beats.settled(age, 6); } }
            default -> { }
        }
    }
    /** The end of the arm goes round a handle, up, over, and down the far side. */
    private static void round(ModelPart arm, float turned, float on, float in) { arm.xRot -= .52F * Mth.cos(turned) * on; arm.yRot += in * .26F * Mth.sin(turned) * on; }
    /** A panel set on their right, and one on their left: 1 to -1. */
    private static float shut(float age) { return Mth.sin((age - 4) * Mth.PI / AssemblyUltimates.Citadel.EVERY) * Beats.between(age, 4, 5) * (1 - Beats.between(age, 16, 17)); }

    /** The legs of whatever isn't stood on its feet. */
    private static void legs(ArmPose pose, float age, float time, ModelPart main, ModelPart off, float in) {
        switch (pose) {
            // Knees up, and then both feet at once.
            case MATTER_UNDERFOOT -> { float up = 1 - Beats.move(age, 0, 2.5F, Ease.SNAP); if (up > 0) { set(main, Mth.lerp(up, main.xRot, -1.2F), 0, -in * .08F * up); set(off, Mth.lerp(up, off.xRot, -1.05F), 0, in * .08F * up); } }
            case MATTER_STEP -> { float on = Beats.move(age, .5F, 3, Ease.SNAP) * (1 - Beats.move(age, 6, 11, Ease.SMOOTH)); set(main, Mth.lerp(on, main.xRot, -1.15F), 0, 0); set(off, Mth.lerp(on, off.xRot, .35F), 0, 0); }
            case MATTER_THREE -> { float on = 1 - Beats.move(age, 7, 13, Ease.SMOOTH); set(main, Mth.lerp(on, main.xRot, .55F), 0, 0); set(off, Mth.lerp(on, off.xRot, -.7F), 0, 0); }
            // One foot does it.
            case MATTER_TOES -> { float back = 1 - Beats.move(age, 0, .8F, Ease.SNAP), out = Beats.move(age, .4F, 2, Ease.DRIVE) * (1 - Beats.move(age, 4.5F, 9, Ease.SMOOTH)); set(main, .55F * back - 1.05F * out, 0, -in * .05F * out); }
            case MATTER_BOUNCED -> { float on = Beats.move(age, .5F, 3, Ease.SNAP) * (1 - Beats.move(age, 7, 13, Ease.SMOOTH)); set(main, -1.5F * on, 0, -in * .1F * on); set(off, -1.3F * on, 0, in * .1F * on); }
            // As far apart as they'll go.
            case MATTER_BOUND -> { float on = Beats.move(age, 0, 2, Ease.SNAP) * (1 - Beats.move(age, 12, 19, Ease.SMOOTH)); set(off, -1.15F * on, 0, 0); set(main, .95F * on, 0, 0); }
            // Pedals. There aren't any. Their feet go round anyway.
            case MATTER_RIDE -> { float on = Beats.settled(age, 1), round = time * .5F; set(main, (-.5F + .42F * Mth.sin(round)) * on, 0, -in * .1F * on); set(off, (-.5F - .42F * Mth.sin(round)) * on, 0, in * .1F * on); }
            // Braced, one behind the other, whatever the ground's doing.
            case MATTER_CART -> { float on = Beats.settled(age, 1); set(main, .5F * on, 0, -in * .06F * on); set(off, -.42F * on, 0, in * .06F * on); }
            case MATTER_SKATES -> { float on = Beats.settled(age, 1), k = (float) Beats.wave(age, 18, 1); set(main, (-.2F - .5F * k) * on, 0, -in * (.08F + .16F * Math.max(0, -k)) * on); set(off, (-.2F + .5F * k) * on, 0, in * (.08F + .16F * Math.max(0, k)) * on); }
            case MATTER_ROLLS_IN -> { float on = 1 - Beats.move(age, 8, 13, Ease.SMOOTH); if (on > 0) { set(main, Mth.lerp(on, main.xRot, -.95F), 0, -in * .1F * on); set(off, Mth.lerp(on, off.xRot, -.6F), 0, in * .1F * on); } }
            // Flat out on the board, one knee up.
            case MATTER_CREEPER -> { float on = Beats.move(age, -1, 1, Ease.SNAP) * (1 - Beats.move(age, ToolboxStyle.UNDER_TICKS, ToolboxStyle.UNDER_TICKS + 4, Ease.SMOOTH)); set(main, Mth.lerp(on, main.xRot, .04F), 0, -in * .1F * on); set(off, Mth.lerp(on, off.xRot, -.5F), 0, in * .1F * on); }
            case MATTER_BIG_LEAP -> { float on = Beats.move(age, 1, 4, Ease.SNAP) * (1 - Beats.move(age, DOWN - 2.5F, DOWN, Ease.SNAP)); set(main, Mth.lerp(on, main.xRot, -.9F), 0, main.zRot * (1 - on) - in * .18F * on); set(off, Mth.lerp(on, off.xRot, -.5F), 0, off.zRot * (1 - on) + in * .18F * on); }
            // Straight up, straight down.
            case MATTER_BIG_WALK -> { float k = AssemblyMotion.stomp(age); set(main, main.xRot * .4F - .75F * Math.max(0, k), 0, -in * .1F); set(off, off.xRot * .4F - .75F * Math.max(0, -k), 0, in * .1F); }
            default -> { }
        }
    }
    private static void set(ModelPart part, float x, float y, float z) { part.setRotation(x, y, z); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        if (AssemblyMotion.sided(pose)) main = (arm == HumanoidArm.RIGHT) == (pose == MATTER_FIST_RIGHT);
        Hands h = SCORES.get(pose).hands(age);
        FirstHand at = main ? h.main() : h.off();
        double out = 0, up = 0, back = 0, pitch = 0;
        switch (pose) {
            case MATTER_MEASURE -> { if (main) up = Mth.sin(time * .17F) * .006F; }
            case MATTER_POINTS -> { if (main) out = Mth.sin(time * .2F) * .012F; }
            case MATTER_SET -> { if (main) up = .1 * (1 - AssemblyMotion.pats(age)) * Beats.between(age, 3, 4) * (1 - Beats.between(age, 8, 9.5F)); }
            case MATTER_WIND, MATTER_BALLISTA -> {
                float on = pose == MATTER_WIND ? Beats.settled(age, 2) : Beats.between(age, 7, 9) * (1 - Beats.between(age, 15, 17)), turned = pose == MATTER_WIND ? AssemblyMotion.turned(age) : (age - 8) / CRANK * Mth.TWO_PI;
                if (main) { up = .11 * Mth.cos(turned) * on; out = -.07 * Mth.sin(turned) * on; back = -.05 * Mth.sin(turned) * on; pitch = 10 * Mth.cos(turned) * on; }
            }
            case MATTER_DRAWN -> up = Mth.sin(time * 2.2F) * .005F * Beats.between(age, 6, 30);
            case MATTER_THREE -> { if (main) { float k = AssemblyMotion.dealt(age); up = -.2 * k; pitch = 26 * k; } }
            case MATTER_RIDE, MATTER_STRIDE -> up = Beats.wave(age, 17, .03) * (main ? 1 : -1);
            case MATTER_SKATES -> up = (main ? -1 : 1) * Beats.wave(age, 18, .07) * Beats.settled(age, 2);
            case MATTER_PLATES_ON -> { float k = AssemblyMotion.slap(age) * (main ? 1 : -1); if (k > 0) at = at.to(AHEAD.by(-.04, .02, -.14).turned(-4, 2), k); }
            case MATTER_KALEIDO -> { if (!main) out = Beats.wave(age - 3, 6, .03) * Beats.between(age, 2, 4) * (1 - Beats.between(age, 9, 11)); }
            case MATTER_BIG_VOLLEY -> { if (age >= 3 && age < 23 && (((int) age - 3) / 2 % 2 == 0) == main) { float k = 1 - (age - 3) % 2 / 2; back = .1 * k; pitch = 8 * k; } }
            case MATTER_BIG_WALK -> up = (main ? 1 : -1) * .08 * AssemblyMotion.stomp(age);
            case MATTER_HOISTS -> { float k = Mth.sin(age * Mth.PI / HAUL + (main ? 0 : Mth.PI)) * Beats.settled(age, 1); up = -.16 * k; back = .04 * k; pitch = -16 * k; }
            case MATTER_SHELL -> { float k = shut(age) * (main ? 1 : -1); if (k > 0) at = at.to(OPEN.by(.24, .06, -.06).turned(0, -20), k); }
            case MATTER_ROOF -> { float k = AssemblyMotion.posts(age) * (main ? 1 : -1); if (k > 0) at = at.to(RAISED.by(.06, .1, 0), k); }
            case MATTER_FRAMES -> { if (age > 14) up = Mth.sin(time * 1.9F + (main ? 0 : 2)) * .005F; }
            case MATTER_AWAKEN -> { if (age < AWAKENED) { up = Mth.sin(time * 2.2F + (main ? 0 : 1.4F)) * .008F * Beats.between(age, 10, AWAKENED); out = -.02 * Beats.wave(age, 30, 1) * Beats.settled(age, 6); } }
            default -> { }
        }
        at.by(out, up, back).turned(pitch, 0).apply(stack, side);
    }
}
