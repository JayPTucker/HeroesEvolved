package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * The picture itself broken like the glass of a clock: it cracks out from where it was struck, and then its pieces come away and
 * fall, with nothing behind them. Drawn over the finished frame ({@code MomentFilm.Reel.grade}). Under a shader pack there is no copy
 * of the frame to break ({@link SceneCopy}), and only the cracks and the black behind them are drawn.
 */
public final class PictureShards {
    /** How many pieces lie round the blow, and how far out each ring of them ends, in heights of the picture. */
    private static final int ROUND = 13;
    private static final float[] RINGS = {0, .10F, .24F, .46F, .82F, 2.2F};

    private PictureShards() {}

    /**
     * @param cracks how far the cracks have run, 0 to 1
     * @param falls  how long the pieces have been falling, in ticks (0 while it still hangs together)
     * @param x      where it was struck, in widths and heights of the picture
     */
    public static void draw(GuiGraphics g, float cracks, float falls, float x, float y, int seed) {
        if (cracks <= 0 && falls <= 0) return;
        g.flush();
        int w = g.guiWidth(), h = g.guiHeight();
        Matrix4f m = g.pose().last().pose();
        if (falls > 0) {
            int texture = SceneCopy.take();
            g.fill(0, 0, w, h, texture < 0 ? Math.round(255 * Mth.clamp(falls / 4, 0, 1)) << 24 : 0xFF000000);
            g.flush();
            if (texture >= 0) pieces(m, texture, w, h, falls, x, y, seed);
        }
        lines(m, w, h, cracks, falls, x, y, seed);
    }

    /** The corner {@code spoke} round and {@code ring} out, in the picture as it was. */
    private static float[] corner(int spoke, int ring, int w, int h, float x, float y, int seed) {
        spoke = Math.floorMod(spoke, ROUND);
        float turn = (spoke + (Canvas.hash(seed, spoke) - .5F) * .7F + (ring > 0 ? (Canvas.hash(seed + 7, spoke * 8 + ring) - .5F) * .5F : 0)) * Mth.TWO_PI / ROUND;
        float out = RINGS[ring] * h * (ring == RINGS.length - 1 ? 1 : .75F + .5F * Canvas.hash(seed + 3, spoke * 8 + ring));
        return new float[] {x * w + Mth.cos(turn) * out, y * h + Mth.sin(turn) * out};
    }
    /** Where {@code p} has got to, of a piece whose middle was {@code mid}. */
    private static float[] fallen(float[] p, float[] mid, float falls, int w, int h, float x, float y, int piece, int seed) {
        float dx = mid[0] - x * w, dy = mid[1] - y * h, far = Math.max(1, Mth.sqrt(dx * dx + dy * dy));
        float push = h * (.012F + .03F * Canvas.hash(seed + 11, piece)) * falls, spin = (Canvas.hash(seed + 13, piece) - .5F) * .11F * falls;
        float near = 1 + .02F * falls * (Canvas.hash(seed + 17, piece) - .35F), cos = Mth.cos(spin) * near, sin = Mth.sin(spin) * near;
        float px = p[0] - mid[0], py = p[1] - mid[1];
        return new float[] {mid[0] + dx / far * push + px * cos - py * sin, mid[1] + dy / far * push + h * .0035F * falls * falls + px * sin + py * cos};
    }

    private static void pieces(Matrix4f m, int texture, int w, int h, float falls, float x, float y, int seed) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        try {
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int ring = 0; ring + 1 < RINGS.length; ring++) for (int s = 0; s < ROUND; s++) {
                float[][] q = {corner(s, ring, w, h, x, y, seed), corner(s + 1, ring, w, h, x, y, seed), corner(s + 1, ring + 1, w, h, x, y, seed), corner(s, ring + 1, w, h, x, y, seed)};
                float[] mid = {(q[0][0] + q[1][0] + q[2][0] + q[3][0]) / 4, (q[0][1] + q[1][1] + q[2][1] + q[3][1]) / 4};
                int piece = ring * ROUND + s;
                // Each tips a little to or from the light as it goes.
                int lit = Math.round(255 * Mth.clamp(1 - .05F * falls * Canvas.hash(seed + 19, piece), .3F, 1));
                for (int i : new int[] {0, 1, 2, 0, 2, 3}) {
                    float[] at = fallen(q[i], mid, falls, w, h, x, y, piece, seed);
                    // (The copy is stored upside down.)
                    out.addVertex(m, at[0], at[1], 0).setUv(q[i][0] / w, 1 - q[i][1] / h).setColor(lit, lit, lit, 255);
                }
            }
            MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
    }

    /** The edges of them: white, thin, and only as far as they have run. */
    private static void lines(Matrix4f m, int w, int h, float cracks, float falls, float x, float y, int seed) {
        float bright = .85F * (1 - Mth.clamp(falls / 9, 0, 1)), reach = cracks * (RINGS[RINGS.length - 2] + .5F) * h;
        if (bright <= .01F) return;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        try {
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            boolean any = false;
            for (int ring = 0; ring + 1 < RINGS.length; ring++) for (int s = 0; s < ROUND; s++) {
                float[] a = corner(s, ring, w, h, x, y, seed), out1 = corner(s, ring + 1, w, h, x, y, seed), next = corner(s + 1, ring + 1, w, h, x, y, seed), b = corner(s + 1, ring, w, h, x, y, seed);
                float[] mid = {(a[0] + b[0] + next[0] + out1[0]) / 4, (a[1] + b[1] + next[1] + out1[1]) / 4};
                int piece = ring * ROUND + s;
                float from = Mth.sqrt(Mth.square(a[0] - x * w) + Mth.square(a[1] - y * h)), to = Mth.sqrt(Mth.square(out1[0] - x * w) + Mth.square(out1[1] - y * h));
                float k = Mth.clamp((reach - from) / Math.max(1, to - from), 0, 1);
                if (k > 0) { any = true; line(out, m, fallen(a, mid, falls, w, h, x, y, piece, seed), fallen(new float[] {Mth.lerp(k, a[0], out1[0]), Mth.lerp(k, a[1], out1[1])}, mid, falls, w, h, x, y, piece, seed), h * .0016F, bright); }
                // (Not every ring is closed.)
                if (k >= 1 && Canvas.hash(seed + 23, piece) > .25F) line(out, m, fallen(out1, mid, falls, w, h, x, y, piece, seed), fallen(next, mid, falls, w, h, x, y, piece, seed), h * .001F, bright * .7F);
            }
            MeshData mesh = any ? out.build() : null;
            if (mesh != null) BufferUploader.drawWithShader(mesh); else if (!any) { MeshData none = out.build(); if (none != null) none.close(); }
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
    }
    private static void line(BufferBuilder out, Matrix4f m, float[] a, float[] b, float half, float alpha) {
        float dx = b[0] - a[0], dy = b[1] - a[1], long1 = Math.max(.01F, Mth.sqrt(dx * dx + dy * dy)), nx = -dy / long1 * half, ny = dx / long1 * half;
        int c = Math.round(255 * alpha) << 24 | 0xF4F8FF;
        out.addVertex(m, a[0] + nx, a[1] + ny, 0).setColor(c);
        out.addVertex(m, a[0] - nx, a[1] - ny, 0).setColor(c);
        out.addVertex(m, b[0] - nx, b[1] - ny, 0).setColor(c);
        out.addVertex(m, b[0] + nx, b[1] + ny, 0).setColor(c);
    }
}
