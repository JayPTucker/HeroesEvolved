package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.signal.SignalPose;
import com.jayptucker.heroesevolved.signal.SignalRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * What the Signalman is made of: tools/generate-signalman.py's boxes, on the bones {@link SignalRig} works out. His hammer is drawn by itself as well:
 * three of it can be hanging in the air at once, a moment after he swung it ({@code client/effects/setpiece/SignalmanArt}).
 */
public final class SignalMesh {
    private static final ResourceLocation SHAPE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "models/signalman.json");
    static final ResourceLocation BODY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/signalman.png");
    private static SignalMesh now;
    private final Map<String, float[]> parts;

    private SignalMesh(Map<String, float[]> parts) { this.parts = parts; }
    static SignalMesh load(ResourceManager from) { return now = new SignalMesh(BoneMesh.load(from, SHAPE)); }

    /** All of him: {@code poses} at his feet, turned with him, a block long each way. */
    void draw(PoseStack poses, MultiBufferSource buffers, SignalPose pose, double clock, int light, int overlay) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
        for (Map.Entry<SignalRig.Bone, GuyRig.Placed> bone : SignalRig.bones(pose, clock).entrySet()) BoneMesh.put(poses.last(), out, parts.get(bone.getKey().mesh), bone.getValue(), 1, 1, 1, 1, light, overlay);
    }

    /** One thing of his in the world with nobody holding it: {@code from} to {@code to}, a second arm or a hammer; tinted, and as solid as {@code a}. */
    public static void alone(PoseStack.Pose pose, MultiBufferSource buffers, String part, GuyRig.Placed at, float r, float g, float b, float a, int light) {
        if (now == null) load(Minecraft.getInstance().getResourceManager());
        BoneMesh.put(pose, buffers.getBuffer(a < 1 ? RenderType.entityTranslucent(BODY) : RenderType.entityCutoutNoCull(BODY)), now.parts.get(part), at, r, g, b, a, light, OverlayTexture.NO_OVERLAY);
    }
}
