package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.EffectDepth;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Field;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Ink;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Lay;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Rows;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.Spans;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

/**
 * How every one of Shade's shadows is drawn (December 2026, after Jay called the first ones low quality). They were solid
 * polygons with a cream outline: stickers. A real shadow has no outline and hardly an edge: it is sharp where it touches what
 * throws it and softer the further out it falls, the ground shows through its edge, and the sky puts blue into that half light.
 *
 * <p>So a shape is painted into a small picture of its own first and only then laid down as a mesh that carries it. A picture
 * holds, texel by texel, how much light is gone (its alpha) and what is left of it (its colour): next to nothing in the middle,
 * blue in the half light round it or where it is deep, and moonlight just inside the side that faces the light, when the
 * shadow is up to something. All of it is worked out here and not in a shader, because a shader pack throws ours away
 * ({@link EffectShaders}); vanilla's {@code position_tex} it keeps. (Not {@code position_tex_color}: that throws away whatever
 * is fainter than a tenth, and every soft edge ended in a line.)
 *
 * <p>A picture is never finer than the eye can see from where it is, and one whose shape stays the same (a hand,
 * {@link Ink#kept}) is painted once. Pictures and the canvas's own triangles are drawn in the order they are asked for.
 */
final class ShadeFilm {
    /** Texels along the longer side at most: painted again every frame, and kept. */
    static final int EACH = 176, KEPT = 400;
    private static final float[] HARD = new float[KEPT * KEPT], SOFT = new float[KEPT * KEPT], WIDE = new float[KEPT * KEPT], SUMS = new float[KEPT + 1], EDGE = new float[KEPT];
    private static final IntBuffer OUT = MemoryUtil.memAllocInt(KEPT * KEPT);
    private static final Spans LINE = new Spans(), CUT = new Spans();
    /** The blue of a shadow's edge, where only the sky still reaches. */
    private static final float[] HALF = {.05F, .085F, .21F};
    /** Cells of the coarse grid, across and along, that whatever changes slowly over a shape is worked out on. */
    private static final int GRID = 12, LONG = 36;
    private static final float[] BLUE = new float[(GRID + 1) * (LONG + 1)], LIT = new float[(GRID + 1) * (LONG + 1)], HIDE = new float[(GRID + 1) * (LONG + 1)], HERE = new float[(GRID + 1) * (LONG + 1)];
    /** Blocks between the points a standing shape writes its depth at. */
    private static final double SIEVE = .08;

    /** A painted shape: its texture, the part of (u, v) it covers, and how much of it there is on a coarse lattice (standing ones only). */
    private static final class Picture {
        int id, w, h, across, up;
        float span = 1;
        double u0, v0, u1, v1;
        float[] cover;
    }
    private record Key(Object shape, int look, int light, int step) {}
    private static final LinkedHashMap<Key, Picture> PICTURES = new LinkedHashMap<>(64, .75F, true);
    /** Textures for what is painted again every frame, taken in turn. */
    private static final int[] TURN = new int[24];
    private static int next;

    private ShadeFilm() {}

    /**
     * A shader pack lights a shadow like a wall, mixes it with what is behind it in light and not in the colours of the
     * screen, and then turns the picture up for the eye: black came out grey, and thin smoke hardly showed. So under one
     * what is left of a shadow is darker still, and what stands takes more light away, so it looks as it does without.
     *
     * <p>And its picture is wide. Complementary tells vanilla's particles from the rest by the size of their texture: whatever
     * is dark and see-through in one less than 1100 across is campfire smoke to it, and loses half of itself, which cut every
     * soft edge into a ragged one with a pale line round it. So under a pack a picture is the left end of a texture that wide.
     */
    private static final float LYING = .35F, STANDING = .55F;
    private static final int WIDER = 1104;
    /** How far across its texture the picture goes that is being drawn: all the way, without a pack. */
    static float span = 1;
    private static final int[] THIN = thicker(.8), THICK = thicker(1.5);
    private static int[] thicker(double by) { int[] out = new int[256]; for (int i = 0; i < 256; i++) out[i] = (int) Math.round(255 * (1 - Math.pow(1 - i / 255.0, by))); return out; }
    private static boolean packed;
    private static void pack() { if (packed != EffectShaders.pack()) { packed = !packed; clear(); } }

    /** Lays {@code rows} down, soft, as {@code o} says. */
    static void lay(Canvas c, Rows rows, Lay map, Ink o) {
        if (!c.soft() || o.a <= .01 || rows.empty()) return;
        pack();
        double[] q = new double[3], a = new double[3], b = new double[3];
        double um = (rows.u0 + rows.u1) / 2, vm = (rows.v0 + rows.v1) / 2, fine = o.fine;
        // No finer than the eye can see from here: small and far, or nearly edge on, a fine edge would only glitter.
        map.at(um, vm, q); map.at(um + .02, vm, a); map.at(um, vm + .02, b);
        double ax = a[0] - q[0], ay = a[1] - q[1], az = a[2] - q[2], bx = b[0] - q[0], by = b[1] - q[1], bz = b[2] - q[2];
        double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, n = Math.sqrt(nx * nx + ny * ny + nz * nz), tx = c.cx - q[0], ty = c.cy - q[1], tz = c.cz - q[2], far = Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (n > 1e-12) fine = Math.max(fine, far * dot() / Math.clamp(Math.sqrt(n) / .02, .05, 4) / Math.clamp(Math.abs(nx * tx + ny * ty + nz * tz) / Math.max(1e-9, n * far), .35, 1));
        // No shadow is brighter than the night it lies in.
        float dim = Math.round(Mth.lerp(c.daylight, .45F, 1) * 8) / 8F;
        Picture p;
        if (o.look != 0 && rows.key != null) {
            int step = Math.max(0, (int) Math.round(Math.log(fine / o.fine) / Math.log(2)));
            Key key = new Key(rows.key, o.look, Math.round(dim * 8) * 4096 + (int) Math.round(o.rim * 8) * 256 + (int) Math.round(o.du * 5 + 8) * 16 + (int) Math.round(o.dv * 5 + 8), step);
            p = PICTURES.get(key);
            if (p == null) {
                p = paint(rows, o, KEPT, o.fine * (1 << step), dim);
                p.id = texture();
                send(p);
                PICTURES.put(key, p);
                if (PICTURES.size() > 128) { var old = PICTURES.entrySet().iterator(); GlStateManager._deleteTexture(old.next().getValue().id); old.remove(); }
            }
        } else {
            p = paint(rows, o, Math.min(KEPT, o.most), fine, dim);
            next = (next + 1) % TURN.length;
            if (TURN[next] == 0) TURN[next] = texture();
            p.id = TURN[next];
            send(p);
        }
        draw(c, p, map, o);
    }
    /** How much of a block one dot of the screen covers, a block away. */
    private static double dot() { Minecraft mc = Minecraft.getInstance(); return 2.3 * Math.tan(Math.toRadians(mc.options.fov().get() / 2.0)) / Math.max(480, mc.getWindow().getHeight()); }

    // ---- Painting

    /** One way of a blur whose width changes along the shape: twice over a box is near enough a bell. */
    private static void blur(float[] from, float[] to, int n, int lines, int step, int line, float[] edge, float even, boolean along) {
        float[] sum = SUMS;
        for (int j = 0; j < lines; j++) {
            int o = j * line;
            float s = 0;
            sum[0] = 0;
            for (int i = 0, k = o; i < n; i++, k += step) sum[i + 1] = s += from[k];
            if (s == 0) { for (int i = 0, k = o; i < n; i++, k += step) to[k] = 0; continue; }
            for (int i = 0, k = o; i < n; i++, k += step) {
                float r = edge == null ? even : edge[along ? i : j], x0 = Math.max(0, i + .5F - r), x1 = Math.min(n, i + .5F + r);
                int a = (int) x0, b = Math.min(n - 1, (int) x1);
                to[k] = (sum[b] + (sum[b + 1] - sum[b]) * (x1 - b) - sum[a] - (sum[a + 1] - sum[a]) * (x0 - a)) / (2 * r);
            }
        }
    }
    /** Half a line of texels from {@code x0} to {@code x1} (in texels) is covered. */
    private static void cover(int o, int w, double x0, double x1) {
        int a = Math.max(0, (int) x0), b = Math.min(w - 1, (int) x1);
        if (a >= b) { HARD[o + a] += (float) (x1 - x0) / 2; return; }
        HARD[o + a] += (float) (a + 1 - x0) / 2;
        for (int i = a + 1; i < b; i++) HARD[o + i] += .5F;
        HARD[o + b] += (float) (x1 - b) / 2;
    }
    private static void grid(float[] into, Field f, double scale, double u0, double v0, double wide, double high) {
        for (int j = 0, k = 0; j <= LONG; j++) for (int i = 0; i <= GRID; i++) into[k++] = (float) (scale * Math.clamp(f.at(u0 + wide * i / GRID, v0 + high * j / LONG), 0, 1));
    }
    private static float in(float[] grid, int g, float x, float y) { return (grid[g] * (1 - x) + grid[g + 1] * x) * (1 - y) + (grid[g + GRID + 1] * (1 - x) + grid[g + GRID + 2] * x) * y; }

    private static Picture paint(Rows rows, Ink o, int most, double fine, float dim) {
        Picture p = new Picture();
        double pad = Math.max(Math.max(o.soft.applyAsDouble(rows.v0), o.soft.applyAsDouble((rows.v0 + rows.v1) / 2)), Math.max(o.soft.applyAsDouble(rows.v1), o.halo)) * 1.6 + .03;
        p.u0 = rows.u0 - pad; p.v0 = rows.v0 - pad;
        double wide = rows.u1 + pad - p.u0, high = rows.v1 + pad - p.v0, px = Math.max(fine, Math.max(wide, high) / most);
        int w = p.w = Math.clamp((int) Math.ceil(wide / px), 2, most), h = p.h = Math.clamp((int) Math.ceil(high / px), 2, most), size = w * h;
        p.u1 = p.u0 + w * px; p.v1 = p.v0 + h * px;
        // How much of every texel the shape covers: two lines a row, exact along each.
        Arrays.fill(HARD, 0, size, 0);
        for (int k = 0; k < h * 2; k++) {
            double v = p.v0 + (k + .5) / 2 * px;
            LINE.across(rows.polys, v);
            if (rows.dark != null) { CUT.across(rows.dark, v); LINE.less(CUT); }
            for (int i = 0; i < LINE.n; i++) cover((k >> 1) * w, w, (LINE.s[i * 2] - p.u0) / px, (LINE.s[i * 2 + 1] - p.u0) / px);
        }
        for (int j = 0; j < h; j++) EDGE[j] = (float) Math.max(.8, o.soft.applyAsDouble(p.v0 + (j + .5) * px) / px * .62);
        for (int i = 0; i < 2; i++) { blur(HARD, SOFT, w, h, 1, w, EDGE, 0, false); blur(SOFT, HARD, h, w, w, 1, EDGE, 0, true); }
        // The dark round a thing with no light in it: it takes a little from the air beside it too.
        boolean halo = o.halo > 0;
        if (halo) {
            float r = (float) Math.max(.8, o.halo / px);
            blur(HARD, SOFT, w, h, 1, w, null, r, false); blur(SOFT, WIDE, h, w, w, 1, null, r, false);
            blur(WIDE, SOFT, w, h, 1, w, null, r, false); blur(SOFT, WIDE, h, w, w, 1, null, r, false);
        }
        grid(BLUE, o.deep, .75, p.u0, p.v0, w * px, h * px);
        boolean everywhere = o.rimAt == null, whole = o.alpha == null, hide = o.lit != null;
        if (hide) grid(HIDE, o.lit, dim, p.u0, p.v0, w * px, h * px);
        if (!everywhere) grid(LIT, o.rimAt, 1, p.u0, p.v0, w * px, h * px);
        if (!whole) grid(HERE, o.alpha, 1, p.u0, p.v0, w * px, h * px);
        // In the dark the moon on its edge is all there is to see one by, so there is more of it.
        double l = Math.max(1e-6, Math.hypot(o.du, o.dv)), night = (1 - dim) / .55, away = Math.max(1.6 + .8 * night, o.w * (1 + .7 * night) / px);
        float lu = (float) (o.du / l * away), lv = (float) (o.dv / l * away), rim = (float) (halo ? Math.min(1, o.rim * (1 + .35 * night)) : o.rim), dark = (float) o.body, blue = (float) o.blue;
        float r0 = o.ink[0], g0 = o.ink[1], b0 = o.ink[2], r1 = ShadeShapes.DEEP[0] * dim, g1 = ShadeShapes.DEEP[1] * dim, b1 = ShadeShapes.DEEP[2] * dim, r2 = HALF[0] * dim, g2 = HALF[1] * dim, b2 = HALF[2] * dim;
        OUT.clear();
        for (int j = 0, m = 0; j < h; j++) {
            float y = j * (float) LONG / h, n = y - (int) y;
            int row = (int) y * (GRID + 1);
            for (int i = 0; i < w; i++, m++) {
                float s = Math.min(1, HARD[m]);
                if (s <= .002F && (!halo || WIDE[m] <= .004F)) { OUT.put(m, 0); WIDE[m] = 0; continue; }
                float x = i * (float) GRID / w, t = x - (int) x;
                int g = row + (int) x;
                float d = s * in(BLUE, g, t, n), edge = 4 * s * (1 - s) * blue, lit = 0;
                if (rim > 0 && s > .3F) {
                    float gone = s - at(i + lu, j + lv, w, h);
                    if (gone > 0) {
                        float on = Math.min(1, (s - .3F) * 2);
                        lit = (float) Math.pow(Math.min(1, gone), 1.4) * on * on * (3 - 2 * on) * rim;
                        if (!everywhere) lit *= in(LIT, g, t, n);
                    }
                }
                float r = r0 + (r1 - r0) * d, gr = g0 + (g1 - g0) * d, b = b0 + (b1 - b0) * d;
                r += (r2 - r) * edge; gr += (g2 - gr) * edge; b += (b2 - b) * edge;
                r += (ShadeShapes.MOON[0] - r) * lit; gr += (ShadeShapes.MOON[1] - gr) * lit; b += (ShadeShapes.MOON[2] - b) * lit;
                if (hide) { float on = s * in(HIDE, g, t, n); r = Math.min(1, r + .15F * on); gr = Math.min(1, gr + .16F * on); b = Math.min(1, b + .2F * on); }
                float a = halo ? 1 - (1 - s * (dark + (1 - dark) * lit)) * (1 - .42F * WIDE[m]) : s * (dark + (1 - dark) * lit);
                if (!whole) { float here = in(HERE, g, t, n); a *= here; if (halo) WIDE[m] = s * here; }
                OUT.put(m, (int) (a * 255 + .5F) << 24 | (int) (b * 255 + .5F) << 16 | (int) (gr * 255 + .5F) << 8 | (int) (r * 255 + .5F));
            }
        }
        if (halo) {
            int across = p.across = Math.clamp((int) Math.ceil(w * px / SIEVE), 2, 60), up = p.up = Math.clamp((int) Math.ceil(h * px / SIEVE), 2, 80);
            p.cover = new float[(across + 1) * (up + 1)];
            for (int j = 0, k = 0; j <= up; j++) for (int i = 0; i <= across; i++) p.cover[k++] = Math.min(1, (whole ? HARD : WIDE)[Math.min(h - 1, j * h / up) * w + Math.min(w - 1, i * w / across)]);
        }
        return p;
    }
    /** The softened shape between texels. */
    private static float at(float i, float j, int w, int h) {
        if (i < 0 || j < 0 || i >= w - 1 || j >= h - 1) return 0;
        int a = (int) i, b = (int) j, o = b * w + a;
        float x = i - a, y = j - b;
        return (HARD[o] * (1 - x) + HARD[o + 1] * x) * (1 - y) + (HARD[o + w] * (1 - x) + HARD[o + w + 1] * x) * y;
    }

    // ---- Laying it down

    private static int texture() {
        int id = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(id);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return id;
    }
    private static void send(Picture p) { send(p.id, p.w, p.h, THIN); p.span = span; }
    private static void send(int id, int w, int h, int[] much) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(id);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
        if (packed) for (int i = 0, n = w * h; i < n; i++) { int t = OUT.get(i); if (t != 0) OUT.put(i, much[t >>> 24] << 24 | t & 0xFFFFFF); }
        OUT.position(0).limit(w * h);
        if (packed) { GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, WIDER, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null); GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, OUT); }
        else GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, OUT);
        // Never past the middle of its last texel: what is beyond is anything.
        span = packed ? (w - .5F) / WIDER : 1;
        OUT.clear();
    }

    private static final double[] P = new double[3];
    private static float[] mesh = new float[3 * 1024], sieve = new float[3 * 1024];
    private static final float[] X = new float[3], Y = new float[3], Z = new float[3], A = new float[3];

    private static void draw(Canvas c, Picture p, Lay map, Ink o) {
        int nu = Math.clamp((int) Math.ceil((p.u1 - p.u0) / o.wide), 1, 48), nv = Math.clamp((int) Math.ceil((p.v1 - p.v0) / o.tall), 1, 110);
        mesh = points(c, p, map, nu, nv, mesh);
        span = p.span;
        drawn(c, p.id, (float) Math.min(1, o.a), LYING, out -> {
            for (int j = 0; j < nv; j++) for (int i = 0; i < nu; i++) {
                corner(out, i, j, nu, nv); corner(out, i + 1, j, nu, nv); corner(out, i + 1, j + 1, nu, nv); corner(out, i, j + 1, nu, nv);
            }
        });
        // What stands against the sky hides a cloud behind it (EffectDepth); what lies on the ground has the ground's own depth.
        if (p.cover != null) depth(c, p, map, o);
    }
    /** Shows a picture that is painted again every frame, on whatever quads {@code mesh} puts out (from the camera). */
    static void show(Canvas c, int[] texels, int w, int h, float a, Consumer<BufferBuilder> mesh) {
        pack();
        next = (next + 1) % TURN.length;
        if (TURN[next] == 0) TURN[next] = texture();
        OUT.clear(); OUT.put(texels, 0, w * h);
        send(TURN[next], w, h, THICK);
        drawn(c, TURN[next], a, STANDING, mesh);
    }
    private static void drawn(Canvas c, int picture, float a, float under, Consumer<BufferBuilder> quads) {
        // Whatever was drawn before this goes down first.
        c.settle();
        float[] tint = RenderSystem.getShaderColor().clone();
        try {
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            quads.accept(out);
            MeshData mesh = out.build();
            if (mesh != null) {
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.setShaderTexture(0, picture);
                // The lift a pack's bright sky asks of our light would only turn a shadow grey.
                float left = packed ? under : 1;
                RenderSystem.setShaderColor(left, left, left, tint[3] * a);
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
            RenderSystem.setShader(EffectShaders::positionColor);
            c.begin();
        }
    }
    private static float[] points(Canvas c, Picture p, Lay map, int nu, int nv, float[] into) {
        int n = (nu + 1) * (nv + 1) * 3;
        if (into.length < n) into = new float[n * 2];
        for (int j = 0, k = 0; j <= nv; j++) for (int i = 0; i <= nu; i++, k += 3) {
            map.at(p.u0 + (p.u1 - p.u0) * i / nu, p.v0 + (p.v1 - p.v0) * j / nv, P);
            into[k] = (float) (P[0] - c.cx); into[k + 1] = (float) (P[1] - c.cy); into[k + 2] = (float) (P[2] - c.cz);
        }
        return into;
    }
    private static void corner(BufferBuilder out, int i, int j, int nu, int nv) {
        int k = (j * (nu + 1) + i) * 3;
        out.addVertex(mesh[k], mesh[k + 1], mesh[k + 2]).setUv(i * span / nu, j / (float) nv);
    }
    private static void depth(Canvas c, Picture p, Lay map, Ink o) {
        sieve = points(c, p, map, p.across, p.up, sieve);
        int w = p.across + 1;
        for (int j = 0; j < p.up; j++) for (int i = 0; i < p.across; i++) {
            int k = j * w + i;
            if (p.cover[k] + p.cover[k + 1] + p.cover[k + w] + p.cover[k + w + 1] < EffectDepth.SOLID) continue;
            three(p, o.a, k, k + 1, k + w + 1); three(p, o.a, k, k + w + 1, k + w);
        }
    }
    private static void three(Picture p, double of, int a, int b, int d) {
        one(p, of, 0, a); one(p, of, 1, b); one(p, of, 2, d);
        EffectDepth.clip(X, Y, Z, A);
    }
    private static void one(Picture p, double of, int i, int k) { X[i] = sieve[k * 3]; Y[i] = sieve[k * 3 + 1]; Z[i] = sieve[k * 3 + 2]; A[i] = (float) (p.cover[k] * of); }

    /** Every kept picture is let go. */
    static void clear() { for (Picture p : PICTURES.values()) GlStateManager._deleteTexture(p.id); PICTURES.clear(); }
}
