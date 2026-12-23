package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.DragonPose;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Living Seal's whole body: rearing, diving, rolling into a tail sweep, crouching (endgame/DragonPose); its hide, its plates and its horns (entity/client/SealBody). */
@Mixin(EnderDragonRenderer.class)
public abstract class EnderDragonRendererPoseMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void heroes$begin(EnderDragon dragon, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) { SealBody.begin(dragon); }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer heroes$skin(MultiBufferSource buffers, RenderType type, Operation<VertexConsumer> original, EnderDragon dragon, float yaw, float partial) {
        VertexConsumer ours = SealBody.drawing() ? SealBody.skin(buffers, type, dragon, partial) : null;
        return ours == null ? original.call(buffers, type) : ours;
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void heroes$finish(EnderDragon dragon, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (SealBody.drawing()) SealBody.finish(dragon, partial, buffers, light);
    }

    /** The game tilts its Dragon ten degrees for every block it has climbed or dropped in the last few ticks: ours only as far as it should. */
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 1))
    private Quaternionf heroes$tilt(Axis axis, float degrees, Operation<Quaternionf> original, EnderDragon dragon, float yaw, float partial) {
        DragonPose pose = DragonPose.of(dragon, partial);
        return original.call(axis, pose == null ? degrees : pose.tilt(degrees));
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
    private void heroes$pose(EnderDragon dragon, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        DragonPose pose = DragonPose.of(dragon, partial);
        if (pose == null) return;
        stack.translate(0, pose.lift - pose.crouch * .9F, 0);
        stack.mulPose(Axis.XP.rotationDegrees(pose.pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(pose.roll));
        if (pose.scale != 1) stack.scale(Math.max(1e-3F, pose.scale), Math.max(1e-3F, pose.scale), Math.max(1e-3F, pose.scale));
    }
}
