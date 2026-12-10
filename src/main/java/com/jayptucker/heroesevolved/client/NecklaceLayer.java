package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * The Haitian's necklace, worn: the cord comes down from both sides of the neck to the ring and the S pendant hangs on
 * the chest, over the shirt, or just over a chestplate. Drawn from the body part as posed this frame, so it follows
 * every bend. The texture is {@code tools/generate-haitian-necklace-icon.py}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class NecklaceLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/haitian_necklace_worn.png");
    /** The quad in body-model pixels: 8 wide (the chest), 8 down from the collar. */
    private static final float HALF_WIDTH = 4 / 16F, DROP = 8 / 16F;
    /** In front of the shirt's jacket layer (0.25 px), or of a chestplate's outer shell (1 px). */
    private static final float SKIN = (2 + .3F) / 16F, ARMOUR = (2 + 1.08F) / 16F;

    private NecklaceLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new NecklaceLayer(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (player.isInvisible() || !ClientQuiet.wears(player)) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        float z = -(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? SKIN : ARMOUR);
        Matrix4f m = pose.last().pose();
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Model space: the chest faces -z, y runs down, and -x is the wearer's right (the image's left seen from in front).
        vertex(v, pose, m, -HALF_WIDTH, 0, z, 0, 0, light);
        vertex(v, pose, m, -HALF_WIDTH, DROP, z, 0, 1, light);
        vertex(v, pose, m, HALF_WIDTH, DROP, z, 1, 1, light);
        vertex(v, pose, m, HALF_WIDTH, 0, z, 1, 0, light);
        pose.popPose();
    }

    private static void vertex(VertexConsumer v, PoseStack pose, Matrix4f m, float x, float y, float z, float u, float w, int light) {
        v.addVertex(m, x, y, z).setColor(255, 255, 255, 255).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose.last(), 0, 0, -1);
    }
}
