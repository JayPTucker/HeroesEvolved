package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * The mayor's sash (Trello #273): a crimson band with gold edging worn from the right shoulder to the left hip, front
 * and back, with a gold medallion pinned on the chest. Drawn on the body part as posed this frame, so it follows the
 * body; on a vanilla villager over the robe, on an MCA person over their clothes. Who is mayor comes from
 * {@link ClientMayors}. The texture is {@code tools/generate-mayor-sash.py}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class MayorSashLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/mayor_sash.png");
    private static final float PX = 1 / 16F;

    /** Half the body's depth to the sash's face: over a villager's robe, or a person's clothes. */
    private final float depth;
    /** Half its width to the sash on the hip. */
    private final float side;
    /** Where the band meets the left hip, top and bottom (px down from the shoulders): below a villager's folded arms. */
    private final float hipTop, hipBottom;

    private MayorSashLayer(RenderLayerParent<T, M> parent, float depth, float side, float hipTop, float hipBottom) {
        super(parent);
        this.depth = depth;
        this.side = side;
        this.hipTop = hipTop;
        this.hipBottom = hipBottom;
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            boolean villager = type == EntityType.VILLAGER;
            boolean mca = "mca".equals(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace());
            if (!villager && !mca) continue;
            try {
                EntityRenderer<?> renderer = event.getRenderer((EntityType) type);
                if (!(renderer instanceof LivingEntityRenderer living)) continue;
                EntityModel<?> model = living.getModel();
                if (model instanceof VillagerModel<?>) living.addLayer(new MayorSashLayer(living, 3.62F, 4.62F, 9.5F, 14F));
                else if (model instanceof HumanoidModel<?>) living.addLayer(new MayorSashLayer(living, 2.62F, 4.6F, 6.5F, 10.5F));
            } catch (RuntimeException broken) {
                HeroesEvolved.LOGGER.warn("No mayor's sash on {}", type, broken);
            }
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float swing, float amount, float partial,
                       float age, float yaw, float pitch) {
        if (body.isInvisible() || !ClientMayors.is(body)) return;
        ModelPart torso = torso(getParentModel());
        if (torso == null) return;
        pose.pushPose();
        torso.translateAndRotate(pose);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float d = depth, s = side;
        // Model space: y runs down from the shoulders, the chest faces -z, -x is the wearer's right.
        // Front and back: from the right shoulder to the left hip.
        float[][] band = {{-4.5F, -.5F}, {-1.5F, -.5F}, {4.5F, hipTop}, {4.5F, hipBottom}};
        quad(out, p, m, light, 0, 0, -1,
                v(band[0][0], band[0][1], -d, 0, 1), v(band[1][0], band[1][1], -d, 0, 0),
                v(band[2][0], band[2][1], -d, .25F, 0), v(band[3][0], band[3][1], -d, .25F, 1));
        quad(out, p, m, light, 0, 0, 1,
                v(band[0][0], band[0][1], d, .25F, 1), v(band[1][0], band[1][1], d, .25F, 0),
                v(band[2][0], band[2][1], d, .5F, 0), v(band[3][0], band[3][1], d, .5F, 1));
        // Over the right shoulder, and round the left hip.
        float top = -.62F;
        quad(out, p, m, light, 0, -1, 0,
                v(-4.5F, top, -d, .5F, 1), v(-1.5F, top, -d, .5F, 0), v(-1.5F, top, d, .625F, 0), v(-4.5F, top, d, .625F, 1));
        quad(out, p, m, light, 1, 0, 0,
                v(s, hipTop, -d, .625F, 0), v(s, hipBottom, -d, .625F, 1), v(s, hipBottom, d, .75F, 1), v(s, hipTop, d, .75F, 0));
        // The medallion, on the band below the right shoulder, above a villager's folded arms.
        float cx = -2.4F, cy = 1.3F, r = 1.25F, z = -d - .08F;
        quad(out, p, m, light, 0, 0, -1,
                v(cx - r, cy - r, z, .75F, 0), v(cx + r, cy - r, z, .875F, 0), v(cx + r, cy + r, z, .875F, 1), v(cx - r, cy + r, z, .75F, 1));
        pose.popPose();
    }

    private static ModelPart torso(EntityModel<?> model) {
        if (model instanceof HumanoidModel<?> humanoid) return humanoid.body;
        if (model instanceof VillagerModel<?> villager) return villager.root().getChild("body");
        return null;
    }

    private static float[] v(float x, float y, float z, float u, float w) { return new float[] {x * PX, y * PX, z * PX, u, w}; }

    private static void quad(VertexConsumer out, PoseStack.Pose p, Matrix4f m, int light, float nx, float ny, float nz, float[]... corners) {
        for (float[] c : corners)
            out.addVertex(m, c[0], c[1], c[2]).setColor(255, 255, 255, 255).setUv(c[3], c[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(p, nx, ny, nz);
    }
}
