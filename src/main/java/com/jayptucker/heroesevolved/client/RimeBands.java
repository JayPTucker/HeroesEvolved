package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * What a cryokinetic wears of the cold: a band of rime round each sleeve for every still they are allowed, from the wrist up, and a
 * coral thread in one for each still they have ({@link ClientStills#kept}). Three at first, five at Level 10, seven at 20.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class RimeBands extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final String POWER = "cryokinesis";
    private static final float SKIN = .3F, ARMOUR = 1.1F, STEP = 1.62F, HALF = .52F;
    private static final int RIME = 0xE9F6FB, DEEP = 0xC4E4F2, CORAL = 0xFF7259;
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
    private final boolean slim;
    private RimeBands(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new RimeBands(renderer, skin == PlayerSkin.Model.SLIM));
    }
    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) { return ClientReserves.get(player.getId(), POWER) != null; }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), POWER);
        if (held == null || player.isInvisible() || IrisLink.shadowPass()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        float off = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? SKIN : ARMOUR;
        if (model.rightArm.visible) sleeve(pose, buffers.getBuffer(SOLID), light, model.rightArm, true, slim, off, held, player, partial);
        if (model.leftArm.visible) sleeve(pose, buffers.getBuffer(SOLID), light, model.leftArm, false, slim, off, held, player, partial);
    }
    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), POWER);
        if (held == null || IrisLink.shadowPass()) return;
        sleeve(pose, buffers.getBuffer(SOLID), light, arm, side == HumanoidArm.RIGHT, player.getSkin().model() == PlayerSkin.Model.SLIM, SKIN, held, player, partial);
    }

    private static void sleeve(PoseStack pose, VertexConsumer to, int light, ModelPart arm, boolean right, boolean slim, float off, ClientReserves.Held held, AbstractClientPlayer player, float partial) {
        int bands = Math.round(held.capacity), lit = held.surging() ? bands : ClientStills.kept(player.getId());
        TextureAtlasSprite ice = sprite(Blocks.PACKED_ICE), snow = sprite(Blocks.SNOW_BLOCK), white = sprite(Blocks.WHITE_CONCRETE);
        pose.pushPose();
        arm.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        // The arm hangs from the shoulder, 4 wide (3 if slim), and its middle is a pixel off the pivot.
        float wide = slim ? 3 : 4, x0 = right ? (slim ? -2 : -3) : -1, x1 = x0 + wide;
        for (int i = 0; i < bands; i++) {
            // Low on the wrist first; no two quite the same.
            float y = 8.6F - i * STEP, out = off + .18F + .16F * com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash(61, i), half = HALF * (.85F + .3F * com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash(62, i));
            boolean on = i < lit;
            // Hands gone numb: the bands have gone grey.
            int rgb = held.spent() ? 0x9AA6AC : on ? DEEP : RIME;
            box(to, at, light, on ? ice : snow, x0 - out, x1 + out, y - half, y + half, -2 - out, 2 + out, rgb);
            if (on) box(to, at, LightTexture.FULL_BRIGHT, white, x0 - out - .08F, x1 + out + .08F, y - .07F, y + .07F, -2 - out - .08F, 2 + out + .08F, CORAL);
        }
        pose.popPose();
    }
    private static TextureAtlasSprite sprite(net.minecraft.world.level.block.Block block) { return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block.defaultBlockState()); }

    private static void box(VertexConsumer to, PoseStack.Pose at, int light, TextureAtlasSprite from, float x0, float x1, float y0, float y1, float z0, float z1, int rgb) {
        face(to, at, light, from, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, rgb); face(to, at, light, from, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, rgb);
        face(to, at, light, from, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, rgb); face(to, at, light, from, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, rgb);
        face(to, at, light, from, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, rgb); face(to, at, light, from, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, rgb);
    }
    private static void face(VertexConsumer to, PoseStack.Pose at, int light, TextureAtlasSprite from, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz, int rgb) {
        float w = Mth.clamp(Math.abs(bx - ax) + Math.abs(bz - az), 1, 16) / 16, h = Mth.clamp(Math.abs(dy - ay) + Math.abs(dz - az), 1, 16) / 16;
        vertex(to, at, light, ax, ay, az, nx, ny, nz, from.getU(0), from.getV(0), rgb); vertex(to, at, light, bx, by, bz, nx, ny, nz, from.getU(w), from.getV(0), rgb);
        vertex(to, at, light, cx, cy, cz, nx, ny, nz, from.getU(w), from.getV(h), rgb); vertex(to, at, light, dx, dy, dz, nx, ny, nz, from.getU(0), from.getV(h), rgb);
    }
    private static void vertex(VertexConsumer to, PoseStack.Pose at, int light, float x, float y, float z, float nx, float ny, float nz, float u, float v, int rgb) {
        to.addVertex(at, x / 16, y / 16, z / 16).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
    }
}
