package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * A page somebody has drawn a face on ({@link CountedFilm}): crayon and pencil, made from the skin of whoever it is of, so that it can't be of
 * anybody else. Two hands draw them: Lily's fills the page, gives everybody bigger eyes than they have and has them smile, whether they were or
 * not, with a sun in the corner; and Peter's, on lined paper, is a stick man. And there is a page of Guynorman's ({@link #gap}, for {@link MendFilm}).
 */
final class DrawnPage implements AutoCloseable {
    static final int W = 120, H = 160;
    /** Where on it, from the top, the middle of the face is; and how wide that face is. */
    static final float FACE = 66F / H, WIDE = 64F / W;
    private static final int C = 8, TOP = 34, LEFT = (W - 8 * C) / 2;
    private static final int PENCIL = 0x3E3A42, NAME = 0x3A5496, SUN = 0xF4BA28, SMILE = 0x963434, INK = 0x22243C, RED = 0xC8281E;

    private final int[] px = new int[W * H];
    private final int seed;
    final ResourceLocation id;
    private final DynamicTexture texture;
    /** How far its tick has been drawn, 0 to 1. */
    private float ticked;

    private DrawnPage(String name, int seed, int paper) {
        this.seed = seed;
        id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "drawn_page/" + name);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int edge = Math.min(Math.min(x, y), Math.min(W - 1 - x, H - 1 - y));
            px[y * W + x] = times(paper, 1 - .05F * hash(x / 2, y / 2, seed) - .05F * hash(x / 7, y / 9, seed + 1) - Math.max(0, 6 - edge) * .018F);
        }
        texture = new DynamicTexture(W, H, false);
    }
    /** Hers, of whoever wears {@code skin}. {@code dear}: with more of a sun than anybody else has, and drawn a hundred times before. */
    static DrawnPage hers(String key, ResourceLocation skin, String name, int seed, boolean dear, boolean nose) {
        DrawnPage p = new DrawnPage(key, seed, 0xEEE5D0);
        p.sun(dear ? W - 24 : W - 19, dear ? 21 : 17, dear ? 10 : 6);
        try (NativeImage face = read(skin)) { if (face != null) p.portrait(face, nose); }
        p.word(name, W / 2F, H - 17, 17, NAME, seed);
        p.pin();
        p.show();
        return p;
    }
    /** His. */
    static DrawnPage his(String key, String name, int seed) {
        DrawnPage p = new DrawnPage(key, seed, 0xECE2B2);
        p.stick(name);
        p.pin();
        p.show();
        return p;
    }
    /** Guynorman's other page: the two of them with their arms held out, a dome that doesn't close, and nobody where it is open. */
    static DrawnPage gap(String key) {
        DrawnPage p = new DrawnPage(key, 41, 0xEAE3CE);
        p.two();
        p.show();
        return p;
    }
    private static @Nullable NativeImage read(ResourceLocation at) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(at)) { return NativeImage.read(in); }
        catch (IOException e) { HeroesEvolved.LOGGER.warn("No skin to draw from: {}", at); return null; }
    }
    private void show() {
        NativeImage to = texture.getPixels();
        if (to == null) return;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { int c = px[y * W + x]; to.setPixelRGBA(x, y, 0xFF000000 | (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF); }
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }
    /** Where on Guynorman's page nobody is, across it and down it; and how far round that the pencil went. */
    static final float GAP_X = 60F / W, GAP_Y = 92F / H;
    private static final float GAP_WIDE = 17, GAP_HIGH = 21;
    private float[] shown = {0, 0, 0};
    /**
     * As it is now: {@code through}, with a lamp behind it; {@code shadow}, with somebody between it and the lamp; and {@code burnt} so far, from where
     * nobody is outward.
     */
    void now(float through, float shadow, float burnt) {
        float[] want = {Math.round(through * 64) / 64F, Math.round(shadow * 64) / 64F, Math.round(burnt * 400) / 400F};
        if (java.util.Arrays.equals(want, shown)) return;
        shown = want;
        NativeImage to = texture.getPixels();
        if (to == null) return;
        float gx = GAP_X * W, gy = GAP_Y * H, edge = want[2] <= 0 ? -99 : want[2] * 142 - 3;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int c = px[y * W + x], a = 255;
            float dx = x + .5F - gx, dy = y + .5F - gy, r = Mth.sqrt(dx * dx + dy * dy);
            if (want[0] > 0) {
                // (Thin paper: what is behind it comes through, most of all in the middle.)
                float k = want[0] * (.35F + .65F * Math.max(0, 1 - r / 105));
                c = rgb((c >> 16 & 255) * (1 + .22F * k) + 20 * k, (c >> 8 & 255) * (1 + .06F * k) + 6 * k, (c & 255) * (1 - .24F * k));
                c = times(c, 1 - .62F * want[1] * want[0] * asleep(dx, dy));
            }
            if (edge > -90) {
                float at = r * (.86F + .28F * hash(x / 5, y / 5, 3)) + 5 * hash(x, y, 9) + 5 * Mth.sin(x * .17F + y * .11F) - edge;
                if (at < -5) a = 0;
                else if (at < -1.5F) c = times(0x1A1210, .6F + .8F * hash(x, y, 2));
                else if (at < 1) c = hash(x, y, 8) > .35F ? 0xFFB43C : 0xFF6A1E;
                else if (at < 13) c = times(c, 1 - .62F * (1 - at / 13));
            }
            to.setPixelRGBA(x, y, a << 24 | (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF);
        }
        texture.upload();
    }
    /** How much of somebody asleep in a chair is over {@code (x, y)}, counted from the gap: a head that has dropped to one side, and what she has round her. */
    private static float asleep(float x, float y) {
        float turn = .3F, hx = x + 1.5F, hy = y + 9, u = hx * Mth.cos(turn) + hy * Mth.sin(turn), v = hy * Mth.cos(turn) - hx * Mth.sin(turn);
        float head = Mth.clamp((6.6F - Math.max(Math.abs(u), Math.abs(v) * .98F)) / 1.6F, 0, 1);
        float half = 6 + 6.5F * Mth.clamp((y + 3) / 7, 0, 1), body = Mth.clamp((half - Math.abs(x - 1)) / 1.8F, 0, 1) * Mth.clamp((y + 3.5F) / 1.6F, 0, 1) * Mth.clamp((19 - y) / 7, 0, 1);
        return Math.max(head, body);
    }
    @Override public void close() { Minecraft.getInstance().getTextureManager().release(id); }

    // ------------------------------------------------------------------ the tick

    /** The tick's three corners, on the paper beside the face. */
    private static final float[][] TICK = {{95, 66}, {102, 77}, {116, 46}};
    /** Where the pencil is, {@code k} of the way through it: {x, y}, 0 to 1 across the page and down it. */
    static float[] nib(float k) {
        float turn = .3F;
        float[] a = k < turn ? TICK[0] : TICK[1], b = k < turn ? TICK[1] : TICK[2];
        float in = k < turn ? k / turn : (k - turn) / (1 - turn);
        return new float[] {Mth.lerp(in, a[0], b[0]) / W, Mth.lerp(in, a[1], b[1]) / H};
    }
    /** It has been ticked as far as {@code k}. */
    void tick(float k) {
        if (k <= ticked) return;
        for (float at = ticked; at < k; at += .04F) {
            float[] a = nib(at), b = nib(Math.min(k, at + .04F));
            line(a[0] * W, a[1] * H, b[0] * W, b[1] * H, RED, 3, .95F, 7, 0);
        }
        ticked = k;
        show();
    }

    // ------------------------------------------------------------------ a hand that isn't sure of itself

    private static float hash(int a, int b, int c) {
        int n = a * 374761393 + b * 668265263 + c * 2147483647;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535F;
    }
    private static int rgb(float r, float g, float b) { return Mth.clamp((int) r, 0, 255) << 16 | Mth.clamp((int) g, 0, 255) << 8 | Mth.clamp((int) b, 0, 255); }
    private static int times(int c, float k) { return rgb((c >> 16 & 255) * k, (c >> 8 & 255) * k, (c & 255) * k); }
    private static int sum(int c) { return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255); }
    /** (A crayon has more colour in it than what it is of.) */
    private static int crayon(int c, float k) { float m = sum(c) / 3F; return rgb(m + ((c >> 16 & 255) - m) * k, m + ((c >> 8 & 255) - m) * k, m + ((c & 255) - m) * k); }

    private void put(float fx, float fy, int c, float a) {
        int x = (int) fx, y = (int) fy;
        if (x < 0 || x >= W || y < 0 || y >= H) return;
        int was = px[y * W + x];
        px[y * W + x] = rgb(Mth.lerp(a, was >> 16 & 255, c >> 16 & 255), Mth.lerp(a, was >> 8 & 255, c >> 8 & 255), Mth.lerp(a, was & 255, c & 255));
    }
    private void line(float x0, float y0, float x1, float y1, int c, float wide, float press, int n, float wobble) {
        float far = Math.max(1, Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0))), q = hash((int) (x0 * 3), (int) (y0 * 3), n) * 6;
        int steps = (int) (far * 1.6F) + 1;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps, off = wobble * (.8F * Mth.sin(t * 3.1F + q) + .5F * Mth.sin(t * 9 + q * 2));
            float x = x0 + (x1 - x0) * t - (y1 - y0) / far * off, y = y0 + (y1 - y0) * t + (x1 - x0) / far * off, a = press * (.62F + .38F * hash((int) (x * 2), (int) (y * 2), n));
            put(x, y, c, a);
            if (wide > 1) { float more = a * Math.min(1, wide - 1); put(x + 1, y, c, more); put(x, y + 1, c, more); }
            if (wide > 2) { put(x - 1, y, c, a); put(x, y - 1, c, a * .8F); }
        }
    }
    /** A patch filled in: strokes all one way, and the paper through them. */
    private void patch(float x0, float y0, float x1, float y1, int c, int n, float press, int over) {
        float lean = (hash(n, 7, seed) - .5F) * .5F;
        for (int y = (int) y0 - over; y < (int) y1 + over; y++) for (int x = (int) x0 - over; x < (int) x1 + over; x++) {
            float out = Math.max(Math.max(x0 - x, x - x1 + 1), Math.max(y0 - y, y - y1 + 1));
            if (out > 0 && hash(x, y, n + 3) > .45F) continue;
            float stroke = .5F + .5F * Mth.sin((x + y * (1 + lean)) * 1.512F + 1.2F * hash((x - y) / 9, n, 5));
            put(x, y, c, Math.min(.95F, press * (.42F + .58F * stroke) * (.55F + .45F * hash(x, y, 9))));
        }
    }
    private void round(float x, float y, float rx, float ry, int c, float wide, int n, float wobble) {
        for (int i = 0; i < 18; i++) {
            float a = i * Mth.TWO_PI / 18, b = a + Mth.TWO_PI / 18;
            line(x + Mth.cos(a) * rx, y + Mth.sin(a) * ry, x + Mth.cos(b) * rx, y + Mth.sin(b) * ry, c, wide, .85F, n + i, wobble);
        }
    }

    // ------------------------------------------------------------------ what is on it

    private void sun(float x, float y, float r) {
        int n = (int) (r * 9);
        for (int i = 0; i < n; i++) {
            float a = i * .72F, k = r * i / n;
            line(x + Mth.cos(a) * k, y + Mth.sin(a) * k, x + Mth.cos(a + .72F) * k, y + Mth.sin(a + .72F) * k, SUN, 2, .75F, seed + i, .2F);
        }
        for (int i = 0; i < 9; i++) {
            float a = i * Mth.TWO_PI / 9 + .2F, far = r + 5 + 3 * hash(i, seed, 0);
            line(x + Mth.cos(a) * (r + 2), y + Mth.sin(a) * (r + 2), x + Mth.cos(a) * far, y + Mth.sin(a) * far, SUN, 2, .85F, seed + i, .5F);
        }
    }

    /** The colour of the skin at {@code (u, v)}, under whatever is worn over it at {@code (hu, hv)}. */
    private static int cell(NativeImage skin, int u, int v, int hu, int hv) {
        if (hu >= skin.getWidth() || hv >= skin.getHeight() || v >= skin.getHeight()) return 0x808080;
        int over = skin.getPixelRGBA(hu, hv), c = (over >>> 24) > 120 ? over : skin.getPixelRGBA(u, v);
        return (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF;
    }
    private static float off(int[][] face, int v) { return Math.abs(sum(face[v][1]) - sum(face[v][2])) + Math.abs(sum(face[v][6]) - sum(face[v][5])); }

    private void portrait(NativeImage skin, boolean nose) {
        // The shoulders first: the head goes over them.
        float s = C * .8F, x0 = W / 2F - 8 * s, x1 = W / 2F + 8 * s, neck = TOP + 8 * C;
        for (int v = 0; v < 6; v++) for (int u = 0; u < 16; u++) {
            int c = u < 4 ? cell(skin, 44 + u, 20 + v, 44 + u, 36 + v) : u < 12 ? cell(skin, 16 + u, 20 + v, 16 + u, 36 + v) : cell(skin, 24 + u, 52 + v, 40 + u, 52 + v);
            float x = x0 + u * s, y = neck + 3 + v * s;
            if (y + s <= H - 34) patch(x, y, x + s, y + s, crayon(c, 1.15F), u * 31 + v * 7 + seed, .72F, 0);
        }
        for (int q = 0; q < 2; q++) {
            line(x0 + q, neck + 4, x0 - 1, H - 35, PENCIL, 2, .7F, seed + q, 1);
            line(x1 - q, neck + 4, x1 + 1, H - 35, PENCIL, 2, .7F, seed + 4 + q, 1);
            line(x0, neck + 4 - q, LEFT + 14, neck + 2, PENCIL, 2, .7F, seed + 8 + q, 1);
            line(LEFT + 8 * C - 14, neck + 2, x1, neck + 4 - q, PENCIL, 2, .7F, seed + 9 + q, 1);
        }
        int[][] face = new int[8][8];
        for (int v = 0; v < 8; v++) for (int u = 0; u < 8; u++) face[v][u] = cell(skin, 8 + u, 8 + v, 40 + u, 8 + v);
        // (Where their eyes are, and out they come: hers are bigger.)
        int row = 3;
        for (int v = 4; v <= 5; v++) if (off(face, v) > off(face, row)) row = v;
        int[] brow = {face[row - 1][1], face[row - 1][6]};
        int bare = sum(face[row + 1][1]) > sum(face[row][3]) * .7F ? face[row + 1][1] : face[row][3];
        for (int u : new int[] {1, 2, 5, 6}) face[row][u] = face[row - 1][u] = bare;
        for (int v = 0; v < 8; v++) for (int u = 0; u < 8; u++) patch(LEFT + u * C, TOP + v * C, LEFT + u * C + C, TOP + v * C + C, crayon(face[v][u], 1.2F), u * 13 + v * 29 + seed, .9F, 1);
        // Round it twice, and not on the same line.
        for (int q = 0; q < 2; q++) {
            float[][] at = {{LEFT - 1, TOP - 1}, {LEFT + 8 * C, TOP - 1}, {LEFT + 8 * C, neck - 2}, {LEFT + 8 * C - 7, neck + 3}, {LEFT + 7, neck + 3}, {LEFT - 1, neck - 2}};
            for (int i = 0; i < at.length; i++) { at[i][0] += (hash(i * 2, q, seed) - .5F) * 3; at[i][1] += (hash(i * 2 + 1, q, seed) - .5F) * 3; }
            for (int i = 0; i < at.length; i++) { float[] a = at[i], b = at[(i + 1) % at.length]; line(a[0], a[1], b[0], b[1], PENCIL, 2, .8F, seed + q * 7 + i, 1.4F); }
        }
        for (int k = 0; k < 2; k++) {
            float x = LEFT + (k == 0 ? 2 : 6) * C, y = TOP + (row + .4F) * C, r = C * .8F, up = k == 0 ? -1.2F : 1.2F;
            for (int q = 0; q < 2; q++) line(x - r, y - C * 1.02F + q, x + r, y - C * 1.02F + q + up, times(brow[k], .85F), 2, .9F, seed + q + k * 5, .7F);
            round(x, y, r, r * .72F, PENCIL, 2, seed, .3F);
            for (int yy = -2; yy <= 2; yy++) for (int xx = -2; xx <= 2; xx++) if (xx * xx + yy * yy < 6) put(x + xx + .5F, y + yy, 0x28242C, .9F);
            put(x, y - 1, 0xFAFAFA, .95F);
        }
        float mouth = TOP + 6.55F * C, r = C * 1.9F, mid = W / 2F;
        // A nose is only a line, except for whoever asked her for a better one.
        if (nose) { round(mid, TOP + 4.75F * C, 3.6F, 2.8F, 0xD2646E, 2, seed + 3, .2F); put(mid - 1, TOP + 4.6F * C, 0xFFF4F0, .9F); }
        else { line(mid, TOP + 4.1F * C, mid + 3, TOP + 5 * C, PENCIL, 1.4F, .6F, seed + 3, .5F); line(mid + 3, TOP + 5 * C, mid - 2, TOP + 5.1F * C, PENCIL, 1.4F, .6F, seed + 4, .3F); }
        for (int i = 0; i < 10; i++) {
            float a = Mth.PI * (.18F + .064F * i), b = Mth.PI * (.18F + .064F * (i + 1));
            line(mid + Mth.cos(a) * r, mouth - r * .45F + Mth.sin(a) * r * .62F, mid + Mth.cos(b) * r, mouth - r * .45F + Mth.sin(b) * r * .62F, SMILE, 2, .9F, seed + i, .3F);
        }
    }

    private void stick(String name) {
        for (int y = 22; y < H; y += 11) for (int x = 0; x < W; x++) put(x, y, 0x7896BE, .35F);
        for (int y = 0; y < H; y++) put(15, y, 0xC85A5A, .5F);
        float x = W / 2F + 3, y = 56, r = 21;
        for (int q = 0; q < 2; q++) for (int i = 0; i < 22; i++) {
            float a = i * Mth.TWO_PI / 22, b = a + Mth.TWO_PI / 22, e = potato(a, q), f = potato(b, q);
            line(x + Mth.cos(a) * r * e * 1.12F, y + Mth.sin(a) * r * e, x + Mth.cos(b) * r * f * 1.12F, y + Mth.sin(b) * r * f, INK, 2, .85F, seed + i, .4F);
        }
        for (int i = 0; i < 12; i++) {
            float a = i * Mth.TWO_PI / 12 + .1F, far = 9 + 7 * hash(i, seed, 0);
            line(x + Mth.cos(a) * r * 1.3F, y + Mth.sin(a) * r * 1.25F, x + Mth.cos(a) * (r * 1.3F + far), y + Mth.sin(a) * (r * 1.25F + far), 0xECAA1E, 2, .95F, seed + i, 1.2F);
        }
        for (int k = -1; k <= 1; k += 2) for (int yy = -1; yy <= 1; yy++) for (int xx = -1; xx <= 1; xx++) put(x + k * 8 + xx, y - 4 + yy, INK, .95F);
        line(x - 9, y + 8, x + 10, y + 6, INK, 2, .9F, seed, 1.5F);
        line(x, y + r + 2, x - 2, y + r + 36, INK, 2, .95F, seed, 1.5F);
        line(x - 22, y + r + 20, x + 24, y + r + 10, INK, 2, .95F, seed + 1, 1.5F);
        line(x - 2, y + r + 36, x - 14, y + r + 54, INK, 2, .95F, seed + 2, 1.2F);
        line(x - 2, y + r + 36, x + 13, y + r + 55, INK, 2, .95F, seed + 3, 1.2F);
        word(name, x, H - 13, 13, INK, seed + 40);
    }
    private static float potato(float a, int q) { return 1 + .13F * Mth.sin(a * 2 + 1 + q * .3F) + .05F * Mth.sin(a * 3); }

    /** (He drew it as he drew everything: fast, and then the one part of it over and over.) */
    private void two() {
        float gx = GAP_X * W, gy = GAP_Y * H;
        for (int k = -1; k <= 1; k += 2) {
            int light = k < 0 ? 0x3FA66C : 0xE0A02C;
            float x = gx + k * 39, head = gy - 19, neck = head + 8, hip = neck + 25;
            // What each of them gives, in crayon, all round them.
            for (int i = 0; i < 26; i++) { float a = i * Mth.TWO_PI / 26, r = 12 + 3 * hash(i, k, 1); line(x + Mth.cos(a) * r, neck + 4 + Mth.sin(a) * r * 1.7F, x + Mth.cos(a) * (r + 4 + 4 * hash(i, k, 2)), neck + 4 + Mth.sin(a) * (r * 1.7F + 5), light, 2, .6F, seed + i, .7F); }
            for (int q = 0; q < 2; q++) round(x, head, 6.5F, 7, INK, 2, seed + q * 3 + k, .5F);
            line(x, neck, x - k, hip, INK, 2, .95F, seed + 1, 1);
            line(x - k, hip, x - 6, hip + 19, INK, 2, .95F, seed + 2, .8F);
            line(x - k, hip, x + 6, hip + 19, INK, 2, .95F, seed + 3, .8F);
            // Out to the side, as far as they go; and the other one out behind.
            line(x, neck + 7, gx + k * 20, gy - 3, INK, 3, .95F, seed + 4, .8F);
            for (int f = -1; f <= 1; f++) line(gx + k * 20, gy - 3, gx + k * 16, gy - 3 + f * 3.4F, INK, 1.5F, .9F, seed + 6 + f, .2F);
            line(x, neck + 7, x + k * 12, neck + 15, INK, 2, .95F, seed + 5, .8F);
            // The dome over both of them, that each of them holds up half of.
            for (int q = 0; q < 2; q++) for (int i = 0; i < 9; i++) {
                float a = Mth.HALF_PI + -k * (Mth.HALF_PI - .16F) * (i / 9F - 1), b = Mth.HALF_PI + -k * (Mth.HALF_PI - .16F) * ((i + 1) / 9F - 1);
                float ax = gx + k * Math.abs(Mth.cos(a)) * 53, bx = gx + k * Math.abs(Mth.cos(b)) * 53;
                line(ax, hip + 14 - Math.abs(Mth.sin(a)) * (76 + q * 2), bx, hip + 14 - Math.abs(Mth.sin(b)) * (76 + q * 2), light, 2, .85F, seed + i + q * 11, .8F);
            }
        }
        sun(gx, 17, 9);
        // Nobody. Round it, and round it, and round it.
        for (int q = 0; q < 5; q++) round(gx + 1.6F * (hash(q, 1, 7) - .5F), gy + 2 * (hash(q, 2, 7) - .5F), GAP_WIDE - 1.5F + 2.4F * hash(q, 3, 7), GAP_HIGH - 1.5F + 2.6F * hash(q, 4, 7), RED, 2, seed + 50 + q * 19, .9F);
        // And sums, which don't come out.
        for (int row = 0; row < 3; row++) for (float x = 14; x < 92 - row * 17; x += 5 + 3 * hash(row, (int) x, 4)) {
            float y = H - 24 + row * 7, up = 3.4F * hash((int) x, row, 5);
            line(x, y, x + 3, y - 1.6F - up, PENCIL, 1.3F, .75F, seed + row, .7F);
            if (hash((int) x, row, 6) > .4F) line(x + 3, y - 1.6F - up, x + 3.4F, y + .6F, PENCIL, 1.3F, .75F, seed + row + 5, .5F);
        }
        for (int q = 0; q < 2; q++) line(14, H - 5 + q * 2, 58, H - 6 + q * 2, RED, 1.6F, .85F, seed + 70 + q, .9F);
    }

    /** Where it was pinned up. */
    private void pin() {
        for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) if (x * x + y * y < 4) put(W / 2F + x, 6 + y, 0x784A28, .55F);
        put(W / 2F, 6, 0x141010, .9F);
    }

    // ------------------------------------------------------------------ letters

    /** Each letter in strokes, on a grid of 4 by 6: pairs of figures, x and y. */
    private static final Map<Character, String> LETTERS = Map.ofEntries(Map.entry('A', "062046 1434"), Map.entry('B', "060030414233033344453606"), Map.entry('C', "4130100105163645"), Map.entry('D', "06002042442606"),
            Map.entry('E', "40000646 0333"), Map.entry('F', "400006 0333"), Map.entry('G', "41301001051636454323"), Map.entry('H', "0006 4046 0343"), Map.entry('I', "1030 2026 1636"), Map.entry('J', "404536160504"),
            Map.entry('K', "0006 400346"), Map.entry('L', "000646"), Map.entry('M', "0600234046"), Map.entry('N', "06004640"), Map.entry('O', "100105163645413010"), Map.entry('P', "06003041423303"),
            Map.entry('Q', "100105163645413010 2446"), Map.entry('R', "06003041423303 2346"), Map.entry('S', "4130100102133445361605"), Map.entry('T', "0040 2026"), Map.entry('U', "000516364540"), Map.entry('V', "002640"),
            Map.entry('W', "0016233640"), Map.entry('X', "0046 4006"), Map.entry('Y', "002340 2326"), Map.entry('Z', "00400646"), Map.entry('0', "100105163645413010 4105"), Map.entry('1', "112026"), Map.entry('2', "01103041420646"),
            Map.entry('3', "0040234445361605"), Map.entry('4', "36300444"), Map.entry('5', "400003334445361605"), Map.entry('6', "40100105163645443303"), Map.entry('7', "004016"), Map.entry('8', "1302011030414233130405163645443313"),
            Map.entry('9', "43130201103041453616"), Map.entry('_', "0646"), Map.entry('-', "1333"), Map.entry('.', "2526"));

    private void word(String text, float middle, float y, float size, int c, int n) {
        float step = size * 5.6F / 6, wide = step * text.length() - size * .15F;
        if (wide > W - 12) { size *= (W - 12) / wide; step = size * 5.6F / 6; wide = step * text.length() - size * .15F; }
        float x = middle - wide / 2;
        for (int i = 0; i < text.length(); i++, x += step) {
            String strokes = LETTERS.get(Character.toUpperCase(text.charAt(i)));
            if (strokes == null) continue;
            float up = (hash(i, n, 1) - .5F) * size * .22F, big = size / 6 * (1 + (hash(i, n, 2) - .5F) * .22F), lean = (hash(i, n, 3) - .5F) * .22F;
            for (String stroke : strokes.split(" ")) {
                float px = 0, py = 0;
                for (int k = 0; k + 1 < stroke.length(); k += 2) {
                    float a = (stroke.charAt(k) - '0' - 2) * big, b = (stroke.charAt(k + 1) - '0' - 3) * big;
                    float qx = x + size / 3 + a * Mth.cos(lean) - b * Mth.sin(lean), qy = y + up + a * Mth.sin(lean) + b * Mth.cos(lean);
                    if (k > 0) line(px, py, qx, qy, c, 2, .9F, n + i, .35F);
                    px = qx;
                    py = qy;
                }
            }
        }
    }
}
