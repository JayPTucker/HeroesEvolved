package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.DragonPose;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * The Living Seal's head, jaw, wings and legs (endgame/DragonPose). Vanilla sets each part's angles just before drawing
 * it on every pass, so these are applied at the same moment and never accumulate.
 */
@Mixin(targets = "net.minecraft.client.renderer.entity.EnderDragonRenderer$DragonModel")
public abstract class DragonModelPoseMixin {
    @Shadow @Final private ModelPart head;
    @Shadow @Final private ModelPart jaw;
    @Shadow @Final private ModelPart leftWing;
    @Shadow @Final private ModelPart leftWingTip;
    @Shadow @Final private ModelPart rightWingTip;
    @Shadow @Final private ModelPart body;
    @Shadow @Final private ModelPart rightWing;
    @Shadow @Final private ModelPart leftFrontLeg;
    @Shadow @Final private ModelPart leftFrontLegTip;
    @Shadow @Final private ModelPart leftRearLeg;
    @Shadow @Final private ModelPart leftRearLegTip;
    @Shadow @Final private ModelPart rightFrontLeg;
    @Shadow @Final private ModelPart rightFrontLegTip;
    @Shadow @Final private ModelPart rightRearLeg;
    @Shadow @Final private ModelPart rightRearLegTip;
    @Shadow private EnderDragon entity;
    @Shadow private float a;
    /** How many lengths of neck and tail have been drawn this pass: the same part draws all of them. */
    @Unique private int heroes$lengths;

    @Inject(method = "renderToBuffer", at = @At("HEAD"))
    private void heroes$start(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) { heroes$lengths = 0; }

    /** The jaw opens and shuts with every wingbeat: not while it stands, or holds its wings still (DragonPose.calm). */
    @ModifyExpressionValue(method = "renderToBuffer", at = @At(value = "INVOKE", target = "Ljava/lang/Math;sin(D)D", ordinal = 0))
    private double heroes$jaw(double beat) { return heroes$calm(beat, -1); }

    /** And the whole body, legs and all, rides up and down on it: then it stays about halfway. */
    @ModifyExpressionValue(method = "renderToBuffer", at = @At(value = "INVOKE", target = "Ljava/lang/Math;sin(D)D", ordinal = 1))
    private double heroes$bob(double beat) { return heroes$calm(beat, 0); }

    @Unique
    private double heroes$calm(double beat, double held) {
        DragonPose pose = entity == null ? null : DragonPose.of(entity, a);
        return pose == null ? beat : Mth.lerp(pose.calm, beat, held);
    }

    /** Where each bone was drawn, for what the Living Seal wears on it (entity/client/SealBody). */
    @WrapOperation(method = {"renderToBuffer", "renderSide"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void heroes$bone(ModelPart part, PoseStack stack, VertexConsumer buffer, int light, int overlay, int color, Operation<Void> original) {
        original.call(part, stack, buffer, light, overlay, color);
        if (!SealBody.drawing()) return;
        if (part == head) SealBody.bone(SealBody.HEAD, stack, part, jaw);
        else if (part == body) SealBody.bone(SealBody.BODY, stack, part, null);
        else if (part == leftWing) SealBody.bone(SealBody.LEFT_WING, stack, part, leftWingTip);
        else if (part == rightWing) SealBody.bone(SealBody.RIGHT_WING, stack, part, rightWingTip);
        else if (part == leftFrontLeg) SealBody.bone(SealBody.LEFT_ARM, stack, part, leftFrontLegTip);
        else if (part == rightFrontLeg) SealBody.bone(SealBody.RIGHT_ARM, stack, part, rightFrontLegTip);
        else if (part == leftRearLeg) SealBody.bone(SealBody.LEFT_LEG, stack, part, leftRearLegTip);
        else if (part == rightRearLeg) SealBody.bone(SealBody.RIGHT_LEG, stack, part, rightRearLegTip);
        else { int n = heroes$lengths++; SealBody.bone(n < 5 ? SealBody.NECK + n : SealBody.TAIL + n - 5, stack, part, null); }
    }

    @Inject(method = "renderToBuffer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", ordinal = 1))
    private void heroes$head(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        DragonPose pose = entity == null ? null : DragonPose.of(entity, a);
        if (pose == null) return;
        head.xRot += pose.head;
        jaw.xRot = Mth.lerp(pose.jaw, jaw.xRot, .75F);
    }

    @WrapOperation(method = "renderToBuffer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;getLatencyPos(IF)[D"))
    private double[] heroes$bend(EnderDragon dragon, int index, float partial, Operation<double[]> original) {
        double[] at = original.call(dragon, index, partial);
        DragonPose pose = dragon == null ? null : DragonPose.of(dragon, partial);
        if (pose == null) return at;
        double[] bend = DragonPose.bend(pose, index, dragon.tickCount + partial);
        DragonPose.follow(pose, index, at, original.call(dragon, 6, partial));
        // Spinning with a chain in its jaws, it holds its neck straight out: the turn would wind it round itself.
        if (pose.stiff > 0 && index < 6) at[0] = Mth.rotLerp(pose.stiff, (float) at[0], (float) original.call(dragon, 6, partial)[0]);
        at[0] += bend[0];
        at[1] += bend[1];
        return at;
    }

    @Inject(method = "renderSide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", ordinal = 0))
    private void heroes$side(PoseStack stack, VertexConsumer buffer, int light, int overlay, float rotation, ModelPart wing, ModelPart frontLeg,
                             ModelPart frontLegTip, ModelPart frontFoot, ModelPart rearLeg, ModelPart rearLegTip, ModelPart rearFoot, int alpha, CallbackInfo ci) {
        DragonPose pose = entity == null ? null : DragonPose.of(entity, a);
        if (pose == null) return;
        float side = wing == leftWing ? 1 : -1, w = Mth.clamp(pose.hold, 0, 1);
        ModelPart tip = wing == leftWing ? leftWingTip : rightWingTip;
        // Raised high (negative z on the left), slammed down, spread flat, or swept back along the body.
        wing.zRot = Mth.lerp(w, wing.zRot, side * (-.95F * pose.raise + .15F));
        wing.xRot = Mth.lerp(w, wing.xRot, .125F - .35F * pose.sweep);
        wing.yRot = Mth.lerp(w, wing.yRot, side * (-.25F - 1.05F * pose.sweep));
        tip.zRot = Mth.lerp(w, tip.zRot, side * Mth.lerp(pose.spread, .9F, .05F) * (1 - .6F * pose.sweep));
        frontLeg.xRot += -1.1F * pose.front + .35F * pose.crouch;
        frontLegTip.xRot += .4F * pose.front - .3F * pose.crouch;
        rearLeg.xRot += .5F * pose.crouch;
        rearLegTip.xRot += .45F * pose.crouch;
    }
}
