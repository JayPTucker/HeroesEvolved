package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Where a wielder's limbs really were when they were last drawn, in the world: read off the model as posed that frame
 * (gestures, flight, walking and all), so light worn on a forearm or a cape hung from the shoulders sits on the body
 * instead of on a guess at it. Kept only for bodies {@link ClientReserves} knows; set pieces draw after every body, so
 * what they read is this frame's. Your own body in first person is never drawn, so it has none.
 * What is drawn on a body without a reserve (somebody whose power is still asleep) asks for it while it lasts: {@link #follow}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BodyTrace extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Index 0 is the right side, 1 the left. */
    public static final class Limbs {
        public final Vec3[] shoulder = new Vec3[2], elbow = new Vec3[2], hand = new Vec3[2], collar = new Vec3[2], hip = new Vec3[2], knee = new Vec3[2], foot = new Vec3[2];
        public Vec3 crown, brow, chest, spine;
        long tick;
    }

    private static final Map<Integer, Limbs> SEEN = new HashMap<>();
    private static final Map<Integer, Long> FOLLOWED = new HashMap<>();

    /** Keeps {@code body}'s limbs too for the next few ticks: asked every frame by what draws on it, and there from the frame after the first. */
    public static void follow(Entity body) {
        if (FOLLOWED.size() > 32) FOLLOWED.clear();
        FOLLOWED.put(body.getId(), body.level().getGameTime());
    }
    private static boolean kept(Entity body) {
        if (ClientReserves.get(body.getId()) != null) return true;
        Long asked = FOLLOWED.get(body.getId());
        return asked != null && Math.abs(body.level().getGameTime() - asked) <= 4;
    }

    private BodyTrace(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new BodyTrace(renderer));
    }

    /** This body's limbs, or null when it has not just been drawn. */
    public static Limbs of(Entity body) {
        Limbs limbs = body == null ? null : SEEN.get(body.getId());
        return limbs != null && Math.abs(body.level().getGameTime() - limbs.tick) <= 2 ? limbs : null;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (!kept(player) || IrisLink.shadowPass() || ClientShade.drawing()) return;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        Limbs l = new Limbs();
        Vec3 heart = at(pose, model.body, camera, 0, 6, 0);
        // A menu or an inventory draws the same body with a transform of its own.
        if (heart.distanceToSqr(player.getPosition(partial)) > 9) return;
        for (int side = 0; side < 2; side++) {
            ModelPart arm = side == 0 ? model.rightArm : model.leftArm, leg = side == 0 ? model.rightLeg : model.leftLeg;
            float out = side == 0 ? -1 : 1;
            l.shoulder[side] = at(pose, arm, camera, out, 0, 0);
            l.elbow[side] = at(pose, arm, camera, out, 4, 0);
            l.hand[side] = at(pose, arm, camera, out, 10, 0);
            l.collar[side] = at(pose, model.body, camera, out * 4, .5F, 2.6F);
            l.hip[side] = at(pose, leg, camera, 0, 0, 0);
            l.knee[side] = at(pose, leg, camera, 0, 6, 0);
            l.foot[side] = at(pose, leg, camera, 0, 12, 0);
        }
        l.crown = at(pose, model.head, camera, 0, -8, 0);
        l.brow = at(pose, model.head, camera, 0, -5, -4);
        l.chest = at(pose, model.body, camera, 0, 4, -2.2F);
        l.spine = at(pose, model.body, camera, 0, 4, 2.2F);
        l.tick = player.level().getGameTime();
        if (SEEN.size() > 64) SEEN.values().removeIf(old -> l.tick - old.tick > 40);
        SEEN.put(player.getId(), l);
    }

    private static Vec3 at(PoseStack pose, ModelPart part, Vec3 camera, float x, float y, float z) {
        pose.pushPose();
        part.translateAndRotate(pose);
        Matrix4f m = pose.last().pose();
        Vector3f v = m.transformPosition(x / 16, y / 16, z / 16, new Vector3f());
        pose.popPose();
        return camera.add(v.x, v.y, v.z);
    }
}
