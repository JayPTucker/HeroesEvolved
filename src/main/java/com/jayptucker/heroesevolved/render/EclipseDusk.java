package com.jayptucker.heroesevolved.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;

/**
 * The daylight going, on the land and in the sky, as the moon covers the sun.
 *
 * <p>Under a shader pack this is all of it. A pack works its sunlight out from where the sun stands and knows nothing of a
 * moon in front of it: at totality the sky went dark and the land under it stayed in full sun, sharp shadows and all. So the
 * finished scene is multiplied down, before the pack makes its glow and grade of it: the land (whatever has a depth) evenly,
 * and the sky by how high it stands ({@link #SKY}), so that what is left of it is dark blue overhead and orange down at the
 * horizon, where the moon's shadow ends. Without a pack the game's own light and sky are dimmed already, and only the land
 * is taken down a little more: a tint over the whole screen, as there was, made the corona grey.
 */
final class EclipseDusk {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** What is left at totality of a pack's daylight on the land (blue goes last), and of vanilla's. */
    private static final float[] LAND = {.17F, .20F, .27F}, PLAIN_LAND = {.70F, .74F, .84F};
    /** What is left of a pack's sky at totality, by how high (degrees). */
    private static final float[][] SKY = {{0, .44F, .21F, .09F}, {5, .38F, .19F, .11F}, {13, .24F, .16F, .15F}, {28, .15F, .155F, .21F}, {90, .13F, .155F, .25F}};
    private static final int STEPS = 64, ROUND = 24, HIGH = 12;

    private static int strip = -1;

    private EclipseDusk() {}

    /** {@code dark}: how dark the day is; {@code outside}: how much open sky is over the camera, both 0 to 1. The modelview is the camera's. */
    static void fall(float dark, float outside, boolean pack) {
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.enableDepthTest();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
        // Darkness is steep to the eye: half way there is not yet much. Indoors less of it was the sun's.
        land(pack ? LAND : PLAIN_LAND, (float) Math.pow(dark, 1.3) * (.25F + .75F * outside));
        if (pack) sky(dark);
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** One sheet over the screen just short of the far plane, drawn only where something is nearer than it. */
    private static void land(float[] left, float gone) {
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.depthFunc(GL11.GL_GREATER);
        RenderSystem.setShaderTexture(0, WHITE);
        BufferBuilder out = SkyPicture.plain(Mth.lerp(gone, 1, left[0]), Mth.lerp(gone, 1, left[1]), Mth.lerp(gone, 1, left[2]));
        for (int i = 0; i < 4; i++) {
            float x = i == 0 || i == 3 ? 0 : 1, y = i < 2 ? 0 : 1;
            out.addVertex(x * 2 - 1, y * 2 - 1, .99999F).setUv(x, y);
        }
        SkyPicture.finish(out);
        RenderSystem.setProjectionMatrix(projection, sorting);
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** A dome past everything, its colours in a strip one texel wide: from level to overhead, and the same as level below that. */
    private static void sky(float dark) {
        colours(dark);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.setShaderTexture(0, strip);
        float far = EclipseSkyRenderer.beyondTerrain(Minecraft.getInstance());
        BufferBuilder out = SkyPicture.plain(1, 1, 1);
        for (int i = 0; i < ROUND; i++) for (int j = -HIGH; j < HIGH; j++) {
            corner(out, i, j, far);
            corner(out, i + 1, j, far);
            corner(out, i + 1, j + 1, far);
            corner(out, i, j + 1, far);
        }
        SkyPicture.finish(out);
    }

    private static void corner(BufferBuilder out, int i, int j, float far) {
        float turn = Mth.TWO_PI * i / ROUND, up = Mth.HALF_PI * j / HIGH, wide = Mth.cos(up) * far;
        out.addVertex(Mth.cos(turn) * wide, Mth.sin(up) * far, Mth.sin(turn) * wide).setUv(.5F, (Math.max(0, j) / (float) HIGH * (STEPS - 1) + .5F) / STEPS);
    }

    private static void colours(float dark) {
        boolean first = strip < 0;
        if (first) strip = TextureUtil.generateTextureId();
        int before = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(strip);
        if (first) {
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, 1, STEPS, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer out = stack.mallocFloat(STEPS * 4);
            for (int i = 0, k = 0; i < STEPS; i++) {
                float up = 90F * i / (STEPS - 1);
                while (up > SKY[k + 1][0]) k++;
                float t = (up - SKY[k][0]) / (SKY[k + 1][0] - SKY[k][0]);
                for (int c = 1; c <= 3; c++) out.put(Mth.lerp(dark, 1, Mth.lerp(t, SKY[k][c], SKY[k + 1][c])));
                out.put(1);
            }
            // (How the game's own uploads leave these would skew ours.)
            GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 1, STEPS, GL11.GL_RGBA, GL11.GL_FLOAT, out.flip());
        }
        GlStateManager._bindTexture(before);
    }
}
