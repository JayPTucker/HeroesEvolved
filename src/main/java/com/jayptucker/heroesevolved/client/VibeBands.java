package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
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
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Vibe's bands, worn: one standing ring round the forearms for every blow struck in time ({@code vibe/Bands}), from the wrists up,
 * the main arm first and then the other in turn. They hang just off the sleeve in each arm's own space, so they go wherever it
 * goes in third person and in your own hands. Aqua and three-lobed while they ring; apricot and six-lobed when Feedback is ready,
 * and beating hard while it is loose.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VibeBands extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int LIT = 0xF000F0, STEPS = 30;
    /** The first band's height on the arm and the step to the next up it, in the arm's own pixels (its hand ends at 10). */
    private static final float WRIST = 7.4F, STEP = 1.85F;

    private final boolean slim;

    private VibeBands(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new VibeBands(renderer, skin == PlayerSkin.Model.SLIM));
    }

    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "vibe");
        return held != null && !held.spent() && held.shown > .05F;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        if (!shows(player) || player.isInvisible() || IrisLink.shadowPass()) return;
        ClientReserves.Held held = ClientReserves.get(player.getId(), "vibe");
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        for (HumanoidArm side : HumanoidArm.values()) arm(pose, buffers, side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, side, player.getMainArm() == side, slim, held, partial, 1);
    }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        if (!shows(player) || IrisLink.shadowPass()) return;
        arm(pose, buffers, arm, side, player.getMainArm() == side, player.getSkin().model() == PlayerSkin.Model.SLIM, ClientReserves.get(player.getId(), "vibe"), partial, .75F);
    }

    private static void arm(PoseStack pose, MultiBufferSource buffers, ModelPart arm, HumanoidArm side, boolean main, boolean slim, ClientReserves.Held held, float partial, float bright) {
        if (!arm.visible) return;
        var level = Minecraft.getInstance().level;
        float time = level == null ? 0 : level.getGameTime() % 24000 + partial;
        boolean loud = held.surging(), ready = loud || held.glowShown > .5F;
        pose.pushPose();
        arm.translateAndRotate(pose);
        for (int i = main ? 0 : 1; i < Mth.ceil(held.shown - .02F); i += 2) {
            float on = Mth.clamp(held.shown - i, 0, 1), y = WRIST - STEP * (i / 2);
            // One coming on drops down the arm into its place, wide, and closes on the wrist.
            float wide = 1 + 1.1F * (1 - on), beat = loud ? .5F + .5F * Mth.cos(time * Mth.TWO_PI / 20) : 0;
            band(pose, buffers, side == HumanoidArm.RIGHT ? -1 : 1, slim, y - 1.6F * (1 - on), wide * (1 + .22F * beat), ready ? 6 : 3, (ready ? .11F : .075F) + .05F * held.lit(partial), time + i * 1.9F, on * bright * (loud ? 1 : .86F), ready);
        }
        pose.popPose();
    }

    /** One ring about the arm: an upright ribbon and a flat one crossed, so that it is a ring from the side and down the arm alike. */
    private static void band(PoseStack pose, MultiBufferSource buffers, float side, boolean slim, float y, float wide, int lobes, float depth, float time, float alpha, boolean hot) {
        PoseStack.Pose at = pose.last();
        // An arm's box runs 3 out and 1 in from its pivot; a slim one 2 and 1.
        float centre = (slim ? .5F : 1) * side, rx = (slim ? 2.35F : 2.85F) * wide, rz = 2.85F * wide, swing = Mth.cos(time * 1.25F), turn = time * .02F;
        float[][] p = new float[STEPS + 1][3], out = new float[STEPS + 1][2];
        for (int i = 0; i <= STEPS; i++) {
            float angle = Mth.TWO_PI * i / STEPS, r = 1 + depth * swing * Mth.cos(lobes * (angle + turn));
            out[i][0] = Mth.cos(angle); out[i][1] = Mth.sin(angle);
            p[i][0] = (centre + out[i][0] * rx * r) / 16; p[i][2] = out[i][1] * rz * r / 16;
            p[i][1] = (y + .35F * swing * Mth.sin(lobes * (angle + turn))) / 16;
        }
        int r = hot ? 255 : 159, g = hot ? 165 : 242, b = hot ? 82 : 238;
        VertexConsumer solid = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        ring(solid, at, p, out, .36F, 0, hot ? 122 : 10, hot ? 58 : 28, hot ? 16 : 78, .55F * alpha, true);
        ring(solid, at, p, out, .2F, .012F, r, g, b, .95F * alpha, true);
        VertexConsumer light = buffers.getBuffer(com.jayptucker.heroesevolved.client.effects.EffectShaders.lightning());
        ring(light, at, p, out, .75F, .02F, hot ? 255 : 58, hot ? 140 : 114, hot ? 50 : 255, .32F * alpha, false);
        ring(light, at, p, out, .16F, .03F, 242, 255, 255, .6F * alpha, false);
    }

    /** Both ribbons of it, {@code width} pixels across, from either side (these types cull). */
    private static void ring(VertexConsumer buffer, PoseStack.Pose at, float[][] p, float[][] out, float width, float lift, int r, int g, int b, float alpha, boolean entity) {
        int a = Math.clamp(Math.round(255 * alpha), 0, 255);
        float half = width / 32, off = lift / 16;
        for (int i = 0; i < STEPS; i++) for (int flat = 0; flat < 2; flat++) for (int way = -1; way <= 1; way += 2) {
            float s = half * way;
            corner(buffer, at, p[i], out[i], flat == 1, s, off, r, g, b, a, entity); corner(buffer, at, p[i], out[i], flat == 1, -s, off, r, g, b, a, entity);
            corner(buffer, at, p[i + 1], out[i + 1], flat == 1, -s, off, r, g, b, a, entity); corner(buffer, at, p[i + 1], out[i + 1], flat == 1, s, off, r, g, b, a, entity);
        }
    }
    private static void corner(VertexConsumer buffer, PoseStack.Pose at, float[] p, float[] out, boolean flat, float s, float off, int r, int g, int b, int a, boolean entity) {
        float reach = off + (flat ? s : 0);
        buffer.addVertex(at, p[0] + out[0] * reach, p[1] + (flat ? 0 : s), p[2] + out[1] * reach).setColor(r, g, b, a);
        if (entity) buffer.setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(at, 0, 1, 0);
    }
}
