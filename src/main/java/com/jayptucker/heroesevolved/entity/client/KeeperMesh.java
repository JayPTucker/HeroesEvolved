package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.keeper.KeeperPose;
import com.jayptucker.heroesevolved.keeper.KeeperRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

import java.util.Map;

/** The shape of the lighthouse's keeper (tools/generate-keeper.py writes it), and how it is put on the bones {@link KeeperRig} works out. */
public final class KeeperMesh {
    private static final ResourceLocation SHAPE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "models/lighthouse_keeper.json");
    static final ResourceLocation BODY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/lighthouse_keeper.png");
    private final Map<String, float[]> parts;

    private KeeperMesh(Map<String, float[]> parts) { this.parts = parts; }
    static KeeperMesh load(ResourceManager from) { return new KeeperMesh(BoneMesh.load(from, SHAPE)); }

    /**
     * All of him, and what he has on: {@code poses} at his feet, turned with him, a block long each way. As he goes it is he who does, and
     * the coat, the hat and the pole stay.
     */
    void draw(PoseStack poses, MultiBufferSource buffers, KeeperPose pose, double clock, int light, int overlay) {
        float here = (float) Mth.clamp(1 - pose.gone() * 1.6, 0, 1);
        for (Map.Entry<KeeperRig.Bone, GuyRig.Placed> bone : KeeperRig.bones(pose, clock).entrySet()) {
            boolean fades = here < 1 && bone.getKey().flesh();
            if (fades && here <= .02F) continue;
            VertexConsumer out = buffers.getBuffer(fades ? RenderType.entityTranslucent(BODY) : RenderType.entityCutoutNoCull(BODY));
            BoneMesh.put(poses.last(), out, parts.get(bone.getKey().mesh), bone.getValue(), 1, 1, 1, fades ? here : 1, light, overlay);
        }
    }
}
