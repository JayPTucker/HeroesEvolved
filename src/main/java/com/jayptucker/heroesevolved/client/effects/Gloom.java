package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * A room in a film with its lamps out: the picture as it stands so far is taken down to a night's blue, all but a pool of it round
 * one light. Drawn between the world and whoever a film draws for itself ({@code MomentFilm.Reel.stage}), so that those are lit by
 * the film, and what shines ({@code setpiece/Canvas}) goes over it as bright as it is.
 */
public final class Gloom {
    /** How far out each ring of it is, in heights of the picture. */
    private static final float[] RINGS = {0, .06F, .12F, .2F, .3F, .42F, .56F, .74F, 1, 1.4F, 3};
    private static final int ROUND = 40;
    /** The colour it goes down to. */
    private static final int NIGHT = 0x05060E;
    /**
     * As dark as it gets under a shader pack. There it goes over the finished picture, and whoever the film draws for itself is under it with
     * the rest; and a pack's rooms are darker than the game's own. (Theresa asking whether Guynorman can be mended was a black shape.)
     */
    private static final float PACKS = .55F;

    private Gloom() {}

    /**
     * @param x     where the light is in the picture, -1 to 1 from its left to its right, and {@code y} from its foot to its head
     * @param wide  how many times as wide as high the picture is
     * @param pool  how far from the light it is as dark as it gets, in heights of the picture; there is none within a tenth of that
     * @param near  how dark it is at the light, 0 to 1, and {@code far} away from it
     */
    public static void draw(float x, float y, float wide, float pool, float near, float far) {
        if (IrisLink.shadersOn()) { near = Math.min(near, PACKS); far = Math.min(far, PACKS); }
        if (near <= .004F && far <= .004F) return;
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int ring = 0; ring + 1 < RINGS.length; ring++) for (int s = 0; s < ROUND; s++) {
                corner(out, s, ring, x, y, wide, pool, near, far);
                corner(out, s + 1, ring, x, y, wide, pool, near, far);
                corner(out, s + 1, ring + 1, x, y, wide, pool, near, far);
                corner(out, s, ring + 1, x, y, wide, pool, near, far);
            }
            MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
    }

    private static void corner(BufferBuilder out, int spoke, int ring, float x, float y, float wide, float pool, float near, float far) {
        float turn = spoke * Mth.TWO_PI / ROUND, r = RINGS[ring], k = Mth.clamp((r / Math.max(.01F, pool) - .1F) / .9F, 0, 1);
        float dark = Mth.lerp(k * k * (3 - 2 * k), near, far);
        // (From its foot to its head is two of what these are counted in.)
        out.addVertex(x + Mth.cos(turn) * r * 2 / wide, y + Mth.sin(turn) * r * 2, 0).setColor(Math.round(255 * Mth.clamp(dark, 0, 1)) << 24 | NIGHT);
    }
}
