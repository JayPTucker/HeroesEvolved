package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.endgame.SealboundEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws every Endborn, and the End's Sealbound, who have a Strider's body: which body, whose clothes, the one violet eye that glows, and a Hauler's cargo in its hands. */
public final class EndbornRenderer extends MobRenderer<EndbornEntity, EndbornModel> implements FacePortrait<EndbornEntity> {
    private static final ResourceLocation[] STRIDERS = {texture("strider_docker"), texture("strider_nurse"), texture("strider_office"), texture("strider_hiker")},
            HAULERS = {texture("hauler_stevedore"), texture("hauler_builder")};
    private static final ResourceLocation NAVIGATOR = texture("navigator"), TOMAS = texture("tomas"), FIRST = texture("first"), SEALBOUND = texture("sealbound");
    private static final RenderType STRIDER_GLOW = RenderType.eyes(texture("strider_glow")), HAULER_GLOW = RenderType.eyes(texture("hauler_glow")), NAVIGATOR_GLOW = RenderType.eyes(texture("navigator_glow")), FIRST_GLOW = RenderType.eyes(texture("first_glow"));
    private static final BlockState CARGO = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, net.minecraft.core.Direction.UP);
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/endborn/" + name + ".png"); }

    private static final RenderType SEALBOUND_GLOW = RenderType.eyes(texture("sealbound_glow"));
    private static RenderType glow(EndbornEntity e) { return e instanceof SealboundEntity ? SEALBOUND_GLOW : switch (e.kind()) { case STRIDER, TOMAS -> STRIDER_GLOW; case HAULER -> HAULER_GLOW; case NAVIGATOR -> NAVIGATOR_GLOW; case FIRST -> FIRST_GLOW; }; }
    /** The First is taller than any of the others. */
    private static final float FIRST_TALL = 1.2F;

    private final EndbornModel strider, hauler, navigator;

    public EndbornRenderer(EntityRendererProvider.Context context) {
        super(context, new EndbornModel(context.bakeLayer(EndbornModel.STRIDER)), .5F);
        strider = model;
        ModelPart h = context.bakeLayer(EndbornModel.HAULER), n = context.bakeLayer(EndbornModel.NAVIGATOR);
        hauler = new EndbornModel(h);
        navigator = new EndbornModel(n);
        addLayer(new Glow(this));
        addLayer(new Cargo(this));
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(EndbornEntity e) {
        if (e instanceof SealboundEntity) return SEALBOUND;
        int who = Math.floorMod(e.getUUID().hashCode(), 1024);
        return switch (e.kind()) { case STRIDER -> STRIDERS[who % STRIDERS.length]; case HAULER -> HAULERS[who % HAULERS.length]; case NAVIGATOR -> NAVIGATOR; case TOMAS -> TOMAS; case FIRST -> FIRST; };
    }

    @Override public void render(EndbornEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        model = switch (e.kind()) { case STRIDER, TOMAS, FIRST -> strider; case HAULER -> hauler; case NAVIGATOR -> navigator; };
        shadowRadius = e.kind() == Kind.HAULER ? .8F : .5F;
        super.render(e, yaw, partial, stack, buffers, light);
    }
    /** What the dialogue box's frame holds of them, in the model's pixels: how much, and how far down it is looking. */
    private static final float FACE_FRAME = 18, FACE_AT = -15.5F, HAULER_AT = -12;
    /** Their portrait while they speak: they are too tall for the box's bust of a person, which cut them off at the chin. */
    @Override public void renderFace(EndbornEntity e, float age, PoseStack stack, MultiBufferSource buffers) {
        EndbornModel m = switch (e.kind()) { case STRIDER, TOMAS, FIRST -> strider; case HAULER -> hauler; case NAVIGATOR -> navigator; };
        stack.pushPose();
        stack.scale(16 / FACE_FRAME, 16 / FACE_FRAME, 16 / FACE_FRAME);
        m.setupAnim(e, 0, 0, age, 0, 0);
        // Wherever its head is: Tomas talks sitting on the ground, and his frame was empty.
        var moved = m.headMoved();
        stack.translate(-moved.x / 16, -((e.kind() == Kind.HAULER ? HAULER_AT : FACE_AT) + moved.y) / 16, -moved.z / 16);
        m.renderToBuffer(stack, buffers.getBuffer(m.renderType(getTextureLocation(e))), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        m.renderToBuffer(stack, buffers.getBuffer(glow(e)), 0xF00000, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    @Override public Vec3 getRenderOffset(EndbornEntity e, float partial) {
        // Off its feet it can't hold still: one half of it keeps trying to be elsewhere.
        if (e.act() != Act.REEL && e.act() != Act.DYING) return super.getRenderOffset(e, partial);
        return new Vec3(e.getRandom().nextGaussian() * .02, 0, e.getRandom().nextGaussian() * .02);
    }
    @Override protected void scale(EndbornEntity e, PoseStack stack, float partial) {
        if (e.kind() == Kind.FIRST) stack.scale(FIRST_TALL, FIRST_TALL, FIRST_TALL);
        // Going through: it narrows to a line as the seam takes it.
        if (e.act() == Act.FOLD) {
            float k = Mth.clamp((e.actTicks(partial) - EndbornEntity.FOLD_AT * .6F) / (EndbornEntity.FOLD_AT * .5F), 0, 1);
            stack.scale(1 - k * .85F, 1 + k * .12F, 1 - k * .85F);
        }
    }
    @Override protected float getFlipDegrees(EndbornEntity e) { return 90; }

    /** The eye that isn't theirs, and what shows through the seams where the two halves join. */
    private static final class Glow extends RenderLayer<EndbornEntity, EndbornModel> {
        Glow(EndbornRenderer parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, EndbornEntity e, float limb, float amount, float partial, float age, float yaw, float pitch) {
            if (e.isInvisible()) return;
            getParentModel().renderToBuffer(stack, buffers.getBuffer(glow(e)), 0xF00000, OverlayTexture.NO_OVERLAY);
        }
    }
    /** A crate, held out in front in both hands. */
    private static final class Cargo extends RenderLayer<EndbornEntity, EndbornModel> {
        Cargo(EndbornRenderer parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, EndbornEntity e, float limb, float amount, float partial, float age, float yaw, float pitch) {
            if (e.kind() != Kind.HAULER || !e.carrying()) return;
            stack.pushPose();
            getParentModel().translateToCargo(stack);
            // Past the grown hand and in toward the middle of the chest; squared to the forearm, not the wrist.
            stack.translate(9 / 16F, 20 / 16F, -2 / 16F);
            stack.mulPose(Axis.ZP.rotationDegrees(180));
            stack.translate(-.5, -.5, -.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(CARGO, stack, buffers, light, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }
}
