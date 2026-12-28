package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.regeneration.Growth;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenGeometry;
import com.jayptucker.heroesevolved.regeneration.SeenGrowths;
import com.jayptucker.heroesevolved.regeneration.SeenGrowths.Seen;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;

/**
 * What a regenerating body has grown, on each part of it: open, shut and new, then char, plate, bone, barbs or bitter veins
 * ({@link GrowthModel}). Drawn in each part's own space, so it follows every pose, and in your own hands too. Everybody sees it,
 * because they need to read it: it stays when the gore's turned off.
 */
public final class GrowthLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final RenderType MATTER = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));

    public GrowthLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        if (player.isInvisible() || !any(player)) return;
        VertexConsumer out = buffers.getBuffer(MATTER);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        for (Part part : Part.ALL) {
            ModelPart on = switch (part) { case RIGHT_ARM -> model.rightArm; case LEFT_ARM -> model.leftArm; case RIGHT_LEG -> model.rightLeg; case LEFT_LEG -> model.leftLeg; case BODY -> model.body; };
            if (part.limb() != null && BodyVisuals.missing(player, part.ordinal())) continue;
            pose.pushPose();
            on.translateAndRotate(pose);
            part(pose, out, light, player, part, partial);
            pose.popPose();
        }
    }

    /** The same on an arm a gesture is made with, in first person. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm which, ModelPart arm, float partial) {
        if (!any(player)) return;
        pose.pushPose();
        arm.translateAndRotate(pose);
        part(pose, buffers.getBuffer(MATTER), light, player, which == HumanoidArm.RIGHT ? Part.RIGHT_ARM : Part.LEFT_ARM, partial);
        pose.popPose();
    }

    private static boolean any(AbstractClientPlayer p) { return SeenGrowths.of(p.getId()) != null || ClientReserves.get(p.getId(), "regeneration") != null; }

    /** One part, in that part's space. */
    private static void part(PoseStack pose, VertexConsumer out, int light, AbstractClientPlayer player, Part part, float partial) {
        Seen seen = SeenGrowths.of(player.getId());
        var held = ClientReserves.get(player.getId(), "regeneration");
        boolean all = held != null && held.surging(), pink = held != null && held.spent();
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM, trunk = part == Part.BODY;
        float hx = 2, hy = 6, hz = trunk ? 4 : part.arm() && slim ? 1.5F : 2, cx = part.arm() ? (part == Part.RIGHT_ARM ? -1 : 1) * (slim ? .5F : 1) : 0, cy = part.arm() ? 4 : 6;
        double now = player.level().getGameTime() + (double) partial;
        float clock = (float) ((now + part.ordinal() * 7) % 24000);
        // Left and right are each other's mirror.
        float side = part == Part.LEFT_ARM || part == Part.LEFT_LEG ? -1 : 1;
        PoseStack.Pose at = pose.last();
        GrowthModel.Sink to = (x, y, z, a, b, c, turn, colour, lit) -> box(out, at, lit ? 0xF000F0 : light, cx, cy, side, x, y, z, a, b, c, turn, colour);
        if (all) {
            // Every Scar: all of it, on all of them, and it breathes.
            float breath = 1 + .05F * Mth.sin(clock * .3F);
            for (Growth k : Growth.ALL) if (k != Growth.BITTER || trunk) GrowthModel.growth(to, k, trunk, hx, hy, hz, .85F, (k == Growth.PLATE ? .7F : 1) * breath, clock);
            return;
        }
        if (pink) GrowthModel.skin(to, hx, hy, hz, 1.6F);
        if (seen == null) return;
        int i = part.ordinal();
        if (seen.open(i) != null) {
            float t = (float) (now - seen.opened()[i]), shut = Mth.clamp((t - RegenGeometry.CLOSES * .55F) / (RegenGeometry.CLOSES * .35F), 0, 1);
            GrowthModel.wound(to, hx, hy, hz, Mth.clamp(t / 2, 0, 1) * (1 - shut));
            GrowthModel.skin(to, hx, hy, hz, shut);
        }
        float out01 = Mth.clamp((float) (now - seen.grown()[i]) / 9, 0, 1), k = 1 - (1 - out01) * (1 - out01) * (1 - out01), a = Math.min(1.12F, k * (1 + .18F * Mth.sin(out01 * Mth.PI)));
        // The more of them there are, the more there is of each, until they meet.
        float big = .85F + .09F * seen.count();
        if (out01 < 1 && seen.kind(i) != null) GrowthModel.skin(to, hx, hy, hz, 1 - out01);
        if (seen.kind(i) != null) GrowthModel.growth(to, seen.kind(i), trunk, hx, hy, hz, a, big, clock);
        if (seen.also(i) != null && seen.also(i) != seen.kind(i)) GrowthModel.growth(to, seen.also(i), trunk, hx, hy, hz, a * .92F, big, clock);
    }

    private static final int[][] FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final float[][] CORNER = new float[8][3];

    /** From the growth's space (forward, up, side) to the part's (side, down, back), in blocks. */
    private static void box(VertexConsumer out, PoseStack.Pose pose, int light, float cx, float cy, float side, float x, float y, float z, float a, float b, float c, float[] turn, float[] col) {
        for (int i = 0; i < 8; i++) {
            float u = (i & 1) == 0 ? -a : a, v = (i & 2) == 0 ? -b : b, w = (i & 4) == 0 ? -c : c, px = x + u, py = y + v, pz = z + w;
            if (turn != null) { px = x + turn[0] * u + turn[3] * v + turn[6] * w; py = y + turn[1] * u + turn[4] * v + turn[7] * w; pz = z + turn[2] * u + turn[5] * v + turn[8] * w; }
            CORNER[i][0] = (cx - side * pz) / 16; CORNER[i][1] = (cy - py) / 16; CORNER[i][2] = -px / 16;
        }
        float mx = (CORNER[0][0] + CORNER[7][0]) / 2, my = (CORNER[0][1] + CORNER[7][1]) / 2, mz = (CORNER[0][2] + CORNER[7][2]) / 2;
        int argb = 0xFF000000 | (int) (col[0] * 255) << 16 | (int) (col[1] * 255) << 8 | (int) (col[2] * 255);
        for (int[] f : FACES) {
            float[] p = CORNER[f[0]], q = CORNER[f[1]], r = CORNER[f[2]], s = CORNER[f[3]];
            // A box's own faces point straight out from its middle.
            float nx = (p[0] + r[0]) / 2 - mx, ny = (p[1] + r[1]) / 2 - my, nz = (p[2] + r[2]) / 2 - mz, l = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6F) continue;
            nx /= l; ny /= l; nz /= l;
            for (float[] e : new float[][] {p, q, r, s}) out.addVertex(pose, e[0], e[1], e[2]).setColor(argb).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    /** Where a part is on a body standing there, for what comes off it. */
    public static Vec3 place(LivingEntity e, Part part, float partial) {
        float yaw = Mth.lerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD, h = e.getBbHeight() / 1.8F;
        double side = switch (part) { case RIGHT_ARM -> -.36; case LEFT_ARM -> .36; case RIGHT_LEG -> -.12; case LEFT_LEG -> .12; case BODY -> 0; } * h, up = (part.arm() ? 1.05 : part.leg() ? .38 : 1.1) * h;
        return e.getPosition(partial).add(Mth.cos(yaw) * side, up, Mth.sin(yaw) * side);
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Seeing {
        private static final Map<Integer, Seen> BEFORE = new HashMap<>();
        private static ClientLevel world;
        private static boolean rendering;
        private Seeing() {}

        /** What's gone since the last tick drops off. */
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != world) { SeenGrowths.clear(); BEFORE.clear(); world = level; }
            if (level == null) return;
            for (AbstractClientPlayer p : level.players()) {
                Seen now = SeenGrowths.of(p.getId()), was = now == null ? BEFORE.remove(p.getId()) : BEFORE.put(p.getId(), now);
                if (was == null || was == now || p.isInvisible()) continue;
                for (Part part : Part.ALL) {
                    Growth k = was.kind(part.ordinal());
                    if (k == null || now != null && now.kind(part.ordinal()) != null) continue;
                    Vec3 at = place(p, part, 1);
                    SetPieceClient.play(Piece.REGEN_TORN, at, at, .5F, -1, 1 << k.ordinal());
                }
            }
        }

        /** Your own arm, with what's on it. */
        @SubscribeEvent(priority = EventPriority.LOW) public static void arm(RenderArmEvent event) {
            AbstractClientPlayer p = event.getPlayer();
            if (rendering || event.isCanceled() || p.isInvisible() || !any(p)) return;
            if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
            event.setCanceled(true);
            rendering = true;
            try {
                boolean right = event.getArm() == HumanoidArm.RIGHT;
                PoseStack pose = event.getPoseStack();
                if (right) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), p);
                else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), p);
                pose.pushPose();
                (right ? renderer.getModel().rightArm : renderer.getModel().leftArm).translateAndRotate(pose);
                part(pose, event.getMultiBufferSource().getBuffer(MATTER), event.getPackedLight(), p, right ? Part.RIGHT_ARM : Part.LEFT_ARM, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
                pose.popPose();
            } finally { rendering = false; }
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new GrowthLayer(renderer));
        }
    }
}
