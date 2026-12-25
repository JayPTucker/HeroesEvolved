package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix4f;

import java.io.IOException;

/**
 * The flaring sun itself, worked out pixel by pixel by a shader of ours ({@code shaders/core/heroes_sun}): a boiling face, its
 * rays and loops of fire, and, over the new world, what Sylar's light did to it. A corner of it is blown out down to the
 * white heat inside, the crust round the hole is broken into plates with cracks running on across its face, and pieces of
 * it hang off in the fire streaming away. It is the wound the crossing's film shows being made
 * ({@code client/effects/setpiece/DriftSunArt}), in the same corner.
 *
 * <p>Square or round, it is one drawing. Without a shader pack the shader draws straight into the sky; under one, by way of a
 * picture ({@link SkyPicture}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class StruckSun {
    /**
     * One frame of it. {@code heat}: 0 gold to 1 white; {@code ran}: how far the cracks have run, 0 to 1; {@code open}: the
     * wound, 0 (none, or healed) to 1; {@code glare}: how much of its glow is left (little, behind the moon); {@code moon}:
     * the Eclipse's moon over it.
     */
    record Look(float heat, float ran, float open, boolean round, float glare, float seconds, com.jayptucker.heroesevolved.data.EclipsePass moon) {}

    /** Where it was struck, and how far the hole reaches, in halves of the sun: upper left as it rises, nearer the middle on a round one. */
    private static final float[] SQUARE_WOUND = {-.60F, .58F, .46F}, ROUND_WOUND = {-.50F, .47F, .42F};
    /** Where it was struck: {x, y} and how far the hole reaches, in halves of it. */
    static float[] wound(boolean round) { return round ? ROUND_WOUND : SQUARE_WOUND; }

    /** How far out the drawing goes, in halves of the sun, and how far its middle part does, which gets most of the picture. */
    private static final float REACH = 3.6F, MIDDLE = 1.75F, SHARE = .8F;
    /** The power its colours are raised to under a pack. */
    private static final float DEEPEN = 1.4F;

    private static ShaderInstance shader;
    private static final SkyPicture PICTURE = new SkyPicture(1024, REACH, MIDDLE, SHARE, false);
    private static Look wanted;
    private static boolean broken;
    private static float shown;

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
        float hot = 1 + .5F * look.heat;
        return PICTURE.lay(m, size, light[0] * hot, light[1] * hot, light[2] * hot);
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
        var moon = look.moon;
        shader.safeGetUniform("Moon").set(moon.x(), moon.z(), com.jayptucker.heroesevolved.data.EclipsePass.MOON, moon.shows() < 1 ? 1F : 0F);
    }

    /** Under a pack: its picture, while anyone is under it, before anything of the world is drawn. */
    @SubscribeEvent
    public static void picture(RenderFrameEvent.Pre event) {
        if (wanted == null || broken || shader == null || !PICTURE.wanted()) return;
        broken = !PICTURE.paint("The struck sun", () -> {
            Radiance.patterns();
            uniforms(wanted, true, shown);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, Radiance.PATTERNS);
        });
    }
}
