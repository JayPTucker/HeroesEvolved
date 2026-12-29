package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.effects.setpiece.SignalmanArt;
import com.jayptucker.heroesevolved.signal.SignalPose;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * The Signalman. How he stands is {@code SignalMotion}'s, which the server reads as well; what a screen adds is only the way out of one thing and into
 * the next. The light of his lamp, and all that hangs in the red of it, is {@link SignalmanArt}'s.
 */
public final class SignalmanRenderer extends EntityRenderer<SignalmanEntity> {
    private static final double INTO = 5;
    private final SignalMesh mesh;

    public SignalmanRenderer(EntityRendererProvider.Context context) {
        super(context);
        mesh = SignalMesh.load(context.getResourceManager());
        shadowRadius = .8F;
        shadowStrength = .7F;
    }

    /** What a screen remembers of him: how he was last drawn, and how he stood when he began what he is doing now. */
    private static final class Seen {
        private int count = -1;
        private double from;
        private SignalPose last, was;
    }

    /** How he stands in the frame being drawn: for his own art too. */
    public static SignalPose pose(SignalmanEntity him, float partial) {
        SignalPose now = him.pose(partial);
        Seen seen = him.seen instanceof Seen s ? s : new Seen();
        him.seen = seen;
        double clock = him.tickCount + (double) partial;
        if (seen.count != him.count()) {
            seen.was = seen.count < 0 ? null : seen.last;
            seen.from = clock;
            seen.count = him.count();
        }
        double k = Math.clamp((clock - seen.from) / INTO, 0, 1);
        if (seen.was != null && k < 1 && him.played == null) now = SignalPose.mix(seen.was, now, k * k * (3 - 2 * k));
        return seen.last = now;
    }

    @Override public void render(SignalmanEntity him, float yaw, float partial, PoseStack poses, MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-him.facing(partial)));
        mesh.draw(poses, buffers, pose(him, partial), him.clock(partial), light, OverlayTexture.pack(0, him.hurtTime > 0));
        poses.popPose();
        super.render(him, yaw, partial, poses, buffers, light);
    }
    /** What falls on him: whatever light there is, and what comes back to him from his own. */
    @Override protected int getBlockLightLevel(SignalmanEntity him, BlockPos at) { return Math.max(super.getBlockLightLevel(him, at), 9); }
    @Override public ResourceLocation getTextureLocation(SignalmanEntity him) { return SignalMesh.BODY; }
}
