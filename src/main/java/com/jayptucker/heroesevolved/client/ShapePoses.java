package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.shapeshift.PartGeometry;
import com.jayptucker.heroesevolved.shapeshift.ShapeMotion;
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
 * Shapeshifting's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). The arm that isn't theirs goes where it likes, and the other one's out
 * wide, stopping them falling over. The timing is {@link ShapeMotion}'s, which bends the body under them.
 */
public final class ShapePoses {
    private ShapePoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Hanging, one of them a bit further out than it ought to be. */
    private static final Arms EASY = arms(-.12, 0, .24, -.04, 0, .12);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED,
            UP = FirstHand.UP, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP;
    /** Held out, and looked at. */
    private static final FirstHand LOOK = OPEN.by(-.1, .08, .02).turned(-20, 12);
    /** Flat to the ground. */
    private static final FirstHand DOWN = AHEAD.by(0, -.2, .06).turned(26, 0);
    private static final float SHRUG = ShapeMotion.SHRUGGED, HIT = ShapeMotion.HIT, ON = ShapeMotion.ON;

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }
    /** The same with the other hand. */
    private static void other(ArmPose of, ArmPose pose) {
        Score was = SCORES.get(of), s = score(pose, was.look);
        for (var k : was.arms) s.arms(k.age(), new Arms(k.shape().ox(), k.shape().oy(), k.shape().oz(), k.shape().mx(), k.shape().my(), k.shape().mz()), k.ease());
        for (var k : was.hands) s.hands(k.age(), k.shape().off(), k.shape().main(), k.ease());
    }

    static {
        // ---- The fit
        score(SHIFT_FIT, 0).arms(0, arms(-.5, .1, .3, -.1, 0, .2), null).arms(4, arms(-1.25, .3, .1, -.2, 0, .25), Ease.SMOOTH).arms(10, arms(-1.1, -.15, .3, -.1, 0, .2), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(4, LOOK, GONE, Ease.SMOOTH).hands(10, LOOK.by(.05, -.03, .02).turned(-16, -26), GONE, Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        // Two fingers at the temple; the other arm folded under the elbow.
        score(SHIFT_STUDY, 0).arms(0, arms(-1.2, .3, .1, -.4, .3, .05), null).arms(ShapeMotion.STUDIED, arms(-2.45, .18, .62, -1.0, .78, .05), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(ShapeMotion.STUDIED, RAISED.by(-.02, .02, .06), CHEST.by(-.08, -.08, .02), Ease.SMOOTH);
        // A palm before the face, drawn down over it.
        score(SHIFT_SWEEP, 0).arms(0, arms(-1.4, .3, .1, -.1, 0, .2), null).arms(ShapeMotion.FACED, arms(-2.6, .5, -.2, -.2, 0, .3), Ease.SMOOTH).arms(ShapeMotion.SWEPT, arms(-.55, .3, .05, -.15, 0, .28), Ease.SMOOTH).arms(ShapeMotion.SWEPT + 6, EASY, Ease.SMOOTH)
                .hands(0, OPEN, GONE, null).hands(ShapeMotion.FACED, RAISED.by(-.16, .06, -.06), GONE, Ease.SMOOTH).hands(ShapeMotion.SWEPT, CHEST.by(-.04, -.1, 0), GONE, Ease.SMOOTH).hands(ShapeMotion.SWEPT + 6, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_TOUCH, 1).arms(0, arms(-.8, .1, .1, -.15, 0, .15), null).arms(3, arms(-1.45, .03, .04, -.25, 0, .3), Ease.SMOOTH).arms(8, arms(-1.42, .03, .04, -.2, 0, .3), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, GONE, null).hands(3, AHEAD.by(-.02, .05, -.08).turned(-20, 0), GONE, Ease.SMOOTH).hands(8, AHEAD.by(-.02, .04, -.08).turned(-20, 0), GONE, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);
        score(SHIFT_SHED, 0).arms(0, both(-1.0, .7, 0), null).arms(3, arms(.55, 0, .55, .4, 0, .75), Ease.SNAP).arms(7, both(.35, 0, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, WIDE, WIDE, Ease.SNAP).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_LEND, 1).arms(0, arms(-.7, .5, .1, -1.0, .8, .05), null).arms(3, arms(-1.45, -.05, .05, -1.1, .7, 0), Ease.SNAP).arms(7, arms(-1.42, -.05, .05, -.6, .4, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, AHEAD.by(.02, .02, -.1).turned(-14, 0), CHEST.by(-.08, .06, -.06), Ease.SNAP).hands(7, AHEAD.by(.02, 0, -.08).turned(-20, 0), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);

        // ---- The heft: an arm
        score(SHIFT_CLUB, .5).arms(0, arms(-.3, -.1, .4, -.4, 0, .5), null).arms(SHRUG, arms(.5, -.2, .85, -.95, 0, .95), Ease.SMOOTH).arms(HIT, arms(-1.5, .3, .15, .3, 0, 1.2), Ease.DRIVE).arms(ON, arms(-1.05, 1.05, .1, .35, 0, 1.25), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOOK, LOW, null).hands(SHRUG, HIP.by(.2, -.06, .08), OPEN.by(.2, 0, 0), Ease.SMOOTH).hands(HIT, AHEAD.by(-.08, .06, -.14), GONE, Ease.DRIVE).hands(ON, CHEST.by(-.3, 0, -.12), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_CLAW, .5).arms(0, arms(-1.4, -.1, .5, -.5, .2, .3), null).arms(SHRUG, arms(-2.75, -.1, .5, -.9, .3, .3), Ease.SMOOTH).arms(HIT, arms(-1.25, .5, .08, .3, 0, .65), Ease.DRIVE).arms(ON, arms(-.6, .95, .05, .35, 0, .6), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOOK, LOW, null).hands(SHRUG, RAISED.by(.1, .1, .04), LOW, Ease.SMOOTH).hands(HIT, AHEAD.by(-.12, .02, -.12), GONE, Ease.DRIVE).hands(ON, CHEST.by(-.24, -.18, -.04), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_TENTACLE, 1).arms(0, arms(-.2, 0, .5, -.8, .1, .2), null).arms(SHRUG, arms(.6, 0, .5, -1.2, .1, .2), Ease.SMOOTH).arms(HIT, arms(-1.52, .02, .04, .4, 0, .55), Ease.SNAP).arms(6, arms(-1.5, .04, .05, .3, 0, .5), Ease.SMOOTH).arms(9, arms(-.95, .5, .15, -1.05, .6, .05), Ease.SNAP).arms(15, EASY, Ease.SMOOTH)
                .hands(0, LOOK, LOW, null).hands(SHRUG, HIP.by(.1, -.1, .1), CHEST, Ease.SMOOTH).hands(HIT, AHEAD.by(-.03, .04, -.16), GONE, Ease.SNAP).hands(6, AHEAD.by(-.03, .03, -.14), GONE, Ease.SMOOTH).hands(9, CHEST.by(.02, .04, 0), CHEST.by(-.06, .06, -.06), Ease.SNAP).hands(15, LOW, LOW, Ease.SMOOTH);
        SCORES.put(SHIFT_LUNGE, SCORES.get(SHIFT_TENTACLE));
        other(SHIFT_CLUB, SHIFT_CLUB_LEFT); other(SHIFT_CLAW, SHIFT_CLAW_LEFT); other(SHIFT_TENTACLE, SHIFT_TENTACLE_LEFT);
        score(SHIFT_REEL, 1).arms(0, arms(-1.2, 0, .1, -.3, 0, .4), null).arms(2, arms(-1.62, .02, .02, .2, 0, .6), Ease.SNAP).arms(9, arms(-1.75, .1, .02, -.1, 0, .45), Ease.SMOOTH)
                .hands(0, OPEN, GONE, null).hands(2, AHEAD.by(-.04, .1, -.16), GONE, Ease.SNAP).hands(9, AHEAD.by(-.04, .16, -.1), GONE, Ease.SMOOTH);
        score(SHIFT_BACKHAND, 0).arms(0, arms(-.9, .9, .05, -.3, 0, .3), null).arms(SHRUG, arms(-1.05, 1.15, 0, -.5, 0, .5), Ease.SMOOTH).arms(HIT, arms(-1.3, -.55, .45, .3, .1, .4), Ease.DRIVE).arms(ON + 1, arms(-.9, -.9, .95, .35, 0, .4), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(SHRUG, CHEST.by(-.24, .08, -.02), LOW, Ease.SMOOTH).hands(HIT, OPEN.by(.1, .1, -.1), GONE, Ease.DRIVE).hands(ON + 1, WIDE.by(-.06, .14, 0), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_CLEVER, 1).arms(0, arms(-.8, .2, .1, -.8, .6, .05), null).arms(HIT, arms(-1.45, .12, .05, -1.15, .85, 0), Ease.SMOOTH).arms(8, arms(-1.45, .16, .05, -1.15, .85, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(HIT, AHEAD.by(-.08, -.02, -.08).turned(-10, 0), CHEST.by(-.1, -.04, 0), Ease.SMOOTH).hands(8, AHEAD.by(-.1, 0, -.1).turned(-16, 6), CHEST.by(-.1, -.04, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_THROW, .4).arms(0, both(-1.4, .1, .05), null).arms(ShapeMotion.CAUGHT, arms(-1.75, .2, .05, -1.5, .4, 0), Ease.SNAP).arms(3.5, arms(-2.9, .15, .1, -2.7, .2, .1), Ease.SMOOTH).arms(PartGeometry.OVERS, arms(-.7, .3, .1, -.55, .35, .1), Ease.DRIVE).arms(10, arms(-.6, .25, .15, -.4, .2, .2), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, AHEAD, AHEAD, null).hands(ShapeMotion.CAUGHT, AHEAD.by(-.08, .08, -.06), CHEST.by(-.06, .16, -.1), Ease.SNAP).hands(3.5, RAISED.by(-.06, .12, .04), RAISED.by(-.06, .1, .04), Ease.SMOOTH).hands(PartGeometry.OVERS, DOWN.by(-.06, 0, -.04), DOWN.by(-.04, -.04, -.02), Ease.DRIVE).hands(10, DOWN, DOWN, Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_SLAM, 0).arms(0, both(-1.6, .1, .2), null).arms(3, both(-2.9, .2, .15), Ease.SMOOTH).arms(6, both(-.55, .2, .15), Ease.SNAP).arms(10, both(-.5, .2, .15), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, RAISED.by(-.04, .1, .04), RAISED.by(-.04, .1, .04), Ease.SMOOTH).hands(6, DOWN, DOWN, Ease.SNAP).hands(16, LOW, LOW, Ease.SMOOTH);

        // ---- The heft: legs. The arms are along for it
        score(SHIFT_LEAP, 0).arms(0, both(.4, 0, .4), null).arms(2.5, arms(-2.3, -.1, .5, -1.9, -.1, .8), Ease.DRIVE).arms(9, arms(-1.3, -.2, 1.0, -1.0, -.1, 1.2), Ease.SMOOTH).arms(16, both(-.6, 0, .9), Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(2.5, RAISED.by(.06, 0, 0), RAISED.by(.1, -.08, .02), Ease.DRIVE).hands(9, OPEN.by(.24, .02, 0), OPEN.by(.24, .04, 0), Ease.SMOOTH).hands(16, WIDE, WIDE, Ease.SMOOTH);
        score(SHIFT_LAND, 0).arms(0, both(-.5, 0, .9), null).arms(2, arms(-.5, .05, .1, .3, 0, 1.0), Ease.SNAP).arms(4, arms(-.5, .05, .1, .25, 0, .9), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN.by(.2, 0, 0), null).hands(2, DOWN, GONE, Ease.SNAP).hands(4, DOWN.by(0, .02, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_CAT, 0).arms(0, both(-1.6, -.1, .7), null).arms(4, arms(-1.35, -.05, .35, -1.1, -.05, .5), Ease.SMOOTH).arms(12, both(-1.1, 0, .35), Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .06, 0), OPEN.by(.2, .06, 0), null).hands(4, DOWN.by(.06, .02, 0), DOWN.by(.1, -.02, .02), Ease.SMOOTH);
        score(SHIFT_GALLOP, 0).arms(0, both(-1.0, 0, .06), null).hands(0, DOWN.by(.06, -.02, 0), DOWN.by(.06, -.02, 0), null);
        score(SHIFT_KICK, 0).arms(0, both(-1.0, 0, .1), null).arms(2, both(-1.3, 0, .16), Ease.DRIVE).arms(5, both(-1.28, 0, .16), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(2, DOWN.by(.02, -.08, .02), DOWN.by(.04, -.08, .02), Ease.DRIVE).hands(5, DOWN.by(.02, -.08, .02), DOWN.by(.04, -.08, .02), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Right down through it, and up again on the way.
        score(SHIFT_FLAP, 0).arms(0, both(-.4, -.1, 2.3), null).arms(3, both(-.25, .1, .35), Ease.SNAP).arms(9, both(-.4, -.1, 1.7), Ease.SMOOTH)
                .hands(0, OPEN.by(.3, .22, 0), OPEN.by(.3, .22, 0), null).hands(3, WIDE.by(-.1, 0, 0), WIDE.by(-.1, 0, 0), Ease.SNAP).hands(9, OPEN.by(.3, .1, 0), OPEN.by(.3, .1, 0), Ease.SMOOTH);

        // ---- The tuck
        score(SHIFT_TUCK, 0).arms(0, both(-.9, .6, .05), null).arms(ShapeMotion.TUCKED, both(-1.15, 1.0, 0), Ease.SNAP)
                .hands(0, CHEST, CHEST, null).hands(ShapeMotion.TUCKED, CHEST.by(-.1, .1, -.02), CHEST.by(-.1, .02, 0), Ease.SNAP);
        score(SHIFT_ROLL, 0).arms(0, both(-1.25, 1.0, 0), null).hands(0, CHEST.by(-.1, .1, -.02), CHEST.by(-.1, .02, 0), null);
        score(SHIFT_BALL, 0).arms(0, both(-.9, .5, .3), null).arms(5, both(-.6, -.1, 1.0), Ease.SMOOTH).hands(0, CHEST, CHEST, null).hands(5, OPEN.by(.22, -.04, .02), OPEN.by(.22, -.06, .02), Ease.SMOOTH);
        score(SHIFT_BRISTLE, 0).arms(0, both(-.8, .5, .1), null).arms(2, both(-1.35, .95, .02), Ease.SNAP).hands(0, CHEST, CHEST, null).hands(2, CHEST.by(-.08, .14, -.08), CHEST.by(-.08, .08, -.06), Ease.SNAP);
        // Palms up, square on, as they had theirs.
        score(SHIFT_REFLECT, 0).arms(0, both(-1.0, .8, 0), null).arms(2.5, both(-1.55, -.12, .15), Ease.SNAP).arms(11, both(-1.5, -.1, .15), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2.5, OPEN.by(-.04, .06, -.02).turned(-20, 0), OPEN.by(-.04, .06, -.02).turned(-20, 0), Ease.SNAP).hands(11, OPEN.by(-.04, .04, 0).turned(-20, 0), OPEN.by(-.04, .04, 0).turned(-20, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_GUARD, 0).arms(0, both(-.9, .4, .05), null).arms(3, both(-1.35, .85, 0), Ease.SNAP).arms(12, both(-1.32, .85, 0), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, CHEST.by(-.08, .1, -.06), CHEST.by(-.08, .04, -.04), Ease.SNAP).hands(12, CHEST.by(-.08, .09, -.05), CHEST.by(-.08, .03, -.04), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);

        // ---- The heft: a head
        score(SHIFT_BITE, 0).arms(0, both(-.4, 0, .4), null).arms(HIT, arms(.35, 0, .7, .25, 0, .8), Ease.DRIVE).arms(7, both(.25, 0, .75), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(HIT, WIDE.by(-.06, .06, 0), WIDE.by(-.04, .02, 0), Ease.DRIVE).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_BUTT, 0).arms(0, both(-.5, .1, .3), null).arms(HIT, both(.5, 0, .4), Ease.DRIVE).arms(6, arms(-.3, -.1, .9, -.1, 0, 1.0), Ease.SNAP).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(HIT, GONE, GONE, Ease.DRIVE).hands(6, WIDE, WIDE, Ease.SNAP).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_SHRIEK, 0).arms(0, both(-.6, .1, .3), null).arms(SHRUG + 1, both(-.9, -.4, .95), Ease.SMOOTH).arms(HIT, both(.3, 0, .55), Ease.SNAP).arms(9, both(.3, 0, .6), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(SHRUG + 1, OPEN.by(.22, .04, 0), OPEN.by(.22, .02, 0), Ease.SMOOTH).hands(HIT, WIDE, WIDE, Ease.SNAP).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_DIVE, 0).arms(0, both(-.3, 0, .5), null).arms(3, both(.35, 0, .4), Ease.SNAP).hands(0, LOW, LOW, null).hands(3, GONE, GONE, Ease.SNAP);
        score(SHIFT_RAM, 0).arms(0, both(-.2, 0, .5), null).arms(3, arms(.5, 0, .6, .6, 0, .7), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(3, WIDE.by(-.02, 0, 0), WIDE, Ease.SMOOTH);
        // Hands round the mouth of it.
        score(SHIFT_CALL, 1).arms(0, both(-.9, .3, .1), null).arms(5, both(-2.15, .55, -.15), Ease.SMOOTH).arms(12, both(-2.12, .5, -.1), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, RAISED.by(-.08, -.06, .02), RAISED.by(-.08, -.08, .02), Ease.SMOOTH).hands(12, RAISED.by(-.06, -.06, .02), RAISED.by(-.06, -.08, .02), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_NIGHTMARE, 0).arms(0, both(-1.0, .6, 0), null).arms(ShapeMotion.FLUNG, arms(-.6, 0, 1.75, -.75, 0, 1.55), Ease.SNAP).arms(ShapeMotion.REARED, arms(-.55, 0, 1.7, -.7, 0, 1.5), Ease.SMOOTH).arms(ShapeMotion.DROPPED, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(ShapeMotion.FLUNG, RAISED.by(.14, .06, 0), RAISED.by(.12, .02, 0), Ease.SNAP).hands(ShapeMotion.REARED, RAISED.by(.14, .04, 0), RAISED.by(.12, 0, 0), Ease.SMOOTH).hands(ShapeMotion.DROPPED, LOW, LOW, Ease.SMOOTH);

        // ---- All of them
        score(SHIFT_MENAGERIE, 0).arms(0, both(-1.0, .8, 0), null).arms(3, arms(-1.1, -.3, .8, -.6, .5, .1), Ease.SNAP).arms(7, arms(-.4, 0, .9, -1.2, -.3, .9), Ease.SNAP).arms(11, arms(-.9, -.2, 1.55, -1.1, -.2, 1.4), Ease.SNAP).arms(15, both(-.95, -.2, 1.4), Ease.SMOOTH).arms(20, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, LOOK.by(.1, 0, 0), LOW, Ease.SNAP).hands(7, LOW, LOOK.by(.1, 0, 0), Ease.SNAP).hands(11, RAISED.by(.14, .02, 0), RAISED.by(.14, .02, 0), Ease.SNAP).hands(15, RAISED.by(.12, 0, 0), RAISED.by(.12, 0, 0), Ease.SMOOTH).hands(20, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_APEX, 0).arms(0, both(-.9, .8, 0), null).arms(8, both(-.7, .6, .1), Ease.SMOOTH).arms(12, arms(-1.1, -.4, 1.35, -.9, -.4, 1.5), Ease.DRIVE).arms(18, both(-1.0, -.4, 1.3), Ease.SMOOTH).arms(24, both(-.35, 0, .6), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(8, DOWN, DOWN, Ease.SMOOTH).hands(12, RAISED.by(.12, .04, 0), RAISED.by(.12, .04, 0), Ease.DRIVE).hands(18, RAISED.by(.12, .02, 0), RAISED.by(.12, .02, 0), Ease.SMOOTH).hands(24, LOW, LOW, Ease.SMOOTH);
        // Fingers to the temple, the other arm hugged round the ribs, until it comes; thrown open; and then, what's that?
        score(SHIFT_AWAKEN, 0).arms(0, arms(-1.4, .1, .3, -.5, .4, .05), null).arms(6, arms(-2.35, .1, .55, -.95, .75, 0), Ease.SMOOTH).arms(ShapeMotion.AWAKENED, arms(-2.35, .15, .5, -1.0, .85, 0), Ease.SMOOTH).arms(ShapeMotion.AWAKE_OPEN, both(-.4, 0, 1.3), Ease.SMOOTH)
                .arms(ShapeMotion.AWAKENED + 14, arms(-1.35, .3, .1, -.2, 0, .3), Ease.SMOOTH).arms(ShapeMotion.AWAKE_SETTLED, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(6, RAISED.by(-.02, .02, .06), CHEST.by(-.06, -.06, .02), Ease.SMOOTH).hands(ShapeMotion.AWAKENED, RAISED.by(-.04, .02, .08), CHEST.by(-.08, -.04, .02), Ease.SMOOTH).hands(ShapeMotion.AWAKE_OPEN, OPEN.by(.2, .02, 0), OPEN.by(.2, 0, 0), Ease.SMOOTH)
                .hands(ShapeMotion.AWAKENED + 14, LOOK, LOW, Ease.SMOOTH).hands(ShapeMotion.AWAKE_SETTLED, LOW, LOW, Ease.SMOOTH);

        // ---- Changeling
        score(SHIFT_PAW, 1).arms(0, arms(-1.75, -.3, .3, -.7, .3, .1), null).arms(1.5, arms(-1.4, .55, .05, -.55, .3, .1), Ease.SNAP).arms(4, arms(-1.0, .75, .05, -.4, .2, .1), Ease.SMOOTH).arms(9, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.1, .12, 0), LOW, null).hands(1.5, AHEAD.by(-.16, .04, -.08), LOW, Ease.SNAP).hands(4, CHEST.by(-.16, .06, -.06), LOW, Ease.SMOOTH).hands(9, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_RAKE, .5).arms(0, arms(-.5, .3, .1, -.2, .6, .1), null).arms(2, arms(.2, 0, .4, -2.0, -.3, .3), Ease.DRIVE).arms(5, arms(.1, 0, .35, -1.9, -.5, .5), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, LOW, HIP.by(-.1, -.06, 0), null).hands(2, GONE, OPEN.by(.02, .16, -.12), Ease.DRIVE).hands(5, GONE, RAISED.by(.08, .08, 0), Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_HOOF, 0).arms(0, both(-.9, .4, .2), null).arms(2, arms(.3, 0, .8, -.6, -.1, 1.1), Ease.DRIVE).arms(5, arms(.2, 0, .8, -.5, -.1, 1.0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, GONE, OPEN.by(.2, .02, 0), Ease.DRIVE).hands(5, LOW, OPEN.by(.2, -.04, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_TAIL, 0).arms(0, arms(-.9, 0, .3, -.5, 0, .8), null).arms(2, arms(-.75, 0, .2, .1, 0, 1.35), Ease.SNAP).arms(7, arms(-.75, 0, .2, .1, 0, 1.25), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, DOWN, LOW, null).hands(2, DOWN, WIDE, Ease.SNAP).hands(7, DOWN.by(0, .02, 0), WIDE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_BEAR, .4).arms(0, both(-2.6, -.1, .4), null).arms(1, both(-2.75, -.1, .4), Ease.SMOOTH).arms(3, arms(-1.15, .3, .08, -1.0, .35, .08), Ease.DRIVE).arms(7, both(-.6, .4, .08), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(0, .06, 0), RAISED.by(.02, .06, 0), null).hands(1, RAISED.by(.02, .1, .02), RAISED.by(.04, .1, .02), Ease.SMOOTH).hands(3, AHEAD.by(-.02, 0, -.14), AHEAD.by(0, -.03, -.12), Ease.DRIVE).hands(7, DOWN, DOWN, Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SHIFT_SMALL, 0).arms(0, both(-.8, .1, .1), null).arms(2, both(-1.1, .1, .08), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(2, DOWN.by(0, -.06, 0), DOWN.by(0, -.08, .02), Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        other(SHIFT_SMALL, SHIFT_SMALL_LEFT); other(SHIFT_SMALL, SHIFT_SMALL_RIGHT);
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, work(pose, age, ageInTicks));
        // Front legs, now: both of them together, one a little behind.
        if (pose == SHIFT_GALLOP) { main.xRot -= .75F * ShapeMotion.stride(age); off.xRot -= .75F * ShapeMotion.stride(age - .9F); }
        legs(model, pose, age, ageInTicks, main == model.rightArm);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double push = pose == SHIFT_GALLOP ? .12 * ShapeMotion.stride(main ? age : age - .9F) : work(pose, age, time) * (main ? .3 : -.3);
        (main ? h.main() : h.off()).by(0, push, pose == SHIFT_GALLOP ? -push * .8 : 0).apply(stack, side);
    }

    /** An arm that's thinking about something else. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case SHIFT_STUDY -> .04F * Mth.sin(time * .9F);
            case SHIFT_FIT -> .05F * Mth.sin(time * .7F) * (1 - Beats.between(age, 10, 16));
            case SHIFT_CLEVER -> age > 3 && age < 9 ? .06F * Mth.sin(time * 2.2F) : 0;
            case SHIFT_NIGHTMARE -> .04F * Mth.sin(time * 1.9F);
            case SHIFT_APEX -> age < 9 ? .05F * Mth.sin(time * 2.4F) : .02F * Mth.sin(time * .5F);
            case SHIFT_AWAKEN -> age < ShapeMotion.AWAKENED ? .05F * Beats.between(age, 0, ShapeMotion.AWAKENED) * Mth.sin(time * 2.6F) : 0;
            case SHIFT_CAT, SHIFT_BALL -> .14F * Mth.sin(time * .5F);
            case SHIFT_GALLOP -> 0;
            default -> .012F * Mth.sin(time * .2F);
        };
    }

    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time, boolean rightHanded) {
        ModelPart main = rightHanded ? model.rightLeg : model.leftLeg, off = rightHanded ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case SHIFT_LEAP -> { float up = Beats.move(age, 0, 2.5F, Ease.DRIVE), over = Beats.move(age, 6, 14, Ease.SMOOTH); main.xRot = Mth.lerp(over, .75F * up, -.7F); off.xRot = Mth.lerp(over, .55F * up, -.45F); }
            case SHIFT_CAT -> { main.xRot = -.75F + .2F * Mth.sin(time * .45F); off.xRot = -.35F + .2F * Mth.sin(time * .45F + 2); main.zRot = .16F; off.zRot = -.16F; }
            case SHIFT_GALLOP -> { main.xRot = .15F + .8F * ShapeMotion.stride(age); off.xRot = .15F + .8F * ShapeMotion.stride(age - .9F); }
            // Knees up to the chest, and then as far back as they'll go.
            case SHIFT_KICK -> { float out = Beats.move(age, .6F, 2, Ease.DRIVE) * (1 - Beats.move(age, 6, 13, Ease.SMOOTH)); main.xRot = Mth.lerp(out, -.9F * (1 - Beats.move(age, 6, 13, Ease.SMOOTH)), 1.5F); off.xRot = Mth.lerp(out, -.8F * (1 - Beats.move(age, 6, 13, Ease.SMOOTH)), 1.38F); }
            case SHIFT_FLAP, SHIFT_REEL -> { main.xRot = .5F + .1F * Mth.sin(time * .3F); off.xRot = .32F + .1F * Mth.sin(time * .3F + 1); }
            case SHIFT_ROLL -> { main.xRot = off.xRot = -1.9F; }
            case SHIFT_BALL -> { main.xRot = -.6F + .3F * Mth.sin(time * .5F); off.xRot = -.6F - .3F * Mth.sin(time * .5F); main.zRot = .3F; off.zRot = -.3F; }
            case SHIFT_DIVE -> { main.xRot = .25F; off.xRot = .1F; }
            case SHIFT_HOOF -> main.xRot = age < .9F ? Mth.lerp(Beats.move(age, 0, .9F, Ease.SMOOTH), main.xRot, -.95F) : Mth.lerp(Beats.move(age, 5, 12, Ease.SMOOTH), Mth.lerp(Beats.move(age, .9F, 2, Ease.DRIVE), -.95F, -1.65F), 0);
            default -> { return; }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
