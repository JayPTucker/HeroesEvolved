package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.reborn.RebornMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.reborn.RebornMotion.*;

/** The arms of Volume Two, Chapter One's own gestures on {@link RebornMotion}'s beats, in {@link AuroraPoses}' conventions. */
public final class RebornPoses {
    private RebornPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("RB_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id), breath = Mth.sin(time * .22F) * .02F;
        boolean both = pose == ArmPose.RB_TOUCH_BOTH, other = pose == ArmPose.RB_TOUCH_OFF;
        ModelPart reaches = other ? off : main, free = other ? main : off;
        float side = other ? -in : in;
        reach(reaches, age, time, side, both);
        if (both) { reach(free, age, time, -side, true); return; }
        // The other hand: out for the balance, up against the light, and hanging.
        float pull = move(age, PULL, PULL + 6, Ease.SNAP), fires = move(age, FIRES - 1, FIRES + 3, Ease.SNAP), done = move(age, FREE + 2, FREE + 18, Ease.SMOOTH);
        float x = Mth.lerp(fires, Mth.lerp(pull, .15F, .7F), -2.05F), y = Mth.lerp(fires, 0, -side * .55F), z = side * Mth.lerp(fires, Mth.lerp(pull, .12F, .55F), .1F);
        set(free, Mth.lerp(done, x, breath), Mth.lerp(done, y, 0), Mth.lerp(done, z, side * .06F));
    }

    /** The arm on the tracker: out to it, straight as it won't come away, thrown up as it lets go; then the palm turned up, and looked at. */
    private static void reach(ModelPart arm, float age, float time, float side, boolean both) {
        float on = move(age, 0, ON, Ease.SMOOTH), pull = move(age, PULL, PULL + 6, Ease.SNAP), shake = shakes(age), free = move(age, FREE, FREE + 4, Ease.SNAP), look = move(age, FREE + 8, FREE + 22, Ease.SMOOTH),
                down = move(age, STILL + 4, STILL + 22, Ease.SMOOTH);
        float x = Mth.lerp(on, -.1F, Mth.lerp(pull, -1.32F, -1.44F)) + Mth.sin(time * 2.7F) * .03F * shake, y = side * on * (both ? .34F : .3F) + Mth.sin(time * 3.3F) * .02F * shake;
        x = Mth.lerp(free, x, -1.95F); y = Mth.lerp(free, y, -side * .5F);
        x = Mth.lerp(look, x, -.95F); y = Mth.lerp(look, y, side * .28F);
        set(arm, Mth.lerp(down, x, -.12F), Mth.lerp(down, y, 0), Mth.lerp(down, 0, -side * .06F));
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm(), reaches = pose == ArmPose.RB_TOUCH_BOTH || main == (pose == ArmPose.RB_TOUCH);
        FirstHand hand = !reaches ? FirstHand.GONE
                : FirstHand.LOW.to(FirstHand.AHEAD.by(-.04, .02 + .006 * Math.sin(time * 2.7) * shakes(age), -.1), move(age, 0, ON, Ease.SMOOTH))
                        .to(FirstHand.OPEN.by(0, .08, .06), move(age, FREE, FREE + 4, Ease.SNAP)).to(FirstHand.OPEN.by(-.12, -.04, .04).turned(12, 20), move(age, FREE + 8, FREE + 22, Ease.SMOOTH))
                        .to(FirstHand.LOW, move(age, STILL + 4, STILL + 22, Ease.SMOOTH));
        hand.apply(stack, side);
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static void set(ModelPart arm, float x, float y, float z) { arm.xRot = x; arm.yRot = y; arm.zRot = z; }
}
