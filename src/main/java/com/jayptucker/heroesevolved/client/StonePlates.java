package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.phasing.EarthGeometry;
import com.jayptucker.heroesevolved.phasing.Plates;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * What a geokinetic wears of the ground: a plate of it up each forearm for every hole they are allowed, the lowest lit with a seam of
 * jade for each one that is open, and stone over their boots once they are Planted. It is all cut from whatever they last stood on, so
 * it changes with the country.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class StonePlates extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final String POWER = "phasing";
    private static final float SKIN = .3F, ARMOUR = 1.1F;
    /** How long a plate is down the arm, from one to the next, and how thick, in the arm's own pixels. */
    private static final float LONG = 2.1F, STEP = 1.5F, THICK = .75F;
    private static final int JADE = 0x6FE0A0;
    private static final RenderType STONE = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
    /** What each of them last stood on. */
    private static final Map<Integer, BlockState> CUT_FROM = new HashMap<>();

    private final boolean slim;
    private StonePlates(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new StonePlates(renderer, skin == PlayerSkin.Model.SLIM));
    }

    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) { return ClientReserves.get(player.getId(), POWER) != null; }

    private static TextureAtlasSprite stone(AbstractClientPlayer player) {
        BlockState under = EarthGeometry.footing(player, true);
        if (under != null) CUT_FROM.put(player.getId(), under);
        else if (CUT_FROM.size() > 64) CUT_FROM.clear();
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(CUT_FROM.getOrDefault(player.getId(), Blocks.STONE.defaultBlockState()));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), POWER);
        if (held == null || player.isInvisible() || IrisLink.shadowPass()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        VertexConsumer to = buffers.getBuffer(STONE);
        TextureAtlasSprite from = stone(player);
        float off = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? SKIN : ARMOUR;
        for (int side = 0; side < 2; side++) {
            ModelPart arm = side == 0 ? model.rightArm : model.leftArm;
            if (arm.visible) forearm(pose, to, light, arm, side == 0 ? -1 : 1, slim, off, held, player, from, partial);
        }
        float in = held.eased(Plates.PLANTED, partial);
        if (in <= .02F) return;
        float boot = player.getItemBySlot(EquipmentSlot.FEET).isEmpty() ? SKIN : ARMOUR;
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) if (leg.visible) boot(pose, to, light, leg, boot, in, from, leg == model.leftLeg ? 7 : 0);
    }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), POWER);
        if (held == null || IrisLink.shadowPass()) return;
        forearm(pose, buffers.getBuffer(STONE), light, arm, side == HumanoidArm.RIGHT ? -1 : 1, player.getSkin().model() == PlayerSkin.Model.SLIM, SKIN, held, player, stone(player), partial);
    }

    /** From the knuckles to the elbow, each lying over the one above it like a tile. */
    private static void forearm(PoseStack pose, VertexConsumer to, int light, ModelPart arm, float side, boolean slim, float off, ClientReserves.Held held,
                                AbstractClientPlayer player, TextureAtlasSprite from, float partial) {
        int plates = Math.round(held.capacity), lit = held.surging() ? plates : ClientPits.open(player.getId());
        pose.pushPose();
        arm.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        float out = (slim ? 2 : 3) + off;
        for (int i = 0; i < plates; i++) {
            float y1 = 9.6F - i * STEP, y0 = y1 - LONG, wide = 1.75F + .25F * Canvas.hash(51, i), lift = .3F * Canvas.hash(52, i);
            // Broken Ground has them loose on the arm.
            if (held.surging()) lift += .35F + .3F * Mth.sin((player.tickCount + partial) * .45F + i * 1.7F);
            // Wide at the top of its slope, where the next one down tucks in under it.
            slab(to, at, light, from, side, out + lift, y0, y1, wide, i, 0xFFFFFF);
            if (i < lit) {
                float glow = held.surging() ? .75F + .25F * Mth.sin((player.tickCount + partial) * .5F + i) : 1;
                int rgb = tint(JADE, glow);
                box(to, at, LightTexture.FULL_BRIGHT, white(), side, out + lift - .1F, out + lift + THICK + .16F, y1 - .32F, y1 + .1F, -wide - .1F, wide + .1F, 0, rgb);
            }
        }
        pose.popPose();
    }
    /** A plate: a tile thicker at its lower edge. */
    private static void slab(VertexConsumer to, PoseStack.Pose at, int light, TextureAtlasSprite from, float side, float x, float y0, float y1, float wide, int seed, int rgb) {
        box(to, at, light, from, side, x - .2F, x + THICK * .55F, y0, y0 + LONG * .5F, -wide, wide, seed, tint(rgb, .82F));
        box(to, at, light, from, side, x - .2F, x + THICK, y0 + LONG * .4F, y1, -wide - .12F, wide + .12F, seed + 3, tint(rgb, .92F + .08F * Canvas.hash(53, seed)));
    }
    /** Stone over a boot, creeping up from the sole. */
    private static void boot(PoseStack pose, VertexConsumer to, int light, ModelPart leg, float off, float in, TextureAtlasSprite from, int seed) {
        pose.pushPose();
        leg.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        float r = 2.05F + off;
        box(to, at, light, from, 1, -r - .5F, r + .5F, 12 - 1.8F * in, 12.05F, -r - .9F, r + .5F, seed, 0xFFFFFF);
        // Lumps of it, no two the same height.
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.HALF_PI / 2 + .3F, cx = Mth.clamp(Mth.cos(a) * 3, -r, r), cz = Mth.clamp(Mth.sin(a) * 3, -r, r), w = .8F + .4F * Canvas.hash(54, seed + i), h = (2.2F + 3 * Canvas.hash(55, seed + i)) * in;
            box(to, at, light, from, 1, cx - w, cx + w, 12 - h, 12, cz - w, cz + w, seed + i, tint(0xFFFFFF, .8F + .2F * Canvas.hash(56, seed + i)));
        }
        pose.popPose();
    }

    private static TextureAtlasSprite white() { return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(Blocks.WHITE_CONCRETE.defaultBlockState()); }
    private static int tint(int rgb, float k) { return Math.round((rgb >> 16 & 255) * k) << 16 | Math.round((rgb >> 8 & 255) * k) << 8 | Math.round((rgb & 255) * k); }

    /** A box in the limb's own pixels, wearing its own piece of the block's face, a pixel of it to a pixel. */
    private static void box(VertexConsumer to, PoseStack.Pose at, int light, TextureAtlasSprite from, float side, float x0, float x1, float y0, float y1, float z0, float z1, int seed, int rgb) {
        float u = (int) (Canvas.hash(57, seed) * 9), v = (int) (Canvas.hash(58, seed) * 9);
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        face(to, at, light, from, side, c[0], c[1], c[2], c[3], 0, 0, -1, u, v, rgb); face(to, at, light, from, side, c[5], c[4], c[7], c[6], 0, 0, 1, u, v, rgb);
        face(to, at, light, from, side, c[1], c[5], c[6], c[2], 1, 0, 0, u, v, rgb); face(to, at, light, from, side, c[4], c[0], c[3], c[7], -1, 0, 0, u, v, rgb);
        face(to, at, light, from, side, c[4], c[5], c[1], c[0], 0, -1, 0, u, v, rgb); face(to, at, light, from, side, c[3], c[2], c[6], c[7], 0, 1, 0, u, v, rgb);
    }
    private static void face(VertexConsumer to, PoseStack.Pose at, int light, TextureAtlasSprite from, float side, float[] a, float[] b, float[] c, float[] d, float nx, float ny, float nz, float u, float v, int rgb) {
        float w = Math.min(16 - u, Mth.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2]))), h = Math.min(16 - v, Mth.sqrt(sq(d[0] - a[0]) + sq(d[1] - a[1]) + sq(d[2] - a[2])));
        vertex(to, at, light, a, side, nx, ny, nz, from.getU(u / 16), from.getV(v / 16), rgb); vertex(to, at, light, b, side, nx, ny, nz, from.getU((u + w) / 16), from.getV(v / 16), rgb);
        vertex(to, at, light, c, side, nx, ny, nz, from.getU((u + w) / 16), from.getV((v + h) / 16), rgb); vertex(to, at, light, d, side, nx, ny, nz, from.getU(u / 16), from.getV((v + h) / 16), rgb);
    }
    private static float sq(float v) { return v * v; }
    private static void vertex(VertexConsumer to, PoseStack.Pose at, int light, float[] p, float side, float nx, float ny, float nz, float u, float v, int rgb) {
        to.addVertex(at, p[0] * side / 16, p[1] / 16, p[2] / 16).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx * side, ny, nz);
    }
}
