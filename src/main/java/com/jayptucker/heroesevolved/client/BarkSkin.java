package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * An Overgrowth's bark, on the skin itself: rings of it up both arms from the wrists, one for each that is theirs to spend
 * (the gauge, in both views), and in Gone Wild the plates that climb the rest of them, knees first, until only the face is
 * left. A ring is a row of split staves, each its own height and thickness, so it reads as bark and never as a bangle. It
 * grows in and flakes away a ring at a time ({@link ClientReserves}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BarkSkin extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float PX = 1 / 16F;
    /** Rings to an arm at Level 30, how far apart, and where the first sits (the model's pixels down the arm): above the wrist, so the hand is always their own. */
    private static final int RINGS = 5;
    private static final float WRIST = 6.5F, APART = 1.9F;
    private static final int BARK = 0x6D4830, BARK_L = 0x86623F, BARK_D = 0x553A29, BURNT = 0x241C17, LEAF = 0x4F8F3E, LEAF_L = 0x86B04C;

    private final boolean slim;

    private BarkSkin(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new BarkSkin(renderer, skin == PlayerSkin.Model.SLIM));
    }

    private static ClientReserves.Held held(AbstractClientPlayer player) { return ClientReserves.get(player.getId(), "overgrowth"); }
    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) { return held(player) != null; }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = held(player);
        if (held == null || player.isInvisible() || IrisLink.shadowPass()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        boolean right = player.getMainArm() == HumanoidArm.RIGHT, chest = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        float off = chest ? 1.05F : .3F;
        arm(pose, buffers, light, right ? model.rightArm : model.leftArm, right ? -1 : 1, 0, slim, off, held, partial);
        arm(pose, buffers, light, right ? model.leftArm : model.rightArm, right ? 1 : -1, 1, slim, off, held, partial);
        float k = climbed(held, partial);
        if (k <= 0) return;
        float legs = !player.getItemBySlot(EquipmentSlot.FEET).isEmpty() ? 1.05F : !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty() ? .55F : .3F;
        for (int s = 0; s < 2; s++) {
            Pen pen = Pen.on(pose, s == 0 ? model.rightLeg : model.leftLeg, buffers, light);
            if (pen == null) continue;
            // From the knee down first, then up the thigh.
            for (int i = 0; i < 5; i++) pen.ring(0, 2 + legs, 2 + legs, 10.4F - i * 2.35F, 2.7F, Math.clamp(k * 9 - i, 0, 1), 11 * s + i, 0, .42F);
            pose.popPose();
        }
        Pen body = Pen.on(pose, model.body, buffers, light);
        if (body != null) {
            for (int i = 0; i < 5; i++) body.ring(0, 4 + off, 2 + off, 11.2F - i * 2.4F, 2.8F, Math.clamp(k * 9 - 4 - i, 0, 1), 31 + i, 0, .45F);
            pose.popPose();
        }
        Pen head = Pen.on(pose, model.head, buffers, light);
        if (head != null) {
            // Over the chin, and up round the back of the head: the face is what is left.
            head.ring(0, 4.35F, 4.35F, -.6F, 1.7F, Math.clamp(k * 9 - 8, 0, 1), 47, 0, .35F);
            pose.popPose();
        }
    }

    /** How far bark has climbed them, 0 to 1: with Gone Wild's own time, all of them by the end. */
    private static float climbed(ClientReserves.Held held, float partial) {
        float t = OvergrowthClient.wild(held.entity, partial), out = OvergrowthClient.out(held.entity, partial);
        return Math.max(t < 0 ? 0 : Math.clamp(.08F + .92F * t / GrowthGeometry.WILD, 0, 1), held.flag(OvergrowthService.WOODEN) ? 1 : 0) * (t < 0 ? 1 : out);
    }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm which, ModelPart arm, float partial) {
        ClientReserves.Held held = held(player);
        if (held == null || IrisLink.shadowPass()) return;
        arm(pose, buffers, light, arm, which == HumanoidArm.RIGHT ? -1 : 1, which == player.getMainArm() ? 0 : 1, player.getSkin().model() == PlayerSkin.Model.SLIM, .3F, held, partial);
    }

    /** One arm's rings: they are gained and spent from one arm to the other in turn, wrists first. */
    private static void arm(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part, float side, int which, boolean slim, float off, ClientReserves.Held held, float partial) {
        Pen pen = Pen.on(pose, part, buffers, light);
        if (pen == null) return;
        float half = slim ? 1.5F : 2, centre = side * (slim ? .5F : 1), wild = climbed(held, partial), burnt = held.burn(partial);
        for (int i = 0; i < RINGS; i++) {
            float k = Math.max(Math.clamp(held.shown - (2 * i + which), 0, 1), Math.clamp(wild * 9 - i, 0, 1));
            pen.ring(centre, half + off, 2 + off, WRIST - i * APART, 2.05F + .15F * (i % 2), k, 5 * i + 3 * which, burnt, .3F);
            // Full: a leaf opens on the topmost ring.
            if (k >= 1 && held.shown > held.capacity - .1F && 2 * i + which >= held.capacity - 2.1F) pen.sprig(centre + side * (half + off + .4F), WRIST - i * APART - .9F, side, i);
        }
        pose.popPose();
    }

    /** Draws in one part's own pixels, down +y, the front −z. */
    private record Pen(PoseStack.Pose at, VertexConsumer out, int light) {
        /** A pen on this part (its pose pushed; pop it when done), or null where the part is hidden. */
        static Pen on(PoseStack pose, ModelPart part, MultiBufferSource buffers, int light) {
            if (!part.visible) return null;
            pose.pushPose();
            part.translateAndRotate(pose);
            pose.scale(PX, PX, PX);
            return new Pen(pose.last().copy(), buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), LightTexture.pack(Math.max(5, LightTexture.block(light)), LightTexture.sky(light)));
        }

        private void corner(float x, float y, float z, int col, float nx, float ny, float nz) {
            out.addVertex(at, x, y, z).setColor(col >> 16 & 255, col >> 8 & 255, col & 255, 255).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
        }

        /**
         * A ring of split bark round a limb: {@code hx, hz} its half widths, {@code y} its middle, {@code tall} how tall,
         * {@code k} how far it has grown, {@code thick} how far it stands off.
         */
        void ring(float cx, float hx, float hz, float y, float tall, float k, int seed, float burnt, float thick) {
            if (k <= .03F) return;
            float grown = k * (2 - k);
            for (int face = 0; face < 4; face++) {
                boolean front = face % 2 == 0;
                float along = front ? hx : hz, away = front ? hz : hx, s = face < 2 ? -1 : 1;
                int n = Math.max(3, Math.round(along * 2 / 1.12F));
                for (int j = 0; j < n; j++) {
                    int id = seed * 17 + face * 5 + j;
                    float a = -along + 2 * along * j / n + (j == 0 ? -thick * .5F : .035F), b = -along + 2 * along * (j + 1) / n - (j == n - 1 ? -thick * .5F : .035F);
                    float th = thick * (.55F + .75F * hash(id, 1)) * grown, top = y - tall * grown * (.4F + .42F * hash(id, 2)), low = y + tall * grown * (.38F + .42F * hash(id, 3));
                    int col = shade(hash(id, 4) < .3F ? BARK_L : hash(id, 4) < .72F ? BARK : BARK_D, burnt);
                    stave(cx, front, s, a, b, away, away + th, top, low, col, shade(BARK_D, burnt));
                }
            }
        }
        /** One stave: its face, leaning a little out at the top, and the four sides that show it has a thickness. */
        private void stave(float cx, boolean front, float s, float a, float b, float in, float over, float top, float low, int col, int dark) {
            float lip = over + (over - in) * .35F;
            float[][] p = {{a, top, lip}, {b, top, lip}, {b, low, over}, {a, low, over}, {a, top, in}, {b, top, in}, {b, low, in}, {a, low, in}};
            quad(cx, front, s, p[0], p[1], p[2], p[3], col, 0, 0, 1);
            quad(cx, front, s, p[4], p[5], p[1], p[0], dark, 0, -1, 0);
            quad(cx, front, s, p[3], p[2], p[6], p[7], dark, 0, 1, 0);
            quad(cx, front, s, p[4], p[0], p[3], p[7], dark, -1, 0, 0);
            quad(cx, front, s, p[1], p[5], p[6], p[2], dark, 1, 0, 0);
        }
        private void quad(float cx, boolean front, float s, float[] a, float[] b, float[] c, float[] d, int col, float along, float up, float out) {
            for (float[] p : new float[][]{a, b, c, d}) {
                float x = front ? cx + p[0] : cx + s * p[2], z = front ? s * p[2] : p[0];
                corner(x, p[1], z, col, front ? along : s * out, up, front ? s * out : along);
            }
        }

        /** Two small leaves where a ring meets the skin. */
        void sprig(float x, float y, float side, int seed) {
            for (int i = 0; i < 2; i++) {
                float z = i == 0 ? -1 : 1, tipX = x + side * 1.7F, tipY = y - 1.5F - .3F * i, tipZ = z * 1.5F;
                int col = i == 0 ? LEAF : LEAF_L;
                corner(x, y, 0, col, side, -.6F, 0);
                corner(x + side * 1.1F, y - .3F, z * .2F, col, side, -.6F, 0);
                corner(tipX, tipY, tipZ, col, side, -.6F, 0);
                corner(x + side * .3F, y - 1.2F, z * 1.1F, col, side, -.6F, 0);
            }
        }

        private static float hash(int a, int b) { double v = Math.sin(a * 12.9898 + b * 78.233) * 43758.5453; return (float) (v - Math.floor(v)); }
        private static int shade(int col, float burnt) {
            if (burnt <= 0) return col;
            int r = Mth.lerpInt(burnt, col >> 16 & 255, BURNT >> 16 & 255), g = Mth.lerpInt(burnt, col >> 8 & 255, BURNT >> 8 & 255), b = Mth.lerpInt(burnt, col & 255, BURNT & 255);
            return r << 16 | g << 8 | b;
        }
    }
}
