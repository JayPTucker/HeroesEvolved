package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.client.effects.OwnBuffers;
import com.jayptucker.heroesevolved.client.hole.TriesFilm.Another;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Act;
import com.jayptucker.heroesevolved.endgame.TriesMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;

/**
 * Those who aren't there (the user, December 27, 2026: "I also want to see mirages of the space time user"): whoever has gone without sleep for that long sees
 * themselves, over and over, doing all they have done here. Each is one of {@link TriesFilm}'s bodies, drawn whole by its own renderer, but thin, pale and
 * twice over, the two of it never quite together, as anything is to eyes that can't hold still. They are drawn after the fire and the marks, or there would be a
 * hole in the fire wherever one of them stood before it; and they have no shadow.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class TriesMirages {
    private TriesMirages() {}

    /** Whether it is this that is drawing one of them now: nothing else may. */
    static boolean drawing;
    private static final int PALE = 0xFFE6B4;
    private static MultiBufferSource.BufferSource buffers;

    // (Before anybody has touched the pose for it, as aged/BurntBodies is.)
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void keep(RenderLivingEvent.Pre<?, ?> event) {
        if (!drawing && event.getEntity() instanceof Another a && a.of.mirage()) event.setCanceled(true);
    }

    /** After the fire ({@code SetPieceClient}). */
    @SubscribeEvent(priority = EventPriority.LOW) public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), u = UndoneFilm.u(partial);
        List<Another> all = TriesFilm.mirages(u);
        if (all.isEmpty()) return;
        if (buffers == null) buffers = new OwnBuffers();
        Vec3 camera = event.getCamera().getPosition();
        drawing = true;
        try {
            for (Another a : all.stream().sorted(Comparator.comparingDouble((Another a) -> a.distanceToSqr(camera)).reversed()).toList()) one(a, camera, partial, u);
        } finally { drawing = false; }
    }

    private static void one(Another a, Vec3 camera, float partial, float u) {
        Vec3 at = a.getPosition(partial), across = at.subtract(camera).cross(new Vec3(0, 1, 0)).normalize();
        boolean own = a.of.act() == Act.TALLIES;
        // How far apart the two of it are: swimming; further every time they are struck at; and for eyes that are closing, further and further, and together with a start.
        float apart = own ? .34F * Mth.square(Mth.clamp((u - NODS) / (TriesMotion.OUT_COLD - TriesMotion.DROPS_OFF), 0, 1)) : .035F + .03F * Mth.sin(u * .23F + a.of.id() * 2.1F) + .1F * hit(u - HITS - 2) + .22F * hit(u - HITS_AGAIN - 2);
        float shown = a.of.seen(u) * (own ? .34F : a.of.act() == Act.OFFERS ? .62F : .3F + .12F * hit(u - HITS_AGAIN - 2)) * (1 - .22F * (.5F + .5F * Mth.sin(u * .37F + a.of.id())));
        if (a.of.act() == Act.OFFERS) apart *= .6F;
        if (VisualComfort.reduceFlashing()) apart *= .5F;
        for (int side = -1; side <= 1; side += 2) body(a, at.add(across.scale(side * apart)).add(0, side * .012 * Mth.sin(u * .31F + a.of.id()), 0), camera, partial, side < 0 ? shown : .75F * shown);
    }
    private static float hit(float since) { return since < 0 || since > 14 ? 0 : (1 - since / 14) * (1 - since / 14); }

    private static void body(Another a, Vec3 at, Vec3 camera, float partial, float shown) {
        EntityRenderer<? super Another> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(a);
        PoseStack pose = new PoseStack();
        pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        Careful.draw(a, pose, buffers, to -> renderer.render(a, Mth.rotLerp(partial, a.yRotO, a.getYRot()), partial, pose, Likeness.faded(to, shown, PALE), LightTexture.FULL_BRIGHT));
        buffers.endBatch();
    }
}
