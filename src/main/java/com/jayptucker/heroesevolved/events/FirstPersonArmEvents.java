package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.BodyVisuals;
import com.jayptucker.heroesevolved.client.HandMotion;
import com.jayptucker.heroesevolved.client.ShardBlade;
import com.jayptucker.heroesevolved.client.CarryVisuals;
import com.jayptucker.heroesevolved.client.effects.RadiationVisuals;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.render.RadiationGlowLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Draws power poses directly in camera space, without vanilla's idle-hand
 * rotations or the third-person arm pivot. Two-handed poses draw both arms
 * during the main-hand pass, including when vanilla skips an empty offhand.
 * {@link HandMotion} brings them up, blends between gestures and drops them away.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonArmEvents {
    private FirstPersonArmEvents() {
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (player == null || player.isInvisible()) {
            return;
        }

        if (com.jayptucker.heroesevolved.client.KatanaClient.first(event, player)) {
            event.setCanceled(true);
            return;
        }
        boolean mainHand = event.getHand() == InteractionHand.MAIN_HAND;
        ArmPose cutting = ClientArmPoseState.get(player.getId());
        if (mainHand && cutting != null && com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion.sword(cutting) && ShardBlade.firstPerson(player)) {
            // Worldwalking's shards as a blade: both hands on it are drawn there.
            event.setCanceled(true);
            ShardBlade.first(event, player);
            return;
        }
        if (!mainHand) {
            // Both hands are drawn in the main hand's pass; one made by the main hand alone leaves this one to vanilla.
            ArmPose showing = HandMotion.showing(player);
            if (showing != null && !HandMotion.oneHanded(showing)) event.setCanceled(true);
            return;
        }

        ArmPose pose = ClientArmPoseState.get(player.getId());
        // Hiro's sword, past the part of its move that shows: vanilla's own hand again.
        if (pose != null && com.jayptucker.heroesevolved.sword.KatanaMotion.owns(pose)) pose = null;
        if (pose != null && com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion.sword(pose)) pose = null;
        if (SetPieceClient.cryoCastTarget(player.getId()) != null) pose = ArmPose.CRYO_WEAVE;
        // Carrying leaves the normal low hands/items available; cargo is beside the shoulder.
        boolean carrying = CarryVisuals.isCarrying(player);
        if (pose == ArmPose.TWO_HANDS && carrying) pose = null;
        if (pose != null && HandMotion.oneHanded(pose) && !event.getItemStack().isEmpty()) pose = null;
        HandMotion.Shown frame = HandMotion.frame(player, pose, carrying);
        if (frame == null) {
            // The shard blade waiting in the fist.
            if (ShardBlade.firstPerson(player)) { event.setCanceled(true); ShardBlade.first(event, player); }
            return;
        }

        event.setCanceled(true);
        if (HandMotion.oneHanded(frame.pose())) {
            renderArm(event.getPoseStack(), event, player, player.getMainArm(), frame);
            return;
        }
        // Render both hands exactly once, even while an item is held. Vanilla's
        // per-hand item transforms otherwise rotate the arms across each other.
        renderArm(event.getPoseStack(), event, player, HumanoidArm.RIGHT, frame);
        renderArm(event.getPoseStack(), event, player, HumanoidArm.LEFT, frame);
        // An electrokinetic's Charge arcs between the two palms now and then.
        com.jayptucker.heroesevolved.client.ElectroChargeField.firstPersonHands(event.getMultiBufferSource(), player, event.getPartialTick());
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientArmPoseState.clear();
        HandMotion.clear();
        com.jayptucker.heroesevolved.network.ClientMimicMemory.clear();
        com.jayptucker.heroesevolved.network.ClientAbsorption.clear();
    }

    private static void renderArm(
            PoseStack poseStack,
            RenderHandEvent event,
            AbstractClientPlayer player,
            HumanoidArm side,
            HandMotion.Shown frame
    ) {
        if (BodyVisuals.missing(player, BodyVisuals.arm(player, side))) return;
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance()
                .getEntityRenderDispatcher().getRenderer(player);
        var arm = side == HumanoidArm.RIGHT ? renderer.getModel().rightArm : renderer.getModel().leftArm;
        var sleeve = side == HumanoidArm.RIGHT ? renderer.getModel().rightSleeve : renderer.getModel().leftSleeve;
        if (side == player.getMainArm() && com.jayptucker.heroesevolved.client.ConjurePoses.holdsTool(frame.pose())) {
            // A coat is laid on the tool in hand: it stays where vanilla holds it (no arm, as vanilla draws none),
            // lifted a little, and the free palm runs along it.
            boolean left = side == HumanoidArm.LEFT;
            poseStack.pushPose();
            try {
                com.jayptucker.heroesevolved.client.ConjurePoses.firstTool(poseStack, left ? -1 : 1, frame.age());
                Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, player.getMainHandItem(),
                        left ? net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND : net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        left, poseStack, event.getMultiBufferSource(), event.getPackedLight());
            } finally {
                poseStack.popPose();
            }
            return;
        }
        if (side == player.getMainArm() && ShardBlade.firstPerson(player)) {
            // The other hand makes the gesture; this one keeps the blade.
            ShardBlade.first(event, player);
            return;
        }
        var oldArm = arm.storePose();
        var oldSleeve = sleeve.storePose();
        boolean showSleeve = player.isModelPartShown(side == HumanoidArm.RIGHT
                ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        poseStack.pushPose();
        var view = new org.joml.Matrix4f(poseStack.last().pose());
        try {
            HandMotion.place(poseStack, player, side, frame, player.tickCount + event.getPartialTick());
            var form = com.jayptucker.heroesevolved.client.MorphClient.formArm(player, side);
            if (form != null) {
                // In a humanoid form the gesture is made with the form's own arm.
                var formArm = form.arm();
                var saved = formArm.storePose();
                formArm.setPos(0, 0, 0);
                formArm.setRotation(0, 0, 0);
                formArm.render(poseStack, event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(form.texture())),
                        event.getPackedLight(), OverlayTexture.NO_OVERLAY);
                formArm.loadPose(saved);
                return;
            }
            arm.setPos(0, 0, 0);
            arm.setRotation(0, 0, 0);
            sleeve.copyFrom(arm);
            // Somebody else's: that's drawn, and theirs isn't.
            if (com.jayptucker.heroesevolved.client.PartLayer.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick())) return;
            // Asked for after that and not before: a part asks for a buffer of its own, and that finishes with this one.
            var buffer = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
            arm.render(poseStack, buffer, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            if (showSleeve) sleeve.render(poseStack, buffer, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            com.jayptucker.heroesevolved.client.PartLayer.firstPersonGround(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, arm, sleeve, event.getPartialTick());
            // The dirt and blood of the fall into the new world.
            com.jayptucker.heroesevolved.render.LastDayGrimeLayer.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, sleeve, event.getPartialTick());
            // A relic it is using.
            com.jayptucker.heroesevolved.client.RelicLayer.firstPersonArm(poseStack, view, event.getMultiBufferSource(), event.getPackedLight(), player, side, frame.pose(), frame.age());
            float heat = RadiationGlowLayer.arms(player, RadiationVisuals.heat(player));
            if (heat > 0) {
                var glow = event.getMultiBufferSource().getBuffer(RenderType.eyes(RadiationGlowLayer.TEXTURE));
                int color = RadiationGlowLayer.color(heat, player.tickCount + event.getPartialTick());
                arm.render(poseStack, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
                if (showSleeve) sleeve.render(poseStack, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
            }
            // An electrokinetic's stored Charge, worn on the arm as on the body.
            com.jayptucker.heroesevolved.client.ElectroChargeField.firstPersonArm(poseStack, event.getMultiBufferSource(), player, side, arm,
                    event.getPartialTick());
            // A Sunborn's Daylight, in the veins of the arm.
            com.jayptucker.heroesevolved.client.SunVeins.firstPersonArm(poseStack, event.getMultiBufferSource(), player, side, arm, event.getPartialTick());
            // Vibe's bands, round the wrist of it.
            com.jayptucker.heroesevolved.client.VibeBands.firstPersonArm(poseStack, event.getMultiBufferSource(), player, side, arm, event.getPartialTick());
            // A Worldwalker's shards, in the skin of it.
            ShardBlade.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // Heavyweight's chalk, from the hands up.
            com.jayptucker.heroesevolved.client.ChalkArms.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // A geokinetic's plates, up the forearm.
            com.jayptucker.heroesevolved.client.StonePlates.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // A cryokinetic's bands of rime.
            com.jayptucker.heroesevolved.client.RimeBands.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // An Overgrowth's rings of bark.
            com.jayptucker.heroesevolved.client.BarkSkin.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // What a wound has grown on it.
            com.jayptucker.heroesevolved.client.GrowthLayer.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
            // The grey in an Entropy's, and the rust on one an Entropy has touched.
            com.jayptucker.heroesevolved.client.aged.AgeLayer.firstPersonArm(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player, side, arm, event.getPartialTick());
        } finally {
            arm.loadPose(oldArm);
            sleeve.loadPose(oldSleeve);
            poseStack.popPose();
        }
    }
}
