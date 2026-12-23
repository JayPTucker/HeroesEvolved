package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combo.TrueBlueMotion;
import com.jayptucker.heroesevolved.cryo.CryoBlastGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientTrueBlue;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.combo.TrueBlueGeometry.*;

/**
 * The arms of the two who fire True Blue ({@code combo/TrueBlue}), on {@link TrueBlueMotion}'s beats: the hand held out;
 * the inside arm reaching for where their hands meet, wherever that is in the world, so the two really do touch; the
 * other arm drawn in as it gathers and thrown back against the push. In {@link AuroraPoses}' conventions.
 */
final class TrueBluePoses {
    private TrueBluePoses() {}

    static boolean owns(ArmPose pose) {
        return switch (pose) {
            case BLUE_OFFER, BLUE_CLASP, BLUE_CLASP_OFF, BLUE_PART, BLUE_PART_OFF -> true;
            default -> false;
        };
    }

    static void third(LivingEntity body, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        switch (pose) {
            case BLUE_OFFER -> {
                // Out from the hip to them, a little under the look, and left there.
                float out = move(age, -.4F, TrueBlueMotion.OUT, Ease.SMOOTH);
                set(main, Mth.lerp(out, -.2F, aimX + .24F) + Mth.sin(time * .22F) * .02F, aimY * out - in * .06F * out, in * .1F * out);
                set(off, .12F * out, 0, in * .14F * out);
            }
            case BLUE_CLASP -> clasp(body, true, id, time, age, main, off, in);
            case BLUE_CLASP_OFF -> clasp(body, false, id, time, age, off, main, -in);
            case BLUE_PART -> part(age, main, off, in);
            case BLUE_PART_OFF -> part(age, off, main, -in);
            default -> { }
        }
    }

    /** {@code inside} is the arm the other holds, {@code free} the one they don't, and {@code toward} the way {@code inside} turns to cross the body. */
    private static void clasp(LivingEntity body, boolean mainInside, int id, float time, float age, ModelPart inside, ModelPart free, float toward) {
        float reach = move(age, 0, JOIN, Ease.SMOOTH), gather = move(age, JOIN, FIRE - 6, Ease.SMOOTH), push = move(age, FIRE - .5F, FIRE + 1.5F, Ease.DRIVE);
        float shake = Mth.sin(time * 2.9F) * (.022F * Beats.between(age, BLUE - 8, FIRE) + .014F * push);
        float x = -Mth.HALF_PI, y = toward * .46F;
        ClientTrueBlue.Live live = ClientTrueBlue.of(id);
        if (live != null && body instanceof Player player) {
            float partial = Mth.clamp(time - body.tickCount, 0, 1);
            boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == mainInside;
            Vec3 aim = live.hands(partial).subtract(CryoBlastGeometry.shoulder(player, partial, right ? 1 : -1));
            x = -Mth.HALF_PI + (float) -Math.atan2(aim.y, aim.horizontalDistance());
            y = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)) - Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot)) * Mth.DEG_TO_RAD;
        }
        set(inside, Mth.lerp(reach, -.2F, x) + shake, y * reach, 0);
        set(free, Mth.lerp(push, Mth.lerp(gather, .1F, -.62F), .95F) - shake, -toward * .35F * gather * (1 - push), toward * Mth.lerp(push, .1F + .12F * gather, .5F));
    }

    /** Knocked open as the push goes, and down again. */
    private static void part(float age, ModelPart inside, ModelPart free, float toward) {
        float thrown = move(age, -.4F, 3, Ease.SNAP), rest = move(age, 4, PARTS, Ease.SMOOTH);
        set(inside, Mth.lerp(thrown, -Mth.HALF_PI, -.95F) * (1 - rest), toward * Mth.lerp(thrown, .4F, -.5F) * (1 - rest), 0);
        set(free, Mth.lerp(thrown, .9F, -.35F) * (1 - rest), 0, toward * Mth.lerp(thrown, .5F, .8F) * (1 - rest));
    }

    static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .22) * .005, 0).apply(stack, side);
    }

    private static final FirstHand MET = FirstHand.OPEN.by(-.02, -.06, -.08).turned(0, 12);

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        if (pose == ArmPose.BLUE_OFFER) return main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.1, -.02, -.06).turned(0, 14), move(age, -.4F, TrueBlueMotion.OUT, Ease.SMOOTH)) : FirstHand.GONE;
        boolean inside = main == (pose == ArmPose.BLUE_CLASP || pose == ArmPose.BLUE_PART);
        if (pose == ArmPose.BLUE_PART || pose == ArmPose.BLUE_PART_OFF)
            return (inside ? MET : FirstHand.GONE).to(inside ? FirstHand.WIDE : FirstHand.GONE, move(age, -.4F, 3, Ease.SNAP));
        if (!inside) return FirstHand.GONE;
        float strain = Beats.between(age, BLUE - 8, FIRE);
        return FirstHand.LOW.to(MET, move(age, 0, JOIN, Ease.SMOOTH)).by(.006 * strain * Math.sin(time * 2.9), .006 * strain * Math.sin(time * 3.7),
                .1 * move(age, JOIN, FIRE - 2, Ease.SMOOTH) * (1 - move(age, FIRE - .5F, FIRE + 1.5F, Ease.DRIVE)) + .05 * Beats.jolt(age, FIRE + 1.5F, 6));
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}
