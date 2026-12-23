package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.newworld.CloudFall;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

/**
 * Your own two hands (your skin and sleeves) in front of your eyes where vanilla draws none: adrift in space
 * ({@link DriftFilm}: the hole holds you as a spectator, who has no hands), and as you open your eyes falling into the new
 * world ({@link LandfallClient}). Drawn over everything, with a hand's own lens, after the stage or the world.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FloatingArms {
    private FloatingArms() {}

    /** One hand off where vanilla holds an empty one: blocks right (outward), up and toward you, and degrees about each. */
    private record Hand(float out, float up, float back, float pitch, float yaw, float roll) {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float drift = DriftFilm.t(partial), eyes = LandfallClient.eyes(partial), space = PlungeFilm.space(partial), pulled = PlungeFilm.pulled(partial);
        if (pulled >= PlungeGeometry.HELD - 8) draw(event, dragged(pulled, 1), dragged(pulled, -1), LightTexture.pack(12, 6));
        else if (space >= 0) draw(event, plunging(space, 1), plunging(space, -1), LightTexture.pack(Math.round(11 + 4 * PlungeGeometry.torn(space)), 0));
        else if (drift >= 0) {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            float[] lit = lit(drift);
            RenderSystem.setShaderColor(lit[0], lit[1], lit[2], 1);
            draw(event, adrift(drift, 1), adrift(drift, -1), LightTexture.pack(Math.round(Mth.clamp(12 + 3 * DriftGeometry.smooth(DriftGeometry.TURN, DriftGeometry.TURNED, drift), 0, 15)), 0));
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        // Through the clouds: thrown up ahead at once, and held there by the wind.
        else if (CloudFall.on()) {
            float e = NewWorldGeometry.EYES_OPEN + 18 + CloudFall.age(partial);
            draw(event, falling(e, 1), falling(e, -1), LightTexture.FULL_BRIGHT);
        }
        else if (eyes >= 0) draw(event, falling(eyes, 1), falling(eyes, -1), LightTexture.FULL_BRIGHT);
    }

    /** The light on them: the sun's as they turn to it, every power's in turn as they go by, the sun struck, then the rift's. */
    private static float[] lit(float t) {
        float sun = DriftGeometry.smooth(DriftGeometry.TURN + 8, DriftGeometry.TURNED, t) * (1 - DriftGeometry.smooth(DriftGeometry.OPEN - 1, DriftGeometry.OPEN + 3, t));
        float[] light = {1, 1 - .22F * sun, 1 - .46F * sun};
        float by = DriftGeometry.smooth(DriftGeometry.PASS - 3, DriftGeometry.PASS + 1, t) * (1 - DriftGeometry.smooth(DriftGeometry.PASS + 8, DriftGeometry.LAST, t));
        float turn = t * .45F;
        int n = Mth.floor(turn);
        for (int q = 0; q < 3; q++) {
            float power = Mth.lerp(turn - n, power(n, q), power(n + 1, q));
            light[q] = Mth.lerp(.7F * by, light[q], .3F + .8F * power);
        }
        return light;
    }

    private static float power(int i, int q) { return (com.jayptucker.heroesevolved.mimicry.MimicColors.color(Math.floorMod(i * 7, 20)) >> 16 - 8 * q & 255) / 255F; }

    /** Weightless: each on its own slow way, up into sight and turning; then both thrown out ahead as they are dragged backward. */
    private static Hand adrift(float t, int side) {
        float beat = side > 0 ? 0 : 2.1F, reach = DriftGeometry.smooth(DriftGeometry.PULL - 1, DriftGeometry.PULL + 9, t);
        // A hand half up against the light, too late.
        float up = side < 0 ? .14F * DriftGeometry.smooth(DriftGeometry.HIT + 3, DriftGeometry.HIT + 22, t) * (1 - reach) : 0;
        float shake = reach * .02F * Mth.sin(t * 2.1F + beat);
        // Their shoulders stay out of sight below, however far they reach.
        return new Hand(.1F + .08F * Mth.sin(t * .041F + beat) - .16F * reach, .15F + .1F * Mth.sin(t * .053F + beat * 1.7F) * (1 - reach) - .02F * reach + up + shake,
                .06F * Mth.sin(t * .037F + beat) * (1 - reach) - .1F * reach,
                12 * Mth.sin(t * .045F + beat) * (1 - reach) - 9 * reach, 14 * Mth.sin(t * .033F + beat * .6F), 16 * Mth.sin(t * .039F + beat * 1.3F) * (1 - reach));
    }

    /** It has you: both hands up before your face as it tugs, fingers dug into nothing; then torn out ahead of you as it takes you off your feet. */
    private static Hand dragged(float t, int side) {
        float beat = side > 0 ? 0 : 1.9F, up = PlungeGeometry.smooth(PlungeGeometry.HELD - 8, PlungeGeometry.HELD + 2, t), off = PlungeGeometry.smooth(PlungeFilm.sweeps() - 1, PlungeFilm.sweeps() + 6, t);
        float tug = t < PlungeGeometry.HELD ? 0 : (float) Math.exp(-((t - PlungeGeometry.HELD) % PlungeGeometry.JOLT_EVERY) / 2.6) * (1 - off), shake = up * (.012F * Mth.sin(t * 2.3F + beat) + .008F * Mth.sin(t * 3.7F + beat));
        return new Hand(.1F - .12F * off + .03F * Mth.sin(t * .4F + beat), -.42F + .56F * up + .05F * Mth.sin(t * .31F + beat) * up + shake, .16F - .3F * tug - .34F * off,
                18 * up - 26 * off + 7 * tug, 10 * Mth.sin(t * .2F + beat), 14 * (1 - off) + 8 * Mth.sin(t * .27F + beat));
    }

    /** Falling through space on the way to the End: flung wide as you look back up at it, trailing over you as you fall head first; both thrown up before the light. */
    private static Hand plunging(float t, int side) {
        float beat = side > 0 ? 0 : 2.1F, over = PlungeGeometry.smooth(PlungeGeometry.TURN, PlungeGeometry.TURNED, t), guard = PlungeGeometry.smooth(PlungeGeometry.PULL + 2, PlungeGeometry.LIGHT - 8, t);
        float shake = (.006F + .016F * guard) * Mth.sin(t * 1.9F + beat);
        return new Hand(.14F + .07F * Mth.sin(t * .061F + beat) + .06F * over - .2F * guard, .1F + .09F * Mth.sin(t * .073F + beat * 1.7F) - .1F * over + .2F * guard + shake,
                .05F * Mth.sin(t * .05F + beat) - .12F * over - .06F * guard, 10 * Mth.sin(t * .06F + beat) - 6 * over + 12 * guard,
                12 * Mth.sin(t * .045F + beat * .6F), 14 * Mth.sin(t * .052F + beat * 1.3F) + 16 * guard);
    }

    /** On your back in the wind: both flung up and out in front of you, shaking; spread wide as you roll over. */
    private static Hand falling(float e, int side) {
        float beat = side > 0 ? 0 : 1.7F, shake = .013F * Mth.sin(e * 1.9F + beat) + .008F * Mth.sin(e * 3.1F + beat);
        float up = Mth.clamp((e - NewWorldGeometry.EYES_OPEN - 18) / 24, 0, 1);
        up = up * up * (3 - 2 * up);
        return new Hand(.16F + .05F * Mth.sin(e * .11F + beat), -.35F + .62F * up + .05F * Mth.sin(e * .13F + beat) + shake, -.12F * up,
                8 * Mth.sin(e * .1F + beat) + 60 * shake, 6 * Mth.sin(e * .09F + beat), 10 + 9 * Mth.sin(e * .12F + beat));
    }

    /** Vanilla hides every part of a spectator but the head: the arm and its sleeve as it draws anyone else's. */
    private static void bare(PlayerRenderer renderer, boolean right, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        var player = Minecraft.getInstance().player;
        var model = renderer.getModel();
        var arm = right ? model.rightArm : model.leftArm;
        var sleeve = right ? model.rightSleeve : model.leftSleeve;
        boolean shown = arm.visible, sleeved = sleeve.visible;
        model.attackTime = 0;
        model.crouching = false;
        model.swimAmount = 0;
        model.setupAnim(player, 0, 0, 0, 0, 0);
        arm.visible = true;
        sleeve.visible = player.isModelPartShown(right ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        arm.xRot = sleeve.xRot = 0;
        var skin = player.getSkin().texture();
        arm.render(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(skin)), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        sleeve.render(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(skin)), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        arm.visible = shown;
        sleeve.visible = sleeved;
    }

    private static void draw(RenderLevelStageEvent event, Hand right, Hand left, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof PlayerRenderer renderer)) return;
        Matrix4f world = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        Matrix4f proj = event.getProjectionMatrix();
        RenderSystem.depthMask(true); // a shader pack leaves it off: neither the clear nor the sleeves over the arms would write depth
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective((float) Math.toRadians(70), proj.m11() / proj.m00(), .05F, 64), VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        RenderSystem.applyModelViewMatrix();
        try {
            var buffers = mc.renderBuffers().bufferSource();
            for (int f = 1; f >= -1; f -= 2) {
                Hand h = f > 0 ? right : left;
                PoseStack pose = new PoseStack();
                pose.translate(f * (.64F + h.out), -.6F + h.up, -.72F + h.back);
                pose.mulPose(Axis.XP.rotationDegrees(h.pitch));
                pose.mulPose(Axis.YP.rotationDegrees(f * h.yaw));
                pose.mulPose(Axis.ZP.rotationDegrees(f * h.roll));
                // Vanilla's empty hand (ItemInHandRenderer.renderPlayerArm), at rest.
                pose.mulPose(Axis.YP.rotationDegrees(f * 45));
                pose.translate(-f, 3.6F, 3.5F);
                pose.mulPose(Axis.ZP.rotationDegrees(f * 120));
                pose.mulPose(Axis.XP.rotationDegrees(200));
                pose.mulPose(Axis.YP.rotationDegrees(f * -135));
                pose.translate(f * 5.6F, 0, 0);
                if (mc.player.isSpectator()) bare(renderer, f > 0, pose, buffers, light);
                else if (f > 0) renderer.renderRightHand(pose, buffers, light, mc.player);
                else renderer.renderLeftHand(pose, buffers, light, mc.player);
                // The blade's pieces, still in it.
                WoundLayer.hand(pose, buffers, light, mc.player, f > 0 ? net.minecraft.world.entity.HumanoidArm.RIGHT : net.minecraft.world.entity.HumanoidArm.LEFT,
                        f > 0 ? renderer.getModel().rightArm : renderer.getModel().leftArm, event.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
            buffers.endBatch();
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Your own hands failed to draw", broken);
        } finally {
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(world, sorting);
        }
    }
}
