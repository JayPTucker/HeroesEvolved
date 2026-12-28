package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * The Haitian's necklace, worn: the cord comes down from both sides of the neck to the ring and the S pendant hangs on
 * the chest, over the shirt, or just over a chestplate. Drawn from the body part as posed this frame, so it follows
 * every bend. The model is {@code tools/generate-haitian-necklace.py}'s, made for the chest: 16 of its units are 8 pixels.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class NecklaceLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ModelResourceLocation WORN =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "item/haitian_necklace_worn"));
    /** In front of the shirt's jacket layer (0.25 px), or of a chestplate's outer shell (1 px), and half the pendant's thickness. */
    private static final float SKIN = (2 + .28F + .2F) / 16F, ARMOUR = (2 + 1.04F + .2F) / 16F;

    private NecklaceLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) { event.register(WORN); }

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
        // Model space: the chest faces -z and y runs down, so the model is turned over; its top is the collar.
        pose.translate(0, 4 / 16F, -(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? SKIN : ARMOUR));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(.5F, .5F, .5F);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(new ItemStack(ModItems.HAITIAN_NECKLACE.get()), ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, mc.getModelManager().getModel(WORN));
        pose.popPose();
    }
}
