package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.effects.setpiece.KeeperArt;
import com.jayptucker.heroesevolved.keeper.KeeperEntity;
import com.jayptucker.heroesevolved.keeper.KeeperPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * The keeper of the lighthouse. How he stands is {@code KeeperMotion}'s, which the server reads as well; what a screen adds is only the way
 * out of one thing and into the next. His lamp, and all he does through its light, is {@link KeeperArt}'s.
 */
public final class KeeperRenderer extends EntityRenderer<KeeperEntity> {
    private static final double INTO = 6;
    private final KeeperMesh mesh;

    public KeeperRenderer(EntityRendererProvider.Context context) {
        super(context);
        mesh = KeeperMesh.load(context.getResourceManager());
        shadowRadius = .9F;
        shadowStrength = .7F;
    }

    /** What a screen remembers of him: how he was last drawn, and how he stood when he began what he is doing now. */
    private static final class Seen {
        private int count = -1;
        private double from;
        private KeeperPose last, was;
    }

    /** How he stands in the frame being drawn: for his own art too. */
    public static KeeperPose pose(KeeperEntity him, float partial) {
        KeeperPose now = him.pose(partial);
        Seen seen = him.seen instanceof Seen s ? s : new Seen();
        him.seen = seen;
        double clock = him.tickCount + (double) partial;
        if (seen.count != him.count()) {
            seen.was = seen.count < 0 ? null : seen.last;
            seen.from = clock;
            seen.count = him.count();
        }
        double k = Math.clamp((clock - seen.from) / INTO, 0, 1);
        if (seen.was != null && k < 1 && him.played == null) now = KeeperPose.mix(seen.was, now, k * k * (3 - 2 * k)).has(now.has());
        return seen.last = now;
    }

    @Override public void render(KeeperEntity him, float yaw, float partial, PoseStack poses, MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-him.facing(partial)));
        mesh.draw(poses, buffers, pose(him, partial), him.clock(partial), light, OverlayTexture.pack(0, him.hurtTime > 0));
        poses.popPose();
        super.render(him, yaw, partial, poses, buffers, light);
    }
    /** What falls on him: whatever light there is in the room, his own if it is in his arm or has come back to him, or somebody else's. */
    @Override protected int getBlockLightLevel(KeeperEntity him, BlockPos at) { return Math.max(super.getBlockLightLevel(him, at), KeeperArt.fallsOn(him)); }
    @Override public ResourceLocation getTextureLocation(KeeperEntity him) { return KeeperMesh.BODY; }
}
