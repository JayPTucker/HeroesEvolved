package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightService;
import com.jayptucker.heroesevolved.styles.Piece;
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

/**
 * Chalk, worn: a Heavyweight's hands, and as they grow the forearms, the arms, and the shoulders. It dries in plates, and
 * what they are holding opens the cracks between them, with a bruise behind. It is dust, not light: the world lights it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ChalkArms extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float SKIN = .3F, ARMOUR = 1.1F;
    /** How far up the arm it goes at each growth, in the arm's own pixels (10 the fingers, -2 the shoulder). */
    private static final float[] TOP = {6.4F, 3, -1.2F, -2.5F};
    /** Round the arm, 16 pixels, and up it, 12: which plate each pixel of it belongs to. */
    private static final int ROUND = 16, UP = 12;
    private static final int[][] PLATE = plates(ROUND, UP, 15, 5), CHEST = plates(8, 6, 7, 9), PALM = plates(4, 4, 3, 13);

    private static int[][] plates(int wide, int high, int n, int seed) {
        int[][] out = new int[wide][high];
        for (int x = 0; x < wide; x++) for (int y = 0; y < high; y++) {
            double best = 1e9;
            for (int i = 0; i < n; i++) {
                double dx = Math.abs(x - Canvas.hash(seed, i) * wide), dy = y - Canvas.hash(seed + 1, i) * high, d = Math.pow(Math.min(dx, wide - dx), 2) + dy * dy * .7;
                if (d < best) { best = d; out[x][y] = i; }
            }
        }
        return out;
    }

    /** What is on a body now: how much of it, how far up, how wide the cracks, and what is missing. */
    private record Coat(float chalk, float top, float crack, boolean chest, boolean broken) {}
    private static Coat coat(AbstractClientPlayer player, float partial) {
        ClientReserves.Held h = ClientReserves.get(player.getId(), "heavyweight");
        if (h == null) {
            // Chalk on a friend's hands: Many Hands.
            for (var a : SetPieceClient.running(Piece.HEAVY_ULT_HANDS)) if (a.seed() == 1 && a.entity() == player.getId()) {
                float t = a.age(partial);
                return new Coat(.9F * Mth.clamp((t - 9) / 6, 0, 1) * Mth.clamp((Piece.HEAVY_ULT_HANDS.ticks - t) / 20, 0, 1), 4.6F, .1F, false, false);
            }
            return null;
        }
        int g = Mth.clamp((int) h.growth, 0, 3);
        float load = Mth.clamp(h.away / Math.max(2, h.capacity), 0, 1.4F), strain = h.eased(HeavyweightService.STRAIN, partial);
        float crack = h.spent() ? .85F : Math.max(.5F * load + .3F * strain, h.surging() ? .62F + .2F * h.burn(partial) + .06F * Mth.sin((player.tickCount + partial) * .5F) : 0);
        return new Coat(h.spent() ? .6F : Mth.clamp(.62F + .3F * Math.max(load, h.lit(partial)), 0, .95F), h.surging() ? -2.5F : TOP[g], crack, g == 3 || h.surging(), h.spent());
    }

    private final boolean slim;
    private ChalkArms(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new ChalkArms(renderer, skin == PlayerSkin.Model.SLIM));
    }

    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) { return coat(player, 0) != null; }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        if (player.isInvisible() || IrisLink.shadowPass()) return;
        Coat coat = coat(player, partial);
        if (coat == null || coat.chalk < .02F) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        float off = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? SKIN : ARMOUR;
        VertexConsumer to = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int side = 0; side < 2; side++) {
            ModelPart part = side == 0 ? model.rightArm : model.leftArm;
            if (part.visible) arm(pose, to, light, part, side == 0 ? -1 : 1, slim, off, coat);
        }
        if (coat.chest && model.body.visible) chest(pose, to, light, model.body, off + .02F, coat);
    }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        if (IrisLink.shadowPass()) return;
        Coat coat = coat(player, partial);
        if (coat == null || coat.chalk < .02F) return;
        arm(pose, buffers.getBuffer(RenderType.entityTranslucent(WHITE)), light, arm, side == HumanoidArm.RIGHT ? -1 : 1, player.getSkin().model() == PlayerSkin.Model.SLIM, SKIN, coat);
    }

    private static void arm(PoseStack pose, VertexConsumer to, int light, ModelPart part, float side, boolean slim, float off, Coat coat) {
        pose.pushPose();
        part.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        // The box: 3 out and 1 in from its pivot (a slim one 2 and 1), 2 each way in depth.
        float in = -1 - off, out = (slim ? 2 : 3) + off, half = 2 + off;
        float[][] corner = {{in, -half}, {out, -half}, {out, half}, {in, half}};
        float gap = .34F * coat.crack;
        for (int face = 0; face < 4; face++) {
            float[] a = corner[face], b = corner[(face + 1) % 4];
            float nx = face == 1 ? 1 : face == 3 ? -1 : 0, nz = face == 0 ? -1 : face == 2 ? 1 : 0;
            for (int y = 0; y < UP; y++) {
                float py = y - 2, cover = Mth.clamp((py + 1 - coat.top) / 2.2F, 0, 1);
                if (cover <= 0) continue;
                for (int x = 0; x < 4; x++) {
                    int col = face * 4 + x, id = col * 17 + y;
                    // Its upper edge is ragged, and it is rubbed thin here and there.
                    float k = coat.chalk * Mth.clamp(cover * 1.5F - .7F * Canvas.hash(21, id), 0, 1) * (.8F + .2F * Canvas.hash(22, id));
                    if (k <= .02F) continue;
                    int me = PLATE[col][y];
                    boolean gone = coat.broken && Canvas.hash(24, me) < .45F;
                    float x0 = x / 4F, x1 = (x + 1) / 4F, y0 = py + (y == 0 ? -off : 0), y1 = py + 1 + (y == UP - 1 ? off : 0);
                    if (coat.crack > .04F) quad(to, at, light, side, a, b, x0, x1, y0, y1, -.05F, nx, nz, 78, 15, 70, k * Math.min(1, coat.crack * 2.4F));
                    if (gone) continue;
                    float g = gap / 4;
                    if (PLATE[(col + ROUND - 1) % ROUND][y] != me) x0 += g;
                    if (PLATE[(col + 1) % ROUND][y] != me) x1 -= g;
                    if (y > 0 && PLATE[col][y - 1] != me) y0 += gap;
                    if (y < UP - 1 && PLATE[col][y + 1] != me) y1 -= gap;
                    float shade = .93F + .07F * Canvas.hash(23, me);
                    quad(to, at, light, side, a, b, x0, x1, y0, y1, 0, nx, nz, (int) (246 * shade), (int) (243 * shade), (int) (233 * shade), k);
                }
            }
        }
        // The end of the fist.
        float w = (out - in) / 4, d = half / 2, y = 10 + off;
        for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
            int me = PALM[x][z];
            float x0 = in + x * w, x1 = x0 + w, z0 = -half + z * d, z1 = z0 + d;
            if (coat.crack > .04F) flat(to, at, light, side, x0, x1, z0, z1, y - .05F, 78, 15, 70, coat.chalk * Math.min(1, coat.crack * 2.4F));
            if (x > 0 && PALM[x - 1][z] != me) x0 += gap; if (x < 3 && PALM[x + 1][z] != me) x1 -= gap;
            if (z > 0 && PALM[x][z - 1] != me) z0 += gap; if (z < 3 && PALM[x][z + 1] != me) z1 -= gap;
            flat(to, at, light, side, x0, x1, z0, z1, y, 246, 243, 233, coat.chalk);
        }
        pose.popPose();
    }
    /** Across the shoulders and down the chest, front and back, thinning as it goes. */
    private static void chest(PoseStack pose, VertexConsumer to, int light, ModelPart body, float off, Coat coat) {
        pose.pushPose();
        body.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        float gap = .34F * coat.crack;
        for (int face = 0; face < 2; face++) for (int x = 0; x < 8; x++) for (int y = 0; y < 6; y++) {
            int me = CHEST[x][y], id = x * 13 + y + face * 131;
            float out = Math.abs(x - 3.5F) / 3.5F, k = coat.chalk * Mth.clamp(1.25F - y / 5.5F + .35F * out - .8F * Canvas.hash(31, id), 0, 1);
            if (k <= .03F) continue;
            float x0 = x - 4, x1 = x0 + 1, y0 = y - (y == 0 ? off : 0), y1 = y + 1, z = (2 + off) * (face == 0 ? -1 : 1);
            float[] a = {x0, z}, b = {x1, z};
            if (coat.crack > .04F) quad(to, at, light, 1, a, b, 0, 1, y0, y1, -.05F, 0, face == 0 ? -1 : 1, 78, 15, 70, k * Math.min(1, coat.crack * 2.4F));
            if (coat.broken && Canvas.hash(32, me) < .45F) continue;
            if (x > 0 && CHEST[x - 1][y] != me) a[0] += gap; if (x < 7 && CHEST[x + 1][y] != me) b[0] -= gap;
            if (y > 0 && CHEST[x][y - 1] != me) y0 += gap; if (y < 5 && CHEST[x][y + 1] != me) y1 -= gap;
            quad(to, at, light, 1, a, b, 0, 1, y0, y1, 0, 0, face == 0 ? -1 : 1, 246, 243, 233, k);
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer to, PoseStack.Pose at, int light, float side, float[] a, float[] b, float x0, float x1, float y0, float y1, float lift, float nx, float nz, int red, int green, int blue, float alpha) {
        float ax = Mth.lerp(x0, a[0], b[0]) + nx * lift, az = Mth.lerp(x0, a[1], b[1]) + nz * lift, bx = Mth.lerp(x1, a[0], b[0]) + nx * lift, bz = Mth.lerp(x1, a[1], b[1]) + nz * lift;
        int c = Mth.clamp(Math.round(alpha * 255), 0, 255);
        vertex(to, at, light, ax * side, y0, az, nx * side, 0, nz, red, green, blue, c); vertex(to, at, light, bx * side, y0, bz, nx * side, 0, nz, red, green, blue, c);
        vertex(to, at, light, bx * side, y1, bz, nx * side, 0, nz, red, green, blue, c); vertex(to, at, light, ax * side, y1, az, nx * side, 0, nz, red, green, blue, c);
    }
    private static void flat(VertexConsumer to, PoseStack.Pose at, int light, float side, float x0, float x1, float z0, float z1, float y, int red, int green, int blue, float alpha) {
        int c = Mth.clamp(Math.round(alpha * 255), 0, 255);
        vertex(to, at, light, x0 * side, y, z0, 0, 1, 0, red, green, blue, c); vertex(to, at, light, x1 * side, y, z0, 0, 1, 0, red, green, blue, c);
        vertex(to, at, light, x1 * side, y, z1, 0, 1, 0, red, green, blue, c); vertex(to, at, light, x0 * side, y, z1, 0, 1, 0, red, green, blue, c);
    }
    private static void vertex(VertexConsumer to, PoseStack.Pose at, int light, float x, float y, float z, float nx, float ny, float nz, int red, int green, int blue, int alpha) {
        to.addVertex(at, x / 16, y / 16, z / 16).setColor(red, green, blue, alpha).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
    }
}
