package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * The flaring sun itself, worked out pixel by pixel by a shader of ours ({@code shaders/core/heroes_sun}): a boiling face, its
 * rays and loops of fire, and, over the new world, what Sylar's light did to it. A corner of it is blown out down to the
 * white heat inside, the crust round the hole is broken into plates with cracks running on across its face, and pieces of
 * it hang off in the fire streaming away. It is the wound the crossing's film shows being made
 * ({@code client/effects/setpiece/DriftSunArt}), in the same corner.
 *
 * <p>Square or round, it is one drawing. Without a shader pack the shader draws straight into the sky. Iris skips any shader of
 * ours while it draws the world, so under a pack the sun is first drawn into a picture of its own, before the frame
 * begins, and the picture is laid in the sky with vanilla's shader for an enchantment's glint: a picture at its own
 * brightness, with no light, haze or fog on it, and laid the way we say. (The one for glowing eyes is as plain, but Iris
 * always adds it to what is behind, and the pack's own sun shone through the hole.)</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class StruckSun {
    /**
     * One frame of it. {@code heat}: 0 gold to 1 white; {@code ran}: how far the cracks have run, 0 to 1; {@code open}: the
     * wound, 0 (none, or healed) to 1; {@code glare}: how much of its glow is left (little, behind the moon).
     */
    record Look(float heat, float ran, float open, boolean round, float glare, float seconds) {}

    /** Where it was struck, and how far the hole reaches, in halves of the sun: upper left as it rises, nearer the middle on a round one. */
    private static final float[] SQUARE_WOUND = {-.60F, .58F, .46F}, ROUND_WOUND = {-.50F, .47F, .42F};
    /** Where it was struck: {x, y} and how far the hole reaches, in halves of it. */
    static float[] wound(boolean round) { return round ? ROUND_WOUND : SQUARE_WOUND; }

    /** How far out the drawing goes, in halves of the sun, and how far its middle part does, which gets most of the picture. */
    private static final float REACH = 3.6F, MIDDLE = 1.75F, SHARE = .8F;
    private static final int PICTURE = 1024;
    /** The power its colours are raised to under a pack. */
    private static final float DEEPEN = 1.4F;

    private static ShaderInstance shader;
    private static TextureTarget picture;
    private static Look wanted;
    private static boolean drawn, broken;
    private static float shown;
    private static long asked;

    private StruckSun() {}

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_sun"),
                    DefaultVertexFormat.POSITION_TEX), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("The struck sun is drawn plainly: its shader did not load", failed);
        }
    }

    /**
     * Whether it is in the sky now in vanilla's sun's place (without a pack: a pack draws a sun of its own). Not from under
     * water, where only vanilla's shows.
     */
    public static boolean standsAlone() {
        return !broken && shader != null && !EffectShaders.pack() && FlareClient.shown(0) >= 0
                && Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() == FogType.NONE;
    }

    /**
     * Lays it on the sky, {@code size} its half-width, {@code seen} how much of it shows. Under a pack, {@code light} is how many
     * times brighter than its plain colours it is laid. False if it can't be drawn (its shader never loaded, or its first
     * picture is still to come).
     */
    static boolean draw(Matrix4f m, float size, float seen, Look look, boolean pack, float[] light) {
        if (broken || shader == null || seen <= .002F) return seen <= .002F;
        if (!pack) {
            Radiance.patterns();
            uniforms(look, false, seen);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, Radiance.PATTERNS);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int i = 0; i < 4; i++) {
                float x = i == 0 || i == 3 ? -REACH : REACH, y = i < 2 ? -REACH : REACH;
                out.addVertex(m, x * size, FlareSkyRenderer.SKY_DISTANCE, y * size).setUv(x, y);
            }
            BufferUploader.drawWithShader(out.buildOrThrow());
            return true;
        }
        wanted = look;
        shown = seen;
        asked = System.currentTimeMillis();
        if (!drawn) return false;
        RenderSystem.setShader(GameRenderer::getRendertypeGlintShader);
        RenderSystem.resetTextureMatrix();
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        float hot = 1 + .5F * look.heat;
        RenderSystem.setShaderColor(light[0] * hot, light[1] * hot, light[2] * hot, 1);
        // The player's own "Glint Strength", three quarters as it comes, fades whatever this draws: the pack's sun, twenty
        // times as bright as the sky, blazed through the middle of ours.
        float glint = RenderSystem.getShaderGlintAlpha();
        RenderSystem.setShaderGlintAlpha(1);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        parts((x, y, u, v) -> out.addVertex(m, x * size, FlareSkyRenderer.SKY_DISTANCE, y * size).setUv(u, v));
        BufferUploader.drawWithShader(out.buildOrThrow());
        RenderSystem.setShaderGlintAlpha(glint);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        return true;
    }

    private static void uniforms(Look look, boolean pack, float seen) {
        float[] w = look.round ? ROUND_WOUND : SQUARE_WOUND;
        shader.safeGetUniform("Wound").set(w[0], w[1], w[2], look.open);
        shader.safeGetUniform("Look").set(look.heat, look.ran, look.round ? 1F : 0F, look.glare);
        // A pack lays its own blue haze over the sky: white comes out grey-blue under it, cream does not.
        shader.safeGetUniform("Whitest").set(pack ? .90F : .95F, pack ? .68F : .8F);
        // And it takes our colours for light itself, not for a picture of it, which washes gold out to lemon.
        shader.safeGetUniform("Deepen").set(pack ? DEEPEN : 1F);
        shader.safeGetUniform("Clock").set(look.seconds);
        shader.safeGetUniform("Seen").set(seen);
    }

    private interface Corner { void at(float x, float y, float u, float v); }

    /** The drawing in nine parts, the middle one given most of the picture: {@code x}, {@code y} in halves of the sun, {@code u}, {@code v} in the picture. */
    private static void parts(Corner out) {
        float rest = (1 - SHARE) / 2;
        float[] at = {-REACH, -MIDDLE, MIDDLE, REACH}, in = {0, rest, 1 - rest, 1};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            out.at(at[i], at[j], in[i], in[j]);
            out.at(at[i + 1], at[j], in[i + 1], in[j]);
            out.at(at[i + 1], at[j + 1], in[i + 1], in[j + 1]);
            out.at(at[i], at[j + 1], in[i], in[j + 1]);
        }
    }

    /** Under a pack: its picture, while anyone is under it, before anything of the world is drawn. */
    @SubscribeEvent
    public static void picture(RenderFrameEvent.Pre event) {
        if (wanted == null || broken || shader == null) return;
        if (System.currentTimeMillis() - asked > 2000 || !IrisLink.shadersOn()) {
            wanted = null;
            drawn = false;
            if (picture != null) picture.destroyBuffers();
            picture = null;
            return;
        }
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        try {
            if (picture == null) {
                picture = new TextureTarget(PICTURE, PICTURE, false, Minecraft.ON_OSX);
                picture.setFilterMode(GL11.GL_LINEAR);
            }
            Radiance.patterns();
            // What the shader leaves out is never written, so last frame's would stay there.
            picture.setClearColor(0, 0, 0, 0);
            picture.clear(Minecraft.ON_OSX);
            picture.bindWrite(true);
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            uniforms(wanted, true, shown);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, Radiance.PATTERNS);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            parts((x, y, u, v) -> out.addVertex(u * 2 - 1, v * 2 - 1, 0).setUv(x, y));
            MeshData mesh = out.buildOrThrow();
            BufferUploader.drawWithShader(mesh);
            drawn = true;
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("The struck sun could not draw its picture, and is drawn plainly", failure);
        } finally {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }
}
