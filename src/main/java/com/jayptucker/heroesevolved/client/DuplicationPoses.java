package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.duplication.DuplicationMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationMotion.*;

/**
 * Duplication's hands on {@link com.jayptucker.heroesevolved.duplication.DuplicationMotion}'s beats, in third person
 * ({@link #third}) and first ({@link #first}), in {@link AuroraPoses}' conventions. A hand here is always doing something
 * with somebody: pushing off them, holding on to them, waiting for theirs. The same arms are the player's and every one of
 * theirs.
 */
public final class DuplicationPoses {
    private DuplicationPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("DUP_"); }
    /** Whether they are waking just now and drawn a step to each side of where they are. */
    public static boolean apart(net.minecraft.world.entity.Entity who) {
        return ClientArmPoseState.get(who.getId()) == ArmPose.DUP_AWAKEN && Math.abs(DuplicationMotion.aside(ClientArmPoseState.ageTicks(who.getId()))) > .05;
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        third(model, pose, ClientArmPoseState.ageTicks(id), time, aimX, aimY, main, off, in);
    }

    /**
     * One of a player drawn on a model of ours ({@link PaperFigure}), {@code age} ticks into {@code pose}, on legs that are
     * running by {@code run} (0 to 1) at {@code stride}. {@code mirrored}: the other way round, as in a mirror.
     */
    public static Consumer<PlayerModel<?>> doing(AbstractClientPlayer who, ArmPose pose, float age, float stride, float run, boolean mirrored) {
        float in = (who.getMainArm() == HumanoidArm.RIGHT ? -1 : 1) * (mirrored ? -1 : 1);
        return m -> {
            if (run > 0) {
                m.rightLeg.xRot = Mth.cos(stride) * 1.15F * run;
                m.leftLeg.xRot = -Mth.cos(stride) * 1.15F * run;
                m.rightArm.xRot = -Mth.cos(stride) * .9F * run;
                m.leftArm.xRot = Mth.cos(stride) * .9F * run;
            }
            if (pose != null && owns(pose)) {
                third(m, pose, age, age, -Mth.HALF_PI, 0, in < 0 ? m.rightArm : m.leftArm, in < 0 ? m.leftArm : m.rightArm, in);
                BodyMotion.bend(m, DuplicationMotion.body(pose, age).grounded(1 - run), -in);
            } else BodyMotion.bend(m, BodyPose.torso(10 * run, 0, 0).grounded(1 - run), -in);
        };
    }

    /** Hand in hand with the next on each side: arms out and down, by {@code spread} from hanging. */
    public static Consumer<PlayerModel<?>> linked(float spread, float stride, float run, float fold) {
        return m -> {
            m.rightLeg.xRot = Mth.cos(stride) * .9F * run;
            m.leftLeg.xRot = -Mth.cos(stride) * .9F * run;
            m.rightArm.zRot = spread;
            m.leftArm.zRot = -spread;
            BodyMotion.bend(m, BodyPose.torso(fold, 0, 0).grounded(1 - run), 1);
        };
    }

    /** Doing what they are doing this moment, as their own body is drawn doing it. */
    public static Consumer<PlayerModel<?>> like(AbstractClientPlayer who, float partial) {
        return m -> {
            com.jayptucker.heroesevolved.client.effects.Likeness.hold(m, who);
            m.crouching = who.isCrouching();
            m.riding = who.isPassenger();
            m.attackTime = who.getAttackAnim(partial);
            float body = Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot), head = Mth.rotLerp(partial, who.yHeadRotO, who.yHeadRot);
            m.prepareMobModel(cast(who), who.walkAnimation.position(partial), who.walkAnimation.speed(partial), partial);
            posed(m, who, who.walkAnimation.position(partial), who.walkAnimation.speed(partial), who.tickCount + partial, Mth.wrapDegrees(head - body), who.getViewXRot(partial));
        };
    }
    @SuppressWarnings("unchecked") private static <T extends net.minecraft.world.entity.LivingEntity> T cast(AbstractClientPlayer who) { return (T) who; }
    @SuppressWarnings("unchecked") private static void posed(PlayerModel<?> m, AbstractClientPlayer who, float at, float speed, float age, float yaw, float pitch) { ((PlayerModel<AbstractClientPlayer>) m).setupAnim(who, at, speed, age, yaw, pitch); }

    private static void third(PlayerModel<?> model, ArmPose pose, float age, float time, float aimX, float aimY,
                              ModelPart main, ModelPart off, float in) {
        float breath = Mth.sin(time * .19F) * .02F;
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // ---- The step out
            case DUP_STEP_OUT -> {
                // Both palms on whoever that was, at the main side; pushed off; and let hang.
                float lay = move(age, -.5F, 3, Ease.SNAP), push = move(age, 3, 6, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.15F * lay, 0), -in * .5F * lay * (1 - rest), -in * Mth.lerp(push, .25F, .95F) * lay * (1 - rest));
                set(off, Mth.lerp(rest, -1.3F * lay, 0), in * Mth.lerp(push, .95F, .45F) * lay * (1 - rest), in * .08F);
            }
            case DUP_POINT -> {
                float out = move(age, -.6F, 4, Ease.SNAP);
                set(main, Mth.lerp(out, -.5F, aimX) + breath * .5F, aimY * out, 0);
                // The other hand behind: come on, this way.
                set(off, .35F * out, 0, in * (.3F * out + breath));
            }
            case DUP_SEND -> {
                float push = move(age, 0, 3, Ease.DRIVE), rest = move(age, 5, 11, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(push, -.55F, -1.42F), -.1F), in * .1F * (1 - rest), 0);
                set(off, .35F * push * (1 - rest), 0, in * .25F * (1 - rest));
            }
            case DUP_LEAVE -> {
                float down = move(age, 0, 4, Ease.SNAP), again = move(age, 4, 7, Ease.SMOOTH) * (1 - move(age, 7, 10, Ease.SNAP)), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.15F * down - .3F * again, -.12F), in * .15F * (1 - rest), 0);
                set(off, .2F * down * (1 - rest), 0, in * .3F * down * (1 - rest));
            }
            case DUP_LET_GO -> {
                float hold = move(age, -.6F, 2, Ease.SNAP), open = move(age, 3, 6, Ease.SNAP), rest = move(age, 7, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.55F * hold, 0), in * Mth.lerp(open, .1F, -.35F) * (1 - rest), -in * .3F * open * (1 - rest));
                set(off, .7F * hold * (1 - rest), 0, in * Mth.lerp(open, .4F, 1.1F) * hold * (1 - rest));
            }
            case DUP_STEP_UP -> {
                float up = move(age, 0, 3, Ease.SNAP), rest = move(age, 7, 14, Ease.SMOOTH);
                set(main, Mth.lerp(up, .5F, -2.6F) * (1 - .75F * rest), 0, -in * .25F * up);
                set(off, Mth.lerp(up, .5F, -2.1F) * (1 - .75F * rest), 0, in * .5F * up);
                float drive = 1 - rest;
                set(leg, Mth.lerp(up, -1.25F, .25F) * drive, 0, 0);
                set(stand, Mth.lerp(up, -.3F, -1.15F) * drive, 0, 0);
            }
            case DUP_UNDER -> {
                float low = move(age, 0, 2.5F, Ease.SNAP), up = move(age, 2.5F, 5.5F, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(up, Mth.lerp(low, -1.9F, -1.65F), -3.0F), 0);
                set(main, x, 0, -in * .14F * (1 - rest));
                set(off, x, 0, in * .14F * (1 - rest));
            }
            case DUP_UNDER_HELD -> {
                set(main, -2.75F + breath, in * .1F, -in * .32F);
                set(off, -2.75F - breath, -in * .1F, in * .32F);
            }
            case DUP_TALL -> {
                float even = wave(age, 23, .16F);
                set(main, -.15F, 0, -in * (.75F + even));
                set(off, -.15F, 0, in * (.75F - even));
            }
            case DUP_CHARGE -> {
                float tuck = move(age, -.6F, 2, Ease.SNAP);
                set(main, -.9F * tuck, in * .95F * tuck, 0);
                set(off, Mth.lerp(tuck, 0, -.6F) + wave(age, 7, .35F), -in * .5F * tuck, in * .1F);
            }

            // ---- The blow in step
            case DUP_TOGETHER, DUP_TOGETHER_LATE -> {
                boolean late = pose == ArmPose.DUP_TOGETHER_LATE;
                float hit = late ? 3 : STRIKE;
                float back = late ? 1 : move(age, 0, WOUND, Ease.SMOOTH), out = move(age, hit - 2.4F, hit, Ease.DRIVE), rest = move(age, hit + 4, hit + 8, Ease.SMOOTH);
                // Up and back beside the ear, elbow high; the other arm out in front to measure it, then torn back.
                set(main, Mth.lerp(rest, Mth.lerp(out, Mth.lerp(back, -.5F, -2.35F), -1.42F), -.15F), in * Mth.lerp(out, -.15F * back, .12F) * (1 - rest), -in * .45F * back * (1 - out));
                set(off, Mth.lerp(rest, Mth.lerp(out, -1.35F * back, .75F), 0), -in * .15F * back * (1 - out), in * .22F * out * (1 - rest));
            }
            case DUP_LIFT -> {
                float up = move(age, 0, UP, Ease.SMOOTH), strain = Mth.sin(time * 2.1F) * .02F * Beats.settled(age, UP);
                set(main, Mth.lerp(up, -1.2F, -2.95F) + strain, 0, -in * Mth.lerp(up, .1F, .24F));
                set(off, Mth.lerp(up, -1.2F, -2.95F) - strain, 0, in * Mth.lerp(up, .1F, .24F));
            }
            case DUP_THROW -> {
                float over = move(age, 0, 3, Ease.DRIVE), rest = move(age, 7, 14, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(over, -3.05F, -1.05F), 0);
                set(main, x, in * .08F * over * (1 - rest), -in * .12F * (1 - rest));
                set(off, x, -in * .08F * over * (1 - rest), in * .12F * (1 - rest));
            }
            case DUP_HEAVE -> {
                float up = move(age, 2, 5, Ease.DRIVE), rest = move(age, 11, 16, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(up, -1.05F, -3.05F), -.6F);
                set(main, x, 0, -in * Mth.lerp(up, .06F, .3F));
                set(off, x, 0, in * Mth.lerp(up, .06F, .3F));
            }
            case DUP_HEELS -> {
                float tuck = move(age, -.5F, 4, Ease.SNAP), kick = move(age, 5, 8, Ease.DRIVE);
                set(main, Mth.lerp(kick, -1.5F * tuck, -.6F), 0, -in * Mth.lerp(kick, .1F, 1.25F));
                set(off, Mth.lerp(kick, -1.5F * tuck, -.6F), 0, in * Mth.lerp(kick, .1F, 1.25F));
                float legs = Mth.lerp(kick, -1.9F * tuck, -.95F);
                set(leg, legs, 0, -in * .04F);
                set(stand, legs, 0, in * .04F);
            }
            case DUP_LINE -> {
                // An arm behind the back of the next one, on both sides.
                float on = move(age, -.6F, 3, Ease.SNAP);
                set(main, -.35F * on, 0, -in * 1.15F * on);
                set(off, -.35F * on, 0, in * 1.15F * on);
            }
            case DUP_SWEEP, DUP_LOW -> {
                float go = move(age, 0, pose == ArmPose.DUP_LOW ? 3 : 4, Ease.DRIVE), rest = move(age, 8, 13, Ease.SMOOTH);
                // One hand down on the floor for it all to go round.
                set(off, Mth.lerp(rest, Mth.lerp(go, -.9F, -1.35F), 0), 0, in * .18F * (1 - rest));
                set(main, Mth.lerp(rest, Mth.lerp(go, -.7F, .35F), 0), 0, -in * Mth.lerp(go, .3F, .9F) * (1 - rest));
            }
            case DUP_MEET -> {
                float wide = move(age, -.6F, 1.5F, Ease.SNAP), shut = move(age, 1.5F, 4, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.35F * wide, 0), in * Mth.lerp(shut, -.95F, .5F) * wide * (1 - rest), 0);
                set(off, Mth.lerp(rest, -1.35F * wide, 0), -in * Mth.lerp(shut, -.95F, .5F) * wide * (1 - rest), 0);
            }

            // ---- Which one they are in
            case DUP_CHANGE -> {
                // Turned over in front of them, first one and then the other: these.
                float up = move(age, -.5F, 2, Ease.SNAP), rest = move(age, 4, 10, Ease.SMOOTH);
                set(main, -.95F * up * (1 - rest), in * .25F * up * (1 - rest), -in * .05F);
                set(off, -.8F * up * (1 - rest), -in * .25F * up * (1 - rest), in * .05F);
            }
            case DUP_LOOK -> {
                float up = move(age, 0, 6, Ease.SMOOTH);
                set(main, -2.2F * up + breath * .4F, in * .62F * up, 0);
                set(off, -.55F * up, -in * .7F * up, 0);
            }
            case DUP_TWO_WAYS -> {
                float push = move(age, 0, 4, Ease.DRIVE), rest = move(age, 6, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(push, -1.2F, .4F), 0), 0, -in * Mth.lerp(push, .2F, 1.1F) * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(push, .5F, -1.3F), 0), -in * .2F * (1 - rest), in * .15F);
            }
            case DUP_SHUFFLE -> {
                float a = move(age, -.5F, 5, Ease.SNAP), rest = move(age, 8, 14, Ease.SMOOTH);
                set(main, -.5F * a * (1 - rest), in * .5F * a * (1 - rest), -in * .1F);
                set(off, -.35F * a * (1 - rest), 0, in * .8F * a * (1 - rest));
            }

            // ---- The fold
            case DUP_HOME -> {
                float wide = move(age, -.6F, 3, Ease.SNAP), shut = move(age, 3, 8, Ease.SMOOTH), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(shut, -.95F * wide, -1.25F), 0), in * .85F * shut * (1 - rest), -in * 1.05F * wide * (1 - shut));
                set(off, Mth.lerp(rest, Mth.lerp(shut, -.95F * wide, -1.05F), 0), -in * .85F * shut * (1 - rest), in * 1.05F * wide * (1 - shut));
            }
            case DUP_FOLDING -> {
                float shut = move(age, -.5F, 4, Ease.SNAP);
                set(main, -.75F * shut, in * .7F * shut, 0);
                set(off, -.6F * shut, -in * .7F * shut, 0);
            }
            case DUP_FOLDED -> {
                float shut = move(age, -.5F, 5, Ease.SMOOTH);
                set(main, -1.02F * shut + breath * .5F, in * .92F * shut, 0);
                set(off, -.86F * shut + breath * .5F, -in * .98F * shut, 0);
            }
            case DUP_STAIR -> {
                float a = move(age, 0, 3, Ease.SNAP), rest = move(age, 4, 8, Ease.SMOOTH);
                set(main, Mth.lerp(a, .7F, -1.5F) * (1 - .6F * rest), 0, -in * .15F);
                set(off, Mth.lerp(a, -1.5F, .7F) * (1 - .6F * rest), 0, in * .15F);
            }
            case DUP_BENT -> {
                // Hands on the knees.
                set(main, -1.12F, 0, -in * .1F);
                set(off, -1.12F, 0, in * .1F);
            }
            case DUP_PUSHED -> {
                float back = move(age, -.5F, 3, Ease.SNAP), run = move(age, 6, 11, Ease.SMOOTH);
                set(main, Mth.lerp(run, -1.1F * back, .85F), 0, -in * Mth.lerp(run, .85F * back, .3F));
                set(off, Mth.lerp(run, -1.1F * back, .85F), 0, in * Mth.lerp(run, .85F * back, .3F));
            }
            case DUP_SHOVE -> {
                float out = move(age, -.4F, 2.5F, Ease.DRIVE);
                set(main, Mth.lerp(out, -.7F, -1.62F), in * .06F, 0);
                set(off, Mth.lerp(out, -.7F, -1.62F), -in * .06F, 0);
            }

            // ---- Scatter, and what one is told
            case DUP_RING -> {
                // Two fists held together at the chest, thumbs touching; what opens is out there.
                float in1 = move(age, -.5F, 5, Ease.SMOOTH);
                set(main, -1.3F * in1 + breath * .5F, in * .52F * in1, 0);
                set(off, -1.3F * in1 + breath * .5F, -in * .52F * in1, 0);
            }
            case DUP_WALKING -> {
                float on = move(age, 0, 6, Ease.SMOOTH), sw = wave(age, 20, .16F) * on;
                set(main, sw, 0, -in * (.42F * on));
                set(off, -sw, 0, in * (.42F * on));
            }
            case DUP_NET -> {
                float open = move(age, -.5F, 4, Ease.SNAP), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, -1.4F * open * (1 - .5F * rest), 0, -in * .95F * open * (1 - .5F * rest));
                set(off, -1.4F * open * (1 - .5F * rest), 0, in * .95F * open * (1 - .5F * rest));
                set(leg, .35F * open * (1 - rest), 0, -in * .4F * open * (1 - rest));
                set(stand, .35F * open * (1 - rest), 0, in * .4F * open * (1 - rest));
            }
            case DUP_SIT, DUP_ASLEEP -> {
                boolean asleep = pose == ArmPose.DUP_ASLEEP;
                float down = asleep ? 1 : move(age, 0, 5, Ease.SMOOTH);
                set(main, -.62F * down, in * (asleep ? .5F : .12F) * down, 0);
                set(off, -.62F * down, -in * (asleep ? .5F : .12F) * down, 0);
                set(leg, -1.45F * down, in * -.14F * down, 0);
                set(stand, -1.45F * down, in * .14F * down, 0);
            }
            case DUP_KEEP -> {
                float on = move(age, -.5F, 5, Ease.SMOOTH);
                set(main, -1.32F * on + breath * .4F, in * .08F, 0);
                set(off, .45F * on, -in * .45F * on, 0);
            }

            // ---- Tag
            case DUP_JAB -> {
                float out = move(age, -.8F, THERE, Ease.SNAP), rest = move(age, 3.5F, EASED, Ease.SMOOTH);
                set(off, Mth.lerp(rest, Mth.lerp(out, -.9F, aimX + .04F), -.5F), aimY * (1 - rest), 0);
                set(main, Mth.lerp(rest, -1.25F, -.4F), in * .55F * (1 - rest), 0);
            }
            case DUP_HOOK -> {
                float round = move(age, -.4F, THERE + .6F, Ease.DRIVE), rest = move(age, STAYS, 12, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.5F, -.3F), in * Mth.lerp(round, -1.05F, .55F) * (1 - rest), 0);
                set(off, -1.2F * (1 - rest), -in * .6F * (1 - rest), 0);
            }
            case DUP_HAND_ON -> {
                // Back over the shoulder, palm on whoever is there: yours.
                float lay = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 5, 10, Ease.SMOOTH);
                set(off, Mth.lerp(rest, .55F * lay, -.9F), 0, in * .95F * lay * (1 - rest));
                set(main, Mth.lerp(rest, -.8F * lay, -.95F), in * .3F * lay * (1 - rest), 0);
            }
            case DUP_HEEL -> {
                float over = move(age, 0, 3, Ease.SNAP), down = move(age, 3, 6, Ease.DRIVE), rest = move(age, 8, 14, Ease.SMOOTH);
                // One hand still on the back they went over; the other flung out against the leg.
                set(off, Mth.lerp(over, -1.3F, .35F) * (1 - rest), 0, in * .35F * (1 - rest));
                set(main, Mth.lerp(down, -.5F, .55F) * (1 - rest), 0, -in * 1.1F * over * (1 - rest));
                set(leg, Mth.lerp(down, -2.35F * over, -.45F) * (1 - rest), 0, 0);
                set(stand, .3F * over * (1 - rest), 0, in * .05F);
            }
            case DUP_SIDE_LEFT, DUP_SIDE_RIGHT -> {
                boolean mainSide = pose == ArmPose.DUP_SIDE_RIGHT;
                ModelPart lead = mainSide ? main : off, trail = mainSide ? off : main;
                float s = mainSide ? in : -in, dive = move(age, -.6F, 3, Ease.SNAP), rest = move(age, 6, 12, Ease.SMOOTH);
                set(lead, Mth.lerp(rest, -1.9F * dive, -.3F), s * .3F * dive * (1 - rest), -s * .55F * dive * (1 - rest));
                set(trail, Mth.lerp(rest, -.75F * dive, -.3F), -s * .55F * dive * (1 - rest), 0);
            }

            // ---- Getting about
            case DUP_LEG_UP -> {
                float up = move(age, 3, 6, Ease.DRIVE), rest = move(age, 9, 15, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(up, -1.02F, -3), 0);
                set(main, x, in * .36F * (1 - up) * (1 - rest), -in * .2F * up * (1 - rest));
                set(off, x, -in * .36F * (1 - up) * (1 - rest), in * .2F * up * (1 - rest));
            }
            case DUP_VAULT -> {
                float on = move(age, -.5F, 3, Ease.SNAP), away = move(age, 5, 10, Ease.SMOOTH);
                set(main, Mth.lerp(away, -1.75F * on, .5F), 0, -in * .1F);
                set(off, Mth.lerp(away, -1.75F * on, .5F), 0, in * .1F);
                float open = on * (1 - move(age, 9, 15, Ease.SMOOTH));
                set(leg, -.5F * open, 0, -in * .85F * open);
                set(stand, -.5F * open, 0, in * .85F * open);
            }
            case DUP_LADDER -> {
                float reach = wave(age, 8, .55F);
                set(main, -2.45F + reach, 0, -in * .1F);
                set(off, -2.45F - reach, 0, in * .1F);
                set(leg, -.55F - reach * .9F, 0, -in * .06F);
                set(stand, -.55F + reach * .9F, 0, in * .06F);
            }

            // ---- The nodes
            case DUP_WALL -> {
                float up = move(age, -.6F, 3, Ease.SNAP);
                set(main, -1.75F * up + breath, in * .62F * up, 0);
                set(off, -1.55F * up - breath, -in * .62F * up, 0);
            }
            case DUP_SHARES -> {
                float up = move(age, -.5F, 3, Ease.SNAP), level = move(age, 1, 8, Ease.SMOOTH), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, -Mth.lerp(level, .95F, 1.15F) * up * (1 - rest), 0, -in * .32F * up * (1 - rest));
                set(off, -Mth.lerp(level, 1.45F, 1.15F) * up * (1 - rest), 0, in * .32F * up * (1 - rest));
            }
            case DUP_TAKE -> {
                float wide = move(age, -.6F, 4, Ease.SNAP);
                set(main, -.3F * wide, 0, -in * (1.25F * wide + breath));
                set(off, -.3F * wide, 0, in * (1.25F * wide - breath));
            }
            case DUP_CATCH -> {
                float under = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 9, 14, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(under, -2.5F, -1.2F), 0);
                set(main, x, -in * .12F * (1 - rest), 0);
                set(off, x, in * .12F * (1 - rest), 0);
            }
            case DUP_NOW -> {
                float up = move(age, 0, 5, Ease.SNAP), down = move(age, 8, 11, Ease.DRIVE), rest = move(age, 14, 20, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(down, -3.05F * up, -1.25F), 0), 0, -in * .1F * up * (1 - rest));
                set(off, Mth.lerp(down, -.3F * up, .5F) * (1 - rest), 0, in * .4F * up * (1 - rest));
            }

            // ---- A Full House, and what is found
            case DUP_HOUSE -> {
                float hug = move(age, -.5F, 5, Ease.SMOOTH), burst = move(age, 5, 8, Ease.DRIVE), rest = move(age, 16, 24, Ease.SMOOTH);
                set(main, Mth.lerp(burst, -1.2F * hug, -.75F) * (1 - rest), in * .95F * hug * (1 - burst), -in * 1.35F * burst * (1 - rest));
                set(off, Mth.lerp(burst, -1.05F * hug, -.75F) * (1 - rest), -in * .95F * hug * (1 - burst), in * 1.35F * burst * (1 - rest));
            }
            case DUP_BESIDE -> {
                // Each arm is somebody else's: one is at the head, and the other is after something to hold.
                float on = move(age, -.5F, 4, Ease.SNAP), a = wave(age, 13, .3F) * on, b = wave(age, 9, .35F) * on;
                set(main, -2.05F * on + a, in * .6F * on, 0);
                set(off, -.7F * on + b, 0, in * (.75F + .5F * b) * on);
            }
            case DUP_FIVE -> {
                float up = move(age, 0, 4, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -1.1F, -2.55F), 0), 0, -in * .1F * (1 - rest));
                set(off, .25F * up * (1 - rest), 0, in * .2F * (1 - rest));
            }

            // ---- The Signatures, the Supers, and the first time
            case DUP_CHAIN -> {
                float out = move(age, 0, 6, Ease.SMOOTH), spin = Beats.between(age, CHAIN_LINE, CHAIN_GOES), gone = move(age, CHAIN_GOES, CHAIN_GOES + 4, Ease.SNAP), rest = move(age, CHAIN_GOES + 4, CHAIN_GOES + 10, Ease.SMOOTH);
                set(main, -.35F * out * (1 - rest), -in * .15F * spin * (1 - rest), -in * Mth.lerp(gone, 1.35F, 1.05F) * out * (1 - rest));
                set(off, -.2F * spin * (1 - rest), 0, in * (.2F + 1.1F * spin) * out * (1 - rest));
            }
            case DUP_PILE -> {
                float coil = move(age, 0, COILED, Ease.SMOOTH), leap = move(age, COILED, COILED + 3, Ease.SNAP), on = move(age, LANDED - 3, LANDED + 1, Ease.DRIVE);
                set(main, Mth.lerp(on, Mth.lerp(leap, .45F * coil, -2.5F), -1.55F), in * .5F * on, -in * Mth.lerp(on, .55F * leap, .1F));
                set(off, Mth.lerp(on, Mth.lerp(leap, .45F * coil, -2.5F), -1.45F), -in * .5F * on, in * Mth.lerp(on, .55F * leap, .1F));
                if (leap > 0) {
                    set(leg, Mth.lerp(on, .55F * leap, .85F), 0, -in * .3F * leap);
                    set(stand, Mth.lerp(on, .35F * leap, .7F), 0, in * .35F * leap);
                }
            }
            case DUP_ARMS -> {
                // Bent at the hip and out: a loop on each side for the next one's arm.
                float on = move(age, -.6F, 4, Ease.SNAP);
                set(main, -.55F * on, in * .5F * on, -in * .6F * on);
                set(off, -.55F * on, -in * .5F * on, in * .6F * on);
            }
            case DUP_PLUS -> {
                float in1 = move(age, 0, 8, Ease.SMOOTH), out = move(age, 8, 12, Ease.SNAP), rest = move(age, 21, 30, Ease.SMOOTH);
                set(main, Mth.lerp(out, -1.2F * in1, -1.35F) * (1 - rest), in * .5F * in1 * (1 - out), -in * .85F * out * (1 - rest));
                set(off, Mth.lerp(out, -1.2F * in1, -1.35F) * (1 - rest), -in * .5F * in1 * (1 - out), in * .85F * out * (1 - rest));
            }
            case DUP_AWAKEN -> {
                float up = move(age, 0, 4, Ease.SNAP), apart = move(age, AWAKENED, AWAKENED + 3, Ease.SNAP), easy = move(age, AWAKENED + APART, AWAKENED + LOOK, Ease.SMOOTH),
                        hand = move(age, AWAKENED + LOOK + 3, AWAKENED + HANDS, Ease.SMOOTH), into = move(age, AWAKENED + JOINS - 4, AWAKENED + JOINS, Ease.DRIVE), look = move(age, AWAKENED + JOINS + 3, AWAKENED + JOINS + 11, Ease.SMOOTH);
                float dither = age < AWAKENED ? wave(age, 9, .25F) * up : 0;
                // Both hands up, not knowing which of them to use; thrown out; down; and then the off one, to the other's.
                set(main, Mth.lerp(look, Mth.lerp(easy, Mth.lerp(apart, -1.35F * up + dither, -.6F), 0), -1.05F), in * (.2F * up * (1 - apart) + .25F * look), -in * .8F * apart * (1 - easy));
                set(off, Mth.lerp(look, Mth.lerp(hand * (1 - into), Mth.lerp(easy, Mth.lerp(apart, -1.2F * up - dither, -.6F), 0), -1.5F), -1.05F), -in * (.2F * up * (1 - apart) + .25F * look), in * (.8F * apart * (1 - easy) + .1F * hand * (1 - into)));
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ---- First person

    /** Out to what it touches; and waiting at the hip. */
    private static final FirstHand TOUCH = new FirstHand(.36F, -.355F, -.51F, -76, 14, 0), HIP = new FirstHand(.5F, -.6F, -.34F, -76, 4, 0),
            SIDE = new FirstHand(.62F, -.46F, -.46F, -84, -30, 0), GROUND = new FirstHand(.36F, -.7F, -.5F, -52, 14, 0),
            ACROSS = FirstHand.CHEST.by(-.06, .06, -.12).turned(0, 26), OVER = FirstHand.RAISED.by(-.06, .04, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .19) * .005, 0).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case DUP_STEP_OUT -> (main ? FirstHand.LOW.to(SIDE, move(age, -.5F, 3, Ease.SNAP)) : FirstHand.LOW.to(ACROSS.by(-.1, .04, -.06), move(age, -.5F, 3, Ease.SNAP)))
                    .to(FirstHand.GONE, move(age, 6, 12, Ease.SMOOTH));
            case DUP_POINT -> main ? HIP.to(TOUCH.by(.02, -.02, 0), move(age, -.6F, 4, Ease.SNAP)) : FirstHand.GONE;
            case DUP_SEND -> main ? HIP.to(FirstHand.OPEN.by(-.16, -.02, -.04).turned(0, 14), move(age, 0, 3, Ease.DRIVE)).to(FirstHand.GONE, move(age, 5, 11, Ease.SMOOTH)) : FirstHand.GONE;
            case DUP_LEAVE -> main ? FirstHand.LOW.to(GROUND.by(.04, .08 + .05 * move(age, 4, 7, Ease.SMOOTH) * (1 - move(age, 7, 10, Ease.SNAP)), 0), move(age, 0, 4, Ease.SNAP)).to(FirstHand.GONE, move(age, 11, 16, Ease.SMOOTH)) : FirstHand.GONE;
            case DUP_LET_GO -> main ? TOUCH.by(.06, 0, -.02).to(FirstHand.OPEN.by(0, 0, -.04), move(age, 3, 6, Ease.SNAP)).to(FirstHand.GONE, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case DUP_STEP_UP -> GROUND.to(OVER, move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 6, 14, Ease.SMOOTH));
            case DUP_UNDER, DUP_LEG_UP -> GROUND.to(OVER, move(age, 2.5F, 6, Ease.DRIVE)).to(FirstHand.GONE, move(age, 9, 14, Ease.SMOOTH));
            case DUP_UNDER_HELD -> OVER;
            case DUP_TALL, DUP_LINE, DUP_TAKE -> FirstHand.LOW.to(SIDE.by(.04, -.02, 0), move(age, -.6F, 4, Ease.SNAP));
            case DUP_CHARGE -> main ? FirstHand.LOW.to(ACROSS, move(age, -.6F, 2, Ease.SNAP)) : FirstHand.LOW;

            case DUP_TOGETHER, DUP_TOGETHER_LATE -> {
                boolean late = pose == ArmPose.DUP_TOGETHER_LATE;
                float hit = late ? 3 : STRIKE, back = late ? 1 : move(age, 0, WOUND, Ease.SMOOTH), out = move(age, hit - 2.4F, hit, Ease.DRIVE), rest = move(age, hit + 4, hit + 8, Ease.SMOOTH);
                yield main ? HIP.to(FirstHand.RAISED.by(.08, .02, .06), back).to(TOUCH.by(-.02, .02, -.05), out).to(FirstHand.LOW, rest)
                        : FirstHand.LOW.to(TOUCH.by(.08, -.03, 0), back).to(FirstHand.GONE, out);
            }
            case DUP_LIFT -> GROUND.by(0, .06, 0).to(OVER, move(age, 0, UP, Ease.SMOOTH)).by(0, .004 * Math.sin(time * 2.1), 0);
            case DUP_THROW -> OVER.to(TOUCH.by(.04, -.04, -.04), move(age, 0, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH));
            case DUP_HEAVE -> GROUND.to(OVER, move(age, 2, 5, Ease.DRIVE)).to(FirstHand.GONE, move(age, 10, 16, Ease.SMOOTH));
            case DUP_HEELS -> FirstHand.CHEST.to(SIDE, move(age, 5, 8, Ease.DRIVE));
            case DUP_SWEEP, DUP_LOW -> main ? FirstHand.LOW.to(SIDE.by(0, -.08, 0), move(age, 0, 4, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH))
                    : FirstHand.LOW.to(GROUND, move(age, 0, 3, Ease.DRIVE)).to(FirstHand.GONE, move(age, 7, 12, Ease.SMOOTH));
            case DUP_MEET -> SIDE.to(TOUCH.by(-.06, -.02, 0).turned(0, 14), move(age, 1.5F, 4, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));

            case DUP_CHANGE -> FirstHand.GONE.to(FirstHand.OPEN.by(-.02, -.1, .02), move(age, 1, 4, Ease.SNAP)).to(FirstHand.GONE, move(age, 6, 10, Ease.SMOOTH));
            case DUP_LOOK -> FirstHand.GONE;
            case DUP_TWO_WAYS, DUP_SHUFFLE -> main ? TOUCH.by(.1, -.1, .04).to(SIDE, move(age, 0, 5, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 13, Ease.SMOOTH)) : FirstHand.LOW;

            case DUP_HOME -> SIDE.to(ACROSS.by(.02, 0, 0), move(age, 3, 8, Ease.SMOOTH)).to(FirstHand.GONE, move(age, 11, 16, Ease.SMOOTH));
            case DUP_FOLDING, DUP_FOLDED, DUP_RING -> FirstHand.LOW.to(FirstHand.CHEST.by(-.02, .06, -.06), move(age, -.5F, 5, Ease.SMOOTH));
            case DUP_STAIR -> (main ? GROUND.to(TOUCH.by(.12, -.06, 0), move(age, 0, 3, Ease.SNAP)) : TOUCH.by(.12, -.06, 0).to(FirstHand.LOW, move(age, 0, 3, Ease.SNAP))).to(FirstHand.LOW, move(age, 4, 8, Ease.SMOOTH));
            case DUP_BENT -> FirstHand.GONE;
            case DUP_PUSHED -> SIDE.to(FirstHand.GONE, move(age, 6, 11, Ease.SMOOTH));
            case DUP_SHOVE -> HIP.to(FirstHand.OPEN.by(-.06, 0, -.06), move(age, -.4F, 2.5F, Ease.DRIVE));
            case DUP_WALKING -> FirstHand.LOW.by(0, .03 * Math.sin(age * Math.PI / 10) * (main ? 1 : -1), 0);
            case DUP_NET -> FirstHand.LOW.to(GROUND.by(.12, .1, -.06), move(age, -.5F, 4, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH));
            case DUP_SIT, DUP_ASLEEP -> FirstHand.GONE;
            case DUP_KEEP -> main ? FirstHand.LOW.to(TOUCH.by(.06, -.06, .02), move(age, -.5F, 5, Ease.SMOOTH)) : FirstHand.GONE;

            case DUP_JAB -> main ? FirstHand.LOW.by(-.04, .04, 0) : HIP.to(TOUCH, move(age, -.8F, THERE, Ease.SNAP)).to(FirstHand.LOW, move(age, 3.5F, EASED, Ease.SMOOTH));
            case DUP_HOOK -> main ? SIDE.to(ACROSS.by(.02, .06, -.06), move(age, -.4F, THERE + .6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, STAYS, 12, Ease.SMOOTH)) : FirstHand.LOW;
            case DUP_HAND_ON -> main ? FirstHand.LOW.to(HIP, move(age, 5, 10, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.WIDE, move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 10, Ease.SMOOTH));
            case DUP_HEEL -> main ? FirstHand.LOW.to(SIDE, move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH))
                    : GROUND.to(FirstHand.GONE, move(age, 2, 6, Ease.SMOOTH));
            case DUP_SIDE_LEFT, DUP_SIDE_RIGHT -> main == (pose == ArmPose.DUP_SIDE_RIGHT) ? FirstHand.LOW.to(SIDE.by(-.06, .06, 0), move(age, -.6F, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH)) : FirstHand.LOW;

            case DUP_VAULT -> GROUND.by(-.02, .02, 0).to(FirstHand.GONE, move(age, 4, 9, Ease.SMOOTH));
            case DUP_LADDER -> TOUCH.by(.02, .07 * Math.sin(age * Math.PI / 4) * (main ? 1 : -1), .03).turned(24, 0);
            case DUP_WALL -> FirstHand.LOW.to(FirstHand.RAISED.by(-.02, -.1, .02), move(age, -.6F, 3, Ease.SNAP));
            case DUP_SHARES -> FirstHand.LOW.to(FirstHand.OPEN.by(0, main ? -.08 : -.02, 0), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.OPEN.by(0, -.05, 0), move(age, 3, 8, Ease.SMOOTH)).to(FirstHand.GONE, move(age, 11, 16, Ease.SMOOTH));
            case DUP_CATCH -> OVER.to(TOUCH.by(.06, -.14, 0), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 9, 14, Ease.SMOOTH));
            case DUP_NOW -> main ? FirstHand.LOW.to(OVER, move(age, 0, 5, Ease.SNAP)).to(TOUCH, move(age, 8, 11, Ease.DRIVE)).to(FirstHand.LOW, move(age, 14, 20, Ease.SMOOTH)) : FirstHand.GONE;
            case DUP_HOUSE -> FirstHand.CHEST.to(SIDE.by(.02, 0, 0), move(age, 5, 8, Ease.DRIVE)).to(FirstHand.GONE, move(age, 16, 24, Ease.SMOOTH));
            case DUP_BESIDE -> main ? FirstHand.CHEST.by(-.02 + .03 * Math.sin(age * .7), .08, -.04) : SIDE.by(-.1 + .05 * Math.sin(age * .5), .03 * Math.sin(age * .7), 0);
            case DUP_FIVE -> main ? HIP.to(FirstHand.OPEN.by(-.16, .08, -.06).turned(0, 14), move(age, 0, 4, Ease.DRIVE)).to(FirstHand.GONE, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.GONE;

            case DUP_CHAIN -> main ? FirstHand.LOW.to(SIDE.by(-.02, .04, 0), move(age, 0, 6, Ease.SMOOTH)).to(FirstHand.GONE, move(age, CHAIN_GOES + 4, CHAIN_GOES + 10, Ease.SMOOTH)) : FirstHand.LOW;
            case DUP_PILE -> FirstHand.LOW.to(OVER, move(age, COILED, COILED + 3, Ease.SNAP)).to(ACROSS, move(age, LANDED - 3, LANDED + 1, Ease.DRIVE));
            case DUP_ARMS -> FirstHand.LOW.to(HIP.by(.08, .04, 0).turned(0, 20), move(age, -.6F, 4, Ease.SNAP));
            case DUP_PLUS -> FirstHand.LOW.to(FirstHand.CHEST, move(age, 0, 8, Ease.SMOOTH)).to(FirstHand.OPEN.by(.04, -.02, -.04), move(age, 8, 12, Ease.SNAP)).to(FirstHand.GONE, move(age, 21, 30, Ease.SMOOTH));
            case DUP_AWAKEN -> {
                float up = move(age, 0, 4, Ease.SNAP), apart = move(age, AWAKENED, AWAKENED + 3, Ease.SNAP), hand = move(age, AWAKENED + LOOK + 3, AWAKENED + HANDS, Ease.SMOOTH), into = move(age, AWAKENED + JOINS - 4, AWAKENED + JOINS, Ease.DRIVE),
                        look = move(age, AWAKENED + JOINS + 3, AWAKENED + JOINS + 11, Ease.SMOOTH);
                FirstHand held = FirstHand.LOW.to(FirstHand.OPEN.by(.02, age < AWAKENED ? .05 * Math.sin(age * .7) * (main ? 1 : -1) : 0, 0), up).to(FirstHand.LOW, apart);
                yield (main ? held : held.to(FirstHand.OPEN.by(-.14, .02, -.04).turned(0, 14), hand * (1 - into))).to(FirstHand.OPEN.by(-.02, -.08, .02), look);
            }
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float wave(float age, float period, float size) { return (float) Beats.wave(age, period, size); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}
