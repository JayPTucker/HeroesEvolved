package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The wounds Sylar's last cut leaves (endgame/LastCut): the burst drives the blade's pieces into whoever held it, and
 * here they stay, standing out of the chest, the belly and the sword arm, with blood spreading round each and running
 * down, from the burst until they are on their feet in the new world ({@link LastCutClient#wounded}; endgame/BladeWounds).
 * Drawn from the body parts as posed this frame, so they follow every bend (the throw, the knee, the fall), and on their
 * own arm in front of their eyes ({@link #hand}). The texture is {@code tools/generate-cut-wounds.py}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class WoundLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/cut_wounds.png");
    /** The texture's regions (64 by 64): three splats, a run of blood, a steel face and a broken end. */
    private static final float[] SPLAT_A = {0, 0, 32, 32}, SPLAT_B = {32, 0, 64, 32}, SPLAT_C = {32, 48, 48, 64},
            RUN = {0, 32, 16, 64}, STEEL = {32, 32, 48, 48}, BROKEN = {48, 32, 64, 48};

    /**
     * One piece in the body: where it went in on the part's face (model pixels: x across, y down from the part's top),
     * how far it stands out, its thickness, its lean (degrees across and up), and its blood's size and which splat.
     */
    private record Shard(float x, float y, float out, float thick, float leanX, float leanY, float blood, int splat) {}

    /** In the chest and belly (on the body's front). */
    private static final Shard[] BODY = {
            new Shard(-1.4F, 3.6F, 2.6F, .9F, 18, -12, 4.2F, 0),
            new Shard(1.6F, 4.8F, 1.8F, .7F, -24, 8, 3.4F, 1),
            new Shard(.3F, 7.4F, 3.1F, 1.0F, 6, 20, 4.8F, 2),
            new Shard(-2.6F, 8.8F, 1.4F, .6F, 30, -6, 2.8F, 1),
            new Shard(2.7F, 2.2F, 1.2F, .55F, -14, -20, 2.4F, 0),
    };
    /** In the sword arm (on its front face). */
    private static final Shard[] ARM = {
            new Shard(0, 5.0F, 1.6F, .6F, 10, 14, 2.6F, 2),
    };
    /** Ticks the blood takes to spread to its full size, and to run down. */
    private static final float SPREAD = 50, RUNS = 160;

    private WoundLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new WoundLayer(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        float since = LastCutClient.wounded(player, partial);
        if (since < 0 || player.isInvisible() || player.isSpectator()) return;
        VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        // Over the shirt's outer layer, or a chestplate's.
        float skin = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 2.3F : 3.1F;
        float kept = LastCutClient.kept(player, partial);
        part(pose, v, light, getParentModel().body, BODY, skin, since, kept);
        ModelPart arm = player.getMainArm() == HumanoidArm.RIGHT ? getParentModel().rightArm : getParentModel().leftArm;
        part(pose, v, light, arm, ARM, skin, since, kept);
    }

    /** One of their own arms in front of their eyes ({@link FloatingArms}), as it was just posed and drawn. */
    static void hand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        float since = LastCutClient.wounded(player, partial);
        if (since < 0 || side != player.getMainArm()) return;
        part(pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, arm, ARM, 2.3F, since, LastCutClient.kept(player, partial));
    }

    /** Only the blood of them, all of it, on a body a film draws for itself ({@code client/reborn/SteelFilm}), which has the steel in its own hands. */
    public static void blood(PoseStack pose, MultiBufferSource buffers, int light, ModelPart body, float kept) {
        part(pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, body, BODY, 2.03F, SPREAD + RUNS, kept, false);
    }

    private static void part(PoseStack pose, VertexConsumer v, int light, ModelPart part, Shard[] shards, float skin, float since, float kept) { part(pose, v, light, part, shards, skin, since, kept, true); }
    private static void part(PoseStack pose, VertexConsumer v, int light, ModelPart part, Shard[] shards, float skin, float since, float kept, boolean steel) {
        pose.pushPose();
        part.translateAndRotate(pose);
        float spread = Mth.clamp(since / SPREAD, 0, 1), run = Mth.clamp((since - 10) / RUNS, 0, 1);
        spread = 1 - (1 - spread) * (1 - spread);
        for (int i = 0; i < shards.length; i++) {
            Shard s = shards[i];
            float z = -skin - .01F * i;
            // The blood round it: a splat that spreads, and a run down from it.
            float r = s.blood * (.35F + .65F * spread);
            float[] splat = s.splat == 0 ? SPLAT_A : s.splat == 1 ? SPLAT_B : SPLAT_C;
            quad(v, pose, light, s.x - r, s.y - r, s.x + r, s.y + r, z, splat, Math.round(235 * kept));
            float down = 1.2F + 5 * run * (.6F + .4F * ((i * 37) % 10) / 10F);
            quad(v, pose, light, s.x - .6F, s.y, s.x + .6F, s.y + down, z - .005F, RUN, Math.round(220 * kept));
            // The piece, standing out of it, leaning.
            if (kept > 0 && steel) shard(v, pose, light, s, z, kept);
        }
        pose.popPose();
    }

    /** A flat quad on the part's front face, in model pixels, with a texture region and an alpha. */
    private static void quad(VertexConsumer v, PoseStack pose, int light, float x0, float y0, float x1, float y1, float z,
                             float[] uv, int alpha) {
        Matrix4f m = pose.last().pose();
        float u0 = uv[0] / 64, v0 = uv[1] / 64, u1 = uv[2] / 64, v1 = uv[3] / 64;
        vertex(v, pose, m, x0 / 16, y0 / 16, z / 16, u0, v0, light, alpha, 0, 0, -1);
        vertex(v, pose, m, x0 / 16, y1 / 16, z / 16, u0, v1, light, alpha, 0, 0, -1);
        vertex(v, pose, m, x1 / 16, y1 / 16, z / 16, u1, v1, light, alpha, 0, 0, -1);
        vertex(v, pose, m, x1 / 16, y0 / 16, z / 16, u1, v0, light, alpha, 0, 0, -1);
    }

    /** One piece of the blade: a thin steel box from inside the body out past the face, its outer end broken. */
    private static void shard(VertexConsumer v, PoseStack pose, int light, Shard s, float z, float kept) {
        pose.pushPose();
        pose.translate(s.x / 16, s.y / 16, z / 16);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(s.leanX));
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(s.leanY));
        float h = s.thick / 2 / 16, w = s.thick * 1.6F / 2 / 16, in = .6F / 16, out = s.out * kept / 16;
        Matrix4f m = pose.last().pose();
        // Its corners: across (x), along the blade's width (y), out from the body (-z).
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++)
            c[i] = new Vector3f((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -w : w, (i & 4) == 0 ? in : -out * (1 - .3F * ((i & 3) == 3 ? 1 : 0)));
        face(v, pose, m, light, c[4], c[5], c[7], c[6], BROKEN, 0, 0, -1);
        face(v, pose, m, light, c[0], c[4], c[6], c[2], STEEL, -1, 0, 0);
        face(v, pose, m, light, c[1], c[3], c[7], c[5], STEEL, 1, 0, 0);
        face(v, pose, m, light, c[0], c[1], c[5], c[4], STEEL, 0, -1, 0);
        face(v, pose, m, light, c[2], c[6], c[7], c[3], STEEL, 0, 1, 0);
        pose.popPose();
    }

    private static void face(VertexConsumer v, PoseStack pose, Matrix4f m, int light, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             float[] uv, float nx, float ny, float nz) {
        float u0 = uv[0] / 64, v0 = uv[1] / 64, u1 = uv[2] / 64, v1 = uv[3] / 64;
        vertex(v, pose, m, a.x, a.y, a.z, u0, v0, light, 255, nx, ny, nz);
        vertex(v, pose, m, b.x, b.y, b.z, u0, v1, light, 255, nx, ny, nz);
        vertex(v, pose, m, c.x, c.y, c.z, u1, v1, light, 255, nx, ny, nz);
        vertex(v, pose, m, d.x, d.y, d.z, u1, v0, light, 255, nx, ny, nz);
    }

    private static void vertex(VertexConsumer v, PoseStack pose, Matrix4f m, float x, float y, float z, float u, float w, int light,
                               int alpha, float nx, float ny, float nz) {
        v.addVertex(m, x, y, z).setColor(255, 255, 255, alpha).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose.last(), nx, ny, nz);
    }
}
