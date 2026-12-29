package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry.Aboard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * The seven aboard the 9:14 ({@link TunnelGeometry#ABOARD}): ordinary people, held in the middle of whatever they were doing when it hit. There is
 * nothing in the world for them while they are held, or while somebody has them over a shoulder: they are drawn here, on the player's own model with
 * its joints turned and nothing else, wherever the carriage or whoever carries them is.
 */
public final class TrainRiders {
    /** How far each joint is turned: arms up in front of them and out to the side, legs, the head down and round; and the whole of them, forward and to their left. */
    public record Pose(float right, float rightOut, float left, float leftOut, float legRight, float legLeft, float head, float headTurn, float over, float side) {}
    private static final Pose[] HELD = {
            new Pose(-.55F, 0, -.5F, 0, -1.45F, -1.4F, .1F, -.7F, 0, 0), new Pose(-2.5F, .2F, -.5F, 0, -1.4F, -1.45F, -.25F, .5F, -.05F, 0),
            new Pose(-1.7F, .5F, -1.25F, .9F, -.95F, .35F, -.35F, .2F, .5F, .25F), new Pose(-2.5F, .4F, -2.1F, .5F, -1.2F, -.7F, .3F, 0, -.45F, -.2F),
            new Pose(-1.3F, .9F, -1.7F, .7F, -1.3F, -.5F, -.3F, -.3F, .35F, -.3F), new Pose(-.9F, .8F, -2.3F, .3F, -.35F, -1, .15F, .3F, .4F, .2F),
            new Pose(-2.95F, .32F, -1.2F, -.1F, 0, .06F, -.05F, 0, 0, 0)};
    /** Over somebody's shoulder, and on their own feet again. */
    public static final Pose CARRIED = new Pose(-2.7F, .15F, -2.5F, .2F, .12F, .2F, -.2F, .3F, 0, 0), STANDS = new Pose(0, .06F, 0, .06F, 0, 0, .05F, 0, 0, 0);
    /** How big Nell is drawn, beside anybody. */
    public static final float SMALL = .68F;

    private static @Nullable PlayerModel<AbstractClientPlayer> model;

    private TrainRiders() {}

    public static Pose held(int i) { return HELD[i % HELD.length]; }

    /** Everybody who is still in vehicle {@code car}, which stands at {@code stand}. Nell's hand moves, if you look for long enough. */
    static void aboard(PoseStack poses, MultiBufferSource buffers, Vec3 camera, ClientLevel level, TrainMesh.Stand stand, int car, int off, boolean lamps) {
        for (int i = 0; i < TunnelGeometry.ABOARD.size(); i++) {
            Aboard a = TunnelGeometry.ABOARD.get(i);
            if (a.car() != car || (off >> i & 1) != 0) continue;
            Vec3 at = stand.point(a.x(), a.y(), a.z());
            if (at.distanceToSqr(camera) > 40 * 40) continue;
            int light = lamps ? net.minecraft.client.renderer.LightTexture.pack(13, 0) : light(level, at.add(0, 1, 0));
            Pose p = held(i);
            if (i == TunnelGeometry.NELL) p = new Pose(p.right, p.rightOut + .1F * Mth.sin(level.getGameTime() % 24000 * .004F), p.left, p.leftOut, p.legRight, p.legLeft, p.head, p.headTurn, p.over, p.side);
            draw(poses, buffers, camera, at, stand.forward(), stand.up(), a.yaw(), a.look(), a.child(), p, light);
        }
    }
    public static int light(ClientLevel level, Vec3 at) { return LevelRenderer.getLightColor(level, BlockPos.containing(at)); }

    /** One of them, feet at {@code at}: {@code forward} and {@code up} are those of whatever they are in, and {@code yaw} is how far round to the right of forward they face. */
    public static void draw(PoseStack poses, MultiBufferSource buffers, Vec3 camera, Vec3 at, Vec3 forward, Vec3 up, float yaw, int look, boolean child, Pose p, int light) {
        if (model == null) model = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        float turn = yaw * Mth.DEG_TO_RAD;
        Vec3 right = forward.cross(up).normalize(), face = forward.scale(Mth.cos(turn)).add(right.scale(Mth.sin(turn))).normalize(), hand = face.cross(up).normalize();
        poses.pushPose();
        poses.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        poses.mulPose(new Quaternionf().setFromNormalized(new Matrix3f((float) hand.x, (float) hand.y, (float) hand.z, (float) up.x, (float) up.y, (float) up.z, (float) -face.x, (float) -face.y, (float) -face.z)));
        float size = .9375F * (child ? SMALL : 1);
        // (They tip about their middle, not about their feet.)
        poses.translate(0, .9 * size, 0);
        poses.mulPose(new Quaternionf().rotateZ(p.side).rotateX(-p.over));
        poses.translate(0, -.9 * size, 0);
        poses.scale(-size, -size, size);
        poses.translate(0, -1.501F, 0);
        PlayerModel<AbstractClientPlayer> m = model;
        m.young = m.crouching = false;
        for (ModelPart part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) part.resetPose();
        m.head.xRot = p.head; m.head.yRot = p.headTurn;
        if (child) { m.head.xScale = m.head.yScale = m.head.zScale = 1.18F; }
        m.rightArm.xRot = p.right; m.rightArm.zRot = p.rightOut;
        m.leftArm.xRot = p.left; m.leftArm.zRot = -p.leftOut;
        m.rightLeg.xRot = p.legRight; m.leftLeg.xRot = p.legLeft;
        boolean sits = p.legRight < -1.3F && p.legLeft < -1.3F;
        m.rightLeg.yRot = sits ? .12F : 0; m.leftLeg.yRot = sits ? -.12F : 0;
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm); m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
        m.renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(CivilianRenderer.skin(look))), light, OverlayTexture.NO_OVERLAY, -1);
        poses.popPose();
    }
}
