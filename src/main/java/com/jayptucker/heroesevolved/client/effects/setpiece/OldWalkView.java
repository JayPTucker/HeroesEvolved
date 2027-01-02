package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientExiles;
import com.jayptucker.heroesevolved.client.ClientSeams;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.OwnBuffers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Being in the old land: it opens from the middle of you to the whole view, in its own evening light, and this world stays
 * over it as thin as glass, so a walker sees the wall they are about to come out in. Drawn once this world is finished,
 * over a copy of it. Everyone else in there is drawn solid: the others who walk, those who tumble, and yourself from outside.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class OldWalkView {
    /** How much of this world is still seen. */
    private static final float GLASS = .17F;
    private static RenderTarget here;
    private static MultiBufferSource.BufferSource buffers;

    private OldWalkView() {}

    static { OldLandView.behind((land, c, pose, buffers, partial) -> { tumbling(land, c, pose, buffers, partial); StayedView.draw(land, c, pose, buffers, partial); OldSelfView.draw(land, c, pose, buffers, partial); blasts(land, c); }); }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ClientExiles.View view = ClientExiles.view(partial);
        Minecraft mc = Minecraft.getInstance();
        if (view == null || mc.level == null || mc.player == null || !OldLandView.ready(view.land()) || !mc.getMainRenderTarget().isStencilEnabled()) return;
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        OldLandView.Piece land = OldLandView.nearest(view.land(), mc.player.position(), true);
        if (land == null) return;
        copy(mc);
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix().set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try { OldLandView.draw(mc, () -> draw(mc, OldLandView.canvas(mc, eye, partial), view, land, camera, partial)); }
        finally { stack.popMatrix(); RenderSystem.applyModelViewMatrix(); }
    }

    private static void draw(Minecraft mc, Canvas c, ClientExiles.View view, OldLandView.Piece land, Camera camera, float partial) {
        Vec3 eye = c.camera(), look = new Vec3(camera.getLookVector());
        boolean out = camera.isDetached();
        Vec3 mid = out ? mc.player.getPosition(partial).add(0, 1.05, 0) : eye.add(look.scale(1.2)), face = out ? eye.subtract(mid).normalize() : look.scale(-1);
        float k = easeIn(view.open()), r = (out ? 44 : 4.6F) * k + (out ? 1.4F : .1F) * smooth(0, .3F, view.open());
        boolean all = view.open() >= 1;
        Vec3[] rim = new Vec3[45];
        Vec3[] b = across(face);
        for (int i = 0; i < 45; i++) rim[i] = on(mid, b, i / 44.0 * TWO_PI, r * (1 + .1 * (hash(77, i % 44) - .5)));
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clearStencil(all ? 1 : 0);
        RenderSystem.clearDepth(1);
        RenderSystem.depthMask(true);
        RenderSystem.clear(GL11.GL_STENCIL_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.clearStencil(0);
        RenderSystem.disableCull(); RenderSystem.disableBlend();
        if (!all) {
            // Only inside the opening, while it grows.
            RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
            RenderSystem.stencilOp(GL11.GL_REPLACE, GL11.GL_REPLACE, GL11.GL_REPLACE);
            RenderSystem.colorMask(false, false, false, false); RenderSystem.depthMask(false); RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionShader);
            BufferBuilder fan = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            for (int i = 0; i < 44; i++) for (Vec3 p : new Vec3[]{mid, rim[i], rim[i + 1]}) fan.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
            BufferUploader.drawWithShader(fan.buildOrThrow());
            RenderSystem.colorMask(true, true, true, true);
        }
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        // The evening's sky all round, and its sun.
        RenderSystem.disableDepthTest(); RenderSystem.depthMask(false);
        sky();
        OldLandView.sun(c, 1);
        // The sun's own pass turns these back on.
        RenderSystem.enableDepthTest(); RenderSystem.depthMask(true); RenderSystem.depthFunc(GL11.GL_LEQUAL); RenderSystem.enableCull();
        OldLandView.fog(OldLandView.edge(eye, eye.add(look), land.middle(), BreachSnapshot.REACH - 1));
        OldLandView.land(mc, land, eye, null);
        // Everyone and everything in it.
        RenderSystem.disableCull();
        if (buffers == null) buffers = new OwnBuffers();
        PoseStack pose = new PoseStack();
        tumbling(view.land(), c, pose, buffers, partial);
        StayedView.draw(view.land(), c, pose, buffers, partial);
        OldSelfView.draw(view.land(), c, pose, buffers, partial);
        for (ClientExiles.Walking w : ClientExiles.walkers(view.land())) {
            Entity e = mc.level.getEntity(w.body());
            if (e == null || e == mc.player && !out) continue;
            Vec3 at = e.getPosition(partial).subtract(eye);
            body(e, at, pose, buffers, partial);
        }
        buffers.endBatch();
        mc.getMainRenderTarget().bindWrite(false);
        blasts(view.land(), c);
        RenderSystem.enableDepthTest(); RenderSystem.disableCull();
        for (Canvas.Pass pass : new Canvas.Pass[]{Canvas.Pass.SOFT, Canvas.Pass.GLOW}) {
            OldLandView.begin(c, pass);
            for (ClientSeams.Seam s : ClientSeams.all()) if (s.land == view.land() && !s.door()) {
                float open = s.open(partial);
                if (open > .04F) WorldwalkingShapes.back(c, WorldwalkingShapes.eye(eye, s.at(partial), s.along, s.flat() ? UP : null, s.length, s.width, open, s.seed), open);
            }
            OldLandView.end(c);
        }
        // This world over it, thinned to glass.
        glass(GLASS + (1 - GLASS) * (1 - smooth(0, .5F, view.open())) * .5F);
        if (all) return;
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        float wide = out ? .05F + .02F * r : .05F + .025F * r, a = 1 - smooth(.93F, 1, view.open());
        for (Canvas.Pass pass : new Canvas.Pass[]{Canvas.Pass.SOFT, Canvas.Pass.GLOW}) {
            OldLandView.begin(c, pass);
            RenderSystem.disableDepthTest();
            if (pass == Canvas.Pass.SOFT) c.ribbon(rim, wide * .6F, WorldwalkingShapes.VIOLET_D, .9F * a, .9F * a);
            else { c.ribbon(rim, wide * 2, WorldwalkingShapes.VIOLET, .8F * a, .8F * a); c.ribbon(rim, wide * .5F, WorldwalkingShapes.WHITE, a, a); }
            OldLandView.end(c);
        }
        GL11.glEnable(GL11.GL_STENCIL_TEST);
    }

    /** The evening sky as a sphere round the eye. */
    private static void sky() {
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.disableBlend();
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int rows = 18, columns = 24;
        for (int i = 0; i < rows; i++) for (int j = 0; j < columns; j++) for (int[] at : new int[][]{{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}) {
            double up = -HALF_PI + Math.PI * at[0] / rows, round = Math.PI * 2 * at[1] / columns;
            Vec3 d = new Vec3(Math.cos(up) * Math.cos(round), Math.sin(up), Math.cos(up) * Math.sin(round));
            float[] col = OldLandView.sky(d);
            out.addVertex((float) d.x * 40, (float) d.y * 40, (float) d.z * 40).setColor(col[0], col[1], col[2], 1);
        }
        BufferUploader.drawWithShader(out.buildOrThrow());
    }

    // ---- This world, kept to lay over the other

    private static void copy(Minecraft mc) {
        RenderTarget main = mc.getMainRenderTarget();
        if (here == null) here = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        else if (here.width != main.width || here.height != main.height) here.resize(main.width, main.height, Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, here.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, here.width, here.height, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
        // The strip between the ground and the sky's own dome is only ever cleared, see-through: made as solid as the rest.
        here.bindWrite(false);
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        main.bindWrite(false);
    }

    private static void glass(float a) {
        RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, here.getColorTextureId());
        RenderSystem.setShaderColor(.86F, .9F, 1, a);
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        out.addVertex(-1, -1, 0).setUv(0, 0); out.addVertex(1, -1, 0).setUv(1, 0); out.addVertex(1, 1, 0).setUv(1, 1); out.addVertex(-1, 1, 0).setUv(0, 1);
        BufferUploader.drawWithShader(out.buildOrThrow());
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    // ---- Who is in there

    static void body(Entity e, Vec3 at, PoseStack pose, MultiBufferSource buffers, float partial) {
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        try { ClientExiles.shown(() -> Careful.draw(e, pose, buffers, to -> dispatcher.render(e, at.x, at.y, at.z, rotLerp(partial, e.yRotO, e.getYRot()), partial, pose, to, LightTexture.FULL_BRIGHT))); }
        finally { dispatcher.setRenderShadow(true); }
    }

    /** Each exile of this land, turning over and over as it drifts off. */
    static void tumbling(int land, Canvas c, PoseStack pose, MultiBufferSource.BufferSource buffers, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (ClientExiles.Gone g : ClientExiles.exiles(land)) {
            Entity e = c.level.getEntity(g.body());
            if (!(e instanceof LivingEntity body) || ConjureArt.self(body)) continue;
            float t = g.age(partial), h = e.getBbHeight() * .5F;
            Vec3 mid = e.getPosition(partial).add(0, h, 0).add(g.drift(partial)).subtract(c.camera());
            pose.pushPose();
            pose.translate(mid.x, mid.y, mid.z);
            pose.mulPose(Axis.YP.rotation(.02F * t + e.getId()));
            pose.mulPose(Axis.ZP.rotation(-.075F * t));
            pose.mulPose(Axis.XP.rotation(.03F * t));
            pose.translate(0, -h, 0);
            body(e, Vec3.ZERO, pose, buffers, partial);
            pose.popPose();
        }
    }

    /** What goes off in the old land's sky: seen through every seam, and harming nobody. */
    static void blasts(int land, Canvas c) {
        for (SetPieceClient.Active a : SetPieceClient.running(Piece.WW_FAR_BLAST)) if (a.entity() == land) for (Canvas.Pass pass : Canvas.Pass.values()) {
            OldLandView.begin(c, pass);
            WorldwalkingArt.farBlast(c, a.origin(), a.age(c.partial));
            OldLandView.end(c);
        }
    }
}
