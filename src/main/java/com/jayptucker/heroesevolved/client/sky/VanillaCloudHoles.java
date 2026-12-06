package com.jayptucker.heroesevolved.client.sky;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mixin.LevelRendererTicksAccess;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/**
 * Holes in vanilla's clouds. While {@code LevelRenderer.renderClouds} runs with holes nearby, the clouds' shader is
 * swapped for ours ({@code shaders/core/heroes_clouds}), which draws the same clouds but discards every fragment of a
 * cloud cell inside a hole. It finds the cell from the texture coordinate, so the hole is cut in the cloud texture's own
 * grid: it rides the wind with the clouds, and the walls of the cells round it stay, so the hole has sides.
 * {@code StormCloudsMixin} calls {@link #begin} and {@link #end} round the clouds; {@code CloudShaderMixin} asks
 * {@link #swap}. Sodium and Embeddium draw clouds their own way, so there the holes show only in Create: Sky's clouds.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VanillaCloudHoles {
    private VanillaCloudHoles() {}

    /** Vanilla's clouds are drawn from their lowest point 0.33 above the cloud height, four blocks thick. */
    static final float LAYER_MIDDLE = 2.33F;

    private static ShaderInstance shader;
    private static boolean drawing, broken;
    /** How many times the clouds have been drawn with holes cut in them (the preview checks the shader really ran). */
    private static int framesCut;
    private static final float[] DATA = new float[ClientCloudHoles.SLOTS * 8];

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_clouds"),
                    DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Cloud holes are off: the clouds shader did not load", failed);
        }
    }

    /** How far vanilla's clouds have drifted along X by now, in blocks (its renderer's tick count times its speed). */
    public static float drift() {
        try {
            var renderer = Minecraft.getInstance().levelRenderer;
            return renderer == null ? 0 : ((LevelRendererTicksAccess) renderer).heroes$ticks() * ClientCloudHoles.VANILLA_DRIFT;
        } catch (RuntimeException | LinkageError noRenderer) {
            return 0;
        }
    }

    /** The clouds are about to be drawn: load the nearest holes into our shader, if there are any. */
    public static void begin(float partial, double camX, double camY, double camZ) {
        drawing = false;
        ClientLevel level = Minecraft.getInstance().level;
        if (shader == null || broken || level == null) return;
        float height = level.effects().getCloudHeight();
        if (Float.isNaN(height)) return;
        int n = ClientCloudHoles.packVanilla(DATA, new Vec3(camX, camY, camZ), height + LAYER_MIDDLE, partial);
        if (n == 0) return;
        shader.safeGetUniform("HeroesHoles").set(DATA);
        shader.safeGetUniform("HeroesHoleCount").set(n);
        shader.safeGetUniform("HeroesLayer").set((height + LAYER_MIDDLE) / 12F);
        drawing = true;
        framesCut++;
    }

    /** How many frames have drawn vanilla's clouds with holes in them since the game started. */
    public static int framesCut() {
        return framesCut;
    }

    /** Whether our clouds shader failed to load (then vanilla's clouds draw whole). */
    public static boolean broken() {
        return broken || shader == null;
    }

    public static void end() {
        drawing = false;
    }

    /** Our shader while vanilla's clouds are being drawn with holes nearby, else null (keep vanilla's). */
    public static ShaderInstance swap() {
        return drawing ? shader : null;
    }
}
