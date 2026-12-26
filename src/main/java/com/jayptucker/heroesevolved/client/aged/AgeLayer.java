package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Age, worn: the aged pixels of a body ({@link AgedSkin}) drawn over its own skin with its own model, in whatever pose it is
 * in, on every living thing there is; the same over each piece of armour ({@code mixin/AgedArmorMixin}); and the grey in a
 * wielder's hands, in third person and in your own.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class AgeLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private AgeLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof LivingEntityRenderer<?, ?> r) add(r);
        for (EntityType<?> type : event.getEntityTypes()) {
            try { if (event.getRenderer(type) instanceof LivingEntityRenderer<?, ?> r) add(r); }
            catch (RuntimeException odd) { HeroesEvolved.LOGGER.debug("{} can't be drawn old", type, odd); }
        }
    }
    private static <T extends LivingEntity, M extends EntityModel<T>> void add(LivingEntityRenderer<T, M> renderer) { renderer.addLayer(new AgeLayer<>(renderer)); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (BurntBodies.busy()) { BurntBodies.body(e, getParentModel(), getTextureLocation(e), pose, buffers, light); return; }
        if (e instanceof AbstractClientPlayer) {
            ScorchedSkin.draw(e, getParentModel(), getTextureLocation(e), pose, buffers, light);
            SearedArmor.soot(e, getParentModel(), getTextureLocation(e), pose, buffers, light);
        }
        if (!e.isInvisible() && !AshBodies.busy() && !IrisLink.shadowPass()) DarkSkin.draw(e, getParentModel(), getTextureLocation(e), pose, buffers, light, partial, false);
        if (ClientAged.get(e.getId()) == null && !AshBodies.busy() && !(e instanceof AbstractClientPlayer && ClientReserves.get(e.getId(), "entropy") != null)) return;
        if (e.isInvisible() && !AshBodies.busy()) return;
        if (!AshBodies.busy() && e instanceof AbstractClientPlayer player && getParentModel() instanceof net.minecraft.client.model.HumanoidModel<?> body && ScrapBlade.shows(player)) {
            boolean right = player.getMainArm() == HumanoidArm.RIGHT;
            ScrapBlade.draw(player, pose, buffers, light, right ? body.rightArm : body.leftArm, right ? 1 : -1, partial, false);
        }
        if (IrisLink.shadowPass()) return;
        ResourceLocation id = AgedSkin.body(e, getParentModel(), getTextureLocation(e), partial);
        if (id != null) getParentModel().renderToBuffer(pose, buffers.getBuffer(AgedSkin.type(id)), light, AshBodies.busy() ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(e, 0), -1);
    }

    /** Over what it wears on top of its own skin, right after it is drawn ({@code mixin/AgedClothesMixin}). */
    public static void clothes(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light) {
        if (BurntBodies.busy()) { BurntBodies.worn(e, model, texture, -1, pose, buffers, light, true); return; }
        if (!AshBodies.busy() && !IrisLink.shadowPass()) DarkSkin.draw(e, model, texture, pose, buffers, light, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), true);
        if (ClientAged.get(e.getId()) == null && !AshBodies.busy() || IrisLink.shadowPass()) return;
        ResourceLocation id = AgedSkin.body(e, model, texture, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if (id != null) model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(id)), light, AshBodies.busy() ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(e, 0), -1);
    }

    /** Over one texture of one piece of armour, right after it is drawn. */
    public static void armour(LivingEntity e, EquipmentSlot slot, ItemStack stack, Model model, ResourceLocation texture, int tint, PoseStack pose, MultiBufferSource buffers, int light) {
        if (BurntBodies.busy()) { BurntBodies.worn(e, model, texture, tint, pose, buffers, light, true); return; }
        if (ClientAged.get(e.getId()) == null && !AshBodies.busy() || IrisLink.shadowPass()) return;
        ResourceLocation id = AgedSkin.worn(e, slot, stack, model, texture, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if (id != null) model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(id)), light, OverlayTexture.NO_OVERLAY, -1);
    }

    /** Whether your own hands show anything, so vanilla's empty arm is drawn through us. */
    public static boolean shows(AbstractClientPlayer player) { return ClientReserves.get(player.getId(), "entropy") != null || ClientAged.get(player.getId()) != null || DarkSkin.shows(player); }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) { firstPersonArm(pose, buffers, light, player, side, arm, partial, false); }
    /** {@code resting}: vanilla's own empty hand, with no gesture on it. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial, boolean resting) {
        if (side == player.getMainArm() && ScrapBlade.shows(player)) ScrapBlade.draw(player, pose, buffers, light, arm, side == HumanoidArm.RIGHT ? 1 : -1, partial, resting);
        if (!shows(player) || IrisLink.shadowPass() || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        DarkSkin.arm(player, renderer.getModel(), player.getSkin().texture(), arm, pose, buffers, light, partial);
        ResourceLocation id = AgedSkin.body(player, renderer.getModel(), player.getSkin().texture(), partial);
        if (id == null) return;
        var out = buffers.getBuffer(AgedSkin.type(id));
        arm.render(pose, out, light, OverlayTexture.NO_OVERLAY);
        boolean right = side == HumanoidArm.RIGHT;
        if (!player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) return;
        ModelPart sleeve = right ? renderer.getModel().rightSleeve : renderer.getModel().leftSleeve;
        var was = sleeve.storePose();
        sleeve.copyFrom(arm);
        sleeve.render(pose, out, light, OverlayTexture.NO_OVERLAY);
        sleeve.loadPose(was);
    }
}
