package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * A pyrokinetic's ribs, seen through whatever they have on: the bars of a grate, one for every fire they can hold dark (three,
 * five from Level 10, seven from 20). A bar is nearly out until there is a fire behind it; then it is lit from the breastbone
 * outward. Runaway turns them all blue; out of puff, they are black.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class EmberRibs extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float PX = 1 / 16F;
    private static final int DULL = 0x5E1C10, RED = 0xE2431C, GOLD = 0xFFB04A, BLUE = 0x5E92FF, ROOT = 0xBFD6FF;

    private EmberRibs(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new EmberRibs(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "pyrokinesis");
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        if (held == null || held.spent() || player.isInvisible() || !model.body.visible || IrisLink.shadowPass()) return;
        pose.pushPose();
        model.body.translateAndRotate(pose);
        pose.scale(PX, PX, PX);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        PoseStack.Pose at = pose.last();
        int bars = Math.round(held.capacity);
        // Over the coat or the chestplate, whichever is the outermost: they are light coming through it, not something worn.
        float z = -2 - (player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? .32F : 1.08F);
        float gap = bars > 5 ? 1.22F : bars > 3 ? 1.55F : 2.1F, top = 1.5F, breath = .5F + .5F * Mth.sin(age * Mth.TWO_PI / 120);
        for (int i = 0; i < bars; i++) {
            float lit = held.surging() ? 1 : Mth.clamp(held.shown - i, 0, 1), y = top + i * gap;
            float reach = 3.5F - .28F * Math.abs(i - (bars - 1) * .35F), glow = held.surging() ? .8F + .2F * Mth.sin(age * 1.3F + i) : lit * (.82F + .18F * Mth.sin(age * .3F + i * 1.3F));
            int col = held.surging() ? mix(BLUE, ROOT, glow * .5F) : mix(mix(DULL, RED, lit), GOLD, glow * .45F);
            int alpha = Math.round(255 * (held.surging() ? .95F : Mth.lerp(lit, .30F + .10F * breath, .95F)));
            for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 4; k++) {
                // Four lengths to a side, each a little lower than the last: a rib, not a stripe. It is lit from the middle.
                float a = .35F + (reach - .35F) * k / 4F, b = .35F + (reach - .35F) * (k + 1) / 4F, drop = .13F * k * k, next = .13F * (k + 1) * (k + 1), tall = .62F - .07F * k;
                int here = Math.round(alpha * (1 - .16F * k));
                quad(out, at, s * a, y + drop, s * b, y + next, tall, z, col, here);
            }
        }
        // The breastbone they hang from.
        int col = held.surging() ? ROOT : mix(DULL, GOLD, held.share());
        quad(out, at, -.3F, top, .3F, top, (bars - 1) * gap + .7F, z + .01F, col, Math.round(255 * (.25F + .6F * held.share())));
        pose.popPose();
    }

    private static void quad(VertexConsumer out, PoseStack.Pose at, float x0, float y0, float x1, float y1, float tall, float z, int col, int alpha) {
        boolean flip = x1 < x0;
        float a = flip ? x1 : x0, b = flip ? x0 : x1, ya = flip ? y1 : y0, yb = flip ? y0 : y1;
        corner(out, at, a, ya, z, col, alpha); corner(out, at, b, yb, z, col, alpha); corner(out, at, b, yb + tall, z, col, alpha); corner(out, at, a, ya + tall, z, col, alpha);
    }
    private static void corner(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, int col, int alpha) {
        out.addVertex(at, x, y, z).setColor(col >> 16 & 255, col >> 8 & 255, col & 255, alpha).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(at, 0, 0, -1);
    }
    private static int mix(int a, int b, float k) {
        k = Mth.clamp(k, 0, 1);
        return Mth.lerpInt(k, a >> 16 & 255, b >> 16 & 255) << 16 | Mth.lerpInt(k, a >> 8 & 255, b >> 8 & 255) << 8 | Mth.lerpInt(k, a & 255, b & 255);
    }
}
