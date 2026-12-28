package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.radiation.RadMotion;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;

/**
 * Induced Radioactivity's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person
 * ({@link #first}, from {@code FirstPersonArmGeometry}), in {@link KineticPoses}' conventions. A man who is a reactor:
 * the hands cup a core at the chest, palms thrust heat along the aim, the arms fling wide when the core lets go, a fist
 * takes hold of a collar, the core is raised overhead, two fingers send a lance. The timing is {@link RadMotion}'s, which
 * bends the body under these arms.
 */
public final class RadiationPoses {
    private RadiationPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static final Arms EASY = both(-.04, 0, .16);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, WIDE = FirstHand.WIDE, OPEN = FirstHand.OPEN,
            CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED;
    /** Flat, fingers up: whoever it's on gets the whole hand. */
    private static final FirstHand PALM = AHEAD.by(.02, .04, -.04).turned(-22, 0);
    /** On the ground, or pushing at it. */
    private static final FirstHand DOWN = AHEAD.by(.06, -.22, .08).turned(28, 0);
    /** Off to one side of the view, letting it out that way. */
    private static final FirstHand ASIDE = OPEN.by(.24, .02, 0).turned(8, -20);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // A vent opens them: the arms go after the chest, and hang there a moment.
        score(RAD_OPEN, 0).arms(0, both(-1.0, -.7, 0), null).arms(2, both(-.5, .1, 1.5), Ease.SNAP).arms(6, both(-.4, .1, 1.3), Ease.SMOOTH).arms(16, both(-.1, 0, .2), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, ASIDE, ASIDE, Ease.SNAP).hands(6, ASIDE.by(.05, -.04, 0), ASIDE.by(.05, -.05, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(RAD_HOLD_IN, 0).arms(0, both(-.8, -.4, .1), null).arms(3, arms(-1.05, -1.0, 0, -.85, -1.05, 0), Ease.SNAP).arms(12, arms(-1.1, -1.12, 0, -.9, -1.15, 0), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, CHEST.by(-.1, .06, 0), CHEST.by(-.06, -.04, .02), Ease.SNAP).hands(12, CHEST.by(-.13, .07, .02), CHEST.by(-.09, -.03, .04), Ease.SMOOTH);
        score(RAD_SAG, 0).arms(0, both(-.7, 0, .4), null).arms(5, both(-.55, -.05, .04), Ease.SMOOTH).arms(10, both(-.42, 0, .06), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(5, LOW.by(-.12, -.04, 0), LOW.by(-.12, -.08, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        // The line: one arm, held at the wrist by the other.
        score(RAD_BEAM, 1).arms(0, arms(-1.1, .5, .1, -.9, -.6, 0), null).arms(2.5, arms(-1.57, .02, 0, -1.3, -.85, 0), Ease.SNAP).arms(12, arms(-1.57, 0, 0, -1.28, -.88, 0), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2.5, AHEAD.by(-.04, .06, -.06), CHEST.by(-.1, .1, -.16), Ease.SNAP).hands(12, AHEAD.by(-.04, .08, .02), CHEST.by(-.1, .11, -.1), Ease.SMOOTH);
        score(RAD_DOWN, 0).arms(0, both(-.8, 0, .2), null).arms(3, both(-.12, 0, .34), Ease.SNAP).hands(0, CHEST, CHEST, null).hands(3, DOWN.by(.14, -.02, .02), DOWN.by(.14, -.04, .04), Ease.SNAP);
        score(RAD_FINGER, 1).arms(0, arms(-.6, 0, .1, -.1, 0, .1), null).arms(5, arms(-1.5, -.04, 0, -.62, -.5, .1), Ease.SMOOTH).hands(0, LOW, GONE, null).hands(5, AHEAD.by(-.06, .02, -.02), GONE, Ease.SMOOTH);
        score(RAD_COIL, 0).arms(0, both(-.4, 0, .2), null).arms(4, both(.5, .1, .3), Ease.SNAP).arms(16, both(.75, .1, .4), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(4, DOWN.by(.12, 0, 0), DOWN.by(.12, 0, 0), Ease.SNAP).hands(16, DOWN.by(.14, -.06, .04), DOWN.by(.14, -.06, .04), Ease.SMOOTH);
        score(RAD_BOUND, 0).arms(0, both(-.9, 0, .2), null).arms(3, both(.9, .05, .3), Ease.SNAP).arms(16, both(.3, 0, .3), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, WIDE, WIDE, Ease.SNAP).hands(16, LOW, LOW, Ease.SMOOTH);
        score(RAD_LET_DOWN, 0).arms(0, both(-.8, 0, .1), null).arms(6, both(-1.0, -.1, .12), Ease.SMOOTH).hands(0, OPEN, OPEN, null).hands(6, DOWN, DOWN.by(0, -.03, .03), Ease.SMOOTH);
        score(RAD_LAND, 0).arms(0, both(-1.6, 0, .4), null).arms(1.5, arms(-1.05, .15, 0, .3, 0, 1.2), Ease.DRIVE).arms(6, arms(-1.05, .15, 0, .2, 0, 1.05), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, RAISED, RAISED, null).hands(1.5, DOWN.by(-.12, .02, -.04), GONE, Ease.DRIVE).hands(6, DOWN.by(-.12, .03, -.03), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(RAD_THROW_OPEN, .3).arms(0, both(-1.1, -.6, 0), null).arms(2, arms(-1.5, .5, .3, -1.35, .55, .4), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, PALM.by(.16, .04, 0), PALM.by(.16, .02, .04), Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        // Up, and then round them.
        score(RAD_BELL, 0).arms(0, both(-2.7, -.1, .2), null).arms(3, both(-3.0, -.1, .1), Ease.SMOOTH).arms(6, both(-.5, .1, .7), Ease.DRIVE).arms(16, EASY, Ease.SMOOTH)
                .hands(0, RAISED, RAISED, null).hands(3, RAISED.by(-.1, .1, 0), RAISED.by(-.1, .1, 0), Ease.SMOOTH).hands(6, DOWN.by(.2, 0, 0), DOWN.by(.2, 0, 0), Ease.DRIVE).hands(16, LOW, LOW, Ease.SMOOTH);
        score(RAD_GIVE_HERE, 1).arms(0, arms(-.6, 0, .2, -.2, 0, .2), null).arms(4, arms(-1.45, 0, .05, -.5, -.6, .1), Ease.SMOOTH).arms(16, arms(-1.0, -.8, .1, -1.0, -.85, 0), Ease.SMOOTH).arms(26, EASY, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(4, OPEN.by(-.1, .02, -.1), GONE, Ease.SMOOTH).hands(16, CHEST, CHEST.by(0, -.06, 0), Ease.SMOOTH).hands(26, LOW, LOW, Ease.SMOOTH);
        score(RAD_SWEEP, .6).arms(0, arms(-1.5, .8, .1, -.3, 0, .5), null).arms(RadMotion.SWEPT, arms(-1.5, -.8, 0, .3, 0, .6), Ease.SMOOTH).arms(RadMotion.SWEPT + 4, EASY, Ease.SMOOTH)
                .hands(0, ASIDE, GONE, null).hands(RadMotion.SWEPT, PALM.by(-.42, .02, 0), GONE, Ease.SMOOTH).hands(RadMotion.SWEPT + 4, LOW, LOW, Ease.SMOOTH);
        score(RAD_JAB, 1).arms(0, arms(-.7, .3, .2, -1.1, -.5, 0), null).arms(1.5, arms(-1.57, 0, 0, .4, 0, .3), Ease.DRIVE).arms(6, arms(-1.52, 0, 0, .3, 0, .3), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, FirstHand.HIP, CHEST, null).hands(1.5, AHEAD.by(-.08, .08, -.14), GONE, Ease.DRIVE).hands(6, AHEAD.by(-.07, .07, -.1), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // In, and out with a piece of it.
        score(RAD_REACH_IN, .3).arms(0, arms(-.5, 0, .1, -.3, 0, .1), null).arms(4, arms(-1.0, -1.15, 0, -.7, -.7, .1), Ease.SNAP).arms(8, arms(-2.1, .35, .5, -1.0, -.5, .1), Ease.DRIVE)
                .hands(0, LOW, LOW, null).hands(4, CHEST.by(-.1, 0, .06), CHEST.by(.06, -.1, 0), Ease.SNAP).hands(8, OPEN.by(0, .08, -.02), LOW, Ease.DRIVE);
        score(RAD_THROW, .5).arms(0, arms(-2.6, .5, .5, -1.3, -.2, .1), null).arms(2, arms(-1.1, -.5, 0, .4, 0, .4), Ease.DRIVE).arms(10, EASY, Ease.SMOOTH)
                .hands(0, RAISED, OPEN, null).hands(2, AHEAD.by(-.12, 0, -.14), GONE, Ease.DRIVE).hands(10, LOW, LOW, Ease.SMOOTH);
        score(RAD_DROP, 0).arms(0, arms(-1.2, -.4, 0, -1.2, -.4, 0), null).arms(2, both(-.5, 0, .3), Ease.SNAP).arms(12, both(-.6, 0, 1.0), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, DOWN, DOWN, Ease.SNAP).hands(12, ASIDE, ASIDE, Ease.SMOOTH);
        score(RAD_LEAVE, 0).arms(0, arms(-.8, -.5, 0, -.4, 0, .2), null).arms(2.5, arms(1.15, .2, .3, -1.1, -.3, 0), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(2.5, GONE, OPEN, Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        score(RAD_SWALLOW, .3).arms(0, both(-.4, 0, .2), null).arms(5, both(-1.1, .4, .7), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(5, ASIDE.by(-.06, .06, -.02), ASIDE.by(-.06, .04, 0), Ease.SMOOTH);
        score(RAD_STEADY, 0).arms(0, both(-1.0, -.8, 0), null).arms(8, both(-1.15, -.5, .1), Ease.SMOOTH).arms(18, both(-.3, 0, .2), Ease.SMOOTH).arms(24, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(8, OPEN.by(-.1, -.04, .02), OPEN.by(-.1, -.06, .04), Ease.SMOOTH).hands(18, DOWN, DOWN, Ease.SMOOTH).hands(24, LOW, LOW, Ease.SMOOTH);
        score(RAD_KNEES, 0).arms(0, both(-.8, .2, 1.4), null).arms(5, both(-.8, -.15, .05), Ease.SMOOTH).hands(0, ASIDE, ASIDE, null).hands(5, DOWN.by(.02, -.04, .04), DOWN.by(.04, -.07, .06), Ease.SMOOTH);

        // Hot Hands. It lands, and it's off them again.
        score(RAD_PUSH, 1).arms(0, arms(-.9, .5, .2, -.9, -.4, .1), null).arms(1.5, arms(-1.57, 0, 0, .3, .1, .3), Ease.DRIVE).arms(4, arms(-1.0, .3, .3, -.5, 0, .3), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, CHEST, OPEN.by(.06, -.1, .04), null).hands(1.5, PALM.by(-.1, .04, -.14), GONE, Ease.DRIVE).hands(4, OPEN.by(.1, -.06, .1), LOW, Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        score(RAD_SLAP, 1).arms(0, arms(-1.0, -.3, .1, -1.2, .9, .6), null).arms(1.5, arms(-.3, 0, .4, -1.5, -.75, 0), Ease.DRIVE).arms(4, arms(-.5, 0, .3, -1.0, -.9, 0), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.06, -.1, .04), ASIDE, null).hands(1.5, LOW, PALM.by(-.42, .02, -.06), Ease.DRIVE).hands(4, LOW, CHEST.by(-.14, .06, 0), Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        score(RAD_BOTH, 1).arms(0, both(-.8, .1, .2), null).arms(2.5, both(-.7, .3, .3), Ease.SMOOTH).arms(4, both(-1.57, -.12, 0), Ease.DRIVE).arms(8, both(-1.5, -.1, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2.5, CHEST.by(.08, -.02, .08), CHEST.by(.08, -.02, .08), Ease.SMOOTH).hands(4, PALM.by(-.1, .04, -.14), PALM.by(-.1, .02, -.12), Ease.DRIVE)
                .hands(8, PALM.by(-.08, .02, -.08), PALM.by(-.08, 0, -.06), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(RAD_SHIN, 0).arms(0, arms(-.5, .4, .3, -.8, -.3, .1), null).arms(1.5, arms(-1.25, -.35, 0, .5, 0, .7), Ease.DRIVE).arms(4, arms(-.7, .2, .3, .2, 0, .5), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, FirstHand.HIP, OPEN, null).hands(1.5, DOWN.by(-.12, 0, -.12), GONE, Ease.DRIVE).hands(4, LOW, GONE, Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        // Out of one side; the arm on the other is pulled in. The right hand's side for one, the left's for the other.
        score(RAD_SIDE_LEFT, 0).arms(0, both(-.8, -.6, 0), null).arms(1.5, arms(-.15, 0, 1.55, -1.0, -.8, 0), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.5, ASIDE.by(.02, 0, 0), CHEST, Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        score(RAD_SIDE_RIGHT, 0).arms(0, both(-.8, -.6, 0), null).arms(1.5, arms(-1.0, -.8, 0, -.15, 0, 1.55), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.5, CHEST, ASIDE.by(.02, 0, 0), Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        // Caught, and then leaned on.
        score(RAD_TAKE, 1).arms(0, arms(-1.3, .5, .2, -.6, -.3, .1), null).arms(2, arms(-1.2, .1, .1, -.9, -.5, 0), Ease.SNAP).arms(5, arms(-1.57, -.08, 0, -1.35, -.75, 0), Ease.DRIVE).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(2, PALM.by(.02, .02, .12), CHEST, Ease.SNAP).hands(5, PALM.by(-.06, .05, -.12), CHEST.by(-.08, .12, -.14), Ease.DRIVE).hands(14, LOW, LOW, Ease.SMOOTH);
    }

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case RAD_CUP, RAD_PALMS, RAD_FLARE, RAD_GRIP, RAD_RAISE, RAD_POINT, RAD_LAUNCH, RAD_DIVE, RAD_AWAKEN -> true;
            default -> SCORES.containsKey(pose);
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        float heat = Mth.sin(ageInTicks * 1.9F) * .02F;
        Score s = SCORES.get(pose);
        if (s != null) {
            pose(s, s.arms(age), aimX, aimY, main, off, inward, work(pose, ageInTicks));
            legs(model, pose, age, ageInTicks, inward);
            return;
        }
        switch (pose) {
            case RAD_CUP -> {
                // Both palms cupped round the core in front of the chest, trembling as it swells.
                float close = move(age, 0, RadMotion.CUPPED, Ease.SMOOTH);
                set(model.rightArm, -1.15F + heat, Mth.lerp(close, -.2F, -.55F), .05F);
                set(model.leftArm, -1.15F - heat, Mth.lerp(close, .2F, .55F), -.05F);
            }
            case RAD_PALMS -> {
                // Both palms thrust out along the aim, heels together, holding the heat on the target.
                float drive = move(age, 0, RadMotion.DRIVEN, Ease.SNAP);
                set(model.rightArm, Mth.lerp(drive, -1.0F, aimX) + heat, aimY - .2F, .04F);
                set(model.leftArm, Mth.lerp(drive, -1.0F, aimX) - heat, aimY + .2F, -.04F);
            }
            case RAD_FLARE -> {
                // The arms flung wide and up, chest thrown out: the core letting go; then they drop, spent.
                float fling = move(age, 0, RadMotion.FLUNG, Ease.SNAP) - .45F * move(age, RadMotion.OPEN, RadMotion.SPENT, Ease.SMOOTH);
                set(model.rightArm, Mth.lerp(fling, -.6F, -.45F), 0, Mth.lerp(fling, .3F, 1.55F) + heat);
                set(model.leftArm, Mth.lerp(fling, -.6F, -.45F), 0, -Mth.lerp(fling, .3F, 1.55F) - heat);
            }
            case RAD_GRIP -> {
                // One fist takes hold of the foe's collar at arm's length; the other drawn back at the ribs.
                float reach = move(age, 0, RadMotion.GRIPPED, Ease.SNAP);
                set(main, Mth.lerp(reach, -.5F, aimX + .1F) + heat, aimY + inward * .05F, -.08F * inward);
                set(off, -.55F, -inward * .1F, inward * .32F);
            }
            case RAD_RAISE -> {
                // The core raised overhead in both hands.
                float lift = move(age, 0, RadMotion.RAISED, Ease.SMOOTH);
                // Apart above the head, so the core sits over it and the fists never cross the face.
                set(model.rightArm, Mth.lerp(lift, -1.1F, -3.15F) + heat, -.1F, Mth.lerp(lift, .2F, .4F));
                set(model.leftArm, Mth.lerp(lift, -1.1F, -3.15F) - heat, .1F, -Mth.lerp(lift, .2F, .4F));
            }
            case RAD_POINT -> {
                // Two fingers flicked straight at the target; the other hand low.
                float flick = Mth.sin(Beats.between(age, 0, RadMotion.FLICKED) * Mth.PI) * .18F;
                set(main, aimX - flick, aimY, -.05F * inward);
                set(off, .2F, -inward * .4F, inward * .5F);
            }
            case RAD_LAUNCH -> {
                // Palms driven down at the blast, then flung down and back behind as it throws the body up.
                float out = move(age, 0, RadMotion.LAUNCHED, Ease.SNAP);
                set(model.rightArm, Mth.lerp(out, -.5F, .55F), 0, Mth.lerp(out, .15F, .35F));
                set(model.leftArm, Mth.lerp(out, -.5F, .55F), 0, -Mth.lerp(out, .15F, .35F));
            }
            case RAD_DIVE -> {
                // Both fists driven down ahead along the dive, close together.
                float down = move(age, 0, RadMotion.DIVING, Ease.SNAP);
                set(model.rightArm, Mth.lerp(down, -2.6F, -1.0F) + heat, -.2F, .05F);
                set(model.leftArm, Mth.lerp(down, -2.6F, -1.0F) - heat, .2F, -.05F);
            }
            case RAD_AWAKEN -> {
                // Hands clenched tight at the belly round a core that will not stop, shaking harder; flung wide and
                // up as it breaks out.
                float shake = Mth.sin(ageInTicks * 2.4F) * .05F * Beats.between(age, 0, RadMotion.BREAKING);
                float open = move(age, RadMotion.BREAKING, RadMotion.AWAKENED, Ease.SNAP);
                // Wide is a side swing with the arm low (Flare's way): a side swing on an arm already forward barely moves it.
                set(model.rightArm, Mth.lerp(open, -.75F, -.5F) + shake, Mth.lerp(open, -.6F, 0), Mth.lerp(open, .05F, 1.95F));
                set(model.leftArm, Mth.lerp(open, -.75F, -.5F) - shake, Mth.lerp(open, .6F, 0), -Mth.lerp(open, .05F, 1.95F));
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Score s = SCORES.get(pose);
        if (s != null) {
            Hands h = s.hands(age);
            (main ? h.main() : h.off()).by(0, work(pose, time) * (main ? .3 : -.3), 0).apply(stack, side);
            return;
        }
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        float heat = Mth.sin(time * 1.9F) * .005F;
        switch (pose) {
            case RAD_CUP -> {
                float close = move(age, 0, RadMotion.CUPPED, Ease.SMOOTH);
                spread = Mth.lerp(close, .34F, .2F); height = -.42F + heat; depth = -.42F; pitch = -95; yaw = -10 * close; roll = side * 30 * close;
            }
            case RAD_PALMS -> {
                float drive = move(age, 0, RadMotion.DRIVEN, Ease.SNAP);
                spread = .22F; height = -.36F + heat; depth = -.3F - .24F * drive; pitch = -92; roll = -side * 70;
            }
            case RAD_FLARE -> {
                float fling = move(age, 0, RadMotion.FLUNG, Ease.SNAP) - .45F * move(age, RadMotion.OPEN, RadMotion.SPENT, Ease.SMOOTH);
                spread = .45F + .2F * fling; height = -.45F + .1F * fling; depth = -.38F; pitch = -80 - 30 * fling; yaw = -side * 25 * fling;
            }
            case RAD_GRIP -> {
                float reach = move(age, 0, RadMotion.GRIPPED, Ease.SNAP);
                if (main) { spread = .28F; height = -.4F; depth = -.32F - .26F * reach; pitch = -92; yaw = 8; }
                else { spread = .6F; height = -.7F; pitch = -50; }
            }
            case RAD_RAISE -> {
                float lift = move(age, 0, RadMotion.RAISED, Ease.SMOOTH);
                spread = Mth.lerp(lift, .3F, .5F); height = Mth.lerp(lift, -.45F, .26F) + heat; depth = -.4F; pitch = Mth.lerp(lift, -95, -168);
            }
            case RAD_POINT -> {
                float flick = Mth.sin(Beats.between(age, 0, RadMotion.FLICKED) * Mth.PI);
                if (main) { spread = .28F; height = -.36F; depth = -.5F - .05F * flick; pitch = -92 + 8 * flick; yaw = 6; }
                else { spread = .56F; height = -.62F; pitch = -50; }
            }
            case RAD_LAUNCH -> {
                // Palms down at the blast, then gone down out of sight as the body is thrown up.
                float out = move(age, 0, RadMotion.LAUNCHED, Ease.SNAP);
                spread = .4F; height = -.5F - .35F * out; depth = -.36F; pitch = -130 - 30 * out;
            }
            case RAD_DIVE -> {
                // Both fists ahead and low along the dive.
                float down = move(age, 0, RadMotion.DIVING, Ease.SNAP);
                spread = Mth.lerp(down, .34F, .18F); height = -.38F + heat; depth = -.48F; pitch = -100 - 20 * down;
            }
            case RAD_AWAKEN -> {
                // Clenched low at the belly, shaking harder; flung out past the top corners as it breaks out.
                float shake = Mth.sin(time * 2.4F) * .012F * Beats.between(age, 0, RadMotion.BREAKING);
                float open = move(age, RadMotion.BREAKING, RadMotion.AWAKENED, Ease.SNAP);
                spread = Mth.lerp(open, .24F, .7F) + shake; height = Mth.lerp(open, -.62F, -.2F) + shake;
                depth = -.38F; pitch = Mth.lerp(open, -70, -120); yaw = -side * 25 * open;
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /** The more there is in them the more it shakes; with it gone there's only breathing. */
    private static float work(ArmPose pose, float time) {
        return switch (pose) {
            case RAD_HOLD_IN, RAD_SWALLOW, RAD_REACH_IN, RAD_COIL -> .05F * Mth.sin(time * 1.9F);
            case RAD_BEAM, RAD_DOWN, RAD_SWEEP -> .025F * Mth.sin(time * 2.3F);
            case RAD_FINGER -> .006F * Mth.sin(time * .5F);
            default -> .012F * Mth.sin(time * .2F);
        };
    }
    /** Off the ground the legs are theirs to fold; on it they stand where the body puts them. */
    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time, float in) {
        ModelPart right = model.rightLeg, left = model.leftLeg;
        switch (pose) {
            case RAD_DOWN -> { right.xRot = .12F + .08F * Mth.sin(time * .3F); left.xRot = -.35F + .08F * Mth.sin(time * .3F + 2); right.zRot = .08F; left.zRot = -.08F; }
            case RAD_BOUND -> { float k = move(age, 0, 3, Ease.SNAP) * (1 - move(age, 9, 16, Ease.SMOOTH)); right.xRot = .95F * k; left.xRot = .6F * k; }
            case RAD_DROP -> { float k = move(age, 0, 2, Ease.SNAP) * (1 - move(age, 5, 12, Ease.SMOOTH)); right.xRot = -1.2F * k; left.xRot = -1.35F * k; }
            case RAD_BELL -> { float k = move(age, 3, 6, Ease.DRIVE) * (1 - move(age, 8, 16, Ease.SMOOTH)); right.xRot = -.6F * k; left.xRot = -.35F * k; }
            default -> { return; }
        }
        model.rightPants.copyFrom(right);
        model.leftPants.copyFrom(left);
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart part, float x, float y, float z) {
        part.xRot = x;
        part.yRot = y;
        part.zRot = z;
    }
}
