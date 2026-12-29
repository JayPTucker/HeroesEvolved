package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;

/**
 * How somebody moves who measures twice. Four families: <b>the measure</b>, one eye shut and a thumb up at arm's length, side on, and all
 * the rest of them waiting; <b>the fit</b>, both hands bring it in, and it's a hip that pushes it home; <b>the wind</b>, one arm goes round
 * like a handle with the whole of that shoulder in it; and <b>the step back</b>, one foot back, hands on hips, and their head goes over to
 * one side. They never wave at anything: the hands always have something in them. The arms are {@code client/AssemblyPoses}'s, on these
 * beats; the ticks are {@link AssemblyGeometry}'s, {@link ToolboxStyle}'s and {@link BigMachine}'s.
 */
public final class AssemblyMotion {
    /** The awakening: squatting lower over a shape it can't yet hold, for its charge (in ticks); up with it by the next, and having a look by the last. */
    public static final int AWAKENED = 50;
    public static final float AWAKE_RISEN = AWAKENED + 6, AWAKE_CHECKED = AWAKENED + 16;
    /** The thumb's up by here. The piece is out of their hands, and up. A machine's been brought in, and then the hip goes. */
    public static final float SQUINTS = 3, UP = 5, IN = 3, HOME = 5.5F;
    /** A handle goes round once in this many ticks, and once in this many when there's no more wind to put in it (after {@link #TIGHT}). */
    public static final float CRANK = 7, HARD = 18, TIGHT = AssemblyMoves.WINDS * 2 + 1;
    /** The hands' beats when there are several: a wall, the other, and the roof on; up, along, and pushed; four plates, one after another. */
    public static final float WALL = 2, OTHER = 5.5F, LID = 9, DRAWN_ROUND = 7, PUSHED = 9;
    /** A leg at a time, in the Big Machine, and how far they go over. */
    public static final float STOMP = 16;
    /** In mid-air by here, and down on it by here (a Big Machine's leap; there's no telling quite when the ground is). */
    public static final float ABOVE = 5, DOWN = 17;
    /** Hammer up, and hammer down, in the hoist's own ticks. */
    public static final float HAUL = AssemblyUltimates.GrandDesign.PARTS, FALLS = AssemblyUltimates.GrandDesign.IMPACT - AssemblyUltimates.GrandDesign.SWING;

    private AssemblyMotion() {}

    private static final Map<ArmPose, Beats> BODIES = new EnumMap<>(ArmPose.class);

    /** Square on to it, one foot a bit behind. Where everything comes back to. */
    private static final BodyPose EASY = BodyPose.torso(1, -5, 0).hips(-.2, -.3).stand(1.4, -1.6, 1.4, 1.8).head(2, .3);
    /** The step back: having a look at it. And when it was only small. */
    private static final BodyPose LOOK = BodyPose.torso(-8, 15, -8).hips(-.8, -1.7).stand(1.4, -5.6, 1.7, 3.3).head(6, .4);
    private static final BodyPose GLANCE = BodyPose.torso(-4, 9, -5).hips(-.5, -.9).stand(1.4, -3.6, 1.5, 2.4).head(4, .4);
    /** One eye shut, and the thumb up. */
    private static final BodyPose THUMB = BodyPose.torso(-5, 40, -6).hips(.2, -1.5).stand(.6, -6, 1.5, 4.2).head(7, .1).aim(1, 0);
    /** All of it behind one shoulder and wound. */
    private static final BodyPose DRAWN = BodyPose.torso(-13, -46, -9).hips(-.5, -1.9).stand(1.3, 6.2, 1, -6.2).head(-2, .05).aim(0, 1);
    private static final BodyPose CRANKING = BodyPose.torso(12, 22, 4).hips(.5, .2).stand(1.5, -5, 1.8, 4.8).head(-2, .2);
    private static final BodyPose AT_THE_BOARD = BodyPose.torso(22, 12, 0).hips(0, 1.4).head(-16, .1), AT_THE_WHEEL = BodyPose.torso(-4, 26, 3).hips(.3, -.4).head(-2, .1), ROLLING = BodyPose.torso(9, 0, 0).hips(0, .6).head(-9, .1);
    private static final BodyPose BIG = BodyPose.torso(6, 0, 0).stand(2.8, -1, 2.8, 1).head(-3, .1);

    private static void body(ArmPose pose, Beats beats) { BODIES.put(pose, beats); }

    static {
        // ---- The measure
        body(MATTER_MEASURE, Beats.from(BodyPose.torso(4, 12, 0).hips(0, -.3).stand(1.2, -2.5, 1.4, 2.4).head(2, .2)).to(SQUINTS, THUMB, Ease.SMOOTH));
        body(MATTER_POINTS, Beats.from(THUMB).to(SQUINTS, BodyPose.torso(9, 30, 4).hips(.2, .9).stand(.8, -5.8, 1.2, 5).head(-3, .1).aim(1, 0), Ease.SMOOTH));
        // One foot in front of the other: it's this many.
        body(MATTER_LINE, Beats.from(BodyPose.torso(14, 6, 3).hips(0, .2).stand(.6, -3, .6, 3).head(4, .3)).to(4, BodyPose.torso(7, 22, 3).hips(.1, .9).stand(-.6, -6.6, -.6, 6.4).head(-1, .1).aim(1, 0), Ease.SMOOTH));
        // There was one of them coming, and now there isn't.
        body(MATTER_SEEN, Beats.from(BodyPose.torso(-4, -12, -4).hips(-.6, -.4).stand(1.2, -2, 1.8, 4).head(2, .1)).to(2, BodyPose.torso(-14, -34, -11).hips(-1.9, -1.4).stand(1.2, -2.4, 2.6, 5.6).head(3, .1), Ease.SNAP).hold(7).to(14, EASY, Ease.SMOOTH));
        body(MATTER_LOOK_THERE, Beats.from(BodyPose.torso(-2, -16, -4).hips(-.2, -.7).stand(1.2, -3, 1.4, 3).head(6, .2)).hold(1).to(3, BodyPose.torso(10, 34, 6).hips(.3, 1.6).stand(1, -6.5, 1.2, 5).head(-3, .1).aim(1, 0), Ease.SNAP).hold(7).to(14, GLANCE, Ease.SMOOTH));
        // Walked round by its edge.
        body(MATTER_TURN, Beats.from(BodyPose.torso(12, -34, -4).hips(-1.2, 1).stand(1.3, 3.4, 1.2, -5.2).head(-6, .1)).to(5, BodyPose.torso(10, 32, 5).hips(1.4, 1).stand(1.2, -6, 1.4, 4).head(-6, .1), Ease.DRIVE).to(12, GLANCE, Ease.SMOOTH));

        // ---- The fit
        // Under it with both hands, and up.
        body(MATTER_PLATE, Beats.from(BodyPose.torso(32, 0, 0).hips(0, -1.7).stand(3, -2.5, 3, 3).head(-18, .2)).hold(1).to(UP, BodyPose.torso(-9, 4, 0).hips(0, .3).lift(.4).stand(1.6, -2, 1.6, 2.4).head(-12, .1), Ease.DRIVE).hold(7).to(14, GLANCE, Ease.SMOOTH));
        // Away from them, flat, like a tablecloth.
        body(MATTER_LAY, Beats.from(BodyPose.torso(8, 0, 0).hips(0, -1).stand(1.4, -4, 1.4, 3).head(4, .2)).to(4, BodyPose.torso(36, 6, 0).hips(0, 1.6).stand(1.3, -7, 1.4, 5.6).head(-6, .2), Ease.DRIVE).hold(7).to(14, EASY, Ease.SMOOTH));
        // It's only small. It goes just there. Don't touch it.
        body(MATTER_PUT, Beats.from(BodyPose.torso(10, 14, 4).hips(.1, .2).stand(1.1, -4, 1.3, 3.4).head(0, .2)).to(3, BodyPose.torso(22, 28, 9).hips(.2, 1.1).stand(1, -6, 1.4, 4.8).head(-6, .15), Ease.SMOOTH).hold(5).to(8, BodyPose.torso(4, 14, 1).hips(0, -.6).stand(1.1, -5.4, 1.4, 3.4).head(6, .3), Ease.SNAP).to(14, GLANCE, Ease.SMOOTH));
        // Right down by their feet, and patted.
        body(MATTER_SET, Beats.from(BodyPose.torso(30, 4, 3).hips(0, -1.4).stand(2.8, -3.2, 2.8, 3.6).head(4, .3)).to(3, BodyPose.torso(56, 14, 9).hips(0, -2.1).stand(3.6, -4.4, 3.4, 4.6).head(6, .3), Ease.DRIVE).hold(9).to(14, EASY, Ease.SMOOTH));
        // In with both hands; a hip; clack. And then they have a look at it.
        body(MATTER_LOCK, Beats.from(BodyPose.torso(10, -8, 0).hips(0, .8).stand(1.2, -5, 1.2, 4).head(-3, .1)).to(IN, BodyPose.torso(2, -26, -9).hips(-1.6, -1.2).stand(1.2, -3, 2.6, 4).head(2, .1), Ease.SMOOTH)
                .to(HOME, BodyPose.torso(10, 46, 17).hips(3.2, 1.4).stand(3, -4.4, .8, 5).head(-4, .1), Ease.SNAP).hold(9).to(14, LOOK, Ease.SMOOTH).hold(21).to(28, EASY, Ease.SMOOTH));
        // Let go of it, and it stays there. Hands off slowly.
        body(MATTER_HANG, Beats.from(BodyPose.torso(-2, 22, 5).hips(.2, .8).stand(.9, -4, .9, 3).head(-7, .1)).hold(2).to(4, BodyPose.torso(-6, 26, 6).hips(.2, 1).lift(.6).stand(.8, -4, .8, 3).head(-8, .1), Ease.SMOOTH).to(9, BodyPose.torso(-10, 10, -5).hips(-.3, -1.1).stand(1.2, -4.4, 1.5, 3).head(2, .2), Ease.SMOOTH).to(14, EASY, Ease.SMOOTH));
        // Two feet on it before it's there.
        body(MATTER_UNDERFOOT, Beats.from(BodyPose.torso(20, 0, 0).hips(0, -.8).stand(1.4, -1, 1.4, 1).head(6, .1)).to(2.5F, BodyPose.torso(-5, 0, 0).stand(2, -1.6, 2, 1.6).head(10, .1), Ease.SNAP).to(5.5F, BodyPose.torso(19, 0, 0).hips(0, -1).stand(2.8, -2.2, 2.8, 2.6).head(-6, .2), Ease.SMOOTH).to(14, EASY, Ease.SMOOTH));
        body(MATTER_STEP, Beats.from(BodyPose.torso(26, 26, 7).hips(0, 1.6).stand(1, -7, 1.2, 5).head(-8, .1)).hold(1).to(4, BodyPose.torso(4, -12, -3).hips(0, 1.8).lift(.5).stand(1, -3, 1, 4).head(-8, .1), Ease.SNAP).to(14, EASY, Ease.SMOOTH));
        // Across, and there's a shoulder against the back of it.
        body(MATTER_SLAM, Beats.from(BodyPose.torso(8, -30, -8).hips(-.8, -1).stand(1.2, -3, 1.6, 4).head(-4, .05)).to(2, BodyPose.torso(20, 60, 14).hips(1.7, 2).stand(1, -6.6, 1.6, 6.6).head(-8, .05), Ease.DRIVE).to(4, BodyPose.torso(14, 56, 9).hips(1.2, .6).stand(1.2, -6, 1.8, 6.6).head(-6, .05), Ease.SNAP).hold(8).to(14, EASY, Ease.SMOOTH));
        // Along the floor, off one knee.
        body(MATTER_UNDER, Beats.from(BodyPose.torso(26, -22, -10).hips(-.4, -1).stand(1.6, -4, 2.2, 5.4).head(-10, .1)).to(2.5F, BodyPose.torso(48, 34, 16).hips(0, 1.2).stand(1.4, -8, 2, 7.4).head(-22, .1), Ease.SNAP).hold(5).to(9, BodyPose.torso(8, 6, -3).hips(-.4, -1.2).stand(1.4, -5, 1.8, 4).head(0, .2), Ease.SMOOTH).to(14, EASY, Ease.SMOOTH));
        // There. Good. Stay.
        body(MATTER_SHOULDER, Beats.from(BodyPose.torso(3, 10, 2).stand(1.4, -2, 1.4, 2).head(2, .3)).to(3, BodyPose.torso(-3, -16, -7).hips(-.6, -.5).stand(1.3, -2, 1.8, 2.6).head(4, .5), Ease.SMOOTH).hold(9).to(14, EASY, Ease.SMOOTH));

        // ---- The throw
        // Off the back of the hand: they start round it, and come undone.
        body(MATTER_DISC, Beats.from(BodyPose.torso(12, 64, 9).hips(.8, -.4).stand(.8, -6.6, 1, 5).head(-5, .05)).to(2, BodyPose.torso(3, 4, -4).hips(.2, 1.8).stand(.9, -7, 1.2, 5.6).head(-4, .05), Ease.DRIVE).to(5, BodyPose.torso(-2, -24, -8).hips(-.3, 1.4).stand(1, -6.6, 1.4, 5.4).head(-2, .05), Ease.SMOOTH).to(14, EASY, Ease.SMOOTH));
        body(MATTER_LONG, Beats.from(BodyPose.torso(-15, -46, -10).hips(-.6, -1.6).stand(1.3, 5.6, 1, -6.4).head(-2, .05)).to(1.8F, BodyPose.torso(20, 40, 8).hips(.6, 2.5).stand(1.3, 4, 1, -8).head(-8, .05).aim(1, 0), Ease.DRIVE).to(5, BodyPose.torso(34, 54, 13).hips(.7, 2.2).stand(1.3, 4.4, 1, -8).head(-14, .1), Ease.SMOOTH).to(8, BodyPose.torso(26, 44, 10).hips(.5, 1.6).stand(1.3, 3, 1.1, -7).head(-10, .1), Ease.SMOOTH).to(16, EASY, Ease.SMOOTH));
        // One, two, three, at nobody's feet but somebody's head.
        body(MATTER_THREE, Beats.from(BodyPose.torso(34, 14, 4).hips(0, -1).stand(1, 1, 1, 3).head(16, .2)).hold(6).to(14, BodyPose.torso(8, 0, 0).head(4, .2), Ease.SMOOTH));
        // It happened to be in the way.
        body(MATTER_PARRY, Beats.from(BodyPose.torso(-4, -14, -5).hips(-.4, -.6).stand(1.2, -4, 1.4, 4).head(2, .1)).to(1.3F, BodyPose.torso(8, 42, 11).hips(.8, 1).stand(1, -5.8, 1.4, 5.2).head(-3, .05), Ease.SNAP).to(3, BodyPose.torso(-3, 32, 6).hips(.4, -.7).stand(1, -5.4, 1.5, 5.4).head(0, .05), Ease.SNAP).hold(6).to(12, EASY, Ease.SMOOTH));
        // All five, up and across, the way anybody shows you a good hand.
        body(MATTER_FAN, Beats.from(BodyPose.torso(20, 48, 9).hips(.5, -.4).stand(1, -5.6, 1.2, 4.6).head(-6, .05)).to(2, BodyPose.torso(-10, -6, -7).hips(-.2, .8).lift(.3).stand(1.2, -6, 1.5, 4.6).head(-1, .05), Ease.SNAP).hold(5).to(14, EASY, Ease.SMOOTH));
        // It's big. It takes them round with it.
        body(MATTER_BIG_DISC, Beats.from(BodyPose.torso(18, 76, 12).hips(1.2, -.8).stand(.6, -7.4, 1, 5.6).head(-6, .05)).to(2.4F, BodyPose.torso(6, -20, -7).hips(0, 1.8).stand(1, -7, 1.4, 6).head(-4, .05), Ease.DRIVE).to(6, BodyPose.torso(13, -62, -15).hips(-1.7, 1.2).stand(1.4, -5, 2, 6).head(-6, .05), Ease.SMOOTH).hold(8).to(16, EASY, Ease.SMOOTH));
        body(MATTER_DRAWN, Beats.from(BodyPose.torso(2, 6, 0).stand(1.2, 2, 1, -3).head(0, .1)).to(5, DRAWN, Ease.SMOOTH));
        // Both hands off it at once, and well back.
        body(MATTER_LET_GO, Beats.from(BodyPose.torso(20, 10, 2).hips(.2, 1.4).stand(1.4, -6, 1.5, 5).head(-8, .1)).to(2.5F, BodyPose.torso(-13, 0, -3).hips(-.2, -2).stand(1.6, -6.6, 1.8, 1.8).head(6, .1), Ease.SNAP).hold(6).to(14, GLANCE, Ease.SMOOTH));
        // Off the back foot, and along the floor.
        body(MATTER_BOWL, Beats.from(BodyPose.torso(42, 6, 6).hips(0, 1.2).stand(1.5, 7, 1.2, -7).head(-22, .1)).to(3, BodyPose.torso(33, 36, 9).hips(.2, 2.6).stand(1.5, 7.4, 1.2, -7.6).head(-20, .1), Ease.DRIVE).to(6, BodyPose.torso(18, 32, 6).hips(.2, 2).stand(1.3, 5, 1.2, -6).head(-10, .1), Ease.SMOOTH).to(12, EASY, Ease.SMOOTH));
        // A flick of the foot, and they're leaning well back from whoever's toes they were.
        body(MATTER_TOES, Beats.from(BodyPose.torso(8, -10, 0).hips(0, -.6).stand(1, 2, 1.4, .6).head(6, .1)).to(2, BodyPose.torso(-17, 10, -5).hips(0, -1.4).stand(0, 0, 1.6, 1.6).head(10, .1), Ease.SNAP).hold(4).to(12, EASY, Ease.SMOOTH));

        // ---- The wind
        body(MATTER_WIND, Beats.from(BodyPose.torso(4, 10, 0).stand(1.3, -3, 1.5, 3).head(0, .2)).to(4, CRANKING, Ease.SMOOTH));
        // Off it, knees in.
        body(MATTER_BOUNCED, Beats.from(BodyPose.torso(26, 0, 0).hips(0, -1).head(-12, .1)).to(3, BodyPose.torso(-8, 0, 0).hips(0, .4).head(-16, .1), Ease.SNAP).to(8, BodyPose.torso(12, 0, 0).hips(0, -.4).head(-6, .1), Ease.SMOOTH).to(14, BodyPose.torso(5, 0, 0).head(2, .1), Ease.SMOOTH));
        // One stride, and there's a spring in it.
        body(MATTER_BOUND, Beats.from(BodyPose.torso(16, 28, 6).hips(0, .6).head(-16, .05)).to(2, BodyPose.torso(-2, -22, -4).hips(0, 1.8).head(-16, .05), Ease.SNAP).to(12, BodyPose.torso(5, -16, -3).hips(0, 1.4).head(-8, .1), Ease.SMOOTH).to(20, BodyPose.torso(9, 0, 0).head(-4, .1), Ease.SMOOTH));
        body(MATTER_SHOVE, Beats.from(BodyPose.torso(8, 0, 0).hips(0, -.8).stand(1, -4, 1, 4).head(-6, .1).aim(1, 1)).to(2.5F, BodyPose.torso(25, 4, 0).hips(0, 2.5).stand(1.2, -7.4, 1.2, 6.4).head(-17, .1).aim(1, 1), Ease.DRIVE).hold(5).to(12, EASY, Ease.SMOOTH));
        // Hand over hand, and it comes up.
        body(MATTER_RAISES, Beats.from(BodyPose.torso(34, 24, 5).hips(0, .6).stand(1.8, -5.6, 1.8, 4.6).head(-22, .1)).to(4, BodyPose.torso(6, -22, -6).hips(-.4, -1.4).stand(2, -5.4, 2, 4.8).head(-16, .1), Ease.DRIVE).to(8, BodyPose.torso(-4, 22, 6).hips(.4, -1.8).stand(2, -5.4, 2, 4.8).head(-20, .1), Ease.DRIVE)
                .to(12, BodyPose.torso(-15, 0, 0).hips(0, -1.2).stand(1.8, -5.6, 1.8, 3.6).head(-20, .1), Ease.DRIVE).to(18, EASY, Ease.SMOOTH));
        // Shaken open, all the way out in front of them; then looked along.
        body(MATTER_UNFOLDS, Beats.from(BodyPose.torso(14, -8, 0).hips(0, -1).stand(1.6, -3, 1.6, 3).head(2, .1)).to(3, BodyPose.torso(-17, 0, 0).hips(0, -1.2).lift(.4).stand(1.4, -5, 1.5, 3).head(-6, .1), Ease.SMOOTH).to(5.5F, BodyPose.torso(33, 0, 0).hips(0, 2).stand(1.6, -7.4, 1.6, 6).head(-20, .1), Ease.DRIVE).hold(9)
                .to(14, BodyPose.torso(20, 24, 8).hips(.8, 1).stand(1.4, -6.6, 1.8, 5.2).head(-12, .1), Ease.SMOOTH).to(22, EASY, Ease.SMOOTH));
        // Up on its end, and then the handle.
        body(MATTER_BALLISTA, Beats.from(BodyPose.torso(48, 0, 0).hips(0, -1.8).stand(3.4, -3, 3.4, 4).head(-24, .2)).to(5, BodyPose.torso(-6, 0, 0).hips(0, .2).stand(2, -4, 2, 3.4).head(-8, .1), Ease.DRIVE).to(8, CRANKING, Ease.SMOOTH).hold(16).to(20, GLANCE, Ease.SMOOTH));

        // ---- On wheels
        body(MATTER_RIDE, Beats.from(BodyPose.torso(16, 10, 0).hips(0, -.6).head(-8, .1)).to(4, AT_THE_WHEEL, Ease.SMOOTH));
        body(MATTER_CART, Beats.from(BodyPose.torso(4, -8, 0).hips(0, -.6).head(0, .1)).to(4, AT_THE_BOARD, Ease.SMOOTH));
        body(MATTER_SKATES, Beats.from(BodyPose.torso(22, 14, 3).hips(0, 1).head(-14, .1)).to(3, ROLLING, Ease.SMOOTH));
        // Right down over it, and up as it gets going.
        body(MATTER_ROLLS_IN, Beats.from(BodyPose.torso(-10, 0, 0).head(16, .1)).to(4, BodyPose.torso(16, 0, 0).hips(0, -.6).head(6, .1), Ease.SMOOTH).to(12, BodyPose.torso(26, 18, 4).hips(0, -1.2).stand(2.4, -5, 2.4, 5).head(-14, .1), Ease.SMOOTH).to(30, BodyPose.torso(8, 10, 2).stand(1.4, -4, 1.4, 4).head(-4, .1), Ease.SMOOTH));

        // ---- What's for other people
        body(MATTER_HANDS_OVER, Beats.from(BodyPose.torso(-2, 0, 0).hips(0, -.6).stand(1.4, -3, 1.4, 2.4).head(6, .1)).to(4, BodyPose.torso(22, 0, 0).hips(0, 1.5).stand(1.2, -6, 1.2, 4.8).head(-8, .1), Ease.SMOOTH).hold(8).to(14, GLANCE, Ease.SMOOTH));
        // Folded, folded again, and patted.
        body(MATTER_POCKET, Beats.from(BodyPose.torso(17, 0, 0).hips(0, .2).stand(1.4, -2, 1.4, 2).head(16, .3)).to(3, BodyPose.torso(20, 10, 0).hips(0, .2).stand(1.4, -2, 1.4, 2).head(16, .3), Ease.SMOOTH).to(6, BodyPose.torso(20, -10, 0).hips(0, .2).stand(1.4, -2, 1.4, 2).head(16, .3), Ease.SMOOTH)
                .to(9, BodyPose.torso(2, -16, 9).hips(1.2, 0).stand(2, -1.6, .8, 2).head(6, .4), Ease.SNAP).hold(12).to(16, EASY, Ease.SMOOTH));
        // Held out at both ends, and looked over; and then it all goes up at once.
        body(MATTER_DRAWINGS, Beats.from(BodyPose.torso(16, 0, 0).stand(1.4, -2, 1.4, 2).head(10, .2)).to(4, BodyPose.torso(-7, 0, -6).hips(-.6, -1.2).stand(1.4, -4.6, 1.7, 3).head(8, .2), Ease.SNAP).hold(9).to(13, BodyPose.torso(-6, 0, 7).hips(.6, -1.1).stand(1.4, -4.6, 1.7, 3).head(10, .2), Ease.SMOOTH).hold(17)
                .to(20, BodyPose.torso(12, 0, 0).hips(0, .8).stand(1.4, -4.6, 1.5, 3.4).head(-8, .1), Ease.SNAP).to(26, LOOK, Ease.SMOOTH));
        // This wall, that wall, and the roof.
        body(MATTER_HUT, Beats.from(BodyPose.torso(14, 26, 4).hips(.2, 0).stand(1.8, -3, 1.8, 3).head(2, .1)).to(WALL, BodyPose.torso(20, 34, 12).hips(1.6, 0).stand(2.4, -2.6, 2, 3).head(2, .1), Ease.SNAP).hold(3).to(OTHER, BodyPose.torso(20, -34, -12).hips(-1.6, 0).stand(2, -2.6, 2.4, 3).head(2, .1), Ease.SNAP).hold(6.5F)
                .to(LID, BodyPose.torso(-10, 0, 0).lift(.5).stand(1.8, -2.6, 1.8, 2.6).head(-14, .1), Ease.SNAP).hold(13).to(20, EASY, Ease.SMOOTH));
        // Down low, arms out for them, and up with it.
        body(MATTER_CRADLE, Beats.from(BodyPose.torso(20, 0, 0).hips(0, 1.6).stand(1.2, -7, 1.2, 5.6).head(-22, .1)).to(4, BodyPose.torso(42, 0, 0).hips(0, -1.8).stand(3.6, -4, 3.6, 4.4).head(-34, .1), Ease.DRIVE).hold(8).to(12, BodyPose.torso(-12, 0, 0).hips(0, .4).lift(.4).stand(2, -3, 2, 3).head(-18, .1), Ease.SNAP).to(18, EASY, Ease.SMOOTH));
        // Up, along, and down with one finger; and then a palm in the middle of it.
        body(MATTER_DOORWAY, Beats.from(BodyPose.torso(14, 22, 5).hips(0, .4).stand(1, -5, 1.3, 4.4).head(0, .1)).to(2.5F, BodyPose.torso(-4, 18, 4).hips(.3, .6).stand(1, -5, 1.3, 4.4).head(-6, .1), Ease.SMOOTH).to(5, BodyPose.torso(-2, -8, -5).hips(-.8, .4).stand(1.2, -5, 1.5, 4.4).head(-5, .1), Ease.SMOOTH)
                .to(DRAWN_ROUND, BodyPose.torso(10, -14, -5).hips(-.4, -.6).stand(1.2, -5, 1.4, 4.4).head(0, .1), Ease.SMOOTH).to(PUSHED, BodyPose.torso(17, 32, 6).hips(.2, 2.2).stand(1, -7, 1.2, 6).head(-10, .05).aim(1, 0), Ease.DRIVE).to(14, GLANCE, Ease.SMOOTH));
        // One, two, three, four, and you're done.
        body(MATTER_PLATES_ON, Beats.from(BodyPose.torso(6, -8, 0).hips(0, -.4).stand(1.4, -4, 1.4, 3.4).head(-2, .1)).to(2, BodyPose.torso(13, 0, 0).hips(0, 1).stand(1.4, -5, 1.4, 4.4).head(-5, .1), Ease.SMOOTH).hold(10).to(16, GLANCE, Ease.SMOOTH));
        // Up to one eye, and turned.
        body(MATTER_KALEIDO, Beats.from(BodyPose.torso(4, 24, 0).hips(0, -.4).stand(1, -4, 1.3, 3.4).head(3, .1)).to(3, BodyPose.torso(-3, 36, -8).hips(-.2, -1.2).stand(.9, -5.6, 1.5, 4).head(4, .1), Ease.SMOOTH).hold(9).to(14, EASY, Ease.SMOOTH));

        // ---- The Big Machine
        float clack = BigMachine.BUILDS;
        body(MATTER_GATHERS, Beats.from(BodyPose.torso(-10, 0, 0).stand(1.6, -1, 1.6, 1).head(-8, .1)).to(clack - 5, BodyPose.torso(30, 0, 0).hips(0, -1).stand(2.4, -1.4, 2.4, 1.6).head(6, .1), Ease.SMOOTH).to(clack - 2, BodyPose.torso(34, 0, 0).hips(0, -1.2).stand(2.4, -1.4, 2.4, 1.6).head(8, .1), Ease.SMOOTH)
                .to(clack, BodyPose.torso(-8, 0, 0).hips(0, .3).stand(4, -1.4, 4, 1.4).head(-10, .1), Ease.SNAP).to(clack + 8, BIG, Ease.SMOOTH));
        float lands = BigMachine.SWING_LANDS;
        body(MATTER_FIST_RIGHT, Beats.from(BodyPose.torso(-2, -38, -8).hips(-1, -1).stand(2.4, -2.4, 2.6, 3).head(-2, .05)).to(1.6F, BodyPose.torso(-8, -54, -12).hips(-1.4, -1.4).stand(2.4, -2.4, 2.6, 3).head(0, .05), Ease.SMOOTH).to(lands, BodyPose.torso(20, 52, 13).hips(1.2, 2.6).stand(2, -7, 2.4, 6).head(-9, .05).aim(1, 0), Ease.DRIVE)
                .to(lands + 3, BodyPose.torso(26, 62, 17).hips(1.6, 2.4).stand(2, -7, 2.4, 6).head(-10, .05), Ease.SMOOTH).to(14, BIG, Ease.SMOOTH));
        body(MATTER_BIG_LEAP, Beats.from(BodyPose.torso(30, 0, 0).hips(0, -1.8).stand(4, -2, 4, 2.4).head(-20, .1)).to(2, BodyPose.torso(-14, 0, 0).head(-20, .1), Ease.SNAP).hold(DOWN - 6).to(DOWN - 2.5F, BodyPose.torso(-20, 0, 0).head(10, .1), Ease.SMOOTH).to(DOWN, BodyPose.torso(48, 0, 0).hips(0, -1.4).stand(4.6, -3.4, 4.6, 4).head(-26, .1), Ease.DRIVE).hold(DOWN + 4).to(26, BIG, Ease.SMOOTH));
        body(MATTER_BIG_CHARGE, Beats.from(BodyPose.torso(20, 30, 6).hips(.6, 1).head(-14, .05)).to(2, BodyPose.torso(26, 62, 13).hips(1.8, 2.2).head(-16, .05), Ease.SNAP).hold(BigMachine.CHARGE).to(BigMachine.CHARGE + 6, BIG, Ease.SMOOTH));
        body(MATTER_BIG_VOLLEY, Beats.from(BodyPose.torso(4, 0, 0).stand(3, -2, 3, 2).head(-2, .05)).to(3, BodyPose.torso(-5, 0, 0).hips(0, -1).stand(3.6, -4, 3.6, 4).head(2, .05).aim(1, 1), Ease.SNAP).hold(22).to(26, BIG, Ease.SMOOTH));
        body(MATTER_BIG_WALK, Beats.from(BIG));
        // It isn't there any more, and nor's their dignity. These are their own hands.
        body(MATTER_FALLS_APART, Beats.from(BodyPose.torso(-8, 0, 0).stand(3.4, -1, 3.4, 1).head(-6, .1)).to(4, BodyPose.torso(30, 8, 5).hips(0, -1.4).stand(2.4, -2.4, 2.6, 3).head(12, .2), Ease.DRIVE).to(10, BodyPose.torso(17, 0, -3).hips(0, -.6).stand(1.8, -1.6, 1.8, 2).head(18, .4), Ease.SMOOTH).hold(18)
                .to(22, BodyPose.torso(14, 0, 4).hips(.2, -.4).stand(1.8, -1.6, 1.8, 2).head(18, .4), Ease.SMOOTH).hold(26).to(34, EASY, Ease.SMOOTH));

        // ---- Toolbox
        float hit = ToolboxStyle.HAMMERS;
        // From the elbow, and it's done this before.
        body(MATTER_HAMMER, Beats.from(BodyPose.torso(-5, -16, -5).hips(-.3, -.6).stand(1.1, -4.6, 1.3, 4).head(-1, .05)).hold(1).to(hit, BodyPose.torso(17, 24, 8).hips(.4, 1.5).stand(1, -6, 1.2, 5).head(-8, .05), Ease.DRIVE).to(hit + 1.5F, BodyPose.torso(11, 20, 6).hips(.3, 1).stand(1, -6, 1.2, 5).head(-6, .05), Ease.SNAP).to(10, EASY, Ease.SMOOTH));
        // Across, and back: all of it's the hips.
        body(MATTER_SAW, Beats.from(BodyPose.torso(10, -36, -5).hips(-1.6, .6).stand(1.6, -4.4, 2, 4.4).head(-5, .05)).to(ToolboxStyle.SAWS + .8F, BodyPose.torso(15, 38, 7).hips(1.6, 1.4).stand(1.6, -5, 2, 4.8).head(-7, .05), Ease.DRIVE).hold(3.5F).to(ToolboxStyle.SAWS_BACK + 1.4F, BodyPose.torso(12, -34, -5).hips(-1.6, 1.2).stand(1.6, -5, 2, 4.8).head(-6, .05), Ease.DRIVE).to(12, EASY, Ease.SMOOTH));
        // Down to it, and over it goes.
        body(MATTER_SPANNER, Beats.from(BodyPose.torso(40, 24, 9).hips(0, -.8).stand(2.4, -6, 2.4, 5).head(-16, .1)).to(2, BodyPose.torso(60, 26, 13).hips(.3, -1).stand(2.8, -6.6, 2.6, 5.6).head(-26, .1), Ease.DRIVE).hold(ToolboxStyle.TURNS - 1).to(ToolboxStyle.TURNS + 2, BodyPose.torso(34, -40, -19).hips(-2, -2).stand(2.6, -6.4, 3, 5.4).head(-14, .1), Ease.DRIVE).hold(9).to(15, EASY, Ease.SMOOTH));
        // Flat on their back. Nothing to see here.
        body(MATTER_CREEPER, Beats.from(BodyPose.torso(12, 0, 0).head(10, .05)).hold(ToolboxStyle.UNDER_TICKS).to(14, BodyPose.torso(20, 0, 0).hips(0, -.8).stand(2, -3, 2, 3).head(-6, .1), Ease.SMOOTH));
        // It opened beside them, and they've been moved.
        body(MATTER_SLIDING_DOOR, Beats.from(BodyPose.torso(-2, -20, -9).hips(-1.6, 0).stand(1, -1, 2.8, 1.4).head(2, .1)).to(4, BodyPose.torso(-7, -12, 5).hips(.6, -.8).stand(2.2, -1.4, 1.6, 2).head(4, .1), Ease.SMOOTH).hold(7).to(13, EASY, Ease.SMOOTH));
        // A heel on it; wait for it; and then the big one.
        float back = ToolboxStyle.COMES_DOWN - 3;
        body(MATTER_JACK, Beats.from(BodyPose.torso(-6, 0, 0).hips(0, -1).stand(1, -4, 1.4, 2.4).head(6, .1)).to(1.5F, BodyPose.torso(10, 0, 0).hips(0, .4).stand(1, -6, 1.4, 3).head(-2, .1), Ease.SNAP).to(back, BodyPose.torso(-26, -20, -4).hips(-.2, -2).lift(.6).stand(1.6, -6.4, 1.6, 4).head(-16, .1), Ease.SMOOTH)
                .to(ToolboxStyle.COMES_DOWN, BodyPose.torso(38, 24, 8).hips(.3, 2.8).stand(1.6, -8, 1.6, 6.4).head(-22, .1), Ease.DRIVE).to(ToolboxStyle.COMES_DOWN + 3, BodyPose.torso(48, 28, 10).hips(.3, 2.4).stand(1.6, -8, 1.6, 6.4).head(-26, .1), Ease.SMOOTH).hold(17).to(24, EASY, Ease.SMOOTH));
        // Both pockets, inside out.
        body(MATTER_NOTHING, Beats.from(BodyPose.torso(8, 0, 0).stand(1.6, -1.4, 1.6, 1.6).head(14, .3)).to(3.5F, BodyPose.torso(-4, 0, 0).hips(0, -.4).lift(.3).stand(1.8, -1.4, 1.8, 1.6).head(4, .2), Ease.SNAP).hold(12).to(18, EASY, Ease.SMOOTH));

        // ---- The supers
        // Both hands round them, like a picture; and closer.
        body(MATTER_FRAMES, Beats.from(BodyPose.torso(2, 10, 0).stand(1.2, -3, 1.4, 3).head(0, .1)).to(4, BodyPose.torso(-8, 14, -7).hips(-.4, -1.5).stand(1.2, -5.6, 1.6, 3.8).head(6, .1).aim(1, 1), Ease.SMOOTH).to(AssemblyUltimates.GrandDesign.BAR - 1, BodyPose.torso(-6, 14, 5).hips(.3, -1.2).stand(1.2, -5.6, 1.6, 3.8).head(6, .1).aim(1, 1), Ease.SMOOTH)
                .to(AssemblyUltimates.GrandDesign.BAR + 2, BodyPose.torso(14, 4, 0).hips(0, 1.6).stand(1.2, -7, 1.4, 5.4).head(-9, .1).aim(1, 1), Ease.DRIVE).hold(30).to(36, EASY, Ease.SMOOTH));
        // It's on a rope, and it's heavy.
        body(MATTER_HOISTS, Beats.from(BodyPose.torso(-6, 8, 0).hips(0, -.6).stand(2, -4, 2, 4).head(-26, .1)).to(4, BodyPose.torso(-4, 0, 0).hips(0, -1).stand(2.2, -5, 2.2, 4.6).head(-28, .1), Ease.SMOOTH));
        body(MATTER_BRINGS_DOWN, Beats.from(BodyPose.torso(-16, 0, 0).hips(0, -1.2).stand(2.2, -5, 2.2, 4.6).head(-22, .1)).to(FALLS - 3.5F, BodyPose.torso(-24, 0, 0).hips(0, -2).lift(.8).stand(2, -5.6, 2, 4).head(-18, .1), Ease.SMOOTH).to(FALLS, BodyPose.torso(50, 0, 0).hips(0, 2.6).stand(2.6, -8, 2.6, 6.6).head(-30, .1), Ease.DRIVE).to(12, BodyPose.torso(42, 0, 0).hips(0, 1.6).stand(2.4, -7.4, 2.4, 6).head(-26, .1), Ease.SMOOTH));
        // One here, one there; they never look at it, they know where it goes.
        body(MATTER_SHELL, Beats.from(BodyPose.torso(26, 0, 0).hips(0, -1).stand(2.4, -2, 2.4, 2).head(-10, .1)).to(4, BodyPose.torso(6, 0, 0).hips(0, -.4).stand(2.4, -2.4, 2.4, 2.4).head(-4, .1), Ease.SNAP).hold(17).to(22, LOOK, Ease.SMOOTH));
        // Four posts, and then the lid.
        body(MATTER_ROOF, Beats.from(BodyPose.torso(30, 0, 0).hips(0, -1.4).stand(2.6, -2.4, 2.6, 2.8).head(-14, .1)).to(AssemblyUltimates.FieldHospital.ROOF - 3, BodyPose.torso(16, 0, 0).hips(0, -1).stand(2.4, -2.4, 2.4, 2.8).head(-12, .1), Ease.SMOOTH).to(AssemblyUltimates.FieldHospital.ROOF, BodyPose.torso(-16, 0, 0).hips(0, .3).lift(.6).stand(2, -2, 2, 2.4).head(-20, .1), Ease.SNAP).to(24, BodyPose.torso(-12, 0, 0).hips(0, -.4).stand(2, -2.4, 2, 2.4).head(-16, .1), Ease.SMOOTH));

        // ---- What they had already
        // Both hands round it, and pulled out to size.
        body(MATTER_FORM, Beats.from(BodyPose.torso(16, 0, 0).hips(0, -1).stand(2, -2.4, 2, 2.4).head(-6, .1)).hold(1).to(6, BodyPose.torso(-7, 0, 0).hips(0, -.6).stand(1.8, -4, 1.8, 2.6).head(-2, .1), Ease.DRIVE).to(12, BodyPose.torso(-6, 8, -6).hips(-.5, -1.2).stand(1.6, -4.8, 1.8, 3).head(4, .2), Ease.SMOOTH));
        // Off the ends of the fingers.
        body(MATTER_FLICK, Beats.from(BodyPose.torso(2, 20, 3).hips(.2, 0).stand(1, -4.6, 1.3, 4).head(0, .05).aim(1, 0)).to(1.3F, BodyPose.torso(11, 34, 6).hips(.3, 1.4).stand(1, -6, 1.2, 5).head(-4, .05).aim(1, 0), Ease.SNAP).to(4, BodyPose.torso(5, 28, 4).hips(.2, .8).stand(1, -5.6, 1.2, 4.6).head(-2, .1).aim(1, 0), Ease.SMOOTH).to(10, EASY, Ease.SMOOTH));
        body(MATTER_RAISE, Beats.from(BodyPose.torso(26, 0, 0).hips(0, -1.4).stand(2.6, -2.4, 2.6, 2.8).head(-14, .1)).to(9, BodyPose.torso(-11, 0, 0).hips(0, .2).stand(1.8, -2.4, 1.8, 2.6).head(-18, .1), Ease.SMOOTH));
        body(MATTER_STRIDE, Beats.from(EASY).to(3, BodyPose.torso(3, 0, 0).stand(.4, -2, .4, 2).head(5, .1), Ease.SMOOTH));
        // Into the hand, and in to the chest.
        body(MATTER_CALL, Beats.from(BodyPose.torso(8, 26, 4).hips(.2, 1).stand(1.1, -5, 1.3, 4).head(-3, .1).aim(1, 0)).to(2.5F, BodyPose.torso(-6, 2, -2).hips(-.2, -1.1).stand(1.2, -4.6, 1.5, 3).head(3, .1), Ease.SNAP).to(8, EASY, Ease.SMOOTH));
        // Rounding something up (Matter Assembly's old crowd gather; nobody of theirs shows it now).
        body(KINETIC_GATHER, Beats.from(EASY).to(4, BodyPose.torso(10, 0, 0).hips(0, -.5).stand(2, -2.5, 2, 2.5).head(-6, 0), Ease.SMOOTH));
        // The first time: lower and lower over a shape the hands are round and can't hold yet. Up with it. And then, for the first time, a look.
        body(MATTER_AWAKEN, Beats.from(BodyPose.torso(4, 0, 0).stand(1.5, -1.5, 1.5, 1.5).head(2, 0)).to(AWAKENED * .7F, BodyPose.torso(34, 0, 0).hips(0, -1.5).stand(2.8, -2.6, 2.8, 2.8).head(-14, 0), Ease.SMOOTH).hold(AWAKENED)
                .to(AWAKE_RISEN, BodyPose.torso(-9, 0, 0).hips(0, .3).stand(2, -2, 2, 2).head(-14, 0), Ease.SMOOTH).to(AWAKE_CHECKED, LOOK, Ease.SMOOTH));
        BODIES.put(MATTER_FIST_LEFT, BODIES.get(MATTER_FIST_RIGHT));
    }

    /** Those drawn on the world's right or left, whichever hand they favour. */
    public static boolean sided(ArmPose pose) { return pose == MATTER_FIST_RIGHT || pose == MATTER_FIST_LEFT; }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        Beats beats = BODIES.get(pose);
        if (beats == null) return BodyPose.NONE;
        BodyPose at = beats.at(age);
        return switch (pose) {
            case MATTER_FIST_LEFT -> at.mirrored();
            // Not breathing, nearly.
            case MATTER_MEASURE -> { float on = Beats.settled(age, SQUINTS); yield at.sway(Beats.wave(age, 46, 1.3) * on, Beats.wave(age, 58, 2) * on, Beats.wave(age, 34, 2.4) * on, Beats.wave(age, 34, .35) * on, Beats.wave(age, 46, .3) * on); }
            case MATTER_POINTS -> at.sway(0, Beats.wave(age, 30, 2) * Beats.settled(age, SQUINTS), 0, 0, 0);
            case MATTER_LINE -> { float on = Beats.settled(age, 4); yield at.sway(Beats.wave(age, 9, 1.4) * on, 0, Beats.wave(age, 18, 4) * on, Beats.wave(age, 18, .5) * on, 0); }
            // Pat, pat.
            case MATTER_SET -> at.sway(3 * pats(age), 0, 0, 0, 0);
            case MATTER_WIND -> crank(at, turned(age), Beats.settled(age, 3));
            case MATTER_BALLISTA -> crank(at, (age - 8) / CRANK * Mth.TWO_PI, Beats.between(age, 7, 9) * (1 - Beats.between(age, 15, 17)));
            case MATTER_DRAWN -> { float on = Beats.between(age, 4, 24); yield at.sway(Beats.wave(age, 3.1F, .7) * on, Beats.wave(age, 40, 2), 0, 0, Beats.wave(age, 40, .3)); }
            case MATTER_THREE -> at.sway(-7 * dealt(age), 9 * dealt(age), 0, 0, 0);
            case MATTER_RIDE -> { float on = Beats.settled(age, 4); yield at.sway(Beats.wave(age, 13, 2.4) * on, Beats.wave(age, 31, 3) * on, Beats.wave(age, 17, 5) * on, Beats.wave(age, 17, .7) * on, Beats.wave(age, 13, .4) * on); }
            case MATTER_CART -> { float on = Beats.settled(age, 4); yield at.sway(Beats.wave(age, 5, 1.2) * on, 0, Beats.wave(age, 23, 4) * on, 0, 0); }
            case MATTER_SKATES -> { float on = Beats.settled(age, 2); yield at.sway(0, Beats.wave(age, 18, 15) * on, Beats.wave(age, 18, 6) * on, Beats.wave(age, 18, .9) * on, 0); }
            case MATTER_PLATES_ON -> at.sway(2 * slaps(age), 13 * slap(age), 3 * slap(age), 0, .5 * slaps(age));
            case MATTER_KALEIDO -> at.sway(0, 0, Beats.wave(age - 3, 6, 5) * Beats.between(age, 2, 4) * (1 - Beats.between(age, 9, 11)), 0, 0);
            // All ten of them go out through their arms.
            case MATTER_BIG_VOLLEY -> { float kick = age < 3 || age > 22 ? 0 : 1 - (age - 3) % 2 / 2; yield at.sway(-3 * kick, (((int) age - 3) / 2 % 2 == 0 ? 5 : -5) * kick, 0, 0, -.6 * kick); }
            case MATTER_BIG_WALK -> at.sway(Beats.wave(age, STOMP / 2, 2), Beats.wave(age, STOMP, 13), Beats.wave(age + STOMP / 4, STOMP, 6), Beats.wave(age + STOMP / 4, STOMP, 1.3), 0);
            case MATTER_BIG_CHARGE -> at.sway(Beats.wave(age, 5, 2), Beats.wave(age, 10, 5), Beats.wave(age, 10, 3), 0, 0);
            // No. Sorry. Nothing.
            case MATTER_NOTHING -> at.sway(0, Beats.wave(age - 4, 4.6F, 7) * Beats.between(age, 4, 5) * (1 - Beats.between(age, 11, 13)), 0, 0, 0);
            case MATTER_FRAMES -> at.sway(0, Beats.wave(age, 17, 3), 0, 0, 0);
            case MATTER_HOISTS -> { double k = Beats.settled(age, 3) * Math.min(1.4, .8 + age / 40); yield at.sway(-9 * pull(age) * k, 17 * Beats.wave(age, HAUL * 2, 1) * k, Beats.wave(age, HAUL * 2, 5) * k, 0, -1.2 * pull(age) * k); }
            case MATTER_SHELL -> at.sway(0, Beats.wave(age - 4, 6, 30) * Beats.between(age, 4, 6) * (1 - Beats.between(age, 16, 18)), Beats.wave(age - 4, 6, 7) * Beats.between(age, 4, 6) * (1 - Beats.between(age, 16, 18)), 0, 0);
            case MATTER_ROOF -> { double k = posts(age); yield at.sway(6 * Math.abs(k), 26 * k, 8 * k, 1.2 * k, 0); }
            case MATTER_STRIDE -> at.sway(0, 0, Beats.wave(age, 25, 5), Beats.wave(age, 25, .6), 0);
            case KINETIC_GATHER -> at.sway(0, Beats.wave(age, 16.5F, 10) * Beats.settled(age, 0), 0, 0, 0);
            case MATTER_AWAKEN -> {
                if (age >= AWAKENED) yield at;
                // Judging it: their head goes over one way and then the other, and their weight goes with it.
                double judge = Beats.settled(age, 6);
                yield at.sway(0, 0, Beats.wave(age, 30, 6 * judge), Beats.wave(age, 30, .5 * judge), 0);
            }
            default -> at;
        };
    }
    /** The shoulder goes round after the handle: {@code round} radians of it. */
    private static BodyPose crank(BodyPose at, float round, float on) { return at.sway(7 * Mth.sin(round) * on, 11 * Mth.cos(round) * on, 4 * Mth.sin(round) * on, .5 * Mth.cos(round) * on, .9 * Mth.sin(round) * on); }

    // ------------------------------------------------------------------ what the arms go by too

    /** How far round the handle is, in radians: quick at first, and then there's hardly any more to be had. */
    public static float turned(float age) { return Mth.TWO_PI * (Math.min(age, TIGHT) / CRANK + Math.max(0, age - TIGHT) / HARD); }
    /** Twice, with a flat hand. */
    public static float pats(float age) { return Beats.jolt(age, 4.5F, 2) + Beats.jolt(age, 6.8F, 2); }
    /** One straight down on each of three ticks. */
    public static float dealt(float age) { return Beats.jolt(age, 0, 2) + Beats.jolt(age, 2, 2) + Beats.jolt(age, 4, 2.4F); }
    /** A plate slapped on: their right, then their left, each as it lands ({@link AssemblyGeometry#braceArrival}). */
    public static float slap(float age) { float all = 0; for (int i = 0; i < AssemblyGeometry.BRACE_PLATES; i++) all += (i % 2 == 0 ? 1 : -1) * knock(age, AssemblyGeometry.braceArrival(i)); return all; }
    private static float slaps(float age) { return Math.abs(slap(age)); }
    private static float knock(float age, float at) { return Beats.move(age, at - 1.6F, at, Ease.DRIVE) * (1 - Beats.move(age, at, at + 1.4F, Ease.SMOOTH)); }
    /** One pull on the rope each time a part comes: 0 reaching, 1 with it hauled down. */
    public static float pull(float age) { return .5F - .5F * Mth.cos(age * Mth.TWO_PI / HAUL); }
    /** A post on their right, a post on their left, and so on, from 1 to -1. */
    public static float posts(float age) {
        float all = 0;
        for (int i = 0; i < AssemblyUltimates.FieldHospital.PILLARS; i++) all += (i % 2 == 0 ? 1 : -1) * knock(age, AssemblyUltimates.FieldHospital.pillar(i));
        return all;
    }
    /** One foot and then the other, in the Big Machine: -1 to 1. */
    public static float stomp(float age) { return (float) Beats.wave(age, STOMP, 1); }

    // ------------------------------------------------------------------ when it's the whole of them

    /** How the whole of them's turned about the hip: twist, pitch (forward), roll, and how far down they are. Null when they're on their own two feet. */
    public static float @Nullable [] whole(ArmPose pose, float age, float hand) {
        return switch (pose) {
            // Flat on their back, feet first, on a board that's a hand's breadth off the floor.
            case MATTER_CREEPER -> { float on = Beats.move(age, -1, 1, Ease.SNAP) * (1 - Beats.move(age, ToolboxStyle.UNDER_TICKS, ToolboxStyle.UNDER_TICKS + 4, Ease.SMOOTH)); yield new float[]{0, -84 * on, 0, .56F * on}; }
            // Stood on a wheel as high as their knee, and going a bit ahead of it.
            case MATTER_RIDE -> { float on = Beats.move(age, 0, 3, Ease.SMOOTH); yield new float[]{0, 7 * on, (float) Beats.wave(age, 17, 5) * hand * on, -RIDES * on}; }
            case MATTER_CART -> { float on = Beats.move(age, 0, 3, Ease.SMOOTH); yield new float[]{0, 4 * on, 0, -DECK * on}; }
            case MATTER_SKATES -> { float on = Beats.move(age, 0, 2, Ease.SMOOTH); yield new float[]{0, 10 * on, (float) Beats.wave(age, 18, 8) * hand * on, -.24F * on}; }
            case MATTER_BIG_DISC -> new float[]{-150 * hand * Beats.move(age, 1, 7, Ease.SMOOTH) * (1 - Beats.move(age, 9, 16, Ease.SMOOTH)), 0, 0, 0};
            case MATTER_BIG_CHARGE -> new float[]{0, 14 * Beats.move(age, 0, 2, Ease.SNAP) * (1 - Beats.move(age, BigMachine.CHARGE, BigMachine.CHARGE + 5, Ease.SMOOTH)), 0, 0};
            default -> null;
        };
    }
    /** How far up off the ground their feet are on a wheel (it's drawn there in {@code AssemblyActs}). */
    public static final float RIDES = .46F;
    /** And on a Cart, stood on its deck ({@code AssemblyShapes.cart}). */
    public static final float DECK = .5F;
}
