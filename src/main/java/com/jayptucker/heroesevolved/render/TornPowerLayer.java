package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.TornPowerArt;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * A body lit by the power the black hole is tearing out of it (endgame/hole/BlackHole.tearPower; the rest is drawn by
 * {@code TornPowerArt}): the whole skin glows in the power's colour, over the animated model (wide and slim arms alike),
 * pulsing faster as the pull grows and stuttering as it's dragged, then draining as the last of it goes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TornPowerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public TornPowerLayer(PlayerRenderer renderer) { super(renderer); }

    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) renderer.addLayer(new TornPowerLayer(renderer));
        }
    }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                 float swing, float amount, float partial, float age, float yaw, float pitch) {
        light(getParentModel(), pose, buffers, player, partial, age);
    }

    /** {@code body}, drawn by {@code model} as posed, lit in the colour of the power being torn out of it, if one is (story actors too). */
    public static void light(net.minecraft.client.model.EntityModel<?> model, PoseStack pose, MultiBufferSource buffers,
                             net.minecraft.world.entity.LivingEntity body, float partial, float age) {
        if (body.isInvisible()) return;
        float glow = TornPowerArt.glow(body.getId(), partial);
        int rgb = TornPowerArt.color(body.getId());
        if (glow <= .01F || rgb < 0) return;
        // A pulse that quickens as it goes, with a stutter now and then, as if it were being yanked.
        float pulse = .78F + .22F * Mth.sin(age * (.25F + .35F * glow));
        float stutter = Mth.sin(age * 2.3F) > .93F ? .55F : 1;
        float k = Mth.clamp(glow * pulse * stutter, 0, 1);
        // Additive: scale the colour itself rather than its alpha. Peter and Claire, filmed close, keep their faces and
        // clothes under it: less of the white in the colour, which added to a pale skin left nothing but white.
        float white = body instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity
                ? .7F * Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) : 0;
        int r = Math.round(((rgb >> 16 & 255) - white) * k), g = Math.round(((rgb >> 8 & 255) - white) * k), b = Math.round(((rgb & 255) - white) * k);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(WHITE)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                0xFF000000 | r << 16 | g << 8 | b);
    }
}
