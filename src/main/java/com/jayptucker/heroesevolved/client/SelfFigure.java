package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * Another of a player, in a place and a pose of its own: their skin and what they wear, on a model of ours that vanilla
 * never poses (a copy drawn by the player's own renderer could only do what they are doing now, {@code BodyCopies}). For
 * the ones who step out of a Worldwalker's seams and the one who never crossed.
 */
public final class SelfFigure {
    private static PlayerModel<AbstractClientPlayer> wide, slim;

    private SelfFigure() {}

    private static PlayerModel<AbstractClientPlayer> model(boolean narrow) {
        var models = Minecraft.getInstance().getEntityModels();
        if (narrow) return slim != null ? slim : (slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true));
        return wide != null ? wide : (wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false));
    }
    /** Resources were loaded again: the models are baked anew when next asked for. */
    public static void reset() { wide = slim = null; }

    /**
     * Draws one of {@code player} with their feet at {@code at} from the camera, facing {@code yaw}, {@code size} of their
     * own. {@code posing} sets the model's limbs from standing; with {@code cut}, {@link #cutting} has, at {@code age}, and
     * they hold the blade.
     */
    public static void draw(AbstractClientPlayer player, Vec3 at, float yaw, float size, PoseStack pose, MultiBufferSource buffers, int light,
                            Consumer<PlayerModel<?>> posing, ArmPose cut, float age, float partial) {
        if (size <= .02F) return;
        boolean narrow = player.getSkin().model() == PlayerSkin.Model.SLIM;
        PlayerModel<AbstractClientPlayer> m = model(narrow);
        m.young = false; m.riding = false; m.crouching = false; m.attackTime = 0; m.swimAmount = 0;
        m.leftArmPose = m.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        for (ModelPart part : List.of(m.head, m.hat, m.body, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg, m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants)) { part.resetPose(); part.visible = true; }
        m.hat.visible = player.isModelPartShown(PlayerModelPart.HAT);
        m.jacket.visible = player.isModelPartShown(PlayerModelPart.JACKET);
        m.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        m.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        m.leftPants.visible = player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        m.rightPants.visible = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        posing.accept(m);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-.9375F * size, -.9375F * size, .9375F * size);
        pose.translate(0, -1.501F, 0);
        Likeness.Gear worn = Likeness.gear(player);
        // Nothing in the hands but what these moves put there.
        if (worn != null) Likeness.drawIn(m, narrow, new Likeness.Gear(worn.head(), worn.chest(), worn.legs(), worn.feet(), ItemStack.EMPTY, ItemStack.EMPTY, worn.mainArm(), worn.wearer(), worn.conjured()), pose, buffers, light);
        m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture())), light, OverlayTexture.NO_OVERLAY, -1);
        if (cut != null) ShardBlade.figure(pose, buffers, light, player, m, cut, age, partial);
        pose.popPose();
    }

    /** The limbs of a cut with the blade at {@code age}, on legs that are still running by {@code run}. */
    public static Consumer<PlayerModel<?>> cutting(AbstractClientPlayer player, ArmPose cut, float age, float stride, float run) {
        float main = WorldwalkingPoses.side(player);
        return m -> {
            legs(m, stride, run);
            KatanaMotion.Frame frame = KatanaMotion.frame(WorldwalkingMotion.shape(cut, age), main, true);
            WorldwalkingPoses.turn(main > 0 ? m.rightArm : m.leftArm, frame.main());
            WorldwalkingPoses.turn(main > 0 ? m.leftArm : m.rightArm, frame.off());
            BodyMotion.bend(m, WorldwalkingMotion.body(cut, age).grounded(1 - .75F * run), main);
        };
    }

    private static void legs(PlayerModel<?> m, float stride, float run) {
        m.rightLeg.xRot = Mth.cos(stride) * 1.05F * run;
        m.leftLeg.xRot = -Mth.cos(stride) * 1.05F * run;
    }

    /**
     * The one who never crossed. {@code run} how much of a run they are in, {@code wind} drawn back to strike,
     * {@code thrown} the blow let go, {@code raised} a hand lifted to the bearer, each from 0 to 1; {@code up} the pitch
     * of what they aim at, in radians.
     */
    public static Consumer<PlayerModel<?>> old(AbstractClientPlayer player, float t, float stride, float run, float wind, float thrown, float raised, float up) {
        float main = WorldwalkingPoses.side(player);
        return m -> {
            legs(m, stride, run);
            ModelPart hand = main > 0 ? m.rightArm : m.leftArm, other = main > 0 ? m.leftArm : m.rightArm;
            float swing = Mth.cos(stride) * .95F * run, breath = Mth.sin(t * .11F) * .035F, still = 1 - Math.max(wind, thrown);
            hand.xRot = -swing * still + Mth.lerp(thrown, .95F * wind, -Mth.HALF_PI - up) * (1 - still);
            hand.yRot = main * Mth.lerp(thrown, .35F * wind, 0);
            hand.zRot = main * (.06F + breath) * still + main * .35F * wind * (1 - thrown);
            other.xRot = swing * still + Mth.lerp(thrown, -1.35F * wind, .55F) * (1 - still);
            other.yRot = -main * -.35F * wind * (1 - thrown);
            other.zRot = -main * (.06F + breath + .3F * thrown);
            if (raised > 0) {
                hand.xRot = Mth.lerp(raised, hand.xRot, -2.75F);
                hand.zRot = Mth.lerp(raised, hand.zRot, main * (.12F + .16F * Mth.sin(t * .42F)));
            }
            m.head.xRot = -up * (1 - run) * .6F;
            BodyPose drawn = BodyPose.torso(-4 * wind + 9 * run, -34 * wind, 4 * wind).hips(1.2 * wind, -1.6 * wind).stand(1.6, -3 * wind, 1.4, 2.4 * wind);
            BodyPose let = BodyPose.torso(17, 30, 0).hips(-.6, 2.6).stand(2, 4.6, 1.8, -4.4).aim(1, 0);
            BodyMotion.bend(m, drawn.to(let, thrown).grounded(1 - run), main);
        };
    }
}
