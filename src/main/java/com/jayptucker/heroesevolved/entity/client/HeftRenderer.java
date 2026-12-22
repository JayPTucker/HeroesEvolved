package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.CarryVisuals;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.HeftShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws what a Heavyweight has hold of when it is made of blocks: a block on a shoulder, a tree along the back, a slab
 * overhead, and all of them in the air. Somebody on a shoulder is drawn by their own renderer ({@code render/HeftPoses}).
 */
public final class HeftRenderer extends EntityRenderer<HeftEntity> {
    /** A block on a shoulder is a little smaller than one in the ground, or it stands in the head of whoever carries it. */
    private static final float SHOULDERED = .72F;
    private final BlockRenderDispatcher blocks;

    public HeftRenderer(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }

    @Override public void render(HeftEntity heft, float entityYaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        HeftShape shape = heft.shape();
        if (shape.empty()) return;
        LivingEntity by = heft.carrier();
        int mode = heft.mode();
        Vec3 here = new Vec3(Mth.lerp(partial, heft.xOld, heft.getX()), Mth.lerp(partial, heft.yOld, heft.getY()), Mth.lerp(partial, heft.zOld, heft.getZ()));
        Vec3 middle = by == null ? here.add(0, heft.half(), 0) : heft.middle(partial);
        // A slab goes on lying as it lay; only its light is where it is.
        light = LevelRenderer.getLightColor(heft.level(), BlockPos.containing(middle.add(0, .4, 0)));
        stack.pushPose();
        stack.translate(middle.x - here.x, middle.y - here.y, middle.z - here.z);
        float yaw = by == null ? heft.getYRot() : Mth.rotLerp(partial, by.yBodyRotO, by.yBodyRot), scale = 1, age = heft.age(partial);
        Vec3 pivot = shape.middle();
        switch (mode) {
            case HeftEntity.SWUNG -> {
                // Out from the body, its foot in the hands.
                stack.mulPose(Axis.YP.rotationDegrees(-yaw));
                stack.mulPose(Axis.YP.rotation((float) -HeavyweightGeometry.whirl(age)));
                stack.mulPose(Axis.XP.rotationDegrees(shape.laid() || shape.size(net.minecraft.core.Direction.Axis.Y) > 2 ? 84 : 20));
            }
            case HeftEntity.THROWN -> {
                stack.mulPose(Axis.YP.rotation((float) Mth.atan2(heft.heading.x, heft.heading.z)));
                // The heavier it is, the slower it turns over.
                stack.mulPose(Axis.XP.rotation(age * (.42F - .05F * Math.min(6, heft.weight())) - (shape.laid() ? Mth.HALF_PI : 0)));
            }
            case HeftEntity.ROLLED -> {
                stack.mulPose(Axis.YP.rotation((float) Mth.atan2(heft.heading.x, heft.heading.z)));
                stack.mulPose(Axis.XP.rotation(age * .62F));
                if (shape.laid()) stack.mulPose(Axis.ZP.rotationDegrees(90));
            }
            case HeftEntity.TOPPLED -> {
                // Over from its foot, the way it faces.
                stack.translate(0, -heft.half(), 0);
                stack.mulPose(Axis.YP.rotationDegrees(-heft.getYRot()));
                float over = (float) HeavyweightGeometry.topple(age), settle = age > HeavyweightGeometry.TOPPLES ? (float) (Math.exp(-(age - HeavyweightGeometry.TOPPLES) * .5) * 4 * Math.abs(Math.sin((age - HeavyweightGeometry.TOPPLES) * .9))) : 0;
                stack.mulPose(Axis.XP.rotationDegrees(88 * over - settle));
                stack.mulPose(Axis.YP.rotationDegrees(heft.getYRot()));
                boolean tree = shape.first().is(net.minecraft.tags.BlockTags.LOGS);
                pivot = tree ? new Vec3(.5, 0, .5) : new Vec3(pivot.x, 0, pivot.z);
            }
            default -> {
                stack.mulPose(Axis.YP.rotationDegrees(-yaw));
                float up = heft.risen(partial), eased = up * up * (3 - 2 * up);
                // A tree goes from standing to lying along the back, its foot in front.
                if (shape.laid()) stack.mulPose(Axis.XP.rotationDegrees(-86 * eased));
                else {
                    int seat = heft.seat();
                    boolean shoulder = shape.cells().size() == 1 && (seat == HeavyweightGeometry.OFF || seat == HeavyweightGeometry.MAIN);
                    if (shoulder) {
                        scale = Mth.lerp(eased, 1, SHOULDERED);
                        boolean right = seat == HeavyweightGeometry.MAIN == (by.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
                        stack.translate((right ? -.05 : .05) * eased, -.5 * (1 - scale) - .04 * eased, 0);
                        // In their own eyes it sits at the edge of what they see.
                        if (CarryVisuals.isLocalFirstPersonCarrier(by)) stack.translate((right ? -.22 : .22) * eased, .12 * eased, -.1 * eased);
                        stack.mulPose(Axis.ZP.rotationDegrees((right ? 7 : -7) * eased));
                    }
                    // What is lifted tips back against the body on its way up.
                    stack.mulPose(Axis.XP.rotationDegrees(-26 * Mth.sin(up * Mth.PI)));
                }
            }
        }
        stack.scale(scale, scale, scale);
        stack.translate(-pivot.x, -pivot.y, -pivot.z);
        for (HeftShape.Cell cell : shape.cells()) {
            stack.pushPose();
            stack.translate(cell.at().getX(), cell.at().getY(), cell.at().getZ());
            blocks.renderSingleBlock(cell.state(), stack, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            stack.popPose();
        }
        stack.popPose();
    }
    @Override public ResourceLocation getTextureLocation(HeftEntity heft) { return TextureAtlas.LOCATION_BLOCKS; }
}
