package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.PartModel.Matter;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.shapeshift.PartGeometry;
import com.jayptucker.heroesevolved.shapeshift.PartKind;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.Parts;
import com.jayptucker.heroesevolved.shapeshift.SeenParts;
import com.jayptucker.heroesevolved.shapeshift.SeenParts.Part;
import com.jayptucker.heroesevolved.shapeshift.SeenParts.Seen;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.function.Consumer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Other creatures' parts, on a body that's plainly still theirs ({@link PartModel}, in the coat of whoever each came from,
 * {@link CoatTiles}): in the limb's own space, so it follows every pose, and in your own hands too. The limb it's instead of isn't drawn.
 * And somebody who's the colour of the ground, who is drawn in the ground.
 */
public final class PartLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final RenderType PLAIN = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    private static final ShapeshiftForm FISH = ShapeshiftForm.of(EntityType.DOLPHIN);
    /** How much of a part has to be there before the limb under it isn't. */
    private static final float INSTEAD = .35F;

    public PartLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    private static double now(Entity e, float partial) { return e.level().getGameTime() + (double) partial; }
    private static float clock(Entity e, float partial) { return (float) ((now(e, partial) + e.getId() * 7L) % 24000); }
    private static float there(Seen s, Slot slot, double now) { Part p = s.parts[slot.ordinal()]; return p == null ? 0 : p.there(now); }

    // ---- What isn't drawn
    public static boolean instead(Entity e, int limb) { return SeenParts.of(e.getId()) != null && instead(e, limb, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); }
    /** Whether a limb (0 the head, 1 the arm they use, 2 the other one, 3 their legs) is somebody else's now. */
    public static boolean instead(Entity e, int limb, float partial) {
        Seen s = SeenParts.of(e.getId());
        if (s == null) return false;
        double now = now(e, partial);
        return switch (limb) {
            case 0 -> { Part p = s.parts[Slot.HEAD.ordinal()]; yield s.into(Parts.DRAGON, now, 7) > INSTEAD || p != null && p.kind() != PartKind.EARS && p.there(now) > INSTEAD; }
            case 1 -> there(s, Slot.ARM, now) > INSTEAD || winged(s, now) || s.into(Parts.FOUR, now, 4) > .5F;
            case 2 -> s.into(Parts.BOTH, now, 5) > INSTEAD && there(s, Slot.ARM, now) > INSTEAD || winged(s, now) || s.into(Parts.FOUR, now, 4) > .5F;
            default -> there(s, Slot.LEGS, now) > INSTEAD || s.into(Parts.TAIL, now, 5) > INSTEAD;
        };
    }
    private static boolean winged(Seen s, double now) { return s.into(Parts.WINGS, now, 5) > INSTEAD; }
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Seeing {
        private static ClientLevel world;
        private static boolean rendering;
        private Seeing() {}
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != world) { SeenParts.clear(); world = level; }
        }
        @SubscribeEvent public static void hide(RenderPlayerEvent.Pre event) {
            var p = event.getEntity();
            if (SeenParts.of(p.getId()) == null) return;
            PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
            float partial = event.getPartialTick();
            boolean right = p.getMainArm() == HumanoidArm.RIGHT;
            if (instead(p, 0, partial)) model.head.visible = model.hat.visible = false;
            if (instead(p, 1, partial)) (right ? model.rightArm : model.leftArm).visible = (right ? model.rightSleeve : model.leftSleeve).visible = false;
            if (instead(p, 2, partial)) (right ? model.leftArm : model.rightArm).visible = (right ? model.leftSleeve : model.rightSleeve).visible = false;
            if (instead(p, 3, partial)) model.rightLeg.visible = model.leftLeg.visible = model.rightPants.visible = model.leftPants.visible = false;
        }
        /** On wings: wherever they look, and not down very fast. */
        @SubscribeEvent public static void glide(PlayerTickEvent.Pre event) {
            if (!(event.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player || p.onGround() || p.isInWater() || p.getAbilities().flying) return;
            Seen s = SeenParts.of(p.getId());
            Vec3 was = p.getDeltaMovement();
            if (s == null || !s.is(Parts.WINGS) || was.y > .02) return;
            Vec3 look = p.getLookAngle(), level = look.multiply(1, 0, 1);
            level = level.lengthSqr() < 1e-4 ? Vec3.ZERO : level.normalize().scale(PartGeometry.GLIDES * (1 - .35 * look.y));
            p.setDeltaMovement(was.lerp(new Vec3(level.x, -PartGeometry.SINKS * (1 - Math.min(0, look.y) * 4), level.z), .2));
            p.resetFallDistance();
        }
        /** Your own arm, when it's somebody else's. */
        @SubscribeEvent(priority = EventPriority.LOW) public static void arm(RenderArmEvent event) {
            AbstractClientPlayer p = event.getPlayer();
            if (rendering || event.isCanceled() || p.isInvisible() || SeenParts.of(p.getId()) == null || MorphClient.form(p.getId()) != null) return;
            if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            boolean right = event.getArm() == HumanoidArm.RIGHT, hidden = instead(p, event.getArm() == p.getMainArm() ? 1 : 2, partial);
            event.setCanceled(true);
            rendering = true;
            try {
                PoseStack pose = event.getPoseStack();
                // Posed the way vanilla poses it, and drawn into nothing if it isn't there.
                MultiBufferSource to = hidden ? type -> NOTHING : event.getMultiBufferSource();
                if (right) renderer.renderRightHand(pose, to, event.getPackedLight(), p); else renderer.renderLeftHand(pose, to, event.getPackedLight(), p);
                ModelPart arm = right ? renderer.getModel().rightArm : renderer.getModel().leftArm, sleeve = right ? renderer.getModel().rightSleeve : renderer.getModel().leftSleeve;
                if (!hidden) ground(pose, event.getMultiBufferSource(), event.getPackedLight(), p, partial, (out, colour) -> { arm.render(pose, out, event.getPackedLight(), OverlayTexture.NO_OVERLAY, colour); sleeve.render(pose, out, event.getPackedLight(), OverlayTexture.NO_OVERLAY, colour); });
                armPart(pose, event.getMultiBufferSource(), event.getPackedLight(), p, event.getArm(), arm, partial);
            } finally { rendering = false; }
        }
    }
    /** Where an arm that isn't there is drawn. */
    private static final VertexConsumer NOTHING = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
    /** An arm a gesture is made with, in first person, already placed. True if theirs isn't to be drawn as well. */
    public static boolean firstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm which, ModelPart arm, float partial) {
        if (SeenParts.of(player.getId()) == null) return false;
        armPart(pose, buffers, light, player, which, arm, partial);
        return instead(player, which == player.getMainArm() ? 1 : 2, partial);
    }
    /** The ground's colours over that arm, once it's been drawn. */
    public static void firstPersonGround(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, float partial) {
        ground(pose, buffers, light, player, partial, (out, colour) -> { arm.render(pose, out, light, OverlayTexture.NO_OVERLAY, colour); sleeve.render(pose, out, light, OverlayTexture.NO_OVERLAY, colour); });
    }

    // ---- On a body
    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
        Seen s = SeenParts.of(p.getId());
        if (s == null || p.isInvisible()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        int over = LivingEntityRenderer.getOverlayCoords(p, 0);
        double now = now(p, partial);
        float clock = clock(p, partial);
        ground(pose, buffers, light, p, partial, (out, colour) -> model.renderToBuffer(pose, out, light, over, colour));
        for (HumanoidArm side : HumanoidArm.values()) armPart(pose, buffers, light, p, side, side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, partial);

        // Legs: one each, or eight, or both of them one tail.
        Part legs = s.parts[Slot.LEGS.ordinal()];
        float tail = s.into(Parts.TAIL, now, 5), a = legs == null ? 0 : legs.there(now), roll = legs == null ? 0 : legs.rolling(now);
        if (tail > .05F && a < INSTEAD) in(pose, model.rightLeg, () -> boxes(pose, buffers, light, over, CoatTiles.of(FISH), 0, 6, 1, to -> PartModel.tail(to, tail, clock)));
        else if (legs != null && (a > .02F || roll > 0)) {
            var coat = CoatTiles.of(legs.form());
            if (legs.kind() == PartKind.CLIMBERS) {
                float hip = (model.rightLeg.y + model.leftLeg.y) / 2, back = (model.rightLeg.z + model.leftLeg.z) / 2, walk = (limbSwing * .9F) % Mth.TWO_PI;
                boolean wall = !p.onGround() && p.horizontalCollision || !p.onGround() && SeenParts.climbs(p);
                pose.pushPose();
                pose.translate(0, hip / 16, back / 16);
                boxes(pose, buffers, light, over, coat, 0, 0, 1, to -> PartModel.climbers(to, a, walk, Math.min(1, limbSwingAmount * 1.4F), Math.max(6, 24 - hip), wall ? 7 : 0));
                pose.popPose();
            } else for (int i = 0; i < 2; i++) {
                float side = i == 0 ? 1 : -1;
                in(pose, i == 0 ? model.rightLeg : model.leftLeg, () -> boxes(pose, buffers, light, over, coat, 0, 6, side, to -> PartModel.leg(to, legs.kind(), legs.form().type(), a)));
            }
            for (int i = 0; i < 2; i++) in(pose, i == 0 ? model.rightLeg : model.leftLeg, () -> boxes(pose, buffers, light, over, coat, 0, 6, 1, to -> PartModel.plates(to, roll, 6, -6, 2.8F, 2.8F)));
        }

        // Hide, and it's round all of them when it's shut.
        Part hide = s.parts[Slot.HIDE.ordinal()];
        if (hide != null) {
            float h = hide.there(now), shut = s.into(Parts.SHUT, now, 3), n = hide.rolling(now);
            in(pose, model.body, () -> boxes(pose, buffers, light, over, CoatTiles.of(hide.form()), 0, 6, 1, to -> { PartModel.hide(to, hide.kind(), h, shut, clock); PartModel.plates(to, n, 7, -7, 3.4F, 5.2F); }));
        }

        // Here Be Dragons: the neck, the head and the tail. The wings are where the arms were.
        float dragon = s.into(Parts.DRAGON, now, 7);
        if (dragon > .05F) {
            float jaw = p.level().getGameTime() - s.began[7] > PartGeometry.DRAGON_BREATHES && s.is(Parts.DRAGON) ? .75F + .25F * Mth.sin(clock * .9F) : .1F;
            in(pose, model.head, () -> boxes(pose, buffers, light, over, CoatTiles.RED, 0, -4, 1, to -> PartModel.dragon(to, dragon, jaw, clock)));
            in(pose, model.body, () -> boxes(pose, buffers, light, over, CoatTiles.RED, 0, 6, 1, to -> PartModel.dragonTail(to, dragon, clock)));
        }
        Part head = s.parts[Slot.HEAD.ordinal()];
        if (head != null && dragon < INSTEAD) {
            float h = head.there(now), n = head.rolling(now), jaw = ClientArmPoseState.get(p.getId()) == ArmPose.SHIFT_BITE ? PartModel.jaw(ClientArmPoseState.ageTicks(p.getId())) : ClientArmPoseState.get(p.getId()) == ArmPose.SHIFT_CALL ? .5F : 0;
            in(pose, model.head, () -> boxes(pose, buffers, light, over, CoatTiles.of(head.form()), 0, -4, 1, to -> { PartModel.head(to, head.kind(), head.form().type(), h, jaw, clock); PartModel.plates(to, n, -4, 6, 5.2F, 5.2F); }));
        }
    }
    private static void in(PoseStack pose, ModelPart part, Runnable draw) { pose.pushPose(); part.translateAndRotate(pose); draw.run(); pose.popPose(); }

    /** Whatever's on this arm: the one they use, or both; a leg, if they're on all four; a wing. */
    private static void armPart(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, HumanoidArm which, ModelPart arm, float partial) {
        Seen s = SeenParts.of(p.getId());
        if (s == null) return;
        boolean main = which == p.getMainArm();
        double now = now(p, partial);
        float side = which == HumanoidArm.RIGHT ? 1 : -1, clock = clock(p, partial) + (main ? 0 : 40), cx = -side * (p.getSkin().model() == PlayerSkin.Model.SLIM ? .5F : 1);
        int over = LivingEntityRenderer.getOverlayCoords(p, 0);
        float four = s.into(Parts.FOUR, now, 4), wings = s.into(Parts.WINGS, now, 5);
        Part legs = s.parts[Slot.LEGS.ordinal()], on = s.parts[Slot.ARM.ordinal()];
        if (four > .05F && legs != null) { in(pose, arm, () -> boxes(pose, buffers, light, over, CoatTiles.of(legs.form()), cx, 4, side, to -> PartModel.leg(to, PartKind.HOOVES, legs.form().type(), Math.min(four, 1)))); return; }
        if (wings > .05F) {
            ArmPose doing = ClientArmPoseState.get(p.getId());
            float flap = doing == ArmPose.SHIFT_FLAP ? Mth.cos(Math.min(1, ClientArmPoseState.ageTicks(p.getId()) / 7) * Mth.TWO_PI) : .2F * Mth.sin(clock * .2F);
            in(pose, arm, () -> boxes(pose, buffers, light, over, s.into(Parts.DRAGON, now, 7) > .05F ? CoatTiles.RED : CoatTiles.of(ShapeshiftForm.of(EntityType.PARROT)), cx, 4, side, to -> PartModel.wing(to, wings * (s.is(Parts.DRAGON) ? 1.45F : 1), flap)));
            return;
        }
        if (on == null) return;
        float both = main ? 1 : s.into(Parts.BOTH, now, 5), a = on.there(now) * both, roll = on.rolling(now);
        if (both <= .02F) return;
        // One that's gone out after somebody is drawn where it's gone.
        boolean out = on.kind() == PartKind.TENTACLE && SetPieceClient.boundTo(Piece.SHIFT_REACH, p.getId()) != null;
        in(pose, arm, () -> boxes(pose, buffers, light, over, CoatTiles.of(on.form()), cx, 4, side, to -> { if (!out) PartModel.arm(to, on.kind(), on.form().type(), a, clock); PartModel.plates(to, roll, 4, -8, 3, 3); }));
    }

    /**
     * The same on a whole creature they've turned into: near enough. Somebody will notice that it's a cow with an iron arm, and that's fair.
     * {@code pose} stands at its feet, before it's turned.
     */
    static void onCreature(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.world.entity.player.Player p, LivingEntity body, float partial) {
        Seen s = SeenParts.of(p.getId());
        if (s == null) return;
        double now = now(p, partial);
        float clock = clock(p, partial), h = body.getBbHeight() * 16, w = body.getBbWidth() * 16, k = Mth.clamp(body.getBbHeight() / 1.4F, .5F, 1.6F);
        int over = LivingEntityRenderer.getOverlayCoords(body, 0);
        for (Part part : s.parts) {
            if (part == null || part.there(now) < .05F) continue;
            float a = part.there(now);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot)));
            pose.scale(-1, -1, 1);
            // Down is up in here, and a sixteenth's a pixel, as it is in a model.
            switch (part.slot()) {
                case ARM -> { pose.translate(-w * .42F / 16, -h * .62F / 16, -w * .4F / 16); pose.scale(k, k, k); boxes(pose, buffers, light, over, CoatTiles.of(part.form()), 0, 0, 1, to -> PartModel.arm(to, part.kind(), part.form().type(), a, clock)); }
                case LEGS -> { pose.translate(0, -h * .4F / 16, w * .3F / 16); pose.scale(k, k, k); boxes(pose, buffers, light, over, CoatTiles.of(part.form()), 0, 0, 1, to -> { if (part.kind() == PartKind.CLIMBERS) PartModel.climbers(to, a, 0, 0, h * .4F / k, 0); }); }
                case HIDE -> { pose.translate(0, -h * .72F / 16, 0); pose.mulPose(Axis.XP.rotationDegrees(80)); pose.scale(k, k, k); boxes(pose, buffers, light, over, CoatTiles.of(part.form()), 0, 0, 1, to -> PartModel.hide(to, part.kind(), a, 0, clock)); }
                case HEAD -> { pose.translate(0, -h * .95F / 16, -w * .75F / 16); pose.scale(k * .85F, k * .85F, k * .85F); boxes(pose, buffers, light, over, CoatTiles.of(part.form()), 0, 0, 1, to -> PartModel.head(to, part.kind(), part.form().type(), a, 0, clock)); }
            }
            pose.popPose();
        }
    }

    // ---- The colour of the ground
    private interface Over { void draw(VertexConsumer out, int colour); }
    private static void ground(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial, Over draw) {
        Seen s = SeenParts.of(p.getId());
        if (s == null || s.block < 0) return;
        float k = s.into(Parts.BLEND, now(p, partial), 9);
        if (k < .03F) return;
        draw.draw(buffers.getBuffer(RenderType.entityTranslucent(CoatTiles.skin(s.block, p.level(), p.blockPosition().below()))), Math.round(k * 255) << 24 | 0xFFFFFF);
    }

    // ---- Boxes
    private static final int[][] FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final float[][] CORNER = new float[8][5];

    /** Everything {@code what} draws, by what it's made of: plain things, then the coat, then what can be seen through. */
    static void boxes(PoseStack stack, MultiBufferSource buffers, int light, int over, CoatTiles.Coat coat, float cx, float cy, float side, Consumer<PartModel.Sink> what) {
        PoseStack.Pose pose = stack.last();
        for (int pass = 0; pass < 3; pass++) {
            int now = pass;
            VertexConsumer[] out = new VertexConsumer[1];
            what.accept((x, y, z, a, b, c, turn, col, of) -> {
                if ((of == Matter.COAT ? 1 : of == Matter.JELLY ? 2 : 0) != now) return;
                if (out[0] == null) out[0] = buffers.getBuffer(now == 0 ? PLAIN : now == 1 ? RenderType.entityCutoutNoCull(coat.tile()) : RenderType.entityTranslucent(coat.tile()));
                boolean plain = coat.tile().getPath().endsWith("white.png");
                float[] colour = now > 0 && plain ? new float[] {Math.min(1, col[0] * coat.mean()[0]), Math.min(1, col[1] * coat.mean()[1]), Math.min(1, col[2] * coat.mean()[2])} : col;
                box(out[0], pose, of == Matter.LIT ? 0xF000F0 : light, over, cx, cy, side, x, y, z, a, b, c, turn, colour, now == 2 ? .62F : 1);
            });
        }
    }
    /** From the part's space (forward, up, side) to the limb's (side, down, back), in blocks. A pixel of coat is a pixel of them. */
    private static void box(VertexConsumer out, PoseStack.Pose pose, int light, int over, float cx, float cy, float side, float x, float y, float z, float a, float b, float c, float[] turn, float[] col, float alpha) {
        for (int i = 0; i < 8; i++) {
            float u = (i & 1) == 0 ? -a : a, v = (i & 2) == 0 ? -b : b, w = (i & 4) == 0 ? -c : c, px = x + u, py = y + v, pz = z + w;
            if (turn != null) { px = x + turn[0] * u + turn[3] * v + turn[6] * w; py = y + turn[1] * u + turn[4] * v + turn[7] * w; pz = z + turn[2] * u + turn[5] * v + turn[8] * w; }
            CORNER[i][0] = (cx - side * pz) / 16; CORNER[i][1] = (cy - py) / 16; CORNER[i][2] = -px / 16;
        }
        float mx = (CORNER[0][0] + CORNER[7][0]) / 2, my = (CORNER[0][1] + CORNER[7][1]) / 2, mz = (CORNER[0][2] + CORNER[7][2]) / 2;
        int argb = Math.round(alpha * 255) << 24 | Math.round(Math.min(1, col[0]) * 255) << 16 | Math.round(Math.min(1, col[1]) * 255) << 8 | Math.round(Math.min(1, col[2]) * 255);
        for (int f = 0; f < 6; f++) {
            int[] face = FACES[f];
            float[] p = CORNER[face[0]], r = CORNER[face[2]];
            // A box's own faces point straight out from its middle.
            float nx = (p[0] + r[0]) / 2 - mx, ny = (p[1] + r[1]) / 2 - my, nz = (p[2] + r[2]) / 2 - mz, l = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6F) continue;
            nx /= l; ny /= l; nz /= l;
            for (int i : face) {
                float u = (i & 1) == 0 ? -a : a, v = (i & 2) == 0 ? -b : b, w = (i & 4) == 0 ? -c : c;
                float s = f < 4 ? x + u : z + w, t = f == 2 || f == 3 ? z + w : y + v;
                out.addVertex(pose, CORNER[i][0], CORNER[i][1], CORNER[i][2]).setColor(argb).setUv(s / 16, t / 16).setOverlay(over).setLight(light).setNormal(pose, nx, ny, nz);
            }
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
            CoatTiles.clear();
            for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new PartLayer(renderer));
        }
    }
}
