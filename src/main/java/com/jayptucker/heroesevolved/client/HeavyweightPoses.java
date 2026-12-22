package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightMotion.*;

/**
 * Heavyweight's arms on {@link HeavyweightMotion}'s beats: hooks and props, not levers. They close under a thing and stay
 * straight while the legs lift; under a load they are up beside it; empty, they hang wide and loose. Each gesture is two
 * short scores, one for the body others see and one for the hands in your own view, on the same ticks.
 */
public final class HeavyweightPoses {
    private HeavyweightPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("HEAVY_"); }

    /** Both arms at one moment: raised (negative, ahead and up), turned in across the body, held off the side. */
    private record Arms(float mx, float my, float mz, float ox, float oy, float oz) {
        Arms to(Arms b, float k) { return new Arms(Mth.lerp(k, mx, b.mx), Mth.lerp(k, my, b.my), Mth.lerp(k, mz, b.mz), Mth.lerp(k, ox, b.ox), Mth.lerp(k, oy, b.oy), Mth.lerp(k, oz, b.oz)); }
    }
    private record Hands(FirstHand main, FirstHand off) {
        Hands to(Hands b, float k) { return new Hands(main.to(b.main, k), off.to(b.off, k)); }
    }
    /** Where it is at {@code age}, and how it got there; with no ease it was there already. */
    private record Key<T>(float age, T shape, Ease ease) { Key { if (ease == null) ease = Ease.SMOOTH; } }
    /** One gesture: how much of it follows the look, and the two scores. */
    private static final class Score {
        final float look;
        final List<Key<Arms>> arms = new ArrayList<>();
        final List<Key<Hands>> hands = new ArrayList<>();
        Score(double look) { this.look = (float) look; }
        Score arms(double age, Arms at, Ease ease) { arms.add(new Key<>((float) age, at, ease)); return this; }
        Score hands(double age, FirstHand main, FirstHand off, Ease ease) { hands.add(new Key<>((float) age, new Hands(main, off), ease)); return this; }
        Arms arms(float age) {
            Key<Arms> was = arms.get(0);
            for (Key<Arms> k : arms) { if (k.age > age) return was == k ? k.shape : was.shape.to(k.shape, Beats.move(age, was.age, k.age, k.ease)); was = k; }
            return was.shape;
        }
        Hands hands(float age) {
            Key<Hands> was = hands.get(0);
            for (Key<Hands> k : hands) { if (k.age > age) return was == k ? k.shape : was.shape.to(k.shape, Beats.move(age, was.age, k.age, k.ease)); was = k; }
            return was.shape;
        }
    }
    private static Arms both(double x, double in, double out) { return new Arms((float) x, (float) in, (float) out, (float) x, (float) in, (float) out); }
    private static Arms arms(double mx, double my, double mz, double ox, double oy, double oz) { return new Arms((float) mx, (float) my, (float) mz, (float) ox, (float) oy, (float) oz); }

    // Where the arms rest between things.
    /** Hanging, off the sides: shoulders that are used to work. */
    private static final Arms LOOSE_ARMS = both(-.05, 0, .16);
    /** Hooked under something low in front. */
    private static final Arms UNDER_IT = both(-.92, .22, .06);
    private static final Arms OVERHEAD = both(-2.95, .1, .14);
    /** The free hand's arm up against the load on its shoulder, the other loose for work. */
    private static final Arms PROPPED = arms(-.12, 0, .14, -2.35, .16, .2);
    private static final Arms PROPPED_BOTH = both(-2.35, .16, .2);
    private static final Arms SWUNG_BACK = both(.75, 0, .35);

    // The same in your own view.
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, WIDE = FirstHand.WIDE, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, HIP = FirstHand.HIP;
    /** Both hands going down in front to something on the ground. */
    private static final FirstHand DOWN = AHEAD.by(.04, -.24, .06).turned(28, 0);
    /** The hand up at the edge of the view, flat against what is on that shoulder. */
    private static final FirstHand PROP = RAISED.by(.3, -.14, -.2);
    /** Both up under what is overhead. */
    private static final FirstHand UPHOLD = RAISED.by(.2, -.02, -.2);

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // Under.
        score(HEAVY_GRAB, 0).arms(0, both(-1.2, .1, .3), null).arms(2, UNDER_IT, Ease.SNAP).arms(LIFTS, both(-1.05, .26, .05), Ease.SMOOTH).arms(RISES, arms(-1.9, .2, .1, -2.6, .2, .2), Ease.DRIVE).arms(14, PROPPED, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(2, DOWN, DOWN, Ease.SNAP).hands(LIFTS, DOWN.by(-.04, .04, .06), DOWN.by(-.04, .04, .06), Ease.SMOOTH).hands(RISES, OPEN.by(-.05, .1, .05), PROP, Ease.DRIVE).hands(14, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_HEAVE, 0).arms(0, UNDER_IT, null).arms(LOOSE - 1, both(-.78, .2, .1), Ease.SMOOTH).arms(LOOSE + 3, both(-1.1, .24, .06), Ease.DRIVE).arms(LOOSE + 6, both(-1.55, .3, .12), Ease.SMOOTH).arms(UP, OVERHEAD, Ease.DRIVE).arms(UP + 7, both(-2.85, .1, .16), Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(LOOSE, DOWN.by(.02, .04, .04), DOWN.by(.02, .04, .04), Ease.SMOOTH).hands(LOOSE + 5, CHEST.by(.06, .1, -.08), CHEST.by(.06, .1, -.08), Ease.DRIVE).hands(UP, UPHOLD, UPHOLD, Ease.DRIVE);
        score(HEAVY_SNATCH, .8).arms(0, arms(-1.9, 0, .1, .3, 0, .4), null).arms(1.5, arms(-2.3, -.05, .05, .5, 0, .5), Ease.SNAP).arms(4, arms(-1.0, .6, 0, -.9, .5, .1), Ease.DRIVE).arms(8, arms(-1.6, .2, .1, -2.5, .2, .2), Ease.SNAP).arms(14, PROPPED, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(1.5, AHEAD.by(-.04, .1, -.12), GONE, Ease.SNAP).hands(4, CHEST, CHEST.by(.08, 0, 0), Ease.DRIVE).hands(8, OPEN.by(0, .06, .05), PROP, Ease.SNAP).hands(14, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_SCOOP, 0).arms(0, both(-.7, .1, .5), null).arms(1.5, arms(-1.1, .5, .1, -.6, .3, .4), Ease.SNAP).arms(5, arms(-1.4, .5, .1, -2.4, .2, .2), Ease.DRIVE).arms(16, PROPPED, Ease.SMOOTH)
                .hands(0, WIDE, WIDE, null).hands(1.5, DOWN.by(-.1, 0, 0), DOWN, Ease.SNAP).hands(5, CHEST, PROP, Ease.DRIVE).hands(16, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_GENTLE, 0).arms(0, both(-.4, 0, .3), null).arms(5, both(.35, 0, .3), Ease.SMOOTH).arms(9, both(.3, 0, .3), Ease.SMOOTH).arms(14, both(-1.1, .1, .5), Ease.SMOOTH).arms(18, both(-1.45, .25, .35), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, GONE, GONE, Ease.SMOOTH).hands(9, GONE, GONE, null).hands(14, WIDE.by(-.08, .1, 0), WIDE.by(-.08, .1, 0), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_ARMLOCK, .6).arms(0, arms(-1.5, 0, 0, -.4, 0, .3), null).arms(2, arms(-1.55, .1, 0, -1.3, .1, 0), Ease.SNAP).arms(5, arms(-1.0, .7, .05, -1.25, .75, 0), Ease.DRIVE).arms(18, arms(-.95, .65, .08, -1.15, .7, 0), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(2, AHEAD, AHEAD.by(.05, -.05, .05), Ease.SNAP).hands(5, CHEST.by(-.02, .06, -.08), AHEAD.by(-.12, -.04, .04).turned(0, 14), Ease.DRIVE);
        score(HEAVY_SLAB, 0).arms(0, both(-1.0, 0, .35), null).arms(3, both(-.85, -.05, .42), Ease.SNAP).arms(6, both(-.95, 0, .4), Ease.DRIVE).arms(8, both(-.9, 0, .4), Ease.SMOOTH).arms(12, both(-2.9, .05, .22), Ease.DRIVE)
                .hands(0, DOWN.by(.12, .04, 0), DOWN.by(.12, .04, 0), null).hands(3, DOWN.by(.16, -.02, 0), DOWN.by(.16, -.02, 0), Ease.SNAP).hands(8, DOWN.by(.14, .05, .05), DOWN.by(.14, .05, .05), Ease.SMOOTH).hands(12, UPHOLD, UPHOLD, Ease.DRIVE);
        score(HEAVY_TWO, 0).arms(0, both(-1.3, -.3, .2), null).arms(4, both(-1.45, -1.15, .15), Ease.SMOOTH).arms(6, both(-1.5, .42, 0), Ease.DRIVE).arms(9, both(-1.45, .38, 0), Ease.SMOOTH).arms(18, PROPPED_BOTH, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, WIDE.by(-.12, .18, 0), WIDE.by(-.12, .18, 0), Ease.SMOOTH).hands(6, AHEAD.by(-.16, .02, 0).turned(0, 16), AHEAD.by(-.16, .02, 0).turned(0, 16), Ease.DRIVE).hands(18, PROP, PROP, Ease.SMOOTH);
        score(HEAVY_SET, 0).arms(0, both(-2.2, .15, .15), null).arms(6, both(-.95, .18, .08), Ease.SMOOTH).arms(9, both(-.9, .1, .16), Ease.SMOOTH).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(6, DOWN, DOWN, Ease.SMOOTH).hands(9, DOWN.by(.06, 0, 0), DOWN.by(.06, 0, 0), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);

        // Standing under it.
        score(HEAVY_CARRY_ONE, 0).arms(0, PROPPED, null).hands(0, LOW, PROP, null);
        score(HEAVY_CARRY_BOTH, 0).arms(0, PROPPED_BOTH, null).hands(0, PROP, PROP, null);
        score(HEAVY_CARRY_OVER, 0).arms(0, OVERHEAD, null).hands(0, UPHOLD, UPHOLD, null);

        // Let go.
        score(HEAVY_THROW, .7).arms(0, arms(-2.5, -.2, .3, -1.5, .1, 0), null).arms(1.2, arms(-2.75, -.35, .35, -1.6, .1, 0), Ease.SNAP).arms(THROWS, arms(-1.5, .15, 0, .35, 0, .3), Ease.DRIVE).arms(6, arms(-.95, .55, 0, .7, 0, .35), Ease.SNAP).arms(16, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, FirstHand.UP, AHEAD.by(.06, -.04, 0), null).hands(1.2, FirstHand.UP.by(.04, .04, .06), AHEAD.by(.04, 0, -.04), Ease.SNAP).hands(THROWS, AHEAD.by(-.04, .02, -.1), GONE, Ease.DRIVE).hands(7, AHEAD.by(-.16, -.14, -.04).turned(14, 12), GONE, Ease.SNAP).hands(15, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_THROW_BIG, .4).arms(0, both(-3.0, .08, .1), null).arms(3, both(-3.5, .05, .12), Ease.SMOOTH).arms(THROWS_BIG, both(-1.5, .05, .05), Ease.DRIVE).arms(9, both(-.7, .05, .1), Ease.SNAP).arms(20, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, UPHOLD, UPHOLD, null).hands(3, FirstHand.UP, FirstHand.UP, Ease.SMOOTH).hands(THROWS_BIG, AHEAD.by(-.02, .02, -.1), AHEAD.by(-.02, .02, -.1), Ease.DRIVE).hands(9, DOWN, DOWN, Ease.SNAP).hands(20, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_SHOVE, 1).arms(0, both(-1.2, .5, .1), null).arms(SHOVES, both(-1.5, .08, 0), Ease.DRIVE).arms(5, both(-1.5, .05, 0), Ease.SMOOTH).arms(14, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(SHOVES, AHEAD.by(-.04, .02, -.12), AHEAD.by(-.04, .02, -.12), Ease.DRIVE).hands(5, AHEAD.by(-.03, 0, -.08), AHEAD.by(-.03, 0, -.08), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_SPIN, 0).arms(0, both(-1.1, .25, 0), null).arms(6, both(-1.35, .14, 0), Ease.SMOOTH).hands(0, CHEST, CHEST, null).hands(6, AHEAD.by(-.08, -.02, -.02), AHEAD.by(-.08, -.02, -.02), Ease.SMOOTH);
        score(HEAVY_SPIN_OUT, .3).arms(0, both(-1.4, .14, 0), null).arms(2, both(-1.6, -.1, .05), Ease.DRIVE).arms(5, both(-1.75, -.7, .2), Ease.SNAP).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, AHEAD.by(-.08, 0, 0), AHEAD.by(-.08, 0, 0), null).hands(2, AHEAD.by(0, .04, -.1), AHEAD.by(0, .04, -.1), Ease.DRIVE).hands(5, WIDE.by(-.1, .24, 0), WIDE.by(-.1, .24, 0), Ease.SNAP).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_SPIKE, 0).arms(0, both(-3.0, .06, .1), null).arms(2, both(-3.35, .06, .12), Ease.SNAP).arms(4, both(-.75, .1, .05), Ease.DRIVE).arms(8, both(-.7, .1, .08), Ease.SMOOTH).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, UPHOLD, UPHOLD, null).hands(2, FirstHand.UP, FirstHand.UP, Ease.SNAP).hands(4, DOWN.by(-.06, 0, 0), DOWN.by(-.06, 0, 0), Ease.DRIVE).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_ROLL_OUT, 0).arms(0, arms(.9, 0, .1, -.9, .1, .2), null).arms(THROWS, arms(-1.05, .1, 0, .2, 0, .5), Ease.DRIVE).arms(7, arms(-1.7, .3, 0, .5, 0, .6), Ease.SNAP).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, GONE, AHEAD.by(.08, -.1, 0), null).hands(THROWS, DOWN.by(0, 0, -.08), GONE, Ease.DRIVE).hands(7, AHEAD.by(-.06, .06, -.08).turned(-14, 6), GONE, Ease.SNAP).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_HIP, 0).arms(0, arms(-1.3, .4, .1, -1.0, .4, .1), null).arms(2, arms(-1.5, .7, 0, -1.2, .5, 0), Ease.SNAP).arms(5, arms(-1.2, -.9, .3, -.9, 1.0, 0), Ease.DRIVE).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, CHEST.by(-.06, .08, -.06), CHEST, Ease.SNAP).hands(5, WIDE.by(-.02, .16, .1), AHEAD.by(-.24, 0, .06).turned(0, 24), Ease.DRIVE).hands(18, LOW, LOW, Ease.SMOOTH);

        // Come Down.
        score(HEAVY_SINK, 0).arms(0, both(-.3, 0, .3), null).arms(SINKS, both(.7, 0, .3), Ease.SMOOTH).arms(SINK_FULL, both(1.05, 0, .38), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(SINKS, GONE, GONE, Ease.SMOOTH);
        score(HEAVY_LEAP, 0).arms(0, SWUNG_BACK, null).arms(2, both(-2.7, -.1, .3), Ease.SNAP).arms(12, both(-2.2, -.3, .6), Ease.SMOOTH).arms(20, both(-1.4, -.2, .5), Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(2, RAISED, RAISED, Ease.SNAP).hands(12, WIDE.by(-.06, .16, 0), WIDE.by(-.06, .16, 0), Ease.SMOOTH);
        score(HEAVY_FALL, 0).arms(0, arms(-2.2, -.2, .5, -1.9, -.3, .6), null).arms(6, arms(-2.9, -.1, .2, -.6, -.2, 1.0), Ease.SMOOTH).hands(0, WIDE.by(-.06, .16, 0), WIDE.by(-.06, .16, 0), null).hands(6, FirstHand.UP.by(-.1, -.06, 0), WIDE.by(-.05, .1, 0), Ease.SMOOTH);
        score(HEAVY_LAND, 0).arms(0, arms(-.12, 0, 0, .55, 0, .95), null).arms(5, arms(-.1, 0, 0, .5, 0, .85), Ease.SMOOTH).arms(16, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, DOWN.by(-.1, -.02, -.06), WIDE, null).hands(5, DOWN.by(-.1, 0, -.04), WIDE, Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_KNEES, 0).arms(0, both(-1.6, -.3, .4), null).arms(4, both(-2.4, -.4, .7), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(4, WIDE.by(-.1, .22, 0), WIDE.by(-.1, .22, 0), Ease.SNAP);
        score(HEAVY_ELBOW, 0).arms(0, arms(-2.2, 0, .3, -.6, 0, .4), null).arms(3, arms(-2.8, .4, .2, -1.2, .3, .1), Ease.SMOOTH).arms(7, arms(-1.3, 1.2, .1, .5, 0, .6), Ease.DRIVE).arms(12, arms(-1.25, 1.15, .1, .45, 0, .55), Ease.SMOOTH).arms(24, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, RAISED, LOW, null).hands(3, FirstHand.UP, CHEST, Ease.SMOOTH).hands(7, CHEST.by(-.14, .12, -.14).turned(0, 30), GONE, Ease.DRIVE).hands(24, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_PIN, 0).arms(0, arms(-2.0, .1, .1, -.5, .1, .1), null).arms(3, arms(-.35, .05, 0, -.55, .15, .05), Ease.DRIVE).hands(0, RAISED, DOWN, null).hands(3, DOWN.by(-.06, .02, -.04), DOWN.by(-.02, 0, 0), Ease.DRIVE);

        // Barge.
        score(HEAVY_BARGE, 0).arms(0, both(-.6, .2, .2), null).arms(3, arms(.55, 0, .2, -1.0, .95, 0), Ease.SNAP).hands(0, LOW, CHEST, null).hands(3, GONE, CHEST.by(-.1, .08, -.12).turned(0, 26), Ease.SNAP);
        score(HEAVY_BARGE_END, .4).arms(0, arms(.5, 0, .2, -1.0, .9, 0), null).arms(3, arms(-1.5, .1, 0, -.2, 0, .5), Ease.DRIVE).arms(16, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, GONE, CHEST.by(-.1, .08, -.12), null).hands(3, AHEAD.by(-.02, .02, -.1), GONE, Ease.DRIVE).hands(16, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_PUSH, .5).arms(0, both(-1.3, .3, .1), null).arms(4, both(-1.75, .06, .04), Ease.SNAP).hands(0, CHEST, CHEST, null).hands(4, AHEAD.by(.02, .04, -.04).turned(-16, 0), AHEAD.by(.02, .04, -.04).turned(-16, 0), Ease.SNAP);
        score(HEAVY_UNDER_ARM, 0).arms(0, arms(-1.0, .7, .1, .2, 0, .3), null).arms(3, arms(-2.2, .4, .1, -.4, 0, .2), Ease.SNAP).arms(8, arms(-1.4, -.4, .2, -.6, .3, .1), Ease.DRIVE)
                .hands(0, CHEST, GONE, null).hands(3, RAISED, LOW, Ease.SNAP).hands(8, AHEAD.by(.1, 0, 0), LOW, Ease.DRIVE);

        // Got It.
        score(HEAVY_READY, 1).arms(0, both(-.8, 0, .2), null).arms(2, both(-1.45, -.12, .1), Ease.SNAP).hands(0, LOW, LOW, null).hands(2, OPEN.by(-.02, .06, -.04), OPEN.by(-.02, .06, -.04), Ease.SNAP);
        score(HEAVY_CAUGHT, .5).arms(0, both(-1.5, .1, 0), null).arms(3, both(-1.0, .5, .05), Ease.SNAP).arms(8, both(-1.05, .45, .05), Ease.SMOOTH).arms(14, PROPPED, Ease.SMOOTH)
                .hands(0, AHEAD, AHEAD, null).hands(3, CHEST, CHEST, Ease.SNAP).hands(8, CHEST.by(0, .02, 0), CHEST.by(0, .02, 0), Ease.SMOOTH).hands(14, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_SHIELD, .7).arms(0, both(-1.2, .1, .1), null).arms(3, arms(-1.45, -.05, .1, -1.35, .15, .05), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(3, AHEAD.by(.12, -.02, .04), AHEAD.by(.12, -.02, .04), Ease.SNAP);
        score(HEAVY_PLOUGH, .4).arms(0, both(-1.2, .1, .1), null).arms(3, both(-1.95, 0, .14), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(3, AHEAD.by(.12, 0, -.02), AHEAD.by(.12, 0, -.02), Ease.SNAP);
        score(HEAVY_ROOF, 0).arms(0, both(-2.3, .1, .2), null).arms(4, both(-3.05, .04, .16), Ease.SNAP).hands(0, RAISED, RAISED, null).hands(4, UPHOLD, UPHOLD, Ease.SNAP);
        score(HEAVY_SQUEEZE, 1).arms(0, arms(-1.4, 0, 0, .1, 0, .3), null).arms(3, arms(-1.5, .02, 0, .3, 0, .3), Ease.SNAP).arms(16, arms(-1.0, .06, 0, .4, 0, .35), Ease.SMOOTH).arms(22, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(3, AHEAD.by(-.04, .02, -.02), GONE, Ease.SNAP).hands(16, AHEAD.by(-.04, -.12, .04).turned(12, 0), GONE, Ease.SMOOTH).hands(22, LOW, LOW, Ease.SMOOTH);

        // Grappler.
        score(HEAVY_FOREARM, .5).arms(0, arms(-1.0, .9, .1, -.6, .2, .2), null).arms(1.5, arms(-1.5, .75, 0, .5, 0, .3), Ease.DRIVE).arms(3, arms(-1.45, .7, 0, .5, 0, .3), Ease.SMOOTH).arms(10, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(1.5, AHEAD.by(-.14, .03, -.02).turned(-6, 40), GONE, Ease.DRIVE).hands(3.5, AHEAD.by(-.14, .02, 0).turned(-6, 38), GONE, Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_RIBS, 0).arms(0, arms(.6, 0, .3, -.9, .9, 0), null).arms(2, arms(.8, 0, .4, -1.3, 1.1, 0), Ease.DRIVE).arms(11, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, GONE, CHEST.by(0, -.1, 0), null).hands(2, GONE, CHEST.by(-.14, .12, -.12).turned(0, 34), Ease.DRIVE).hands(11, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_OVER, 0).arms(0, both(-1.2, .6, .1), null).arms(2, both(-1.3, .7, 0), Ease.SNAP).arms(7, both(-2.7, .4, 0), Ease.DRIVE).arms(10, both(-2.9, .3, .1), Ease.SMOOTH).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(2, CHEST, CHEST, Ease.SNAP).hands(7, RAISED, RAISED, Ease.DRIVE).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_CLUB, .3).arms(0, arms(-1.6, -1.0, .2, -1.3, 1.1, 0), null).arms(3, arms(-1.5, .7, 0, -1.4, -.6, .1), Ease.DRIVE).arms(6, arms(-1.35, 1.1, 0, -1.3, -1.0, .2), Ease.SNAP).arms(12, PROPPED, Ease.SMOOTH)
                .hands(0, WIDE.by(-.1, .22, 0), AHEAD.by(-.24, 0, 0), null).hands(3, AHEAD.by(-.14, .02, -.06), AHEAD.by(.12, 0, -.06), Ease.DRIVE).hands(6, AHEAD.by(-.34, .02, .04).turned(0, 26), WIDE.by(-.1, .16, 0), Ease.SNAP).hands(12, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_CLUB_BACK, .3).arms(0, arms(-1.35, 1.1, 0, -1.3, -1.0, .2), null).arms(3, arms(-1.4, -.6, .1, -1.5, .7, 0), Ease.DRIVE).arms(6, arms(-1.3, -1.0, .2, -1.35, 1.1, 0), Ease.SNAP).arms(12, PROPPED, Ease.SMOOTH)
                .hands(0, AHEAD.by(-.3, .02, .04), WIDE.by(-.1, .16, 0), null).hands(3, AHEAD.by(.12, 0, -.06), AHEAD.by(-.14, .02, -.06), Ease.DRIVE).hands(6, WIDE.by(-.1, .16, 0), AHEAD.by(-.34, .02, .04).turned(0, 26), Ease.SNAP).hands(12, LOW, PROP, Ease.SMOOTH);
        score(HEAVY_BOOT, 0).arms(0, both(-.4, 0, .5), null).arms(1.8, both(.45, 0, .7), Ease.DRIVE).arms(13, LOOSE_ARMS, Ease.SMOOTH).hands(0, LOW, LOW, null).hands(1.8, WIDE, WIDE, Ease.DRIVE).hands(13, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_SLIP, 0).arms(0, both(-.5, 0, .4), null).arms(3, both(.9, 0, .45), Ease.SNAP).arms(12, LOOSE_ARMS, Ease.SMOOTH).hands(0, LOW, LOW, null).hands(3, GONE, GONE, Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_TUCK, 0).arms(0, both(-1.2, .4, .1), null).arms(3, both(-1.0, .85, 0), Ease.SNAP).arms(14, LOOSE_ARMS, Ease.SMOOTH).hands(0, CHEST, CHEST, null).hands(8, CHEST, CHEST, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_LEAN, 0).arms(0, PROPPED_BOTH, null).arms(2, arms(-2.2, .2, .2, -1.3, 1.0, 0), Ease.SNAP).arms(8, arms(-2.2, .2, .2, -1.3, 1.0, 0), null).arms(14, PROPPED_BOTH, Ease.SMOOTH)
                .hands(0, PROP, PROP, null).hands(2, PROP, CHEST.by(-.14, .12, -.1).turned(0, 34), Ease.SNAP).hands(8, PROP, CHEST.by(-.14, .12, -.1).turned(0, 34), null).hands(14, PROP, PROP, Ease.SMOOTH);
        score(HEAVY_SUPLEX, 0).arms(0, both(-1.1, .6, .1), null).arms(3, both(-1.3, .75, 0), Ease.SNAP).arms(9, both(-2.8, .4, 0), Ease.DRIVE).arms(13, both(-3.0, .3, .1), Ease.SMOOTH).arms(22, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, CHEST, CHEST, Ease.SNAP).hands(9, RAISED, RAISED, Ease.DRIVE).hands(22, LOW, LOW, Ease.SMOOTH);

        // The tree's.
        score(HEAVY_GIVE, .8).arms(0, both(-1.3, .4, .1), null).arms(4, both(-1.5, .06, 0), Ease.DRIVE).arms(7, both(-1.45, -.1, .05), Ease.SMOOTH).arms(16, both(-.3, -.1, .5), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(4, AHEAD.by(0, 0, -.1), AHEAD.by(0, 0, -.1), Ease.DRIVE).hands(16, WIDE, WIDE, Ease.SMOOTH);
        score(HEAVY_PUNT, 0).arms(0, arms(.3, 0, .3, -.6, 0, .4), null).arms(2.5, arms(.6, 0, .4, -1.0, 0, .5), Ease.SMOOTH).arms(4.5, arms(-1.4, .2, .3, .7, 0, .6), Ease.DRIVE).arms(18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2.5, GONE, WIDE, Ease.SMOOTH).hands(4.5, WIDE.by(-.1, .1, 0), GONE, Ease.DRIVE).hands(18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_HAUL, 0).arms(0, arms(-1.1, .1, 0, .2, 0, .4), null).arms(4, arms(-1.2, .1, 0, .3, 0, .4), Ease.SMOOTH).arms(9, arms(-1.35, .5, 0, -.3, 0, .4), Ease.DRIVE).arms(20, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, AHEAD, LOW, null).hands(4, DOWN.by(0, 0, -.08), LOW, Ease.SMOOTH).hands(9, CHEST, LOW, Ease.DRIVE).hands(20, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_RUG, 0).arms(0, both(-1.0, .05, .12), null).arms(RUG_PULLS - 3, both(-.95, .05, .1), Ease.SMOOTH).arms(RUG_PULLS, both(-1.0, .1, .05), Ease.DRIVE).arms(RUG_WHIPS - 4, both(-3.0, .05, .1), Ease.SMOOTH).arms(RUG_WHIPS, both(-.8, .05, .05), Ease.DRIVE)
                .arms(RUG_WHIPS + 10, both(-.75, .05, .08), Ease.SMOOTH).arms(RUG_TICKS + 2, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(RUG_PULLS - 3, DOWN.by(0, -.04, 0), DOWN.by(0, -.04, 0), Ease.SMOOTH).hands(RUG_PULLS, CHEST.by(.02, .04, .02), CHEST.by(.02, .04, .02), Ease.DRIVE).hands(RUG_WHIPS - 4, FirstHand.UP.by(-.12, 0, 0), FirstHand.UP.by(-.12, 0, 0), Ease.SMOOTH)
                .hands(RUG_WHIPS, DOWN.by(-.02, .02, -.1), DOWN.by(-.02, .02, -.1), Ease.DRIVE).hands(RUG_WHIPS + 10, DOWN, DOWN, Ease.SMOOTH).hands(RUG_TICKS + 2, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_CLAP, .8).arms(0, both(-1.45, -1.1, .1), null).arms(2.5, both(-1.5, .4, 0), Ease.DRIVE).arms(6, both(-1.45, .3, 0), Ease.SMOOTH).arms(14, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, WIDE.by(-.12, .22, 0), WIDE.by(-.12, .22, 0), null).hands(2.5, AHEAD.by(-.17, .03, -.02).turned(0, 14), AHEAD.by(-.17, .03, -.02).turned(0, 14), Ease.DRIVE).hands(6, AHEAD.by(-.15, 0, 0).turned(0, 12), AHEAD.by(-.15, 0, 0).turned(0, 12), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_HOUSE, 0).arms(0, both(-3.05, .02, .3), null).hands(0, UPHOLD.by(.04, .02, 0), UPHOLD.by(.04, .02, 0), null);
        score(HEAVY_RIDE, 0).arms(0, arms(-.7, .1, .1, -2.0, 0, .7), null).hands(0, DOWN.by(.04, .06, .06), WIDE.by(-.08, .14, 0), null);

        // One More, and what it costs.
        score(HEAVY_ONE_MORE, 0).arms(0, OVERHEAD, null).arms(7, both(-2.55, .2, .3), Ease.SMOOTH).arms(9, both(-2.55, .2, .3), null).arms(13, both(-3.1, .02, .12), Ease.DRIVE)
                .hands(0, UPHOLD, UPHOLD, null).hands(9, UPHOLD.by(.04, -.14, .06), UPHOLD.by(.04, -.14, .06), Ease.SMOOTH).hands(13, UPHOLD.by(-.02, .06, -.04), UPHOLD.by(-.02, .06, -.04), Ease.DRIVE);
        score(HEAVY_BUCKLED, 0).arms(0, OVERHEAD, null).arms(5, arms(-.2, .02, .05, -.3, .05, .12), Ease.DRIVE).hands(0, UPHOLD, UPHOLD, null).hands(5, DOWN.by(.04, -.02, 0), DOWN.by(.08, -.04, .02), Ease.DRIVE);
        score(HEAVY_SHRUG, 0).arms(0, both(-2.5, .2, .3), null).arms(5, both(-2.3, .25, .4), Ease.SMOOTH).arms(8, both(-2.0, -.9, .7), Ease.DRIVE).arms(26, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, UPHOLD, UPHOLD, null).hands(5, UPHOLD.by(.04, -.16, .06), UPHOLD.by(.04, -.16, .06), Ease.SMOOTH).hands(8, WIDE.by(-.1, .26, 0), WIDE.by(-.1, .26, 0), Ease.DRIVE).hands(26, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_HEAP, 0).arms(0, arms(-.2, 0, 0, .4, 0, .7), null).arms(8, arms(-.3, .05, .05, -.4, .1, .3), Ease.SMOOTH).arms(HEAP_CLOSES, both(-1.9, .6, .2), Ease.SMOOTH).arms(HEAP_STANDS - 2, both(-2.0, .6, .2), Ease.SMOOTH).arms(HEAP_THROWS - 2, both(-3.2, .05, .2), Ease.DRIVE)
                .arms(HEAP_THROWS + 1, both(-1.3, .05, .1), Ease.DRIVE).arms(HEAP_THROWS + 14, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, DOWN.by(-.1, 0, 0), WIDE, null).hands(8, DOWN, DOWN, Ease.SMOOTH).hands(HEAP_CLOSES, RAISED.by(-.1, -.1, .06), RAISED.by(-.1, -.1, .06), Ease.SMOOTH).hands(HEAP_STANDS - 2, RAISED.by(-.1, -.12, .06), RAISED.by(-.1, -.12, .06), Ease.SMOOTH)
                .hands(HEAP_THROWS - 2, FirstHand.UP, FirstHand.UP, Ease.DRIVE).hands(HEAP_THROWS + 1, AHEAD.by(0, 0, -.1), AHEAD.by(0, 0, -.1), Ease.DRIVE).hands(HEAP_THROWS + 14, LOW, LOW, Ease.SMOOTH);

        // The Supers.
        score(HEAVY_ULT_SWING, 0).arms(0, UNDER_IT, null).arms(12, both(-.8, .2, .1), Ease.SMOOTH).arms(SWING_LIFTS - 2, both(-1.6, .2, .05), Ease.DRIVE).arms(SWING_LIFTS + SWING_ROUND, both(-1.5, .14, 0), Ease.SMOOTH).arms(SWING_LANDS - 8, both(-3.2, .08, .06), Ease.SMOOTH)
                .arms(SWING_LANDS, both(-.8, .1, .05), Ease.DRIVE).arms(SWING_LANDS + 6, both(-.8, .1, .05), null).arms(SWING_LANDS + 18, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(SWING_LIFTS - 2, AHEAD.by(-.08, 0, 0), AHEAD.by(-.08, 0, 0), Ease.DRIVE).hands(SWING_LIFTS + SWING_ROUND, AHEAD.by(-.08, 0, 0), AHEAD.by(-.08, 0, 0), null).hands(SWING_LANDS - 8, FirstHand.UP, FirstHand.UP, Ease.SMOOTH)
                .hands(SWING_LANDS, DOWN.by(-.06, 0, -.06), DOWN.by(-.06, 0, -.06), Ease.DRIVE).hands(SWING_LANDS + 18, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_ULT_SKY, 0).arms(0, both(-1.0, 0, .35), null).arms(8, both(-.9, -.05, .4), Ease.SMOOTH).arms(SKY_LIFTS, both(-3.1, 0, .2), Ease.DRIVE).arms(SKY_TICKS + 4, both(-3.1, 0, .2), null).arms(SKY_TICKS + 10, both(-3.4, 0, .15), Ease.SMOOTH).arms(SKY_TICKS + 14, both(-1.5, 0, .05), Ease.DRIVE).arms(SKY_TICKS + 24, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, DOWN.by(.12, .04, 0), DOWN.by(.12, .04, 0), null).hands(8, DOWN.by(.16, .02, 0), DOWN.by(.16, .02, 0), Ease.SMOOTH).hands(SKY_LIFTS, UPHOLD, UPHOLD, Ease.DRIVE).hands(SKY_TICKS + 4, UPHOLD, UPHOLD, null).hands(SKY_TICKS + 10, FirstHand.UP, FirstHand.UP, Ease.SMOOTH)
                .hands(SKY_TICKS + 14, AHEAD.by(0, .02, -.1), AHEAD.by(0, .02, -.1), Ease.DRIVE).hands(SKY_TICKS + 24, LOW, LOW, Ease.SMOOTH);
        score(HEAVY_ULT_HANDS, 0).arms(0, both(-1.2, -.5, .2), null).arms(HANDS_CLAP - 3, both(-1.9, -1.2, .2), Ease.SMOOTH).arms(HANDS_CLAP, both(-1.55, .4, 0), Ease.DRIVE).arms(HANDS_CLAP + 4, both(-1.5, .36, 0), Ease.SMOOTH).arms(34, both(-1.5, -1.0, .1), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(HANDS_CLAP - 3, WIDE.by(-.12, .24, 0), WIDE.by(-.12, .24, 0), Ease.SMOOTH).hands(HANDS_CLAP, AHEAD.by(-.17, .03, -.02).turned(0, 14), AHEAD.by(-.17, .03, -.02).turned(0, 14), Ease.DRIVE).hands(HANDS_CLAP + 4, AHEAD.by(-.16, .02, 0).turned(0, 14), AHEAD.by(-.16, .02, 0).turned(0, 14), Ease.SMOOTH).hands(34, WIDE.by(-.1, .16, 0), WIDE.by(-.1, .16, 0), Ease.SMOOTH);
        score(HEAVY_AWAKEN, 0).arms(0, both(-1.3, .2, .2), null).arms(5, both(-2.9, 0, .25), Ease.SNAP).arms(10, both(-2.4, .2, .35), Ease.DRIVE).arms(24, both(-2.35, .2, .38), Ease.SMOOTH).arms(AWAKENED + 2, both(-3.1, 0, .15), Ease.DRIVE).arms(AWAKENED + 12, both(-3.0, 0, .2), Ease.SMOOTH).arms(AWAKENED + 28, LOOSE_ARMS, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(5, RAISED, RAISED, Ease.SNAP).hands(10, RAISED.by(.02, -.16, .06), RAISED.by(.02, -.16, .06), Ease.DRIVE).hands(24, RAISED.by(.03, -.18, .07), RAISED.by(.03, -.18, .07), Ease.SMOOTH).hands(AWAKENED + 2, UPHOLD.by(0, .06, -.04), UPHOLD.by(0, .06, -.04), Ease.DRIVE).hands(AWAKENED + 28, LOW, LOW, Ease.SMOOTH);
    }

    /** Held poses the arms work in: how much they shake or sway, and how fast. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case HEAVY_HEAVE -> age < LOOSE ? Mth.sin(time * 2.6F) * .05F : 0;
            case HEAVY_SLAB -> age < 8 ? Mth.sin(time * 2.4F) * .03F : 0;
            case HEAVY_CARRY_ONE, HEAVY_CARRY_BOTH, HEAVY_CARRY_OVER, HEAVY_ROOF -> Mth.sin(time * .13F) * .035F;
            case HEAVY_HOUSE, HEAVY_ULT_SKY, HEAVY_PUSH, HEAVY_BUCKLED, HEAVY_ULT_SWING -> Mth.sin(time * 1.9F) * .022F;
            case HEAVY_AWAKEN -> age > 8 && age < AWAKENED ? Mth.sin(time * 2.4F) * .05F : 0;
            case HEAVY_FALL, HEAVY_RIDE -> Mth.sin(time * .5F) * .08F;
            default -> Mth.sin(time * .2F) * .012F;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id), work = work(pose, age, time);
        if (pose == HEAVY_CLIMB) {
            // One hand over the other, each dug in to the knuckles.
            float s = (float) Beats.wave(age, 14, 1);
            main.setRotation(-2.3F - .55F * s, in * .1F, -in * .12F);
            off.setRotation(-2.3F + .55F * s, -in * .1F, in * .12F);
            return;
        }
        Score s = SCORES.get(pose);
        if (s == null) return;
        Arms a = s.arms(age);
        float up = s.look * (aimX + Mth.HALF_PI), turn = s.look * aimY;
        // What follows the look is only an arm that is out in front; one hanging back doesn't.
        float mk = front(a.mx), ok = front(a.ox);
        main.setRotation(a.mx + up * mk + work, turn * mk + in * a.my, -in * a.mz);
        off.setRotation(a.ox + up * ok - work, turn * ok - in * a.oy, in * a.oz);
    }
    private static float front(float x) { return Mth.clamp(-x / 1.2F, 0, 1); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float work = work(pose, age, time);
        if (pose == HEAVY_CLIMB) {
            float s = (float) Beats.wave(age, 14, main ? 1 : -1);
            RAISED.by(-.1, .08 + .14 * s, -.06).turned(-18, 0).apply(stack, side);
            return;
        }
        Score s = SCORES.get(pose);
        if (s == null) { LOW.apply(stack, side); return; }
        if (pose == HEAVY_SPIN) {
            // They go round with what they are swinging: across the view as it passes, out of it while it is behind.
            double round = whirl(age);
            float ahead = (float) Math.cos(round), across = (float) Math.sin(round), in = Beats.move(age, 0, 6, Ease.SMOOTH);
            FirstHand at = s.hands(age).main;
            at.to(GONE, in * Mth.clamp(.5F - ahead * 1.1F, 0, 1)).by(side * across * .85 * in, 0, 0).turned(0, -side * across * 26 * in).apply(stack, side);
            return;
        }
        if (pose == HEAVY_RIDE && player != null && player.getVehicle() instanceof com.jayptucker.heroesevolved.entity.HeftEntity on && on.mode() != com.jayptucker.heroesevolved.entity.HeftEntity.LEVEL) {
            // Hanging on behind it: a hand on each edge, shaking with the wind.
            float grip = Beats.move(age, 0, 4, Ease.SNAP), shake = .012F * Mth.sin((age + (main ? 0 : 1.3F)) * 2.3F);
            LOW.to(AHEAD.by(.12, .1, -.06).turned(-8, 6), grip).by(0, shake, 0).apply(stack, side);
            return;
        }
        Hands h = s.hands(age);
        (main ? h.main : h.off).by(0, work * (main ? .3 : -.3), 0).apply(stack, side);
    }
}
