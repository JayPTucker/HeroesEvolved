package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.RedshiftGlow;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * The light on a Redshift's own body, on the model as it is posed: at speed their teal light pulls ahead of them and their
 * red falls behind; when late light gets home the body lights up magenta with a teal rim; in held light they keep a little
 * of both. Whoever is running late for them ({@code LATE}) trails their red a step behind. Past red there is no body at all.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class RedshiftLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float[] TEAL = {.04F, .82F, .74F}, HOT = {1, .2F, .66F}, RED = {.97F, .09F, .09F};

    private RedshiftLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new RedshiftLayer(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float partial, float age, float headYaw, float pitch) {
        if (IrisLink.shadowPass() || player.isInvisible()) return;
        float late = RedshiftGlow.late(player.getId());
        ClientReserves.Held held = ClientReserves.get(player.getId(), "redshift");
        if (held == null && late <= 0) return;
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        double now = player.level().getGameTime() + (double) partial;
        // Ahead and behind are along the way they go, in the model's own frame (it looks down -z).
        float fast = RedshiftGlow.fast(player.getId(), partial);
        boolean slow = held != null && held.flag(RedshiftService.SLOW_LIGHT);
        float pull = Math.max(fast, slow ? .55F : 0);
        if (late > 0) pull = Math.max(pull, .5F * late);
        if (pull > .03F) {
            float off = RedshiftGlow.turn(player, partial);
            shell(m, pose, buffers, light, off, .42F * pull, RED, .42F * pull);
            shell(m, pose, buffers, light, off, .8F * pull, RED, .2F * pull);
            if (late <= 0) shell(m, pose, buffers, light, off, -.2F * pull, TEAL, .3F * pull);
        }
        // From Level 20 their head turns before its own light does.
        float behind = held != null && held.growth >= 2 && !player.isInvisible() ? RedshiftGlow.headBehind(player, partial) : 0;
        if (Math.abs(behind) > 3) {
            float was = m.head.yRot, a = .85F * Mth.clamp((Math.abs(behind) - 3) / 30, 0, 1);
            m.head.yRot = was + Mth.clamp(behind, -75, 75) * Mth.DEG_TO_RAD;
            // Their own face, still looking where they looked: a thin red one just outside the real one, so neither cuts through the other.
            grow(m, .7F);
            var ghost = buffers.getBuffer(RenderType.entityTranslucentCull(player.getSkin().texture()));
            m.head.render(pose, ghost, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (int) (150 * a) << 24 | 0xFF4A42);
            grow(m, 0);
            m.head.yRot = was;
        }
        float home = ClientRoads.home(player.getId(), now, null);
        if (home >= 0 && home < 9) {
            float k = (float) Math.pow(1 - home / 9, 1.4);
            // Light, not paint: their own colours still show through it, and nothing burns out to white.
            shell(m, pose, buffers, light, 0, 0, HOT, .17F * k);
            grow(m, .9F);
            shell(m, pose, buffers, light, 0, 0, TEAL, .26F * k);
            grow(m, 0);
        }
    }

    /** The body again in plain light, {@code back} blocks behind itself along {@code off} (radians from the way it faces). */
    private static void shell(PlayerModel<?> m, PoseStack pose, MultiBufferSource buffers, int light, float off, float back, float[] col, float a) {
        if (a <= .01F) return;
        boolean[] was = {m.hat.visible, m.jacket.visible, m.leftSleeve.visible, m.rightSleeve.visible, m.leftPants.visible, m.rightPants.visible};
        ModelPart[] outer = {m.hat, m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants};
        for (ModelPart p : outer) p.visible = false;
        pose.pushPose();
        pose.translate(-Mth.sin(off) * back, 0, Mth.cos(off) * back);
        m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(WHITE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                0xFF000000 | (int) (255 * Mth.clamp(col[0] * a, 0, 1)) << 16 | (int) (255 * Mth.clamp(col[1] * a, 0, 1)) << 8 | (int) (255 * Mth.clamp(col[2] * a, 0, 1)));
        pose.popPose();
        for (int i = 0; i < outer.length; i++) outer[i].visible = was[i];
    }
    private static void grow(PlayerModel<?> m, float by) { SelfFigure.grow(m, by); }

    /** Past red, or out of sight. */
    public static boolean unseen(net.minecraft.world.entity.Entity body) {
        if (!(body instanceof net.minecraft.world.entity.player.Player)) return false;
        ClientReserves.Held held = ClientReserves.get(body.getId(), "redshift");
        return held != null && held.flag(RedshiftService.UNSEEN);
    }

    /** Past red, or out of sight: nobody is there to be drawn. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Unseen {
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void pre(RenderPlayerEvent.Pre event) {
            if (unseen(event.getEntity())) event.setCanceled(true);
        }
    }
}
